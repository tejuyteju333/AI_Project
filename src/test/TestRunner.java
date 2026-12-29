package test;

import agent.CourseRecommenderAgent;
import engine.InferenceEngine;
import engine.InferenceEngine.InferenceResult;
import engine.Rule;
import engine.WorkingMemory;
import engine.Fact;
import kb.KnowledgeBaseLoader;
import model.Course;
import model.Recommendation;
import model.StudentProfile;
import web.AdminHandler;
import web.AuthService;
import web.AuthService.LoginResult;
import web.CareerRequirement;
import web.DataStore;
import web.MailService;
import web.Question;
import web.ResetToken;
import web.SkillAssessmentService;
import web.SkillAssessmentService.QuizAttempt;
import web.SkillAssessmentService.SkillGapItem;
import web.User;
import web.WebServer;

import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Plain-Java test runner printing PASS/FAIL for each required inference and web scenario.
 */
public class TestRunner {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        List<Course> catalog = KnowledgeBaseLoader.loadCourses("data/courses.csv");
        List<Rule> kbRules = KnowledgeBaseLoader.loadRules("data/rules.txt");

        runTest("testSingleRuleMatch", () -> testSingleRuleMatch(catalog, kbRules));
        runTest("testChainedRules", () -> testChainedRules(catalog, kbRules));
        runTest("testConflictResolution", () -> testConflictResolution(catalog));
        runTest("testUnmetPrerequisite", () -> testUnmetPrerequisite(catalog, kbRules));
        runTest("testNoMatch", () -> testNoMatch(catalog, kbRules));
        runTest("testNoDuplicatesAndNoLoops", () -> testNoDuplicatesAndNoLoops(catalog));
        runTest("testRegistrationAndSaltedHash", TestRunner::testRegistrationAndSaltedHash);
        runTest("testLoginAndWrongPassword", TestRunner::testLoginAndWrongPassword);
        runTest("testRoleAccessChecks", TestRunner::testRoleAccessChecks);
        runTest("testFallbackRules", () -> testFallbackRules(catalog, kbRules));
        runTest("testAdminRuleValidation", TestRunner::testAdminRuleValidation);
        runTest("testScoringAndLevelMapping", TestRunner::testScoringAndLevelMapping);
        runTest("testQuestionSelection", TestRunner::testQuestionSelection);
        runTest("testSkillFactsReachingEngine", () -> testSkillFactsReachingEngine(catalog, kbRules));
        runTest("testSkillGapAnalysis", () -> testSkillGapAnalysis(catalog));
        runTest("testSeparatePortalsAndNoAdminRegister", TestRunner::testSeparatePortalsAndNoAdminRegister);
        runTest("testBruteForceLockout", TestRunner::testBruteForceLockout);
        runTest("testResetTokenLifecycle", TestRunner::testResetTokenLifecycle);
        runTest("testFreshDataDirSeedingAndHealth", TestRunner::testFreshDataDirSeedingAndHealth);
        runTest("testMailServiceJsonAndConfig", TestRunner::testMailServiceJsonAndConfig);

