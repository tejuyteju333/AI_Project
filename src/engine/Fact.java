package engine;

import java.util.Objects;

/**
 * A single attribute-value fact stored in WorkingMemory.
 */
public class Fact {
    private final String key;
    private final String value;

    public Fact(String key, String value) {
        this.key = key.trim();
        this.value = value.trim();
    }

    public String getKey() { return key; }
    public String getValue() { return value; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Fact)) return false;
        Fact other = (Fact) o;
        return key.equalsIgnoreCase(other.key) && value.equalsIgnoreCase(other.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key.toLowerCase(), value.toLowerCase());
    }

    @Override
    public String toString() {
        return key + "=" + value;
    }
}
