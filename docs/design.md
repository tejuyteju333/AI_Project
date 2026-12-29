# System Design: Production-Rule Course Recommender AI Agent

## 1. Problem Statement
Undergraduate CSE students often struggle to select elective courses that align with their CGPA, current semester, career goals, and completed prerequisites. This project implements a rule-based AI agent in plain Java that uses forward-chaining inference over an external knowledge base (`data/courses.csv` and `data/rules.txt`) to produce ranked, prerequisite-checked, and explainable course recommendations.

## 2. PEAS Description
| Component | Description |
| :--- | :--- |
| **Performance Measure** | Relevant, ranked recommendations; 0 unmet-prerequisite violations; no duplicate courses; clear rule-level explanations. |
| **Environment** | Academic advising context: 20-course catalog, 24 production rules, and student profile inputs via console CLI. |
| **Actuators** | Console output displaying ranked recommendations, blocked courses ("available after completing X"), and rule traces. |
| **Sensors** | Console input prompts reading semester, CGPA, interest area, completed courses, and career goal. |

## 3. Architecture
1. **Knowledge Base (`kb`, `data/`)**: `KnowledgeBaseLoader` reads `courses.csv` and `rules.txt` into `Course` and `Rule` objects.
2. **Agent (`CourseRecommenderAgent`)**:
   - **Perceive**: Converts `StudentProfile` attributes into `Fact` objects in `WorkingMemory` (normalizing course IDs/names).
   - **Reason**: Invokes `InferenceEngine` to run forward chaining.
   - **Act**: Returns ranked eligible `Recommendation` items (plus prerequisite-blocked items).
   - **Explain**: Uses `ExplanationFacility` to show fired rules, matched conditions, and blocked prerequisites.
3. **Inference Engine (`engine`)**: Matches unfired rules against `WorkingMemory`, resolves conflicts (highest priority → most conditions → rule ID), fires the winner, updates `WorkingMemory` or records recommendations, and repeats until quiescence.

## 4. Forward-Chaining Inference Cycle
```mermaid
flowchart TD
    A["Perceive: Load StudentProfile into WorkingMemory"] --> B["Match: Find unfired rules whose IF conditions hold"]
    B --> C{"Any matching rules?"}
    C -- No --> D["Return ranked recommendations & explanation trace"]
    C -- Yes --> E["Conflict Resolution: Highest priority, then most conditions"]
    E --> F["Fire top rule & mark rule ID as fired"]
    F --> G{"Action type?"}
    G -- "ASSERT fact" --> H["Add new Fact to WorkingMemory (if absent)"]
    G -- "RECOMMEND course" --> I{"Already completed or duplicate?"}
    I -- Yes --> B
    I -- No --> J{"Prerequisites met?"}
    J -- Yes --> K["Add to Recommended list"]
    J -- No --> L["Add to 'Available after completing X' list"]
    H --> B
    K --> B
    L --> B
```

## 5. Production Rule Format
Each rule in `data/rules.txt` follows:
```text
<RuleID> | priority=<int> | IF <cond1> AND <cond2> ... THEN <ASSERT key=value | RECOMMEND "Course Name">
```
Supported condition operators: `=`, `>=`, `<=`, `>`, `<`, and `contains`.

Example:
```text
R08 | priority=8 | IF interest=AI AND completed contains "Python" AND cgpa>=7.0 THEN RECOMMEND "Machine Learning"
```
