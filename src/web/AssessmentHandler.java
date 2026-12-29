package web;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import web.SkillAssessmentService.AssessmentFlowState;
import web.SkillAssessmentService.QuizAttempt;

import java.io.IOException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Handles the multi-step student Skill Assessment wizard and pre-filled Skills Form.
 */
public class AssessmentHandler implements HttpHandler {
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final DataStore dataStore;
    private final SessionManager sessionManager;
    private final Random rng = new SecureRandom();

    public AssessmentHandler(DataStore dataStore, SessionManager sessionManager) {
        this.dataStore = dataStore;
        this.sessionManager = sessionManager;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        User student = HttpUtils.requireRole(exchange, sessionManager, "STUDENT", "/student/login");
        if (student == null) return;

        AssessmentFlowState state = sessionManager.getAssessmentState(exchange);
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        switch (path) {
            case "/student/assess":
                handleProfileStep(exchange, method, student, state);
                break;
            case "/student/assess/skills":
                handleSkillSelection(exchange, method, student, state);
                break;
            case "/student/assess/quiz":
                handleQuizQuestion(exchange, method, student, state);
                break;
            case "/student/assess/confirm":
                handleSubmitConfirm(exchange, method, student, state);
                break;
            case "/student/assess/result":
                handleResultPage(exchange, student, state);
                break;
            case "/student/assess/next":
                handleNextSkill(exchange, student, state);
                break;
            case "/student/assess/retake":
                handleRetake(exchange, student, state);
                break;
            case "/student/skills-form":
                handleSkillsForm(exchange, method, student, state);
                break;
            default:
                HttpUtils.redirect(exchange, "/student/assess");
                break;
        }
    }

