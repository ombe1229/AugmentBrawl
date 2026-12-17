package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.Ui.*;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import com.destroystokyo.paper.event.server.ServerTickEndEvent;

import io.papermc.paper.event.entity.EntityInsideBlockEvent;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import io.papermc.paper.event.player.PlayerArmSwingEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

final class Inputs implements Listener {
    private final AugmentBrawl app;

    Inputs(AugmentBrawl app) {
        this.app = app;
    }

    private boolean inArena(Entity e) {
        return e instanceof Player p && app.member(p) || e.getWorld() == app.worlds.loaded();
    }

    @EventHandler
    public void join(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (app.iconPack.enabled())
            app.iconPack.status(p.getUniqueId(), IconPack.ID, p.getResourcePackStatus());
        if (!app.member(p) && app.journal.saved(p)) app.journal.restore(p);
    }

    @EventHandler
    public void chunk(org.bukkit.event.world.ChunkLoadEvent e) {
        if (e.getWorld() == app.worlds.loaded())
            TerrainLedger.repair(e.getChunk(), b -> app.arena != null && app.arena.ownsTerrain(b));
    }

    @EventHandler
    public void chunkSent(PlayerChunkLoadEvent e) {
        if (app.arena != null && app.arena.world() == e.getWorld())
            app.arena.ground.refresh(e.getChunk());
    }

    @EventHandler
    public void sentWorldUpdates(ServerTickEndEvent e) {
        if (app.arena != null && app.game != null) app.arena.ground.flush(app.game);
    }

