package com.gamequiz.domain.stage1;

import com.gamequiz.domain.common.Team;

/** State of one tile of the stage-1 board. The names are part of the public JSON API. */
public enum TileStatus {
    DEFAULT,
    BLUE,
    RED,
    INCORRECT,
    BLUE_STEAL,
    RED_STEAL,
    SELECTED;

    /** The team that owns the tile (a stolen tile counts for the team that stole it), or {@code null}. */
    public Team owner() {
        return switch (this) {
            case BLUE, BLUE_STEAL -> Team.BLUE;
            case RED, RED_STEAL -> Team.RED;
            default -> null;
        };
    }

    /** Whether the tile was taken from the opponent with a steal. */
    public boolean isSteal() {
        return this == BLUE_STEAL || this == RED_STEAL;
    }

    public boolean isOwnedBy(Team team) {
        return owner() == team;
    }
}
