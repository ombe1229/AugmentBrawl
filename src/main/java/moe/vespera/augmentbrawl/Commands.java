package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.Ui.*;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.logging.Level;

final class Commands implements TabExecutor {
    private final AugmentBrawl app;

    Commands(AugmentBrawl app) {
        this.app = app;
    }

    private static final List<String> USER =
            List.of(
                    "join", "team", "leave", "menu", "list", "cards", "status", "icons", "fx",
                    "sound", "restore", "help");
    private static final List<String> HOST =
            List.of(
                    "settings",
                    "set",
                    "odds",
                    "assign",
                    "shuffle",
                    "save",
                    "preset",
                    "start",
                    "stop");
    private static final List<String> ADMIN = List.of("practice", "give", "reload");

    static void host(CommandSender p) {
        if (!p.hasPermission("brawl.host")) throw new IllegalArgumentException("호스트 권한이 필요합니다.");
    }

    static void admin(CommandSender p) {
        if (!p.hasPermission("brawl.admin")) throw new IllegalArgumentException("관리자 권한이 필요합니다.");
    }

    private static Player player(CommandSender s) {
        if (s instanceof Player p) return p;
        throw new IllegalArgumentException("게임 안에서 사용할 수 있습니다.");
    }

    private static Player online(String name) {
        var p = Bukkit.getPlayerExact(name);
        if (p == null) throw new IllegalArgumentException("접속 중인 플레이어를 확인하세요.");
        return p;
    }

