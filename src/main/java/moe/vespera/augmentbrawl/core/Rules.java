package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Option.*;

import java.util.*;

public final class Rules {
    private final EnumMap<Option, Integer> values = new EnumMap<>(Option.class);

    public Rules() {
        for (var o : Option.values()) values.put(o, o.initial);
    }

    public Rules copy() {
        Rules r = new Rules();
        r.values.putAll(values);
        return r;
    }

    public Rules set(Option o, int value) {
        values.put(o, o.check(value));
        return this;
    }

    public int get(Option o) {
        return values.get(o);
    }

    public String show(Option o) {
        return o.display(get(o));
    }

    public int seconds(Option o) {
        return get(o) * 20;
    }

    public int diameter(int size) {
        return get(ARENA) == 0 ? 32 + 16 * Math.clamp((size - 1) / 4, 0, 3) : 16 * (1 + get(ARENA));
    }

    public int picks(int round) {
        return get(round == 1 ? FIRST_PICKS : NEXT_PICKS);
    }

    public int weight(Augment.Grade tier) {
        return get(
                switch (tier) {
                    case SILVER -> SILVER;
                    case GOLD -> GOLD;
                    case PRISM -> PRISM;
                });
    }

    public boolean limited(int count) {
        return get(CAP) > 0 && count >= get(CAP);
    }

    public void check(Tuning t) {
        if (get(SILVER) + get(GOLD) + get(PRISM) != 100)
            throw new IllegalArgumentException("등급 확률의 합을 100%로 맞춰 주세요.");
        for (var grade : Augment.Grade.values())
            if (weight(grade) > 0
                    && Arrays.stream(Augment.values())
                            .noneMatch(a -> a.grade == grade && t.enabled(a)))
                throw new IllegalArgumentException(grade.label + "에 활성화된 증강이 없습니다.");
    }
}
