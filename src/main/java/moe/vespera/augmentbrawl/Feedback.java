package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.Ui.*;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

/** Private cues and personal preferences survive the temporary inventory and match. */
final class Feedback {
    private Feedback() {}

    private static final NamespacedKey REDUCED =
            NamespacedKey.fromString("augmentbrawl:reduced-effects");
    private static final NamespacedKey VOLUME =
            NamespacedKey.fromString("augmentbrawl:effect-volume");

    static boolean reduced(Player p) {
        return p.getPersistentDataContainer().has(REDUCED, PersistentDataType.BYTE);
    }

    static void toggle(Player p) {
        var data = p.getPersistentDataContainer();
        if (reduced(p)) data.remove(REDUCED);
        else data.set(REDUCED, PersistentDataType.BYTE, (byte) 1);
        tell(p, reduced(p) ? "입자를 줄였습니다. 범위와 위험 표시는 유지됩니다." : "기본 입자 효과를 켰습니다.");
    }

    static int volume(Player p) {
        return p.getPersistentDataContainer().getOrDefault(VOLUME, PersistentDataType.INTEGER, 100);
    }

    static void volume(Player p, int value) {
        if (value < 0 || value > 100)
            throw new IllegalArgumentException("효과음 크기는 0~100 사이로 입력하세요.");
        p.getPersistentDataContainer().set(VOLUME, PersistentDataType.INTEGER, value);
        tell(p, "난투전 효과음  ·  " + (value == 0 ? "음소거" : value + "%"));
        play(p, "block.note_block.pling", .45f, 1.35f);
    }

    static void play(Player p, String sound, float gain, float pitch) {
        float level = volume(p) * .01f;
        if (level > 0) p.playSound(p.getLocation(), sound, gain * level, pitch);
    }

    static void acquired(Player p, Augment a) {
        switch (a.grade) {
            case SILVER -> play(p, "block.note_block.chime", .5f, 1.26f);
            case GOLD -> play(p, "entity.player.levelup", .43f, 1.4f);
            case PRISM -> {
                play(p, "block.amethyst_block.resonate", .65f, 1.25f);
                play(p, "block.note_block.bell", .36f, 1.87f);
            }
        }
    }

    static void phase(Player p, Game game) {
        switch (game.phase()) {
            case COUNTDOWN -> play(p, "block.note_block.harp", .5f, 1);
            case PICK -> play(p, "item.book.page_turn", .55f, 1.12f);
            case FIGHT -> play(p, "block.note_block.bell", .72f, 1.5f);
            case ROUND_END -> play(p, "block.note_block.chime", .6f, .89f);
            case OVERTIME -> play(p, "block.bell.use", .67f, .79f);
            case RESULT -> {
                if (game.winners().contains(game.player(p.getUniqueId()).team())) {
                    play(p, "ui.toast.challenge_complete", .42f, 1.17f);
                } else play(p, "block.note_block.harp", .55f, .67f);
            }
            default -> {}
        }
    }
}