    private static int value(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("정수를 입력하세요.");
        }
    }

    private static void require(String[] args, int count, String usage) {
        if (args.length != count) throw new IllegalArgumentException("/ab " + usage);
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String alias, String[] args) {
        try {
            String sub =
                    args.length == 0
                            ? (s instanceof Player ? "menu" : "help")
                            : args[0].toLowerCase(Locale.ROOT);
            if (HOST.contains(sub)) host(s);
            if (ADMIN.contains(sub)) admin(s);
            if (!sub.equals("leave")
                    && !sub.equals("restore")
                    && !s.hasPermission("brawl.play")
                    && !s.hasPermission("brawl.host"))
                throw new IllegalArgumentException("참가 권한이 필요합니다.");
            if (HOST.contains(sub) && !sub.equals("stop")
                    || sub.equals("reload")
                    || sub.equals("practice")) app.lobbyOnly();
            switch (sub) {
                case "join" -> app.join(player(s));
                case "menu" -> app.menus.home(player(s));
                case "team" -> {
                    Player p = player(s);
                    app.lobbyOnly();
                    if (args.length == 1) app.menus.teams(p, p, false);
                    else {
                        require(args, 2, "team <번호>");
                        app.lobby.team(p, value(args[1]), false);
                        tell(s, app.lobby.team(p) == 0 ? "팀 선택 해제" : app.lobby.team(p) + "팀 참가");
                    }
                }
                case "leave" -> {
                    app.leave(player(s));
                    tell(s, "경기에서 나왔습니다.");
                }
                case "restore" -> {
                    Player p = player(s);
                    if (app.member(p)) throw new IllegalArgumentException("먼저 /ab leave 로 나가세요.");
                    if (!app.journal.saved(p)) tell(p, "남은 복원 정보가 없습니다.");
                    else if (app.journal.restore(p)) tell(p, "참가 전 상태를 복원했습니다.");
                }
                case "list" -> app.menus.cards(player(s), true, 0);
                case "cards" -> app.menus.cards(player(s), false, 0);
                case "icons" -> app.toggleIcons(player(s));
                case "fx" -> {
                    require(args, 1, "fx");
                    Feedback.toggle(player(s));
                }
                case "sound" -> {
                    require(args, 2, "sound <0~100>");
                    Feedback.volume(player(s), value(args[1]));
                }
                case "settings" -> app.menus.settings(player(s));
                case "set" -> {
                    require(args, 3, "set <항목> <숫자>");
                    Option o;
                    try {
                        o = Option.from(args[1]);
                    } catch (IllegalArgumentException e) {
                        throw new IllegalArgumentException("알 수 없는 설정입니다. Tab 키로 목록을 보세요.");
                    }
                    app.settings.set(o, value(args[2]));
                    app.lobby.reconcile();
                    tell(s, o.label + "  ·  " + app.rules().show(o));
                }
                case "odds" -> {
                    require(args, 4, "odds <실버> <골드> <프리즘>");
                    app.settings.odds(value(args[1]), value(args[2]), value(args[3]));
                    tell(s, "실버 " + args[1] + "%  골드 " + args[2] + "%  프리즘 " + args[3] + "%");
                }
                case "assign" -> {
                    require(args, 3, "assign <참가자> <팀 번호>");
                    var p = online(args[1]);
                    app.lobby.team(p, value(args[2]), true);
                    tell(s, p.getName() + " 배정 완료  ·  " + args[2]);
                }
                case "shuffle" -> {
                    app.lobby.shuffle();
                    tell(s, "무작위로 팀을 배정했습니다.");
                }
                case "save" -> {
                    require(args, 2, "save <이름>");
                    app.settings.save(args[1]);
                    tell(s, "프리셋 저장 완료  ·  " + args[1]);
                }
                case "preset" -> {
                    require(args, 2, "preset <이름>");
                    app.settings.load(args[1]);
                    app.lobby.reconcile();
                    tell(s, "프리셋 적용  ·  " + args[1]);
                }
                case "start", "practice" ->
                        app.start(s instanceof Player p ? p : null, sub.equals("practice"));
                case "stop" -> {
                    if (app.game == null) throw new IllegalArgumentException("진행 중인 경기가 없습니다.");
                    app.arena.message("호스트가 경기를 종료했습니다.");
                    app.stop();
                }
                case "give" -> {
                    if (app.game == null || !app.game.practice())
                        throw new IllegalArgumentException("실험 경기에서만 사용할 수 있습니다.");
                    if (args.length < 2 || args.length > 3)
                        throw new IllegalArgumentException("/ab give [참가자] <증강 ID>");
                    Player p = args.length == 3 ? online(args[1]) : player(s);
                    Augment a =
                            Augment.find(args[args.length - 1])
                                    .orElseThrow(
                                            () -> new IllegalArgumentException("증강 ID를 확인하세요."));
                    if (!app.game.grant(p.getUniqueId(), a))
                        throw new IllegalArgumentException(
                                "지급 불가 · 선택 중이거나 중복, 액티브 상한, 참가 여부를 확인하세요.");
                    app.arena.acquired(p, a);
                    tell(p, "실험용  ＋ " + a.title + "  ·  " + a.name());
                }
                case "reload" -> {
                    app.settings.reload();
                    app.lobby.reconcile();
                    tell(s, "설정과 증강 수치를 다시 읽었습니다.");
                }
                case "status" -> {
                    var r = app.rules();
                    tell(
                            s,
                            app.game == null
                                    ? "대기실 "
                                            + app.lobby.count()
                                            + "명  ·  "
                                            + r.show(Option.TEAMS)
                                            + "  ·  "
                                            + r.show(Option.TEAM_MODE)
                                    : "경기 "
                                            + app.game.round()
                                            + "라운드  ·  남은 시간 "
                                            + ((app.game.remaining() + 19) / 20)
                                            + "초");
                    tell(
                            s,
                            "실버 "
                                    + r.show(Option.SILVER)
                                    + "   골드 "
                                    + r.show(Option.GOLD)
                                    + "   프리즘 "
                                    + r.show(Option.PRISM));
                }
                default -> help(s);
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            warn(s, Objects.toString(e.getMessage(), "요청을 처리할 수 없습니다."));
        } catch (Exception e) {
            app.getLogger().log(Level.WARNING, "명령 처리 실패", e);
            warn(s, "명령을 실행하지 못했습니다. 서버 로그를 확인하세요.");
        }
        return true;
    }

    private void help(CommandSender s) {
        tell(s, "증강 난투전   /ab 메뉴   /ab join 참가   /ab team 팀 선택");
        tell(s, "/ab cards 도감   /ab list 보유 증강   /ab leave 퇴장");
        tell(s, "F · 첫 스킬   Shift+F · 두 번째   공중에서 점프 키를 다시 눌러 추가 점프");
        tell(s, "/ab fx 입자 기본·간소화 전환   /ab sound 0~100 개인 효과음 크기");
        tell(s, "검은 충전 후 공격, 활은 무제한, 눈덩이는 자동 충전됩니다.");
        if (s.hasPermission("brawl.host")) {
            tell(s, "/ab settings 설정   /ab start 시작   /ab stop 종료");
            tell(s, "/ab odds 35 45 20   /ab set teams 2   /ab assign 이름 1   /ab shuffle");
            tell(s, "/ab save 이름   /ab preset 이름   /ab status");
        }
        if (s.hasPermission("brawl.admin"))
            tell(s, "/ab practice 연습   /ab give S30 지급   /ab reload 다시 읽기");
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        List<String> list = new ArrayList<>();
        if (args.length == 0) return list;
        boolean host = s.hasPermission("brawl.host"), admin = s.hasPermission("brawl.admin");
        if (args.length == 1) {
            list.addAll(USER);
            if (host) list.addAll(HOST);
            if (admin) list.addAll(ADMIN);
        } else if (args.length == 2 && args[0].equalsIgnoreCase("sound")) {
            list.addAll(List.of("0", "25", "50", "75", "100"));
        } else if (args.length == 2 && host)
            switch (args[0]) {
                case "preset" -> list.addAll(app.settings.presets());
                case "set" -> Arrays.stream(Option.values()).forEach(o -> list.add(o.key()));
                case "assign" -> app.lobby.people().forEach(p -> list.add(p.getName()));
                default -> {}
            }
        if (admin && args[0].equals("give") && args.length <= 3) {
            if (args.length == 2 && app.game != null)
                app.game.players().forEach(f -> list.add(f.name()));
            for (Augment a : Augment.values()) list.add(a.name());
        }
        if ((args.length == 2 && args[0].equals("team"))
                || (args.length == 3 && host && args[0].equals("assign")))
            for (int i = 1; i <= app.rules().get(Option.TEAMS); i++) list.add(Integer.toString(i));
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        list.removeIf(v -> !v.toLowerCase(Locale.ROOT).startsWith(prefix));
        return list;
    }
}
