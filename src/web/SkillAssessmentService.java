package web;

import model.Course;
import model.Recommendation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Core logic for adaptive MCQ selection, server-side grading, skill gap analysis, and roadmaps.
 */
public class SkillAssessmentService {

    public static final List<String> ALL_SKILLS = List.of(
            "Java", "Python", "C", "C++", "SQL/DBMS",
            "HTML/CSS/JavaScript", "Data Structures", "Networks"
    );

    public static final long QUIZ_DURATION_MILLIS = 15L * 60L * 1000L;

    /** Server-only question instance with shuffled options and hidden correct index. */
    public static class QuizQuestion {
        private final Question source;
        private final List<String> shuffledOptions;
        private final int correctIndex;

        public QuizQuestion(Question source, Random rng) {
            this.source = source;
            List<String> opts = new ArrayList<>(List.of(
                    source.getOptionA(), source.getOptionB(), source.getOptionC(), source.getOptionD()));
            String correctText = source.getCorrectOptionText();
            Collections.shuffle(opts, rng);
            this.shuffledOptions = Collections.unmodifiableList(opts);
            this.correctIndex = opts.indexOf(correctText);
        }

        public Question getSource() { return source; }
        public List<String> getShuffledOptions() { return shuffledOptions; }
        public int getCorrectIndex() { return correctIndex; }
    }

    public static class WrongAnswerDetail {
        private final String questionText;
        private final String yourAnswer;
        private final String correctAnswer;
        private final String explanation;

        public WrongAnswerDetail(String questionText, String yourAnswer, String correctAnswer, String explanation) {
            this.questionText = questionText;
            this.yourAnswer = yourAnswer;
            this.correctAnswer = correctAnswer;
            this.explanation = explanation;
        }

        public String getQuestionText() { return questionText; }
        public String getYourAnswer() { return yourAnswer; }
        public String getCorrectAnswer() { return correctAnswer; }
        public String getExplanation() { return explanation; }
    }

    /** Server-side state for one skill test attempt belonging strictly to one user. */
    public static class QuizAttempt {
        private final String attemptId = UUID.randomUUID().toString();
        private final String userId;
        private final String skill;
        private final List<QuizQuestion> questions;
        private final Integer[] answers;
        private final boolean timerEnabled;
        private final long startedAtMillis;
        private final long deadlineMillis;

        private boolean submitted = false;
        private int score = 0;
        private String verifiedLevel = "Beginner";
        private final List<WrongAnswerDetail> wrongAnswers = new ArrayList<>();

        public QuizAttempt(String userId, String skill, List<QuizQuestion> questions, boolean timerEnabled) {
            this.userId = userId;
            this.skill = skill;
            this.questions = questions;
            this.answers = new Integer[questions.size()];
            this.timerEnabled = timerEnabled;
            this.startedAtMillis = System.currentTimeMillis();
            this.deadlineMillis = timerEnabled ? startedAtMillis + QUIZ_DURATION_MILLIS : Long.MAX_VALUE;
        }

        public String getAttemptId() { return attemptId; }
        public String getUserId() { return userId; }
        public String getSkill() { return skill; }
        public List<QuizQuestion> getQuestions() { return questions; }
        public Integer getAnswer(int idx) { return answers[idx]; }
        public void setAnswer(int idx, Integer choice) {
            if (!submitted && idx >= 0 && idx < answers.length) {
                answers[idx] = choice;
            }
        }
        public boolean isTimerEnabled() { return timerEnabled; }
        public long getRemainingSeconds() {
            if (!timerEnabled) return -1;
            long rem = (deadlineMillis - System.currentTimeMillis()) / 1000L;
            return Math.max(0L, rem);
        }
        public boolean isSubmitted() { return submitted; }
        public int getScore() { return score; }
        public String getVerifiedLevel() { return verifiedLevel; }
        public List<WrongAnswerDetail> getWrongAnswers() { return Collections.unmodifiableList(wrongAnswers); }

        public int getAnsweredCount() {
            int count = 0;
            for (Integer a : answers) {
                if (a != null) count++;
            }
            return count;
        }

        public void grade() {
            if (submitted) return;
            int correct = 0;
            wrongAnswers.clear();
            for (int i = 0; i < questions.size(); i++) {
                QuizQuestion qq = questions.get(i);
                Integer chosen = answers[i];
                if (chosen != null && chosen == qq.getCorrectIndex()) {
                    correct++;
                } else {
                    String yourText = (chosen == null || chosen < 0 || chosen >= qq.getShuffledOptions().size())
                            ? "Not answered" : qq.getShuffledOptions().get(chosen);
                    String correctText = qq.getShuffledOptions().get(qq.getCorrectIndex());
                    wrongAnswers.add(new WrongAnswerDetail(
                            qq.getSource().getQuestionText(), yourText, correctText,
                            qq.getSource().getExplanation()));
                }
            }
            this.score = correct;
            this.verifiedLevel = scoreToLevel(correct);
            this.submitted = true;
        }
    }

