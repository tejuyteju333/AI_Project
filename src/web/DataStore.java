package web;

import engine.Rule;
import kb.KnowledgeBaseLoader;
import model.Course;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Thread-safe file store for courses, rules, users, history, questions, careers, assessments, and reset tokens.
 */
public class DataStore {
    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final Path coursesPath;
    private final Path rulesPath;
    private final Path usersPath;
    private final Path historyPath;
    private final Path questionsPath;
    private final Path careersPath;
    private final Path assessmentsPath;
    private final Path resetTokensPath;

    private List<Course> courses = new ArrayList<>();
    private List<Rule> rules = new ArrayList<>();
    private List<Question> questions = new ArrayList<>();
    private List<CareerRequirement> careers = new ArrayList<>();
    private final List<User> users = new ArrayList<>();
    private final List<HistoryEntry> history = new ArrayList<>();
    private final List<AssessmentAttempt> assessments = new ArrayList<>();
    private final List<ResetToken> resetTokens = new ArrayList<>();

    public static String resolveDataDir() {
        String env = System.getenv("DATA_DIR");
        return (env == null || env.isBlank()) ? "data" : env.trim();
    }

    public DataStore() {
        this(Paths.get(resolveDataDir()));
    }

    public DataStore(Path dataDir) {
        this(dataDir.resolve("courses.csv").toString(),
                dataDir.resolve("rules.txt").toString(),
                dataDir.resolve("users.csv").toString(),
                dataDir.resolve("history.csv").toString(),
                dataDir.resolve("questions.csv").toString(),
                dataDir.resolve("careers.csv").toString(),
                dataDir.resolve("assessments.csv").toString(),
                dataDir.resolve("reset_tokens.csv").toString());
    }

    public DataStore(String coursesFile, String rulesFile, String usersFile, String historyFile) {
        this(coursesFile, rulesFile, usersFile, historyFile,
                Paths.get(resolveDataDir(), "questions.csv").toString(),
                Paths.get(resolveDataDir(), "careers.csv").toString(),
                Paths.get(usersFile).getParent().resolve("assessments.csv").toString(),
                Paths.get(usersFile).getParent().resolve("reset_tokens.csv").toString());
    }

    public DataStore(String coursesFile, String rulesFile, String usersFile, String historyFile,
                     String questionsFile, String careersFile, String assessmentsFile, String resetTokensFile) {
        this.coursesPath = Paths.get(coursesFile);
        this.rulesPath = Paths.get(rulesFile);
        this.usersPath = Paths.get(usersFile);
        this.historyPath = Paths.get(historyFile);
        this.questionsPath = Paths.get(questionsFile);
        this.careersPath = Paths.get(careersFile);
        this.assessmentsPath = Paths.get(assessmentsFile);
        this.resetTokensPath = Paths.get(resetTokensFile);
    }

    public synchronized void initialize() throws IOException {
        seedDefaultsIfMissing();
        reloadKnowledgeBase();
        loadUsers();
        loadHistory();
        loadAssessments();
        loadResetTokens();
    }

    /** Copies bundled default KB files into DATA_DIR on first run if missing or empty. */
    private void seedDefaultsIfMissing() throws IOException {
        ensureParent(coursesPath);
        copyDefaultIfMissing(coursesPath, Paths.get("defaults", "courses.csv"));
        copyDefaultIfMissing(rulesPath, Paths.get("defaults", "rules.txt"));
        copyDefaultIfMissing(questionsPath, Paths.get("defaults", "questions.csv"));
        copyDefaultIfMissing(careersPath, Paths.get("defaults", "careers.csv"));
    }

