package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.CooldownFont.*;
import static moe.vespera.augmentbrawl.Ui.*;

import moe.vespera.augmentbrawl.core.*;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.ShadowColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.entity.Player;

import java.util.*;

/** One personal action-bar overlay. The unmodified client falls back to a private text bar. */
final class CooldownHud {
    private static final Key FONT = Key.key(KEY);
    private static final int PAGE_SIZE = 10;
    private static final int PAGE_TICKS = 60;
    private final Map<UUID, BossBar> fallback = new HashMap<>();

    void clear(Player p) {
        BossBar bar = fallback.remove(p.getUniqueId());
        if (bar != null) p.hideBossBar(bar);
    }

    Component render(Player p, Component health, List<Cooldown> all, int now, boolean icons) {
        if (!all.isEmpty() && !icons) {
            textBar(p, all, now);
            return health;
        }
        clear(p);
        return all.isEmpty() ? health : overlay(health, all, now);
    }

    static Component overlay(Component health, List<Cooldown> timers, int now) {
        int pages = Math.ceilDiv(timers.size(), PAGE_SIZE);
        if (pages == 0) return health;
        int page = now / PAGE_TICKS % pages;
        if (pages > 1) health = health.append(txt("  " + (page + 1) + "/" + pages, GREY));
        int first = page * PAGE_SIZE;
        int count = Math.min(PAGE_SIZE, timers.size() - first);

        // Centre each layer independently. Undo every pixel of cursor movement before the HP text.
        int row = STRIDE * (count - 1) + SIZE;
        int left = width(health) / 2 - row / 2;
        StringBuilder glyphs = new StringBuilder();
        shift(glyphs, left);
        for (int i = 0; i < count; i++) {
            if (i > 0) glyphs.append(space(STRIDE - ADVANCE));
            icon(glyphs, timers.get(first + i));
        }
        shift(glyphs, -left - row - (ADVANCE - SIZE));
        var layer = txt(glyphs.toString(), 0xffffff).font(FONT).shadowColor(ShadowColor.none());
        return Component.empty().append(layer).append(health);
    }

    private static void shift(StringBuilder text, int distance) {
        while (distance != 0) {
            int part = Math.clamp(distance, -SPACE_RANGE, SPACE_RANGE);
            text.append(space(part));
            distance -= part;
        }
    }

    static void icon(StringBuilder glyphs, Cooldown timer) {
        int variant =
                switch (timer.part()) {
                    case SHIELD -> 2;
                    case BURST -> 3;
                    default -> timer.otherReady() ? 1 : 0;
                };
        int id = timer.part() == Cooldown.Part.BURST ? BELL_BURST : timer.augment().ordinal();
        glyphs.append((char) (ICON + id));
        if (timer.state() == Cooldown.State.READY) return;
        int duration = Math.max(1, timer.duration());
        int frame =
                timer.ticks() == 0
                        ? 0
                        : Math.clamp((duration - timer.ticks()) * FRAMES / duration, 0, FRAMES - 1);
        glyphs.append(space(-ADVANCE)).append((char) (MASK + variant * FRAMES + frame));
        label(
                glyphs,
                switch (timer.state()) {
                    case IN_FLIGHT -> "…";
                    case NEXT_ROUND -> "×";
                    case NEXT_FIGHT -> "‖";
                    case WAITING -> seconds(timer.augment(), timer.ticks());
                    case READY -> throw new AssertionError();
                });
    }

    // Advance of the limited set of glyphs on the 1.21.11 health line at normal GUI scale.
    static int width(Component text) {
        int width = 0;
        if (text instanceof TextComponent t) {
            boolean bold = t.hasDecoration(TextDecoration.BOLD);
            String value = t.content();
            for (int i = 0; i < value.length(); i++) {
                char c = value.charAt(i);
                width +=
                        switch (c) {
                            case ' ', '[', ']', '(', ')' -> 4;
                            case '❄' -> 8;
                            default -> c >= '가' && c <= '힣' ? 9 : 6;
                        };
                if (bold) width++;
            }
        }
        for (Component child : text.children()) width += width(child);
        return width;
    }

