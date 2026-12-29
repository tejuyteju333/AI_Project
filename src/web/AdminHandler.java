package web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import engine.Rule;
import model.Course;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Handles all admin routes (/admin/*) with strict role=ADMIN enforcement and delete confirmations.
 */
public class AdminHandler implements HttpHandler {
    private static final Set<String> NUMERIC_KEYS = Set.of("cgpa", "semester");
    private static final Set<String> ALLOWED_KEYS = Set.of(
            "interest", "cgpa", "semester", "completed", "goal", "level", "readiness", "skill", "track",
            "skill_java", "skill_python", "skill_c", "skill_cpp", "skill_sql_dbms",
            "skill_html_css_javascript", "skill_data_structures", "skill_networks", "want_learn");
    private static final Set<String> ALLOWED_OPS = Set.of("=", ">=", "<=", ">", "<", "contains");
    private static final Set<String> ALLOWED_DIFF = Set.of("EASY", "MEDIUM", "HARD");
    private static final Set<String> ALLOWED_ANS = Set.of("A", "B", "C", "D");

    private final DataStore dataStore;
    private final AuthService authService;
    private final SessionManager sessionManager;

    public AdminHandler(DataStore dataStore, AuthService authService, SessionManager sessionManager) {
        this.dataStore = dataStore;
        this.authService = authService;
        this.sessionManager = sessionManager;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        // Ensure no admin registration endpoint exists anywhere
        if ("/admin/register".equals(path)) {
            HttpUtils.sendHtml(exchange, 404, HtmlTemplates.renderNotFound(sessionManager.getSessionUser(exchange)));
            return;
        }

        User admin = HttpUtils.requireRole(exchange, sessionManager, "ADMIN", "/admin/login");
        if (admin == null) return;

        String method = exchange.getRequestMethod();
        switch (path) {
            case "/admin":
                Map<String, List<String>> q = HttpUtils.parseQuery(exchange);
                String msg = "reloaded".equals(HttpUtils.firstParam(q, "msg"))
                        ? "All knowledge base, question bank, and career files reloaded." : null;
                HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderAdminDashboard(
                        admin, dataStore.getStudents().size(), dataStore.getCourses().size(),
                        dataStore.getRules().size(), dataStore.getTotalRuns(),
                        dataStore.getQuestions().size(), dataStore.getTotalAssessments(),
                        dataStore.getAverageScorePerSkill(), dataStore.getPopularSkills(),
                        dataStore.getRecentStudents(5), msg));
                break;
            case "/admin/reload":
                if ("POST".equalsIgnoreCase(method)) {
                    dataStore.reloadKnowledgeBase();
                    HttpUtils.redirect(exchange, "/admin?msg=reloaded");
                } else {
                    HttpUtils.redirect(exchange, "/admin");
                }
                break;
            case "/admin/confirm-delete":
                handleConfirmDelete(exchange, admin);
                break;
            case "/admin/courses":
                handleCoursesPage(exchange, admin);
                break;
            case "/admin/courses/add":
                handleCourseAddOrEdit(exchange, admin, false);
                break;
            case "/admin/courses/edit":
                handleCourseAddOrEdit(exchange, admin, true);
                break;
            case "/admin/courses/delete":
                handleCourseDelete(exchange, admin);
                break;
            case "/admin/rules":
                handleRulesPage(exchange, admin);
                break;
            case "/admin/rules/add":
                handleRuleAddOrEdit(exchange, admin, false);
                break;
            case "/admin/rules/edit":
                handleRuleAddOrEdit(exchange, admin, true);
                break;
            case "/admin/rules/delete":
                handleRuleDelete(exchange, admin);
                break;
            case "/admin/questions":
                handleQuestionsPage(exchange, admin);
                break;
            case "/admin/questions/add":
                handleQuestionAddOrEdit(exchange, admin, false);
                break;
            case "/admin/questions/edit":
                handleQuestionAddOrEdit(exchange, admin, true);
                break;
            case "/admin/questions/delete":
                handleQuestionDelete(exchange, admin);
                break;
            case "/admin/careers":
                handleCareersPage(exchange, admin);
                break;
            case "/admin/careers/save":
                handleCareerSave(exchange, admin);
                break;
            case "/admin/careers/delete":
                handleCareerDelete(exchange, admin);
                break;
            case "/admin/students":
                Map<String, List<String>> sq = HttpUtils.parseQuery(exchange);
                HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderAdminStudents(
                        admin, dataStore.getStudents(), dataStore, messageFromCode(HttpUtils.firstParam(sq, "msg")), null));
                break;
            case "/admin/students/detail":
                handleStudentDetail(exchange, admin);
                break;
            case "/admin/students/toggle":
                handleStudentToggle(exchange, admin);
                break;
            case "/admin/students/delete":
                handleStudentDelete(exchange, admin);
                break;
            case "/admin/settings":
                Map<String, List<String>> stq = HttpUtils.parseQuery(exchange);
                HttpUtils.sendHtml(exchange, 200,
                        HtmlTemplates.renderAdminSettings(admin, messageFromCode(HttpUtils.firstParam(stq, "msg")), null));
                break;
            case "/admin/settings/password":
                handleChangePassword(exchange, admin);
                break;
            case "/admin/settings/add-admin":
                handleAddAdmin(exchange, admin);
                break;
            default:
                HttpUtils.redirect(exchange, "/admin");
                break;
        }
    }

    private void handleConfirmDelete(HttpExchange exchange, User admin) throws IOException {
        Map<String, List<String>> q = HttpUtils.parseQuery(exchange);
        String type = HttpUtils.firstParam(q, "type");
        String id = HttpUtils.firstParam(q, "id");
        String label = HttpUtils.firstParam(q, "label");
        if (label.isEmpty()) label = id;

        String postAction;
        String cancelUrl;
        switch (type) {
            case "course": postAction = "/admin/courses/delete"; cancelUrl = "/admin/courses"; break;
            case "rule": postAction = "/admin/rules/delete"; cancelUrl = "/admin/rules"; break;
            case "question": postAction = "/admin/questions/delete"; cancelUrl = "/admin/questions"; break;
            case "career": postAction = "/admin/careers/delete"; cancelUrl = "/admin/careers"; break;
            case "student": postAction = "/admin/students/delete"; cancelUrl = "/admin/students"; break;
            default: HttpUtils.redirect(exchange, "/admin"); return;
        }
        HttpUtils.sendHtml(exchange, 200,
                HtmlTemplates.renderAdminConfirmDelete(admin, type, id, label, postAction, cancelUrl));
    }

    private void handleCoursesPage(HttpExchange exchange, User admin) throws IOException {
        Map<String, List<String>> q = HttpUtils.parseQuery(exchange);
        String search = HttpUtils.firstParam(q, "search");
        String editId = HttpUtils.firstParam(q, "edit");
        Course editing = editId.isEmpty() ? null : dataStore.findCourseById(editId);
        HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderAdminCourses(
                admin, dataStore.searchCourses(search), search, editing,
                messageFromCode(HttpUtils.firstParam(q, "msg")), null));
    }

    private void handleCourseAddOrEdit(HttpExchange exchange, User admin, boolean isEdit) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpUtils.redirect(exchange, "/admin/courses");
            return;
        }
        Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
        try {
            Course course = parseCourseForm(form);
            if (isEdit) {
                dataStore.updateCourse(course);
                HttpUtils.redirect(exchange, "/admin/courses?msg=updated");
            } else {
                dataStore.addCourse(course);
                HttpUtils.redirect(exchange, "/admin/courses?msg=added");
            }
        } catch (IllegalArgumentException e) {
            HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAdminCourses(
                    admin, dataStore.getCourses(), "", null, null, e.getMessage()));
        }
    }

    private void handleCourseDelete(HttpExchange exchange, User admin) throws IOException {
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            String id = HttpUtils.firstParam(HttpUtils.parseFormBody(exchange), "id");
            try {
                dataStore.deleteCourse(id);
                HttpUtils.redirect(exchange, "/admin/courses?msg=deleted");
                return;
            } catch (IllegalArgumentException e) {
                HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAdminCourses(
                        admin, dataStore.getCourses(), "", null, null, e.getMessage()));
                return;
            }
        }
        HttpUtils.redirect(exchange, "/admin/courses");
    }

    private void handleRulesPage(HttpExchange exchange, User admin) throws IOException {
        Map<String, List<String>> q = HttpUtils.parseQuery(exchange);
        String editId = HttpUtils.firstParam(q, "edit");
        Rule editing = editId.isEmpty() ? null : dataStore.findRuleById(editId);
        HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderAdminRules(
                admin, dataStore.getRules(), dataStore.getCourses(), editing,
                messageFromCode(HttpUtils.firstParam(q, "msg")), null));
    }

    private void handleRuleAddOrEdit(HttpExchange exchange, User admin, boolean isEdit) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpUtils.redirect(exchange, "/admin/rules");
            return;
        }
        Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
        String originalId = HttpUtils.firstParam(form, "originalId").trim();
        try {
            String ruleText = buildAndValidateRuleLine(form, dataStore);
            if (isEdit) {
                dataStore.updateRule(originalId, ruleText);
                HttpUtils.redirect(exchange, "/admin/rules?msg=updated");
            } else {
                dataStore.addRule(ruleText);
                HttpUtils.redirect(exchange, "/admin/rules?msg=added");
            }
        } catch (IllegalArgumentException e) {
            Rule editing = isEdit ? dataStore.findRuleById(originalId) : null;
            HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAdminRules(
                    admin, dataStore.getRules(), dataStore.getCourses(), editing, null, e.getMessage()));
        }
    }

    private void handleRuleDelete(HttpExchange exchange, User admin) throws IOException {
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            String id = HttpUtils.firstParam(HttpUtils.parseFormBody(exchange), "id");
            try {
                dataStore.deleteRule(id);
                HttpUtils.redirect(exchange, "/admin/rules?msg=deleted");
                return;
            } catch (IllegalArgumentException e) {
                HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAdminRules(
                        admin, dataStore.getRules(), dataStore.getCourses(), null, null, e.getMessage()));
                return;
            }
        }
        HttpUtils.redirect(exchange, "/admin/rules");
    }

    private void handleQuestionsPage(HttpExchange exchange, User admin) throws IOException {
        Map<String, List<String>> q = HttpUtils.parseQuery(exchange);
        String skillFilter = HttpUtils.firstParam(q, "skill");
        String diffFilter = HttpUtils.firstParam(q, "difficulty");
        String editId = HttpUtils.firstParam(q, "edit");
        Question editing = editId.isEmpty() ? null : dataStore.findQuestionById(editId);
        List<Question> filtered = dataStore.filterQuestions(skillFilter, diffFilter);
        HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderAdminQuestions(
                admin, filtered, skillFilter, diffFilter, editing,
                messageFromCode(HttpUtils.firstParam(q, "msg")), null));
    }

    private void handleQuestionAddOrEdit(HttpExchange exchange, User admin, boolean isEdit) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpUtils.redirect(exchange, "/admin/questions");
            return;
        }
        Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
        try {
            Question q = parseQuestionForm(form);
            if (isEdit) {
                dataStore.updateQuestion(q);
                HttpUtils.redirect(exchange, "/admin/questions?msg=updated");
            } else {
                dataStore.addQuestion(q);
                HttpUtils.redirect(exchange, "/admin/questions?msg=added");
            }
        } catch (IllegalArgumentException e) {
            HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAdminQuestions(
                    admin, dataStore.getQuestions(), "ALL", "ALL", null, null, e.getMessage()));
        }
    }

    private void handleQuestionDelete(HttpExchange exchange, User admin) throws IOException {
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            String id = HttpUtils.firstParam(HttpUtils.parseFormBody(exchange), "id");
            try {
                dataStore.deleteQuestion(id);
                HttpUtils.redirect(exchange, "/admin/questions?msg=deleted");
                return;
            } catch (IllegalArgumentException e) {
                HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAdminQuestions(
                        admin, dataStore.getQuestions(), "ALL", "ALL", null, null, e.getMessage()));
                return;
            }
        }
        HttpUtils.redirect(exchange, "/admin/questions");
    }

    private void handleCareersPage(HttpExchange exchange, User admin) throws IOException {
        Map<String, List<String>> q = HttpUtils.parseQuery(exchange);
        String editGoal = HttpUtils.firstParam(q, "edit");
        CareerRequirement editing = editGoal.isEmpty() ? null : dataStore.findCareer(editGoal);
        HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderAdminCareers(
                admin, dataStore.getCareers(), editing, messageFromCode(HttpUtils.firstParam(q, "msg")), null));
    }

    private void handleCareerSave(HttpExchange exchange, User admin) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpUtils.redirect(exchange, "/admin/careers");
            return;
        }
        Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
        String goal = HttpUtils.firstParam(form, "careerGoal").trim();
        String reqRaw = HttpUtils.firstParam(form, "requiredSkills").trim();
        String minLevel = HttpUtils.firstParam(form, "minimumLevel").trim();
        if (goal.isEmpty() || reqRaw.isEmpty()) {
            HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAdminCareers(
                    admin, dataStore.getCareers(), null, null, "Career goal and required skills are required."));
            return;
        }
        Map<String, String> parsed = CareerRequirement.parseRequiredSkills(reqRaw, minLevel);
        if (parsed.isEmpty()) {
            HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAdminCareers(
                    admin, dataStore.getCareers(), null, null, "Enter at least one required skill (e.g., Python:Intermediate)."));
            return;
        }
        dataStore.saveOrUpdateCareer(new CareerRequirement(goal, parsed, minLevel));
        HttpUtils.redirect(exchange, "/admin/careers?msg=updated");
    }

    private void handleCareerDelete(HttpExchange exchange, User admin) throws IOException {
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            String goal = HttpUtils.firstParam(HttpUtils.parseFormBody(exchange), "careerGoal");
            try {
                dataStore.deleteCareer(goal);
                HttpUtils.redirect(exchange, "/admin/careers?msg=deleted");
                return;
            } catch (IllegalArgumentException e) {
                HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAdminCareers(
                        admin, dataStore.getCareers(), null, null, e.getMessage()));
                return;
            }
        }
        HttpUtils.redirect(exchange, "/admin/careers");
    }

    private void handleStudentDetail(HttpExchange exchange, User admin) throws IOException {
        String id = HttpUtils.firstParam(HttpUtils.parseQuery(exchange), "id");
        User student = dataStore.findUserById(id);
        if (student == null || student.isAdmin()) {
            HttpUtils.redirect(exchange, "/admin/students");
            return;
        }
        HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderAdminStudentDetail(
                admin, student, dataStore.getAssessmentsForUser(student.getId()),
                dataStore.getHistoryForUser(student.getId())));
    }

    private void handleStudentToggle(HttpExchange exchange, User admin) throws IOException {
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            String id = HttpUtils.firstParam(HttpUtils.parseFormBody(exchange), "id");
            User target = dataStore.findUserById(id);
            if (target != null && !target.isAdmin()) {
                boolean next = !target.isEnabled();
                dataStore.setUserEnabled(id, next);
                if (!next) sessionManager.invalidateUserSessions(id);
                HttpUtils.redirect(exchange, "/admin/students?msg=" + (next ? "enabled" : "disabled"));
                return;
            }
        }
        HttpUtils.redirect(exchange, "/admin/students");
    }

    private void handleStudentDelete(HttpExchange exchange, User admin) throws IOException {
        if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            String id = HttpUtils.firstParam(HttpUtils.parseFormBody(exchange), "id");
            try {
                dataStore.deleteStudent(id);
                sessionManager.invalidateUserSessions(id);
                HttpUtils.redirect(exchange, "/admin/students?msg=deleted");
                return;
            } catch (IllegalArgumentException e) {
                HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAdminStudents(
                        admin, dataStore.getStudents(), dataStore, null, e.getMessage()));
                return;
            }
        }
        HttpUtils.redirect(exchange, "/admin/students");
    }

    private void handleChangePassword(HttpExchange exchange, User admin) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpUtils.redirect(exchange, "/admin/settings");
            return;
        }
        Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
        try {
            authService.changeAdminPassword(admin,
                    HttpUtils.firstParam(form, "currentPassword"),
                    HttpUtils.firstParam(form, "newPassword"),
                    HttpUtils.firstParam(form, "confirmPassword"));
            HttpUtils.redirect(exchange, "/admin/settings?msg=password");
        } catch (IllegalArgumentException e) {
            HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAdminSettings(admin, null, e.getMessage()));
        }
    }

    private void handleAddAdmin(HttpExchange exchange, User admin) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpUtils.redirect(exchange, "/admin/settings");
            return;
        }
        Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
        try {
            authService.createAdminAccount(
                    HttpUtils.firstParam(form, "name"),
                    HttpUtils.firstParam(form, "email"),
                    HttpUtils.firstParam(form, "password"),
                    HttpUtils.firstParam(form, "confirmPassword"));
            HttpUtils.redirect(exchange, "/admin/settings?msg=adminadded");
        } catch (IllegalArgumentException e) {
            HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAdminSettings(admin, null, e.getMessage()));
        }
    }

    public static Question parseQuestionForm(Map<String, List<String>> form) {
        String id = HttpUtils.firstParam(form, "id").trim();
        String skill = HttpUtils.firstParam(form, "skill").trim();
        String diff = HttpUtils.firstParam(form, "difficulty").trim().toUpperCase();
        String text = HttpUtils.firstParam(form, "questionText").trim();
        String a = HttpUtils.firstParam(form, "optionA").trim();
        String b = HttpUtils.firstParam(form, "optionB").trim();
        String c = HttpUtils.firstParam(form, "optionC").trim();
        String d = HttpUtils.firstParam(form, "optionD").trim();
        String ans = HttpUtils.firstParam(form, "correctOption").trim().toUpperCase();
        String exp = HttpUtils.firstParam(form, "explanation").trim();

        if (id.isEmpty() || skill.isEmpty() || text.isEmpty() || exp.isEmpty()) {
            throw new IllegalArgumentException("Question ID, skill, question text, and explanation are required.");
        }
        if (a.isEmpty() || b.isEmpty() || c.isEmpty() || d.isEmpty()) {
            throw new IllegalArgumentException("All 4 answer options (A, B, C, D) must be non-empty.");
        }
        if (!ALLOWED_DIFF.contains(diff)) throw new IllegalArgumentException("Difficulty must be EASY, MEDIUM, or HARD.");
        if (!ALLOWED_ANS.contains(ans)) throw new IllegalArgumentException("Correct option must be A, B, C, or D.");
        return new Question(id, skill, diff, text, a, b, c, d, ans, exp);
    }

    public static String buildAndValidateRuleLine(Map<String, List<String>> form, DataStore store) {
        String ruleId = HttpUtils.firstParam(form, "ruleId").trim();
        if (!ruleId.matches("[A-Za-z0-9_-]{2,20}")) {
            throw new IllegalArgumentException("Rule ID must be 2-20 letters, digits, '_' or '-' (e.g., R86).");
        }
        int priority;
        try {
            priority = Integer.parseInt(HttpUtils.firstParam(form, "priority").trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Priority must be an integer between 1 and 10.");
        }
        if (priority < 1 || priority > 10) {
            throw new IllegalArgumentException("Priority must be between 1 and 10.");
        }

        List<String> conditions = new ArrayList<>();
        for (int idx = 1; idx <= 3; idx++) {
            String key = HttpUtils.firstParam(form, "condKey" + idx).trim();
            String op = HttpUtils.firstParam(form, "condOp" + idx).trim();
            String val = HttpUtils.firstParam(form, "condVal" + idx).trim();
            if (val.isEmpty()) {
                if (idx == 1) throw new IllegalArgumentException("Condition 1 value is required.");
                continue;
            }
            if (!ALLOWED_KEYS.contains(key)) throw new IllegalArgumentException("Unsupported attribute: " + key);
            if (!ALLOWED_OPS.contains(op)) throw new IllegalArgumentException("Unsupported operator: " + op);
            if (val.contains("|") || val.contains(" THEN ") || val.contains(" AND ")) {
                throw new IllegalArgumentException("Condition value cannot contain '|', 'AND', or 'THEN'.");
            }
            if (NUMERIC_KEYS.contains(key)) {
                if ("contains".equals(op)) throw new IllegalArgumentException("Numeric attribute '" + key + "' cannot use 'contains'.");
                try {
                    Double.parseDouble(val);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Attribute '" + key + "' requires a numeric value.");
                }
                conditions.add(key + op + val);
            } else {
                if (!"=".equals(op) && !"contains".equals(op)) {
                    throw new IllegalArgumentException("Text attribute '" + key + "' must use '=' or 'contains'.");
                }
                conditions.add("contains".equals(op)
                        ? key + " contains \"" + val.replace("\"", "") + "\""
                        : key + "=" + val);
            }
        }

        String actionType = HttpUtils.firstParam(form, "actionType").trim();
        String actionClause;
        if ("ASSERT".equalsIgnoreCase(actionType)) {
            String assertKv = HttpUtils.firstParam(form, "assertValue").trim();
            int eq = assertKv.indexOf('=');
            if (eq < 1 || eq == assertKv.length() - 1 || assertKv.contains("|")) {
                throw new IllegalArgumentException("ASSERT action must be in 'key=value' format.");
            }
            actionClause = "ASSERT " + assertKv;
        } else {
            String courseName = HttpUtils.firstParam(form, "courseName").trim();
            boolean exists = store.getCourses().stream().anyMatch(c -> c.getName().equalsIgnoreCase(courseName));
            if (!exists) throw new IllegalArgumentException("Please select a valid course from the catalog.");
            actionClause = "RECOMMEND \"" + courseName + "\"";
        }

        String ruleLine = ruleId + " | priority=" + priority + " | IF "
                + String.join(" AND ", conditions) + " THEN " + actionClause;
        Rule.parse(ruleLine);
        return ruleLine;
    }

    private Course parseCourseForm(Map<String, List<String>> form) {
        String id = HttpUtils.firstParam(form, "id").trim();
        String name = HttpUtils.firstParam(form, "name").trim();
        String domain = HttpUtils.firstParam(form, "domain").trim();
        String difficulty = HttpUtils.firstParam(form, "difficulty").trim();
        String rawPrereqs = HttpUtils.firstParam(form, "prerequisites").trim();
        String careerOutcome = HttpUtils.firstParam(form, "careerOutcome").trim();

        if (id.isEmpty() || name.isEmpty() || domain.isEmpty() || difficulty.isEmpty() || careerOutcome.isEmpty()) {
            throw new IllegalArgumentException("All course fields except prerequisites are required.");
        }
        int credits;
        try {
            credits = Integer.parseInt(HttpUtils.firstParam(form, "credits").trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Credits must be a number between 1 and 10.");
        }
        if (credits < 1 || credits > 10) throw new IllegalArgumentException("Credits must be between 1 and 10.");

        List<String> prereqs = new ArrayList<>();
        if (!rawPrereqs.isEmpty() && !rawPrereqs.equalsIgnoreCase("NONE")) {
            for (String p : rawPrereqs.split(";")) {
                String trimmed = p.trim();
                if (!trimmed.isEmpty()) prereqs.add(trimmed);
            }
        }
        return new Course(id, name, domain, difficulty, prereqs, credits, careerOutcome);
    }

    private String messageFromCode(String code) {
        switch (code) {
            case "added": return "Item added and knowledge base reloaded.";
            case "updated": return "Item updated and knowledge base reloaded.";
            case "deleted": return "Item deleted and knowledge base reloaded.";
            case "enabled": return "Student account enabled.";
            case "disabled": return "Student account disabled and active sessions cleared.";
            case "password": return "Admin password updated successfully.";
            case "adminadded": return "New admin account created successfully.";
            default: return null;
        }
    }
}
