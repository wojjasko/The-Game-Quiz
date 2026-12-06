package com.gamequiz.domain.stage2;

import com.gamequiz.domain.common.Names;

/**
 * One question of stage 2 ("which game is this?"): the answer (the game name) and the file name of its cover
 * from {@code data/covers}. Both are only ever shown to the host until the cover is revealed.
 */
public record Stage2Question(String answer, String cover) {

    public static final int MAX_ANSWER_LENGTH = 100;

    public Stage2Question {
        answer = Names.clean(answer, MAX_ANSWER_LENGTH, "Answer");
        cover = Names.fileName(cover, "Cover");
        if (cover.isEmpty()) {
            throw new IllegalArgumentException("Question \"" + answer + "\" has an empty cover name");
        }
    }
}
