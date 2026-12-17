package moe.vespera.augmentbrawl;

import static org.bukkit.Material.*;

import moe.vespera.augmentbrawl.core.*;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;

import java.util.*;

final class Ui {
    static final int MINT = 0x72F4C6,
            GOLD = 0xFFCB59,
            WHITE = 0xECF5FA,
            GREY = 0xA2B9D2,
            RED = 0xFF7A76,
            LILAC = 0xD6A4FF,
            BLUE = 0x7ECFFF;
    static final NamedTextColor[] TEAMS = {
        NamedTextColor.AQUA,
        NamedTextColor.RED,
        NamedTextColor.YELLOW,
        NamedTextColor.GREEN,
        NamedTextColor.LIGHT_PURPLE,
        NamedTextColor.GOLD,
        NamedTextColor.BLUE,
        NamedTextColor.WHITE,
        NamedTextColor.DARK_AQUA,
        NamedTextColor.DARK_PURPLE,
        NamedTextColor.DARK_GREEN,
        NamedTextColor.DARK_RED,
        NamedTextColor.GRAY,
        NamedTextColor.DARK_BLUE,
        NamedTextColor.DARK_GRAY,
        NamedTextColor.BLACK
    };
    static final Material[] FLAGS = {
        CYAN_BANNER,
        RED_BANNER,
        YELLOW_BANNER,
        LIME_BANNER,
        PINK_BANNER,
        ORANGE_BANNER,
        BLUE_BANNER,
        WHITE_BANNER,
        LIGHT_BLUE_BANNER,
        PURPLE_BANNER,
        GREEN_BANNER,
        BROWN_BANNER,
        LIGHT_GRAY_BANNER,
        MAGENTA_BANNER,
        GRAY_BANNER,
        BLACK_BANNER
    };
    static final Material[] ICONS = {
        LEATHER_CHESTPLATE,
        STONE,
        GLOW_BERRIES,
        LEATHER_BOOTS,
        AMETHYST_SHARD,
        IRON_BOOTS,
        FEATHER,
        SUGAR,
        GHAST_TEAR,
        RABBIT_FOOT,
        FIREWORK_ROCKET,
        SPYGLASS,
        WATER_BUCKET,
        IRON_HORSE_ARMOR,
        IRON_SWORD,
        ANVIL,
        STICK,
        SNOWBALL,
        BREAD,
        BELL,
        GOLD_NUGGET,
        RABBIT_HIDE,
        MUSHROOM_STEW,
        TURTLE_SCUTE,
        LANTERN,
        BUNDLE,
        NETHER_STAR,
        WHITE_WOOL,
        SLIME_BALL,
        ENDER_EYE,
        OAK_SAPLING,
        GOLDEN_SWORD,
        TARGET,
        HONEY_BOTTLE,
        TRIDENT,
        ELYTRA,
        MACE,
        SCAFFOLDING,
        SLIME_BLOCK,
        GOLDEN_BOOTS,
        CROSSBOW,
        ARROW,
        GOLDEN_CHESTPLATE,
        CHAINMAIL_LEGGINGS,
        POWDER_SNOW_BUCKET,
        OAK_LOG,
        LIGHTNING_ROD,
        STONE_BUTTON,
        BEEHIVE,
        NOTE_BLOCK,
        CAULDRON,
        TINTED_GLASS,
        GOLD_INGOT,
        FLINT,
        SNOW_BLOCK,
        NAUTILUS_SHELL,
        SPECTRAL_ARROW,
        HONEY_BLOCK,
        ENDER_PEARL,
        PACKED_ICE,
        GOLDEN_APPLE,
        GLASS,
        REDSTONE_BLOCK,
        WIND_CHARGE,
        NETHERITE_SWORD,
        HEART_OF_THE_SEA,
        LADDER,
        MAGMA_BLOCK,
        DIAMOND_BOOTS,
        BRICK,
        BOW,
        PRISMARINE_CRYSTALS,
        BLUE_ICE,
        TOTEM_OF_UNDYING,
        END_ROD,
        CARVED_PUMPKIN,
        CRACKED_STONE_BRICKS,
        CONDUIT,
        CACTUS,
        WHITE_BED,
        DIAMOND_ORE,
        WOLF_ARMOR,
        ORANGE_DYE,
        CLOCK,
        TIPPED_ARROW,
        ICE,
        GOLDEN_HELMET,
        ECHO_SHARD,
        RECOVERY_COMPASS,
        END_CRYSTAL,
        SPECTRAL_ARROW,
        AMETHYST_SHARD,
        CROSSBOW,
        FIREWORK_ROCKET,
        RED_DYE,
        PURPLE_BED,
        SHIELD,
        RABBIT_FOOT,
        NETHERITE_SWORD
    };

