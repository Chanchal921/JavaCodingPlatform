# CodeAssess REST API

The API uses JSON and returns the public question data, execution results, and sanitized submission records. Hidden test-case inputs and expected outputs are never returned.

## Accounts and sessions

Accounts are stored in MySQL. Passwords are BCrypt-hashed, and successful registration/login sets a 30-day, HttpOnly, SameSite=Lax session cookie. The browser does not store or receive the raw session token.

### `POST /api/auth/register`

```json
{
  "displayName": "Alex Morgan",
  "email": "alex@example.com",
  "password": "at-least-8-characters"
}
```

Returns the account `{ "id": 1, "displayName": "Alex Morgan", "email": "alex@example.com" }` and sets the session cookie. Duplicate email returns `409`; passwords must be 8–72 UTF-8 bytes.

### `POST /api/auth/login`

```json
{
  "email": "alex@example.com",
  "password": "at-least-8-characters"
}
```

Returns the account profile and sets the session cookie. Invalid credentials return `401`.

### `GET /api/auth/me`

Returns the signed-in account profile. Requires a valid session cookie.

### `POST /api/auth/logout`

Revokes the current session and clears the cookie.

## Questions

### `GET /api/questions`

Returns the five questions in ascending ID order.

```json
[
  {
    "id": 1,
    "title": "Two Sum",
    "description": "Problem description",
    "difficulty": "Easy",
    "inputFormat": "Input format",
    "outputFormat": "Output format",
    "constraints": "Constraints",
    "starterCode": "public class Main { ... }",
    "sampleInput": "4\n2 7 11 15\n9\n",
    "sampleOutput": "0 1\n"
  }
]
```

### `GET /api/questions/{id}`

Returns one question in the same public DTO shape. Returns `404` if the question does not exist.

## Run code

### `POST /api/code/run`

```json
{
  "questionId": 1,
  "sourceCode": "public class Main { ... }",
  "input": "4\n2 7 11 15\n9\n"
}
```

`input` is optional. If omitted, the backend uses the selected question's sample input.

Response:

```json
{
  "compilationStatus": "SUCCESS",
  "executionStatus": "COMPLETED",
  "stdout": "0 1",
  "stderr": "",
  "executionTimeMs": 184,
  "exitCode": 0
}
```

Compilation failure uses `compilationStatus: "FAILED"` and `executionStatus: "NOT_RUN"`, with compiler diagnostics in `stderr`.

## Submit code

### `POST /api/code/submit`

```json
{
  "questionId": 1,
  "sourceCode": "public class Main { ... }"
}
```

The backend loads exactly three hidden test cases, runs them independently, compares normalized stdout with server-side expected output, and persists the submission.

Response:

```json
{
  "id": 12,
  "status": "ACCEPTED",
  "totalTestCases": 3,
  "passedTestCases": 3,
  "failedTestCases": 0,
  "compilationStatus": "SUCCESS",
  "executionStatus": "COMPLETED",
  "executionTimeMs": 520,
  "results": [
    {
      "testCaseNumber": 1,
      "status": "PASSED",
      "stdout": "0 1",
      "stderr": ""
    }
  ]
}
```

Possible submission statuses include `ACCEPTED`, `WRONG_ANSWER`, `COMPILATION_ERROR`, and `TIME_LIMIT_EXCEEDED`.

Submission results are tied to the signed-in account. Compilation errors and wrong answers are saved as attempts, too.

### `GET /api/me/progress`

Returns the signed-in user's score, attempts, latest status, and solved state per question:

```json
{
  "score": 20,
  "maxScore": 100,
  "solvedQuestions": 1,
  "totalQuestions": 5,
  "totalSubmissions": 2,
  "questions": [
    {
      "questionId": 1,
      "title": "Two Sum",
      "solved": true,
      "attempts": 1,
      "bestPassedTests": 3,
      "latestStatus": "ACCEPTED"
    }
  ]
}
```

Each of the five questions is worth 20 points after an `ACCEPTED` submission. Progress and saved submissions are scoped to the current account; trying to fetch another account's submission returns `404`.

### `GET /api/submissions/{id}`

Returns the persisted, sanitized submission response. It does not include source-code hidden test inputs or expected outputs.

## Validation errors

Invalid request bodies return HTTP `400` with:

```json
{
  "timestamp": "2026-12-21T00:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Request validation failed",
  "fields": {
    "sourceCode": "must not be blank"
  }
}
```
