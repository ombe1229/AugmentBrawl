package moe.vespera.augmentbrawl;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.util.Vector;

import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The backup lives in the same player data as the temporary kit. Even if the server stops
 * mid-match, an autosave containing the kit includes the backup.
 */
final class PlayerState {
    private final NamespacedKey key;
    private final Logger log;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();

    PlayerState(NamespacedKey key, Logger log) {
        this.key = key;
        this.log = log;
    }

    boolean saved(Player p) {
        return p.getPersistentDataContainer().has(key, PersistentDataType.BYTE_ARRAY);
    }

    static void base(Player p, Attribute attribute, double value) {
        var a = p.getAttribute(attribute);
        if (a != null && Math.abs(a.getBaseValue() - value) > .0001) a.setBaseValue(value);
    }

    private static double original(Player p, Attribute attribute, double fallback) {
        var a = p.getAttribute(attribute);
        return a == null ? fallback : a.getBaseValue();
    }

    void save(Player p) {
        if (saved(p)) throw new IllegalStateException(p.getName() + "님의 이전 경기 복원 정보가 남아 있습니다.");
        if (p.isDead()
                || p.isInsideVehicle()
                || p.isSleeping()
                || p.isGliding()
                || !p.getItemOnCursor().getType().isAir())
            throw new IllegalStateException(p.getName() + "님은 탑승·수면·활공을 끝내고 손에 든 커서 아이템을 정리해 주세요.");
        p.closeInventory();
        var y = new YamlConfiguration();
        Location l = p.getLocation();
        y.set("world", p.getWorld().getUID().toString());
        y.set("x", l.getX());
        y.set("y", l.getY());
        y.set("z", l.getZ());
        y.set("pitch", l.getPitch());
        y.set("yaw", l.getYaw());
        y.set("mode", p.getGameMode().name());
        y.set("slot", p.getInventory().getHeldItemSlot());
        y.set(
                "items",
                Base64.getEncoder()
                        .encodeToString(
                                ItemStack.serializeItemsAsBytes(p.getInventory().getContents())));
        y.set("effects", new ArrayList<>(p.getActivePotionEffects()));
        y.set("health", p.getHealth());
        y.set("absorption", p.getAbsorptionAmount());
        y.set("food", p.getFoodLevel());
        y.set("sat", p.getSaturation());
        y.set("exhaust", p.getExhaustion());
        y.set("air", p.getRemainingAir());
        y.set("fire", p.getFireTicks());
        y.set("frozen", p.getFreezeTicks());
        y.set("speed", p.getWalkSpeed());
        y.set("flight", p.getAllowFlight());
        y.set("flying", p.isFlying());
        y.set("fall", p.getFallDistance());
        y.set("velocity", p.getVelocity());
        y.set("scale", original(p, Attribute.SCALE, 1));
        y.set("reach", original(p, Attribute.ENTITY_INTERACTION_RANGE, 3));
        y.set("step", original(p, Attribute.STEP_HEIGHT, .6));
        y.set("attack", original(p, Attribute.ATTACK_SPEED, 4));
        y.set("invulnerable", p.isInvulnerable());
        p.getPersistentDataContainer()
                .set(
                        key,
                        PersistentDataType.BYTE_ARRAY,
                        y.saveToString().getBytes(StandardCharsets.UTF_8));
        boards.put(p.getUniqueId(), p.getScoreboard());
    }

    void prepare(Player p) {
        p.setGameMode(GameMode.ADVENTURE);
        p.setFlying(false);
        p.setAllowFlight(false);
        p.setInvulnerable(false);
        p.setFallDistance(0);
        p.setVelocity(new Vector());
        p.setWalkSpeed(.2f);
        p.setFoodLevel(20);
        p.setExhaustion(0);
        p.setSaturation(10);
        p.setRemainingAir(p.getMaximumAir());
        p.setFireTicks(0);
        p.setFreezeTicks(0);
        p.getInventory().clear();
        p.clearActivePotionEffects();
        p.setAbsorptionAmount(0);
    }

    static double nativeMax(Player p) {
        var max = p.getAttribute(Attribute.MAX_HEALTH);
        return max == null ? 20 : max.getValue();
    }

    boolean restore(Player p) {
        byte[] data = p.getPersistentDataContainer().get(key, PersistentDataType.BYTE_ARRAY);
        if (data == null) return true;
        if (p.isDead()) return false; // PlayerPostRespawnEvent will retry after an external death.
        try {
            var y = new YamlConfiguration();
            y.loadFromString(new String(data, StandardCharsets.UTF_8));
            var contents =
                    ItemStack.deserializeItemsFromBytes(
                            Base64.getDecoder()
                                    .decode(Objects.requireNonNull(y.getString("items"))));
            var mode = GameMode.valueOf(y.getString("mode"));
            World w = Bukkit.getWorld(UUID.fromString(y.getString("world")));
            Location destination =
                    w == null
                            ? Bukkit.getWorlds().getFirst().getSpawnLocation()
                            : new Location(
                                    w,
                                    y.getDouble("x"),
                                    y.getDouble("y"),
                                    y.getDouble("z"),
                                    (float) y.getDouble("yaw"),
                                    (float) y.getDouble("pitch"));
            p.closeInventory();
            if (!p.teleport(destination)) throw new IllegalStateException("원래 위치로 이동이 거부됐습니다.");
            p.setGameMode(mode);
            p.getInventory().setContents(contents);
            p.getInventory().setHeldItemSlot(y.getInt("slot"));
            p.clearActivePotionEffects();
            for (Object effect : y.getList("effects", List.of()))
                p.addPotionEffect((PotionEffect) effect);
            if (y.contains("scale")) base(p, Attribute.SCALE, y.getDouble("scale"));
            base(p, Attribute.ENTITY_INTERACTION_RANGE, y.getDouble("reach"));
            base(p, Attribute.STEP_HEIGHT, y.getDouble("step"));
            base(p, Attribute.ATTACK_SPEED, y.getDouble("attack"));
            p.setHealth(Math.clamp(y.getDouble("health"), .01, nativeMax(p)));
            p.setAbsorptionAmount(y.getDouble("absorption"));
            p.setFoodLevel(y.getInt("food"));
            p.setSaturation((float) y.getDouble("sat"));
            p.setExhaustion((float) y.getDouble("exhaust"));
            p.setRemainingAir(y.getInt("air"));
            p.setFireTicks(y.getInt("fire"));
            p.setFreezeTicks(y.getInt("frozen"));
            p.setWalkSpeed((float) y.getDouble("speed"));
            p.setAllowFlight(y.getBoolean("flight"));
            p.setFlying(y.getBoolean("flight") && y.getBoolean("flying"));
            p.setFallDistance((float) y.getDouble("fall"));
            p.setVelocity(y.getVector("velocity", new Vector()));
            p.setInvulnerable(y.getBoolean("invulnerable"));
            var board = boards.remove(p.getUniqueId());
            if (board != null) p.setScoreboard(board);
            p.getPersistentDataContainer().remove(key);
            if (w == null) p.sendMessage("원래 월드가 열려 있지 않아 기본 월드 스폰으로 돌아왔습니다.");
            return true;
        } catch (Exception e) {
            log.log(Level.SEVERE, p.getUniqueId() + " 복원을 완료하지 못해 복원 정보를 보존합니다.", e);
            p.sendMessage("복원 정보가 보존됐습니다. 관리자에게 알려 주세요. /ab restore 로 재시도할 수 있습니다.");
            return false;
        }
    }
}
