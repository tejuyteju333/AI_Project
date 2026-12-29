package engine;

import model.Course;
import model.Recommendation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Forward-chaining inference engine with conflict resolution and loop prevention.
 */
public class InferenceEngine {

    public static class InferenceResult {
        private final List<Recommendation> recommended;
        private final List<Recommendation> blockedByPrerequisites;
        private final ExplanationFacility explanation;

        public InferenceResult(List<Recommendation> recommended,
                               List<Recommendation> blockedByPrerequisites,
                               ExplanationFacility explanation) {
            this.recommended = recommended;
            this.blockedByPrerequisites = blockedByPrerequisites;
            this.explanation = explanation;
        }

        public List<Recommendation> getRecommended() { return recommended; }
        public List<Recommendation> getBlockedByPrerequisites() { return blockedByPrerequisites; }
        public ExplanationFacility getExplanation() { return explanation; }
    }

    public InferenceResult run(WorkingMemory memory, List<Rule> rules, List<Course> catalog) {
        ExplanationFacility explanation = new ExplanationFacility();
        Set<String> firedRuleIds = new HashSet<>();
        Map<String, Recommendation> recommendedMap = new LinkedHashMap<>();
        Map<String, Recommendation> blockedMap = new LinkedHashMap<>();

        int step = 0;
        while (true) {
            // 1. Match: collect unfired rules whose conditions hold in WorkingMemory
            List<Rule> conflictSet = new ArrayList<>();
            for (Rule rule : rules) {
                if (!firedRuleIds.contains(rule.getId()) && rule.matches(memory)) {
                    conflictSet.add(rule);
                }
            }
            if (conflictSet.isEmpty()) {
                break; // No more rules can fire
            }

            // 2. Conflict Resolution: higher priority, then more conditions, then rule ID
            conflictSet.sort((a, b) -> {
                int cmp = Integer.compare(b.getPriority(), a.getPriority());
                if (cmp != 0) return cmp;
                cmp = Integer.compare(b.getConditionCount(), a.getConditionCount());
                if (cmp != 0) return cmp;
                return a.getId().compareTo(b.getId());
            });

            // 3. Fire the selected rule
            Rule winner = conflictSet.get(0);
            firedRuleIds.add(winner.getId());
            step++;
            List<String> factsUsed = winner.matchedFactsSummary(memory);

            if (winner.getActionType() == Rule.ActionType.ASSERT) {
                Fact inferred = new Fact(winner.getActionKey(), winner.getActionValue());
                boolean added = memory.addFact(inferred);
                String note = added ? "ASSERT " + inferred : "ASSERT " + inferred + " (already known)";
                explanation.recordStep(step, winner, conflictSet.size(), factsUsed, note);
            } else {
                String outcome = handleRecommendation(winner, memory, catalog, recommendedMap, blockedMap);
                explanation.recordStep(step, winner, conflictSet.size(), factsUsed, outcome);
            }
        }

        List<Recommendation> ranked = new ArrayList<>(recommendedMap.values());
        ranked.sort(Comparator.comparingInt(Recommendation::getPriority).reversed()
                .thenComparing(r -> r.getCourse().getName()));

        List<Recommendation> blocked = new ArrayList<>(blockedMap.values());
        return new InferenceResult(ranked, blocked, explanation);
    }

    private String handleRecommendation(Rule rule, WorkingMemory memory, List<Course> catalog,
                                        Map<String, Recommendation> recommendedMap,
                                        Map<String, Recommendation> blockedMap) {
        Course course = findCourse(catalog, rule.getActionValue());
        if (course == null) {
            return "RECOMMEND \"" + rule.getActionValue() + "\" (course not found in catalog)";
        }
        if (hasCompleted(memory, course.getName()) || hasCompleted(memory, course.getId())) {
            return "SKIP \"" + course.getName() + "\" (already completed)";
        }

        List<String> missingPrereqs = new ArrayList<>();
        for (String prereq : course.getPrerequisites()) {
            Course prereqCourse = findCourse(catalog, prereq);
            boolean met = hasCompleted(memory, prereq)
                    || (prereqCourse != null && hasCompleted(memory, prereqCourse.getId()));
            if (!met) {
                missingPrereqs.add(prereq);
            }
        }

        String reason = "Matched (" + rule.getConditionSummary() + ") with priority " + rule.getPriority();
        String readable = rule.toReadableString();
        if (missingPrereqs.isEmpty()) {
            if (!recommendedMap.containsKey(course.getId())) {
                recommendedMap.put(course.getId(), new Recommendation(
                        course, rule.getPriority(), rule.getId(), reason, true, List.of(), readable));
                return "RECOMMEND \"" + course.getName() + "\"";
            }
            recommendedMap.get(course.getId()).addMatchingRule(readable);
            return "RECOMMEND \"" + course.getName() + "\" (duplicate skipped)";
        } else {
            if (!recommendedMap.containsKey(course.getId()) && !blockedMap.containsKey(course.getId())) {
                blockedMap.put(course.getId(), new Recommendation(
                        course, rule.getPriority(), rule.getId(), reason, false, missingPrereqs, readable));
            } else if (blockedMap.containsKey(course.getId())) {
                blockedMap.get(course.getId()).addMatchingRule(readable);
            }
            return "BLOCKED \"" + course.getName() + "\" (missing prerequisites: "
                    + String.join(", ", missingPrereqs) + ")";
        }
    }

    private Course findCourse(List<Course> catalog, String nameOrId) {
        for (Course c : catalog) {
            if (c.getName().equalsIgnoreCase(nameOrId) || c.getId().equalsIgnoreCase(nameOrId)) {
                return c;
            }
        }
        return null;
    }

    private boolean hasCompleted(WorkingMemory memory, String courseNameOrId) {
        for (String completed : memory.getValues("completed")) {
            if (completed.equalsIgnoreCase(courseNameOrId)) {
                return true;
            }
        }
        return false;
    }
}
