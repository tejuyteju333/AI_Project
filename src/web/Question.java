package web;

/**
 * Represents one multiple-choice question in data/questions.csv.
 */
public class Question {
    private final String id;
    private final String skill;
    private final String difficulty; // EASY, MEDIUM, HARD
    private final String questionText;
    private final String optionA;
    private final String optionB;
    private final String optionC;
    private final String optionD;
    private final String correctOption; // A, B, C, or D
    private final String explanation;

    public Question(String id, String skill, String difficulty, String questionText,
                    String optionA, String optionB, String optionC, String optionD,
                    String correctOption, String explanation) {
        this.id = id;
        this.skill = skill;
        this.difficulty = difficulty.toUpperCase();
        this.questionText = questionText;
        this.optionA = optionA;
        this.optionB = optionB;
        this.optionC = optionC;
        this.optionD = optionD;
        this.correctOption = correctOption.toUpperCase();
        this.explanation = explanation;
    }

    public String getId() { return id; }
    public String getSkill() { return skill; }
    public String getDifficulty() { return difficulty; }
    public String getQuestionText() { return questionText; }
    public String getOptionA() { return optionA; }
    public String getOptionB() { return optionB; }
    public String getOptionC() { return optionC; }
    public String getOptionD() { return optionD; }
    public String getCorrectOption() { return correctOption; }
    public String getExplanation() { return explanation; }

    public String getCorrectOptionText() {
        switch (correctOption) {
            case "A": return optionA;
            case "B": return optionB;
            case "C": return optionC;
            case "D": return optionD;
            default: return "";
        }
    }
}
