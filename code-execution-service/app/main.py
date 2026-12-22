import logging
import os
import socket
import threading
import time
from typing import Optional

import docker
from docker.errors import DockerException, ImageNotFound, NotFound
from docker.types import Ulimit
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, ConfigDict, Field, field_validator

EXECUTION_TIMEOUT_SECONDS = 5.0
MAX_SOURCE_CHARACTERS = 100_000
MAX_INPUT_CHARACTERS = 16_384
MAX_CAPTURE_BYTES = 1_048_576
MAX_CONCURRENT_EXECUTIONS = 4
SANDBOX_USER = "10001:10001"
COMPILE_SUCCESS_MARKER = "ASSESSMENT_COMPILE_SUCCESS"
COMPILE_FAILURE_MARKER = "ASSESSMENT_COMPILE_FAILURE"
COMPLETION_MARKER = "ASSESSMENT_EXECUTION_COMPLETE"

app = FastAPI(title="Isolated Java Execution Service", version="1.0.0")
logger = logging.getLogger(__name__)
execution_slots = threading.BoundedSemaphore(MAX_CONCURRENT_EXECUTIONS)


class ExecuteRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    sourceCode: str = Field(min_length=1, max_length=MAX_SOURCE_CHARACTERS)
    input: str = Field(default="", max_length=MAX_INPUT_CHARACTERS)

    @field_validator("sourceCode", "input")
    @classmethod
    def validate_container_environment_value(cls, value: str) -> str:
        if "\x00" in value or len(value.encode("utf-8")) > 100_000:
            raise ValueError("Source code or input is too large for safe sandbox transfer")
        return value


class ExecuteResponse(BaseModel):
    compilationStatus: str
    executionStatus: str
    stdout: str
    stderr: str
    executionTimeMs: int
    exitCode: Optional[int]


def _client():
    try:
        client = docker.from_env(timeout=1)
        client.ping()
        return client
    except DockerException as exc:
        raise HTTPException(status_code=503, detail="Docker runtime is unavailable") from exc


def _sandbox_image(client):
    configured_image = os.getenv("SANDBOX_IMAGE")
    if configured_image:
        try:
            return client.images.get(configured_image).id
        except ImageNotFound as exc:
            raise HTTPException(status_code=503, detail="Configured Java sandbox image was not found") from exc

    try:
        running_service = client.containers.get(os.getenv("HOSTNAME", socket.gethostname()))
        return running_service.image.id
    except DockerException as exc:
        raise HTTPException(
            status_code=503,
            detail="Could not identify the executor image; set SANDBOX_IMAGE explicitly",
        ) from exc


def _read_file(container, path: str) -> str:
    try:
        exit_code, output = container.exec_run(["cat", path])
        if exit_code != 0:
            return ""
        return output[:MAX_CAPTURE_BYTES].decode("utf-8", errors="replace")
    except NotFound:
        return ""
    except (DockerException, OSError):
        logger.exception("Could not read sandbox output file %s", path)
        return ""


