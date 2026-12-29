package web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import web.AuthService.LoginResult;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Handles landing page, separate student/admin logins, student registration, forgot/reset password, and logout.
 */
public class PublicHandler implements HttpHandler {
    private static final String GENERIC_FORGOT_MSG =
            "If this email is registered, a password reset link has been sent.";

    private final AuthService authService;
    private final SessionManager sessionManager;
    private final MailService mailService;

    public PublicHandler(AuthService authService, SessionManager sessionManager, MailService mailService) {
        this.authService = authService;
        this.sessionManager = sessionManager;
        this.mailService = mailService;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();
        User currentUser = sessionManager.getSessionUser(exchange);

        switch (path) {
            case "/":
                HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderHome(currentUser));
                break;
            case "/login":
                HttpUtils.redirect(exchange, "/student/login");
                break;
            case "/register":
                HttpUtils.redirect(exchange, "/student/register");
                break;
            case "/student/login":
                handleStudentLogin(exchange, method, currentUser);
                break;
            case "/student/register":
                handleStudentRegister(exchange, method, currentUser);
                break;
            case "/student/forgot":
                handleForgotPassword(exchange, method);
                break;
            case "/student/reset":
                handleResetPassword(exchange, method);
                break;
            case "/admin/login":
                handleAdminLogin(exchange, method, currentUser);
                break;
            case "/logout":
                sessionManager.destroySession(exchange);
                HttpUtils.clearSessionCookie(exchange);
                HttpUtils.redirect(exchange, "/");
                break;
            default:
                HttpUtils.sendHtml(exchange, 404, HtmlTemplates.renderNotFound(currentUser));
                break;
        }
    }

    private void handleStudentLogin(HttpExchange exchange, String method, User currentUser) throws IOException {
        if (currentUser != null) {
            HttpUtils.redirect(exchange, currentUser.isAdmin() ? "/admin" : "/student");
            return;
        }
        if ("GET".equalsIgnoreCase(method)) {
            Map<String, List<String>> q = HttpUtils.parseQuery(exchange);
            String info = null;
            if ("1".equals(HttpUtils.firstParam(q, "registered"))) {
                info = "Registration successful! Please log in.";
            } else if ("1".equals(HttpUtils.firstParam(q, "reset"))) {
                info = "Password updated! Please log in with your new password.";
            }
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderStudentLogin(null, info));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
            String email = HttpUtils.firstParam(form, "email");
            String password = HttpUtils.firstParam(form, "password");
            LoginResult res = authService.loginForRole(email, password, "STUDENT");
            if (res.getUser() == null) {
                int code = res.isLocked() ? 429 : 401;
                HttpUtils.sendHtml(exchange, code, HtmlTemplates.renderStudentLogin(res.getErrorMessage(), null));
                return;
            }
            String token = sessionManager.createSession(res.getUser());
            HttpUtils.setSessionCookie(exchange, token);
            HttpUtils.redirect(exchange, "/student");
            return;
        }
        HttpUtils.redirect(exchange, "/student/login");
    }

    private void handleAdminLogin(HttpExchange exchange, String method, User currentUser) throws IOException {
        if (currentUser != null) {
            HttpUtils.redirect(exchange, currentUser.isAdmin() ? "/admin" : "/student");
            return;
        }
        if ("GET".equalsIgnoreCase(method)) {
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderAdminLogin(null));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
            String email = HttpUtils.firstParam(form, "email");
            String password = HttpUtils.firstParam(form, "password");
            LoginResult res = authService.loginForRole(email, password, "ADMIN");
            if (res.getUser() == null) {
                int code = res.isLocked() ? 429 : 401;
                HttpUtils.sendHtml(exchange, code, HtmlTemplates.renderAdminLogin(res.getErrorMessage()));
                return;
            }
            String token = sessionManager.createSession(res.getUser());
            HttpUtils.setSessionCookie(exchange, token);
            HttpUtils.redirect(exchange, "/admin");
            return;
        }
        HttpUtils.redirect(exchange, "/admin/login");
    }

    private void handleStudentRegister(HttpExchange exchange, String method, User currentUser) throws IOException {
        if (currentUser != null) {
            HttpUtils.redirect(exchange, currentUser.isAdmin() ? "/admin" : "/student");
            return;
        }
        if ("GET".equalsIgnoreCase(method)) {
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderStudentRegister(null, "", ""));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
            String name = HttpUtils.firstParam(form, "name");
            String email = HttpUtils.firstParam(form, "email");
            String password = HttpUtils.firstParam(form, "password");
            String confirm = HttpUtils.firstParam(form, "confirmPassword");
            try {
                authService.registerStudent(name, email, password, confirm);
                HttpUtils.redirect(exchange, "/student/login?registered=1");
            } catch (IllegalArgumentException e) {
                HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderStudentRegister(e.getMessage(), name, email));
            }
            return;
        }
        HttpUtils.redirect(exchange, "/student/register");
    }

    private void handleForgotPassword(HttpExchange exchange, String method) throws IOException {
        if ("GET".equalsIgnoreCase(method)) {
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderForgotPassword(null));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
            String email = HttpUtils.firstParam(form, "email");
            authService.requestStudentPasswordReset(email, mailService);
            // Always return the exact same message so account existence is never revealed
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderForgotPassword(GENERIC_FORGOT_MSG));
            return;
        }
        HttpUtils.redirect(exchange, "/student/forgot");
    }

    private void handleResetPassword(HttpExchange exchange, String method) throws IOException {
        if ("GET".equalsIgnoreCase(method)) {
            String token = HttpUtils.firstParam(HttpUtils.parseQuery(exchange), "token");
            if (authService.validateResetToken(token) == null) {
                HttpUtils.sendHtml(exchange, 400,
                        HtmlTemplates.renderResetError("This password reset link is invalid, already used, or has expired."));
                return;
            }
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderResetPassword(token, null));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
            String token = HttpUtils.firstParam(form, "token");
            String newPass = HttpUtils.firstParam(form, "newPassword");
            String confirm = HttpUtils.firstParam(form, "confirmPassword");
            if (authService.validateResetToken(token) == null) {
                HttpUtils.sendHtml(exchange, 400,
                        HtmlTemplates.renderResetError("This password reset link is invalid, already used, or has expired."));
                return;
            }
            try {
                authService.resetPasswordWithToken(token, newPass, confirm, sessionManager, mailService);
                HttpUtils.redirect(exchange, "/student/login?reset=1");
            } catch (IllegalArgumentException e) {
                HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderResetPassword(token, e.getMessage()));
            }
            return;
        }
        HttpUtils.redirect(exchange, "/student/forgot");
    }
}
