package web;

/**
 * Represents one past recommendation run stored in data/history.csv.
 */
public class HistoryEntry {
    private final String userId;
    private final String timestamp;
    private final String profileSummary;
    private final String recommendedCourses;

    public HistoryEntry(String userId, String timestamp, String profileSummary, String recommendedCourses) {
        this.userId = userId;
        this.timestamp = timestamp;
        this.profileSummary = profileSummary;
        this.recommendedCourses = recommendedCourses;
    }

    public String getUserId() { return userId; }
    public String getTimestamp() { return timestamp; }
    public String getProfileSummary() { return profileSummary; }
    public String getRecommendedCourses() { return recommendedCourses; }
}
