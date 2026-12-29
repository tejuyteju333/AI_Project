package web;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Represents required skills and minimum proficiency levels for a career goal in data/careers.csv.
 */
public class CareerRequirement {
    private final String careerGoal;
    private final Map<String, String> requiredSkills; // skill -> required level
    private final String minimumLevel;

    public CareerRequirement(String careerGoal, Map<String, String> requiredSkills, String minimumLevel) {
        this.careerGoal = careerGoal;
        this.requiredSkills = Collections.unmodifiableMap(new LinkedHashMap<>(requiredSkills));
        this.minimumLevel = minimumLevel;
    }

    public String getCareerGoal() { return careerGoal; }
    public Map<String, String> getRequiredSkills() { return requiredSkills; }
    public String getMinimumLevel() { return minimumLevel; }

    /** Formats requiredSkills back to CSV representation: Skill:Level;Skill2:Level2 */
    public String formatRequiredSkillsCsv() {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : requiredSkills.entrySet()) {
            if (sb.length() > 0) sb.append(";");
            sb.append(e.getKey()).append(":").append(e.getValue());
        }
        return sb.toString();
    }

    public static Map<String, String> parseRequiredSkills(String raw, String defaultLevel) {
        Map<String, String> map = new LinkedHashMap<>();
        String fallback = (defaultLevel == null || defaultLevel.isBlank()) ? "Intermediate" : defaultLevel.trim();
        if (raw == null || raw.isBlank()) {
            return map;
        }
        for (String item : raw.split(";")) {
            String trimmed = item.trim();
            if (trimmed.isEmpty()) continue;
            int colon = trimmed.indexOf(':');
            if (colon > 0 && colon < trimmed.length() - 1) {
                map.put(trimmed.substring(0, colon).trim(), trimmed.substring(colon + 1).trim());
            } else {
                map.put(trimmed, fallback);
            }
        }
        return map;
    }
}
