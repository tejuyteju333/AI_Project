# Viva Questions & Short Answers

1. **Why is this project called an AI Agent instead of a simple `if-else` script?**
   It implements the Perceive–Reason–Act–Explain agent loop and separates domain knowledge (`courses.csv`, `rules.txt`) from reasoning logic (`InferenceEngine`), allowing new rules to be added without changing Java code.

2. **What is a production-rule system?**
   A knowledge-based system consisting of a rule base (IF-THEN rules), a working memory of facts, and an inference engine that matches rules to facts and fires actions.

3. **How does forward chaining work in your `InferenceEngine`?**
   It starts from known student facts in `WorkingMemory`, matches applicable rules, fires the winning rule to assert new facts (e.g., `readiness=Honors`, `track=AI_Research`) or recommend courses, and repeats until no new rules can fire.

4. **What is the difference between forward chaining and backward chaining?**
   Forward chaining is data-driven (starts with facts and derives conclusions); backward chaining is goal-driven (starts with a target course and works backward to check if facts support it).

5. **How do you handle conflict resolution when multiple rules match simultaneously?**
   `InferenceEngine` sorts the conflict set by highest `priority` first, then by the largest number of conditions (`conditionCount`, specificity), and finally alphabetically by rule ID for determinism.

6. **How do you prevent infinite loops during forward chaining?**
   Each rule ID is recorded in `firedRuleIds` once it fires so it cannot fire repeatedly, and `WorkingMemory.addFact()` ignores duplicate facts.

7. **How does the agent prevent duplicate course recommendations?**
   `InferenceEngine` stores eligible recommendations in a `LinkedHashMap` keyed by course ID, so once a higher-priority rule recommends a course, subsequent rules targeting the same course are skipped.

8. **How are course prerequisites enforced?**
   Before adding a course to the recommended list, `InferenceEngine` verifies each prerequisite against `completed` facts in `WorkingMemory`. If any are missing, the course is withheld from recommendations and listed as `"available after completing X"`.

9. **Can a rule chain across multiple steps in your knowledge base?**
   Yes. For example, `R01` asserts `readiness=Honors`, `R07` uses `readiness=Honors` to assert `track=AI_Research`, and `R09` uses `track=AI_Research` plus `skill=MathForAI` to target `Deep Learning`.

10. **What is the role of `ExplanationFacility`?**
    It provides transparency (explainable AI) by logging every fired rule step, the conflict-set size, final `WorkingMemory` facts, and the exact rule and conditions behind each recommendation.

11. **Why store courses and rules in external files (`courses.csv`, `rules.txt`)?**
    Externalizing the knowledge base keeps the engine domain-independent: an advisor can update courses, prerequisites, or rule priorities without recompiling the Java source code.

12. **What happens if no rules match a student's profile?**
    The conflict set is empty on the first cycle, the engine terminates cleanly, returns an empty recommendation list, and reports `"No rules fired"` in the trace.