    @EventHandler(ignoreCancelled = true)
    public void contact(EntityInsideBlockEvent e) {
        if (app.arena != null
                && e.getEntity() instanceof Player p
                && app.arena.ground.safe(e.getBlock(), app.live(p))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void keepBush(BlockPhysicsEvent e) {
        if (app.arena != null
                && e.getBlock().getWorld() == app.arena.world()
                && app.arena.ground.bush(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler
    public void pack(PlayerResourcePackStatusEvent e) {
        if (app.iconPack.enabled())
            app.iconPack.status(e.getPlayer().getUniqueId(), e.getID(), e.getStatus());
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        app.iconPack.disconnected(e.getPlayer().getUniqueId());
        app.leave(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void attack(PrePlayerAttackEntityEvent e) {
        Player p = e.getPlayer();
        if (!app.member(p)) return;
        boolean permitted = e.willAttack() && !e.isCancelled();
        e.setCancelled(true);
        Fighter from = app.live(p);
        if (from == null || from.sleeping(app.game.now())) return;
        ItemStack sword = p.getInventory().getItemInMainHand();
        if (sword.getType() != Material.IRON_SWORD && sword.getType() != Material.DIAMOND_SWORD)
            return;
        app.game.battle().combat().swordContact(from);
        if (!permitted) return;
        Fighter target = app.game.player(app.arena.target(e.getAttacked()));
        if (target == null || !target.alive() || from.ally(target)) return;
        Kit.pose(p, from, p.getCurrentInput());
        Player other = PaperArena.player(target);
        if (other != null) Kit.pose(other, target, other.getCurrentInput());
        float charge = p.getCooledAttackStrength(.5f);
        p.resetCooldown();
        app.game.battle().combat().swing(from, target, charge);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void bow(EntityShootBowEvent e) {
        if (!(e.getEntity() instanceof Player p) || !app.member(p)) return;
        boolean allowed = !e.isCancelled();
        e.setCancelled(true);
        Fighter f = app.live(p);
        if (!allowed || f == null) return;
        Kit.pose(p, f, p.getCurrentInput());
        if (app.game.battle().flights().bow(f, e.getForce()))
            Feedback.play(p, "entity.arrow.shoot", .64f, f.has(Augment.P25) ? .78f : 1f);
    }

    @EventHandler(ignoreCancelled = true)
    public void blade(PlayerArmSwingEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        Fighter f = app.live(p);
        if (f == null || f.sleeping(app.game.now())) return;
        Material weapon = p.getInventory().getItemInMainHand().getType();
        if (weapon != Material.IRON_SWORD && weapon != Material.DIAMOND_SWORD) return;
        Kit.pose(p, f, p.getCurrentInput());
        app.game.battle().flights().armSwing(f);
    }

    static void heldBow(Player p, Fighter f, Flights flights) {
        if (f.has(Augment.P31)
                && p.getInventory().getItemInMainHand().getType() == Material.BOW
                && p.hasActiveItem()
                && p.getActiveItemHand() == EquipmentSlot.HAND
                && p.getActiveItem().getType() == Material.BOW)
            flights.holdBow(f, p.getActiveItemUsedTime());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void right(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (!app.member(p)) return;
        if (e.getClickedBlock() != null) {
            app.arena.ground.refresh(e.getClickedBlock());
            if (app.arena.ground.bush(e.getClickedBlock()))
                e.setUseInteractedBlock(Event.Result.DENY);
        }
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() == Action.PHYSICAL) {
            e.setCancelled(true);
            return;
        }
        e.setUseInteractedBlock(Event.Result.DENY);
        Fighter live = app.live(p);
        if (live != null && live.sleeping(app.game.now())) {
            e.setCancelled(true);
            return;
        }
        if (e.getAction() == Action.LEFT_CLICK_BLOCK
                && live != null
                && e.getClickedBlock() != null
                && (e.getMaterial() == Material.IRON_SWORD
                        || e.getMaterial() == Material.DIAMOND_SWORD)) {
            var b = e.getClickedBlock();
            app.game.battle().combat().swordContact(live);
            if (b.getType() != Material.CRACKED_STONE_BRICKS) return;
            e.setCancelled(true);
            Kit.pose(p, live, p.getCurrentInput());
            if (app.game
                    .battle()
                    .combat()
                    .breakCover(
                            live,
                            new Vec(b.getX() + .5, b.getY() - Terrain.BASE + .5, b.getZ() + .5),
                            p.getCooledAttackStrength(.5f))) p.resetCooldown();
            return;
        }
        if (!e.getAction().isRightClick()) return;
        Material held = e.getMaterial();
        if (held == Material.BOW && app.live(p) != null) return;
        e.setCancelled(true);
        Fighter f = app.live(p);
        if (f == null) return;
        if (held == Material.SNOWBALL) {
            Kit.pose(p, f, p.getCurrentInput());
            if (app.game.battle().flights().snow(f)) {
                Feedback.play(p, "entity.snowball.throw", .65f, 1.15f);
                Kit.sync(p, f, app.game.now());
            }
        } else if (held == Material.NETHER_STAR) app.menus.cards(p, true, 0);
    }

    @EventHandler
    public void swap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (!app.member(p)) return;
        e.setCancelled(true);
        Fighter f = app.live(p);
        if (f == null) return;
        int slot = p.isSneaking() ? 1 : 0;
        Kit.pose(p, f, p.getCurrentInput());
        var result = app.game.battle().movement().activate(f, slot);
        switch (result) {
            case OK -> {} // The skill itself supplies its positional cue.
            case INVALID -> warn(p, "그 위치에서는 발동할 수 없습니다.");
            case IN_FLIGHT -> warn(p, "진주가 이동 중입니다.");
            case NOT_EQUIPPED -> tell(p, (slot == 0 ? "F" : "Shift+F") + "에 장착한 스킬이 없습니다.");
            case COOLDOWN -> Feedback.play(p, "block.note_block.bass", .32f, .75f);
        }
    }

    @EventHandler
    public void input(PlayerInputEvent e) {
        Player p = e.getPlayer();
        Fighter f = app.live(p);
        if (f == null || !e.getInput().isJump() || p.getCurrentInput().isJump()) return;
        if (!app.edgeJump(p) || Kit.grounded(p.getLocation(), f.scale())) return;
        Kit.pose(p, f, e.getInput());
        app.game.battle().movement().jump(f, true);
    }

    @EventHandler(ignoreCancelled = true)
    public void jump(PlayerJumpEvent e) {
        Player p = e.getPlayer();
        Fighter f = app.live(p);
        if (f == null) return;
        if (f.rooted(app.game.now())) {
            e.setCancelled(true);
            return;
        }
        Kit.pose(p, f, p.getCurrentInput());
        app.game.battle().movement().jump(f, false);
    }

    @EventHandler(ignoreCancelled = true)
    public void move(PlayerMoveEvent e) {
        if (e instanceof PlayerTeleportEvent
                || !e.hasChangedPosition()
                || !app.member(e.getPlayer())) return;
        Player p = e.getPlayer();
        Location to = e.getTo();
        Fighter f = app.live(p);
        if (f == null) {
            double half = app.rules().diameter(app.game.players().size()) * .5 + 3;
            if (!Kit.feet(to).inside(half)
                    || to.getY() < Terrain.BASE - 4
                    || to.getY() > Terrain.BASE + 32) e.setCancelled(true);
            return;
        }
        Vec from = Kit.feet(e.getFrom()), requested = Kit.feet(to);
        double limit = app.arena.world().getWorldBorder().getSize() * .5;
        Vec allowed = f.rooted(app.game.now()) ? from : Arena.constrain(from, requested, limit);
        if (allowed.x() != requested.x() || allowed.z() != requested.z()) {
            Location adjusted = to.clone();
            adjusted.setX(allowed.x());
            adjusted.setZ(allowed.z());
            e.setTo(adjusted);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void teleport(PlayerTeleportEvent e) {
        Player p = e.getPlayer();
        World target = e.getTo().getWorld();
        if (app.member(p)) {
            if (e.getCause() != PlayerTeleportEvent.TeleportCause.PLUGIN
                    || target != app.arena.world()) e.setCancelled(true);
        } else if (target == app.worlds.loaded() && !app.journal.saved(p)) e.setCancelled(true);
    }

    // Normal eliminations use spectator mode. Preserve the journal if another plugin forces a real
    // death.
    @EventHandler(priority = EventPriority.HIGHEST)
    public void forcedDeath(PlayerDeathEvent e) {
        if (!app.member(e.getPlayer())) return;
        e.setKeepInventory(true);
        e.setKeepLevel(true);
        e.setDroppedExp(0);
        e.getDrops().clear();
        app.leave(e.getPlayer());
    }

    @EventHandler
    public void restoredLife(com.destroystokyo.paper.event.player.PlayerPostRespawnEvent e) {
        Player p = e.getPlayer();
        if (app.iconPack.enabled())
            app.iconPack.status(p.getUniqueId(), IconPack.ID, p.getResourcePackStatus());
        if (!app.member(p) && app.journal.saved(p)) app.journal.restore(p);
    }

    @EventHandler
    public void damage(EntityDamageEvent e) {
        if (inArena(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler
    public void heal(EntityRegainHealthEvent e) {
        if (inArena(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler
    public void hunger(FoodLevelChangeEvent e) {
        if (inArena(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler
    public void drop(PlayerDropItemEvent e) {
        if (app.member(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void pickup(EntityPickupItemEvent e) {
        if (inArena(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler
    public void projectile(ProjectileLaunchEvent e) {
        if (app.arena != null && app.arena.cosmetic(e.getEntity())) return;
        if (inArena(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler
    public void useEntity(PlayerInteractEntityEvent e) {
        if (app.member(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void lightning(org.bukkit.event.weather.LightningStrikeEvent e) {
        if (app.arena != null) app.arena.prepareBolt(e.getLightning());
    }

    @EventHandler(ignoreCancelled = true)
    public void melt(BlockFadeEvent e) {
        if (app.arena != null
                && e.getBlock().getType() == Material.ICE
                && app.arena.ownsTerrain(e.getBlock())) e.setCancelled(true);
    }

    @EventHandler
    public void place(BlockPlaceEvent e) {
        if (inArena(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void mine(BlockBreakEvent e) {
        if (inArena(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler
    public void command(PlayerCommandPreprocessEvent e) {
        Player p = e.getPlayer();
        if (!app.member(p) || p.hasPermission("brawl.admin")) return;
        String cmd = e.getMessage().split(" ", 2)[0].toLowerCase(java.util.Locale.ROOT);
        if (!cmd.matches("/?(augmentbrawl:)?(ab|난투|augmentbrawl)")) {
            e.setCancelled(true);
            tell(p, "경기 중에는 /ab 명령을 사용하세요. 나가려면 /ab leave");
        }
    }
}
