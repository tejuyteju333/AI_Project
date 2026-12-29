package engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Stores known and inferred facts during forward-chaining inference.
 */
public class WorkingMemory {
    private final List<Fact> facts = new ArrayList<>();

    /** Adds a fact only if not already present (prevents duplicate facts and loops). */
    public boolean addFact(Fact fact) {
        if (facts.contains(fact)) {
            return false;
        }
        facts.add(fact);
        return true;
    }

    public boolean hasFact(String key, String value) {
        for (Fact f : facts) {
            if (f.getKey().equalsIgnoreCase(key) && f.getValue().equalsIgnoreCase(value)) {
                return true;
            }
        }
        return false;
    }

    public String getFirstValue(String key) {
        for (Fact f : facts) {
            if (f.getKey().equalsIgnoreCase(key)) {
                return f.getValue();
            }
        }
        return null;
    }

    public List<String> getValues(String key) {
        List<String> result = new ArrayList<>();
        for (Fact f : facts) {
            if (f.getKey().equalsIgnoreCase(key)) {
                result.add(f.getValue());
            }
        }
        return result;
    }

    /** Checks if any value for the given key contains the query (case-insensitive). */
    public boolean containsValue(String key, String query) {
        String target = query.trim().toLowerCase();
        for (Fact f : facts) {
            if (f.getKey().equalsIgnoreCase(key)
                    && f.getValue().toLowerCase().contains(target)) {
                return true;
            }
        }
        return false;
    }

    public List<Fact> getAllFacts() {
        return Collections.unmodifiableList(facts);
    }
}