    /** Per-user assessment wizard progress stored inside server session. */
    public static class AssessmentFlowState {
        private int semester = 5;
        private double cgpa = 7.5;
        private String declaredLevel = "Intermediate";
        private boolean timerEnabled = true;
        private final List<String> selectedSkills = new ArrayList<>();
        private int currentSkillIndex = 0;
        private QuizAttempt activeAttempt;
        private final Map<String, QuizAttempt> completedAttempts = new LinkedHashMap<>();
        private final Map<String, QuizAttempt> attemptsById = new LinkedHashMap<>();

        public int getSemester() { return semester; }
        public void setSemester(int semester) { this.semester = semester; }
        public double getCgpa() { return cgpa; }
        public void setCgpa(double cgpa) { this.cgpa = cgpa; }
        public String getDeclaredLevel() { return declaredLevel; }
        public void setDeclaredLevel(String declaredLevel) { this.declaredLevel = declaredLevel; }
        public boolean isTimerEnabled() { return timerEnabled; }
        public void setTimerEnabled(boolean timerEnabled) { this.timerEnabled = timerEnabled; }
        public List<String> getSelectedSkills() { return selectedSkills; }
        public int getCurrentSkillIndex() { return currentSkillIndex; }
        public void setCurrentSkillIndex(int idx) { this.currentSkillIndex = idx; }
        public QuizAttempt getActiveAttempt() { return activeAttempt; }
        public void setActiveAttempt(QuizAttempt activeAttempt) {
            this.activeAttempt = activeAttempt;
            if (activeAttempt != null) {
                attemptsById.put(activeAttempt.getAttemptId(), activeAttempt);
            }
        }
        public Map<String, QuizAttempt> getCompletedAttempts() { return completedAttempts; }
        public QuizAttempt getAttemptById(String id) { return attemptsById.get(id); }

        public boolean hasMoreSkills() {
            return currentSkillIndex + 1 < selectedSkills.size();
        }
    }

    public static class SkillGapItem {
        private final String skill;
        private final String requiredLevel;
        private final String currentLevel;
        private final String status; // Strong, Needs Improvement, Missing

        public SkillGapItem(String skill, String requiredLevel, String currentLevel, String status) {
            this.skill = skill;
            this.requiredLevel = requiredLevel;
            this.currentLevel = currentLevel;
            this.status = status;
        }

        public String getSkill() { return skill; }
        public String getRequiredLevel() { return requiredLevel; }
        public String getCurrentLevel() { return currentLevel; }
        public String getStatus() { return status; }
    }

    public static String scoreToLevel(int score) {
        if (score <= 3) return "Beginner";
        if (score <= 7) return "Intermediate";
        return "Advanced";
    }

    public static int levelRank(String level) {
        if (level == null) return 0;
        switch (level.trim().toLowerCase()) {
            case "beginner": return 1;
            case "intermediate": return 2;
            case "advanced": return 3;
            default: return 0;
        }
    }

    /** Maps a skill name (e.g. 'Python', 'C++', 'SQL/DBMS') to a rule fact key ('skill_python'). */
    public static String toFactKey(String skill) {
        String normalized = skill.trim().toLowerCase()
                .replace("++", "pp")
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_|_$", "");
        return "skill_" + normalized;
    }

    /** Selects up to `count` unique questions for `skill` weighted by declared level + CGPA. */
    public static List<Question> selectQuestions(List<Question> bank, String skill,
                                                 String declaredLevel, double cgpa, int count, Random rng) {
        List<Question> easy = new ArrayList<>();
        List<Question> medium = new ArrayList<>();
        List<Question> hard = new ArrayList<>();

        for (Question q : bank) {
            if (!q.getSkill().equalsIgnoreCase(skill)) continue;
            switch (q.getDifficulty()) {
                case "EASY": easy.add(q); break;
                case "HARD": hard.add(q); break;
                default: medium.add(q); break;
            }
        }
        Collections.shuffle(easy, rng);
        Collections.shuffle(medium, rng);
        Collections.shuffle(hard, rng);

        // Determine difficulty mix based on declared level and CGPA
        int targetEasy, targetMed, targetHard;
        String tier = resolveTier(declaredLevel, cgpa);
        if ("Advanced".equals(tier)) {
            targetEasy = 2; targetMed = 3; targetHard = 5;
        } else if ("Intermediate".equals(tier)) {
            targetEasy = 3; targetMed = 5; targetHard = 2;
        } else {
            targetEasy = 6; targetMed = 3; targetHard = 1;
        }

        List<Question> chosen = new ArrayList<>();
        takeUpTo(easy, chosen, Math.min(targetEasy, count));
        takeUpTo(medium, chosen, Math.min(targetMed, count - chosen.size()));
        takeUpTo(hard, chosen, Math.min(targetHard, count - chosen.size()));

        // Fill any remaining slots if a difficulty bucket had fewer questions
        List<Question> leftover = new ArrayList<>();
        leftover.addAll(easy);
        leftover.addAll(medium);
        leftover.addAll(hard);
        Collections.shuffle(leftover, rng);
        takeUpTo(leftover, chosen, count - chosen.size());

        Collections.shuffle(chosen, rng);
        return chosen;
    }