    private void handleProfileStep(HttpExchange exchange, String method, User student,
                                   AssessmentFlowState state) throws IOException {
        if ("GET".equalsIgnoreCase(method)) {
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderAssessProfile(student, null));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
            try {
                int semester = Integer.parseInt(HttpUtils.firstParam(form, "semester").trim());
                if (semester < 1 || semester > 8) {
                    throw new IllegalArgumentException("Semester must be between 1 and 8.");
                }
                double cgpa = Double.parseDouble(HttpUtils.firstParam(form, "cgpa").trim());
                if (cgpa < 0.0 || cgpa > 10.0) {
                    throw new IllegalArgumentException("CGPA must be between 0.0 and 10.0.");
                }
                String level = HttpUtils.firstParam(form, "declaredLevel").trim();
                if (!List.of("Beginner", "Intermediate", "Advanced").contains(level)) {
                    level = "Intermediate";
                }
                state.setSemester(semester);
                state.setCgpa(cgpa);
                state.setDeclaredLevel(level);
                HttpUtils.redirect(exchange, "/student/assess/skills");
            } catch (IllegalArgumentException e) {
                HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderAssessProfile(student,
                        "Please enter a valid semester (1-8) and CGPA (0.0-10.0)."));
            }
            return;
        }
        HttpUtils.redirect(exchange, "/student/assess");
    }

    private void handleSkillSelection(HttpExchange exchange, String method, User student,
                                      AssessmentFlowState state) throws IOException {
        if ("GET".equalsIgnoreCase(method)) {
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderSkillSelect(student, null));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
            List<String> chosen = form.getOrDefault("skills", List.of());
            if (chosen.isEmpty()) {
                HttpUtils.sendHtml(exchange, 400,
                        HtmlTemplates.renderSkillSelect(student, "Please select at least one skill to test."));
                return;
            }
            state.getSelectedSkills().clear();
            for (String s : chosen) {
                if (SkillAssessmentService.ALL_SKILLS.contains(s)) {
                    state.getSelectedSkills().add(s);
                }
            }
            if (state.getSelectedSkills().isEmpty()) {
                HttpUtils.sendHtml(exchange, 400,
                        HtmlTemplates.renderSkillSelect(student, "Please select valid skills."));
                return;
            }
            state.setTimerEnabled("1".equals(HttpUtils.firstParam(form, "timerEnabled")));
            state.setCurrentSkillIndex(0);
            QuizAttempt attempt = SkillAssessmentService.startQuizAttempt(
                    student.getId(), state.getSelectedSkills().get(0), dataStore.getQuestions(),
                    state.getDeclaredLevel(), state.getCgpa(), state.isTimerEnabled(), rng);
            state.setActiveAttempt(attempt);
            HttpUtils.redirect(exchange, "/student/assess/quiz?q=0");
            return;
        }
        HttpUtils.redirect(exchange, "/student/assess/skills");
    }

    private void handleQuizQuestion(HttpExchange exchange, String method, User student,
                                    AssessmentFlowState state) throws IOException {
        QuizAttempt attempt = state.getActiveAttempt();
        if (attempt == null || !attempt.getUserId().equals(student.getId()) || attempt.getQuestions().isEmpty()) {
            HttpUtils.redirect(exchange, "/student/assess/skills");
            return;
        }
        if (attempt.isSubmitted()) {
            HttpUtils.redirect(exchange, "/student/assess/result?attemptId=" + attempt.getAttemptId());
            return;
        }
        if (attempt.isTimerEnabled() && attempt.getRemainingSeconds() <= 0) {
            finalizeAttempt(student, state, attempt);
            HttpUtils.redirect(exchange, "/student/assess/result?attemptId=" + attempt.getAttemptId());
            return;
        }

        int total = attempt.getQuestions().size();
        if ("GET".equalsIgnoreCase(method)) {
            int qIdx = parseIndex(HttpUtils.firstParam(HttpUtils.parseQuery(exchange), "q"), 0, total - 1);
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderQuizQuestion(student, attempt, qIdx));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
            int qIdx = parseIndex(HttpUtils.firstParam(form, "q"), 0, total - 1);
            String choiceStr = HttpUtils.firstParam(form, "choice").trim();
            if (!choiceStr.isEmpty()) {
                try {
                    int choice = Integer.parseInt(choiceStr);
                    if (choice >= 0 && choice < 4) {
                        attempt.setAnswer(qIdx, choice);
                    }
                } catch (NumberFormatException ignored) {
                }
            }

            String nav = HttpUtils.firstParam(form, "nav");
            if ("autosubmit".equals(nav)) {
                finalizeAttempt(student, state, attempt);
                HttpUtils.redirect(exchange, "/student/assess/result?attemptId=" + attempt.getAttemptId());
            } else if ("prev".equals(nav)) {
                HttpUtils.redirect(exchange, "/student/assess/quiz?q=" + Math.max(0, qIdx - 1));
            } else if ("confirm".equals(nav)) {
                HttpUtils.redirect(exchange, "/student/assess/confirm");
            } else {
                int next = Math.min(total - 1, qIdx + 1);
                HttpUtils.redirect(exchange, "/student/assess/quiz?q=" + next);
            }
            return;
        }
        HttpUtils.redirect(exchange, "/student/assess/quiz?q=0");
    }

    private void handleSubmitConfirm(HttpExchange exchange, String method, User student,
                                     AssessmentFlowState state) throws IOException {
        QuizAttempt attempt = state.getActiveAttempt();
        if (attempt == null || !attempt.getUserId().equals(student.getId())) {
            HttpUtils.redirect(exchange, "/student/assess/skills");
            return;
        }
        if ("GET".equalsIgnoreCase(method)) {
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderSubmitConfirm(student, attempt));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            finalizeAttempt(student, state, attempt);
            HttpUtils.redirect(exchange, "/student/assess/result?attemptId=" + attempt.getAttemptId());
            return;
        }
        HttpUtils.redirect(exchange, "/student/assess/confirm");
    }

    private void handleResultPage(HttpExchange exchange, User student,
                                  AssessmentFlowState state) throws IOException {
        String attemptId = HttpUtils.firstParam(HttpUtils.parseQuery(exchange), "attemptId");
        QuizAttempt attempt = state.getAttemptById(attemptId);
        // Prevent any student from opening another student's or forged result
        if (attempt == null || !attempt.getUserId().equals(student.getId()) || !attempt.isSubmitted()) {
            HttpUtils.sendHtml(exchange, 403, HtmlTemplates.renderForbidden(student));
            return;
        }
        HttpUtils.sendHtml(exchange, 200,
                HtmlTemplates.renderQuizResult(student, attempt, state.hasMoreSkills()));
    }

    private void handleNextSkill(HttpExchange exchange, User student,
                                 AssessmentFlowState state) throws IOException {
        if (!state.hasMoreSkills()) {
            HttpUtils.redirect(exchange, "/student/skills-form");
            return;
        }
        int nextIdx = state.getCurrentSkillIndex() + 1;
        state.setCurrentSkillIndex(nextIdx);
        String nextSkill = state.getSelectedSkills().get(nextIdx);
        QuizAttempt attempt = SkillAssessmentService.startQuizAttempt(
                student.getId(), nextSkill, dataStore.getQuestions(),
                state.getDeclaredLevel(), state.getCgpa(), state.isTimerEnabled(), rng);
        state.setActiveAttempt(attempt);
        HttpUtils.redirect(exchange, "/student/assess/quiz?q=0");
    }

    private void handleRetake(HttpExchange exchange, User student,
                              AssessmentFlowState state) throws IOException {
        String rawSkill = HttpUtils.firstParam(HttpUtils.parseQuery(exchange), "skill").trim();
        String skill = SkillAssessmentService.ALL_SKILLS.stream()
                .filter(s -> s.equalsIgnoreCase(rawSkill))
                .findFirst().orElse(null);
        if (skill == null) {
            HttpUtils.redirect(exchange, "/student/assess/skills");
            return;
        }
        state.getSelectedSkills().clear();
        state.getSelectedSkills().add(skill);
        state.setCurrentSkillIndex(0);
        QuizAttempt attempt = SkillAssessmentService.startQuizAttempt(
                student.getId(), skill, dataStore.getQuestions(),
                state.getDeclaredLevel(), state.getCgpa(), state.isTimerEnabled(), rng);
        state.setActiveAttempt(attempt);
        HttpUtils.redirect(exchange, "/student/assess/quiz?q=0");
    }

    private void handleSkillsForm(HttpExchange exchange, String method, User student,
                                  AssessmentFlowState state) throws IOException {
        Map<String, String> verified = collectVerifiedSkills(student, state);
        if ("GET".equalsIgnoreCase(method)) {
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderSkillsForm(
                    student, state.getSemester(), state.getCgpa(), state.getDeclaredLevel(),
                    verified, dataStore.getCareers(), dataStore.getCourses(), null));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
            StudentHandler.processRecommendationSubmission(
                    exchange, student, form, dataStore, verified);
            return;
        }
        HttpUtils.redirect(exchange, "/student/skills-form");
    }

    private Map<String, String> collectVerifiedSkills(User student, AssessmentFlowState state) {
        Map<String, String> merged = new LinkedHashMap<>(dataStore.getLatestVerifiedSkillsForUser(student.getId()));
        for (Map.Entry<String, QuizAttempt> e : state.getCompletedAttempts().entrySet()) {
            merged.put(e.getKey(), e.getValue().getVerifiedLevel());
        }
        return merged;
    }

    private void finalizeAttempt(User student, AssessmentFlowState state, QuizAttempt attempt) {
        if (!attempt.isSubmitted()) {
            attempt.grade();
            state.getCompletedAttempts().put(attempt.getSkill(), attempt);
            String ts = LocalDateTime.now().format(TS_FORMAT);
            dataStore.addAssessment(new AssessmentAttempt(
                    student.getId(), attempt.getSkill(), attempt.getScore(), attempt.getVerifiedLevel(), ts));
        }
    }

    private int parseIndex(String raw, int min, int max) {
        try {
            int val = Integer.parseInt(raw.trim());
            return Math.max(min, Math.min(max, val));
        } catch (NumberFormatException e) {
            return min;
        }
    }
}
