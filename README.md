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
Copy-Item .env.example .env
docker compose up --build
```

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
