import agent.CourseRecommenderAgent;
import kb.KnowledgeBaseLoader;
import model.Course;
import model.Recommendation;
import model.StudentProfile;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Console CLI entry point for the Production-Rule Course Recommender AI Agent.
 */
public class Main {
    private static String dataDir() {
        String env = System.getenv("DATA_DIR");
        return (env == null || env.isBlank()) ? "data" : env.trim();
    }

    public static void main(String[] args) {
        String dir = dataDir();
        List<Course> catalog;
        CourseRecommenderAgent agent;
        try {
            catalog = KnowledgeBaseLoader.loadCourses(Paths.get(dir, "courses.csv").toString());
            agent = new CourseRecommenderAgent(catalog,
                    KnowledgeBaseLoader.loadRules(Paths.get(dir, "rules.txt").toString()));
        } catch (IOException | RuntimeException e) {
            System.err.println("Failed to load knowledge base: " + e.getMessage());
            return;
        }

        Scanner scanner = new Scanner(System.in);
        boolean hasProfile = false;

        System.out.println("====================================================");
        System.out.println("  Production-Rule Course Recommender AI Agent");
        System.out.println("====================================================");

        while (true) {
            printMenu();
            Integer choice = readIntInRange(scanner, "Choose an option (1-5): ", 1, 5);
            if (choice == null) {
                System.out.println("\nInput closed. Exiting.");
                break;
            }

            switch (choice) {
                case 1:
                    StudentProfile profile = readStudentProfile(scanner);
                    if (profile == null) {
                        System.out.println("\nInput closed. Exiting.");
                        return;
                    }
                    agent.perceive(profile);
                    agent.reason();
                    hasProfile = true;
                    System.out.println("\nProfile saved and inference completed! Select option 2 or 3 to view results.");
                    break;
                case 2:
                    if (!hasProfile) {
                        System.out.println("\nPlease enter a student profile first (Option 1).");
                    } else {
                        printRecommendations(agent);
                    }
                    break;
                case 3:
                    if (!hasProfile) {
                        System.out.println("\nPlease enter a student profile first (Option 1).");
                    } else {
                        System.out.println("\n" + agent.getRuleTrace());
                    }
                    break;
                case 4:
                    printCourses(catalog);
                    break;
                case 5:
                    System.out.println("Goodbye!");
                    return;
            }
        }
    }

    private static void printMenu() {
        System.out.println("\n--- MENU ---");
        System.out.println("1. Enter Student Profile");
        System.out.println("2. View Recommendations");
        System.out.println("3. View Rule Trace");
        System.out.println("4. List Courses");
        System.out.println("5. Exit");
    }

    private static StudentProfile readStudentProfile(Scanner scanner) {
        System.out.println("\n--- Enter Student Profile ---");
        Integer semester = readIntInRange(scanner, "Current Semester (1-8): ", 1, 8);
        if (semester == null) return null;

        Double cgpa = readDoubleInRange(scanner, "Current CGPA (0.0-10.0): ", 0.0, 10.0);
        if (cgpa == null) return null;

        String interest = readNonEmpty(scanner,
                "Interest Area (e.g., AI, Data, Systems, Cloud, Web, Security): ");
        if (interest == null) return null;

        String completedLine = readLineOrNull(scanner,
                "Completed Courses (comma-separated IDs/names, or 'none'): ");
        if (completedLine == null) return null;

        List<String> completed = new ArrayList<>();
        if (!completedLine.trim().equalsIgnoreCase("none") && !completedLine.trim().isEmpty()) {
            for (String item : completedLine.split(",")) {
                String trimmed = item.trim();
                if (!trimmed.isEmpty()) {
                    completed.add(trimmed);
                }
            }
        }

        String goal = readNonEmpty(scanner,
                "Career Goal (e.g., ML Engineer, NLP Engineer, Data Engineer, Cloud Architect): ");
        if (goal == null) return null;

        return new StudentProfile(semester, cgpa, interest, completed, goal);
    }

    private static void printRecommendations(CourseRecommenderAgent agent) {
        List<Recommendation> recs = agent.act();
        List<Recommendation> blocked = agent.getBlockedCourses();

        System.out.println("\n=== RECOMMENDED COURSES ===");
        if (recs.isEmpty()) {
            System.out.println("No eligible courses matched your profile.");
        } else {
            for (int i = 0; i < recs.size(); i++) {
                Recommendation r = recs.get(i);
                Course c = r.getCourse();
                System.out.printf("%d. %s (%s) | Domain: %s | Difficulty: %s | Credits: %d | Priority: %d | Career: %s%n",
                        i + 1, c.getName(), c.getId(), c.getDomain(), c.getDifficulty(),
                        c.getCredits(), r.getPriority(), c.getCareerOutcome());
            }
        }
        if (!recs.isEmpty() || !blocked.isEmpty()) {
            System.out.println("\n" + agent.explain());
        }
    }

    private static void printCourses(List<Course> catalog) {
        System.out.println("\n=== COURSE CATALOG (" + catalog.size() + " courses) ===");
        for (Course c : catalog) {
            System.out.println("  " + c);
        }
    }

    private static String readLineOrNull(Scanner scanner, String prompt) {
        System.out.print(prompt);
        if (!scanner.hasNextLine()) {
            return null;
        }
        return scanner.nextLine();
    }

    private static String readNonEmpty(Scanner scanner, String prompt) {
        while (true) {
            String line = readLineOrNull(scanner, prompt);
            if (line == null) return null;
            if (!line.trim().isEmpty()) {
                return line.trim();
            }
            System.out.println("Input cannot be empty. Please try again.");
        }
    }

    private static Integer readIntInRange(Scanner scanner, String prompt, int min, int max) {
        while (true) {
            String line = readLineOrNull(scanner, prompt);
            if (line == null) return null;
            try {
                int val = Integer.parseInt(line.trim());
                if (val >= min && val <= max) {
                    return val;
                }
                System.out.printf("Please enter a whole number between %d and %d.%n", min, max);
            } catch (NumberFormatException e) {
                System.out.println("Invalid integer. Please try again.");
            }
        }
    }

    private static Double readDoubleInRange(Scanner scanner, String prompt, double min, double max) {
        while (true) {
            String line = readLineOrNull(scanner, prompt);
            if (line == null) return null;
            try {
                double val = Double.parseDouble(line.trim());
                if (val >= min && val <= max) {
                    return val;
                }
                System.out.printf("Please enter a number between %.1f and %.1f.%n", min, max);
            } catch (NumberFormatException e) {
                System.out.println("Invalid decimal number. Please try again.");
            }
        }
    }
}
