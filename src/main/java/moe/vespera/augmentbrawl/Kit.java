package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.Ui.*;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.util.Vector;

final class Kit {
    private Kit() {}

    static ItemStack equipment(Material type, int team) {
        var item = ItemStack.of(type);
        var meta = item.getItemMeta();
        meta.setUnbreakable(true);
        // Paper consumes ammo before EntityShootBowEvent, even when we cancel the native shot.
        if (type == Material.BOW) meta.addEnchant(Enchantment.INFINITY, 1, false);
        if (meta instanceof LeatherArmorMeta leather)
            leather.setColor(Color.fromRGB(team(team).value()));
        item.setItemMeta(meta);
        return item;
    }

    static void equip(Player p, Fighter f, Rules rules) {
        p.setGameMode(GameMode.ADVENTURE);
        p.setFlying(false);
        p.setAllowFlight(false);
        p.setFireTicks(0);
        p.setFallDistance(0);
        p.setVelocity(new Vector());
        p.setHealth(PlayerState.nativeMax(p));
        p.setFoodLevel(20);
        p.setWalkSpeed(.2f);
        p.setSprinting(false);
        var inv = p.getInventory();
        inv.clear();
        int kit = rules.get(Option.KIT);
        String gear =
                switch (kit) {
                    case 1 -> "IRON_";
                    case 2 -> "DIAMOND_";
                    default -> "LEATHER_";
                };
        int team = f.team();
        inv.setItem(0, equipment(kit == 2 ? Material.DIAMOND_SWORD : Material.IRON_SWORD, team));
        inv.setItem(1, equipment(Material.BOW, team));
        inv.setItem(17, ItemStack.of(Material.ARROW));
        inv.setItem(8, icon(Material.NETHER_STAR, "내 증강", MINT, "우클릭으로 보유 증강을 확인합니다."));
        inv.setBoots(equipment(Material.valueOf(gear + "BOOTS"), team));
        inv.setLeggings(equipment(Material.valueOf(gear + "LEGGINGS"), team));
        inv.setChestplate(equipment(Material.valueOf(gear + "CHESTPLATE"), team));
        inv.setHelmet(equipment(Material.valueOf(gear + "HELMET"), team));
        inv.setHeldItemSlot(0);
        sync(p, f, 0);
    }

    static void sync(Player p, Fighter f, int now) {
        var inv = p.getInventory();
        var item = inv.getItem(2);
        if (f.snow() == 0) {
            if (item != null) inv.setItem(2, null);
        } else if (item == null
                || item.getType() != Material.SNOWBALL
                || item.getAmount() != f.snow())
            inv.setItem(2, ItemStack.of(Material.SNOWBALL, f.snow()));
        float speed = (float) (.2 * f.speed(now));
        if (Math.abs(p.getWalkSpeed() - speed) > .0005) p.setWalkSpeed(speed);
        double h = PlayerState.nativeMax(p) * Math.clamp(f.hp() / f.maxHealth(), .001, 1);
        if (Math.abs(p.getHealth() - h) > .001) p.setHealth(h);
        PlayerState.base(p, Attribute.SCALE, f.scale());
        PlayerState.base(p, Attribute.ENTITY_INTERACTION_RANGE, f.reach());
        PlayerState.base(p, Attribute.STEP_HEIGHT, f.has(Augment.S14) ? 1.02 : .6);
        // Both kit swords subtract 2.4 from the player's base speed when equipped.
        PlayerState.base(p, Attribute.ATTACK_SPEED, 2.4 + f.swordSpeed());
    }

    static Vec feet(Location l) {
        return new Vec(l.getX(), surfaceY(l) - Terrain.BASE, l.getZ());
    }

    // Honey's collision surface sits 1/16 below a full block. Keep combat coordinates on the
    // arena's integral floor so jumping, dashing and contact checks use the same deck.
    private static double surfaceY(Location feet) {
        double y = feet.getY();
        if (Math.abs(y - feet.getBlockY() - .9375) < .001) {
            for (int dx : new int[] {-1, 1})
                for (int dz : new int[] {-1, 1})
                    if (feet.getWorld()
                                    .getBlockAt(
                                            (int) Math.floor(feet.getX() + dx * .297),
                                            feet.getBlockY(),
                                            (int) Math.floor(feet.getZ() + dz * .297))
                                    .getType()
                            == Material.HONEY_BLOCK) return feet.getBlockY() + 1;
        }
        return y;
    }

    static Vec vector(Vector v) {
        return new Vec(v.getX(), v.getY(), v.getZ());
    }

    static Vector vector(Vec v) {
        return new Vector(v.x(), v.y(), v.z());
    }

    static boolean grounded(Location feet) {
        return grounded(feet, 1);
    }

    static boolean grounded(Location feet, double scale) {
        double height = surfaceY(feet);
        if (Math.abs(height - Math.rint(height)) > .045) return false;
        int y = (int) Math.rint(height) - 1;
        double extent = .297 * scale;
        for (int dx = -1; dx <= 1; dx += 2)
            for (int dz = -1; dz <= 1; dz += 2) {
                int x = (int) Math.floor(feet.getX() + dx * extent),
                        z = (int) Math.floor(feet.getZ() + dz * extent);
                if (feet.getWorld().getBlockAt(x, y, z).getType().isSolid()) return true;
            }
        return false;
    }

    static void pose(Player p, Fighter f, Input keys) {
        Location l = p.getLocation();
        var axis = l.clone();
        axis.setPitch(0);
        Vec front = vector(axis.getDirection());
        int straight = (keys.isForward() ? 1 : 0) - (keys.isBackward() ? 1 : 0);
        int side = (keys.isLeft() ? 1 : 0) - (keys.isRight() ? 1 : 0);
        Vec move = front.times(straight).add(new Vec(front.z(), 0, -front.x()).times(side)).unit();
        Material hand = p.getInventory().getItemInMainHand().getType();
        f.holdingSword(hand == Material.IRON_SWORD || hand == Material.DIAMOND_SWORD);
        f.pose(
                feet(l),
                vector(l.getDirection()),
                move,
                grounded(l, f.scale()),
                p.isSneaking(),
                p.isSprinting(),
                p.getEyeHeight());
    }
}
