package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.Ui.*;

import static org.bukkit.Material.*;

import moe.vespera.augmentbrawl.core.*;

import net.kyori.adventure.text.Component;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.logging.Level;

/** Clicks bind to a specific window and draft, never to an item name. */
final class Menus implements Listener {
    private final AugmentBrawl app;

    Menus(AugmentBrawl app) {
        this.app = app;
    }

    private enum Page {
        LOBBY,
        TEAMS,
        PICKS,
        SETTINGS,
        PRESETS,
        PLAYERS,
        CARDS
    }

    @FunctionalInterface
    interface Action {
        void run(ClickType click) throws Exception;
    }

    private final class Screen implements InventoryHolder {
        final Page page;
        final UUID owner;
        final Game game;
        final int epoch;
        final Inventory inv;
        final Map<Integer, Action> actions = new HashMap<>();
        final Map<Augment, Integer> owned = new EnumMap<>(Augment.class);
        final Map<Augment, List<Component>> details = new EnumMap<>(Augment.class);
        boolean locked;

        Screen(Player p, int size, String name, Page page) {
            this.page = page;
            owner = p.getUniqueId();
            game = app.game;
            epoch = game == null ? -1 : game.epoch();
            inv = Bukkit.createInventory(this, size, title(name, 0x283750));
            var divider = icon(GRAY_STAINED_GLASS_PANE, " ", GREY);
            for (int i = 0; i < 9; i++) {
                inv.setItem(i, divider);
                inv.setItem(size - 1 - i, divider);
            }
        }

        public Inventory getInventory() {
            return inv;
        }

        void put(int slot, ItemStack item, Action action) {
            inv.setItem(slot, item);
            if (action != null) actions.put(slot, action);
        }

