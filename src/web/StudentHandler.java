package web;

import agent.CourseRecommenderAgent;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import model.Course;
import model.Recommendation;
import model.StudentProfile;
import web.SkillAssessmentService.SkillGapItem;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Handles student routes (/student, /student/recommend, /student/history) and shared /courses, /rules.
 */
public class StudentHandler implements HttpHandler {
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final DataStore dataStore;
    private final SessionManager sessionManager;

    public StudentHandler(DataStore dataStore, SessionManager sessionManager) {
        this.dataStore = dataStore;
        this.sessionManager = sessionManager;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        if ("/courses".equals(path)) {
            User user = HttpUtils.requireAuthenticated(exchange, sessionManager, "/student/login");
            if (user == null) return;
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderCourseCatalog(user, dataStore.getCourses()));
            return;
        }
        if ("/rules".equals(path)) {
            User user = HttpUtils.requireAuthenticated(exchange, sessionManager, "/student/login");
            if (user == null) return;
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderRulesCatalog(user, dataStore.getRules()));
            return;
        }

        User student = HttpUtils.requireRole(exchange, sessionManager, "STUDENT", "/student/login");
        if (student == null) return;

        switch (path) {
            case "/student":
                List<AssessmentAttempt> studentAttempts = dataStore.getAssessmentsForUser(student.getId());
                List<HistoryEntry> studentHistory = dataStore.getHistoryForUser(student.getId());
                Map<String, String> verifiedSkills = dataStore.getLatestVerifiedSkillsForUser(student.getId());
                HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderStudentDashboard(
                        student, dataStore.getCourses().size(), dataStore.getRules().size(),
                        studentAttempts, studentHistory, verifiedSkills, dataStore.getCareers()));
                break;
            case "/student/recommend":
                handleRecommend(exchange, method, student);
                break;
            case "/student/history":
                List<AssessmentAttempt> attempts = dataStore.getAssessmentsForUser(student.getId());
                List<HistoryEntry> entries = dataStore.getHistoryForUser(student.getId());
                HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderStudentHistory(student, attempts, entries));
                break;
            default:
                HttpUtils.redirect(exchange, "/student");
                break;
        }
    }

    private void handleRecommend(HttpExchange exchange, String method, User student) throws IOException {
        Map<String, String> verified = dataStore.getLatestVerifiedSkillsForUser(student.getId());
        if ("GET".equalsIgnoreCase(method)) {
            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderProfileForm(
                    student, dataStore.getCourses(), dataStore.getCareers(), verified, null));
            return;
        }
        if ("POST".equalsIgnoreCase(method)) {
            Map<String, List<String>> form = HttpUtils.parseFormBody(exchange);
            processRecommendationSubmission(exchange, student, form, dataStore, verified);
            return;
        }
        HttpUtils.redirect(exchange, "/student/recommend");
    }

    /** Shared recommendation pipeline used by both /student/recommend and /student/skills-form. */
    public static void processRecommendationSubmission(HttpExchange exchange, User student,
                                                       Map<String, List<String>> form, DataStore dataStore,
                                                       Map<String, String> verifiedSkills) throws IOException {
        List<Course> catalog = dataStore.getCourses();
        try {
            Map<String, String> extraFacts = new LinkedHashMap<>();
            for (Map.Entry<String, String> e : verifiedSkills.entrySet()) {
                extraFacts.put(SkillAssessmentService.toFactKey(e.getKey()), e.getValue());
            }

            // Include optional extra known skills & skills to learn
            Map<String, String> combinedSkillsForGap = new LinkedHashMap<>(verifiedSkills);
            String extraSkillsRaw = HttpUtils.firstParam(form, "extraSkills").trim();
            if (!extraSkillsRaw.isEmpty()) {
                for (String s : extraSkillsRaw.split(",")) {
                    String trimmed = s.trim();
                    if (!trimmed.isEmpty()) {
                        extraFacts.putIfAbsent(SkillAssessmentService.toFactKey(trimmed), "Intermediate");
                        combinedSkillsForGap.putIfAbsent(trimmed, "Intermediate");
                    }
                }
            }
            String wantLearnRaw = HttpUtils.firstParam(form, "wantLearn").trim();
            if (!wantLearnRaw.isEmpty()) {
                extraFacts.put("want_learn", wantLearnRaw);
            }

            StudentProfile profile = parseAndValidateProfile(form, extraFacts);
            CourseRecommenderAgent agent = new CourseRecommenderAgent(catalog, dataStore.getRules());
            agent.perceive(profile);
            agent.reason();

            List<Recommendation> recs = agent.act();
            List<Recommendation> blocked = agent.getBlockedCourses();
            saveRunHistory(student, profile, recs, dataStore);

            CareerRequirement careerReq = dataStore.findCareer(profile.getCareerGoal());
            List<SkillGapItem> gaps = SkillAssessmentService.analyzeSkillGaps(careerReq, combinedSkillsForGap);
            List<String> roadmap = SkillAssessmentService.buildLearningRoadmap(gaps, recs, blocked, catalog);

            HttpUtils.sendHtml(exchange, 200, HtmlTemplates.renderResults(
                    student, profile, recs, blocked, agent.getTraceSteps(),
                    verifiedSkills, gaps, roadmap));
        } catch (IllegalArgumentException e) {
            HttpUtils.sendHtml(exchange, 400, HtmlTemplates.renderProfileForm(
                    student, catalog, dataStore.getCareers(), verifiedSkills, e.getMessage()));
        }
    }

    private static StudentProfile parseAndValidateProfile(Map<String, List<String>> form,
                                                          Map<String, String> extraFacts) {
        int semester;
        try {
            semester = Integer.parseInt(HttpUtils.firstParam(form, "semester").trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Semester must be a whole number between 1 and 8.");
        }
        if (semester < 1 || semester > 8) {
            throw new IllegalArgumentException("Semester must be between 1 and 8.");
        }

        double cgpa;
        try {
            cgpa = Double.parseDouble(HttpUtils.firstParam(form, "cgpa").trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("CGPA must be a valid number between 0.0 and 10.0.");
        }
        if (cgpa < 0.0 || cgpa > 10.0) {
            throw new IllegalArgumentException("CGPA must be between 0.0 and 10.0.");
        }

        String interest = HttpUtils.firstParam(form, "interest").trim();
        if (interest.isEmpty()) {
            throw new IllegalArgumentException("Interest area is required.");
        }
        String goal = HttpUtils.firstParam(form, "goal").trim();
        String level = HttpUtils.firstParam(form, "level").trim();
        List<String> completed = form.getOrDefault("completed", List.of());

        return new StudentProfile(semester, cgpa, interest, completed, goal, level, extraFacts);
    }

    private static void saveRunHistory(User student, StudentProfile profile,
                                       List<Recommendation> recs, DataStore dataStore) {
        String timestamp = LocalDateTime.now().format(TS_FORMAT);
        String goalPart = profile.getCareerGoal().isEmpty() ? "Undecided" : profile.getCareerGoal();
        String levelPart = profile.getSkillLevel().isEmpty() ? "Any" : profile.getSkillLevel();
        String summary = String.format("Sem %d | CGPA %.2f | Interest: %s | Level: %s | Goal: %s",
                profile.getSemester(), profile.getCgpa(), profile.getInterest(), levelPart, goalPart);
        List<String> courseNames = new ArrayList<>();
        for (Recommendation r : recs) {
            courseNames.add(r.getCourse().getName());
        }
        String recText = courseNames.isEmpty() ? "No eligible match" : String.join("; ", courseNames);
        dataStore.addHistory(new HistoryEntry(student.getId(), timestamp, summary, recText));
    }
}