    private Ui() {}

    static Component txt(String s, int rgb) {
        return Component.text(s, TextColor.color(rgb)).decoration(TextDecoration.ITALIC, false);
    }

    static Component title(String s, int rgb) {
        return txt(s, rgb).decorate(TextDecoration.BOLD);
    }

    static void tell(CommandSender p, String s) {
        p.sendMessage(title("◆ ", MINT).append(txt(s, WHITE)));
    }

    static void warn(CommandSender p, String s) {
        p.sendMessage(txt("◆ " + s, RED));
    }

    static NamedTextColor team(int n) {
        return TEAMS[Math.floorMod(n - 1, TEAMS.length)];
    }

    static ItemStack item(Material material, Component name, Component... lore) {
        var i = ItemStack.of(material);
        var m = i.getItemMeta();
        m.displayName(name);
        if (lore.length > 0) m.lore(List.of(lore));
        m.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE);
        i.setItemMeta(m);
        return i;
    }

    static ItemStack icon(Material material, String title, int rgb, String... description) {
        return item(
                material,
                txt(title, rgb),
                Arrays.stream(description).map(v -> txt(v, GREY)).toArray(Component[]::new));
    }

    static List<Component> wrap(String s) {
        List<Component> lines = new ArrayList<>();
        StringBuilder b = new StringBuilder();
        for (String word : s.split(" ")) {
            if (b.length() + 1 + word.length() > 24 && !b.isEmpty()) {
                lines.add(txt(b.toString(), WHITE));
                b.setLength(0);
            }
            if (!b.isEmpty()) b.append(' ');
            b.append(word);
        }
        if (!b.isEmpty()) lines.add(txt(b.toString(), WHITE));
        return lines;
    }

    static ItemStack card(Augment a, Tuning t, Rules r, boolean icons, String hint) {
        return card(a, t, r, icons, hint, List.of());
    }

    static ItemStack card(
            Augment a, Tuning t, Rules r, boolean icons, String hint, List<Component> details) {
        List<Component> lines = new ArrayList<>();
        lines.add(txt(a.grade.label + "  ·  " + a.kind.label + "  ·  " + a.name(), a.grade.rgb));
        lines.addAll(details);
        lines.add(Component.empty());
        lines.addAll(wrap(t.description(a, r)));
        if (!t.enabled(a)) lines.add(txt("추첨 제외", RED));
        if (!hint.isBlank()) {
            lines.add(Component.empty());
            lines.add(txt(hint, MINT));
        }
        ItemStack result =
                item(
                        ICONS[a.ordinal()],
                        title(a.title, a.grade.rgb),
                        lines.toArray(Component[]::new));
        if (icons) {
            result.setData(
                    io.papermc.paper.datacomponent.DataComponentTypes.ITEM_MODEL,
                    new NamespacedKey("augmentbrawl", a.name().toLowerCase(Locale.ROOT)));
        }
        return result;
    }

    static String number(double value) {
        return String.valueOf((int) Math.ceil(value));
    }

    static String cooldown(int ticks) {
        return ticks == 0 ? "준비" : ((ticks + 19) / 20) + "초";
    }

    static String skill(Fighter f, int slot, int now, boolean compact) {
        var a = f.loadout.slot(slot);
        if (a == null) return "";
        String status =
                a == Augment.G29 && f.pearlInFlight() ? "비행 중" : cooldown(f.remaining(a, now));
        return (slot == 0 ? "  [F] " : "  [⇧F] ") + (compact ? "" : a.title + " ") + status;
    }

    static String teamName(Game game, int n) {
        if (game.rules().get(Option.TEAMS) > 0) return n + "팀";
        for (Fighter f : game.players()) if (f.team() == n) return f.name();
        return n + "팀";
    }
}
