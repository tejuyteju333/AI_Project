package model;

import java.util.Collections;
import java.util.List;

/**
 * Represents a course in the knowledge base.
 */
public class Course {
    private final String id;
    private final String name;
    private final String domain;
    private final String difficulty;
    private final List<String> prerequisites;
    private final int credits;
    private final String careerOutcome;

    public Course(String id, String name, String domain, String difficulty,
                  List<String> prerequisites, int credits, String careerOutcome) {
        this.id = id;
        this.name = name;
        this.domain = domain;
        this.difficulty = difficulty;
        this.prerequisites = Collections.unmodifiableList(prerequisites);
        this.credits = credits;
        this.careerOutcome = careerOutcome;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDomain() { return domain; }
    public String getDifficulty() { return difficulty; }
    public List<String> getPrerequisites() { return prerequisites; }
    public int getCredits() { return credits; }
    public String getCareerOutcome() { return careerOutcome; }

    @Override
    public String toString() {
        String prereqs = prerequisites.isEmpty() ? "None" : String.join(", ", prerequisites);
        return String.format("%s | %s (%s, %s, %d cr) | Prereqs: %s | Career: %s",
                id, name, domain, difficulty, credits, prereqs, careerOutcome);
    }
}