    private void copyDefaultIfMissing(Path target, Path source) throws IOException {
        boolean missingOrEmpty = !Files.exists(target) || Files.size(target) == 0;
        if (missingOrEmpty && Files.exists(source)) {
            ensureParent(target);
            Files.copy(source, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public synchronized void reloadKnowledgeBase() throws IOException {
        this.courses = new ArrayList<>(KnowledgeBaseLoader.loadCourses(coursesPath.toString()));
        this.rules = new ArrayList<>(KnowledgeBaseLoader.loadRules(rulesPath.toString()));
        loadQuestions();
        loadCareers();
    }

    // --- Courses ---
    public synchronized List<Course> getCourses() {
        return Collections.unmodifiableList(new ArrayList<>(courses));
    }

    public synchronized List<Course> searchCourses(String query) {
        if (query == null || query.isBlank()) return getCourses();
        String q = query.trim().toLowerCase();
        List<Course> res = new ArrayList<>();
        for (Course c : courses) {
            if (c.getId().toLowerCase().contains(q)
                    || c.getName().toLowerCase().contains(q)
                    || c.getDomain().toLowerCase().contains(q)
                    || c.getCareerOutcome().toLowerCase().contains(q)) {
                res.add(c);
            }
        }
        return res;
    }

    public synchronized Course findCourseById(String id) {
        for (Course c : courses) {
            if (c.getId().equalsIgnoreCase(id)) return c;
        }
        return null;
    }

    public synchronized void addCourse(Course course) throws IOException {
        if (findCourseById(course.getId()) != null) {
            throw new IllegalArgumentException("Course ID '" + course.getId() + "' already exists.");
        }
        courses.add(course);
        saveCourses();
        reloadKnowledgeBase();
    }

    public synchronized void updateCourse(Course updated) throws IOException {
        boolean found = false;
        for (int i = 0; i < courses.size(); i++) {
            if (courses.get(i).getId().equalsIgnoreCase(updated.getId())) {
                courses.set(i, updated);
                found = true;
                break;
            }
        }
        if (!found) throw new IllegalArgumentException("Course ID '" + updated.getId() + "' not found.");
        saveCourses();
        reloadKnowledgeBase();
    }

    public synchronized void deleteCourse(String id) throws IOException {
        if (!courses.removeIf(c -> c.getId().equalsIgnoreCase(id))) {
            throw new IllegalArgumentException("Course ID '" + id + "' not found.");
        }
        saveCourses();
        reloadKnowledgeBase();
    }

    // --- Rules ---
    public synchronized List<Rule> getRules() {
        return Collections.unmodifiableList(new ArrayList<>(rules));
    }

    public synchronized Rule findRuleById(String id) {
        for (Rule r : rules) {
            if (r.getId().equalsIgnoreCase(id)) return r;
        }
        return null;
    }

    public synchronized void addRule(String rawRuleLine) throws IOException {
        Rule parsed = Rule.parse(rawRuleLine.trim());
        if (findRuleById(parsed.getId()) != null) {
            throw new IllegalArgumentException("Rule ID '" + parsed.getId() + "' already exists.");
        }
        rules.add(parsed);
        saveRules();
        reloadKnowledgeBase();
    }

    public synchronized void updateRule(String originalId, String rawRuleLine) throws IOException {
        Rule parsed = Rule.parse(rawRuleLine.trim());
        if (!parsed.getId().equalsIgnoreCase(originalId) && findRuleById(parsed.getId()) != null) {
            throw new IllegalArgumentException("Rule ID '" + parsed.getId() + "' already exists.");
        }
        boolean found = false;
        for (int i = 0; i < rules.size(); i++) {
            if (rules.get(i).getId().equalsIgnoreCase(originalId)) {
                rules.set(i, parsed);
                found = true;
                break;
            }
        }
        if (!found) throw new IllegalArgumentException("Rule ID '" + originalId + "' not found.");
        saveRules();
        reloadKnowledgeBase();
    }

    public synchronized void deleteRule(String id) throws IOException {
        if (!rules.removeIf(r -> r.getId().equalsIgnoreCase(id))) {
            throw new IllegalArgumentException("Rule ID '" + id + "' not found.");
        }
        saveRules();
        reloadKnowledgeBase();
    }

    // --- Question Bank ---
    public synchronized List<Question> getQuestions() {
        return Collections.unmodifiableList(new ArrayList<>(questions));
    }

    public synchronized List<Question> filterQuestions(String skill, String difficulty) {
        List<Question> filtered = new ArrayList<>();
        for (Question q : questions) {
            boolean matchSkill = skill == null || skill.isBlank() || "ALL".equalsIgnoreCase(skill)
                    || q.getSkill().equalsIgnoreCase(skill);
            boolean matchDiff = difficulty == null || difficulty.isBlank() || "ALL".equalsIgnoreCase(difficulty)
                    || q.getDifficulty().equalsIgnoreCase(difficulty);
            if (matchSkill && matchDiff) filtered.add(q);
        }
        return filtered;
    }

    public synchronized Question findQuestionById(String id) {
        for (Question q : questions) {
            if (q.getId().equalsIgnoreCase(id)) return q;
        }
        return null;
    }

    public synchronized void addQuestion(Question q) throws IOException {
        if (findQuestionById(q.getId()) != null) {
            throw new IllegalArgumentException("Question ID '" + q.getId() + "' already exists.");
        }
        questions.add(q);
        saveQuestions();
        reloadKnowledgeBase();
    }

    public synchronized void updateQuestion(Question updated) throws IOException {
        boolean found = false;
        for (int i = 0; i < questions.size(); i++) {
            if (questions.get(i).getId().equalsIgnoreCase(updated.getId())) {
                questions.set(i, updated);
                found = true;
                break;
            }
        }
        if (!found) throw new IllegalArgumentException("Question ID '" + updated.getId() + "' not found.");
        saveQuestions();
        reloadKnowledgeBase();
    }

    public synchronized void deleteQuestion(String id) throws IOException {
        if (!questions.removeIf(q -> q.getId().equalsIgnoreCase(id))) {
            throw new IllegalArgumentException("Question ID '" + id + "' not found.");
        }
        saveQuestions();
        reloadKnowledgeBase();
    }

    // --- Careers ---
    public synchronized List<CareerRequirement> getCareers() {
        return Collections.unmodifiableList(new ArrayList<>(careers));
    }

    public synchronized CareerRequirement findCareer(String careerGoal) {
        if (careerGoal == null || careerGoal.isBlank()) return null;
        for (CareerRequirement c : careers) {
            if (c.getCareerGoal().equalsIgnoreCase(careerGoal.trim())) return c;
        }
        return null;
    }

    public synchronized void saveOrUpdateCareer(CareerRequirement req) throws IOException {
        boolean updated = false;
        for (int i = 0; i < careers.size(); i++) {
            if (careers.get(i).getCareerGoal().equalsIgnoreCase(req.getCareerGoal())) {
                careers.set(i, req);
                updated = true;
                break;
            }
        }
        if (!updated) careers.add(req);
        saveCareers();
        reloadKnowledgeBase();
    }

    public synchronized void deleteCareer(String careerGoal) throws IOException {
        if (!careers.removeIf(c -> c.getCareerGoal().equalsIgnoreCase(careerGoal))) {
            throw new IllegalArgumentException("Career '" + careerGoal + "' not found.");
        }
        saveCareers();
        reloadKnowledgeBase();
    }

    // --- Users ---
    public synchronized List<User> getUsers() {
        return Collections.unmodifiableList(new ArrayList<>(users));
    }

    public synchronized List<User> getStudents() {
        List<User> students = new ArrayList<>();
        for (User u : users) {
            if (!u.isAdmin()) students.add(u);
        }
        return students;
    }

    public synchronized List<User> getRecentStudents(int limit) {
        List<User> all = getStudents();
        List<User> recent = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0 && recent.size() < limit; i--) {
            recent.add(all.get(i));
        }
        return recent;
    }

    public synchronized User findUserByEmail(String email) {
        for (User u : users) {
            if (u.getEmail().equalsIgnoreCase(email)) return u;
        }
        return null;
    }

    public synchronized User findUserByEmailAndRole(String email, String role) {
        for (User u : users) {
            if (u.getEmail().equalsIgnoreCase(email) && u.getRole().equalsIgnoreCase(role)) {
                return u;
            }
        }
        return null;
    }

    public synchronized User findUserById(String id) {
        for (User u : users) {
            if (u.getId().equalsIgnoreCase(id)) return u;
        }
        return null;
    }

    public synchronized User createUser(String name, String email, String passwordHash, String role) {
        int maxNum = 0;
        for (User u : users) {
            if (u.getId().startsWith("U")) {
                try {
                    maxNum = Math.max(maxNum, Integer.parseInt(u.getId().substring(1)));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        String id = "U" + (maxNum + 1);
        String ts = LocalDateTime.now().format(TS_FORMAT);
        User user = new User(id, name, email, passwordHash, role, ts, true);
        users.add(user);
        saveUsersQuiet();
        return user;
    }

    public synchronized void updateUserPasswordHash(String userId, String newHash) {
        User u = findUserById(userId);
        if (u == null) throw new IllegalArgumentException("User not found.");
        u.setPasswordHash(newHash);
        saveUsersQuiet();
    }

    public synchronized void setUserEnabled(String userId, boolean enabled) {
        User u = findUserById(userId);
        if (u == null || u.isAdmin()) {
            throw new IllegalArgumentException("Student account not found.");
        }
        u.setEnabled(enabled);
        saveUsersQuiet();
    }

    public synchronized void deleteStudent(String userId) {
        User u = findUserById(userId);
        if (u == null || u.isAdmin()) {
            throw new IllegalArgumentException("Student account not found.");
        }
        users.remove(u);
        saveUsersQuiet();
    }

    private void saveUsersQuiet() {
        try {
            saveUsers();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to save users.csv", e);
        }
    }

    // --- Reset Tokens ---
    public synchronized void addResetToken(ResetToken token) {
        resetTokens.add(token);
        saveResetTokensQuiet();
    }

    public synchronized ResetToken findResetTokenByHash(String hash) {
        for (ResetToken rt : resetTokens) {
            if (rt.getTokenHash().equals(hash)) return rt;
        }
        return null;
    }

    public synchronized void markResetTokenUsed(String hash) {
        ResetToken rt = findResetTokenByHash(hash);
        if (rt != null) {
            rt.setUsed(true);
            saveResetTokensQuiet();
        }
    }

    private void saveResetTokensQuiet() {
        try {
            saveResetTokens();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to save reset_tokens.csv", e);
        }
    }

    // --- History & Assessments ---
    public synchronized void addHistory(HistoryEntry entry) {
        history.add(entry);
        try {
            saveHistory();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to save history.csv", e);
        }
    }

    public synchronized List<HistoryEntry> getHistoryForUser(String userId) {
        List<HistoryEntry> result = new ArrayList<>();
        for (int i = history.size() - 1; i >= 0; i--) {
            HistoryEntry entry = history.get(i);
            if (entry.getUserId().equals(userId)) result.add(entry);
        }
        return result;
    }

    public synchronized int getTotalRuns() {
        return history.size();
    }

    public synchronized void addAssessment(AssessmentAttempt attempt) {
        assessments.add(attempt);
        try {
            saveAssessments();
        } catch (IOException e) {
            throw new IllegalStateException("Failed to save assessments.csv", e);
        }
    }

    public synchronized List<AssessmentAttempt> getAssessmentsForUser(String userId) {
        List<AssessmentAttempt> result = new ArrayList<>();
        for (int i = assessments.size() - 1; i >= 0; i--) {
            AssessmentAttempt a = assessments.get(i);
            if (a.getUserId().equals(userId)) result.add(a);
        }
        return result;
    }

    public synchronized Map<String, String> getLatestVerifiedSkillsForUser(String userId) {
        Map<String, String> latest = new LinkedHashMap<>();
        for (AssessmentAttempt a : assessments) {
            if (a.getUserId().equals(userId)) latest.put(a.getSkill(), a.getLevel());
        }
        return latest;
    }

    public synchronized int getTotalAssessments() {
        return assessments.size();
    }

    public synchronized Map<String, Double> getAverageScorePerSkill() {
        Map<String, int[]> totals = new LinkedHashMap<>();
        for (AssessmentAttempt a : assessments) {
            int[] acc = totals.computeIfAbsent(a.getSkill(), k -> new int[2]);
            acc[0] += a.getScore();
            acc[1] += 1;
        }
        Map<String, Double> averages = new LinkedHashMap<>();
        for (Map.Entry<String, int[]> e : totals.entrySet()) {
            averages.put(e.getKey(), (double) e.getValue()[0] / e.getValue()[1]);
        }
        return averages;
    }

    public synchronized List<Map.Entry<String, Integer>> getPopularSkills() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (AssessmentAttempt a : assessments) {
            counts.merge(a.getSkill(), 1, Integer::sum);
        }
        List<Map.Entry<String, Integer>> list = new ArrayList<>(counts.entrySet());
        list.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        return list;
    }

    // --- File I/O ---
    private void saveCourses() throws IOException {
        ensureParent(coursesPath);
        List<String> lines = new ArrayList<>();
        lines.add("id,name,domain,difficulty,prerequisites,credits,careerOutcome");
        for (Course c : courses) {
            String prereqs = c.getPrerequisites().isEmpty() ? "NONE" : String.join(";", c.getPrerequisites());
            lines.add(String.join(",",
                    sanitizeCsvSimple(c.getId()), sanitizeCsvSimple(c.getName()),
                    sanitizeCsvSimple(c.getDomain()), sanitizeCsvSimple(c.getDifficulty()),
                    sanitizeCsvSimple(prereqs), String.valueOf(c.getCredits()),
                    sanitizeCsvSimple(c.getCareerOutcome())));
        }
        Files.write(coursesPath, lines, StandardCharsets.UTF_8);
    }

    private void saveRules() throws IOException {
        ensureParent(rulesPath);
        List<String> lines = new ArrayList<>();
        lines.add("# Production Rules for Course Recommender Agent");
        lines.add("# Format: ID | priority=N | IF <cond1> AND <cond2> ... THEN <ASSERT key=value | RECOMMEND \"Course Name\">");
        lines.add("");
        for (Rule r : rules) {
            lines.add(r.getRawText());
        }
        Files.write(rulesPath, lines, StandardCharsets.UTF_8);
    }

    private void loadQuestions() throws IOException {
        questions.clear();
        if (!Files.exists(questionsPath)) {
            saveQuestions();
            return;
        }
        List<String> lines = Files.readAllLines(questionsPath, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty() || (i == 0 && line.toLowerCase().startsWith("id,"))) continue;
            List<String> cols = parseCsvLine(line);
            if (cols.size() >= 10) {
                questions.add(new Question(
                        cols.get(0), cols.get(1), cols.get(2), cols.get(3),
                        cols.get(4), cols.get(5), cols.get(6), cols.get(7),
                        cols.get(8), cols.get(9)));
            }
        }
    }

    private void saveQuestions() throws IOException {
        ensureParent(questionsPath);
        List<String> lines = new ArrayList<>();
        lines.add("id,skill,difficulty,question,optionA,optionB,optionC,optionD,correctOption,explanation");
        for (Question q : questions) {
            lines.add(String.join(",",
                    quoteCsv(q.getId()), quoteCsv(q.getSkill()), quoteCsv(q.getDifficulty()),
                    quoteCsv(q.getQuestionText()), quoteCsv(q.getOptionA()), quoteCsv(q.getOptionB()),
                    quoteCsv(q.getOptionC()), quoteCsv(q.getOptionD()), quoteCsv(q.getCorrectOption()),
                    quoteCsv(q.getExplanation())));
        }
        Files.write(questionsPath, lines, StandardCharsets.UTF_8);
    }

    private void loadCareers() throws IOException {
        careers.clear();
        if (!Files.exists(careersPath)) {
            saveCareers();
            return;
        }
        List<String> lines = Files.readAllLines(careersPath, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty() || (i == 0 && line.toLowerCase().startsWith("careergoal,"))) continue;
            List<String> cols = parseCsvLine(line);
            if (cols.size() >= 3) {
                Map<String, String> parsed = CareerRequirement.parseRequiredSkills(cols.get(1), cols.get(2));
                careers.add(new CareerRequirement(cols.get(0), parsed, cols.get(2)));
            }
        }
    }

    private void saveCareers() throws IOException {
        ensureParent(careersPath);
        List<String> lines = new ArrayList<>();
        lines.add("careerGoal,requiredSkills,minimumLevel");
        for (CareerRequirement c : careers) {
            lines.add(String.join(",",
                    quoteCsv(c.getCareerGoal()),
                    quoteCsv(c.formatRequiredSkillsCsv()),
                    quoteCsv(c.getMinimumLevel())));
        }
        Files.write(careersPath, lines, StandardCharsets.UTF_8);
    }

    private void loadUsers() throws IOException {
        users.clear();
        if (!Files.exists(usersPath)) {
            saveUsers();
            return;
        }
        List<String> lines = Files.readAllLines(usersPath, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty() || (i == 0 && line.toLowerCase().startsWith("id,"))) continue;
            List<String> cols = parseCsvLine(line);
            if (cols.size() >= 7) {
                users.add(new User(cols.get(0), cols.get(1), cols.get(2), cols.get(3),
                        cols.get(4), cols.get(5), Boolean.parseBoolean(cols.get(6))));
            } else if (cols.size() >= 5) {
                users.add(new User(cols.get(0), cols.get(1), cols.get(2), cols.get(3), cols.get(4)));
            }
        }
    }

    private void saveUsers() throws IOException {
        ensureParent(usersPath);
        List<String> lines = new ArrayList<>();
        lines.add("id,name,email,passwordHash,role,registeredAt,enabled");
        for (User u : users) {
            lines.add(String.join(",",
                    quoteCsv(u.getId()), quoteCsv(u.getName()), quoteCsv(u.getEmail()),
                    quoteCsv(u.getPasswordHash()), quoteCsv(u.getRole()),
                    quoteCsv(u.getRegisteredAt()), quoteCsv(String.valueOf(u.isEnabled()))));
        }
        Files.write(usersPath, lines, StandardCharsets.UTF_8);
    }

    private void loadResetTokens() throws IOException {
        resetTokens.clear();
        if (!Files.exists(resetTokensPath)) {
            saveResetTokens();
            return;
        }
        List<String> lines = Files.readAllLines(resetTokensPath, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty() || (i == 0 && line.toLowerCase().startsWith("tokenhash,"))) continue;
            List<String> cols = parseCsvLine(line);
            if (cols.size() >= 4) {
                resetTokens.add(new ResetToken(cols.get(0), cols.get(1),
                        Long.parseLong(cols.get(2)), Boolean.parseBoolean(cols.get(3))));
            }
        }
    }

