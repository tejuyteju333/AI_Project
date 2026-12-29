package engine;

import model.Recommendation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Records the rule execution trace and builds human-readable explanations.
 */
public class ExplanationFacility {

    public static class TraceStep {
        private final int step;
        private final String ruleId;
        private final String readableRule;
        private final List<String> factsUsed;
        private final String outcome;

        public TraceStep(int step, String ruleId, String readableRule, List<String> factsUsed, String outcome) {
            this.step = step;
            this.ruleId = ruleId;
            this.readableRule = readableRule;
            this.factsUsed = Collections.unmodifiableList(factsUsed);
            this.outcome = outcome;
        }

        public int getStep() { return step; }
        public String getRuleId() { return ruleId; }
        public String getReadableRule() { return readableRule; }
        public List<String> getFactsUsed() { return factsUsed; }
        public String getOutcome() { return outcome; }
    }

    private final List<String> traceEntries = new ArrayList<>();
    private final List<TraceStep> traceSteps = new ArrayList<>();

    public void recordStep(int step, Rule rule, int candidatesCount, String outcome) {
        recordStep(step, rule, candidatesCount, List.of(), outcome);
    }

    public void recordStep(int step, Rule rule, int candidatesCount, List<String> factsUsed, String outcome) {
        String entry = String.format("Step %d | Fired %s (priority=%d, conditions=%d, matched=%d) | IF %s -> %s",
                step, rule.getId(), rule.getPriority(), rule.getConditionCount(),
                candidatesCount, rule.getConditionSummary(), outcome);
        traceEntries.add(entry);
        traceSteps.add(new TraceStep(step, rule.getId(), rule.toReadableString(), factsUsed, outcome));
    }

    public List<String> getTraceEntries() {
        return Collections.unmodifiableList(traceEntries);
    }

    public List<TraceStep> getTraceSteps() {
        return Collections.unmodifiableList(traceSteps);
    }

    public String formatTrace(WorkingMemory memory) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== INFERENCE RULE TRACE ===\n");
        if (traceEntries.isEmpty()) {
            sb.append("No rules fired for the current profile.\n");
        } else {
            for (String entry : traceEntries) {
                sb.append("  ").append(entry).append("\n");
            }
        }
        sb.append("\n=== FINAL WORKING MEMORY FACTS ===\n");
        for (Fact fact : memory.getAllFacts()) {
            sb.append("  - ").append(fact).append("\n");
        }
        return sb.toString();
    }

    public String formatExplanations(List<Recommendation> recommended, List<Recommendation> blocked) {
        StringBuilder sb = new StringBuilder();
        if (!recommended.isEmpty()) {
            sb.append("--- Why These Courses Were Recommended ---\n");
            for (Recommendation r : recommended) {
                sb.append(String.format("  * %s [%s]: %s\n",
                        r.getCourse().getName(), r.getRuleId(), r.getReason()));
            }
        }
        if (!blocked.isEmpty()) {
            sb.append("\n--- Courses With Unmet Prerequisites ---\n");
            for (Recommendation b : blocked) {
                sb.append(String.format("  * %s (%s) -> available after completing %s [Rule %s]\n",
                        b.getCourse().getName(), b.getCourse().getId(),
                        String.join(" & ", b.getMissingPrerequisites()), b.getRuleId()));
            }
        }
        return sb.toString();
    }
}