    private void textBar(Player p, List<Cooldown> timers, int now) {
        int size = timers.size() <= 3 ? 3 : 6;
        int pages = Math.ceilDiv(timers.size(), size);
        int page = now / PAGE_TICKS % pages;
        int first = page * size;
        Component text = pages > 1 ? txt((page + 1) + "/" + pages + "  ", GREY) : Component.empty();
        int ready = 0;
        for (int i = first; i < Math.min(first + size, timers.size()); i++) {
            var timer = timers.get(i);
            boolean available = timer.state() == Cooldown.State.READY;
            if (available) ready++;
            String name = size == 3 ? timer.augment().title : timer.augment().name();
            if (timer.part() == Cooldown.Part.SHIELD) name = size == 3 ? "종 보호막" : "P17①";
            if (timer.part() == Cooldown.Part.BURST) name = size == 3 ? "종 폭발" : "P17②";
            String value =
                    switch (timer.state()) {
                        case READY -> "✓";
                        case WAITING ->
                                seconds(timer.augment(), timer.ticks()) + (size == 3 ? "초" : "");
                        case IN_FLIGHT -> "…";
                        case NEXT_ROUND -> "×";
                        case NEXT_FIGHT -> "Ⅱ";
                    };
            if (i > first) text = text.append(txt("  ", GREY));
            text =
                    text.append(txt(name, available ? MINT : GREY))
                            .append(txt(" " + value, available ? MINT : GOLD));
        }
        BossBar bar = fallback.get(p.getUniqueId());
        float progress = (float) ready / Math.min(size, timers.size() - first);
        if (bar == null) {
            bar = BossBar.bossBar(text, progress, BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
            fallback.put(p.getUniqueId(), bar);
            p.showBossBar(bar);
        } else {
            if (!bar.name().equals(text)) bar.name(text);
            if (bar.progress() != progress) bar.progress(progress);
        }
    }

    static String seconds(Augment a, int ticks) {
        if (shortTimer(a) && ticks > 0 && ticks < 40) {
            int tenths = Math.ceilDiv(ticks, 2);
            if (tenths % 10 != 0) return tenths / 10 + "." + tenths % 10;
        }
        return Integer.toString(Math.ceilDiv(ticks, 20));
    }

    private static String detailedSeconds(Augment a, int ticks) {
        if (shortTimer(a) && ticks % 20 != 0) return Double.toString(ticks / 20.0);
        return seconds(a, ticks);
    }

    private static boolean shortTimer(Augment a) {
        return a == Augment.P24 || a == Augment.P31 || a == Augment.G32;
    }

    static List<Component> details(Augment a, List<Cooldown> timers) {
        List<Component> lines = new ArrayList<>();
        for (Cooldown timer : timers) {
            if (timer.augment() != a) continue;
            String name =
                    switch (timer.part()) {
                        case SHIELD -> "① 보호막";
                        case BURST -> "② 폭발";
                        case TARGET -> "대상별 쿨타임";
                        case QUIET ->
                                a == Augment.G10
                                        ? "피해 후 대기"
                                        : a == Augment.S21 ? "비전투 보호막" : "비전투 대기";
                        case REFILL -> "눈덩이 충전";
                        case MAIN ->
                                switch (a) {
                                    case P14 -> "부활";
                                    case S02, P32 -> "엄폐물 파괴";
                                    case P18 -> "파동";
                                    case S06 -> "버티기";
                                    case G26 -> "자동 방어·반사";
                                    default -> "쿨타임";
                                };
                    };
            String status =
                    switch (timer.state()) {
                        case READY -> "준비";
                        case WAITING -> detailedSeconds(a, timer.ticks()) + "초 남음";
                        case NEXT_ROUND -> "사용 완료 · 다음 라운드";
                        case NEXT_FIGHT -> "다음 교전 대기";
                        case IN_FLIGHT -> "비행 중";
                    };
            if (!timer.targets().isEmpty()) status = "가장 빠른 대상 " + status;
            lines.add(
                    txt(
                            name + "  ·  " + status,
                            timer.state() == Cooldown.State.READY ? MINT : GOLD));
            if (timer.otherReady()) lines.add(txt("●  다른 대상에게는 준비됨", MINT));
            for (var target : timer.targets())
                lines.add(
                        txt(
                                "  "
                                        + target.name()
                                        + "  "
                                        + detailedSeconds(a, target.ticks())
                                        + "초",
                                WHITE));
        }
        return lines;
    }
}
