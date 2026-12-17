package moe.vespera.augmentbrawl.core;

import static moe.vespera.augmentbrawl.core.Augment.*;

import java.util.*;

/** Per-life combat feedback. Damage, healing and absorption come from committed changes only. */
public final class Readout {
    private record Amount(int start, int last, double total) {}

    private final LinkedHashMap<String, Amount> amounts = new LinkedHashMap<>();
    private String latest = "";
    private int expires;

    private int heartStart = -100;
    private double heartAmount;

    void highlight(int now, double amount) {
        if (amount <= 0) return;
        heartStart = now;
        heartAmount = amount;
    }

    public int highlighted(int now, double max, int cells) {
        int age = now - heartStart;
        return age >= 0 && (age < 3 || age >= 6 && age < 10)
                ? (int) Math.ceil(cells * heartAmount / max)
                : 0;
    }

    boolean add(int now, String label, double amount) {
        if (amount <= .00001) return false;
        Amount prev = amounts.remove(label);
        boolean fresh = prev == null || now - prev.last >= 16 || now - prev.start >= 24;
        amounts.put(
                label,
                fresh
                        ? new Amount(now, now, amount)
                        : new Amount(prev.start, now, prev.total + amount));
        return fresh;
    }

    void notice(int now, String text, int ticks) {
        latest = text;
        expires = now + ticks;
    }

    public String recent(int now) {
        amounts.values().removeIf(a -> now - a.last >= 18);
        StringJoiner out = new StringJoiner("  ");
        int left = 2;
        for (var item : amounts.reversed().entrySet()) {
            if (left-- <= 0) break;
            out.add(item.getKey() + " " + number(item.getValue().total));
        }
        return out.toString();
    }

    private static String number(double value) {
        double rounded = Math.round(value * 10) / 10.0;
        if (value > 0 && rounded == 0) return "<0.1";
        return rounded == Math.rint(rounded)
                ? Long.toString((long) rounded)
                : Double.toString(rounded);
    }

    private static String countdown(int ticks) {
        return number(Math.ceil(ticks * .5) / 10.0) + "초";
    }

    /** Show private, relevant information only. Never reveal marks through opaque walls. */
    public String ready(Fighter f, Battle battle) {
        int now = battle.now;
        var l = f.l;
        Tuning t = f.t;
        if (f.sleeping(now)) return "수면 " + countdown(l.asleepUntil - now);
        if (l.drowsyUntil > now) return "졸음  ·  " + countdown(l.drowsyUntil - now) + " 뒤 수면";
        if (expires > now) return latest;
        List<String> items = new ArrayList<>();
        if (f.ready(G26, now) && f.swordInHand) {
            if (l.parryUntil > now) items.add("화살 반사 " + countdown(l.parryUntil - now));
            else if (l.parryNext > now) items.add("반사 재시도 " + countdown(l.parryNext - now));
        }
        if (l.wellAnchor != null) items.add("샘 · 일어나서 설치");
        if (l.drawUntil > now) items.add("발도 " + countdown(l.drawUntil - now));
        if (l.rushUntil > now) items.add("전선 " + countdown(l.rushUntil - now));
        if (l.aimUntil > now && f.ready(G11, now)) items.add("강화 검 " + countdown(l.aimUntil - now));
        if (l.every4 % 4 == 3) items.add("다음 타격 치명타");
        if (l.saved > 0 && l.echoExpire > now)
            items.add("반격 +" + number(l.saved) + " · " + countdown(l.echoExpire - now));
        if (l.echoUntil > now && f.ready(P09, now)) items.add("잔상 검");
        if (f.has(P18) && l.healing >= t.v(P18, "threshold") && f.ready(P18, now))
            items.add("파동 준비");
        if (f.has(S20) || f.has(S13) || f.has(G15) || f.has(S12) || f.has(G33)) {
            String target = targetHint(f, battle);
            if (!target.isEmpty()) items.add(target);
        }
        if (f.has(S17) && l.comboType > 0 && now - l.lastSwap <= t.ticks(S17, "window"))
            items.add(l.comboType == 1 ? "다음 활 강화" : "다음 검 강화");
        if (l.stepUntil > now) items.add("턱 도약");
        else if (f.has(S11) && l.sprintRun >= t.v(S11, "sprint")) items.add("도움닫기");
        if (f.has(P08)
                && !f.grounded
                && l.high - f.pos().y() >= t.v(P08, "fall")
                && f.ready(P08, now))
            items.add(
                    "유성 "
                            + number(
                                    Math.min(
                                            t.v(P08, "cap"),
                                            (l.high - f.pos().y()) * t.v(P08, "damage"))));
        if (f.has(G24) && l.arrowHits % 2 == 1) items.add("다음 활 튕김");
        if (f.ready(G13, now)
                && (f.has(P24) ? l.shieldHits >= t.count(G13, "hits") - 1 : l.fullSword))
            items.add("다음 검 보호막");
        if (f.ready(G21, now) && l.damageWell >= .75 * t.v(G21, "threshold"))
            items.add("우물 " + number(l.damageWell) + "/" + number(t.v(G21, "threshold")));
        if (f.ready(G18, now)
                && f.shield() > 0
                && f.hp() <= f.maxHealth() * t.pct(G18, "threshold")) items.add("단추 · 보호막 중");
        if (f.has(P21) && f.oreHits >= t.count(P21, "hits") - 1)
            items.add("광맥 " + f.oreHits + "/" + t.count(P21, "hits"));
        if (f.ready(S06, now) && l.planted >= t.ticks(S06, "charge")) items.add("버티기");
        if (f.has(P17) && f.shield() > 0 && f.ready(P17, now)) items.add("방패 파열 준비");
        if (l.fairy != null) items.add("요정 " + countdown(l.fairyUntil - now));
        if (items.isEmpty()) return "";
        if (items.size() == 1) return items.getFirst();
        return items.getFirst() + "  ·  " + items.get(1 + (now / 24) % (items.size() - 1));
    }