    private static String resolveTier(String declaredLevel, double cgpa) {
        if ("Advanced".equalsIgnoreCase(declaredLevel)) {
            return cgpa < 6.0 ? "Intermediate" : "Advanced";
        }
        if ("Intermediate".equalsIgnoreCase(declaredLevel)) {
            return cgpa >= 8.5 ? "Advanced" : "Intermediate";
        }
        return cgpa >= 8.0 ? "Intermediate" : "Beginner";
    }

    private static void takeUpTo(List<Question> src, List<Question> dst, int n) {
        for (int i = 0; i < n && !src.isEmpty(); i++) {
            dst.add(src.remove(0));
        }
    }

    public static QuizAttempt startQuizAttempt(String userId, String skill, List<Question> bank,
                                                 String declaredLevel, double cgpa, boolean timerEnabled, Random rng) {
        List<Question> picked = selectQuestions(bank, skill, declaredLevel, cgpa, 10, rng);
        List<QuizQuestion> quizQuestions = new ArrayList<>();
        for (Question q : picked) {
            quizQuestions.add(new QuizQuestion(q, rng));
        }
        return new QuizAttempt(userId, skill, quizQuestions, timerEnabled);
    }

    public static List<SkillGapItem> analyzeSkillGaps(CareerRequirement career, Map<String, String> studentSkills) {
        List<SkillGapItem> gaps = new ArrayList<>();
        if (career == null) return gaps;

        for (Map.Entry<String, String> req : career.getRequiredSkills().entrySet()) {
            String reqSkill = req.getKey();
            String reqLevel = req.getValue();
            String actualLevel = findSkillLevelIgnoreCase(studentSkills, reqSkill);

            if (actualLevel == null || actualLevel.isBlank()) {
                gaps.add(new SkillGapItem(reqSkill, reqLevel, "Not verified", "Not tested yet"));
            } else if (levelRank(actualLevel) >= levelRank(reqLevel)) {
                gaps.add(new SkillGapItem(reqSkill, reqLevel, actualLevel, "Strong"));
            } else {
                gaps.add(new SkillGapItem(reqSkill, reqLevel, actualLevel, "Needs Improvement"));
            }
        }
        return gaps;
    }

    private static String findSkillLevelIgnoreCase(Map<String, String> map, String key) {
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return null;
    }

    public static List<String> buildLearningRoadmap(List<SkillGapItem> gaps, List<Recommendation> recs,
                                                    List<Recommendation> blocked, List<Course> catalog) {
        List<String> steps = new ArrayList<>();
        for (SkillGapItem gap : gaps) {
            if ("Not tested yet".equals(gap.getStatus())
                    || "Missing".equals(gap.getStatus())
                    || "Needs Improvement".equals(gap.getStatus())) {
                String matchCourse = findStarterCourseForSkill(gap.getSkill(), catalog);
                steps.add("Bridge Skill Gap (" + gap.getStatus() + "): Practice " + gap.getSkill()
                        + " toward " + gap.getRequiredLevel() + " level"
                        + (matchCourse != null ? " (recommended course: " + matchCourse + ")" : ""));
            }
        }
        for (Recommendation r : recs) {
            Course c = r.getCourse();
            steps.add("Enroll Next: " + c.getName() + " (" + c.getId() + ", " + c.getDifficulty()
                    + ", " + c.getCredits() + " cr) -> prepares for " + c.getCareerOutcome());
        }
        for (Recommendation b : blocked) {
            steps.add("Unlock Later: Complete " + String.join(" & ", b.getMissingPrerequisites())
                    + " to unlock " + b.getCourse().getName() + " (" + b.getCourse().getId() + ")");
        }
        if (steps.isEmpty()) {
            steps.add("Take a Skill Assessment or select an interest area to generate a personalized roadmap.");
        }
        return steps;
    }

    private static String findStarterCourseForSkill(String skill, List<Course> catalog) {
        String lower = skill.toLowerCase();
        for (Course c : catalog) {
            String name = c.getName().toLowerCase();
            if ((lower.contains("sql") && name.contains("database"))
                    || (lower.contains("html") && name.contains("web"))
                    || (lower.contains("c++") && name.contains("compiler"))
                    || (lower.equals("c") && name.contains("c programming"))
                    || name.contains(lower)) {
                return c.getName() + " (" + c.getId() + ")";
            }
        }
        return null;
    }
}
