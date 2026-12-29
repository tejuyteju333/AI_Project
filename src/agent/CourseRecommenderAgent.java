package agent;

import engine.ExplanationFacility.TraceStep;
import engine.Fact;
import engine.InferenceEngine;
import engine.InferenceEngine.InferenceResult;
import engine.Rule;
import engine.WorkingMemory;
import model.Course;
import model.Recommendation;
import model.StudentProfile;

import java.util.List;
import java.util.Map;

/**
 * Production-Rule AI Agent implementing the Perceive -> Reason -> Act -> Explain cycle.
 */
public class CourseRecommenderAgent {
    private final List<Course> catalog;
    private final List<Rule> rules;
    private final InferenceEngine engine;

    private WorkingMemory workingMemory;
    private InferenceResult lastResult;

    public CourseRecommenderAgent(List<Course> catalog, List<Rule> rules) {
        this.catalog = catalog;
        this.rules = rules;
        this.engine = new InferenceEngine();
    }

    /** Perceive: translate the student's profile and verified skills into WorkingMemory facts. */
    public void perceive(StudentProfile profile) {
        this.workingMemory = new WorkingMemory();
        workingMemory.addFact(new Fact("semester", String.valueOf(profile.getSemester())));
        workingMemory.addFact(new Fact("cgpa", String.valueOf(profile.getCgpa())));
        workingMemory.addFact(new Fact("interest", profile.getInterest()));
        if (!profile.getCareerGoal().isBlank()) {
            workingMemory.addFact(new Fact("goal", profile.getCareerGoal()));
        }
        if (!profile.getSkillLevel().isBlank()) {
            workingMemory.addFact(new Fact("level", profile.getSkillLevel()));
        }
        for (Map.Entry<String, String> entry : profile.getExtraFacts().entrySet()) {
            if (entry.getKey() != null && !entry.getKey().isBlank()
                    && entry.getValue() != null && !entry.getValue().isBlank()) {
                workingMemory.addFact(new Fact(entry.getKey(), entry.getValue()));
            }
        }

        for (String rawCourse : profile.getCompletedCourses()) {
            String normalized = normalizeCourseName(rawCourse);
            workingMemory.addFact(new Fact("completed", normalized));
        }
        this.lastResult = null;
    }

    /** Reason: run forward-chaining inference over rules and WorkingMemory. */
    public void reason() {
        if (workingMemory == null) {
            throw new IllegalStateException("No student profile perceived yet.");
        }
        this.lastResult = engine.run(workingMemory, rules, catalog);
    }

    /** Act: return the ranked list of eligible course recommendations. */
    public List<Recommendation> act() {
        if (lastResult == null) {
            throw new IllegalStateException("Run reason() before act().");
        }
        return lastResult.getRecommended();
    }

    public List<Recommendation> getBlockedCourses() {
        if (lastResult == null) {
            throw new IllegalStateException("Run reason() before getBlockedCourses().");
        }
        return lastResult.getBlockedByPrerequisites();
    }

    /** Explain: return why each course was recommended and which courses are blocked. */
    public String explain() {
        if (lastResult == null) {
            return "No inference has been run yet.";
        }
        return lastResult.getExplanation().formatExplanations(
                lastResult.getRecommended(), lastResult.getBlockedByPrerequisites());
    }

    public String getRuleTrace() {
        if (lastResult == null || workingMemory == null) {
            return "No inference trace available. Enter a student profile first.";
        }
        return lastResult.getExplanation().formatTrace(workingMemory);
    }

    public List<TraceStep> getTraceSteps() {
        if (lastResult == null) {
            return List.of();
        }
        return lastResult.getExplanation().getTraceSteps();
    }

    private String normalizeCourseName(String input) {
        String trimmed = input.trim();
        for (Course c : catalog) {
            if (c.getId().equalsIgnoreCase(trimmed) || c.getName().equalsIgnoreCase(trimmed)) {
                return c.getName();
            }
        }
        String lower = trimmed.toLowerCase();
        Course uniqueMatch = null;
        int matchCount = 0;
        for (Course c : catalog) {
            if (c.getName().toLowerCase().contains(lower)) {
                uniqueMatch = c;
                matchCount++;
            }
        }
        return matchCount == 1 ? uniqueMatch.getName() : trimmed;
    }
}
