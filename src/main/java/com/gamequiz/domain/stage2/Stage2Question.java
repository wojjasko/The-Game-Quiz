package com.gamequiz.domain.stage2;

import com.gamequiz.domain.common.Names;

/**
 * One question of stage 2 ("which game is this?"): three image file names (from {@code media/images/stage2})
 * and the answer, which is only ever shown to the host.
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
