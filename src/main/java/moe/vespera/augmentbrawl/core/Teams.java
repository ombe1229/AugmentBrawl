package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Option.*;

import java.util.*;

public final class Teams {
    private Teams() {}

    public static Map<UUID, Integer> assign(
            Rules rules, Map<UUID, Integer> requests, Random random, boolean forceShuffle) {
        int n = rules.get(TEAMS), players = requests.size();
        if (players < 2 || players > rules.get(MAX_PLAYERS))
            throw new IllegalArgumentException("참가자는 2~" + rules.get(MAX_PLAYERS) + "명이어야 합니다.");
        Map<UUID, Integer> result = new LinkedHashMap<>();
        if (n == 0) {
            requests.keySet().forEach(id -> result.put(id, result.size() + 1));
            return result;
        }
        if (players < n) throw new IllegalArgumentException("팀 수보다 참가자가 적습니다.");
        if (players > rules.get(TEAM_SIZE) * n)
            throw new IllegalArgumentException("팀별 정원을 늘려 주세요.");
        if (rules.get(UNBALANCED) == 0 && players % n != 0)
            throw new IllegalArgumentException("인원을 균등하게 나눌 수 없습니다. 팀 수 또는 불균형 설정을 확인하세요.");
        int[] sizes = new int[n + 1];
        List<UUID> ids = new ArrayList<>(requests.keySet());
        if (forceShuffle || rules.get(TEAM_MODE) == 1) {
            Collections.shuffle(ids, random);
            for (int i = 0; i < players; i++) result.put(ids.get(i), i % n + 1);
        } else {
            for (UUID id : ids) {
                Integer team = requests.get(id);
                if (team == null || team < 1 || team > n)
                    throw new IllegalArgumentException("팀을 선택하지 않은 참가자가 있습니다.");
                result.put(id, team);
            }
        }
        for (int team : result.values()) sizes[team]++;
        for (int i = 1; i <= n; i++) {
            if (sizes[i] == 0) throw new IllegalArgumentException(i + "팀에 참가자가 없습니다.");
            if (sizes[i] > rules.get(TEAM_SIZE))
                throw new IllegalArgumentException(i + "팀의 정원을 초과했습니다.");
            if (rules.get(UNBALANCED) == 0 && sizes[i] != sizes[1])
                throw new IllegalArgumentException("인원 불균형이 비허용 상태입니다. 팀 인원을 맞춰 주세요.");
        }
        return result;
    }
}
