package moe.vespera.augmentbrawl.core;

import java.util.Locale;

/** The same schema drives config validation, the host menu and command completion. */
public enum Option {
    ROUNDS("라운드", 7, 1, 50, 1, "회"),
    ROUND_SECONDS("라운드 시간", 90, 10, 600, 5, "초"),
    FIRST_PICKS("첫 라운드 선택", 2, 1, 10, 1, "개"),
    NEXT_PICKS("다음 라운드 선택", 1, 0, 5, 1, "개"),
    PICK_SECONDS("선택 시간", 15, 3, 120, 1, "초"),
    CAP("증강 총 보유 상한", 0, 0, Augment.values().length, 1, "개"),
    SILVER("실버", 35, 0, 100, 5, "%"),
    GOLD("골드", 45, 0, 100, 5, "%"),
    PRISM("프리즘", 20, 0, 100, 5, "%"),
    INACTIVE("미선택 시", 0, "후보 중 무작위", "왼쪽부터 선택"),
    TEAMS("팀 수", 0, 0, 16, 1, "팀"),
    TEAM_MODE("팀 배정", 0, "자유 선택", "균등 자동", "호스트 지정"),
    UNBALANCED("인원 불균형", 0, "비허용", "허용"),
    TEAM_SIZE("팀별 정원", 16, 1, 16, 1, "명"),
    MAX_PLAYERS("최대 인원", 16, 2, 16, 1, "명"),
    ARENA("전장 지름", 0, "인원별 자동", "32 블록", "48 블록", "64 블록", "80 블록"),
    SHRINK("연장전 축소 시간", 60, 5, 300, 5, "초"),
    TIE("동시 탈락", 0, "동시 탈락자 재대결", "공동 우승", "정규 처치 수"),
    WEAKEN_FIRST("피해 계산", 0, "공격자 약화 우선", "방어자 감소 우선"),
    KIT("장비", 0, "철검 · 가죽", "철검 · 철", "다이아몬드"),
    ARMOR("기본 방어", 0, "외형만 사용", "고정 10%", "장비 방어 공식"),
    IMMUNITY("피격 무적", 0, "공격자별", "공유", "없음"),
    HIT_TICKS("피격 무적 시간", 5, 0, 20, 1, "틱"),
    DASH("옆걸음 충돌", 0, "가능한 거리 · 쿨타임 유지", "불가 시 쿨타임 면제", "막히면 취소 · 면제", "막히면 취소 · 쿨타임 유지"),
    REWIND("시간 복귀 위치", 0, "원위치 · 벽만 보정", "안전한 지점", "위험 시 취소", "위험 시 체력만"),
    REWIND_LOCK("시간 복귀 준비", 3, 0, 30, 1, "초"),
    HEALTH("기본 체력", 100, 10, 500, 5, ""),
    SWORD("검 공격력", 12, 1, 100, 1, ""),
    ARROW("활 최대 피해", 12, 1, 100, 1, ""),
    RESPAWN("부활 대기", 3, 1, 30, 1, "초"),
    PROTECTION("부활 무적", 3, 0, 30, 1, "초"),
    KILL("처치 점수", 3, 1, 20, 1, "점"),
    ASSIST("도움 점수", 1, 0, 20, 1, "점"),
    COUNTDOWN("시작 대기", 5, 1, 20, 1, "초"),
    TRACE("상세 전투 기록", 0, "끔", "켬"),
    BORDER_DAMAGE("경계 밖 피해 · 0.5초당", 9, 1, 100, 1, "%");
    public final String label, unit;
    public final int initial, min, max, step;
    private final String[] labels;

    Option(String label, int initial, int min, int max, int step, String unit) {
        this.label = label;
        this.initial = initial;
        this.min = min;
        this.max = max;
        this.step = step;
        this.unit = unit;
        labels = null;
    }

    Option(String label, int initial, String... options) {
        this.label = label;
        this.initial = initial;
        min = 0;
        max = options.length - 1;
        step = 1;
        unit = "";
        labels = options;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    public boolean choices() {
        return labels != null;
    }

    public String display(int value) {
        if (labels != null) return labels[value];
        if (this == CAP && value == 0) return "제한 없음";
        if (this == TEAMS && value == 0) return "개인전";
        if (this == HIT_TICKS) return String.format(Locale.ROOT, "%.2f초", value / 20.0);
        return value + unit;
    }

    public int next(int value, int delta) {
        int v = value + step * delta;
        if (this == TEAMS && v == 1) v = delta > 0 ? 2 : 0;
        return choices() ? Math.floorMod(v, max + 1) : Math.clamp(v, min, max);
    }

    public int check(int value) {
        if (value < min || value > max || (this == TEAMS && value == 1))
            throw new IllegalArgumentException(
                    label + " 설정 범위 " + min + " ~ " + max + (this == TEAMS ? " (1 제외)" : ""));
        return value;
    }

    public static Option from(String key) {
        return valueOf(key.toUpperCase(Locale.ROOT).replace('-', '_'));
    }
}
