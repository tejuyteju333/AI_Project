package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents either an eligible course recommendation or a course blocked by unmet prerequisites.
 */
public class Recommendation {
    private final Course course;
    private final int priority;
    private final String ruleId;
    private final String reason;
    private final boolean eligible;
    private final List<String> missingPrerequisites;
    private final List<String> matchingRules = new ArrayList<>();

    public Recommendation(Course course, int priority, String ruleId, String reason,
                          boolean eligible, List<String> missingPrerequisites) {
        this(course, priority, ruleId, reason, eligible, missingPrerequisites, "");
    }

    public Recommendation(Course course, int priority, String ruleId, String reason,
                          boolean eligible, List<String> missingPrerequisites, String readableRule) {
        this.course = course;
        this.priority = priority;
        this.ruleId = ruleId;
        this.reason = reason;
        this.eligible = eligible;
        this.missingPrerequisites = Collections.unmodifiableList(missingPrerequisites);
        if (readableRule != null && !readableRule.isEmpty()) {
            this.matchingRules.add(readableRule);
        }
    }

    public void addMatchingRule(String readableRule) {
        if (readableRule != null && !readableRule.isEmpty() && !matchingRules.contains(readableRule)) {
            matchingRules.add(readableRule);
        }
    }

    public Course getCourse() { return course; }
    public int getPriority() { return priority; }
    public String getRuleId() { return ruleId; }
    public String getReason() { return reason; }
    public boolean isEligible() { return eligible; }
    public List<String> getMissingPrerequisites() { return missingPrerequisites; }
    public List<String> getMatchingRules() { return Collections.unmodifiableList(matchingRules); }
}
