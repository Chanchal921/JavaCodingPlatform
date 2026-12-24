# CodeAssess

CodeAssess is a full-stack Java coding assessment platform with five seeded problems, a Monaco editor, persistent submissions, and an isolated Docker-based Java runner. The browser only receives public problem descriptions and sanitized results; hidden test inputs and expected outputs stay in the backend database.

Each student creates a personal account or logs in. Accounts and submissions are stored in MySQL; passwords are BCrypt-hashed and sessions use HttpOnly cookies. The score panel shows attempts and solved questions. Each problem is worth 20 points after all three hidden tests pass.

## Requirements

- Docker Desktop with Docker Compose enabled (the execution service needs access to the Docker daemon to create short-lived sandbox containers).
- Windows PowerShell.

No local Java, Maven, Node.js, or MySQL installation is needed to run the complete application.

## Run with Docker Compose (PowerShell)

From the repository root:

```powershell
Set-Location .\finalProject
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
# Edit .env and set MYSQL_ROOT_PASSWORD to your local MySQL password before starting.
docker compose up --build
```

The uncommitted `.env` is the only local Compose password source. Compose passes `MYSQL_ROOT_PASSWORD` to both the MySQL container and Spring Boot's `SPRING_DATASOURCE_PASSWORD`; it does not use a second backend password variable. The checked-in `.env.example` contains a placeholder only. Updating this variable does not change the password inside an already initialized MySQL data volume.

Open [http://localhost:3000](http://localhost:3000). The API is available at [http://localhost:8080/api/questions](http://localhost:8080/api/questions).

Stop the application with `Ctrl+C`, then run:

```powershell
docker compose down
```

MySQL data persists in the `mysql_data` volume. To remove the database and all saved submissions as well:

```powershell
docker compose down --volumes
```

The credentials in `.env.example` are for local development only. Change them before exposing the application beyond a trusted local machine.

## Local development

Start MySQL and the execution service using Compose, then run backend and frontend from separate PowerShell windows:

```powershell
Set-Location .\finalProject
docker compose up --build mysql java-sandbox-image code-execution-service
```

```powershell
Set-Location .\finalProject\backend
mvn spring-boot:run
```

```powershell
Set-Location .\finalProject\frontend
npm install
npm run dev
```

The Vite development server uses the backend at `http://localhost:8080`; see the frontend README/configuration for its proxy settings.

## API

All API requests use JSON.

| Method | Path | Purpose |
| --- | --- | --- |
| `POST` | `/api/auth/register` | Create a student account and sign in. |
| `POST` | `/api/auth/login` | Sign into an existing account. |
| `GET` | `/api/auth/me` | Get the current signed-in profile. |
| `POST` | `/api/auth/logout` | Revoke the current session. |
| `GET` | `/api/questions` | List the five public question descriptions and starter programs. |
| `GET` | `/api/questions/{id}` | Fetch one public question. |
| `POST` | `/api/code/run` | Compile and run source against the provided sample input, or empty input if omitted. |
| `POST` | `/api/code/submit` | Execute exactly three hidden tests and persist the submission. |
| `GET` | `/api/me/progress` | Get this student's score and per-question attempt state. |
| `GET` | `/api/submissions/{id}` | Retrieve this student's saved submission. |

Run and submit requests use `{ "questionId": 1, "sourceCode": "..." }`. Run, submit, profile, score, and submission history endpoints require login. Detailed request validation, response DTOs, and error formats are in [API.md](API.md).

See [API.md](API.md) for complete endpoint examples and response shapes.

## Execution isolation

The backend sends source and input to the private execution service; it never compiles or runs student code itself. The execution service starts a fresh container for each run, with no network, an unprivileged user, read-only root filesystem, a temporary working directory, strict CPU/memory/process limits, and a five-second execution deadline. The sandbox container is never given the Docker socket. Only the trusted execution orchestrator communicates with the Docker daemon in order to create and remove sandboxes.

The Docker socket mount grants the execution orchestrator control of the local Docker daemon. Run this stack only on a trusted development machine, and do not expose the Docker daemon or the execution service to untrusted networks.

## Kubernetes MySQL credentials

The Kubernetes Secret `mysql-secret` in namespace `codeassess`, key `root-password`, is the password source for both the MySQL StatefulSet and the Spring Boot backend. The backend JDBC URL is `jdbc:mysql://mysql-primary:3306/codeassess`, and its username is `root`. The local secret manifest `k8s/mysql-secret.yaml` is intentionally excluded from Git; `k8s/mysql-secret.yaml.example` is a placeholder template and must not be applied.

The repository contains both a standalone `k8s/mysql.yaml` Deployment using `emptyDir` and a PVC-backed `mysql` StatefulSet in `k8s/mysql-cluster.yaml`. A read-only inspection of the current cluster showed `mysql-primary` selecting the standalone Deployment's `mysql-role=standalone` pods, while the cluster manifest would select the StatefulSet primary. These are distinct possible data stores. Do not apply the MySQL cluster manifest or change storage/routing until you have selected the authoritative database and backed up the other; this password cleanup does not alter either workload, service, pod, PVC, or database.

To build and roll out only the backend image/configuration in the existing Minikube cluster (without applying MySQL manifests):

```powershell
Set-Location .\finalProject
docker build -t finalproject-backend:mysql-password-config .\backend
minikube image load finalproject-backend:mysql-password-config
kubectl apply -n codeassess -f .\k8s\backend.yaml
kubectl rollout status deployment/backend -n codeassess
```
