package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.Ui.*;
import static moe.vespera.augmentbrawl.core.Option.*;

import moe.vespera.augmentbrawl.core.*;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.title.Title;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

final class Hud {
    private final AugmentBrawl app;
    private final CooldownHud cooldowns = new CooldownHud();
    private final BossBar clock =
            BossBar.bossBar(Component.empty(), 1, BossBar.Color.GREEN, BossBar.Overlay.PROGRESS);
    private final Game game;
    private final PaperArena arena;
    private final Scoreboard board;
    private final Objective ranking;
    private int duration = 1;

    Hud(AugmentBrawl app, Game game, PaperArena arena) {
        this.app = app;
        this.game = game;
        this.arena = arena;
        board = Bukkit.getScoreboardManager().getNewScoreboard();
        ranking = board.registerNewObjective("brawl", Criteria.DUMMY, title("◆ 증강 난투전", MINT));
        ranking.setDisplaySlot(DisplaySlot.SIDEBAR);
        for (Fighter f : game.players()) {
            String name = "brawl" + f.team();
            Team t = board.getTeam(name);
            if (t == null) {
                t = board.registerNewTeam(name);
                t.color(team(f.team()));
                t.setAllowFriendlyFire(false);
                t.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
                if (game.rules().get(Option.TEAMS) > 0)
                    t.prefix(txt(f.team() + "팀  ", team(f.team()).value()));
            }
            t.addEntry(f.name());
        }
    }

    void attach(Player p) {
        p.setScoreboard(board);
        p.showBossBar(clock);
    }

    void detach(Player p) {
        lastLine.remove(p.getUniqueId());
        cooldowns.clear(p);
        p.hideBossBar(clock);
        hideFeedback(p);
        p.sendActionBar(Component.empty());
        p.clearTitle();
    }

    void transition() {
        duration = Math.max(1, game.remaining());
        String phase =
                switch (game.phase()) {
                    case COUNTDOWN -> game.practice() ? "연습 경기" : "경기 준비";
                    case PICK ->
                            game.grade().label
                                    + " 선택  "
                                    + game.slot()
                                    + " / "
                                    + game.rules().picks(game.round());
                    case FIGHT -> "라운드  " + game.round() + " / " + game.rules().get(ROUNDS);
                    case ROUND_END -> game.round() + "라운드 종료";
                    case OVERTIME -> "연장전  ·  마지막 생존";
                    case RESULT -> "경기 종료";
                    default -> "";
                };
        arena.each(
                p -> {
                    String info =
                            switch (game.phase()) {
                                case COUNTDOWN -> "증강을 선택해 나만의 조합을 만드세요";
                                case PICK -> "각 칸의 증강을 한 번씩 바꿀 수 있습니다";
                                case FIGHT ->
                                        "처치 +"
                                                + game.rules().get(KILL)
                                                + "   도움 +"
                                                + game.rules().get(ASSIST);
                                case ROUND_END -> "성장과 점수는 유지됩니다";
                                case OVERTIME ->
                                        game.player(p.getUniqueId()).playing()
                                                ? "경계 안에서 살아남으세요"
                                                : "관전 중";
                                case RESULT -> winners();
                                default -> "";
                            };
                    if (game.phase() == Game.Phase.PICK)
                        p.sendMessage(txt("◆  " + phase + "    " + info, game.grade().rgb));
                    else
                        p.showTitle(
                                Title.title(
                                        title(phase, MINT),
                                        txt(info, WHITE),
                                        Title.Times.times(
                                                Duration.ofMillis(120),
                                                Duration.ofMillis(1450),
                                                Duration.ofMillis(320))));
                    Feedback.phase(p, game);
                });
        if (game.phase() == Game.Phase.RESULT) {
            arena.message(winners());
            game.scores().entrySet().stream()
                    .sorted(Map.Entry.<Integer, Integer>comparingByValue().reversed())
                    .forEach(
                            e ->
                                    arena.message(
                                            teamName(game, e.getKey())
                                                    + "  ·  "
                                                    + e.getValue()
                                                    + "점"));
            arena.each(
                    p -> {
                        var f = game.player(p.getUniqueId());
                        tell(
                                p,
                                f.kills()
                                        + "처치  "
                                        + f.assists()
                                        + "도움  "
                                        + f.deaths()
                                        + "사망   ·   가한 피해 "
                                        + number(f.dealt())
                                        + "   회복 "
                                        + number(f.healed()));
                    });
        }
        update();
    }

    String winners() {
        String names =
                game.winners().stream()
                        .sorted()
                        .map(n -> teamName(game, n))
                        .collect(Collectors.joining(", "));
        return names.isEmpty() ? "승자 없음" : names + (game.winners().size() == 1 ? " 우승" : " 공동 우승");
    }

    void countDown() {
        int remaining = game.remaining();
        if (remaining <= 0 || remaining > 60 || remaining % 20 != 0) return;
        if (game.phase() != Game.Phase.COUNTDOWN && !game.fighting()) return;
        arena.each(p -> Feedback.play(p, "block.note_block.hat", .51f, 1.7f - remaining / 60f));
    }

