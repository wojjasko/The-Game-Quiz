package com.gamequiz.web;

import com.gamequiz.domain.common.Team;
import com.gamequiz.service.CoverImages;
import com.gamequiz.service.GameCommands;
import com.gamequiz.web.dto.GameDtos.BlockRequest;
import com.gamequiz.web.dto.GameDtos.BuzzRequest;
import com.gamequiz.web.dto.GameDtos.BuzzResponse;
import com.gamequiz.web.dto.GameDtos.LevelRequest;
import com.gamequiz.web.dto.GameDtos.HostSnapshot;
import com.gamequiz.web.dto.GameDtos.OutcomeRequest;
import com.gamequiz.web.dto.GameDtos.QuestionNumberRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Host commands of stage 2 ("which game is this?"). */
@RestController
@RequestMapping("/api/games/{code}/stage2")
public class Stage2Controller {

    private static final String TOKEN = GameController.HOST_TOKEN;

    private final GameCommands commands;
    private final CoverImages covers;

    public Stage2Controller(GameCommands commands, CoverImages covers) {
        this.commands = commands;
        this.covers = covers;
    }

    @PutMapping("/question")
    public HostSnapshot selectQuestion(@PathVariable String code, @RequestHeader(TOKEN) String token,
                                       @RequestBody QuestionNumberRequest request) {
        return commands.host(code, token,
                s -> s.stage2().selectQuestion(Args.required(request.number(), "number")));
    }

    @PutMapping("/questions/{number}/outcome")
    public HostSnapshot setOutcome(@PathVariable String code, @PathVariable int number,
                                   @RequestHeader(TOKEN) String token, @RequestBody OutcomeRequest request) {
        return commands.host(code, token,
                s -> s.stage2().setOutcome(number, Args.required(request.outcome(), "outcome")));
    }

    /** Draws another question for one slot (lobby only). */
    @PostMapping("/questions/{number}/reroll")
    public HostSnapshot rerollQuestion(@PathVariable String code, @PathVariable int number,
                                       @RequestHeader(TOKEN) String token) {
        return commands.host(code, token, s -> s.rerollStage2Question(number));
    }

    /** Sets the unblur level (0..4) of the selected question; 4 reveals the cover and the game name. */
    @PutMapping("/level")
    public HostSnapshot setLevel(@PathVariable String code, @RequestHeader(TOKEN) String token,
                                 @RequestBody LevelRequest request) {
        int level = Args.required(request.level(), "level");
        return commands.host(code, token, s -> s.stage2().setLevel(s.stage2().selectedQuestion(), level));
    }

    /** Public: the cover of the selected question, blurred server-side for the current level. */
    @GetMapping("/cover")
    public ResponseEntity<byte[]> cover(@PathVariable String code, @RequestParam(required = false) String v) {
        CoverImages.Cover cover = covers.current(code);
        if (cover == null) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok()
                .contentType(cover.type())
                .cacheControl(CacheControl.noStore())
                .body(cover.bytes());
    }

    /** Public: a player reports to answer. Returns his place in the queue. */
    @PostMapping("/buzz")
    public BuzzResponse buzz(@PathVariable String code, @RequestBody BuzzRequest request) {
        return new BuzzResponse(commands.buzz(code, Args.required(request.playerId(), "playerId")));
    }

    /** Blocks (or unblocks) a team for the selected question, e.g. after its wrong answer. */
    @PutMapping("/buzzer/block")
    public HostSnapshot blockTeam(@PathVariable String code, @RequestHeader(TOKEN) String token,
                                  @RequestBody BlockRequest request) {
        Team team = Args.required(request.team(), "team");
        boolean blocked = Args.required(request.blocked(), "blocked");
        return commands.host(code, token, s -> s.stage2().setTeamBlocked(team, blocked));
    }

    /** Empties the buzzer list of the selected question (and unblocks the teams). */
    @PostMapping("/buzzer/clear")
    public HostSnapshot clearBuzzer(@PathVariable String code, @RequestHeader(TOKEN) String token) {
        return commands.host(code, token, s -> s.stage2().clearBuzzer());
    }
}
