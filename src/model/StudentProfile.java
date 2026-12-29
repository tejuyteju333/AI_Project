package model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Holds perceived student attributes collected from the CLI or web form.
 */
public class StudentProfile {
    private final int semester;
    private final double cgpa;
    private final String interest;
    private final List<String> completedCourses;
    private final String careerGoal;
    private final String skillLevel;
    private final Map<String, String> extraFacts;

    public StudentProfile(int semester, double cgpa, String interest,
                          List<String> completedCourses, String careerGoal) {
        this(semester, cgpa, interest, completedCourses, careerGoal, "", Map.of());
    }

    public StudentProfile(int semester, double cgpa, String interest,
                          List<String> completedCourses, String careerGoal, String skillLevel) {
        this(semester, cgpa, interest, completedCourses, careerGoal, skillLevel, Map.of());
    }

    public StudentProfile(int semester, double cgpa, String interest,
                          List<String> completedCourses, String careerGoal, String skillLevel,
                          Map<String, String> extraFacts) {
        this.semester = semester;
        this.cgpa = cgpa;
        this.interest = interest;
        this.completedCourses = Collections.unmodifiableList(completedCourses);
        this.careerGoal = careerGoal == null ? "" : careerGoal;
        this.skillLevel = skillLevel == null ? "" : skillLevel;
        this.extraFacts = Collections.unmodifiableMap(
                extraFacts == null ? Map.of() : new LinkedHashMap<>(extraFacts));
    }

    public int getSemester() { return semester; }
    public double getCgpa() { return cgpa; }
    public String getInterest() { return interest; }
    public List<String> getCompletedCourses() { return completedCourses; }
    public String getCareerGoal() { return careerGoal; }
    public String getSkillLevel() { return skillLevel; }
    public Map<String, String> getExtraFacts() { return extraFacts; }
}