    private String targetHint(Fighter f, Battle g) {
        int now = g.now;
        Fighter closest = null;
        double best = .83;
        for (Fighter e : g.players) {
            if (!e.alive() || f.ally(e)) continue;
            Vec vector = e.eye().minus(f.eye());
            double alignment = vector.unit().dot(f.aim());
            if (alignment <= best
                    || vector.length() > 32
                    || g.arena.obstruction(f.eye(), e.eye()).isPresent()) continue;
            best = alignment;
            closest = e;
        }
        if (closest == null) return "";
        Fighter e = closest;
        var hits = f.l.third.get(e.id());
        int n = 0, until = Integer.MAX_VALUE;
        if (hits != null)
            for (int hit : hits) {
                int end = hit + f.t.ticks(S20, "window");
                if (end >= now) {
                    n++;
                    until = Math.min(until, end);
                }
            }
        List<String> parts = new ArrayList<>();
        if (n > 0)
            parts.add("종 " + n + "/" + f.t.count(S20, "hits") + " " + countdown(until - now));
        boolean sword = e.l.swordMarks.getOrDefault(f.id(), -1) >= now;
        boolean bow = e.l.arrowMarks.getOrDefault(f.id(), -1) >= now;
        if (sword || bow) parts.add(sword && bow ? "검·활 표식" : sword ? "검 표식" : "활 표식");
        var cuts = e.l.cuts.get(f.id());
        if (cuts != null && cuts.life() == f.serial) {
            if (cuts.bleedUntil() > now) parts.add("출혈 " + countdown(cuts.bleedUntil() - now));
            else if (cuts.stacks(now) > 0)
                parts.add("추격 " + cuts.stacks(now) + "/" + f.t.count(G33, "hits"));
        }
        if (parts.isEmpty()
                && f.has(S12)
                && f.sneaking
                && f.eye().distance(e.eye()) >= f.t.v(S12, "range")) return "장거리 조준";
        if (parts.isEmpty()) return "";
        return e.name() + " " + parts.get((now / 20) % parts.size());
    }

    /** Re-evaluate the loadout in isolation. No pick, RNG draw or change to the live fighter. */
    public static List<String> preview(Fighter owner, Augment card) {
        if (!owner.loadout.canAdd(card)) return List.of();
        var next = new Fighter(owner.id(), owner.name(), owner.team(), owner.rules, owner.t);
        next.ore = owner.ore;
        next.trees = owner.trees;
        next.firstRings = owner.firstRings;
        for (Augment old : owner.loadout.list()) next.loadout.add(old);
        next.loadout.add(card);
        List<String> lines = new ArrayList<>();
        compare(lines, "최대 체력", owner.maxHealth(), next.maxHealth(), "");
        compare(lines, "검 한 타", sword(owner), sword(next), "");
        compare(
                lines,
                owner.has(P24) || card == P24 ? "같은 적 타격 간격" : "검 완충",
                1 / owner.swordSpeed(),
                1 / next.swordSpeed(),
                "초");
        compare(lines, "사거리", owner.reach(), next.reach(), "칸");
        compare(lines, "지상 이속", speed(owner), speed(next), "%");
        compare(lines, "치명타 확률", owner.crit() * 100, next.crit() * 100, "%");
        compare(lines, "치명타 피해", owner.critFactor() * 100, next.critFactor() * 100, "%");
        compare(lines, "흡혈", owner.vamp() * 100, next.vamp() * 100, "%");
        compare(lines, "공중 점프", owner.maxJumps(), next.maxJumps(), "회");
        compare(lines, "몸집", owner.scale() * 100, next.scale() * 100, "%");
        if (card == P02) {
            lines.add("주는 피해 100% → " + number(100 + owner.t.v(P02, "bonus")) + "%");
            lines.add("받는 피해 100% → " + number(100 + owner.t.v(P02, "taken")) + "%");
        }
        return List.copyOf(lines);
    }

    private static double speed(Fighter f) {
        return 100
                + f.add(S04, "speed")
                + f.add(P04, "speed")
                - f.add(P01, "penalty")
                - f.add(G01, "penalty");
    }

    private static double sword(Fighter f) {
        return f.sword()
                * (f.has(P24) ? f.t.pct(P24, "ratio") * (1 + f.haste() / 2) : 1)
                * (1 + f.add(P02, "bonus") / 100);
    }

    private static void compare(List<String> lines, String label, double a, double b, String unit) {
        if (Math.abs(a - b) < 1e-6) return;
        lines.add(label + " " + precise(a) + unit + " → " + precise(b) + unit);
    }

    private static String precise(double n) {
        return java.math.BigDecimal.valueOf(n)
                .setScale(2, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString();
    }
}
