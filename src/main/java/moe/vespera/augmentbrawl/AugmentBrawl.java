package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.Ui.*;
import static moe.vespera.augmentbrawl.core.Option.*;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.*;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.*;
import java.util.logging.Level;

/** The Paper main thread owns the lobby, the current match, input and UI. */
public class AugmentBrawl extends JavaPlugin {
    Settings settings;
    Lobby lobby;
    ArenaWorld worlds;
    Menus menus;
    PlayerState journal;
    private Reports reports;
    private NamespacedKey icons;
    final IconPack iconPack = new IconPack();
    Game game;
    PaperArena arena;
    Hud hud;
    private int epoch;
    private final Set<UUID> captured = new LinkedHashSet<>();
    private final Map<UUID, Integer> lastJump = new HashMap<>();
    private boolean ending;

    @Override
    public void onEnable() {
        var root = getDataFolder().toPath();
        icons = new NamespacedKey(this, "icons");
        journal = new PlayerState(new NamespacedKey(this, "state-v1"), getLogger());
        for (Player p : Bukkit.getOnlinePlayers()) journal.restore(p);
        settings = new Settings(root);
        try {
            settings.reload();
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "설정 오류로 증강 난투전을 시작할 수 없습니다.", ex);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        try {
            iconPack.start(this);
        } catch (IOException ex) {
            getLogger().log(Level.WARNING, "아이콘 팩 서비스를 시작할 수 없어 기본 아이콘을 사용합니다.", ex);
        }
        lobby = new Lobby(settings);
        worlds = new ArenaWorld(root);
        reports = new Reports(root.resolve("results"), getLogger());
        menus = new Menus(this);
        var commands = new Commands(this);
        PluginCommand ab = Objects.requireNonNull(getCommand("ab"));
        ab.setExecutor(commands);
        ab.setTabCompleter(commands);
        getServer().getPluginManager().registerEvents(menus, this);
        getServer().getPluginManager().registerEvents(new Inputs(this), this);
        getServer().getScheduler().runTaskTimer(this, this::tick, 1, 1);
        getLogger().info("증강 난투전 준비 완료 · " + Augment.values().length + "종 · /ab");
    }

    @Override
    public void onDisable() {
        if (game != null || !captured.isEmpty()) stop();
        if (menus != null) menus.closeAll();
        iconPack.close();
        if (reports != null) reports.close();
    }

    Rules rules() {
        return game == null ? settings.rules() : game.rules();
    }

    Tuning tuning() {
        return game == null ? settings.tuning() : game.tuning();
    }

    boolean icons(Player p) {
        Byte manual = p.getPersistentDataContainer().get(icons, PersistentDataType.BYTE);
        if (iconPack.enabled())
            return iconPack.applied(p.getUniqueId()) && (manual == null || manual == 1);
        return manual != null && manual == 1;
    }

    void toggleIcons(Player p) {
        if (iconPack.enabled() && !iconPack.applied(p.getUniqueId())) {
            tell(p, "서버 리소스팩을 허용하고 다시 접속하세요. 현재 기본 아이콘이 표시됩니다.");
            return;
        }
        p.getPersistentDataContainer()
                .set(icons, PersistentDataType.BYTE, (byte) (icons(p) ? 0 : 1));
        tell(p, icons(p) ? "전용 아이콘을 켰습니다. 팩을 적용하지 않았다면 /ab icons 로 되돌리세요." : "기본 아이콘을 사용합니다.");
    }

    boolean member(Player p) {
        return captured.contains(p.getUniqueId());
    }

    Fighter live(Player p) {
        if (game == null || !game.fighting() || !member(p) || ending) return null;
        Fighter f = game.player(p.getUniqueId());
        return f != null && f.alive() ? f : null;
    }

    void lobbyOnly() {
        if (game != null || ending) throw new IllegalStateException("경기가 끝난 뒤 대기실에서 변경할 수 있습니다.");
    }

    void join(Player p) {
        lobbyOnly();
        if (journal.saved(p)) throw new IllegalStateException("먼저 /ab restore 로 이전 상태를 복구하세요.");
        lobby.join(p);
        tell(p, "참가 완료  ·  " + lobby.count() + " / " + rules().get(MAX_PLAYERS) + "명");
    }

    void leave(Player p) {
        lobby.remove(p);
        if (!member(p)) return;
        if (game != null) game.leave(p.getUniqueId());
        release(p);
    }

    private void release(Player p) {
        captured.remove(p.getUniqueId());
        lastJump.remove(p.getUniqueId());
        try {
            if (hud != null) hud.detach(p);
        } catch (RuntimeException e) {
            getLogger().log(Level.WARNING, "화면 정리 오류", e);
        }
        journal.restore(p);
    }

