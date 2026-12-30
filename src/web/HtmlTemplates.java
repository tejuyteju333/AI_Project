package web;

import engine.ExplanationFacility.TraceStep;
import engine.Rule;
import model.Course;
import model.Recommendation;
import model.StudentProfile;
import web.SkillAssessmentService.QuizAttempt;
import web.SkillAssessmentService.QuizQuestion;
import web.SkillAssessmentService.SkillGapItem;
import web.SkillAssessmentService.WrongAnswerDetail;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Generates escaped, responsive HTML pages with separate themes for Student and Admin portals.
 */
public class HtmlTemplates {

    private static final String BASE_CSS = """
        :root {
            --primary: #4f46e5; --primary-dark: #4338ca; --nav-bg: #0f172a;
            --bg: #f8fafc; --card: #ffffff; --text: #0f172a; --muted: #64748b; --border: #e2e8f0;
            --success-bg: #ecfdf5; --success-text: #065f46;
            --error-bg: #fef2f2; --error-text: #991b1b;
            --warn-bg: #fffbeb; --warn-text: #92400e;
        }
        body.admin-theme {
            --primary: #0f766e; --primary-dark: #115e59; --nav-bg: #064e3b; --bg: #f0fdf4;
        }
        * { box-sizing: border-box; }
        body { margin: 0; font-family: system-ui, -apple-system, Segoe UI, Roboto, sans-serif; background: var(--bg); color: var(--text); line-height: 1.5; }
        nav { background: var(--nav-bg); color: #fff; padding: 0.85rem 1.5rem; display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 1rem; }
        nav .brand { font-weight: 700; font-size: 1.15rem; color: #fff; text-decoration: none; }
        nav .links { display: flex; flex-wrap: wrap; gap: 0.65rem; align-items: center; }
        nav .links a { color: #cbd5e1; text-decoration: none; padding: 0.35rem 0.68rem; border-radius: 6px; font-size: 0.9rem; }
        nav .links a:hover { background: rgba(255,255,255,0.14); color: #fff; }
        .container { max-width: 1120px; margin: 1.75rem auto; padding: 0 1.25rem; }
        .card { background: var(--card); border: 1px solid var(--border); border-radius: 10px; padding: 1.35rem; margin-bottom: 1.25rem; box-shadow: 0 1px 3px rgba(15,23,42,0.06); }
        .hero { background: linear-gradient(135deg, #4f46e5, #0f172a); color: #fff; border-radius: 12px; padding: 2rem; margin-bottom: 1.5rem; }
        .hero h1 { margin-top: 0; font-size: 1.85rem; }
        .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(230px, 1fr)); gap: 1rem; }
        .grid-3 { display: grid; grid-template-columns: repeat(auto-fit, minmax(170px, 1fr)); gap: 0.75rem; }
        .stat-card { text-align: center; }
        .stat-num { font-size: 1.9rem; font-weight: 700; color: var(--primary); }
        .btn { display: inline-block; background: var(--primary); color: #fff; border: none; padding: 0.55rem 1.05rem; border-radius: 7px; font-size: 0.92rem; font-weight: 600; cursor: pointer; text-decoration: none; }
        .btn:hover { background: var(--primary-dark); }
        .btn-secondary { background: #334155; } .btn-secondary:hover { background: #1e293b; }
        .btn-danger { background: #dc2626; } .btn-danger:hover { background: #b91c1c; }
        .btn-sm { padding: 0.32rem 0.65rem; font-size: 0.82rem; }
        label { display: block; font-weight: 600; margin-top: 0.75rem; margin-bottom: 0.25rem; font-size: 0.9rem; }
        input[type=text], input[type=email], input[type=password], input[type=number], select, textarea {
            width: 100%; padding: 0.52rem 0.7rem; border: 1px solid var(--border); border-radius: 7px; font-size: 0.94rem; font-family: inherit; background: #fff;
        }
        .checkbox-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 0.45rem; margin-top: 0.4rem; padding: 0.75rem; border: 1px solid var(--border); border-radius: 8px; max-height: 280px; overflow-y: auto; background: #fcfcfd; }
        .checkbox-item { display: flex; align-items: center; gap: 0.45rem; font-weight: 400; margin: 0; font-size: 0.88rem; }
        .option-box { display: flex; align-items: flex-start; gap: 0.6rem; padding: 0.75rem 0.9rem; border: 1px solid var(--border); border-radius: 8px; margin-top: 0.55rem; cursor: pointer; font-weight: 400; }
        .option-box:hover { background: #f1f5f9; border-color: #cbd5e1; }
        .progress-track { width: 100%; height: 10px; background: #e2e8f0; border-radius: 999px; overflow: hidden; margin: 0.65rem 0 1rem; }
        .progress-fill { height: 100%; background: var(--primary); }
        table { width: 100%; border-collapse: collapse; margin-top: 0.5rem; font-size: 0.89rem; }
        th, td { text-align: left; padding: 0.65rem 0.75rem; border-bottom: 1px solid var(--border); vertical-align: top; }
        th { background: #f1f5f9; font-weight: 600; }
        .badge { display: inline-block; padding: 0.15rem 0.55rem; border-radius: 999px; font-size: 0.78rem; font-weight: 600; background: #e0e7ff; color: #3730a3; }
        .badge-good { background: var(--success-bg); color: var(--success-text); }
        .badge-warn { background: var(--warn-bg); color: var(--warn-text); }
        .badge-bad { background: var(--error-bg); color: var(--error-text); }
        .why-box { margin-top: 0.75rem; padding: 0.65rem 0.8rem; border-radius: 8px; background: #eef2ff; border-left: 4px solid var(--primary); font-size: 0.84rem; }
        .why-box ul { margin: 0.35rem 0 0; padding-left: 1.1rem; }
        .alert { padding: 0.8rem 1rem; border-radius: 8px; margin-bottom: 1rem; font-size: 0.92rem; }
        .alert-error { background: var(--error-bg); color: var(--error-text); border: 1px solid #fecaca; }
        .alert-success { background: var(--success-bg); color: var(--success-text); border: 1px solid #a7f3d0; }
        .cond-row { padding: 0.65rem; border: 1px solid var(--border); border-radius: 8px; background: #f8fafc; margin-top: 0.55rem; }
        .step-card { position: relative; border-top: 4px solid var(--primary); display: flex; flex-direction: column; justify-content: space-between; }
        .step-num { display: inline-block; font-size: 0.75rem; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; color: var(--primary); margin-bottom: 0.25rem; }
        .skill-row { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; padding: 0.5rem 0; border-bottom: 1px solid var(--border); }
        .skill-row:last-child { border-bottom: none; }
        .actions { display: flex; gap: 0.45rem; flex-wrap: wrap; align-items: center; }
        .muted { color: var(--muted); font-size: 0.9rem; }
        .pwd-wrap { position: relative; display: flex; align-items: center; }
        .pwd-wrap input { padding-right: 2.6rem; }
        .pwd-toggle { position: absolute; right: 0.45rem; background: none; border: none; cursor: pointer; padding: 0.25rem; display: flex; align-items: center; color: var(--muted); border-radius: 4px; }
        .pwd-toggle:hover { color: var(--text); }
    """;

    private static final String EYE_SVG =
            "<svg width='18' height='18' viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='2'>"
            + "<path d='M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z'/><circle cx='12' cy='12' r='3'/></svg>";

    private static final String PWD_SCRIPT =
            "<script>function togglePwd(btn){var inp=btn.previousElementSibling;var show=inp.type==='password';"
            + "inp.type=show?'text':'password';btn.setAttribute('aria-label',show?'Hide password':'Show password');"
            + "btn.setAttribute('title',show?'Hide password':'Show password');"
            + "btn.innerHTML=show?\"<svg width='18' height='18' viewBox='0 0 24 24' fill='none' stroke='currentColor' stroke-width='2'><path d='M17.94 17.94A10.94 10.94 0 0 1 12 20C5 20 1 12 1 12a21.8 21.8 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a21.8 21.8 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24'/><line x1='1' y1='1' x2='23' y2='23'/></svg>\":\""
            + EYE_SVG + "\";}</script>";

    private static final String NO_AUTO = "autocomplete='off' readonly onfocus=\"this.removeAttribute('readonly')\"";

    private static String passwordField(String id, String name, String label, String extraAttrs) {
        String idAttr = (id != null && !id.isEmpty()) ? " id='" + escapeHtml(id) + "'" : "";
        String forAttr = (id != null && !id.isEmpty()) ? " for='" + escapeHtml(id) + "'" : "";
        String extra = (extraAttrs != null && !extraAttrs.isEmpty()) ? " " + extraAttrs : "";
        return "<label" + forAttr + ">" + escapeHtml(label) + "</label>"
                + "<div class='pwd-wrap'><input" + idAttr + " type='password' name='" + escapeHtml(name) + "'" + extra + ">"
                + "<button type='button' class='pwd-toggle' onclick='togglePwd(this)' aria-label='Show password' title='Show password'>"
                + EYE_SVG + "</button></div>";
    }

