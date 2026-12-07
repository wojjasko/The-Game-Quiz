package com.gamequiz.domain.stage2;

import com.gamequiz.domain.common.ScoreSink;
import com.gamequiz.domain.common.Team;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Rules and state of stage 2 ("which game is this?"): 8 questions, each a game cover that the host
 * unblurs step by step (levels 1..3) and finally reveals together with the game name (level 4).
 * Whoever answers is paid at once: 20 / 15 / 10 points for levels 1 / 2 / 3. After an answer the cover is
 * revealed by itself a moment later (see {@link #tick()}).
 * <p>
 * Not thread-safe: callers must hold the lock of the owning game session.
 */
public final class Stage2State {

    public static final int QUESTION_COUNT = 8;
    /** 0 = hidden, 1..3 = increasingly sharper, 4 = fully revealed with the answer. */
    public static final int MAX_LEVEL = 4;
    public static final int REVEAL_LEVEL = MAX_LEVEL;
    /** Points for answering at level 0..4 (only levels 1..3 are worth anything). */
    private static final int[] LEVEL_POINTS = {0, 20, 15, 10, 0};
    /** Ticks (seconds) between an answer and the automatic reveal. */
    public static final int REVEAL_DELAY_TICKS = 2;

    private final Stage2Question[] questions = new Stage2Question[QUESTION_COUNT];
    private final int[] levels = new int[QUESTION_COUNT];
    private final ScoreSink scores;
    /** Level at which each question was answered; it fixes the points even after the automatic reveal. */
    private final int[] answerLevel = new int[QUESTION_COUNT];
    private final Team[] paidTeam = new Team[QUESTION_COUNT];
    private final int[] paidPoints = new int[QUESTION_COUNT];
    private int revealQuestion;
    private int revealTicks;
    private final Stage2Outcome[] outcomes = new Stage2Outcome[QUESTION_COUNT];

    private int selectedQuestion = 1;

    /** @param drawn exactly {@link #QUESTION_COUNT} questions drawn from the question bank */
    public Stage2State(ScoreSink scores, List<Stage2Question> drawn) {
        this.scores = Objects.requireNonNull(scores, "scores");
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

    /** Points for an answer given at the unblur level {@code level}. */
    public static int pointsForLevel(int level) {
        return level < 0 || level > MAX_LEVEL ? 0 : LEVEL_POINTS[level];
    }

    /**
     * Records who answered. The answering team is paid at once according to the level the cover was on; changing
     * the outcome takes the points back first, so corrections keep the scores right. After an answer the cover
     * is revealed automatically after {@link #REVEAL_DELAY_TICKS} ticks; setting {@code PENDING} cancels that.
     */
    public void setOutcome(int number, Stage2Outcome outcome) {
        checkQuestion(number);
        Objects.requireNonNull(outcome, "outcome");
        int i = number - 1;
        if (paidTeam[i] != null) {
            scores.add(paidTeam[i], -paidPoints[i]);
            paidTeam[i] = null;
            paidPoints[i] = 0;
        }
        if (outcome == Stage2Outcome.PENDING) {
            answerLevel[i] = 0;
            if (revealQuestion == number) {
                revealTicks = 0;
            }
        } else {
            if (outcomes[i] == Stage2Outcome.PENDING) {
                answerLevel[i] = levels[i];
            }
            Team team = outcome == Stage2Outcome.BLUE ? Team.BLUE : outcome == Stage2Outcome.RED ? Team.RED : null;
            int points = pointsForLevel(answerLevel[i]);
            if (team != null && points > 0) {
                scores.add(team, points);
                paidTeam[i] = team;
                paidPoints[i] = points;
            }
            if (levels[i] < REVEAL_LEVEL) {
                revealQuestion = number;
                revealTicks = REVEAL_DELAY_TICKS;
            }
        }
        outcomes[i] = outcome;
    }

    /** Called about once per second. @return {@code true} when a cover was revealed (the screen must be updated) */
    public boolean tick() {
        if (revealTicks <= 0) {
            return false;
        }
        revealTicks--;
        if (revealTicks == 0) {
            levels[revealQuestion - 1] = REVEAL_LEVEL;
            return true;
        }
        return false;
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
        if (paidTeam[number - 1] != null) {
            scores.add(paidTeam[number - 1], -paidPoints[number - 1]);
        }
        paidTeam[number - 1] = null;
        paidPoints[number - 1] = 0;
        answerLevel[number - 1] = 0;
        if (revealQuestion == number) {
            revealTicks = 0;
        }
        levels[number - 1] = 0;
        outcomes[number - 1] = Stage2Outcome.PENDING;
    }

    private static void checkQuestion(int number) {
        if (number < 1 || number > QUESTION_COUNT) {
            throw new IllegalArgumentException("Question number must be between 1 and " + QUESTION_COUNT);
        }
    }
}