        System.out.printf("%nSummary: %d passed, %d failed%n", passed, failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void testSingleRuleMatch(List<Course> catalog, List<Rule> kbRules) {
        CourseRecommenderAgent agent = new CourseRecommenderAgent(catalog, kbRules);
        agent.perceive(new StudentProfile(4, 7.4, "AI",
                List.of("Python Programming", "Linear Algebra & Probability"), "ML Engineer"));
        agent.reason();

        List<Recommendation> recs = agent.act();
        assertTrue(containsCourse(recs, "Machine Learning"),
                "Expected Machine Learning to be recommended via R08");
    }

    private static void testChainedRules(List<Course> catalog, List<Rule> kbRules) {
        CourseRecommenderAgent agent = new CourseRecommenderAgent(catalog, kbRules);
        agent.perceive(new StudentProfile(5, 8.6, "AI",
                List.of("Python Programming", "Linear Algebra & Probability", "Machine Learning"),
                "AI Researcher"));
        agent.reason();

        List<Recommendation> recs = agent.act();
        String trace = agent.getRuleTrace();
        assertTrue(trace.contains("Fired R01") && trace.contains("Fired R07") && trace.contains("Fired R09"),
                "Expected chained rules R01 -> R07 -> R09 to fire");
        assertTrue(containsCourse(recs, "Deep Learning"),
                "Expected Deep Learning to be recommended after chaining");
    }

    private static void testConflictResolution(List<Course> catalog) {
        List<Rule> customRules = List.of(
                Rule.parse("R_LOW | priority=5 | IF interest=AI THEN RECOMMEND \"Machine Learning\""),
                Rule.parse("R_TIE_FEWER | priority=8 | IF interest=AI THEN RECOMMEND \"Data Science & Analytics\""),
                Rule.parse("R_TIE_MORE | priority=8 | IF interest=AI AND cgpa>=7.0 THEN RECOMMEND \"Deep Learning\"")
        );
        WorkingMemory wm = new WorkingMemory();
        wm.addFact(new Fact("interest", "AI"));
        wm.addFact(new Fact("cgpa", "8.0"));
        wm.addFact(new Fact("completed", "Python Programming"));
        wm.addFact(new Fact("completed", "Linear Algebra & Probability"));
        wm.addFact(new Fact("completed", "Machine Learning"));

        InferenceResult res = new InferenceEngine().run(wm, customRules, catalog);
        List<String> trace = res.getExplanation().getTraceEntries();

        assertTrue(trace.size() == 3, "Expected all 3 matching rules to fire once");
        assertTrue(trace.get(0).contains("Fired R_TIE_MORE"),
                "Expected priority=8 with 2 conditions to fire first");
        assertTrue(trace.get(1).contains("Fired R_TIE_FEWER"),
                "Expected priority=8 with 1 condition to fire second");
        assertTrue(trace.get(2).contains("Fired R_LOW"),
                "Expected priority=5 to fire last");
    }

    private static void testUnmetPrerequisite(List<Course> catalog, List<Rule> kbRules) {
        CourseRecommenderAgent agent = new CourseRecommenderAgent(catalog, kbRules);
        // Matches R08 (interest=AI, completed contains Python, cgpa>=7.0), but misses Linear Algebra & Probability
        agent.perceive(new StudentProfile(4, 7.8, "AI", List.of("Python Programming"), "ML Engineer"));
        agent.reason();

        assertTrue(!containsCourse(agent.act(), "Machine Learning"),
                "Machine Learning must NOT be recommended when Linear Algebra & Probability is missing");
        assertTrue(containsCourse(agent.getBlockedCourses(), "Machine Learning"),
                "Machine Learning must appear in blocked courses");
        assertTrue(agent.explain().contains("available after completing Linear Algebra & Probability"),
                "Explanation must specify missing prerequisite");
    }

    private static void testNoMatch(List<Course> catalog, List<Rule> kbRules) {
        CourseRecommenderAgent agent = new CourseRecommenderAgent(catalog, kbRules);
        agent.perceive(new StudentProfile(2, 6.8, "Robotics", new ArrayList<>(), "Hardware Engineer"));
        agent.reason();

        assertTrue(agent.act().isEmpty(), "Expected 0 recommendations when no rules match");
        assertTrue(agent.getBlockedCourses().isEmpty(), "Expected 0 blocked courses when no rules match");
        assertTrue(agent.getRuleTrace().contains("No rules fired"),
                "Trace should state that no rules fired");
    }

    private static void testNoDuplicatesAndNoLoops(List<Course> catalog) {
        List<Rule> customRules = List.of(
                Rule.parse("R1 | priority=9 | IF interest=AI THEN ASSERT focus=AI"),
                Rule.parse("R2 | priority=8 | IF focus=AI THEN ASSERT focus=AI"),
                Rule.parse("R3 | priority=8 | IF interest=AI THEN RECOMMEND \"Python Programming\""),
                Rule.parse("R4 | priority=7 | IF focus=AI THEN RECOMMEND \"Python Programming\"")
        );
        WorkingMemory wm = new WorkingMemory();
        wm.addFact(new Fact("interest", "AI"));

        InferenceResult res = new InferenceEngine().run(wm, customRules, catalog);
        assertTrue(res.getRecommended().size() == 1,
                "Duplicate recommendations for the same course must be suppressed");
        assertTrue(res.getExplanation().getTraceEntries().size() == 4,
                "Engine must terminate cleanly without infinite loops");
    }

    private static void testRegistrationAndSaltedHash() {
        try {
            Path tempDir = Files.createTempDirectory("courseai-reg-test");
            DataStore store = createTempStore(tempDir);
            store.initialize();
            AuthService auth = new AuthService(store);

            User student = auth.registerStudent("Asha", "asha@college.edu", "Secret123");
            assertTrue("STUDENT".equals(student.getRole()), "Registered user must have role STUDENT");
            assertTrue(!student.getPasswordHash().contains("Secret123"), "Password must never be stored in plain text");
            assertTrue(student.getPasswordHash().contains(":"), "Password hash must include salt:digest");

            boolean duplicateRejected = false;
            try {
                auth.registerStudent("Asha 2", "asha@college.edu", "Secret123");
            } catch (IllegalArgumentException expected) {
                duplicateRejected = true;
            }
            assertTrue(duplicateRejected, "Duplicate email registration must be rejected");
        } catch (Exception e) {
            throw new AssertionError(e.getMessage(), e);
        }
    }

    private static void testLoginAndWrongPassword() {
        try {
            Path tempDir = Files.createTempDirectory("courseai-login-test");
            DataStore store = createTempStore(tempDir);
            store.initialize();
            AuthService auth = new AuthService(store);
            auth.seedAdminIfMissing();
            auth.registerStudent("Ravi", "ravi@college.edu", "Pass1234");

            assertTrue(auth.login("admin@group15.com", "Admin@123") != null, "Seeded admin should log in");
            assertTrue(auth.login("ravi@college.edu", "Pass1234") != null, "Registered student should log in");
            assertTrue(auth.login("ravi@college.edu", "WrongPass") == null, "Wrong password must return null");
            assertTrue(auth.login("unknown@college.edu", "Pass1234") == null, "Unknown email must return null");
        } catch (Exception e) {
            throw new AssertionError(e.getMessage(), e);
        }
    }

    private static void testRoleAccessChecks() {
        WebServer server = null;
        try {
            Path tempDir = Files.createTempDirectory("courseai-web-test");
            DataStore store = createTempStore(tempDir);
            server = new WebServer(0, store);
            server.getAuthService().registerStudent("Priya", "priya@college.edu", "Student@123");
            server.start();

            String baseUrl = "http://localhost:" + server.getPort();
            HttpClient anonClient = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

            HttpResponse<String> anonStudent = anonClient.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/student")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertTrue(anonStudent.statusCode() == 302 && "/student/login".equals(anonStudent.headers().firstValue("Location").orElse("")),
                    "Unauthenticated /student must redirect to /student/login");

            HttpResponse<String> anonAdmin = anonClient.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/admin")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertTrue(anonAdmin.statusCode() == 302 && "/admin/login".equals(anonAdmin.headers().firstValue("Location").orElse("")),
                    "Unauthenticated /admin must redirect to /admin/login");

            // Login as STUDENT and verify 200 on /student and 403 on /admin
            HttpClient studentClient = HttpClient.newBuilder()
                    .cookieHandler(new CookieManager())
                    .followRedirects(HttpClient.Redirect.NEVER).build();
            postForm(studentClient, baseUrl + "/student/login", "email", "priya@college.edu", "password", "Student@123");

            HttpResponse<String> studentDash = studentClient.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/student")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertTrue(studentDash.statusCode() == 200, "Logged-in student must access /student");

            HttpResponse<String> studentHitsAdmin = studentClient.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/admin")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertTrue(studentHitsAdmin.statusCode() == 403, "Student accessing /admin must receive 403");

            HttpResponse<String> studentForgedResult = studentClient.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/student/assess/result?attemptId=other-user-attempt")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertTrue(studentForgedResult.statusCode() == 403, "Student opening another user's result must receive 403");

            // Login as ADMIN and verify 200 on /admin and 403 on /student
            HttpClient adminClient = HttpClient.newBuilder()
                    .cookieHandler(new CookieManager())
                    .followRedirects(HttpClient.Redirect.NEVER).build();
            postForm(adminClient, baseUrl + "/admin/login", "email", "admin@group15.com", "password", "Admin@123");

            HttpResponse<String> adminDash = adminClient.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/admin")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertTrue(adminDash.statusCode() == 200, "Logged-in admin must access /admin");

            HttpResponse<String> adminHitsStudent = adminClient.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/student")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertTrue(adminHitsStudent.statusCode() == 403, "Admin accessing /student must receive 403");
        } catch (Exception e) {
            throw new AssertionError(e.getMessage(), e);
        } finally {
            if (server != null) {
                server.stop();
            }
        }
    }

    private static DataStore createTempStore(Path tempDir) throws Exception {
        Path coursesCopy = tempDir.resolve("courses.csv");
        Path rulesCopy = tempDir.resolve("rules.txt");
        Files.copy(Path.of("data/courses.csv"), coursesCopy);
        Files.copy(Path.of("data/rules.txt"), rulesCopy);
        return new DataStore(coursesCopy.toString(), rulesCopy.toString(),
                tempDir.resolve("users.csv").toString(), tempDir.resolve("history.csv").toString());
    }

    private static HttpResponse<String> postForm(HttpClient client, String url, String k1, String v1, String k2, String v2)
            throws Exception {
        String body = URLEncoder.encode(k1, StandardCharsets.UTF_8) + "=" + URLEncoder.encode(v1, StandardCharsets.UTF_8)
                + "&" + URLEncoder.encode(k2, StandardCharsets.UTF_8) + "=" + URLEncoder.encode(v2, StandardCharsets.UTF_8);
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private static void testFallbackRules(List<Course> catalog, List<Rule> kbRules) {
        assertTrue(catalog.size() >= 50, "Catalog must contain at least 50 courses");
        assertTrue(kbRules.size() >= 60, "Rule base must contain at least 60 rules");

        CourseRecommenderAgent agent = new CourseRecommenderAgent(catalog, kbRules);
        // Semester 5 student with uncommon interest and no prerequisites completed
        agent.perceive(new StudentProfile(5, 6.0, "Quantum", List.of(), "", ""));
        agent.reason();

        List<Recommendation> recs = agent.act();
        assertTrue(!recs.isEmpty(), "Fallback core rules must recommend useful courses for semester 5");

        Rule r08 = kbRules.stream().filter(r -> "R08".equals(r.getId())).findFirst().orElseThrow();
        assertTrue(r08.toReadableString().contains("IF interest = AI AND completed contains Python AND cgpa >= 7.0 THEN recommend Machine Learning (priority 8)"),
                "Readable rule format must match expected IF-THEN syntax");
    }

    private static void testAdminRuleValidation() {
        try {
            Path tempDir = Files.createTempDirectory("courseai-rule-test");
            DataStore store = createTempStore(tempDir);
            store.initialize();
            int initialCount = store.getRules().size();

            Map<String, List<String>> validForm = Map.of(
                    "ruleId", List.of("R999"),
                    "priority", List.of("8"),
                    "condKey1", List.of("interest"),
                    "condOp1", List.of("="),
                    "condVal1", List.of("AI"),
                    "condKey2", List.of("cgpa"),
                    "condOp2", List.of(">="),
                    "condVal2", List.of("7.5"),
                    "actionType", List.of("RECOMMEND"),
                    "courseName", List.of("Machine Learning")
            );
            String ruleLine = AdminHandler.buildAndValidateRuleLine(validForm, store);
            store.addRule(ruleLine);
            assertTrue(store.getRules().size() == initialCount + 1, "Valid rule must be added and reloaded");

            // Malformed rule: non-numeric value for cgpa
            Map<String, List<String>> invalidForm = Map.of(
                    "ruleId", List.of("R1000"),
                    "priority", List.of("8"),
                    "condKey1", List.of("cgpa"),
                    "condOp1", List.of(">="),
                    "condVal1", List.of("notANumber"),
                    "actionType", List.of("RECOMMEND"),
                    "courseName", List.of("Machine Learning")
            );
            boolean rejected = false;
            try {
                AdminHandler.buildAndValidateRuleLine(invalidForm, store);
            } catch (IllegalArgumentException expected) {
                rejected = true;
            }
            assertTrue(rejected, "Malformed rule must be rejected");
            assertTrue(store.getRules().size() == initialCount + 1, "Failed validation must not modify rules.txt");
        } catch (Exception e) {
            throw new AssertionError(e.getMessage(), e);
        }
    }

    private static void testScoringAndLevelMapping() {
        assertTrue("Beginner".equals(SkillAssessmentService.scoreToLevel(0)), "Score 0 must map to Beginner");
        assertTrue("Beginner".equals(SkillAssessmentService.scoreToLevel(3)), "Score 3 must map to Beginner");
        assertTrue("Intermediate".equals(SkillAssessmentService.scoreToLevel(4)), "Score 4 must map to Intermediate");
        assertTrue("Intermediate".equals(SkillAssessmentService.scoreToLevel(7)), "Score 7 must map to Intermediate");
        assertTrue("Advanced".equals(SkillAssessmentService.scoreToLevel(8)), "Score 8 must map to Advanced");
        assertTrue("Advanced".equals(SkillAssessmentService.scoreToLevel(10)), "Score 10 must map to Advanced");

        try {
            DataStore store = new DataStore();
            store.initialize();
            QuizAttempt attempt = SkillAssessmentService.startQuizAttempt(
                    "U1", "Python", store.getQuestions(), "Intermediate", 7.5, false, new Random(42));
            for (int i = 0; i < 10; i++) {
                int correct = attempt.getQuestions().get(i).getCorrectIndex();
                attempt.setAnswer(i, i < 8 ? correct : (correct + 1) % 4);
            }
            attempt.grade();
            assertTrue(attempt.getScore() == 8, "Expected graded score 8/10");
            assertTrue("Advanced".equals(attempt.getVerifiedLevel()), "Score 8 must yield Advanced");
            assertTrue(attempt.getWrongAnswers().size() == 2, "Expected 2 wrong-answer explanations");
        } catch (Exception e) {
            throw new AssertionError(e.getMessage(), e);
        }
    }

    private static void testQuestionSelection() {
        try {
            DataStore store = new DataStore();
            store.initialize();
            List<Question> bank = store.getQuestions();
            assertTrue(bank.size() >= 120, "Question bank must contain at least 120 questions");

            for (String skill : SkillAssessmentService.ALL_SKILLS) {
                List<Question> picked = SkillAssessmentService.selectQuestions(
                        bank, skill, "Intermediate", 7.5, 10, new Random(123));
                assertTrue(picked.size() == 10, "Expected 10 questions for skill " + skill);
                Set<String> ids = new HashSet<>();
                for (Question q : picked) {
                    ids.add(q.getId());
                }
                assertTrue(ids.size() == 10, "All 10 selected questions must be unique for " + skill);
            }

            List<Question> beginnerSet = SkillAssessmentService.selectQuestions(
                    bank, "Java", "Beginner", 6.5, 10, new Random(7));
            long easyCount = beginnerSet.stream().filter(q -> "EASY".equals(q.getDifficulty())).count();
            assertTrue(easyCount >= 5, "Beginner selection should be easy-heavy");

            List<Question> advSet = SkillAssessmentService.selectQuestions(
                    bank, "Java", "Advanced", 8.8, 10, new Random(7));
            long hardCount = advSet.stream().filter(q -> "HARD".equals(q.getDifficulty())).count();
            assertTrue(hardCount >= 4, "Advanced selection should be hard-heavy");
        } catch (Exception e) {
            throw new AssertionError(e.getMessage(), e);
        }
    }

    private static void testSkillFactsReachingEngine(List<Course> catalog, List<Rule> kbRules) {
        CourseRecommenderAgent agent = new CourseRecommenderAgent(catalog, kbRules);
        Map<String, String> verifiedFacts = Map.of(
                SkillAssessmentService.toFactKey("Python"), "Advanced"
        );
        agent.perceive(new StudentProfile(
                5, 8.0, "AI",
                List.of("Python Programming", "Linear Algebra & Probability"),
                "AI Engineer", "Advanced", verifiedFacts));
        agent.reason();

        String trace = agent.getRuleTrace();
        assertTrue(trace.contains("Fired R86") || trace.contains("Fired R87"),
                "Verified skill_python=Advanced fact must trigger skill-based rule R86/R87");
        assertTrue(containsCourse(agent.act(), "Machine Learning"),
                "Machine Learning must be recommended when skill_python=Advanced");
    }

    private static void testSkillGapAnalysis(List<Course> catalog) {
        try {
            DataStore store = new DataStore();
            store.initialize();
            CareerRequirement aiEng = store.findCareer("AI Engineer");
            assertTrue(aiEng != null, "AI Engineer career must exist in careers.csv");

            Map<String, String> studentSkills = Map.of(
                    "Python", "Advanced",
                    "Data Structures", "Beginner"
                    // SQL/DBMS intentionally omitted -> Missing
            );
            List<SkillGapItem> gaps = SkillAssessmentService.analyzeSkillGaps(aiEng, studentSkills);
            assertTrue(gaps.size() == 3, "Expected 3 skill gap items for AI Engineer");
            assertTrue("Strong".equals(gaps.get(0).getStatus()), "Python Advanced >= Intermediate -> Strong");
            assertTrue("Needs Improvement".equals(gaps.get(1).getStatus()),
                    "Data Structures Beginner < Intermediate -> Needs Improvement");
            assertTrue("Not tested yet".equals(gaps.get(2).getStatus()), "Omitted SQL/DBMS -> Not tested yet");

            List<String> roadmap = SkillAssessmentService.buildLearningRoadmap(gaps, List.of(), List.of(), catalog);
            assertTrue(roadmap.size() >= 2, "Roadmap must include steps for missing/weak skills");
        } catch (Exception e) {
            throw new AssertionError(e.getMessage(), e);
        }
    }

    private static void testSeparatePortalsAndNoAdminRegister() {
        WebServer server = null;
        try {
            Path tempDir = Files.createTempDirectory("courseai-portal-test");
            DataStore store = createTempStore(tempDir);
            server = new WebServer(0, store);
            server.getAuthService().registerStudent("Kiran", "kiran@college.edu", "Student@123", "Student@123");
            server.start();

            String baseUrl = "http://localhost:" + server.getPort();
            HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

            // Student cannot log in on /admin/login
            HttpResponse<String> studentOnAdmin = postForm(client, baseUrl + "/admin/login",
                    "email", "kiran@college.edu", "password", "Student@123");
            assertTrue(studentOnAdmin.statusCode() == 401 && studentOnAdmin.body().contains("Invalid email or password"),
                    "Student must not log in on /admin/login");

            // Admin cannot log in on /student/login
            HttpResponse<String> adminOnStudent = postForm(client, baseUrl + "/student/login",
                    "email", "admin@group15.com", "password", "Admin@123");
            assertTrue(adminOnStudent.statusCode() == 401 && adminOnStudent.body().contains("Invalid email or password"),
                    "Admin must not log in on /student/login");

            // No public admin registration route exists
            HttpResponse<String> adminRegGet = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/admin/register")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertTrue(adminRegGet.statusCode() == 404, "GET /admin/register must return 404");

            HttpResponse<String> adminRegPost = postForm(client, baseUrl + "/admin/register",
                    "email", "hacker@college.edu", "password", "Hacker@123");
            assertTrue(adminRegPost.statusCode() == 404, "POST /admin/register must return 404");
        } catch (Exception e) {
            throw new AssertionError(e.getMessage(), e);
        } finally {
            if (server != null) server.stop();
        }
    }

    private static void testBruteForceLockout() {
        try {
            Path tempDir = Files.createTempDirectory("courseai-lock-test");
            DataStore store = createTempStore(tempDir);
            store.initialize();
            AuthService auth = new AuthService(store);
            auth.registerStudent("Meera", "meera@college.edu", "Meera@123", "Meera@123");

            for (int i = 0; i < 5; i++) {
                LoginResult fail = auth.loginForRole("meera@college.edu", "WrongPass", "STUDENT");
                assertTrue(fail.getUser() == null, "Wrong password attempt must fail");
            }
            LoginResult locked = auth.loginForRole("meera@college.edu", "Meera@123", "STUDENT");
            assertTrue(locked.getUser() == null && locked.isLocked(),
                    "Account login must be locked for 1 minute after 5 failed attempts");
        } catch (Exception e) {
            throw new AssertionError(e.getMessage(), e);
        }
    }

    private static void testResetTokenLifecycle() {
        WebServer server = null;
        try {
            Path tempDir = Files.createTempDirectory("courseai-reset-test");
            DataStore store = createTempStore(tempDir);
            MailService mail = new MailService(tempDir.resolve("missing.properties").toString());
            server = new WebServer(0, store, mail);
            User student = server.getAuthService().registerStudent("Neha", "neha@college.edu", "OldPass@123", "OldPass@123");
            server.start();

            String baseUrl = "http://localhost:" + server.getPort();
            HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

            // Unknown email gets identical HTTP response as known email
            HttpResponse<String> knownResp = postForm(client, baseUrl + "/student/forgot", "email", "neha@college.edu", "x", "y");
            HttpResponse<String> unknownResp = postForm(client, baseUrl + "/student/forgot", "email", "unknown@college.edu", "x", "y");
            assertTrue(knownResp.statusCode() == 200 && unknownResp.statusCode() == 200, "Forgot must return 200");
            assertTrue(knownResp.body().equals(unknownResp.body()),
                    "Unknown email must get exact same response as known email");

            // Expired token (>15 min old) must be rejected
            String expiredRaw = "expired-test-token-123";
            store.addResetToken(new ResetToken(AuthService.sha256Hex(expiredRaw), student.getId(),
                    System.currentTimeMillis() - 1000L, false));
            assertTrue(server.getAuthService().validateResetToken(expiredRaw) == null,
                    "Expired token must be rejected");

            // Valid token resets password once, invalidates old password, and cannot be reused
            String rawToken = server.getAuthService().requestStudentPasswordReset("neha@college.edu", mail);
            assertTrue(rawToken != null, "Student reset token should be created");
            assertTrue(store.findResetTokenByHash(rawToken) == null, "Raw token must never be stored in reset_tokens.csv");

            server.getAuthService().resetPasswordWithToken(
                    rawToken, "NewPass@456", "NewPass@456", server.getSessionManager(), mail);

            assertTrue(server.getAuthService().loginForRole("neha@college.edu", "OldPass@123", "STUDENT").getUser() == null,
                    "Old password must be invalidated after reset");
            assertTrue(server.getAuthService().loginForRole("neha@college.edu", "NewPass@456", "STUDENT").getUser() != null,
                    "New password must work after reset");

            boolean reusedRejected = false;
            try {
                server.getAuthService().resetPasswordWithToken(
                        rawToken, "Another@789", "Another@789", server.getSessionManager(), mail);
            } catch (IllegalArgumentException expected) {
                reusedRejected = true;
            }
            assertTrue(reusedRejected, "Reset token must not be reusable");
        } catch (Exception e) {
            throw new AssertionError(e.getMessage(), e);
        } finally {
            if (server != null) server.stop();
        }
    }

    private static void testFreshDataDirSeedingAndHealth() {
        WebServer server = null;
        try {
            Path emptyDataDir = Files.createTempDirectory("courseai-fresh-data");
            DataStore freshStore = new DataStore(emptyDataDir);
            server = new WebServer(0, freshStore);
            server.start();

            assertTrue(Files.exists(emptyDataDir.resolve("courses.csv")), "courses.csv must be seeded from defaults/");
            assertTrue(Files.exists(emptyDataDir.resolve("rules.txt")), "rules.txt must be seeded from defaults/");
            assertTrue(Files.exists(emptyDataDir.resolve("questions.csv")), "questions.csv must be seeded from defaults/");
            assertTrue(Files.exists(emptyDataDir.resolve("careers.csv")), "careers.csv must be seeded from defaults/");
            assertTrue(freshStore.getCourses().size() >= 50, "Seeded catalog must load courses");
            assertTrue(freshStore.getRules().size() >= 90, "Seeded rule base must load rules");

            String baseUrl = "http://localhost:" + server.getPort();
            HttpClient client = HttpClient.newHttpClient();
            HttpResponse<String> health = client.send(
                    HttpRequest.newBuilder(URI.create(baseUrl + "/health")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertTrue(health.statusCode() == 200 && "OK".equals(health.body()),
                    "/health must return 200 OK");
        } catch (Exception e) {
            throw new AssertionError(e.getMessage(), e);
        } finally {
            if (server != null) server.stop();
        }
    }

    private static void testMailServiceJsonAndConfig() {
        String raw = "Line 1 \"quoted\" \\ path\nLine 2\tTab";
        String escaped = MailService.escapeJson(raw);
        assertTrue("Line 1 \\\"quoted\\\" \\\\ path\\nLine 2\\tTab".equals(escaped),
                "JSON escaping must escape quotes, backslashes, newlines, and tabs");

        String payload = MailService.buildBrevoPayload(
                "CourseAI \"Team\"", "sender@example.com", "user@example.com",
                "Reset \"Link\"", "Line A\nLine B\\end");
        assertTrue(payload.contains("\"sender\":{\"name\":\"CourseAI \\\"Team\\\"\",\"email\":\"sender@example.com\"}"),
                "Brevo payload must include escaped sender");
        assertTrue(payload.contains("\"to\":[{\"email\":\"user@example.com\"}]"),
                "Brevo payload must include recipient array");
        assertTrue(payload.contains("\"textContent\":\"Line A\\nLine B\\\\end\""),
                "Brevo payload must include escaped textContent");

        MailService unconfigured = new MailService("nonexistent/email.properties");
        if (System.getenv("BREVO_API_KEY") == null && System.getenv("MAIL_FROM") == null) {
            assertTrue(!unconfigured.isConfigured(),
                    "MailService must report unconfigured when BREVO_API_KEY and MAIL_FROM are absent");
        }
        if (System.getenv("BASE_URL") == null) {
            assertTrue("http://localhost:8080".equals(unconfigured.getBaseUrl()),
                    "Default BASE_URL must be http://localhost:8080");
        }
    }

    private static boolean containsCourse(List<Recommendation> list, String courseName) {
        for (Recommendation r : list) {
            if (r.getCourse().getName().equalsIgnoreCase(courseName)) {
                return true;
            }
        }
        return false;
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void runTest(String name, Runnable test) {
        try {
            test.run();
            passed++;
            System.out.println("PASS - " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("FAIL - " + name + ": " + t.getMessage());
        }
    }
}