    public static String escapeHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String urlEnc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }

    private static String studentLayout(String title, User user, String bodyHtml) {
        StringBuilder nav = new StringBuilder("<nav>");
        String brandHref = user == null ? "/" : "/student";
        nav.append("<a class='brand' href='").append(brandHref).append("'>CourseAI Recommender</a><div class='links'>");
        if (user == null) {
            nav.append("<a href='/'>Home</a>")
                    .append("<a href='/student/login'>Student Login</a>")
                    .append("<a href='/student/register'>Register</a>")
                    .append("<a href='/admin/login'>Admin Login</a>");
        } else {
            nav.append("<a href='/student'>Dashboard</a>")
                    .append("<a href='/student/assess'>Skill Assessment</a>")
                    .append("<a href='/student/recommend'>Recommend</a>")
                    .append("<a href='/student/history'>My History</a>")
                    .append("<a href='/courses'>Catalog</a>")
                    .append("<a href='/rules'>Rules</a>")
                    .append("<a href='/logout'>Logout (").append(escapeHtml(user.getName())).append(")</a>");
        }
        nav.append("</div></nav>");
        return "<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1.0'>"
                + "<title>" + escapeHtml(title) + " | CourseAI</title>"
                + "<style>" + BASE_CSS + "</style></head><body>"
                + nav + "<div class='container'>" + bodyHtml + "</div>" + PWD_SCRIPT + "</body></html>";
    }

    private static String adminLayout(String title, User admin, String bodyHtml) {
        StringBuilder nav = new StringBuilder("<nav>");
        nav.append("<a class='brand' href='").append(admin == null ? "/admin/login" : "/admin")
                .append("'>CourseAI Admin Console</a><div class='links'>");
        if (admin == null) {
            nav.append("<a href='/'>Home</a><a href='/student/login'>Student Portal</a><a href='/admin/login'>Admin Login</a>");
        } else {
            nav.append("<a href='/admin'>Overview</a>")
                    .append("<a href='/admin/courses'>Courses</a>")
                    .append("<a href='/admin/rules'>Rules</a>")
                    .append("<a href='/admin/questions'>Questions</a>")
                    .append("<a href='/admin/careers'>Careers</a>")
                    .append("<a href='/admin/students'>Students</a>")
                    .append("<a href='/admin/settings'>Settings</a>")
                    .append("<a href='/logout'>Logout (").append(escapeHtml(admin.getName())).append(")</a>");
        }
        nav.append("</div></nav>");
        return "<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'>"
                + "<meta name='viewport' content='width=device-width, initial-scale=1.0'>"
                + "<title>" + escapeHtml(title) + " | CourseAI Admin</title>"
                + "<style>" + BASE_CSS + "</style></head><body class='admin-theme'>"
                + nav + "<div class='container'>" + bodyHtml + "</div>" + PWD_SCRIPT + "</body></html>";
    }

    public static String renderHome(User user) {
        StringBuilder body = new StringBuilder();
        body.append("<div class='hero'><h1>Production-Rule Course Recommender &amp; Skill Assessment</h1>")
                .append("<p>Verify your CSE skills through adaptive MCQ assessments, compare against career requirements, ")
                .append("and get explainable IF-THEN course recommendations and a personalized learning roadmap.</p>");
        if (user != null) {
            body.append("<a class='btn' href='").append(user.isAdmin() ? "/admin" : "/student")
                    .append("'>Continue to Dashboard</a>");
        }
        body.append("</div>");

        body.append("<div class='grid'>")
                .append("<div class='card'><h2>Student Login / Register</h2>")
                .append("<p class='muted'>Take adaptive skill assessments, view skill gaps, and get AI course recommendations.</p>")
                .append("<div class='actions'><a class='btn' href='/student/login'>Student Login</a>")
                .append("<a class='btn btn-secondary' href='/student/register'>Register</a></div></div>")
                .append("<div class='card'><h2>Admin Login</h2>")
                .append("<p class='muted'>Manage courses, production rules, MCQ question bank, careers, and student accounts.</p>")
                .append("<div class='actions'><a class='btn btn-secondary' href='/admin/login'>Admin Login</a></div></div>")
                .append("</div>");
        return user != null && user.isAdmin()
                ? adminLayout("Home", user, body.toString())
                : studentLayout("Home", user, body.toString());
    }

    public static String renderStudentLogin(String error, String info) {
        StringBuilder body = new StringBuilder("<div class='card' style='max-width:460px;margin:2rem auto;'><h2>Student Login</h2>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");
        if (info != null && !info.isEmpty()) body.append("<div class='alert alert-success'>").append(escapeHtml(info)).append("</div>");
        body.append("<form method='post' action='/student/login' autocomplete='off'>")
                .append("<label for='student_email'>Email</label><input id='student_email' type='email' name='email' required value='' placeholder='student@college.edu' ").append(NO_AUTO).append(">")
                .append(passwordField("student_password", "password", "Password", "required value='' placeholder='Enter password' " + NO_AUTO))
                .append("<div style='margin-top:0.5rem;'><a href='/student/forgot' class='muted'>Forgot password?</a></div>")
                .append("<div style='margin-top:1.1rem;' class='actions'>")
                .append("<button class='btn' type='submit'>Sign In</button>")
                .append("<a class='btn btn-secondary' href='/student/register'>Register</a></div></form></div>");
        return studentLayout("Student Login", null, body.toString());
    }

    public static String renderStudentRegister(String error, String name, String email) {
        StringBuilder body = new StringBuilder("<div class='card' style='max-width:480px;margin:2rem auto;'><h2>Student Registration</h2>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");
        body.append("<form method='post' action='/student/register' autocomplete='off'>")
                .append("<label for='reg_name'>Full Name</label><input id='reg_name' type='text' name='name' required value='").append(escapeHtml(name)).append("'>")
                .append("<label for='reg_email'>Email</label><input id='reg_email' type='email' name='email' required value='").append(escapeHtml(email)).append("' ").append(NO_AUTO).append(">")
                .append(passwordField("reg_password", "password", "Password (min 8 chars)", "required minlength='8' autocomplete='new-password' readonly onfocus=\"this.removeAttribute('readonly')\""))
                .append(passwordField("reg_confirm", "confirmPassword", "Confirm Password", "required minlength='8' autocomplete='new-password' readonly onfocus=\"this.removeAttribute('readonly')\""))
                .append("<div style='margin-top:1.1rem;' class='actions'>")
                .append("<button class='btn' type='submit'>Create Student Account</button>")
                .append("<a class='btn btn-secondary' href='/student/login'>Back to Login</a></div></form></div>");
        return studentLayout("Student Registration", null, body.toString());
    }

    public static String renderForgotPassword(String message) {
        StringBuilder body = new StringBuilder("<div class='card' style='max-width:460px;margin:2rem auto;'><h2>Forgot Password</h2>");
        if (message != null && !message.isEmpty()) {
            body.append("<div class='alert alert-success'>").append(escapeHtml(message)).append("</div>");
        } else {
            body.append("<p class='muted'>Enter your registered student email address to receive a 15-minute password reset link.</p>");
        }
        body.append("<form method='post' action='/student/forgot' autocomplete='off'>")
                .append("<label for='forgot_email'>Student Email</label><input id='forgot_email' type='email' name='email' required placeholder='student@college.edu' ").append(NO_AUTO).append(">")
                .append("<div style='margin-top:1.1rem;' class='actions'>")
                .append("<button class='btn' type='submit'>Send Reset Link</button>")
                .append("<a class='btn btn-secondary' href='/student/login'>Back to Login</a></div></form></div>");
        return studentLayout("Forgot Password", null, body.toString());
    }

    public static String renderResetPassword(String token, String error) {
        StringBuilder body = new StringBuilder("<div class='card' style='max-width:460px;margin:2rem auto;'><h2>Reset Password</h2>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");
        body.append("<form method='post' action='/student/reset'>")
                .append("<input type='hidden' name='token' value='").append(escapeHtml(token)).append("'>")
                .append(passwordField("newPassword", "newPassword", "New Password (min 8 chars)", "required minlength='8'"))
                .append(passwordField("confirmPassword", "confirmPassword", "Confirm Password", "required minlength='8'"))
                .append("<div style='margin-top:1.1rem;' class='actions'>")
                .append("<button class='btn' type='submit'>Update Password</button></div></form></div>");
        return studentLayout("Reset Password", null, body.toString());
    }

    public static String renderResetError(String error) {
        String body = "<div class='card' style='max-width:500px;margin:2rem auto;'><h2>Invalid or Expired Reset Link</h2>"
                + "<div class='alert alert-error'>" + escapeHtml(error) + "</div>"
                + "<div class='actions'><a class='btn' href='/student/forgot'>Request New Link</a>"
                + "<a class='btn btn-secondary' href='/student/login'>Back to Login</a></div></div>";
        return studentLayout("Reset Link Error", null, body);
    }

    public static String renderAdminLogin(String error) {
        StringBuilder body = new StringBuilder("<div class='card' style='max-width:460px;margin:2rem auto;'><h2>Admin Console Login</h2>")
                .append("<p class='muted'>Authorized administrators only.</p>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");
        body.append("<form method='post' action='/admin/login' autocomplete='off'>")
                .append("<label for='admin_email'>Admin Email</label><input id='admin_email' type='email' name='email' required value='' placeholder='yhsahana2006@gmail.com' ").append(NO_AUTO).append(">")
                .append(passwordField("admin_password", "password", "Password", "required value='' placeholder='Enter password' " + NO_AUTO))
                .append("<div style='margin-top:1.1rem;' class='actions'>")
                .append("<button class='btn' type='submit'>Sign In to Admin</button>")
                .append("<a class='btn btn-secondary' href='/'>Home</a></div></form></div>");
        return adminLayout("Admin Login", null, body.toString());
    }

    public static String renderForbidden(User user) {
        String body = "<div class='card'><h2>403 - Access Denied</h2>"
                + "<div class='alert alert-error'>You do not have permission to view this page.</div>"
                + "<a class='btn' href='" + (user != null && user.isAdmin() ? "/admin" : "/student")
                + "'>Return to Dashboard</a></div>";
        return user != null && user.isAdmin()
                ? adminLayout("Access Denied", user, body)
                : studentLayout("Access Denied", user, body);
    }

    public static String renderNotFound(User user) {
        String body = "<div class='card'><h2>404 - Page Not Found</h2>"
                + "<p class='muted'>The requested page does not exist.</p>"
                + "<a class='btn' href='/'>Go Home</a></div>";
        return user != null && user.isAdmin()
                ? adminLayout("Not Found", user, body)
                : studentLayout("Not Found", user, body);
    }

    // --- Student Pages ---
    public static String renderStudentDashboard(User user, int courseCount, int ruleCount,
                                                List<AssessmentAttempt> attempts, List<HistoryEntry> history,
                                                Map<String, String> verifiedSkills, List<CareerRequirement> careers) {
        int totalSkills = SkillAssessmentService.ALL_SKILLS.size();
        int completedCount = verifiedSkills.size();
        int pendingCount = Math.max(0, totalSkills - completedCount);
        int pct = totalSkills == 0 ? 0 : (int) Math.round((completedCount * 100.0) / totalSkills);

        StringBuilder body = new StringBuilder();

        // Hero banner with Quick Recommender & Skills and Career Form
        body.append("<div class='hero'>")
                .append("<h1 style='margin-bottom:0.35rem;'>Welcome back, ").append(escapeHtml(user.getName())).append("!</h1>")
                .append("<p style='margin:0 0 1.1rem;opacity:0.92;'>Verify your skills with short MCQ tests or get course recommendations across ")
                .append(courseCount).append(" courses and ").append(ruleCount).append(" rules.</p>")
                .append("<div class='actions'>")
                .append("<a class='btn' style='background:#ffffff;color:#3730a3;' href='/student/assess'>Start Skill Assessment</a>")
                .append("<a class='btn' style='background:rgba(255,255,255,0.16);border:1px solid rgba(255,255,255,0.35);' href='/student/skills-form'>Skills &amp; Career Form</a>")
                .append("<a class='btn' style='background:rgba(255,255,255,0.16);border:1px solid rgba(255,255,255,0.35);' href='/student/recommend'>Quick Recommender</a>")
                .append("</div></div>");

        // Compact test progress: Tests Taken vs Still Pending
        body.append("<div class='grid' style='margin-bottom:1.25rem;'>")
                .append("<div class='card stat-card' style='margin-bottom:0;'><div class='stat-num'>")
                .append(completedCount).append(" / ").append(totalSkills)
                .append("</div><div class='muted'>Skill Tests Taken (").append(attempts.size()).append(" total attempts)</div></div>")
                .append("<div class='card stat-card' style='margin-bottom:0;'><div class='stat-num'>")
                .append(pendingCount)
                .append("</div><div class='muted'>Tests Still Pending</div></div>")
                .append("</div>");

        // Skill list showing Completed vs Pending with quick Test / Retake action
        body.append("<div class='card'><div class='actions' style='justify-content:space-between;'>")
                .append("<h3 style='margin:0;'>Skill Assessment Status (").append(pct).append("% Complete)</h3>")
                .append("<a class='muted' href='/student/history'>My History (").append(history.size()).append(" runs) &rarr;</a></div>")
                .append("<div class='progress-track'><div class='progress-fill' style='width:").append(pct).append("%;'></div></div>")
                .append("<div class='grid'>");
        for (String skill : SkillAssessmentService.ALL_SKILLS) {
            String lvl = verifiedSkills.get(skill);
            body.append("<div class='cond-row' style='margin-top:0;display:flex;justify-content:space-between;align-items:center;gap:0.5rem;'>")
                    .append("<div><strong>").append(escapeHtml(skill)).append("</strong><br>");
            if (lvl == null) {
                body.append("<span class='badge badge-warn'>Pending</span></div>")
                        .append("<a class='btn btn-sm' href='/student/assess/retake?skill=").append(urlEnc(skill)).append("'>Take Test</a>");
            } else {
                String cls = "Advanced".equals(lvl) ? "badge-good" : ("Intermediate".equals(lvl) ? "badge" : "badge-warn");
                body.append("<span class='badge ").append(cls).append("'>").append(escapeHtml(lvl)).append("</span></div>")
                        .append("<a class='btn btn-sm btn-secondary' href='/student/assess/retake?skill=").append(urlEnc(skill)).append("'>Retake</a>");
            }
            body.append("</div>");
        }
        body.append("</div></div>");

        return studentLayout("Student Dashboard", user, body.toString());
    }

    public static String renderAssessProfile(User user, String error) {
        StringBuilder body = new StringBuilder("<div class='card' style='max-width:560px;margin:1rem auto;'>")
                .append("<h2>Step 1: Basic Academic Profile</h2>")
                .append("<p class='muted'>Your semester, CGPA, and self-declared level tune the difficulty of your skill tests.</p>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");
        body.append("<form method='post' action='/student/assess'>")
                .append("<label for='semester'>Current Semester (1-8)</label>")
                .append("<input id='semester' type='number' name='semester' min='1' max='8' value='5' required>")
                .append("<label for='cgpa'>Current CGPA (0.0-10.0)</label>")
                .append("<input id='cgpa' type='number' name='cgpa' min='0' max='10' step='0.01' value='7.5' required>")
                .append("<label for='declaredLevel'>Self-Declared Overall Level</label>")
                .append("<select id='declaredLevel' name='declaredLevel'>")
                .append("<option value='Beginner'>Beginner</option>")
                .append("<option value='Intermediate' selected>Intermediate</option>")
                .append("<option value='Advanced'>Advanced</option></select>")
                .append("<div style='margin-top:1.1rem;'><button class='btn' type='submit'>Continue to Skill Selection</button></div>")
                .append("</form></div>");
        return studentLayout("Skill Assessment - Profile", user, body.toString());
    }

    public static String renderSkillSelect(User user, String error) {
        StringBuilder body = new StringBuilder("<div class='card' style='max-width:680px;margin:1rem auto;'>")
                .append("<h2>Step 2: Select Skills You Know</h2>")
                .append("<p class='muted'>You will take a 10-question MCQ assessment for each selected skill to verify your level.</p>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");
        body.append("<form method='post' action='/student/assess/skills'><div class='checkbox-grid'>");
        for (String skill : SkillAssessmentService.ALL_SKILLS) {
            body.append("<label class='checkbox-item'><input type='checkbox' name='skills' value='")
                    .append(escapeHtml(skill)).append("'> ").append(escapeHtml(skill)).append("</label>");
        }
        body.append("</div><label class='checkbox-item' style='margin-top:0.9rem;'>")
                .append("<input type='checkbox' name='timerEnabled' value='1' checked> Enable 15-minute countdown timer per test (auto-submits when time is up)")
                .append("</label><div style='margin-top:1.1rem;' class='actions'>")
                .append("<button class='btn' type='submit'>Start Skill Tests</button>")
                .append("<a class='btn btn-secondary' href='/student/skills-form'>Skip Tests &amp; Go to Skills Form</a>")
                .append("</div></form></div>");
        return studentLayout("Select Skills", user, body.toString());
    }

    public static String renderQuizQuestion(User user, QuizAttempt attempt, int qIdx) {
        int total = attempt.getQuestions().size();
        QuizQuestion qq = attempt.getQuestions().get(qIdx);
        Integer savedChoice = attempt.getAnswer(qIdx);
        int pct = (int) Math.round(((qIdx + 1) * 100.0) / Math.max(1, total));

        StringBuilder body = new StringBuilder("<div class='card' style='max-width:740px;margin:1rem auto;'>");
        body.append("<div class='actions' style='justify-content:space-between;'>")
                .append("<h2 style='margin:0;'>Skill Test: ").append(escapeHtml(attempt.getSkill())).append("</h2>")
                .append("<div class='actions'><span class='badge'>Question ").append(qIdx + 1).append(" of ").append(total).append("</span>");
        if (attempt.isTimerEnabled()) body.append("<span id='timerBadge' class='badge badge-warn'>Time left: --:--</span>");
        body.append("</div></div>");
        body.append("<div class='progress-track'><div class='progress-fill' style='width:").append(pct).append("%;'></div></div>");
        body.append("<p class='muted' style='margin:0;'>Difficulty: ").append(escapeHtml(qq.getSource().getDifficulty())).append("</p>");
        body.append("<h3 style='margin-top:0.35rem;'>").append(escapeHtml(qq.getSource().getQuestionText())).append("</h3>");

        body.append("<form id='quizForm' method='post' action='/student/assess/quiz'>")
                .append("<input type='hidden' name='q' value='").append(qIdx).append("'>");
        List<String> opts = qq.getShuffledOptions();
        for (int i = 0; i < opts.size(); i++) {
            String checked = (savedChoice != null && savedChoice == i) ? " checked" : "";
            body.append("<label class='option-box'><input type='radio' name='choice' value='").append(i).append("'").append(checked).append("> ")
                    .append("<span>").append(escapeHtml(opts.get(i))).append("</span></label>");
        }
        body.append("<div style='margin-top:1.25rem;justify-content:space-between;' class='actions'><div>");
        if (qIdx > 0) body.append("<button class='btn btn-secondary' type='submit' name='nav' value='prev'>&larr; Previous</button>");
        body.append("</div><div class='actions'>");
        if (qIdx + 1 < total) body.append("<button class='btn' type='submit' name='nav' value='next'>Next &rarr;</button>");
        else body.append("<button class='btn' type='submit' name='nav' value='confirm'>Review &amp; Submit</button>");
        body.append("</div></div></form></div>");

        if (attempt.isTimerEnabled()) {
            long remSec = attempt.getRemainingSeconds();
            body.append("<script>(function(){var rem=").append(remSec)
                    .append(";var el=document.getElementById('timerBadge');function tick(){var m=Math.floor(rem/60),s=rem%60;")
                    .append("el.textContent='Time left: '+String(m).padStart(2,'0')+':'+String(s).padStart(2,'0');")
                    .append("if(rem<=0){var f=document.getElementById('quizForm');var inp=document.createElement('input');")
                    .append("inp.type='hidden';inp.name='nav';inp.value='autosubmit';f.appendChild(inp);f.submit();return;}rem--;setTimeout(tick,1000);}tick();})();</script>");
        }
        return studentLayout(attempt.getSkill() + " Quiz", user, body.toString());
    }

    public static String renderSubmitConfirm(User user, QuizAttempt attempt) {
        int total = attempt.getQuestions().size();
        int answered = attempt.getAnsweredCount();
        StringBuilder body = new StringBuilder("<div class='card' style='max-width:580px;margin:1.5rem auto;'>")
                .append("<h2>Submit Confirmation: ").append(escapeHtml(attempt.getSkill())).append("</h2>")
                .append("<p>You have answered <strong>").append(answered).append(" of ").append(total).append("</strong> questions.</p>");
        if (answered < total) {
            body.append("<div class='alert alert-error'>You still have ").append(total - answered).append(" unanswered question(s).</div>");
        }
        body.append("<div class='actions'><form method='post' action='/student/assess/confirm' style='display:inline;margin:0;'>")
                .append("<button class='btn' type='submit'>Confirm &amp; Submit Test</button></form>")
                .append("<a class='btn btn-secondary' href='/student/assess/quiz?q=").append(total - 1).append("'>Go Back to Questions</a></div></div>");
        return studentLayout("Confirm Submit", user, body.toString());
    }

    public static String renderQuizResult(User user, QuizAttempt attempt, boolean hasMoreSkills) {
        int total = attempt.getQuestions().size();
        int score = attempt.getScore();
        int pct = total == 0 ? 0 : (int) Math.round((score * 100.0) / total);
        String lvl = attempt.getVerifiedLevel();
        String lvlBadge = "Advanced".equals(lvl) ? "badge-good" : ("Intermediate".equals(lvl) ? "badge" : "badge-warn");

        StringBuilder body = new StringBuilder("<div class='card'>")
                .append("<h2>Assessment Result: ").append(escapeHtml(attempt.getSkill())).append("</h2>")
                .append("<div class='grid-3'>")
                .append("<div class='card stat-card'><div class='stat-num'>").append(score).append(" / ").append(total).append("</div><div class='muted'>Score</div></div>")
                .append("<div class='card stat-card'><div class='stat-num'>").append(pct).append("%</div><div class='muted'>Percentage</div></div>")
                .append("<div class='card stat-card'><div style='margin-top:0.5rem;'><span class='badge ").append(lvlBadge)
                .append("' style='font-size:1rem;padding:0.4rem 0.9rem;'>").append(escapeHtml(lvl)).append("</span></div><div class='muted' style='margin-top:0.5rem;'>Verified Level</div></div>")
                .append("</div><div class='actions'>");
        if (hasMoreSkills) body.append("<a class='btn' href='/student/assess/next'>Start Next Skill Test &rarr;</a>");
        else body.append("<a class='btn' href='/student/skills-form'>Continue to Skills &amp; Career Form &rarr;</a>");
        body.append("<a class='btn btn-secondary' href='/student/history'>View History</a></div></div>");

        List<WrongAnswerDetail> wrongs = attempt.getWrongAnswers();
        body.append("<div class='card'><h3>Review Incorrect Answers (").append(wrongs.size()).append(")</h3>");
        if (wrongs.isEmpty()) {
            body.append("<div class='alert alert-success'>Perfect score! You answered every question correctly.</div>");
        } else {
            for (WrongAnswerDetail w : wrongs) {
                body.append("<div class='cond-row'><strong>").append(escapeHtml(w.getQuestionText())).append("</strong><br>")
                        .append("<span class='badge badge-bad'>Your answer: ").append(escapeHtml(w.getYourAnswer())).append("</span> ")
                        .append("<span class='badge badge-good'>Correct: ").append(escapeHtml(w.getCorrectAnswer())).append("</span>")
                        .append("<p class='muted' style='margin:0.35rem 0 0;'>").append(escapeHtml(w.getExplanation())).append("</p></div>");
            }
        }
        body.append("</div>");
        return studentLayout("Assessment Result", user, body.toString());
    }

    public static String renderSkillsForm(User user, int semester, double cgpa, String declaredLevel,
                                          Map<String, String> verifiedSkills, List<CareerRequirement> careers,
                                          List<Course> catalog, String error) {
        Set<String> interests = new LinkedHashSet<>(List.of(
                "AI", "Data", "Systems", "Cloud", "Web", "Security",
                "Software Engineering", "Mobile", "Networks", "Databases", "Theory", "Programming"));
        for (Course c : catalog) interests.add(c.getDomain());

        StringBuilder body = new StringBuilder("<div class='card'><h2>Skills &amp; Career Goal Form</h2>")
                .append("<p class='muted'>Your verified assessment levels are pre-filled below and sent directly to the inference engine.</p>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");

        body.append("<div class='cond-row'><strong>Verified Skills from Assessments:</strong> ");
        if (verifiedSkills.isEmpty()) {
            body.append("<span class='muted'>None verified yet. <a href='/student/assess'>Take a Skill Assessment</a></span>");
        } else {
            for (Map.Entry<String, String> e : verifiedSkills.entrySet()) {
                body.append("<span class='badge badge-good' style='margin-right:0.35rem;'>")
                        .append(escapeHtml(e.getKey())).append(": ").append(escapeHtml(e.getValue())).append("</span>");
            }
        }
        body.append("</div><form method='post' action='/student/skills-form'><div class='grid'>")
                .append("<div><label>Semester (1-8)</label><input type='number' name='semester' min='1' max='8' required value='").append(semester).append("'></div>")
                .append("<div><label>CGPA (0-10)</label><input type='number' name='cgpa' min='0' max='10' step='0.01' required value='").append(cgpa).append("'></div>")
                .append("<div><label>Overall Level</label><select name='level'>")
                .append("<option value='Beginner'").append("Beginner".equals(declaredLevel) ? " selected" : "").append(">Beginner</option>")
                .append("<option value='Intermediate'").append("Intermediate".equals(declaredLevel) ? " selected" : "").append(">Intermediate</option>")
                .append("<option value='Advanced'").append("Advanced".equals(declaredLevel) ? " selected" : "").append(">Advanced</option></select></div>")
                .append("<div><label>Interest Area</label><select name='interest'>");
        for (String area : interests) {
            body.append("<option value='").append(escapeHtml(area)).append("'>").append(escapeHtml(area)).append("</option>");
        }
        body.append("</select></div><div><label>Career Goal</label><select name='goal'>");
        for (CareerRequirement cr : careers) {
            body.append("<option value='").append(escapeHtml(cr.getCareerGoal())).append("'>").append(escapeHtml(cr.getCareerGoal())).append("</option>");
        }
        body.append("<option value=''>Other / Undecided</option></select></div>")
                .append("<div><label>Extra Skills You Know (comma-separated)</label><input type='text' name='extraSkills' placeholder='e.g., Git, Linux, Docker'></div>")
                .append("<div><label>Skills You Want to Learn (comma-separated)</label><input type='text' name='wantLearn' placeholder='e.g., Deep Learning, Cloud'></div></div>");

        body.append("<label>Completed Courses (for prerequisite checks)</label><div class='checkbox-grid'>");
        for (Course c : catalog) {
            body.append("<label class='checkbox-item'><input type='checkbox' name='completed' value='")
                    .append(escapeHtml(c.getName())).append("'> ")
                    .append(escapeHtml(c.getId())).append(" - ").append(escapeHtml(c.getName())).append("</label>");
        }
        body.append("</div><div style='margin-top:1.1rem;' class='actions'>")
                .append("<button class='btn' type='submit'>Get Recommendations, Gap Analysis &amp; Roadmap</button></div></form></div>");
        return studentLayout("Skills Form", user, body.toString());
    }

    public static String renderProfileForm(User user, List<Course> catalog, List<CareerRequirement> careers,
                                           Map<String, String> verifiedSkills, String error) {
        return renderSkillsForm(user, 5, 7.5, "Intermediate", verifiedSkills, careers, catalog, error);
    }

    public static String renderResults(User user, StudentProfile profile, List<Recommendation> recs,
                                       List<Recommendation> blocked, List<TraceStep> traceSteps,
                                       Map<String, String> verifiedSkills, List<SkillGapItem> gaps,
                                       List<String> roadmap) {
        StringBuilder body = new StringBuilder();
        body.append("<div class='card'><div class='actions' style='justify-content:space-between;'>")
                .append("<div><h2 style='margin:0;'>Recommendation Results</h2>")
                .append("<p class='muted' style='margin:0.25rem 0 0;'>Semester ").append(profile.getSemester())
                .append(" | CGPA ").append(profile.getCgpa()).append(" | Interest: ").append(escapeHtml(profile.getInterest()));
        if (!profile.getSkillLevel().isEmpty()) body.append(" | Level: ").append(escapeHtml(profile.getSkillLevel()));
        if (!profile.getCareerGoal().isEmpty()) body.append(" | Career Goal: ").append(escapeHtml(profile.getCareerGoal()));
        body.append("</p></div><div class='actions'>")
                .append("<a class='btn btn-secondary' href='/student/assess'>Retake Assessment</a>")
                .append("<a class='btn' href='/student/skills-form'>Adjust Skills</a></div></div>");
        if (!verifiedSkills.isEmpty()) {
            body.append("<p style='margin:0.65rem 0 0;'><strong>Verified Skills Used:</strong> ");
            for (Map.Entry<String, String> e : verifiedSkills.entrySet()) {
                body.append("<span class='badge badge-good' style='margin-right:0.35rem;'>")
                        .append(escapeHtml(e.getKey())).append("=").append(escapeHtml(e.getValue())).append("</span>");
            }
            body.append("</p>");
        }
        body.append("</div><h3>Ranked Eligible Courses</h3>");
        if (recs.isEmpty()) {
            body.append("<div class='card'><div class='alert alert-error'><strong>No eligible courses matched your current profile.</strong><br>")
                    .append("Helpful details to try: complete a Skill Assessment, select completed prerequisite courses, or pick a main interest area.</div></div>");
        } else {
            body.append("<div class='grid'>");
            for (int i = 0; i < recs.size(); i++) {
                Recommendation r = recs.get(i);
                Course c = r.getCourse();
                body.append("<div class='card'><div class='actions' style='justify-content:space-between;'>")
                        .append("<span class='badge'>#").append(i + 1).append(" | Priority ").append(r.getPriority()).append("</span>")
                        .append("<span class='muted'>").append(escapeHtml(c.getId())).append("</span></div>")
                        .append("<h3 style='margin:0.5rem 0;'>").append(escapeHtml(c.getName())).append("</h3>")
                        .append("<p class='muted' style='margin:0.2rem 0;'><strong>Domain:</strong> ").append(escapeHtml(c.getDomain()))
                        .append(" | <strong>Difficulty:</strong> ").append(escapeHtml(c.getDifficulty())).append("</p>")
                        .append("<p class='muted' style='margin:0.2rem 0;'><strong>Credits:</strong> ").append(c.getCredits())
                        .append(" | <strong>Career:</strong> ").append(escapeHtml(c.getCareerOutcome())).append("</p>")
                        .append("<div class='why-box'><strong>Why recommended:</strong><ul>");
                if (r.getMatchingRules().isEmpty()) {
                    body.append("<li>").append(escapeHtml(r.getReason())).append("</li>");
                } else {
                    for (String ruleText : r.getMatchingRules()) {
                        body.append("<li><code>").append(escapeHtml(ruleText)).append("</code></li>");
                    }
                }
                body.append("</ul></div></div>");
            }
            body.append("</div>");
        }

        if (!blocked.isEmpty()) {
            body.append("<div class='card'><h3>Available After Completing Prerequisites</h3><ul>");
            for (Recommendation b : blocked) {
                body.append("<li><strong>").append(escapeHtml(b.getCourse().getName())).append("</strong> (")
                        .append(escapeHtml(b.getCourse().getId())).append(") — <span class='badge badge-warn'>available after completing ")
                        .append(escapeHtml(String.join(" & ", b.getMissingPrerequisites()))).append("</span>");
                if (!b.getMatchingRules().isEmpty()) {
                    body.append("<br><span class='muted'>Rule: <code>").append(escapeHtml(b.getMatchingRules().get(0))).append("</code></span>");
                }
                body.append("</li>");
            }
            body.append("</ul></div>");
        }

        if (!gaps.isEmpty()) {
            body.append("<div class='card'><h3>Skill Gap Analysis (for ").append(escapeHtml(profile.getCareerGoal())).append(")</h3>")
                    .append("<p class='muted'><strong>Strong:</strong> meets or exceeds the required level | ")
                    .append("<strong>Needs Improvement:</strong> tested below the required level | ")
                    .append("<strong>Not tested yet:</strong> you have not taken this skill's assessment yet.</p>")
                    .append("<table><thead><tr><th>Required Skill</th><th>Minimum Level</th><th>Your Verified Level</th><th>Status</th><th>Action</th></tr></thead><tbody>");
            for (SkillGapItem g : gaps) {
                String cls = "Strong".equals(g.getStatus()) ? "badge-good"
                        : ("Needs Improvement".equals(g.getStatus()) ? "badge-warn" : "badge-bad");
                boolean testable = SkillAssessmentService.ALL_SKILLS.stream()
                        .anyMatch(s -> s.equalsIgnoreCase(g.getSkill()));
                String actionHtml = ("Not tested yet".equals(g.getStatus()) && testable)
                        ? "<a class='btn btn-sm' href='/student/assess/retake?skill=" + urlEnc(g.getSkill()) + "'>Take test</a>"
                        : "<span class='muted'>—</span>";
                body.append("<tr><td><strong>").append(escapeHtml(g.getSkill())).append("</strong></td>")
                        .append("<td>").append(escapeHtml(g.getRequiredLevel())).append("</td>")
                        .append("<td>").append(escapeHtml(g.getCurrentLevel())).append("</td>")
                        .append("<td><span class='badge ").append(cls).append("'>").append(escapeHtml(g.getStatus())).append("</span></td>")
                        .append("<td>").append(actionHtml).append("</td></tr>");
            }
            body.append("</tbody></table></div>");
        }

        if (!roadmap.isEmpty()) {
            body.append("<div class='card'><h3>Personalized Learning Roadmap</h3><ol>");
            for (String step : roadmap) body.append("<li style='margin-bottom:0.4rem;'>").append(escapeHtml(step)).append("</li>");
            body.append("</ol></div>");
        }

        body.append("<div class='card'><h3>Rule Trace (Fired Rules in Order)</h3>");
        if (traceSteps.isEmpty()) {
            body.append("<p class='muted'>No rules fired for this profile.</p>");
        } else {
            body.append("<table><thead><tr><th>Step</th><th>Rule</th><th>IF-THEN Rule</th><th>Facts Used</th><th>Outcome</th></tr></thead><tbody>");
            for (TraceStep ts : traceSteps) {
                String facts = ts.getFactsUsed().isEmpty() ? "—" : String.join(", ", ts.getFactsUsed());
                body.append("<tr><td>").append(ts.getStep()).append("</td><td><strong>").append(escapeHtml(ts.getRuleId())).append("</strong></td>")
                        .append("<td><code>").append(escapeHtml(ts.getReadableRule())).append("</code></td>")
                        .append("<td>").append(escapeHtml(facts)).append("</td><td>").append(escapeHtml(ts.getOutcome())).append("</td></tr>");
            }
            body.append("</tbody></table>");
        }
        body.append("</div>");
        return studentLayout("Results", user, body.toString());
    }

    public static String renderStudentHistory(User user, List<AssessmentAttempt> attempts, List<HistoryEntry> recHistory) {
        StringBuilder body = new StringBuilder();
        Map<String, List<AssessmentAttempt>> bySkill = new LinkedHashMap<>();
        for (int i = attempts.size() - 1; i >= 0; i--) {
            AssessmentAttempt a = attempts.get(i);
            bySkill.computeIfAbsent(a.getSkill(), k -> new ArrayList<>()).add(a);
        }

        body.append("<div class='card'><h2>Skill Assessment Progress &amp; Attempts</h2>");
        if (attempts.isEmpty()) {
            body.append("<p class='muted'>No skill tests taken yet. <a href='/student/assess'>Start a Skill Assessment</a>.</p>");
        } else {
            body.append("<div class='grid' style='margin-bottom:1rem;'>");
            for (Map.Entry<String, List<AssessmentAttempt>> e : bySkill.entrySet()) {
                List<AssessmentAttempt> list = e.getValue();
                AssessmentAttempt first = list.get(0);
                AssessmentAttempt latest = list.get(list.size() - 1);
                int delta = latest.getScore() - first.getScore();
                String prog = list.size() == 1
                        ? latest.getScore() + "/10 (" + latest.getLevel() + ")"
                        : first.getScore() + "/10 &rarr; " + latest.getScore() + "/10 (" + (delta >= 0 ? "+" + delta : delta) + ")";
                body.append("<div class='cond-row'><strong>").append(escapeHtml(e.getKey())).append("</strong><br>")
                        .append("<span class='muted'>").append(prog).append(" | Attempts: ").append(list.size()).append("</span><br>")
                        .append("<a class='btn btn-sm' style='margin-top:0.4rem;' href='/student/assess/retake?skill=")
                        .append(urlEnc(e.getKey())).append("'>Retake Test</a></div>");
            }
            body.append("</div><table><thead><tr><th>Skill</th><th>Score</th><th>Verified Level</th><th>Date</th><th>Action</th></tr></thead><tbody>");
            for (AssessmentAttempt a : attempts) {
                body.append("<tr><td><strong>").append(escapeHtml(a.getSkill())).append("</strong></td>")
                        .append("<td>").append(a.getScore()).append(" / 10 (").append(a.getScore() * 10).append("%)</td>")
                        .append("<td><span class='badge'>").append(escapeHtml(a.getLevel())).append("</span></td>")
                        .append("<td>").append(escapeHtml(a.getTimestamp())).append("</td>")
                        .append("<td><a class='btn btn-sm btn-secondary' href='/student/assess/retake?skill=").append(urlEnc(a.getSkill())).append("'>Retake</a></td></tr>");
            }
            body.append("</tbody></table>");
        }
        body.append("</div><div class='card'><h2>Past Course Recommendations</h2>");
        if (recHistory.isEmpty()) {
            body.append("<p class='muted'>No recommendation runs recorded yet. <a href='/student/skills-form'>Run recommender now</a>.</p>");
        } else {
            body.append("<table><thead><tr><th>Timestamp</th><th>Profile Summary</th><th>Recommended Courses</th></tr></thead><tbody>");
            for (HistoryEntry h : recHistory) {
                body.append("<tr><td>").append(escapeHtml(h.getTimestamp())).append("</td>")
                        .append("<td>").append(escapeHtml(h.getProfileSummary())).append("</td>")
                        .append("<td>").append(escapeHtml(h.getRecommendedCourses())).append("</td></tr>");
            }
            body.append("</tbody></table>");
        }
        body.append("</div>");
        return studentLayout("My History", user, body.toString());
    }

    public static String renderCourseCatalog(User user, List<Course> catalog) {
        StringBuilder body = new StringBuilder("<div class='card'><h2>Course Catalog (" + catalog.size() + ")</h2>")
                .append("<table><thead><tr><th>ID</th><th>Name</th><th>Domain</th><th>Difficulty</th><th>Prerequisites</th><th>Credits</th><th>Career Outcome</th></tr></thead><tbody>");
        for (Course c : catalog) {
            String prereqs = c.getPrerequisites().isEmpty() ? "None" : String.join(", ", c.getPrerequisites());
            body.append("<tr><td>").append(escapeHtml(c.getId())).append("</td><td><strong>").append(escapeHtml(c.getName())).append("</strong></td>")
                    .append("<td><span class='badge'>").append(escapeHtml(c.getDomain())).append("</span></td>")
                    .append("<td>").append(escapeHtml(c.getDifficulty())).append("</td>")
                    .append("<td>").append(escapeHtml(prereqs)).append("</td><td>").append(c.getCredits()).append("</td>")
                    .append("<td>").append(escapeHtml(c.getCareerOutcome())).append("</td></tr>");
        }
        body.append("</tbody></table></div>");
        return studentLayout("Course Catalog", user, body.toString());
    }

    public static String renderRulesCatalog(User user, List<Rule> rules) {
        StringBuilder body = new StringBuilder("<div class='card'><h2>Production Rules Knowledge Base (" + rules.size() + " rules)</h2>")
                .append("<table><thead><tr><th>Rule ID</th><th>Priority</th><th>Type</th><th>Readable IF-THEN Rule</th></tr></thead><tbody>");
        for (Rule r : rules) {
            body.append("<tr><td><strong>").append(escapeHtml(r.getId())).append("</strong></td>")
                    .append("<td><span class='badge'>").append(r.getPriority()).append("</span></td>")
                    .append("<td>").append(escapeHtml(r.getActionType().name())).append("</td>")
                    .append("<td><code>").append(escapeHtml(r.toReadableString())).append("</code></td></tr>");
        }
        body.append("</tbody></table></div>");
        return studentLayout("Production Rules", user, body.toString());
    }

    // --- Admin Pages (Separate Admin Layout & Theme) ---
    public static String renderAdminDashboard(User admin, int studentCount, int courseCount, int ruleCount,
                                              int runCount, int questionCount, int totalAssessments,
                                              Map<String, Double> avgScores, List<Map.Entry<String, Integer>> popularSkills,
                                              List<User> recentStudents, String message) {
        StringBuilder body = new StringBuilder();
        if (message != null && !message.isEmpty()) body.append("<div class='alert alert-success'>").append(escapeHtml(message)).append("</div>");
        body.append("<div class='grid'>")
                .append("<div class='card stat-card'><div class='stat-num'>").append(studentCount).append("</div><div class='muted'>Students</div></div>")
                .append("<div class='card stat-card'><div class='stat-num'>").append(courseCount).append("</div><div class='muted'>Courses</div></div>")
                .append("<div class='card stat-card'><div class='stat-num'>").append(ruleCount).append("</div><div class='muted'>Rules</div></div>")
                .append("<div class='card stat-card'><div class='stat-num'>").append(questionCount).append("</div><div class='muted'>Questions</div></div>")
                .append("<div class='card stat-card'><div class='stat-num'>").append(totalAssessments).append("</div><div class='muted'>Assessments Taken</div></div>")
                .append("<div class='card stat-card'><div class='stat-num'>").append(runCount).append("</div><div class='muted'>Recommendation Runs</div></div>")
                .append("</div>");

        body.append("<div class='card'><h2>Admin Quick Actions</h2><div class='actions'>")
                .append("<a class='btn' href='/admin/courses'>Manage Courses</a>")
                .append("<a class='btn' href='/admin/rules'>Manage Rules</a>")
                .append("<a class='btn' href='/admin/questions'>Question Bank</a>")
                .append("<a class='btn' href='/admin/careers'>Manage Careers</a>")
                .append("<a class='btn btn-secondary' href='/admin/students'>View Students</a>")
                .append("<a class='btn btn-secondary' href='/admin/settings'>Admin Settings</a>")
                .append("<form method='post' action='/admin/reload' style='display:inline;margin:0;'>")
                .append("<button class='btn btn-secondary' type='submit'>Reload Knowledge Base</button></form></div></div>");

        body.append("<div class='grid'><div class='card'><h3>Average Score Per Skill</h3>");
        if (avgScores.isEmpty()) {
            body.append("<p class='muted'>No assessments recorded yet.</p>");
        } else {
            body.append("<table><thead><tr><th>Skill</th><th>Avg Score (/10)</th></tr></thead><tbody>");
            for (Map.Entry<String, Double> e : avgScores.entrySet()) {
                body.append("<tr><td>").append(escapeHtml(e.getKey())).append("</td><td>").append(String.format("%.2f", e.getValue())).append("</td></tr>");
            }
            body.append("</tbody></table>");
        }
        body.append("</div><div class='card'><h3>Most Popular Skills</h3>");
        if (popularSkills.isEmpty()) {
            body.append("<p class='muted'>No assessments recorded yet.</p>");
        } else {
            body.append("<table><thead><tr><th>Skill</th><th>Attempts</th></tr></thead><tbody>");
            for (Map.Entry<String, Integer> e : popularSkills) {
                body.append("<tr><td>").append(escapeHtml(e.getKey())).append("</td><td><span class='badge'>").append(e.getValue()).append("</span></td></tr>");
            }
            body.append("</tbody></table>");
        }
        body.append("</div></div>");

        body.append("<div class='card'><h3>5 Most Recently Registered Students</h3>");
        if (recentStudents.isEmpty()) {
            body.append("<p class='muted'>No students registered yet.</p>");
        } else {
            body.append("<table><thead><tr><th>ID</th><th>Name</th><th>Email</th><th>Registered At</th><th>Status</th></tr></thead><tbody>");
            for (User s : recentStudents) {
                body.append("<tr><td>").append(escapeHtml(s.getId())).append("</td><td><a href='/admin/students/detail?id=").append(urlEnc(s.getId()))
                        .append("'>").append(escapeHtml(s.getName())).append("</a></td><td>").append(escapeHtml(s.getEmail()))
                        .append("</td><td>").append(escapeHtml(s.getRegisteredAt())).append("</td><td>")
                        .append(s.isEnabled() ? "<span class='badge badge-good'>Active</span>" : "<span class='badge badge-bad'>Disabled</span>")
                        .append("</td></tr>");
            }
            body.append("</tbody></table>");
        }
        body.append("</div>");
        return adminLayout("Overview", admin, body.toString());
    }

    public static String renderAdminCourses(User admin, List<Course> courses, String searchQuery,
                                            Course editing, String message, String error) {
        StringBuilder body = new StringBuilder();
        if (message != null && !message.isEmpty()) body.append("<div class='alert alert-success'>").append(escapeHtml(message)).append("</div>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");

        boolean isEdit = editing != null;
        body.append("<div class='card'><h2>").append(isEdit ? "Edit Course: " + escapeHtml(editing.getId()) : "Add Course").append("</h2>")
                .append("<form method='post' action='").append(isEdit ? "/admin/courses/edit" : "/admin/courses/add").append("'><div class='grid'>");
        body.append("<div><label>Course ID</label><input type='text' name='id' ").append(isEdit ? "readonly " : "required ")
                .append("value='").append(isEdit ? escapeHtml(editing.getId()) : "").append("' placeholder='CS418'></div>");
        body.append("<div><label>Course Name</label><input type='text' name='name' required value='").append(isEdit ? escapeHtml(editing.getName()) : "").append("'></div>")
                .append("<div><label>Domain</label><input type='text' name='domain' required value='").append(isEdit ? escapeHtml(editing.getDomain()) : "").append("' placeholder='AI, Systems, Cloud'></div>")
                .append("<div><label>Difficulty</label><input type='text' name='difficulty' required value='").append(isEdit ? escapeHtml(editing.getDifficulty()) : "Intermediate").append("'></div>")
                .append("<div><label>Prerequisites (semicolon-separated or NONE)</label><input type='text' name='prerequisites' value='")
                .append(isEdit ? escapeHtml(editing.getPrerequisites().isEmpty() ? "NONE" : String.join(";", editing.getPrerequisites())) : "NONE").append("'></div>")
                .append("<div><label>Credits (1-10)</label><input type='number' name='credits' min='1' max='10' required value='").append(isEdit ? editing.getCredits() : 4).append("'></div>")
                .append("<div><label>Career Outcome</label><input type='text' name='careerOutcome' required value='").append(isEdit ? escapeHtml(editing.getCareerOutcome()) : "").append("'></div>")
                .append("</div><div style='margin-top:1rem;' class='actions'><button class='btn' type='submit'>")
                .append(isEdit ? "Update Course" : "Add Course").append("</button>");
        if (isEdit) body.append("<a class='btn btn-secondary' href='/admin/courses'>Cancel</a>");
        body.append("</div></form></div>");

        body.append("<div class='card'><div class='actions' style='justify-content:space-between;'>")
                .append("<h2 style='margin:0;'>Courses (").append(courses.size()).append(")</h2>")
                .append("<form method='get' action='/admin/courses' class='actions' style='margin:0;'>")
                .append("<input type='text' name='search' style='width:240px;' placeholder='Search ID, name, domain...' value='").append(escapeHtml(searchQuery)).append("'>")
                .append("<button class='btn btn-sm btn-secondary' type='submit'>Search</button></form></div>")
                .append("<table><thead><tr><th>ID</th><th>Name</th><th>Domain</th><th>Prereqs</th><th>Credits</th><th>Actions</th></tr></thead><tbody>");
        for (Course c : courses) {
            String prereqs = c.getPrerequisites().isEmpty() ? "NONE" : String.join("; ", c.getPrerequisites());
            body.append("<tr><td>").append(escapeHtml(c.getId())).append("</td><td>").append(escapeHtml(c.getName())).append("</td>")
                    .append("<td>").append(escapeHtml(c.getDomain())).append("</td><td>").append(escapeHtml(prereqs)).append("</td>")
                    .append("<td>").append(c.getCredits()).append("</td><td class='actions'>")
                    .append("<a class='btn btn-sm btn-secondary' href='/admin/courses?edit=").append(urlEnc(c.getId())).append("'>Edit</a>")
                    .append("<a class='btn btn-sm btn-danger' href='/admin/confirm-delete?type=course&id=").append(urlEnc(c.getId()))
                    .append("&label=").append(urlEnc(c.getId() + " - " + c.getName())).append("'>Delete</a></td></tr>");
        }
        body.append("</tbody></table></div>");
        return adminLayout("Manage Courses", admin, body.toString());
    }

    public static String renderAdminRules(User admin, List<Rule> rules, List<Course> catalog,
                                          Rule editing, String message, String error) {
        StringBuilder body = new StringBuilder();
        if (message != null && !message.isEmpty()) body.append("<div class='alert alert-success'>").append(escapeHtml(message)).append("</div>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");

        boolean isEdit = editing != null;
        List<Rule.Condition> editConds = isEdit ? editing.getConditions() : List.of();
        String defaultId = isEdit ? editing.getId() : "R" + (rules.size() + 30);
        int defaultPrio = isEdit ? editing.getPriority() : 8;

        body.append("<div class='card'><h2>").append(isEdit ? "Edit Rule: " + escapeHtml(editing.getId()) : "Create Production Rule").append("</h2>")
                .append("<p class='muted'>Choose up to 3 IF conditions (semester, CGPA, interest, skill level, career goal) and the target course.</p>")
                .append("<form method='post' action='").append(isEdit ? "/admin/rules/edit" : "/admin/rules/add").append("'>");
        if (isEdit) body.append("<input type='hidden' name='originalId' value='").append(escapeHtml(editing.getId())).append("'>");

        body.append("<div class='grid'><div><label>Rule ID</label><input type='text' name='ruleId' required value='")
                .append(escapeHtml(defaultId)).append("'></div><div><label>Priority (1-10)</label><input type='number' name='priority' min='1' max='10' required value='")
                .append(defaultPrio).append("'></div></div>");

        for (int idx = 1; idx <= 3; idx++) {
            Rule.Condition c = (idx - 1 < editConds.size()) ? editConds.get(idx - 1) : null;
            body.append(renderConditionRow(idx, c != null ? c.getKey() : (idx == 1 ? "interest" : ""),
                    c != null ? c.getOperator() : "=", c != null ? c.getValue() : "", idx == 1));
        }

        String actionType = isEdit ? editing.getActionType().name() : "RECOMMEND";
        String selectedCourse = (isEdit && editing.getActionType() == Rule.ActionType.RECOMMEND) ? editing.getActionValue() : "";
        String assertKv = (isEdit && editing.getActionType() == Rule.ActionType.ASSERT) ? editing.getActionKey() + "=" + editing.getActionValue() : "";

        body.append("<div class='grid' style='margin-top:0.5rem;'><div><label>Action Type</label><select name='actionType'>")
                .append("<option value='RECOMMEND'").append("RECOMMEND".equals(actionType) ? " selected" : "").append(">RECOMMEND Course</option>")
                .append("<option value='ASSERT'").append("ASSERT".equals(actionType) ? " selected" : "").append(">ASSERT Fact</option></select></div>")
                .append("<div><label>Recommended Course</label><select name='courseName'>");
        for (Course course : catalog) {
            body.append("<option value='").append(escapeHtml(course.getName())).append("'")
                    .append(course.getName().equalsIgnoreCase(selectedCourse) ? " selected" : "").append(">")
                    .append(escapeHtml(course.getId())).append(" - ").append(escapeHtml(course.getName())).append("</option>");
        }
        body.append("</select></div><div><label>Fact key=value (only for ASSERT)</label>")
                .append("<input type='text' name='assertValue' value='").append(escapeHtml(assertKv)).append("' placeholder='track=AI_Research'></div></div>")
                .append("<div style='margin-top:1rem;' class='actions'><button class='btn' type='submit'>")
                .append(isEdit ? "Update Rule" : "Add Rule").append("</button>");
        if (isEdit) body.append("<a class='btn btn-secondary' href='/admin/rules'>Cancel</a>");
        body.append("</div></form></div>");

        body.append("<div class='card'><h2>Production Rules (").append(rules.size()).append(")</h2>")
                .append("<table><thead><tr><th>ID</th><th>Priority</th><th>Readable IF-THEN Rule</th><th>Actions</th></tr></thead><tbody>");
        for (Rule r : rules) {
            body.append("<tr><td><strong>").append(escapeHtml(r.getId())).append("</strong></td>")
                    .append("<td><span class='badge'>").append(r.getPriority()).append("</span></td>")
                    .append("<td><code>").append(escapeHtml(r.toReadableString())).append("</code></td><td class='actions'>")
                    .append("<a class='btn btn-sm btn-secondary' href='/admin/rules?edit=").append(urlEnc(r.getId())).append("'>Edit</a>")
                    .append("<a class='btn btn-sm btn-danger' href='/admin/confirm-delete?type=rule&id=").append(urlEnc(r.getId()))
                    .append("&label=").append(urlEnc(r.getId())).append("'>Delete</a></td></tr>");
        }
        body.append("</tbody></table></div>");
        return adminLayout("Manage Rules", admin, body.toString());
    }

    private static String renderConditionRow(int idx, String selKey, String selOp, String selVal, boolean required) {
        String[] keys = {"interest", "cgpa", "semester", "completed", "goal", "level", "readiness", "skill", "track",
                "skill_java", "skill_python", "skill_c", "skill_cpp", "skill_sql_dbms",
                "skill_html_css_javascript", "skill_data_structures", "skill_networks", "want_learn"};
        String[] ops = {"=", ">=", "<=", ">", "<", "contains"};
        StringBuilder sb = new StringBuilder("<div class='cond-row'><strong>Condition ").append(idx)
                .append(required ? " (Required)" : " (Optional)").append("</strong><div class='grid-3'>");
        sb.append("<div><label>Attribute</label><select name='condKey").append(idx).append("'>");
        for (String k : keys) {
            sb.append("<option value='").append(k).append("'").append(k.equalsIgnoreCase(selKey) ? " selected" : "").append(">").append(k).append("</option>");
        }
        sb.append("</select></div><div><label>Operator</label><select name='condOp").append(idx).append("'>");
        for (String op : ops) {
            sb.append("<option value='").append(escapeHtml(op)).append("'").append(op.equalsIgnoreCase(selOp) ? " selected" : "").append(">").append(escapeHtml(op)).append("</option>");
        }
        sb.append("</select></div><div><label>Value</label><input type='text' name='condVal").append(idx).append("'")
                .append(required ? " required" : "").append(" value='").append(escapeHtml(selVal))
                .append("' placeholder='e.g., AI, Advanced, 7.0'></div></div></div>");
        return sb.toString();
    }

    public static String renderAdminQuestions(User admin, List<Question> questions, String skillFilter,
                                              String diffFilter, Question editing, String message, String error) {
        StringBuilder body = new StringBuilder();
        if (message != null && !message.isEmpty()) body.append("<div class='alert alert-success'>").append(escapeHtml(message)).append("</div>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");

        boolean isEdit = editing != null;
        body.append("<div class='card'><h2>").append(isEdit ? "Edit Question: " + escapeHtml(editing.getId()) : "Add Question").append("</h2>")
                .append("<form method='post' action='").append(isEdit ? "/admin/questions/edit" : "/admin/questions/add").append("'><div class='grid'>");
        body.append("<div><label>Question ID</label><input type='text' name='id' ").append(isEdit ? "readonly " : "required ")
                .append("value='").append(isEdit ? escapeHtml(editing.getId()) : "Q" + (questions.size() + 130)).append("'></div>");
        body.append("<div><label>Skill</label><select name='skill'>");
        for (String sk : SkillAssessmentService.ALL_SKILLS) {
            body.append("<option value='").append(escapeHtml(sk)).append("'")
                    .append(isEdit && sk.equalsIgnoreCase(editing.getSkill()) ? " selected" : "").append(">").append(escapeHtml(sk)).append("</option>");
        }
        body.append("</select></div><div><label>Difficulty</label><select name='difficulty'>");
        for (String d : List.of("EASY", "MEDIUM", "HARD")) {
            body.append("<option value='").append(d).append("'").append(isEdit && d.equalsIgnoreCase(editing.getDifficulty()) ? " selected" : "").append(">").append(d).append("</option>");
        }
        body.append("</select></div><div><label>Correct Option</label><select name='correctOption'>");
        for (String opt : List.of("A", "B", "C", "D")) {
            body.append("<option value='").append(opt).append("'").append(isEdit && opt.equalsIgnoreCase(editing.getCorrectOption()) ? " selected" : "").append(">Option ").append(opt).append("</option>");
        }
        body.append("</select></div></div>");
        body.append("<label>Question Text</label><input type='text' name='questionText' required value='").append(isEdit ? escapeHtml(editing.getQuestionText()) : "").append("'>")
                .append("<div class='grid'>")
                .append("<div><label>Option A</label><input type='text' name='optionA' required value='").append(isEdit ? escapeHtml(editing.getOptionA()) : "").append("'></div>")
                .append("<div><label>Option B</label><input type='text' name='optionB' required value='").append(isEdit ? escapeHtml(editing.getOptionB()) : "").append("'></div>")
                .append("<div><label>Option C</label><input type='text' name='optionC' required value='").append(isEdit ? escapeHtml(editing.getOptionC()) : "").append("'></div>")
                .append("<div><label>Option D</label><input type='text' name='optionD' required value='").append(isEdit ? escapeHtml(editing.getOptionD()) : "").append("'></div>")
                .append("</div><label>Explanation</label><input type='text' name='explanation' required value='").append(isEdit ? escapeHtml(editing.getExplanation()) : "").append("'>")
                .append("<div style='margin-top:1rem;' class='actions'><button class='btn' type='submit'>")
                .append(isEdit ? "Update Question" : "Add Question").append("</button>");
        if (isEdit) body.append("<a class='btn btn-secondary' href='/admin/questions'>Cancel</a>");
        body.append("</div></form></div>");

        body.append("<div class='card'><div class='actions' style='justify-content:space-between;'>")
                .append("<h2 style='margin:0;'>Question Bank (").append(questions.size()).append(")</h2>")
                .append("<form method='get' action='/admin/questions' class='actions' style='margin:0;'>")
                .append("<select name='skill' style='width:auto;'><option value='ALL'>All Skills</option>");
        for (String sk : SkillAssessmentService.ALL_SKILLS) {
            body.append("<option value='").append(escapeHtml(sk)).append("'")
                    .append(sk.equalsIgnoreCase(skillFilter) ? " selected" : "").append(">").append(escapeHtml(sk)).append("</option>");
        }
        body.append("</select><select name='difficulty' style='width:auto;'><option value='ALL'>All Difficulties</option>");
        for (String d : List.of("EASY", "MEDIUM", "HARD")) {
            body.append("<option value='").append(d).append("'").append(d.equalsIgnoreCase(diffFilter) ? " selected" : "").append(">").append(d).append("</option>");
        }
        body.append("</select><button class='btn btn-sm btn-secondary' type='submit'>Filter</button></form></div>");

        body.append("<table><thead><tr><th>ID</th><th>Skill</th><th>Diff</th><th>Question</th><th>Ans</th><th>Actions</th></tr></thead><tbody>");
        for (Question q : questions) {
            body.append("<tr><td>").append(escapeHtml(q.getId())).append("</td><td>").append(escapeHtml(q.getSkill())).append("</td>")
                    .append("<td><span class='badge'>").append(escapeHtml(q.getDifficulty())).append("</span></td>")
                    .append("<td>").append(escapeHtml(q.getQuestionText())).append("</td>")
                    .append("<td><strong>").append(escapeHtml(q.getCorrectOption())).append("</strong></td><td class='actions'>")
                    .append("<a class='btn btn-sm btn-secondary' href='/admin/questions?edit=").append(urlEnc(q.getId())).append("'>Edit</a>")
                    .append("<a class='btn btn-sm btn-danger' href='/admin/confirm-delete?type=question&id=").append(urlEnc(q.getId()))
                    .append("&label=").append(urlEnc(q.getId())).append("'>Delete</a></td></tr>");
        }
        body.append("</tbody></table></div>");
        return adminLayout("Manage Question Bank", admin, body.toString());
    }

    public static String renderAdminCareers(User admin, List<CareerRequirement> careers, CareerRequirement editing,
                                            String message, String error) {
        StringBuilder body = new StringBuilder();
        if (message != null && !message.isEmpty()) body.append("<div class='alert alert-success'>").append(escapeHtml(message)).append("</div>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");

        boolean isEdit = editing != null;
        body.append("<div class='card'><h2>").append(isEdit ? "Edit Career: " + escapeHtml(editing.getCareerGoal()) : "Add / Update Career Requirements").append("</h2>")
                .append("<form method='post' action='/admin/careers/save'><div class='grid'>")
                .append("<div><label>Career Goal</label><input type='text' name='careerGoal' required value='")
                .append(isEdit ? escapeHtml(editing.getCareerGoal()) : "").append("' placeholder='AI Engineer'></div>")
                .append("<div><label>Required Skills (Skill:Level;Skill2:Level2)</label><input type='text' name='requiredSkills' required value='")
                .append(isEdit ? escapeHtml(editing.formatRequiredSkillsCsv()) : "").append("' placeholder='Python:Intermediate;Data Structures:Intermediate'></div>")
                .append("<div><label>Default Minimum Level</label><select name='minimumLevel'>");
        for (String lvl : List.of("Beginner", "Intermediate", "Advanced")) {
            body.append("<option value='").append(lvl).append("'").append(isEdit && lvl.equalsIgnoreCase(editing.getMinimumLevel()) ? " selected" : "").append(">").append(lvl).append("</option>");
        }
        body.append("</select></div></div><div style='margin-top:1rem;' class='actions'><button class='btn' type='submit'>Save Career</button>");
        if (isEdit) body.append("<a class='btn btn-secondary' href='/admin/careers'>Cancel</a>");
        body.append("</div></form></div>");

        body.append("<div class='card'><h2>Career Skill Requirements (").append(careers.size()).append(")</h2>")
                .append("<table><thead><tr><th>Career Goal</th><th>Required Skills &amp; Levels</th><th>Min Level</th><th>Actions</th></tr></thead><tbody>");
        for (CareerRequirement c : careers) {
            body.append("<tr><td><strong>").append(escapeHtml(c.getCareerGoal())).append("</strong></td>")
                    .append("<td>").append(escapeHtml(c.formatRequiredSkillsCsv())).append("</td>")
                    .append("<td>").append(escapeHtml(c.getMinimumLevel())).append("</td><td class='actions'>")
                    .append("<a class='btn btn-sm btn-secondary' href='/admin/careers?edit=").append(urlEnc(c.getCareerGoal())).append("'>Edit</a>")
                    .append("<a class='btn btn-sm btn-danger' href='/admin/confirm-delete?type=career&id=").append(urlEnc(c.getCareerGoal()))
                    .append("&label=").append(urlEnc(c.getCareerGoal())).append("'>Delete</a></td></tr>");
        }
        body.append("</tbody></table></div>");
        return adminLayout("Manage Careers", admin, body.toString());
    }

    public static String renderAdminStudents(User admin, List<User> students, DataStore dataStore, String message, String error) {
        StringBuilder body = new StringBuilder();
        if (message != null && !message.isEmpty()) body.append("<div class='alert alert-success'>").append(escapeHtml(message)).append("</div>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");

        body.append("<div class='card'><h2>Registered Students (").append(students.size()).append(")</h2>");
        if (students.isEmpty()) {
            body.append("<p class='muted'>No students registered yet.</p>");
        } else {
            body.append("<table><thead><tr><th>Name</th><th>Email</th><th>Registered</th><th>Tests</th><th>Verified Skills</th><th>Status</th><th>Actions</th></tr></thead><tbody>");
            for (User s : students) {
                List<AssessmentAttempt> tests = dataStore.getAssessmentsForUser(s.getId());
                Map<String, String> verified = dataStore.getLatestVerifiedSkillsForUser(s.getId());
                body.append("<tr><td><a href='/admin/students/detail?id=").append(urlEnc(s.getId())).append("'><strong>")
                        .append(escapeHtml(s.getName())).append("</strong></a></td>")
                        .append("<td>").append(escapeHtml(s.getEmail())).append("</td>")
                        .append("<td>").append(escapeHtml(s.getRegisteredAt())).append("</td>")
                        .append("<td>").append(tests.size()).append("</td><td>");
                if (verified.isEmpty()) {
                    body.append("<span class='muted'>None</span>");
                } else {
                    for (Map.Entry<String, String> e : verified.entrySet()) {
                        body.append("<span class='badge' style='margin:0 0.25rem 0.25rem 0;'>")
                                .append(escapeHtml(e.getKey())).append(": ").append(escapeHtml(e.getValue())).append("</span>");
                    }
                }
                body.append("</td><td>").append(s.isEnabled()
                        ? "<span class='badge badge-good'>Active</span>"
                        : "<span class='badge badge-bad'>Disabled</span>").append("</td><td class='actions'>")
                        .append("<a class='btn btn-sm' href='/admin/students/detail?id=").append(urlEnc(s.getId())).append("'>History</a>")
                        .append("<form method='post' action='/admin/students/toggle' style='display:inline;margin:0;'>")
                        .append("<input type='hidden' name='id' value='").append(escapeHtml(s.getId())).append("'>")
                        .append("<button class='btn btn-sm btn-secondary' type='submit'>")
                        .append(s.isEnabled() ? "Disable" : "Enable").append("</button></form>")
                        .append("<a class='btn btn-sm btn-danger' href='/admin/confirm-delete?type=student&id=").append(urlEnc(s.getId()))
                        .append("&label=").append(urlEnc(s.getName() + " (" + s.getEmail() + ")")).append("'>Delete</a></td></tr>");
            }
            body.append("</tbody></table>");
        }
        body.append("</div>");
        return adminLayout("View Students", admin, body.toString());
    }

    public static String renderAdminStudentDetail(User admin, User student, List<AssessmentAttempt> tests, List<HistoryEntry> runs) {
        StringBuilder body = new StringBuilder("<div class='card'><div class='actions' style='justify-content:space-between;'>")
                .append("<div><h2 style='margin:0;'>Student Details: ").append(escapeHtml(student.getName())).append("</h2>")
                .append("<p class='muted'>").append(escapeHtml(student.getEmail())).append(" | Registered: ")
                .append(escapeHtml(student.getRegisteredAt())).append(" | Status: ")
                .append(student.isEnabled() ? "Active" : "Disabled").append("</p></div>")
                .append("<a class='btn btn-secondary' href='/admin/students'>&larr; Back to Students</a></div></div>");

        body.append("<div class='card'><h3>Assessment History (").append(tests.size()).append(")</h3>");
        if (tests.isEmpty()) {
            body.append("<p class='muted'>No assessments taken.</p>");
        } else {
            body.append("<table><thead><tr><th>Skill</th><th>Score</th><th>Verified Level</th><th>Date</th></tr></thead><tbody>");
            for (AssessmentAttempt a : tests) {
                body.append("<tr><td>").append(escapeHtml(a.getSkill())).append("</td><td>").append(a.getScore()).append("/10</td>")
                        .append("<td><span class='badge'>").append(escapeHtml(a.getLevel())).append("</span></td><td>")
                        .append(escapeHtml(a.getTimestamp())).append("</td></tr>");
            }
            body.append("</tbody></table>");
        }
        body.append("</div><div class='card'><h3>Recommendation History (").append(runs.size()).append(")</h3>");
        if (runs.isEmpty()) {
            body.append("<p class='muted'>No recommendation runs recorded.</p>");
        } else {
            body.append("<table><thead><tr><th>Date</th><th>Profile Summary</th><th>Recommended Courses</th></tr></thead><tbody>");
            for (HistoryEntry h : runs) {
                body.append("<tr><td>").append(escapeHtml(h.getTimestamp())).append("</td><td>")
                        .append(escapeHtml(h.getProfileSummary())).append("</td><td>")
                        .append(escapeHtml(h.getRecommendedCourses())).append("</td></tr>");
            }
            body.append("</tbody></table>");
        }
        body.append("</div>");
        return adminLayout("Student History", admin, body.toString());
    }

    public static String renderAdminSettings(User admin, String message, String error) {
        StringBuilder body = new StringBuilder();
        if (message != null && !message.isEmpty()) body.append("<div class='alert alert-success'>").append(escapeHtml(message)).append("</div>");
        if (error != null && !error.isEmpty()) body.append("<div class='alert alert-error'>").append(escapeHtml(error)).append("</div>");

        body.append("<div class='grid'>");
        body.append("<div class='card'><h2>Change Admin Password</h2><form method='post' action='/admin/settings/password'>")
                .append(passwordField("curPwd", "currentPassword", "Current Password", "required"))
                .append(passwordField("newPwd", "newPassword", "New Password (min 8 chars)", "required minlength='8'"))
                .append(passwordField("confNewPwd", "confirmPassword", "Confirm New Password", "required minlength='8'"))
                .append("<div style='margin-top:1rem;'><button class='btn' type='submit'>Update Password</button></div></form></div>");

        body.append("<div class='card'><h2>Add Another Admin Account</h2><form method='post' action='/admin/settings/add-admin' autocomplete='off'>")
                .append("<label>Full Name</label><input type='text' name='name' required placeholder='Department Advisor'>")
                .append("<label>Admin Email</label><input type='email' name='email' required placeholder='advisor@group15.com' ").append(NO_AUTO).append(">")
                .append(passwordField("addAdminPwd", "password", "Password (min 8 chars)", "required minlength='8' autocomplete='new-password' readonly onfocus=\"this.removeAttribute('readonly')\""))
                .append(passwordField("addAdminConf", "confirmPassword", "Confirm Password", "required minlength='8' autocomplete='new-password' readonly onfocus=\"this.removeAttribute('readonly')\""))
                .append("<div style='margin-top:1rem;'><button class='btn btn-secondary' type='submit'>Create Admin</button></div></form></div>");
        body.append("</div>");
        return adminLayout("Admin Settings", admin, body.toString());
    }

    public static String renderAdminConfirmDelete(User admin, String type, String id, String label,
                                                  String postAction, String cancelUrl) {
        String body = "<div class='card' style='max-width:520px;margin:2rem auto;'><h2>Confirm Deletion</h2>"
                + "<div class='alert alert-error'>Are you sure you want to delete this " + escapeHtml(type)
                + ": <strong>" + escapeHtml(label) + "</strong>?</div>"
                + "<div class='actions'><form method='post' action='" + escapeHtml(postAction) + "' style='display:inline;margin:0;'>"
                + "<input type='hidden' name='id' value='" + escapeHtml(id) + "'>"
                + "<input type='hidden' name='careerGoal' value='" + escapeHtml(id) + "'>"
                + "<button class='btn btn-danger' type='submit'>Confirm Delete</button></form>"
                + "<a class='btn btn-secondary' href='" + escapeHtml(cancelUrl) + "'>Cancel</a></div></div>";
        return adminLayout("Confirm Delete", admin, body);
    }
}