    private void saveResetTokens() throws IOException {
        ensureParent(resetTokensPath);
        List<String> lines = new ArrayList<>();
        lines.add("tokenHash,userId,expiresAtMillis,used");
        for (ResetToken rt : resetTokens) {
            lines.add(String.join(",",
                    quoteCsv(rt.getTokenHash()), quoteCsv(rt.getUserId()),
                    quoteCsv(String.valueOf(rt.getExpiresAtMillis())), quoteCsv(String.valueOf(rt.isUsed()))));
        }
        Files.write(resetTokensPath, lines, StandardCharsets.UTF_8);
    }

    private void loadHistory() throws IOException {
        history.clear();
        if (!Files.exists(historyPath)) {
            saveHistory();
            return;
        }
        List<String> lines = Files.readAllLines(historyPath, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty() || (i == 0 && line.toLowerCase().startsWith("userid,"))) continue;
            List<String> cols = parseCsvLine(line);
            if (cols.size() >= 4) {
                history.add(new HistoryEntry(cols.get(0), cols.get(1), cols.get(2), cols.get(3)));
            }
        }
    }

    private void saveHistory() throws IOException {
        ensureParent(historyPath);
        List<String> lines = new ArrayList<>();
        lines.add("userId,timestamp,profileSummary,recommendedCourses");
        for (HistoryEntry h : history) {
            lines.add(String.join(",",
                    quoteCsv(h.getUserId()), quoteCsv(h.getTimestamp()),
                    quoteCsv(h.getProfileSummary()), quoteCsv(h.getRecommendedCourses())));
        }
        Files.write(historyPath, lines, StandardCharsets.UTF_8);
    }

    private void loadAssessments() throws IOException {
        assessments.clear();
        if (!Files.exists(assessmentsPath)) {
            saveAssessments();
            return;
        }
        List<String> lines = Files.readAllLines(assessmentsPath, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty() || (i == 0 && line.toLowerCase().startsWith("userid,"))) continue;
            List<String> cols = parseCsvLine(line);
            if (cols.size() >= 5) {
                assessments.add(new AssessmentAttempt(
                        cols.get(0), cols.get(1), Integer.parseInt(cols.get(2)), cols.get(3), cols.get(4)));
            }
        }
    }

    private void saveAssessments() throws IOException {
        ensureParent(assessmentsPath);
        List<String> lines = new ArrayList<>();
        lines.add("userId,skill,score,level,timestamp");
        for (AssessmentAttempt a : assessments) {
            lines.add(String.join(",",
                    quoteCsv(a.getUserId()), quoteCsv(a.getSkill()),
                    quoteCsv(String.valueOf(a.getScore())), quoteCsv(a.getLevel()),
                    quoteCsv(a.getTimestamp())));
        }
        Files.write(assessmentsPath, lines, StandardCharsets.UTF_8);
    }

    private void ensureParent(Path path) throws IOException {
        if (path.getParent() != null) Files.createDirectories(path.getParent());
    }

    private static String sanitizeCsvSimple(String value) {
        return value.replace(",", " ").trim();
    }

    private static String quoteCsv(String value) {
        String safe = value == null ? "" : value;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }

    private static List<String> parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(ch);
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                } else if (ch == ',') {
                    result.add(current.toString());
                    current.setLength(0);
                } else {
                    current.append(ch);
                }
            }
        }
        result.add(current.toString());
        return result;
    }
}
