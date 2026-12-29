package web;

/**
 * Represents a completed skill assessment record persisted in data/assessments.csv.
 */
public class AssessmentAttempt {
    private final String userId;
    private final String skill;
    private final int score;
    private final String level;
    private final String timestamp;

    public AssessmentAttempt(String userId, String skill, int score, String level, String timestamp) {
        this.userId = userId;
        this.skill = skill;
        this.score = score;
        this.level = level;
        this.timestamp = timestamp;
    }

    public String getUserId() { return userId; }
    public String getSkill() { return skill; }
    public int getScore() { return score; }
    public String getLevel() { return level; }
    public String getTimestamp() { return timestamp; }
}
