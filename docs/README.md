# Production-Rule Course Recommender AI Agent (Group 15)

A plain-Java, forward-chaining production-rule AI agent with **separate Student and Admin portals**, **adaptive Skill Assessments**, **student password reset**, and a **console CLI**. Built with Java 17+ only—no Maven, no external libraries, and no database.

## Prerequisites
- Java JDK 17 or higher (`javac` and `java` available in `PATH`)
- Optional for container deployment: Docker

## Project Structure
- `defaults/` — Bundled default `courses.csv`, `rules.txt`, `questions.csv`, and `careers.csv` automatically copied into `DATA_DIR` on first startup if empty
- `data/` — Active data directory (`DATA_DIR`, default `data`) storing knowledge base files and runtime CSVs (`users.csv`, `history.csv`, `assessments.csv`, `reset_tokens.csv`)
- `data/email.properties.example` — Optional local template for `from.name` and `base.url`
- `src/model/`, `src/engine/`, `src/kb/`, `src/agent/` — Core production-rule engine & CLI agent
- `src/web/` — `WebServer`, `AuthService`, `SessionManager`, `DataStore`, `MailService`, `SkillAssessmentService`, `PublicHandler`, `StudentHandler`, `AssessmentHandler`, `AdminHandler`, `HtmlTemplates`, `HttpUtils`
- `src/Main.java` — Console CLI entry point
- `src/test/TestRunner.java` — Unit & web integration test suite
- `Dockerfile`, `.dockerignore`, `.gitignore` — Container and repo hygiene configuration
- `docs/` — `design.md`, `viva-questions.md`, `web-notes.md`

## Compile (PowerShell)
From `c:\Users\dell\Desktop\AI Project`:
```powershell
javac -d out src\Main.java src\model\*.java src\engine\*.java src\kb\*.java src\agent\*.java src\web\*.java src\test\*.java
```

## Run Locally (Port 8080)
```powershell
java -cp out web.WebServer
```
Then open `http://localhost:8080` in your browser:
- **Health Check:** `GET http://localhost:8080/health` → `200 OK`
- **Student Login / Register:** `/student/login` and `/student/register` (forgot password at `/student/forgot`)
- **Admin Login:** `/admin/login` (no public admin registration exists)
- **Seeded Default Admin (when `ADMIN_PASSWORD` is unset):** `admin@group15.com` / `Admin@123`

## Deployment & Environment Variables
The server binds to `0.0.0.0` and supports the following environment variables for Render / cloud / Docker deployment:

| Variable | Default | Purpose |
| :--- | :--- | :--- |
| `PORT` | `8080` | HTTP port to listen on |
| `DATA_DIR` | `data` | Directory for CSV/rule files (auto-seeded from `defaults/` if empty) |
| `ADMIN_PASSWORD` | `Admin@123` | Initial password for seeded `admin@group15.com` (never printed to console when set) |
| `BREVO_API_KEY` | *(empty)* | Brevo transactional email API key (`https://api.brevo.com/v3/smtp/email`) |
| `MAIL_FROM` | *(empty)* | Verified sender email address for Brevo |
| `FROM_NAME` | `CourseAI Recommender` | Sender display name on outgoing emails |
| `BASE_URL` | `http://localhost:8080` | Public base URL used in password-reset links |

### Run with Docker
```powershell
docker build -t course-recommender .
docker run -p 8080:8080 -e ADMIN_PASSWORD="StrongPassword@123" course-recommender
```
To persist data across container restarts, mount a volume to `/app/data` and pass `-e DATA_DIR=/app/data`:
```powershell
docker run -p 8080:8080 -v course_data:/app/data -e DATA_DIR=/app/data -e ADMIN_PASSWORD="StrongPassword@123" course-recommender
```

## Configure Brevo Email for Forgot Password (Render / HTTPS)
Because Render's free plan blocks outbound SMTP ports, `MailService` sends emails over **HTTPS** (`POST https://api.brevo.com/v3/smtp/email`) using Java 17's built-in `HttpClient`. If `BREVO_API_KEY` or `MAIL_FROM` is unset, reset links are safely printed to the server console (`DEV MODE: reset link for <email>: <link>`).

1. Create a free account at [Brevo](https://www.brevo.com) and verify a sender email address under **Senders, Domains & Dedicated IPs**.
2. Generate an API key under **SMTP & API → API Keys**.
3. Set these environment variables (e.g., in Render Dashboard → **Environment** or local PowerShell):
   ```powershell
   $env:BREVO_API_KEY = "your-brevo-api-key"
   $env:MAIL_FROM = "your-verified-sender@example.com"
   $env:FROM_NAME = "CourseAI Recommender"
   $env:BASE_URL = "https://your-app.onrender.com"
   ```
4. **Security Warning:** `data/email.properties`, `data/users.csv`, `data/reset_tokens.csv`, `data/history.csv`, and `data/assessments.csv` are excluded in `.gitignore` and `.dockerignore`. **Never commit or hardcode real API keys, passwords, or user data.**

## Run the Console (CLI) Application
```powershell
java -cp out Main
```

## Run All Tests
```powershell
java -cp out test.TestRunner
```
