package com.gamequiz.service;

import com.gamequiz.domain.GameSession;
import com.gamequiz.domain.Player;
import com.gamequiz.domain.common.Team;
import com.gamequiz.web.dto.GameDtos.GameSnapshot;
import com.gamequiz.web.dto.GameDtos.HostSnapshot;
import com.gamequiz.web.dto.GameDtos.JoinResponse;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.function.Consumer;

/**
 * The single entry point for everything that changes or reads a game. For each command it
 * <ol>
 *     <li>finds the game and (for host commands) checks the host token,</li>
 *     <li>runs the change under the session lock and builds the snapshots while still holding it,</li>
 *     <li>broadcasts the new public snapshot after the lock is released.</li>
 * </ol>
 * Controllers therefore only describe <em>what</em> changes.
 */
@Service
public class GameCommands {

    private final GameRegistry registry;
    private final GameViews views;
    private final GameBroadcaster broadcaster;

    public GameCommands(GameRegistry registry, GameViews views, GameBroadcaster broadcaster) {
        this.registry = registry;
        this.views = views;
        this.broadcaster = broadcaster;
    }

    /** Runs a host action, broadcasts the result and returns the host view. */
    public HostSnapshot host(String code, String hostToken, Consumer<GameSession> action) {
        GameSession session = requireHost(code, hostToken);
        Snapshots snapshots = session.locked(() -> {
            action.accept(session);
            session.touch();
            return new Snapshots(views.publicSnapshot(session), views.hostSnapshot(session));
        });
        broadcaster.sendState(session.code(), snapshots.publicView());
        return snapshots.hostView();
    }

    /** The host view without changing anything (initial load, re-sync). */
    public HostSnapshot hostView(String code, String hostToken) {
        GameSession session = requireHost(code, hostToken);
        return session.locked(() -> views.hostSnapshot(session));
    }

    /** Verifies the host token and returns the game. */
    public GameSession requireHost(String code, String hostToken) {
        GameSession session = registry.require(code);
        if (!isHostToken(session, hostToken)) {
            throw new ForbiddenException("Missing or wrong host token");
        }
        return session;
    }

    private static boolean isHostToken(GameSession session, String hostToken) {
        return hostToken != null && MessageDigest.isEqual(
                hostToken.getBytes(StandardCharsets.UTF_8), session.hostToken().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Closes the room so that a new game can be created. Allowed for the host (token) and for whoever knows the
     * access code, so the room can still be closed when the host lost the browser that created it.
     */
    public void close(String code, String hostToken, String accessCode) {
        GameSession session = registry.require(code);
        if (!isHostToken(session, hostToken) && !registry.isAccessCodeValid(accessCode)) {
            throw new ForbiddenException("Only the host or the holder of the access code can close the game");
        }
        registry.close(session.code());
        broadcaster.sendClosed(session.code());
    }

    public GameSnapshot snapshot(String code) {
        GameSession session = registry.require(code);
        return session.locked(() -> views.publicSnapshot(session));
    }

    public JoinResponse join(String code, String name, Team team) {
        GameSession session = registry.require(code);
        Snapshots snapshots = session.locked(() -> {
            Player player = session.addPlayer(name, team);
            session.touch();
            return new Snapshots(views.publicSnapshot(session), player);
        });
        broadcaster.sendState(session.code(), snapshots.publicView());
        Player player = snapshots.player();
        return new JoinResponse(player.id(), player.name(), player.team());
    }

    /** Who is this player id? Lets a returning browser check that it still belongs to the game. */
    public JoinResponse player(String code, String playerId) {
        GameSession session = registry.require(code);
        Player player = session.locked(() -> session.player(playerId));
        return new JoinResponse(player.id(), player.name(), player.team());
    }

    /** A player presses the stage-2 buzzer. The order is the order in which the server gets the clicks. */
    public int buzz(String code, String playerId) {
        GameSession session = registry.require(code);
        record Result(int position, GameSnapshot snapshot) {
        }
        Result result = session.locked(() -> {
            int position = session.buzz(playerId, System.nanoTime());
            session.touch();
            return new Result(position, views.publicSnapshot(session));
        });
        broadcaster.sendState(session.code(), result.snapshot());
        return result.position();
    }

    /** A player leaves, or the host kicks somebody: knowing the secret player id is enough. */
    public void leave(String code, String playerId) {
        GameSession session = registry.require(code);
        GameSnapshot snapshot = session.locked(() -> {
            if (!session.removePlayer(playerId)) {
                throw new java.util.NoSuchElementException("Player not found");
            }
            session.touch();
            return views.publicSnapshot(session);
        });
        broadcaster.sendState(session.code(), snapshot);
    }

    private record Snapshots(GameSnapshot publicView, HostSnapshot hostView, Player player) {

        Snapshots(GameSnapshot publicView, HostSnapshot hostView) {
            this(publicView, hostView, null);
        }

        Snapshots(GameSnapshot publicView, Player player) {
            this(publicView, null, player);
        }
    }
}
