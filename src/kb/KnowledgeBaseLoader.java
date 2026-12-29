package kb;

import engine.Rule;
import model.Course;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads courses from CSV and production rules from plain text without external libraries.
 */
public class KnowledgeBaseLoader {

    public static List<Course> loadCourses(String filePath) throws IOException {
        List<Course> courses = new ArrayList<>();
        List<String> lines = Files.readAllLines(Paths.get(filePath));
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (i == 0 && line.toLowerCase().startsWith("id,")) {
                continue; // skip CSV header
            }
            String[] parts = line.split(",", -1);
            if (parts.length < 7) {
                throw new IllegalArgumentException("Invalid course row at line " + (i + 1) + ": " + line);
            }
            List<String> prereqs = new ArrayList<>();
            String rawPrereqs = parts[4].trim();
            if (!rawPrereqs.isEmpty() && !rawPrereqs.equalsIgnoreCase("NONE")) {
                for (String p : rawPrereqs.split(";")) {
                    String trimmed = p.trim();
                    if (!trimmed.isEmpty()) {
                        prereqs.add(trimmed);
                    }
                }
            }
            int credits = Integer.parseInt(parts[5].trim());
            courses.add(new Course(
                    parts[0].trim(), parts[1].trim(), parts[2].trim(),
                    parts[3].trim(), prereqs, credits, parts[6].trim()
            ));
        }
        return courses;
    }

    public static List<Rule> loadRules(String filePath) throws IOException {
        List<Rule> rules = new ArrayList<>();
        List<String> lines = Files.readAllLines(Paths.get(filePath));
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            rules.add(Rule.parse(line));
        }
        return rules;
    }
}
