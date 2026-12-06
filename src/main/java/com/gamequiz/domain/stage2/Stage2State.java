package com.gamequiz.domain.stage2;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Rules and state of stage 2 ("which game is this?"): 8 questions, each a game cover that the host
 * unblurs step by step (levels 1..3) and finally reveals together with the game name (level 4).
 * <p>
 * Not thread-safe: callers must hold the lock of the owning game session.
 */
public final class Stage2State {

    public static final int QUESTION_COUNT = 8;
    /** 0 = hidden, 1..3 = increasingly sharper, 4 = fully revealed with the answer. */
    public static final int MAX_LEVEL = 4;
    public static final int REVEAL_LEVEL = MAX_LEVEL;

    private final Stage2Question[] questions = new Stage2Question[QUESTION_COUNT];
    private final int[] levels = new int[QUESTION_COUNT];
    private final Stage2Outcome[] outcomes = new Stage2Outcome[QUESTION_COUNT];

    private int selectedQuestion = 1;

    /** @param drawn exactly {@link #QUESTION_COUNT} questions drawn from the question bank */
    public Stage2State(List<Stage2Question> drawn) {
        if (drawn == null || drawn.size() != QUESTION_COUNT) {
            throw new IllegalArgumentException("Exactly " + QUESTION_COUNT + " questions are required");
        }
        Arrays.fill(outcomes, Stage2Outcome.PENDING);
        for (int i = 0; i < QUESTION_COUNT; i++) {
            questions[i] = Objects.requireNonNull(drawn.get(i), "question");
        }
    }

    public int selectedQuestion() {
        return selectedQuestion;
    }

    /** Selects a question (1..8). */
    public void selectQuestion(int number) {
        checkQuestion(number);
        this.selectedQuestion = number;
    }

    public Stage2Outcome outcome(int number) {
        checkQuestion(number);
        return outcomes[number - 1];
    }

    public void setOutcome(int number, Stage2Outcome outcome) {
        checkQuestion(number);
        outcomes[number - 1] = Objects.requireNonNull(outcome, "outcome");
    }

    /** Unblur level of a question (0..{@link #MAX_LEVEL}). */
    public int level(int number) {
        checkQuestion(number);
        return levels[number - 1];
    }

    public void setLevel(int number, int level) {
        checkQuestion(number);
        if (level < 0 || level > MAX_LEVEL) {
            throw new IllegalArgumentException("Level must be between 0 and " + MAX_LEVEL);
        }
        levels[number - 1] = level;
    }

    public Stage2Question question(int number) {
        checkQuestion(number);
        return questions[number - 1];
    }

    public List<Stage2Question> questions() {
        return List.of(questions);
    }

    /** Puts another question into a slot and forgets everything that happened to the old one. */
    public void replaceQuestion(int number, Stage2Question question) {
        checkQuestion(number);
        questions[number - 1] = Objects.requireNonNull(question, "question");
        levels[number - 1] = 0;
        outcomes[number - 1] = Stage2Outcome.PENDING;
    }

    private static void checkQuestion(int number) {
        if (number < 1 || number > QUESTION_COUNT) {
            throw new IllegalArgumentException("Question number must be between 1 and " + QUESTION_COUNT);
        }
    }
}
