package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.core.Option.*;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.*;

final class Lobby {
    private final Map<UUID, Integer> signup = new LinkedHashMap<>();
    private final Settings settings;

    Lobby(Settings settings) {
        this.settings = settings;
    }

    boolean joined(Player p) {
        return signup.containsKey(p.getUniqueId());
    }

    int team(Player p) {
        return signup.getOrDefault(p.getUniqueId(), 0);
    }

    int count() {
        return signup.size();
    }

    int size(int n) {
        return Collections.frequency(signup.values(), n);
    }

    void join(Player p) {
        if (joined(p)) return;
        if (count() >= settings.rules().get(MAX_PLAYERS))
            throw new IllegalArgumentException("대기실 정원이 찼습니다.");
        signup.put(p.getUniqueId(), 0);
    }

    void remove(Player p) {
        signup.remove(p.getUniqueId());
    }

    void clear() {
        signup.clear();
    }

    void team(Player p, int team, boolean host) {
        Rules r = settings.rules();
        if (!joined(p)) throw new IllegalArgumentException("먼저 경기에 참가해 주세요.");
        if (r.get(TEAMS) == 0)
            throw new IllegalArgumentException("현재 개인전입니다. 호스트가 팀 수를 정할 수 있습니다.");
        if (!host && r.get(TEAM_MODE) != 0)
            throw new IllegalArgumentException("현재는 자유 선택 방식이 아닙니다.");
        if (team < 0 || team > r.get(TEAMS)) throw new IllegalArgumentException("팀 번호를 확인하세요.");
        if (team != 0 && team != team(p) && size(team) >= r.get(TEAM_SIZE))
            throw new IllegalArgumentException("팀 정원이 찼습니다.");
        signup.put(p.getUniqueId(), team);
    }

    void reconcile() {
        int n = settings.rules().get(TEAMS);
        signup.replaceAll((id, v) -> v > n ? 0 : v);
    }

    void shuffle() {
        if (settings.rules().get(TEAMS) < 2) throw new IllegalArgumentException("먼저 팀 수를 선택해 주세요.");
        var grouped = Teams.assign(settings.rules(), signup, new Random(), true);
        settings.set(TEAM_MODE, 2);
        signup.putAll(grouped);
    }

    List<Player> people() {
        return signup.keySet().stream().map(Bukkit::getPlayer).filter(Objects::nonNull).toList();
    }

    List<Game.Seat> seats(Rules r, long seed) {
        var teams = Teams.assign(r, signup, new Random(seed), false);
        List<Game.Seat> result = new ArrayList<>();
        teams.forEach(
                (id, team) -> {
                    Player p = Bukkit.getPlayer(id);
                    if (p == null || !p.isOnline())
                        throw new IllegalStateException("접속을 종료한 참가자가 있습니다.");
                    result.add(new Game.Seat(id, p.getName(), team));
                });
        return result;
    }
}
