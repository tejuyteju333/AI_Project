# Production-Rule Course Recommender AI Agent (Group 15)

A plain-Java, forward-chaining production-rule AI agent with **separate Student and Admin portals**, **adaptive Skill Assessments**, **student password reset**, and a **console CLI**. Built with Java 17+ only—no Maven, no external libraries, and no database.

## Prerequisites
- Java JDK 17 or higher (`javac` and `java` available in `PATH`)
- Optional for container deployment: Docker

## Project Structure
- `defaults/` — Bundled default `courses.csv`, `rules.txt`, `questions.csv`, and `careers.csv` automatically copied into `DATA_DIR` on first startup if empty
- `data/` — Active data directory (`DATA_DIR`, default `data`) storing knowledge base files and runtime CSVs (`users.csv`, `history.csv`, `assessments.csv`, `reset_tokens.csv`)
- `data/email.properties.example` — Template for Gmail SMTP configuration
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
The server binds to `0.0.0.0` and supports the following environment variables for cloud/Docker deployment:

| Variable | Default | Purpose |
| :--- | :--- | :--- |
| `PORT` | `8080` | HTTP port to listen on |
| `DATA_DIR` | `data` | Directory for CSV/rule files (auto-seeded from `defaults/` if empty) |
| `ADMIN_PASSWORD` | `Admin@123` | Initial password for seeded `admin@group15.com` (never printed to console when set) |
| `BASE_URL` | `http://localhost:8080` | Public base URL used in password-reset links (overrides `email.properties`) |
| `SMTP_HOST` | `smtp.gmail.com` | SMTP server host (overrides `email.properties`) |
| `SMTP_PORT` | `465` | SMTP SSL port (overrides `email.properties`) |
| `SMTP_USERNAME` | *(empty)* | Gmail/SMTP username (overrides `email.properties`) |
| `SMTP_PASSWORD` | *(empty)* | Gmail App Password (overrides `email.properties`) |
| `FROM_NAME` | `CourseAI Recommender` | Display name on outgoing emails (overrides `email.properties`) |

### Run with Docker
```powershell
docker build -t course-recommender .
docker run -p 8080:8080 -e ADMIN_PASSWORD="StrongPassword@123" course-recommender
```
To persist data across container restarts, mount a volume to `/app/data` and pass `-e DATA_DIR=/app/data`:
```powershell
docker run -p 8080:8080 -v course_data:/app/data -e DATA_DIR=/app/data -e ADMIN_PASSWORD="StrongPassword@123" course-recommender
```

## Configure Gmail SMTP for Forgot Password (Optional)
In production, prefer setting `SMTP_USERNAME`, `SMTP_PASSWORD`, and `BASE_URL` as environment variables. For local testing via `data/email.properties`:
1. Enable **2-Step Verification** on your Google account.
2. Go to **Google Account → Security → App passwords** and create a 16-character App Password for "Mail".
3. Copy `data/email.properties.example` to `data/email.properties`:
   ```powershell
   Copy-Item data\email.properties.example data\email.properties
   ```
4. Edit `data/email.properties` with your Gmail address and 16-character App Password.
5. **Security Warning:** `data/email.properties`, `data/users.csv`, `data/reset_tokens.csv`, `data/history.csv`, and `data/assessments.csv` are excluded in `.gitignore` and `.dockerignore`. **Never commit or submit real email credentials or user data.**

## Run the Console (CLI) Application
```powershell
java -cp out Main
```

## Run All Tests
```powershell
java -cp out test.TestRunner
```
