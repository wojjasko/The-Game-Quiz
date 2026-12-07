package com.gamequiz.domain.stage1;

import com.gamequiz.domain.common.ScoreSink;
import com.gamequiz.domain.common.Team;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Rules and state of stage 1 ("question matrix"): a 4x4 board of tiles whose columns are categories
 * drawn from the question bank, a countdown timer and a number of steals per team.
 * <p>
 * Not thread-safe: callers must hold the lock of the owning game session.
 */
public final class Stage1State {

    public static final int SIZE = 4;
    public static final int INITIAL_TIME_SECONDS = 360;
    public static final int INITIAL_STEALS = 2;
    /** A tile is worth {@code (row + 1) * TILE_POINTS_STEP} points: 5, 10, 15, 20 from the top. */
    public static final int TILE_POINTS_STEP = 5;
    public static final int LINE_BONUS_POINTS = 10;
    /** A stolen tile always gives this many points, whatever its row. */
    public static final int STEAL_POINTS = 10;
    /** Tiles of this row and above (the 5-point row is row 0) cannot be stolen. */
    public static final int FIRST_STEALABLE_ROW = 1;
    public static final int TIME_BONUS_STEP_SECONDS = 15;
    public static final int TIME_BONUS_STEP_POINTS = 5;
    public static final int TIME_BONUS_CAP_POINTS = 40;
    public static final int MAX_CATEGORY_LENGTH = 30;
    public static final int MAX_FREE_TEXT_LENGTH = Stage1Question.MAX_TEXT_LENGTH;

    public static final String IDLE_PROMPT = "Wybierz kafelek, aby wyświetlić pytanie.";
    public static final String RESET_PROMPT = "Plansza zresetowana. Wybierz kafelek.";

    private final ScoreSink scores;
    private final TileStatus[][] board = new TileStatus[SIZE][SIZE];
    /** The team that was paid the points of each tile, so a correction can take them back. */
    private final Team[][] tileScorer = new Team[SIZE][SIZE];
    /** How many points each tile paid, so that a steal (flat 10) can be taken back exactly. */
    private final int[][] tilePaid = new int[SIZE][SIZE];
    /** The four categories of this game, left to right. */
    private final Stage1Column[] columns = new Stage1Column[SIZE];
    private final Set<Line> completedLines = new LinkedHashSet<>();
    private final Map<Team, CountdownTimer> timers = new EnumMap<>(Team.class);
    private final Map<Team, Integer> steals = new EnumMap<>(Team.class);

    private String currentText = IDLE_PROMPT;
    private String currentImage;
    private String currentSound;
    private boolean imageZoomed;

    /** @param drawnColumns exactly {@link #SIZE} columns, left to right */
    public Stage1State(ScoreSink scores, List<Stage1Column> drawnColumns) {
        this.scores = Objects.requireNonNull(scores);
        if (drawnColumns == null || drawnColumns.size() != SIZE) {
            throw new IllegalArgumentException("Exactly " + SIZE + " categories are required");
        }
        for (int col = 0; col < SIZE; col++) {
            columns[col] = Objects.requireNonNull(drawnColumns.get(col), "column");
        }
        for (Team team : Team.values()) {
            timers.put(team, new CountdownTimer(INITIAL_TIME_SECONDS));
            steals.put(team, INITIAL_STEALS);
        }
        reset();
    }

    // ---- board -----------------------------------------------------------------------------------------------

    /** Points of a tile: 5, 10, 15 or 20 depending on its row. */
    public static int tilePoints(int row) {
        return (row + 1) * TILE_POINTS_STEP;
    }

    /**
     * Changes a tile. A tile taken by a team (normally or by a steal) gives that team the points of its row at once;
     * changing it again takes the points back from the previous team, so corrections keep the scores right.
     * A team that completes a new line also gets the line bonus.
     */
    public void setTile(int row, int col, TileStatus status) {
        checkCell(row, col);
        Objects.requireNonNull(status, "status");
        if (status.isSteal() && row < FIRST_STEALABLE_ROW) {
            throw new IllegalArgumentException("The 5-point tiles cannot be stolen");
        }
        board[row][col] = status;
        payTile(row, col, status);
        awardCompletedLines();
    }

    private void payTile(int row, int col, TileStatus status) {
        Team newOwner = status.owner();
        int newPoints = status.isSteal() ? STEAL_POINTS : tilePoints(row);
        Team paid = tileScorer[row][col];
        if (paid == newOwner && (paid == null || tilePaid[row][col] == newPoints)) {
            return;
        }
        if (paid != null) {
            scores.add(paid, -tilePaid[row][col]);
        }
        if (newOwner != null) {
            scores.add(newOwner, newPoints);
        }
        tileScorer[row][col] = newOwner;
        tilePaid[row][col] = newOwner == null ? 0 : newPoints;
    }

    public TileStatus tile(int row, int col) {
        checkCell(row, col);
        return board[row][col];
    }

    /** Lines that already gave their bonus. A line is rewarded only once, even if tiles change later. */
    public List<Line> completedLines() {
        return List.copyOf(completedLines);
    }

    private void awardCompletedLines() {
        for (Line line : Line.ALL) {
            if (completedLines.contains(line)) {
                continue;
            }
            for (Team team : Team.values()) {
                if (ownsWholeLine(team, line)) {
                    completedLines.add(line);
                    scores.add(team, LINE_BONUS_POINTS);
                    break;
                }
            }
        }
    }