def _execution_result(request: ExecuteRequest) -> ExecuteResponse:
    client = _client()
    container = None
    started_at = time.monotonic()
    try:
        image = _sandbox_image(client)
        shell_script = (
            "umask 077; "
            "printf '%s' \"$ASSESSMENT_SOURCE\" > /workspace/Main.java; "
            "printf '%s' \"$ASSESSMENT_INPUT\" > /workspace/input.txt; "
            "unset ASSESSMENT_SOURCE ASSESSMENT_INPUT; "
            "javac -encoding UTF-8 -d /workspace /workspace/Main.java "
            "> /workspace/compiler.stdout 2> /workspace/compiler.stderr; "
            "compile_status=$?; "
            f"if [ \"$compile_status\" -ne 0 ]; then printf '%s\\n' '{COMPILE_FAILURE_MARKER}' "
            f"> /workspace/compile.status; else printf '%s\\n' '{COMPILE_SUCCESS_MARKER}' "
            "> /workspace/compile.status; "
            "java -Xms16m -Xmx128m -XX:ActiveProcessorCount=1 "
            "-XX:+ExitOnOutOfMemoryError -cp /workspace Main "
            "< /workspace/input.txt > /workspace/stdout.txt 2> /workspace/stderr.txt; "
            "printf '%s\\n' \"$?\" > /workspace/exitcode.txt; fi; "
            f"printf '%s\\n' '{COMPLETION_MARKER}'; sleep 30"
        )
        container = client.containers.create(
            image=image,
            command=["sh", "-c", shell_script],
            environment={
                "ASSESSMENT_SOURCE": request.sourceCode,
                "ASSESSMENT_INPUT": request.input,
            },
            working_dir="/workspace",
            user=SANDBOX_USER,
            network_mode="none",
            read_only=True,
            mem_limit="256m",
            nano_cpus=500_000_000,
            pids_limit=64,
            cap_drop=["ALL"],
            security_opt=["no-new-privileges:true"],
            tmpfs={
                "/workspace": "rw,nosuid,nodev,size=16m,uid=10001,gid=10001",
                "/tmp": "rw,nosuid,nodev,size=16m,uid=10001,gid=10001",
            },
            ulimits=[
                Ulimit(name="fsize", soft=MAX_CAPTURE_BYTES, hard=MAX_CAPTURE_BYTES),
                Ulimit(name="nofile", soft=64, hard=64),
                Ulimit(name="core", soft=0, hard=0),
            ],
            labels={"app": "assessment-java-sandbox"},
            detach=True,
        )
        container.start()
        deadline = time.monotonic() + EXECUTION_TIMEOUT_SECONDS
        timed_out = False
        completed = False
        while True:
            container.reload()
            if COMPLETION_MARKER in container.logs(stdout=True, stderr=False).decode("utf-8", errors="replace"):
                completed = True
                break
            if container.status in ("exited", "dead"):
                break
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                timed_out = True
                break
            time.sleep(min(0.05, remaining))

        elapsed_ms = int((time.monotonic() - started_at) * 1000)
        compile_status = _read_file(container, "/workspace/compile.status")
        compile_stderr = _read_file(container, "/workspace/compiler.stderr")
        if timed_out:
            return ExecuteResponse(
                compilationStatus="FAILED" if not compile_status else "SUCCESS",
                executionStatus="TIMEOUT",
                stdout=_read_file(container, "/workspace/stdout.txt"),
                stderr=compile_stderr or _read_file(container, "/workspace/stderr.txt"),
                executionTimeMs=elapsed_ms,
                exitCode=None,
            )
        if not completed:
            return ExecuteResponse(
                compilationStatus="FAILED",
                executionStatus="ERROR",
                stdout="",
                stderr="The Java sandbox stopped before completing execution",
                executionTimeMs=elapsed_ms,
                exitCode=None,
            )
        if compile_status.strip() == COMPILE_FAILURE_MARKER:
            return ExecuteResponse(
                compilationStatus="FAILED",
                executionStatus="NOT_RUN",
                stdout=_read_file(container, "/workspace/compiler.stdout"),
                stderr=compile_stderr,
                executionTimeMs=elapsed_ms,
                exitCode=None,
            )
        if compile_status.strip() != COMPILE_SUCCESS_MARKER:
            return ExecuteResponse(
                compilationStatus="FAILED",
                executionStatus="ERROR",
                stdout="",
                stderr="The Java compiler did not complete successfully",
                executionTimeMs=elapsed_ms,
                exitCode=None,
            )

        exit_code_text = _read_file(container, "/workspace/exitcode.txt").strip()
        exit_code = int(exit_code_text) if exit_code_text.isdigit() else None
        return ExecuteResponse(
            compilationStatus="SUCCESS",
            executionStatus="COMPLETED" if exit_code is not None else "ERROR",
            stdout=_read_file(container, "/workspace/stdout.txt"),
            stderr=_read_file(container, "/workspace/stderr.txt"),
            executionTimeMs=elapsed_ms,
            exitCode=exit_code,
        )
    except HTTPException:
        raise
    except DockerException as exc:
        logger.exception("Could not launch or collect the Java sandbox")
        raise HTTPException(status_code=503, detail="Java sandbox could not be started") from exc
    finally:
        if container is not None:
            try:
                container.remove(force=True, v=True)
            except DockerException:
                pass
        client.close()


@app.get("/health")
def health():
    return {"status": "ok"}


@app.post("/execute", response_model=ExecuteResponse)
def execute(request: ExecuteRequest):
    if not execution_slots.acquire(blocking=False):
        raise HTTPException(status_code=429, detail="Execution capacity is full; retry shortly")
    try:
        return _execution_result(request)
    finally:
        execution_slots.release()