        void show(Player p) {
            p.openInventory(inv);
        }
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player p)) return;
        if (!(event.getView().getTopInventory().getHolder() instanceof Screen s)) {
            if (app.member(p)) event.setCancelled(true);
            return;
        }
        event.setCancelled(true);
        if (s.locked || !s.owner.equals(p.getUniqueId())) return;
        var click = event.getClick();
        if (!click.isLeftClick() && !click.isRightClick()) return;
        Action action = s.actions.get(event.getRawSlot());
        if (action == null) return;
        s.locked = true;
        Bukkit.getScheduler()
                .runTask(
                        app,
                        () -> {
                            try {
                                if (!p.isOnline() || top(p) != s) return;
                                if (app.game != s.game
                                        || s.game != null && s.epoch != s.game.epoch()) {
                                    p.closeInventory();
                                    return;
                                }
                                if (!p.hasPermission("brawl.play")
                                        && !p.hasPermission("brawl.host")) return;
                                if ((s.page == Page.SETTINGS
                                                || s.page == Page.PRESETS
                                                || s.page == Page.PLAYERS)
                                        && !p.hasPermission("brawl.host")) return;
                                action.run(click);
                            } catch (IllegalArgumentException | IllegalStateException e) {
                                warn(p, e.getMessage());
                            } catch (Exception e) {
                                app.getLogger().log(Level.WARNING, "메뉴 실행 실패", e);
                                warn(p, "처리할 수 없습니다. 서버 로그를 확인하세요.");
                            } finally {
                                s.locked = false;
                            }
                        });
    }

    @EventHandler
    public void drag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Screen
                || e.getWhoClicked() instanceof Player p && app.member(p)) e.setCancelled(true);
    }

    private InventoryHolder top(Player p) {
        var inv = p.getOpenInventory().getTopInventory();
        return inv == null ? null : inv.getHolder();
    }

    void closeAll() {
        for (Player p : Bukkit.getOnlinePlayers()) if (top(p) instanceof Screen) p.closeInventory();
    }

    private void effectsButton(Screen s, Player p, int slot, Runnable refresh) {
        int volume = Feedback.volume(p);
        s.put(
                slot,
                icon(
                        NOTE_BLOCK,
                        "내 연출 설정",
                        Ui.LILAC,
                        "좌클릭  ·  입자 " + (Feedback.reduced(p) ? "간소화" : "기본"),
                        "우클릭  ·  효과음 " + (volume == 0 ? "음소거" : volume + "%"),
                        "/ab sound 0~100 으로 세밀하게 조절합니다."),
                click -> {
                    if (click.isLeftClick()) Feedback.toggle(p);
                    else Feedback.volume(p, volume > 50 ? 50 : volume > 0 ? 0 : 100);
                    refresh.run();
                });
    }

    void home(Player p) {
        if (app.member(p)) {
            Draft d = app.game.draft(p.getUniqueId());
            if (d != null && !d.done()) {
                pick(p);
                return;
            }
            cards(p, true, 0);
            return;
        }
        var s = new Screen(p, 45, "◆  증강 난투전", Page.LOBBY);
        Rules r = app.rules();
        var lobby = app.lobby;
        effectsButton(s, p, 40, () -> home(p));
        boolean waiting = app.game == null, joined = lobby.joined(p);
        s.put(
                4,
                icon(
                        NETHER_STAR,
                        waiting
                                ? "대기 중  ·  " + lobby.count() + " / " + r.get(Option.MAX_PLAYERS)
                                : "경기 진행 중",
                        MINT,
                        r.show(Option.TEAMS)
                                + "  ·  "
                                + r.get(Option.ROUNDS)
                                + "라운드  ·  "
                                + r.show(Option.ROUND_SECONDS),
                        "실버 "
                                + r.show(Option.SILVER)
                                + "   골드 "
                                + r.show(Option.GOLD)
                                + "   프리즘 "
                                + r.show(Option.PRISM)),
                null);
        if (waiting) {
            s.put(
                    11,
                    icon(
                            joined ? RED_BED : LIME_BED,
                            joined ? "참가 취소" : "경기 참가",
                            joined ? RED : MINT,
                            "경기 시작 전까지 기존 장비를 사용합니다."),
                    c -> {
                        if (joined) app.leave(p);
                        else app.join(p);
                        home(p);
                    });
            s.put(
                    13,
                    icon(
                            CYAN_BANNER,
                            "팀 선택",
                            BLUE,
                            r.show(Option.TEAMS) + "  ·  " + r.show(Option.TEAM_MODE),
                            lobby.team(p) == 0 ? "소속 팀 없음" : lobby.team(p) + "팀 참가 중"),
                    c -> teams(p, p, false));
        }
        var counts = new StringJoiner("  ·  ");
        for (var grade : Augment.Grade.values())
            counts.add(
                    grade.label
                            + " "
                            + Arrays.stream(Augment.values())
                                    .filter(a -> a.grade == grade)
                                    .count());
        s.put(15, icon(BOOK, "증강 도감", GOLD, counts.toString()), c -> cards(p, false, 0));
        s.put(
                38,
                icon(
                        PAINTING,
                        "아이콘  ·  " + (app.icons(p) ? "전용" : "기본"),
                        GREY,
                        app.iconPack.enabled() ? "서버 리소스팩을 받으면 자동으로 적용됩니다." : "전용 리소스팩 적용 후 켜세요."),
                c -> {
                    app.toggleIcons(p);
                    home(p);
                });
        s.put(
                42,
                icon(
                        WRITABLE_BOOK,
                        "플레이 방법",
                        WHITE,
                        "검과 활로 공격하고 눈덩이로 연계합니다.",
                        "F와 Shift+F로 액티브를 발동합니다.",
                        "클릭해서 명령어 보기"),
                c -> {
                    p.closeInventory();
                    p.performCommand("ab help");
                });
        if (waiting && p.hasPermission("brawl.host")) {
            s.put(28, icon(COMPARATOR, "경기 설정", Ui.LILAC, "규칙, 등장 확률, 프리셋"), c -> settings(p));
            s.put(30, icon(PLAYER_HEAD, "참가자와 팀 배정", BLUE, "팀 지정 및 무작위 배정"), c -> players(p));
            s.put(
                    32,
                    icon(EMERALD_BLOCK, "경기 시작", MINT, "참가자와 설정을 확인합니다."),
                    c -> {
                        Commands.host(p);
                        p.closeInventory();
                        app.start(p, false);
                    });
            if (p.hasPermission("brawl.admin"))
                s.put(
                        34,
                        icon(
                                ARMOR_STAND,
                                "실험 경기",
                                GOLD,
                                "혼자일 때 연습 상대가 등장합니다.",
                                "경기 통계에 포함하지 않습니다."),
                        c -> {
                            Commands.admin(p);
                            p.closeInventory();
                            app.start(p, true);
                        });
        }
        s.show(p);
    }

    void teams(Player p, Player target, boolean assign) {
        app.lobbyOnly();
        if (assign) Commands.host(p);
        int n = app.rules().get(Option.TEAMS);
        if (n == 0) throw new IllegalArgumentException("개인전입니다. 경기 설정에서 팀 수를 변경할 수 있습니다.");
        if (!app.lobby.joined(target)) throw new IllegalArgumentException("먼저 경기에 참가하세요.");
        var s = new Screen(p, 36, "팀 선택  ·  " + target.getName(), Page.TEAMS);
        for (int i = 1; i <= n; i++) {
            int id = i;
            String names =
                    String.join(
                            ", ",
                            app.lobby.people().stream()
                                    .filter(q -> app.lobby.team(q) == id)
                                    .map(Player::getName)
                                    .toList());
            s.put(
                    i + 8,
                    icon(
                            FLAGS[i - 1],
                            i + "팀   " + app.lobby.size(i) + "명",
                            team(i).value(),
                            names.isEmpty() ? "빈 팀" : names),
                    c -> {
                        if (assign) Commands.host(p);
                        app.lobby.team(target, id, assign);
                        if (assign) players(p);
                        else home(p);
                    });
        }
        s.put(
                31,
                icon(ARROW, "뒤로", WHITE),
                c -> {
                    if (assign) players(p);
                    else home(p);
                });
        s.show(p);
    }

    void players(Player p) {
        Commands.host(p);
        app.lobbyOnly();
        var s = new Screen(p, 36, "참가자  ·  팀 직접 지정", Page.PLAYERS);
        int i = 9;
        for (Player q : app.lobby.people()) {
            int n = app.lobby.team(q);
            s.put(
                    i++,
                    icon(
                            n == 0 ? PLAYER_HEAD : FLAGS[n - 1],
                            q.getName(),
                            WHITE,
                            n == 0 ? "미배정" : n + "팀",
                            "클릭하여 팀 지정"),
                    c -> teams(p, q, true));
        }
        s.put(30, icon(ARROW, "뒤로", WHITE), c -> home(p));
        s.put(
                32,
                icon(ENDER_EYE, "균등하게 섞고 고정", GOLD, "배정 방식이 호스트 지정으로 바뀝니다."),
                c -> {
                    app.lobby.shuffle();
                    players(p);
                });
        s.show(p);
    }

    void settings(Player p) {
        Commands.host(p);
        app.lobbyOnly();
        var s = new Screen(p, 54, "호스트  ·  경기 설정", Page.SETTINGS);
        Rules rules = app.rules();
        int total = rules.get(Option.SILVER) + rules.get(Option.GOLD) + rules.get(Option.PRISM);
        s.put(
                4,
                icon(
                        NETHER_STAR,
                        "등급 확률 합계  " + total + "%",
                        total == 100 ? MINT : RED,
                        "100%일 때 시작할 수 있습니다."),
                null);
        for (Option o : Option.values()) {
            Material mat =
                    switch (o) {
                        case SILVER -> IRON_INGOT;
                        case GOLD -> GOLD_INGOT;
                        case PRISM -> AMETHYST_SHARD;
                        case TEAMS, TEAM_MODE, UNBALANCED, TEAM_SIZE, MAX_PLAYERS -> CYAN_BANNER;
                        case ROUNDS,
                                ROUND_SECONDS,
                                COUNTDOWN,
                                PICK_SECONDS,
                                SHRINK,
                                RESPAWN,
                                PROTECTION ->
                                CLOCK;
                        case SWORD, ARROW, ARMOR, HEALTH, IMMUNITY, HIT_TICKS, KIT, WEAKEN_FIRST ->
                                IRON_SWORD;
                        case CAP, FIRST_PICKS, NEXT_PICKS, INACTIVE -> BOOK;
                        default -> REPEATER;
                    };
            int value = rules.get(o);
            s.put(
                    9 + o.ordinal(),
                    icon(
                            mat,
                            o.label + "  ·  " + rules.show(o),
                            value == o.initial ? WHITE : MINT,
                            "좌클릭 증가   우클릭 감소",
                            "Shift+클릭으로 기본값  " + o.display(o.initial),
                            "/ab set " + o.key() + " " + value),
                    c -> {
                        app.settings.set(
                                o,
                                c.isShiftClick()
                                        ? o.initial
                                        : o.next(value, c.isRightClick() ? -1 : 1));
                        app.lobby.reconcile();
                        settings(p);
                    });
        }
        s.put(47, icon(ARROW, "대기실", WHITE), c -> home(p));
        s.put(
                49,
                icon(ENDER_CHEST, "프리셋 불러오기", GOLD, "/ab save 이름 으로 현재 설정 저장"),
                c -> presets(p, 0));
        s.put(
                51,
                icon(EMERALD, "균형형 35 / 45 / 20", MINT),
                c -> {
                    app.settings.odds(35, 45, 20);
                    settings(p);
                });
        s.show(p);
    }

    private void presets(Player p, int page) {
        Commands.host(p);
        app.lobbyOnly();
        var s = new Screen(p, 54, "프리셋  ·  " + (page + 1), Page.PRESETS);
        var entries = app.settings.presets();
        for (int i = page * 36; i < Math.min(entries.size(), (page + 1) * 36); i++) {
            String key = entries.get(i);
            String name =
                    switch (key) {
                        case "default" -> "서버 기본값";
                        case "fast" -> "빠른 경기 · 3라운드";
                        case "growth" -> "성장형 · 10라운드";
                        case "prism" -> "프리즘 100%";
                        default -> key;
                    };
            s.put(
                    9 + i % 36,
                    icon(CHEST, name, GOLD, "클릭하여 설정 전체 불러오기"),
                    c -> {
                        app.settings.load(key);
                        app.lobby.reconcile();
                        settings(p);
                    });
        }
        if (page > 0) s.put(46, icon(ARROW, "이전", WHITE), c -> presets(p, page - 1));
        if (entries.size() > (page + 1) * 36)
            s.put(52, icon(ARROW, "다음", WHITE), c -> presets(p, page + 1));
        s.put(49, icon(COMPARATOR, "설정", MINT), c -> settings(p));
        s.show(p);
    }

    void ensurePick(Player p) {
        if (!(top(p) instanceof Screen s) || s.page != Page.PICKS || s.epoch != app.game.epoch())
            pick(p);
    }

    void pick(Player p) {
        var g = app.game;
        var d = g.draft(p.getUniqueId());
        if (d == null || d.done()) return;
        var s =
                new Screen(
                        p,
                        36,
                        "◆ "
                                + d.grade.label
                                + "  ·  "
                                + g.slot()
                                + " / "
                                + g.rules().picks(g.round()),
                        Page.PICKS);
        s.put(4, icon(NETHER_STAR, "하나를 선택하세요", d.grade.rgb, "각 칸 아래 버튼으로 한 번씩 다시 뽑습니다."), null);
        for (int i = 0; i < 3; i++) {
            int slot = i;
            var a = d.card(i);
            if (a == null) continue;
            s.put(
                    10 + 3 * i,
                    card(
                            a,
                            g.tuning(),
                            g.rules(),
                            app.icons(p),
                            "클릭하여 선택",
                            Readout.preview(g.player(p.getUniqueId()), a).stream()
                                    .map(line -> txt(line, MINT))
                                    .toList()),
                    c -> {
                        if (d.pick(slot)) {
                            p.closeInventory();
                            app.arena.acquired(p, a);
                            p.sendMessage(
                                    txt("＋  " + a.title + "  ·  " + a.grade.label, a.grade.rgb));
                        }
                    });
            boolean allowed = d.canRoll(i);
            s.put(
                    19 + 3 * i,
                    icon(
                            allowed ? LIME_DYE : GRAY_DYE,
                            allowed ? "다시 뽑기  1 / 1" : "다시 뽑기 불가",
                            allowed ? MINT : GREY),
                    c -> {
                        if (d.roll(slot)) {
                            Feedback.play(p, "ui.button.click", .45f, 1.3f);
                            pick(p);
                        }
                    });
        }
        s.put(
                31,
                icon(
                        CLOCK,
                        "시간이 끝나면 " + g.rules().show(Option.INACTIVE),
                        GREY,
                        "현재 보유 " + g.player(p.getUniqueId()).loadout.size() + "개"),
                null);
        s.show(p);
    }

    void refreshOwned(Player p, Fighter f, List<Cooldown> timers) {
        if (!(top(p) instanceof Screen s)
                || s.page != Page.CARDS
                || s.owned.isEmpty()
                || s.locked
                || !s.owner.equals(p.getUniqueId())
                || s.game != app.game
                || s.epoch != app.game.epoch()) return;
        for (var a : s.owned.keySet()) ownedCard(s, p, f, a, timers);
    }

    private void ownedCard(Screen s, Player p, Fighter f, Augment a, List<Cooldown> timers) {
        var details = CooldownHud.details(a, timers);
        if ((a == Augment.G05 || a == Augment.P05 || a == Augment.P24)
                && f.has(Augment.G05)
                && f.has(Augment.P05)
                && f.reachSpeedFactor() < 1) {
            details.add(
                    txt(
                            "사거리 증강 합계  ·  검 공속 −"
                                    + decimal(100 * (1 - f.reachSpeedFactor()))
                                    + "%",
                            RED));
        }
        if (details.equals(s.details.get(a))) return;
        s.details.put(a, details);
        String hint = a.active() ? (f.loadout.slot(0) == a ? "F" : "Shift+F") : "";
        s.put(
                s.owned.get(a),
                card(a, app.tuning(), app.rules(), app.icons(p), hint, details),
                null);
    }

    private static String decimal(double value) {
        return BigDecimal.valueOf(value)
                .setScale(4, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString();
    }

    void cards(Player p, boolean own, int page) {
        if (own && !app.member(p)) own = false;
        boolean personal = own;
        Fighter f = personal ? app.game.player(p.getUniqueId()) : null;
        List<Augment> cards = personal ? f.loadout.list() : List.of(Augment.values());
        int first = page * 30;
        var s =
                new Screen(
                        p,
                        54,
                        (personal ? "내 증강" : "증강 도감")
                                + "  ·  "
                                + (page + 1)
                                + " / "
                                + Math.max(1, (cards.size() + 29) / 30),
                        Page.CARDS);
        if (personal) effectsButton(s, p, 47, () -> cards(p, true, page));
        if (f != null)
            s.put(
                    4,
                    icon(
                            BOOK,
                            "현재 능력치",
                            GOLD,
                            "체력 " + number(f.maxHealth()) + "  검 " + f.sword() + "  활 " + f.arrow(),
                            "치명타 "
                                    + Math.round(f.crit() * 100)
                                    + "%  배율 "
                                    + Math.round(f.critFactor() * 100)
                                    + "%",
                            "사거리 " + f.reach() + "  추가 점프 " + f.maxJumps() + "회",
                            (f.has(Augment.P24) ? "같은 적 연속 적중 " : "검 완전 충전 ")
                                    + decimal(f.swordSpeed())
                                    + "회/초",
                            "광맥 " + f.growth() + "  나이테 " + f.trees()),
                    null);
        List<Cooldown> timers = f == null ? List.of() : app.hud.timers(f);
        for (int i = first; i < Math.min(first + 30, cards.size()); i++) {
            Augment a = cards.get(i);
            int slot = 9 + i - first;
            if (personal) {
                s.owned.put(a, slot);
                ownedCard(s, p, f, a, timers);
            } else s.put(slot, card(a, app.tuning(), app.rules(), app.icons(p), ""), null);
        }
        if (page > 0) s.put(46, icon(ARROW, "이전", WHITE), c -> cards(p, personal, page - 1));
        if (cards.size() > first + 30)
            s.put(52, icon(ARROW, "다음", WHITE), c -> cards(p, personal, page + 1));
        s.put(
                49,
                icon(BOOK, app.member(p) ? personal ? "증강 도감" : "내 증강" : "대기실", MINT),
                c -> {
                    if (app.member(p)) cards(p, !personal, 0);
                    else home(p);
                });
        s.show(p);
    }
}
