# Production-Rule Course Recommender AI Agent (Group 15)

A plain-Java, forward-chaining production-rule AI agent with **separate Student and Admin portals**, **adaptive Skill Assessments**, **student password reset**, and a **console CLI**. Built with Java 17+ only—no Maven, no external libraries, and no database.

## Prerequisites
- Java JDK 17 or higher (`javac` and `java` available in `PATH`)

## Project Structure
- `defaults/` — Bundled default `courses.csv`, `rules.txt`, `questions.csv`, and `careers.csv` automatically copied into `DATA_DIR` on first startup if empty
- `data/` — Active data directory (`DATA_DIR`, default `data`) storing knowledge base files and runtime CSVs (`users.csv`, `history.csv`, `assessments.csv`, `reset_tokens.csv`)
- `data/email.properties.example` — Template for local Gmail SMTP configuration
- `src/model/`, `src/engine/`, `src/kb/`, `src/agent/` — Core production-rule engine & CLI agent
- `src/web/` — `WebServer`, `AuthService`, `SessionManager`, `DataStore`, `MailService`, `SkillAssessmentService`, `PublicHandler`, `StudentHandler`, `AssessmentHandler`, `AdminHandler`, `HtmlTemplates`, `HttpUtils`
- `src/Main.java` — Console CLI entry point
- `src/test/TestRunner.java` — Unit & web integration test suite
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
- **Admin Login:** `/admin/login` (email: `admin@group15.com`; change password anytime in Admin Settings)

## Configure Gmail SMTP for Forgot Password (Optional)
If `data/email.properties` is missing or placeholder values are left unchanged, reset links are safely printed to the server console (`DEV MODE: reset link for <email>: <link>`). To send real emails locally via Gmail SMTP (`smtp.gmail.com:465`):
1. Enable **2-Step Verification** on your Google account.
2. Go to **Google Account → Security → App passwords** and create a 16-character App Password for "Mail".
3. Copy `data/email.properties.example` to `data/email.properties`:
   ```powershell
   Copy-Item data\email.properties.example data\email.properties
   ```
4. Edit `data/email.properties` and enter your own Gmail address (`smtp.username`) and 16-character App Password (`smtp.password`).
5. **Security Warning:** `data/email.properties`, `data/users.csv`, `data/reset_tokens.csv`, `data/history.csv`, and `data/assessments.csv` are listed in `.gitignore`. **Never commit real credentials or user data.**

## Run the Console (CLI) Application
```powershell
java -cp out Main
```

## Run All Tests
```powershell
java -cp out test.TestRunner
```
