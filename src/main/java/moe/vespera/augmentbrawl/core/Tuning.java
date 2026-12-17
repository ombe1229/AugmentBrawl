package moe.vespera.augmentbrawl.core;

import java.math.BigDecimal;
import java.util.*;

/** A match owns a copy. Files may be reloaded in the lobby without changing active skills. */
public final class Tuning {
    private final EnumMap<Augment, Map<String, Double>> numbers = new EnumMap<>(Augment.class);
    private final EnumSet<Augment> disabled = EnumSet.noneOf(Augment.class);

    public Tuning() {
        for (var a : Augment.values()) numbers.put(a, new LinkedHashMap<>(a.defaults));
    }

    public Tuning copy() {
        Tuning t = new Tuning();
        numbers.forEach((a, m) -> t.numbers.get(a).putAll(m));
        t.disabled.addAll(disabled);
        return t;
    }

    public void enable(Augment a, boolean on) {
        if (on) disabled.remove(a);
        else disabled.add(a);
    }

    public boolean enabled(Augment a) {
        return !disabled.contains(a);
    }

    public void set(Augment a, String field, double value) {
        if (!numbers.get(a).containsKey(field)) throw new IllegalArgumentException(a + "." + field);
        double max =
                switch (field) {
                    case "reduction", "resist", "brace", "scale", "slow", "penalty" -> 100;
                    case "attackPenalty" -> 99; // Keep the attack period finite even when stacked.
                    case "cd", "duration", "time", "delay", "window", "wait", "charge" -> 600;
                    case "interval" -> 60;
                    case "jumps" -> 12;
                    case "radius", "distance", "range", "lift", "push", "boost", "reach" -> 32;
                    case "capacity", "refund" -> 16;
                    case "arrows" -> 45;
                    default -> 1000;
                };
        double min =
                switch (field) {
                    case "interval", "time", "duration", "window", "wait", "charge", "threshold" ->
                            .05;
                    case "hits", "jumps", "capacity", "refund" -> 1;
                    case "scale" -> 65;
                    case "arrows" -> 3;
                    case "delay" -> a == Augment.G31 ? .05 : 0;
                    case "cd" -> a == Augment.P31 ? .05 : 0;
                    default -> 0;
                };
        if (!Double.isFinite(value)
                || value < min
                || value > max
                || (Set.of("hits", "jumps", "capacity", "refund", "arrows").contains(field)
                        && value != Math.rint(value))) {
            throw new IllegalArgumentException(
                    a + "." + field + " 값 범위를 확인하세요 (" + min + " ~ " + max + ")");
        }
        numbers.get(a).put(field, value);
    }

    public double v(Augment id, String k) {
        Double d = numbers.get(id).get(k);
        if (d == null) throw new IllegalArgumentException("Missing tuning: " + id + "." + k);
        return d;
    }

    public int count(Augment a, String k) {
        return (int) v(a, k);
    }

    public double pct(Augment a, String k) {
        return v(a, k) / 100.0;
    }

    public int ticks(Augment a, String k) {
        return (int) Math.round(v(a, k) * 20);
    }

    public int cd(Augment a) {
        return ticks(a, "cd");
    }

    public String description(Augment a) {
        return description(a, new Rules());
    }

    public String description(Augment a, Rules rules) {
        String s = a.template.replace("{lock}", Integer.toString(rules.get(Option.REWIND_LOCK)));
        for (var e : numbers.get(a).entrySet())
            s =
                    s.replace(
                            "{" + e.getKey() + "}",
                            BigDecimal.valueOf(e.getValue()).stripTrailingZeros().toPlainString());
        return s;
    }
}