    void start(Player host, boolean practice) throws IOException {
        lobbyOnly();
        Rules r = settings.rules().copy();
        long seed = new Random().nextLong();
        List<Game.Seat> seats;
        UUID dummy = null;
        if (practice && lobby.count() <= 1) {
            if (host == null) throw new IllegalArgumentException("혼자 연습할 때는 게임 안에서 시작하세요.");
            if (lobby.count() > 0 && !lobby.joined(host))
                throw new IllegalArgumentException("다른 참가자가 대기 중입니다.");
            dummy = UUID.randomUUID();
            r.set(Option.TEAMS, 0)
                    .set(ROUNDS, 1)
                    .set(ROUND_SECONDS, 600)
                    .set(FIRST_PICKS, 1)
                    .set(COUNTDOWN, 1);
            seats =
                    List.of(
                            new Game.Seat(host.getUniqueId(), host.getName(), 1),
                            new Game.Seat(dummy, "연습 상대", 2));
        } else seats = lobby.seats(r, seed);
        r.check(settings.tuning());
        begin(worlds.prepare(), r, seats, seed, practice, dummy);
    }

    void begin(
            World world, Rules r, List<Game.Seat> seats, long seed, boolean practice, UUID dummy) {
        lobbyOnly();
        var port = new PaperArena(this, world, dummy);
        var next = new Game(r, settings.tuning(), seats, port, seed, practice);
        port.bind(next);
        arena = port;
        game = next;
        try {
            hud = new Hud(this, game, arena);
            for (Game.Seat seat : seats) {
                if (seat.id().equals(dummy)) continue;
                Player p = Bukkit.getPlayer(seat.id());
                if (p == null) throw new IllegalStateException("참가자의 연결이 끊어졌습니다.");
                journal.save(p);
                captured.add(seat.id());
            }
            arena.each(
                    p -> {
                        journal.prepare(p);
                        arena.spectate(p);
                        hud.attach(p);
                    });
            epoch = -1;
            transition();
            lobby.clear();
        } catch (RuntimeException first) {
            stop();
            throw first;
        }
    }

    void stop() {
        if (ending) return;
        ending = true;
        try {
            try {
                if (game != null) game.close();
            } catch (RuntimeException ex) {
                getLogger().log(Level.SEVERE, "경기 종료 중 전장 정리 오류", ex);
            }
            for (UUID id : List.copyOf(captured)) {
                Player p = Bukkit.getPlayer(id);
                if (p != null) release(p);
            }
        } finally {
            captured.clear();
            lastJump.clear();
            game = null;
            arena = null;
            hud = null;
            ending = false;
        }
    }

    private void tick() {
        if (game == null || ending) return;
        try {
            if (game.fighting())
                arena.each(
                        p -> {
                            Fighter f = live(p);
                            if (f != null) {
                                Kit.pose(p, f, p.getCurrentInput());
                                Inputs.heldBow(p, f, game.battle().flights());
                            }
                        });
            game.tick();
            if (game.phase() == Game.Phase.CLOSED) {
                stop();
                return;
            }
            if (game.epoch() != epoch) transition();
            arena.tick();
            hud.countDown();
            if (game.fighting())
                arena.each(
                        p -> {
                            Fighter f = live(p);
                            if (f != null) {
                                Kit.sync(p, f, game.now());
                                if ((f.has(Augment.S03) || f.has(Augment.G02) || f.has(Augment.G13))
                                        && f.chargeCompleted(p.getCooledAttackStrength(.5f))
                                        && (f.has(Augment.S03) || f.has(Augment.G02)))
                                    arena.signal(f, Augment.S03, f.pos());
                            }
                        });
            if (game.now() % 5 == 0) hud.update();
            else if (game.fighting()) hud.actionBars();
            if (game.now() % 10 == 0 && game.phase() == Game.Phase.PICK)
                arena.each(menus::ensurePick);
        } catch (RuntimeException ex) {
            getLogger().log(Level.SEVERE, "경기 진행 오류로 참가자를 복원합니다.", ex);
            try {
                arena.message("경기 오류로 종료합니다. 참가 전 상태를 복원합니다.");
            } finally {
                stop();
            }
        }
    }

    private void transition() {
        epoch = game.epoch();
        lastJump.clear();
        switch (game.phase()) {
            case PICK -> arena.each(menus::pick);
            case ROUND_END -> arena.each(arena::spectate);
            case RESULT -> {
                arena.each(arena::spectate);
                reports.record(game, arena.trace());
            }
            case FIGHT, OVERTIME ->
                    arena.each(
                            p -> {
                                if (!game.player(p.getUniqueId()).playing()) arena.spectate(p);
                                else if (game.practice())
                                    tell(p, "실험 경기  ·  /ab give S30 으로 증강 지급  ·  /ab stop 으로 종료");
                            });
            default -> {}
        }
        hud.transition();
    }

    boolean edgeJump(Player p) {
        int now = game.now();
        Integer prev = lastJump.put(p.getUniqueId(), now);
        return prev == null || prev < now - 1;
    }
}