    private boolean ownsWholeLine(Team team, Line line) {
        for (int[] cell : line.cells()) {
            if (!board[cell[0]][cell[1]].isOwnedBy(team)) {
                return false;
            }
        }
        return true;
    }

    // ---- categories and questions ----------------------------------------------------------------------------------

    public List<String> categories() {
        return Arrays.stream(columns).map(Stage1Column::name).toList();
    }

    public List<Stage1Column> columns() {
        return List.of(columns);
    }

    /** Puts another category into a column (used to re-draw a column before the game starts). */
    public void replaceColumn(int col, Stage1Column column) {
        checkCell(0, col);
        columns[col] = Objects.requireNonNull(column, "column");
    }

    public Stage1Question question(int row, int col) {
        checkCell(row, col);
        return columns[col].questions().get(row);
    }

    // ---- what is currently shown on the screen --------------------------------------------------------------------

    /**
     * Loads the question (text, image, sound) of a tile onto the screen and marks the tile as selected.
     * A tile that was already decided (taken, incorrect) keeps its status; an earlier selected tile that was never
     * decided goes back to its default look, so only one tile is selected at a time.
     */
    public void activateTile(int row, int col) {
        Stage1Question question = question(row, col);
        if (board[row][col] == TileStatus.DEFAULT) {
            for (TileStatus[] line : board) {
                for (int c = 0; c < SIZE; c++) {
                    if (line[c] == TileStatus.SELECTED) {
                        line[c] = TileStatus.DEFAULT;
                    }
                }
            }
            board[row][col] = TileStatus.SELECTED;
        }
        currentText = question.text();
        currentImage = question.hasImage() ? question.image() : null;
        currentSound = question.hasSound() ? question.sound() : null;
        imageZoomed = false;
    }

    /** Shows free text on the screen without touching the media. */
    public void setCurrentText(String text) {
        String value = text == null ? "" : text.strip();
        if (value.length() > MAX_FREE_TEXT_LENGTH) {
            throw new IllegalArgumentException("Text must have at most " + MAX_FREE_TEXT_LENGTH + " characters");
        }
        currentText = value;
    }

    public void clearCurrentQuestion() {
        currentText = IDLE_PROMPT;
        currentImage = null;
        currentSound = null;
        imageZoomed = false;
    }

    public void setImageZoomed(boolean zoomed) {
        this.imageZoomed = zoomed;
    }

    public String currentText() {
        return currentText;
    }

    /** File name of the image on the screen, or {@code null}. */
    public String currentImage() {
        return currentImage;
    }

    /** File name of the sound on the screen, or {@code null}. */
    public String currentSound() {
        return currentSound;
    }

    public boolean isImageZoomed() {
        return imageZoomed;
    }

    // ---- timers ----------------------------------------------------------------------------------------------------

    public void startTimer(Team team) {
        timers.get(team).start();
    }

    public void stopTimer(Team team) {
        timers.get(team).stop();
    }

    public void resetTimer(Team team) {
        timers.get(team).reset();
    }

    public void stopTimers() {
        timers.values().forEach(CountdownTimer::stop);
    }

    /** Advances all running timers by one second. @return {@code true} when any timer changed */
    public boolean tick() {
        boolean changed = false;
        for (CountdownTimer timer : timers.values()) {
            changed |= timer.tick();
        }
        return changed;
    }

    public int remainingSeconds(Team team) {
        return timers.get(team).remainingSeconds();
    }

    public boolean isTimerRunning(Team team) {
        return timers.get(team).isRunning();
    }

    /** Points for the remaining time: 5 per full 15 seconds, at most 40. @return the awarded points */
    public int awardTimeBonus(Team team) {
        int steps = remainingSeconds(team) / TIME_BONUS_STEP_SECONDS;
        int points = Math.min(TIME_BONUS_CAP_POINTS, steps * TIME_BONUS_STEP_POINTS);
        if (points > 0) {
            scores.add(team, points);
        }
        return points;
    }

    // ---- steals ----------------------------------------------------------------------------------------------------

    public void spendSteal(Team team) {
        steals.put(team, Math.max(0, steals.get(team) - 1));
    }

    public void resetSteals() {
        steals.replaceAll((team, count) -> INITIAL_STEALS);
    }

    public int steals(Team team) {
        return steals.get(team);
    }

    // ---- reset -----------------------------------------------------------------------------------------------------

    /** Board, screen, timers and steals back to the initial state. Scores and the drawn categories stay. */
    public void reset() {
        for (TileStatus[] row : board) {
            java.util.Arrays.fill(row, TileStatus.DEFAULT);
        }
        completedLines.clear();
        for (Team[] line : tileScorer) {
            java.util.Arrays.fill(line, null);
        }
        for (int[] line : tilePaid) {
            java.util.Arrays.fill(line, 0);
        }
        timers.values().forEach(CountdownTimer::reset);
        resetSteals();
        clearCurrentQuestion();
        currentText = RESET_PROMPT;
    }

    private static void checkCell(int row, int col) {
        if (row < 0 || row >= SIZE || col < 0 || col >= SIZE) {
            throw new IllegalArgumentException("Tile (" + row + ", " + col + ") is outside of the board");
        }
    }
}
