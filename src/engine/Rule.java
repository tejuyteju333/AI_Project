package engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Represents an IF-THEN production rule with a priority and conjunctive conditions.
 */
public class Rule {

    public enum ActionType {
        ASSERT, RECOMMEND
    }

    public static class Condition {
        private final String key;
        private final String operator;
        private final String value;

        public Condition(String key, String operator, String value) {
            this.key = key.trim();
            this.operator = operator.trim();
            this.value = value.trim();
        }

        public boolean evaluate(WorkingMemory wm) {
            if ("contains".equalsIgnoreCase(operator)) {
                return wm.containsValue(key, value);
            }
            if ("=".equals(operator)) {
                return wm.hasFact(key, value);
            }
            String actualStr = wm.getFirstValue(key);
            if (actualStr == null) {
                return false;
            }
            try {
                double actual = Double.parseDouble(actualStr);
                double expected = Double.parseDouble(value);
                switch (operator) {
                    case ">=": return actual >= expected;
                    case "<=": return actual <= expected;
                    case ">":  return actual > expected;
                    case "<":  return actual < expected;
                    default:   return false;
                }
            } catch (NumberFormatException e) {
                return false;
            }
        }

        public String getKey() { return key; }
        public String getOperator() { return operator; }
        public String getValue() { return value; }

        public String toReadableString() {
            if ("contains".equalsIgnoreCase(operator)) {
                return key + " contains " + value;
            }
            return key + " " + operator + " " + value;
        }

        @Override
        public String toString() {
            return key + ("contains".equals(operator) ? " contains \"" + value + "\"" : operator + value);
        }
    }

    private final String id;
    private final int priority;
    private final List<Condition> conditions;
    private final ActionType actionType;
    private final String actionKey;
    private final String actionValue;
    private final String rawText;

    public Rule(String id, int priority, List<Condition> conditions,
                ActionType actionType, String actionKey, String actionValue, String rawText) {
        this.id = id;
        this.priority = priority;
        this.conditions = Collections.unmodifiableList(conditions);
        this.actionType = actionType;
        this.actionKey = actionKey;
        this.actionValue = actionValue;
        this.rawText = rawText;
    }

    public boolean matches(WorkingMemory wm) {
        for (Condition c : conditions) {
            if (!c.evaluate(wm)) {
                return false;
            }
        }
        return true;
    }

    public String getId() { return id; }
    public int getPriority() { return priority; }
    public int getConditionCount() { return conditions.size(); }
    public List<Condition> getConditions() { return conditions; }
    public ActionType getActionType() { return actionType; }
    public String getActionKey() { return actionKey; }
    public String getActionValue() { return actionValue; }
    public String getRawText() { return rawText; }

    public String getConditionSummary() {
        List<String> parts = new ArrayList<>();
        for (Condition c : conditions) {
            parts.add(c.toString());
        }
        return String.join(" AND ", parts);
    }

    /** Formats rule in human-readable form: IF cond1 AND cond2 THEN recommend Course (priority N). */
    public String toReadableString() {
        List<String> condParts = new ArrayList<>();
        for (Condition c : conditions) {
            condParts.add(c.toReadableString());
        }
        String actionText = actionType == ActionType.ASSERT
                ? "assert " + actionKey + " = " + actionValue
                : "recommend " + actionValue;
        return "IF " + String.join(" AND ", condParts)
                + " THEN " + actionText + " (priority " + priority + ")";
    }

    /** Returns the working-memory facts that satisfied this rule's conditions. */
    public List<String> matchedFactsSummary(WorkingMemory wm) {
        List<String> used = new ArrayList<>();
        for (Condition c : conditions) {
            if ("contains".equalsIgnoreCase(c.getOperator())) {
                String target = c.getValue().toLowerCase();
                for (String val : wm.getValues(c.getKey())) {
                    if (val.toLowerCase().contains(target)) {
                        used.add(c.getKey() + "=" + val);
                    }
                }
            } else if ("=".equals(c.getOperator())) {
                used.add(c.getKey() + "=" + c.getValue());
            } else {
                String actual = wm.getFirstValue(c.getKey());
                if (actual != null) {
                    used.add(c.getKey() + "=" + actual);
                }
            }
        }
        return used;
    }

    /** Parses: R01 | priority=10 | IF cond1 AND cond2 THEN ASSERT k=v | RECOMMEND "Name" */
    public static Rule parse(String line) {
        String[] segments = line.split("\\|");
        if (segments.length != 3) {
            throw new IllegalArgumentException("Invalid rule format: " + line);
        }
        String id = segments[0].trim();
        String prioPart = segments[1].trim();
        if (!prioPart.toLowerCase().startsWith("priority=")) {
            throw new IllegalArgumentException("Missing priority in rule: " + line);
        }
        int priority = Integer.parseInt(prioPart.substring("priority=".length()).trim());

        String body = segments[2].trim();
        int thenIdx = body.indexOf(" THEN ");
        if (!body.startsWith("IF ") || thenIdx < 0) {
            throw new IllegalArgumentException("Missing IF...THEN in rule: " + line);
        }
        String condSection = body.substring(3, thenIdx).trim();
        String actionSection = body.substring(thenIdx + 6).trim();

        List<Condition> conditions = new ArrayList<>();
        for (String token : condSection.split(" AND ")) {
            conditions.add(parseCondition(token.trim()));
        }

        ActionType actionType;
        String actionKey = "";
        String actionValue;
        if (actionSection.startsWith("ASSERT ")) {
            actionType = ActionType.ASSERT;
            String kv = actionSection.substring("ASSERT ".length()).trim();
            int eq = kv.indexOf('=');
            if (eq < 1) {
                throw new IllegalArgumentException("Invalid ASSERT action: " + line);
            }
            actionKey = kv.substring(0, eq).trim();
            actionValue = stripQuotes(kv.substring(eq + 1).trim());
        } else if (actionSection.startsWith("RECOMMEND ")) {
            actionType = ActionType.RECOMMEND;
            actionValue = stripQuotes(actionSection.substring("RECOMMEND ".length()).trim());
        } else {
            throw new IllegalArgumentException("Unknown action in rule: " + line);
        }

        return new Rule(id, priority, conditions, actionType, actionKey, actionValue, line);
    }

    private static Condition parseCondition(String expr) {
        int containsIdx = expr.toLowerCase().indexOf(" contains ");
        if (containsIdx > 0) {
            String key = expr.substring(0, containsIdx).trim();
            String val = stripQuotes(expr.substring(containsIdx + 10).trim());
            return new Condition(key, "contains", val);
        }
        String[] ops = {">=", "<=", ">", "<", "="};
        for (String op : ops) {
            int idx = expr.indexOf(op);
            if (idx > 0) {
                String key = expr.substring(0, idx).trim();
                String val = stripQuotes(expr.substring(idx + op.length()).trim());
                return new Condition(key, op, val);
            }
        }
        throw new IllegalArgumentException("Invalid condition: " + expr);
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }
}
