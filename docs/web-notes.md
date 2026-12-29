# Web Extension, Auth & Skill Assessment Notes

## 1. Separate Student & Admin Authentication Flow
- **Landing Page (`/`)**: Presents two separate cards: **Student Login / Register** and **Admin Login**.
- **Student Portal (`/student/login`, `/student/register`)**:
  - Students self-register with name, email, and an 8+ character password (with confirmation).
  - Passwords are hashed using `SHA-256` with a random 16-byte `SecureRandom` salt (`saltHex:hashHex`).
  - Only `role=STUDENT` and `enabled=true` accounts can log in at `/student/login`; admin accounts are rejected with a generic `"Invalid email or password."` message.
- **Admin Portal (`/admin/login` only)**:
  - No public admin registration route exists (`/admin/register` returns `404`).
  - Default admin (`admin@group15.com` / `Admin@123`) is seeded in `data/users.csv` on first run and printed to the console.
  - Only `role=ADMIN` accounts can log in at `/admin/login`.
- **Sessions & Lockout**:
  - Successful login sets a random `HttpOnly; SameSite=Lax` cookie (`SESSION_ID`) stored in server RAM (`SessionManager`) with a **30-minute idle timeout**.
  - After **5 failed login attempts** for an email, logins for that email are locked for **1 minute** (`429`).
  - Unauthenticated requests to `/admin/*` redirect to `/admin/login`; unauthenticated requests to `/student/*` redirect to `/student/login`; students accessing `/admin/*` receive `403 Access Denied`.

## 2. Student Forgot-Password Flow (`MailService`)
1. On `/student/forgot`, a student enters their email. The server always responds with `"If this email is registered, a password reset link has been sent."` (never revealing account existence).
2. Requests are rate-limited to **3 per email per hour**. Admin accounts cannot be reset via email.
3. For active student accounts, `AuthService` generates a **32-byte `SecureRandom` URL-safe token**, stores only its **SHA-256 hash** with a **15-minute expiry** in `data/reset_tokens.csv`, and sends the link `<base.url>/student/reset?token=<rawToken>` on a background thread.
4. `MailService` sends an HTTPS `POST` to `https://api.brevo.com/v3/smtp/email` using Java 17's `java.net.http.HttpClient` and environment variables (`BREVO_API_KEY`, `MAIL_FROM`, `FROM_NAME`, `BASE_URL`). If `BREVO_API_KEY` or `MAIL_FROM` is unset or sending fails, it prints `DEV MODE: reset link for <email>: <link>` to the console instead of crashing.
5. On `/student/reset`, once the token is verified (exists, unused, not expired), the new password is hashed, the token is marked `used=true`, all active sessions for that student are invalidated, and an optional confirmation email is sent.

## 3. Admin Dashboard Features (Distinct Emerald/Teal Theme)
- **Overview (`/admin`)**: Displays counts (students, courses, rules, questions, assessments taken, recommendation runs), average score per skill, most popular skills, and the **5 most recently registered students**.
- **Manage Courses (`/admin/courses`)**: Searchable table with add, edit, and delete (`data/courses.csv`).
- **Manage Rules (`/admin/rules`)**: Readable IF-THEN table and structured form builder rejecting malformed or duplicate rules (`data/rules.txt`).
- **Question Bank (`/admin/questions`)**: Filter by skill and difficulty; add, edit, delete with 4-option validation (`data/questions.csv`).
- **Manage Careers (`/admin/careers`)**: Edit required skills and minimum proficiency levels (`data/careers.csv`).
- **View Students (`/admin/students`, `/admin/students/detail`)**: Lists registration dates, verified skills, and full histories; supports disabling/enabling or deleting students.
- **Admin Settings (`/admin/settings`)**: Change current admin password (requires current password) and create additional admin accounts.
- **Safety UX**: Every delete routes through `/admin/confirm-delete` first, all changes reload the knowledge base immediately, and flash messages confirm actions.

## 4. Security Disclaimer (Educational Design)
This authentication, reset, and session system is designed for a 5th-semester college assessment and viva demonstration. **It is not production-grade security**: it runs over plain HTTP (not HTTPS/TLS), keeps sessions in RAM, stores records in CSV files rather than an ACID database, and omits CSRF tokens.