    void update() {
        var time = (game.remaining() + 19) / 20;
        boolean ot = game.phase() == Game.Phase.OVERTIME;
        boolean pick = game.phase() == Game.Phase.PICK;
        String prefix =
                switch (game.phase()) {
                    case FIGHT -> "R" + game.round() + " / " + game.rules().get(ROUNDS);
                    case COUNTDOWN -> "시작 대기";
                    case PICK ->
                            game.grade().label
                                    + " 증강 선택 "
                                    + game.slot()
                                    + " / "
                                    + game.rules().picks(game.round());
                    case ROUND_END -> "라운드 정산";
                    case OVERTIME -> "연장전   ·   " + number(game.battle().half() * 2) + " 블록";
                    case RESULT -> winners();
                    default -> "";
                };
        clock.name(txt(prefix + "    " + (ot && time == 0 ? "최종 경계" : time + "초"), WHITE))
                .progress(Math.clamp(game.remaining() / (float) duration, 0f, 1f))
                .color(ot ? BossBar.Color.RED : pick ? BossBar.Color.PURPLE : BossBar.Color.GREEN);
        game.scores().forEach((n, value) -> ranking.getScore(teamName(game, n)).setScore(value));
        actionBars();
    }

    private final Map<UUID, Component> lastLine = new HashMap<>();

    private final Map<UUID, BossBar> feedback = new HashMap<>();

    private void hideFeedback(Player p) {
        var bar = feedback.remove(p.getUniqueId());
        if (bar != null) p.hideBossBar(bar);
    }

    // A private contextual row leaves the shared clock, hearts and cooldown glyphs in place.
    private void combatFeedback(Player p, Fighter f) {
        if (!game.fighting() || !f.alive()) {
            hideFeedback(p);
            return;
        }
        if (game.now() % 2 != 0) return;
        String hint = f.feedback().ready(f, game.battle());
        String numbers = f.feedback().recent(game.now());
        if (hint.isEmpty() && numbers.isEmpty()) {
            hideFeedback(p);
            return;
        }
        Component line = txt(hint, f.sleeping(game.now()) ? Ui.LILAC : Ui.GOLD);
        if (!numbers.isEmpty()) {
            if (!hint.isEmpty()) line = line.append(txt("   ·   ", GREY));
            line = line.append(txt(numbers, MINT));
        }
        var bar = feedback.get(f.id());
        if (bar == null) {
            bar = BossBar.bossBar(line, 1, BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
            feedback.put(f.id(), bar);
            p.showBossBar(bar);
        } else if (!bar.name().equals(line)) bar.name(line);
    }

    void actionBars() {
        arena.each(
                p -> {
                    var f = game.player(p.getUniqueId());
                    combatFeedback(p, f);
                    var timers = timers(f);
                    var line =
                            cooldowns.render(
                                    p,
                                    line(f),
                                    timers,
                                    game.now(),
                                    app.iconPack.applied(f.id()) && app.icons(p));
                    if (game.now() % 2 == 0 && !timers.isEmpty())
                        app.menus.refreshOwned(p, f, timers);
                    if (!line.equals(lastLine.put(f.id(), line)) || game.now() % 20 == 0)
                        p.sendActionBar(line);
                });
    }

    List<Cooldown> timers(Fighter f) {
        return game.fighting() && f.alive()
                ? Cooldown.read(f, game.players(), game.now())
                : List.of();
    }

    Component line(Fighter f) {
        if (!game.fighting())
            return txt(
                    "증강 " + f.loadout.size() + "개    ·    " + f.score() + "점    ·    /ab list",
                    WHITE);
        if (!f.alive())
            return txt(
                    game.phase() == Game.Phase.OVERTIME
                            ? "관전 중"
                            : "부활까지  " + cooldown(f.respawnIn(game.now())),
                    GREY);
        String tag = f.rooted(game.now()) ? "속박  " : f.protectedFromHits(game.now()) ? "무적  " : "";
        boolean outside = !f.pos().inside(game.battle().half());
        if (outside) tag = "경계 밖  ";
        var health = arena.bars.meter(f, game.now(), 10);
        int snowIn = f.snowIn(game.now());
        String snow =
                "  ❄"
                        + f.snow()
                        + (snowIn > 0 && !f.has(Augment.S26) ? "(" + cooldown(snowIn) + ")" : "");
        Component stats =
                Component.empty()
                        .append(title(tag, outside ? RED : health.tint()))
                        .append(
                                health.gauge(
                                        "♥",
                                        f.feedback().highlighted(game.now(), f.maxHealth(), 10)))
                        .append(health.values())
                        .append(txt(snow + (f.maxJumps() > 0 ? "  ↑" + f.jumps() : ""), WHITE));
        Component complete = skills(stats, f, false);
        return CooldownHud.width(complete) <= 312 ? complete : skills(stats, f, true);
    }

    private Component skills(Component stats, Fighter f, boolean compact) {
        return stats.append(txt(skill(f, 0, game.now(), compact), Ui.GOLD))
                .append(txt(skill(f, 1, game.now(), compact), LILAC));
    }
}
