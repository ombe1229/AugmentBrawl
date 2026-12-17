package moe.vespera.augmentbrawl;

import static org.junit.jupiter.api.Assertions.*;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.*;
import org.mockbukkit.mockbukkit.attribute.AttributeInstanceMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

class PaperTest {
    ServerMock server;
    PlayerMock a;
    private final java.util.Map<java.util.UUID, java.util.Map<Location, Material>> sent =
            new java.util.HashMap<>();

    @BeforeEach
    void open() {
        server = MockBukkit.mock(new PackServerMock());
        server.addSimpleWorld("home");
        a = player("Alpha");
    }

    @Test
    void externalPackIsOptionalAndOnlyTrackedForTheMatchingServerId() throws Exception {
        String sha1;
        try (var zip = getClass().getResourceAsStream("/brawl-icons.zip")) {
            assertNotNull(zip);
            sha1 =
                    java.util.HexFormat.of()
                            .formatHex(
                                    java.security.MessageDigest.getInstance("SHA-1")
                                            .digest(zip.readAllBytes()));
        }
        var host = (PackServerMock) server;
        String url = "http://192.0.2.1/augmentbrawl/icons.zip";
        host.pack = new PackServerMock.Pack(java.util.UUID.randomUUID(), url, sha1);
        var plugin = MockBukkit.load(AugmentBrawl.class);
        assertFalse(plugin.iconPack.enabled());
        host.pack = new PackServerMock.Pack(IconPack.ID, url, sha1);
        plugin.iconPack.start(plugin);
        assertTrue(plugin.iconPack.enabled());
        assertFalse(plugin.icons(a));
        plugin.iconPack.status(
                a.getUniqueId(),
                IconPack.ID,
                PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED);
        assertTrue(plugin.icons(a));
        plugin.iconPack.status(
                a.getUniqueId(), IconPack.ID, PlayerResourcePackStatusEvent.Status.DECLINED);
        assertFalse(plugin.icons(a));
    }

    record Keys(
            boolean isForward,
            boolean isBackward,
            boolean isLeft,
            boolean isRight,
            boolean isJump,
            boolean isSneak,
            boolean isSprint)
            implements Input {}

    // The mock server exposes the API but does not implement live key packets.
    PlayerMock player(String name) {
        PlayerMock p =
                new PlayerMock(server, name) {
                    {
                        // Some defaults are absent in the server mock.
                        attributes.putIfAbsent(
                                Attribute.SCALE, new AttributeInstanceMock(Attribute.SCALE, 1));
                        attributes.putIfAbsent(
                                Attribute.ATTACK_SPEED,
                                new AttributeInstanceMock(Attribute.ATTACK_SPEED, 4));
                        attributes.putIfAbsent(
                                Attribute.ENTITY_INTERACTION_RANGE,
                                new AttributeInstanceMock(Attribute.ENTITY_INTERACTION_RANGE, 3));
                    }

                    float charge = 1;

                    @Override
                    public void sendMultiBlockChange(
                            java.util.Map<
                                            ? extends io.papermc.paper.math.Position,
                                            org.bukkit.block.data.BlockData>
                                    updates) {
                        var view =
                                sent.computeIfAbsent(
                                        getUniqueId(), id -> new java.util.HashMap<>());
                        updates.forEach(
                                (pos, data) ->
                                        view.put(
                                                new Location(getWorld(), pos.x(), pos.y(), pos.z()),
                                                data.getMaterial()));
                    }

                    @Override
                    public float getCooledAttackStrength(float adjust) {
                        return charge;
                    }

                    @Override
                    public void resetCooldown() {
                        charge = 0;
                    }

                    @Override
                    public void playHurtAnimation(float angle) {}

                    @Override
                    public Input getCurrentInput() {
                        return new Keys(false, false, false, false, false, false, false);
                    }
                };
        server.addPlayer(p);
        return p;
    }

    @AfterEach
    void close() {
        MockBukkit.unmock();
    }

    private InventoryClickEvent click(PlayerMock p, int slot) {
        var e =
                new InventoryClickEvent(
                        p.getOpenInventory(),
                        InventoryType.SlotType.CONTAINER,
                        slot,
                        ClickType.LEFT,
                        InventoryAction.PICKUP_ALL);
        server.getPluginManager().callEvent(e);
        return e;
    }

    @Test
    void loadoutRestoredAfterRestart() {
        var key = new NamespacedKey("augmentbrawl", "backup");
        var old = a.getLocation();
        var journal = new PlayerState(key, server.getLogger());
        a.getInventory().setItem(4, new ItemStack(Material.EMERALD, 23));
        a.getInventory().setItemInOffHand(new ItemStack(Material.SHIELD));
        a.getInventory().setHeldItemSlot(4);
        a.setHealth(13);
        a.setFoodLevel(15);
        a.setWalkSpeed(.16f);
        a.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 888, 0));
        journal.save(a);
        assertTrue(journal.saved(a));
        assertThrows(IllegalStateException.class, () -> journal.save(a));
        journal.prepare(a);
        a.getInventory().setItem(4, new ItemStack(Material.STONE));
        a.setHealth(1);
        a.teleport(old.clone().add(10, 0, 0));
        var after = new PlayerState(key, server.getLogger());
        assertTrue(after.restore(a));
        assertFalse(after.saved(a));
        assertTrue(after.restore(a));
        assertEquals(old, a.getLocation());
        assertEquals(13, a.getHealth());
        assertEquals(15, a.getFoodLevel());
        assertEquals(.16f, a.getWalkSpeed());
        assertTrue(a.hasPotionEffect(PotionEffectType.SPEED));
        assertEquals(Material.EMERALD, a.getInventory().getItem(4).getType());
        assertEquals(23, a.getInventory().getItem(4).getAmount());
        assertEquals(4, a.getInventory().getHeldItemSlot());
        assertEquals(Material.SHIELD, a.getInventory().getItemInOffHand().getType());
    }

    @Test
    void rolesAndLobbyCommands() {
        var plugin = MockBukkit.load(AugmentBrawl.class);
        assertTrue(plugin.isEnabled());
        var b = player("Bravo");
        a.setOp(true);
        assertTrue(b.performCommand("ab join"));
        assertTrue(a.performCommand("ab join"));
        assertEquals(2, plugin.lobby.count());
        assertTrue(b.performCommand("ab odds 0 0 100"));
        assertEquals(20, plugin.rules().get(moe.vespera.augmentbrawl.core.Option.PRISM));
        assertTrue(a.performCommand("ab odds 0 0 100"));
        assertEquals(100, plugin.rules().get(moe.vespera.augmentbrawl.core.Option.PRISM));
        a.performCommand("ab set teams 2");
        a.performCommand("ab team 1");
        b.performCommand("ab team 2");
        assertEquals(1, plugin.lobby.team(a));
        assertEquals(2, plugin.lobby.team(b));
        b.performCommand("ab assign Alpha 2");
        assertEquals(1, plugin.lobby.team(a));
        assertEquals(2, plugin.lobby.seats(plugin.rules(), 332).size());
        b.performCommand("ab leave");
        assertFalse(plugin.lobby.joined(b));
        assertEquals(1, plugin.lobby.count());
    }

    @Test
    void menusReachSettingsAndCatalog() {
        var plugin = MockBukkit.load(AugmentBrawl.class);
        a.setOp(true);
        a.performCommand("ab");
        assertEquals(45, a.getOpenInventory().getTopInventory().getSize());
        assertTrue(click(a, 11).isCancelled());
        server.getScheduler().performTicks(1);
        assertTrue(plugin.lobby.joined(a));
        click(a, 28);
        server.getScheduler().performTicks(1);
        assertEquals(54, a.getOpenInventory().getTopInventory().getSize());
        click(a, 9);
        server.getScheduler().performTicks(1);
        assertEquals(8, plugin.rules().get(moe.vespera.augmentbrawl.core.Option.ROUNDS));
        a.performCommand("ab cards");
        assertEquals(
                Material.LEATHER_CHESTPLATE,
                a.getOpenInventory().getTopInventory().getItem(9).getType());
        for (int i = 0; i < 2; i++) {
            click(a, 52);
            server.getScheduler().performTicks(1);
        }
        assertEquals(
                Material.END_CRYSTAL, a.getOpenInventory().getTopInventory().getItem(38).getType());
        click(a, 52);
        server.getScheduler().performTicks(1);
        var page = a.getOpenInventory().getTopInventory();
        assertEquals(Material.SPECTRAL_ARROW, page.getItem(9).getType());
        assertEquals(Material.AMETHYST_SHARD, page.getItem(10).getType());
        assertEquals(Material.CROSSBOW, page.getItem(11).getType());
        assertEquals(Material.FIREWORK_ROCKET, page.getItem(12).getType());
    }

    @Test
    void playersFightAndStopRestoresBoth() {
        var plugin = MockBukkit.load(AugmentBrawl.class);
        a.setOp(true);
        var b = player("Bravo");
        var world = new ArenaMock(server);
        a.getInventory().setItem(0, new ItemStack(Material.DIAMOND, 4));
        a.performCommand("ab join");
        b.performCommand("ab join");
        var r = plugin.rules().copy().set(moe.vespera.augmentbrawl.core.Option.COUNTDOWN, 1);
        plugin.begin(world, r, plugin.lobby.seats(r, 1), 42, false, null);
        assertTrue(plugin.member(a) && plugin.member(b));
        b.performCommand("ab stop");
        assertNotNull(plugin.game);
        server.getScheduler().performTicks(20);
        for (int i = 0; i < 2; i++) {
            assertEquals(moe.vespera.augmentbrawl.core.Game.Phase.PICK, plugin.game.phase());
            click(a, 19);
            server.getScheduler().performTicks(1);
            click(a, 10);
            click(b, 16);
            server.getScheduler().performTicks(2);
        }
        assertEquals(moe.vespera.augmentbrawl.core.Game.Phase.FIGHT, plugin.game.phase());
        assertEquals(Material.IRON_SWORD, a.getInventory().getItem(0).getType());
        assertEquals(2, plugin.game.player(a.getUniqueId()).loadout.size());
        assertEquals(
                plugin.game.player(b.getUniqueId()).snowCap(),
                b.getInventory().getItem(2).getAmount());
        a.performCommand("ab stop");
        assertNull(plugin.game);
        assertEquals(Material.DIAMOND, a.getInventory().getItem(0).getType());
        assertEquals(4, a.getInventory().getItem(0).getAmount());
        assertFalse(plugin.journal.saved(a));
        assertFalse(plugin.journal.saved(b));
        assertNotSame(world, a.getWorld());
    }

    @Test
    void allCardsLinkToExactlyOnePackIcon() {
        var plugin = MockBukkit.load(AugmentBrawl.class);
        assertFalse(plugin.icons(a));
        a.performCommand("ab icons");
        assertTrue(plugin.icons(a));
        var seen = new java.util.HashSet<NamespacedKey>();
        for (var id : moe.vespera.augmentbrawl.core.Augment.values()) {
            var card = Ui.card(id, plugin.tuning(), plugin.rules(), true, "");
            var expected =
                    new NamespacedKey("augmentbrawl", id.name().toLowerCase(java.util.Locale.ROOT));
            assertEquals(
                    expected.asString(),
                    card.getData(io.papermc.paper.datacomponent.DataComponentTypes.ITEM_MODEL)
                            .asString());
            assertTrue(seen.add(expected));
            assertFalse(
                    Ui.card(id, plugin.tuning(), plugin.rules(), false, "")
                            .getItemMeta()
                            .hasItemModel());
        }
        assertEquals(99, seen.size());
    }

    private AugmentBrawl practice(PlayerMock b) {
        return practice(b, null);
    }

    private AugmentBrawl practice(PlayerMock b, PlayerMock ally) {
        var plugin = MockBukkit.load(AugmentBrawl.class);
        a.setOp(true);
        var r =
                plugin.rules()
                        .copy()
                        .set(Option.COUNTDOWN, 1)
                        .set(Option.FIRST_PICKS, 1)
                        .set(Option.SILVER, 100)
                        .set(Option.GOLD, 0)
                        .set(Option.PRISM, 0);
        for (Augment id : Augment.values()) plugin.tuning().enable(id, id == Augment.S01);
        var ao = new Game.Seat(a.getUniqueId(), a.getName(), 1);
        var bo =
                new Game.Seat(
                        b == null ? java.util.UUID.randomUUID() : b.getUniqueId(),
                        b == null ? "Dummy" : b.getName(),
                        2);
        var world = new ArenaMock(server);
        var seats = new java.util.ArrayList<>(java.util.List.of(ao, bo));
        if (ally != null) seats.add(new Game.Seat(ally.getUniqueId(), ally.getName(), 1));
        plugin.begin(world, r, seats, 27, true, b == null ? bo.id() : null);
        server.getScheduler().performTicks(20);
        click(a, 10);
        if (b != null) click(b, 10);
        if (ally != null) click(ally, 10);
        server.getScheduler().performTicks(2);
        assertEquals(Game.Phase.FIGHT, plugin.game.phase());
        return plugin;
    }

    @Test
    void trainingOpponentAndGive() {
        var plugin = practice(null);
        a.performCommand("ab give P29");
        a.performCommand("ab give S30");
        a.performCommand("ab give P30");
        Fighter f = plugin.live(a);
        assertTrue(f.has(Augment.P29));
        assertTrue(f.has(Augment.S30));
        assertFalse(f.has(Augment.P30));
        assertEquals(1, a.getWorld().getEntitiesByClass(org.bukkit.entity.Mannequin.class).size());
        var dummy =
                a.getWorld()
                        .getEntitiesByClass(org.bukkit.entity.Mannequin.class)
                        .iterator()
                        .next();
        assertNotNull(plugin.game.player(plugin.arena.target(dummy)));
        a.performCommand("ab stop");
        assertNull(plugin.game);
        assertFalse(plugin.journal.saved(a));
        assertFalse(dummy.isValid());
    }

    @Test
    void swordSpeedUpdatesOnGrantAndTheOriginalPlayerAttributesReturnOnStop() {
        var speed = a.getAttribute(Attribute.ATTACK_SPEED);
        var reach = a.getAttribute(Attribute.ENTITY_INTERACTION_RANGE);
        speed.setBaseValue(4.7);
        reach.setBaseValue(3.1);
        var plugin = practice(null);
        assertEquals(4, speed.getBaseValue(), 1e-7);
        assertEquals(3, reach.getBaseValue(), 1e-7);
        a.performCommand("ab give G05");
        server.getScheduler().performTicks(1);
        assertEquals(2.4 + 1.44, speed.getBaseValue(), 1e-7);
        assertEquals(3.5, reach.getBaseValue(), 1e-7);
        a.performCommand("ab give P05");
        server.getScheduler().performTicks(1);
        assertEquals(2.4 + 1.152, speed.getBaseValue(), 1e-7);
        assertEquals(4.5, reach.getBaseValue(), 1e-7);
        a.performCommand("ab list");
        var top = a.getOpenInventory().getTopInventory();
        assertTrue(top.getItem(4).lore().toString().contains("1.152회/초"));
        for (int slot : java.util.List.of(10, 11)) {
            assertTrue(top.getItem(slot).lore().toString().contains("검 공속 −28%"));
        }
        a.closeInventory();
        a.performCommand("ab give P24");
        a.performCommand("ab give G02");
        server.getScheduler().performTicks(1);
        assertEquals(2.4 + 2.88, speed.getBaseValue(), 1e-7);
        a.performCommand("ab list");
        assertTrue(
                a.getOpenInventory()
                        .getTopInventory()
                        .getItem(4)
                        .lore()
                        .toString()
                        .contains("2.88회/초"));
        a.closeInventory();
        a.performCommand("ab stop");
        assertNull(plugin.game);
        assertEquals(4.7, speed.getBaseValue(), 1e-7);
        assertEquals(3.1, reach.getBaseValue(), 1e-7);
    }

    @Test
    void hittingASolidBlockCannotSpendTheAirSwingForFollowupSlash() {
        var b = player("Bravo");
        var plugin = practice(b);
        a.performCommand("ab give P35");
        var w = a.getWorld();
        a.teleport(new Location(w, .5, Terrain.BASE, .5));
        b.teleport(new Location(w, .5, Terrain.BASE, 2.5));
        server.getScheduler().performTicks(1);
        var battle = plugin.game.battle();
        var source = plugin.live(a);
        var origin = new Vec(.5, 0, .5);
        var forward = new Vec(0, 0, 1);
        source.pose(origin, forward, forward, true, false, true, 1.62);
        assertTrue(battle.combat().swing(source, plugin.live(b), 1));
        server.getScheduler().performTicks(4);
        var block = w.getBlockAt(0, Terrain.BASE - 1, 1);
        block.setType(Material.STONE);
        var click =
                new PlayerInteractEvent(
                        a,
                        org.bukkit.event.block.Action.LEFT_CLICK_BLOCK,
                        a.getInventory().getItemInMainHand(),
                        block,
                        org.bukkit.block.BlockFace.UP,
                        org.bukkit.inventory.EquipmentSlot.HAND);
        server.getPluginManager().callEvent(click);
        source.pose(origin, forward, forward, true, false, false, 1.62);
        assertFalse(battle.flights().armSwing(source));
        assertEquals(origin, source.pos());
        assertEquals(0, source.remaining(Augment.P35, battle.now()));
        server.getScheduler().performTicks(1);
        source.pose(origin, forward, forward, true, false, false, 1.62);
        assertTrue(battle.flights().armSwing(source));
        assertEquals(origin.add(forward.times(3)), source.pos());
    }

    @Test
    void swordDashAndSnowUsePaperInputs() {
        var b = player("Bravo");
        var plugin = practice(b);
        a.performCommand("ab give P24");
        a.performCommand("ab give S30");
        var w = a.getWorld();
        a.teleport(new Location(w, 0, Terrain.BASE, 0));
        b.teleport(new Location(w, 0, Terrain.BASE, 2));
        server.getScheduler().performTicks(1);
        var attack = new PrePlayerAttackEntityEvent(a, b, true);
        server.getPluginManager().callEvent(attack);
        assertTrue(attack.isCancelled());
        assertEquals(108.6, plugin.live(b).hp(), .001);
        var ab = new PlayerSwapHandItemsEvent(a, null, null);
        server.getPluginManager().callEvent(ab);
        assertTrue(ab.isCancelled());
        assertEquals(-3, a.getLocation().getZ());
        b.teleport(new Location(w, 0, Terrain.BASE, -2));
        a.performCommand("ab give G25");
        a.getInventory().setHeldItemSlot(2);
        var snow =
                new PlayerInteractEvent(
                        a,
                        org.bukkit.event.block.Action.RIGHT_CLICK_AIR,
                        a.getInventory().getItem(2),
                        null,
                        org.bukkit.block.BlockFace.SELF,
                        org.bukkit.inventory.EquipmentSlot.HAND);
        server.getPluginManager().callEvent(snow);
        assertEquals(1, plugin.live(a).snow());
        assertEquals(1, plugin.game.battle().flights().size());
        server.getScheduler().performTicks(5);
        assertEquals(0, plugin.game.battle().flights().size());
        assertEquals(103.6, plugin.live(b).hp(), .001);
        assertTrue(b.performCommand("ab leave"));
        assertFalse(plugin.member(b));
        assertFalse(plugin.game.player(b.getUniqueId()).present());
        int prevTick = plugin.game.now();
        server.getScheduler().performTicks(2);
        assertTrue(plugin.game.now() > prevTick);
        assertEquals(Game.Phase.RESULT, plugin.game.phase());
        assertFalse(plugin.member(b));
        assertFalse(plugin.journal.saved(b));
    }

    @Test
    void snowballFreezesRealFloorUntilItsLastOverlappingSectionExpires() {
        var b = player("Bravo");
        var plugin = practice(b);
        var w = a.getWorld();
        a.teleport(new Location(w, .5, Terrain.BASE, .5));
        b.teleport(new Location(w, .5, Terrain.BASE, 4.5));
        for (int z = 0; z < 7; z++)
            w.getBlockAt(0, Terrain.BASE - 1, z).setType(Terrain.block(0, -1, z));
        var start = w.getBlockAt(0, Terrain.BASE - 1, 1);
        var end = w.getBlockAt(0, Terrain.BASE - 1, 4);
        var beyond = w.getBlockAt(0, Terrain.BASE - 1, 6);
        String original = start.getBlockData().getAsString();
        a.performCommand("ab give P13");
        server.getScheduler().performTicks(1);
        assertTrue(plugin.game.battle().flights().snow(plugin.live(a)));
        server.getScheduler().performTicks(1);
        assertEquals(Material.ICE, start.getType());
        assertNotEquals(Material.ICE, end.getType());
        var melt = new org.bukkit.event.block.BlockFadeEvent(start, start.getState());
        server.getPluginManager().callEvent(melt);
        assertTrue(melt.isCancelled());
        server.getScheduler().performTicks(3);
        assertEquals(Material.ICE, end.getType());
        assertNotEquals(Material.ICE, beyond.getType());
        assertEquals(1.35, plugin.live(a).speed(plugin.game.now()), 1e-6);
        assertEquals(.75, plugin.live(b).speed(plugin.game.now()), 1e-6);
        server.getScheduler().performTicks(76);
        assertEquals(Material.ICE, start.getType());
        server.getScheduler().performTicks(1);
        assertEquals(original, start.getBlockData().getAsString());
        assertEquals(Material.ICE, end.getType());
        server.getScheduler().performTicks(3);
        assertEquals(Terrain.block(0, -1, 4), end.getType());
        assertFalse(plugin.arena.ownsTerrain(end));
    }

    @Test
    void sprintAndAccumulatedDamageCreateTemporaryBlocksThroughNormalGameplay() {
        var b = player("Bravo");
        var ally = player("Charlie");
        var plugin = practice(b, ally);
        var w = a.getWorld();
        for (int x = -3; x <= 3; x++)
            for (int z = -3; z <= 3; z++)
                w.getBlockAt(x, Terrain.BASE - 1, z).setType(Terrain.block(x, -1, z));
        a.teleport(new Location(w, .5, Terrain.BASE, .5));
        b.teleport(new Location(w, .5, Terrain.BASE, 2.5));
        ally.teleport(new Location(w, .5, Terrain.BASE, 1.5));
        a.performCommand("ab give G28");
        a.performCommand("ab give P19");
        server.getScheduler().performTicks(5);
        a.setSprinting(true);
        a.teleport(new Location(w, .5, Terrain.BASE, .78));
        server.getScheduler().performTicks(1);
        a.setSprinting(false);
        var trail = w.getBlockAt(0, Terrain.BASE - 1, 0);
        assertEquals(Material.HONEY_BLOCK, trail.getType());
        var owner = plugin.live(a);
        var opponent = plugin.live(b);
        var combat = plugin.game.battle().combat();
        for (int i = 0; i < 3; i++) {
            if (i > 0) server.getScheduler().performTicks(6);
            assertTrue(combat.swing(opponent, owner, 1));
        }
        var bush = w.getBlockAt(0, Terrain.BASE, 2);
        assertEquals(Material.SWEET_BERRY_BUSH, bush.getType());
        server.getScheduler().performTicks(20);
        assertEquals(109, opponent.hp(), .001);
        assertEquals(114, plugin.live(ally).hp(), .001);
        assertEquals(1, plugin.live(ally).speed(plugin.game.now()), .001);
        assertEquals(.8, opponent.speed(plugin.game.now()), .001);
        server.getScheduler().performTicks(40);
        assertEquals(99, opponent.hp(), .001);
        assertTrue(bush.isEmpty());
        assertEquals(Terrain.block(0, -1, 0), trail.getType());
        assertEquals(Terrain.block(0, -1, 2), bush.getRelative(0, -1, 0).getType());
    }

    @Test
    void actualBerryAndHoneyHaveSafeViewsForOwnerAndTeammateOnly() {
        var b = player("Bravo");
        var ally = player("Charlie");
        var plugin = practice(b, ally);
        var field = plugin.arena;
        var floor = a.getWorld().getBlockAt(0, Terrain.BASE - 1, 1);
        floor.setType(Terrain.block(0, -1, 1));
        var above = floor.getRelative(0, 1, 0);
        var pos = new Vec(.5, 0, 1.5);
        var garden = field.coverGround(plugin.live(a), Augment.P19, pos, 3);
        var honey = field.coverGround(plugin.live(a), Augment.G28, pos, .92);
        field.ground.flush(plugin.game);
        assertEquals(Material.SWEET_BERRY_BUSH, above.getType());
        assertEquals(Material.HONEY_BLOCK, floor.getType());
        var feet = new Location(a.getWorld(), .5, Terrain.BASE - .0625, 1.5);
        assertTrue(Kit.grounded(feet));
        assertEquals(pos, Kit.feet(feet));
        for (var p : java.util.List.of(a, ally, b)) {
            var view = sent.getOrDefault(p.getUniqueId(), java.util.Map.of());
            assertEquals(
                    p == b ? Material.HONEY_BLOCK : Material.HONEYCOMB_BLOCK,
                    view.getOrDefault(floor.getLocation(), floor.getType()));
            assertEquals(
                    p == b ? Material.SWEET_BERRY_BUSH : Material.POPPY,
                    view.getOrDefault(above.getLocation(), above.getType()));
            for (var cell : java.util.List.of(above, floor)) {
                var contact = new io.papermc.paper.event.entity.EntityInsideBlockEvent(p, cell);
                server.getPluginManager().callEvent(contact);
                assertEquals(p != b, contact.isCancelled());
            }
        }
        sent.clear();
        field.ground.flush(plugin.game);
        assertEquals(Material.POPPY, sent.get(ally.getUniqueId()).get(above.getLocation()));
        assertFalse(sent.containsKey(b.getUniqueId()));
        sent.clear();
        field.ground.flush(plugin.game);
        assertTrue(sent.isEmpty());
        var enemy = field.coverGround(plugin.live(b), Augment.G28, pos, .92);
        field.ground.flush(plugin.game);
        assertEquals(Material.HONEY_BLOCK, sent.get(a.getUniqueId()).get(floor.getLocation()));
        assertFalse(field.ground.safe(floor, plugin.live(b)));
        enemy.run();
        field.ground.flush(plugin.game);
        assertEquals(
                Material.HONEYCOMB_BLOCK, sent.get(ally.getUniqueId()).get(floor.getLocation()));
        honey.run();
        assertEquals(Material.MOSS_BLOCK, floor.getType());
        garden.run();
        field.ground.flush(plugin.game);
        assertEquals(Material.AIR, above.getType());
        assertEquals(Terrain.block(0, -1, 1), floor.getType());
        assertEquals(Material.AIR, sent.get(ally.getUniqueId()).get(above.getLocation()));
        assertEquals(floor.getType(), sent.get(a.getUniqueId()).get(floor.getLocation()));
    }

    @Test
    void fieldsStackWithoutReplacingWallsOrLosingTheOriginalFloor() {
        var plugin = practice(player("Bravo"));
        var field = plugin.arena;
        var owner = plugin.live(a);
        var floor = a.getWorld().getBlockAt(0, Terrain.BASE - 1, 2);
        floor.setType(Terrain.block(0, -1, 2));
        var above = floor.getRelative(0, 1, 0);
        var pos = new Vec(.5, 0, 2.5);
        var snow = field.coverGround(owner, Augment.S29, pos, 2);
        assertEquals(Material.SNOW_BLOCK, floor.getType());
        var plant = field.coverGround(owner, Augment.P19, pos, 3);
        var path = field.coverGround(owner, Augment.G28, pos, .92);
        var ice = field.coverGround(owner, Augment.P13, pos, 1.1);
        assertEquals(Material.ICE, floor.getType());
        assertTrue(field.iceWall(pos, new Vec(0, 0, 1), 5, 16));
        assertEquals(Material.BLUE_ICE, above.getType());
        assertFalse(field.ground.safe(above, owner));
        server.getScheduler().performTicks(5);
        assertEquals(Material.SWEET_BERRY_BUSH, above.getType());
        assertTrue(field.ground.safe(above, owner));
        ice.run();
        assertEquals(Material.HONEY_BLOCK, floor.getType());
        path.run();
        assertEquals(Material.MOSS_BLOCK, floor.getType());
        plant.run();
        assertTrue(above.isEmpty());
        assertEquals(Material.SNOW_BLOCK, floor.getType());
        snow.run();
        assertEquals(Terrain.block(0, -1, 2), floor.getType());
    }

    @Test
    void recoverTemporaryGardenAndHoneyAfterAnInterruptedMatchWithoutOverwritingEdits() {
        var plugin = practice(null);
        var world = a.getWorld();
        for (int x = 1; x <= 3; x++)
            world.getBlockAt(x, Terrain.BASE - 1, 1).setType(Terrain.block(x, -1, 1));
        var honey = world.getBlockAt(1, Terrain.BASE - 1, 1);
        var edited = world.getBlockAt(2, Terrain.BASE - 1, 1);
        var moss = world.getBlockAt(3, Terrain.BASE - 1, 1);
        var center = new Vec(1.5, 0, 1.5);
        plugin.arena.coverGround(plugin.live(a), Augment.P19, center, 3);
        plugin.arena.coverGround(plugin.live(a), Augment.G28, center, .92);
        TerrainLedger.repair(honey.getChunk(), plugin.arena::ownsTerrain);
        assertEquals(Material.SWEET_BERRY_BUSH, moss.getRelative(0, 1, 0).getType());
        assertEquals(Material.HONEY_BLOCK, honey.getType());
        edited.setType(Material.GOLD_BLOCK);
        TerrainLedger.repair(honey.getChunk(), block -> false);
        assertEquals(Material.GOLD_BLOCK, edited.getType());
        assertEquals(Terrain.block(3, -1, 1), moss.getType());
        assertEquals(Terrain.block(1, -1, 1), honey.getType());
        assertTrue(moss.getRelative(0, 1, 0).isEmpty());
        assertTrue(honey.getChunk().getPersistentDataContainer().getKeys().isEmpty());
    }

    @Test
    void overlappingTrailsStayOnTheirOwnDeckAndCleanUpOnStop() {
        var plugin = practice(null);
        var w = a.getWorld();
        var floor = w.getBlockAt(-1, Terrain.BASE - 1, 9);
        var deck = w.getBlockAt(-1, Terrain.BASE + 3, 9);
        var custom = w.getBlockAt(-2, Terrain.BASE - 1, 9);
        floor.setType(Terrain.block(-1, -1, 9));
        deck.setType(Terrain.block(-1, 3, 9));
        custom.setType(Material.GOLD_BLOCK);
        Vec center = new Vec(-.5, .02, 9.5);
        Runnable first = plugin.arena.coverGround(plugin.live(a), Augment.P13, center, 1.1);
        Runnable second = plugin.arena.coverGround(plugin.live(a), Augment.P13, center, 1.1);
        assertEquals(Material.ICE, floor.getType());
        assertEquals(Material.GOLD_BLOCK, custom.getType());
        assertEquals(Terrain.block(-1, 3, 9), deck.getType());
        first.run();
        assertEquals(Material.ICE, floor.getType());
        TerrainLedger.repair(floor.getChunk(), plugin.arena::ownsTerrain);
        assertEquals(Material.ICE, floor.getType());
        second.run();
        assertEquals(Terrain.block(-1, -1, 9), floor.getType());
        plugin.arena.coverGround(plugin.live(a), Augment.P13, center.up(4), 1.1);
        assertEquals(Material.ICE, deck.getType());
        a.performCommand("ab stop");
        assertEquals(Terrain.block(-1, 3, 9), deck.getType());
        assertEquals(Material.GOLD_BLOCK, custom.getType());
    }

    @Test
    void wallCollisionQueriesAvoidWorldReadsThroughExpiryAndRoundClear() {
        var arena = practice(player("Bravo")).arena;
        var world = (ArenaMock) arena.world();
        Vec near = new Vec(-.5, 0, -2.5);
        Vec far = new Vec(-.5, 0, 3.5);
        Vec facing = new Vec(0, 0, 1);
        Vec start = new Vec(-.5, 1.5, -4.5);
        Vec end = new Vec(-.5, 1.5, 4.5);
        assertTrue(arena.iceWall(far, facing, 20, 16));
        assertTrue(arena.iceWall(near, facing, 5, 16));
        assertTrue(arena.iceWall(near.up(6), facing, 20, 16));

        int before = world.blockReads;
        assertTrue(arena.solid(near));
        assertTrue(arena.solid(far.up(1)));
        assertFalse(arena.solid(near.up(2)));
        assertEquals(new Vec(-.5, 1.5, -3), arena.obstruction(start, end).orElseThrow());
        assertTrue(arena.obstruction(start.up(1), end.up(1)).isEmpty());
        assertEquals(before, world.blockReads);

        server.getScheduler().performTicks(5);
        before = world.blockReads;
        assertFalse(arena.solid(near));
        assertTrue(arena.solid(near.up(7)));
        assertTrue(arena.solid(far));
        assertEquals(new Vec(-.5, 1.5, 3), arena.obstruction(start, end).orElseThrow());
        assertEquals(before, world.blockReads);

        arena.clearRound();
        before = world.blockReads;
        assertFalse(arena.solid(far));
        assertFalse(arena.solid(near.up(7)));
        assertTrue(arena.solid(near.up(-1)));
        assertTrue(arena.obstruction(start, end).isEmpty());
        assertEquals(before, world.blockReads);
    }

    @Test
    void obstructionMatchesPhysicalIceWallAndTracksExpiry() {
        var arena = practice(player("Bravo")).arena;
        var world = (ArenaMock) arena.world();
        Vec start = new Vec(.5, 1.5, -4.5), end = new Vec(.5, 1.5, 4.5);
        assertTrue(arena.obstruction(start, end).isEmpty());
        assertTrue(arena.iceWall(new Vec(.5, 0, 2.5), new Vec(0, 0, 1), 20, 16));

        // Check the physical wall independently of the collision grid on this open path.
        Arena reference =
                new Arena() {
                    @Override
                    public boolean solid(Vec pos) {
                        int x = (int) Math.floor(pos.x());
                        int y = Terrain.BASE + (int) Math.floor(pos.y());
                        int z = (int) Math.floor(pos.z());
                        return world.getBlockAt(x, y, z).getType() == Material.BLUE_ICE;
                    }
                };
        world.blockReads = 0;
        var expected = reference.obstruction(start, end);
        assertTrue(expected.isPresent());
        assertEquals(44, world.blockReads);
        world.blockReads = 0;
        assertEquals(expected, arena.obstruction(start, end));
        assertEquals(0, world.blockReads);

        server.getScheduler().performTicks(20);
        assertTrue(arena.obstruction(start, end).isEmpty());
    }

    @Test
    void aBrokenPanelChangesTheNextRayAndMeltingIceLeavesTheGapUntilRoundEnd() {
        var plugin = practice(player("Bravo"));
        var arena = plugin.arena;
        var world = arena.world();
        var low = world.getBlockAt(6, Terrain.BASE, 1);
        var high = world.getBlockAt(6, Terrain.BASE + 1, 1);
        var post = world.getBlockAt(6, Terrain.BASE + 1, 2);
        for (var cell : java.util.List.of(low, high, post))
            cell.setType(Terrain.block(cell.getX(), cell.getY() - Terrain.BASE, cell.getZ()));
        var point = new Vec(6.5, 1.5, 1.5);
        var left = point.add(-2, 0, 0);
        var right = point.add(2, 0, 0);
        Arena reference =
                new Arena() {
                    @Override
                    public boolean solid(Vec pos) {
                        int x = (int) Math.floor(pos.x()),
                                y = Terrain.BASE + (int) Math.floor(pos.y()),
                                z = (int) Math.floor(pos.z());
                        return !world.getBlockAt(x, y, z).isEmpty();
                    }
                };
        var mock = (ArenaMock) world;
        Runnable compare =
                () -> {
                    var expected = reference.obstruction(left, right);
                    int reads = mock.blockReads;
                    assertEquals(expected, arena.obstruction(left, right));
                    assertEquals(reads, mock.blockReads);
                };
        assertTrue(arena.obstruction(left, right).isPresent());
        compare.run();
        assertFalse(arena.breach(point.add(0, 0, 1)));
        assertTrue(arena.breach(point));
        assertFalse(arena.breach(point));
        assertEquals(Material.CRACKED_STONE_BRICKS, low.getType());
        assertTrue(arena.obstruction(left, right).isEmpty());
        compare.run();
        assertTrue(arena.breach(point.up(-1)));
        assertTrue(arena.iceWall(point.up(-1.5), new Vec(0, 0, 1), 8, 16));
        assertFalse(arena.breach(point));
        assertEquals(Material.BLUE_ICE, high.getType());
        assertTrue(arena.obstruction(left, right).isPresent());
        compare.run();
        TerrainLedger.repair(high.getChunk(), arena::ownsTerrain);
        server.getScheduler().performTicks(8);
        assertTrue(high.isEmpty());
        assertTrue(low.isEmpty());
        compare.run();
        assertTrue(arena.obstruction(left, right).isEmpty());
        a.performCommand("ab stop");
        assertEquals(Material.CRACKED_STONE_BRICKS, low.getType());
        assertEquals(low.getType(), high.getType());
        compare.run();
        assertTrue(arena.obstruction(left, right).isPresent());
    }

    @Test
    void recoveryRestoresOnlyNamedBrokenBricksAndPreservesLaterExternalEdits() {
        var plugin = practice(player("Bravo"));
        var arena = plugin.arena;
        var world = arena.world();
        var top = world.getBlockAt(-7, Terrain.BASE + 1, -2);
        var base = world.getBlockAt(-7, Terrain.BASE, -2);
        var other = world.getBlockAt(-6, Terrain.BASE, -2);
        for (var b : java.util.List.of(top, base, other)) b.setType(Material.CRACKED_STONE_BRICKS);
        var p = new Vec(-6.5, 1.5, -1.5);
        assertTrue(arena.breach(p));
        assertTrue(arena.breach(p.up(-1)));
        assertFalse(arena.breach(p.add(1, -1, 0)));
        base.setType(Material.GOLD_BLOCK);
        TerrainLedger.repair(top.getChunk(), ignored -> false);
        assertEquals(Material.CRACKED_STONE_BRICKS, top.getType());
        assertEquals(Material.GOLD_BLOCK, base.getType());
        assertEquals(Material.CRACKED_STONE_BRICKS, other.getType());
        a.performCommand("ab stop");
        assertEquals(Material.GOLD_BLOCK, base.getType());
    }

    @Test
    void shrinkEngineReturnsAnExistingCustomScaleToItsPlayer() {
        var scale = a.getAttribute(Attribute.SCALE);
        scale.setBaseValue(1.16);
        practice(null);
        assertEquals(1, scale.getBaseValue(), 1e-6);
        a.performCommand("ab give P34");
        server.getScheduler().performTicks(2);
        assertEquals(.75, scale.getBaseValue(), 1e-6);
        a.performCommand("ab stop");
        assertEquals(1.16, scale.getBaseValue(), 1e-6);
    }

    @Test
    void iceWallPlacementUsesTheCurrentPlayerSizeAndNeverIntersectsItsBody() {
        var plugin = practice(null);
        var field = plugin.arena;
        var owner = plugin.live(a);
        var direction = new Vec(0, 0, 1);
        var at = new Vec(.5, 0, 2.5);
        owner.pose(new Vec(.5, 0, 1.74), direction, Vec.ZERO, true, false, false, 1.62);
        assertFalse(field.iceWall(at, direction, 20, 16));
        a.performCommand("ab give P34");
        owner.pose(new Vec(.5, 0, 1.79), direction, Vec.ZERO, true, false, false, 1.215);
        assertFalse(field.iceWall(at, direction, 20, 16));
        owner.pose(new Vec(.5, 0, 1.74), direction, Vec.ZERO, true, false, false, 1.215);
        assertTrue(field.iceWall(at, direction, 20, 16));
    }

    @Test
    void iceWallAndSnowTrailHaveIndependentLifetimes() {
        var plugin = practice(player("Bravo"));
        var w = a.getWorld();
        var underWall = w.getBlockAt(0, Terrain.BASE - 1, 2);
        var besideWall = w.getBlockAt(0, Terrain.BASE - 1, 1);
        underWall.setType(Terrain.block(0, -1, 2));
        besideWall.setType(Terrain.block(0, -1, 1));
        var wall = w.getBlockAt(0, Terrain.BASE, 2);
        Vec target = new Vec(.5, 0, 2.5);
        assertTrue(plugin.arena.iceWall(target, new Vec(0, 0, 1), 20, 16));
        Runnable thaw = plugin.arena.coverGround(plugin.live(a), Augment.P13, target.up(.02), 1.1);
        assertEquals(Material.BLUE_ICE, wall.getType());
        assertEquals(Terrain.block(0, -1, 2), underWall.getType());
        assertEquals(Material.ICE, besideWall.getType());
        TerrainLedger.repair(wall.getChunk(), plugin.arena::ownsTerrain);
        server.getScheduler().performTicks(20);
        assertTrue(wall.isEmpty());
        assertEquals(Material.ICE, besideWall.getType());
        thaw.run();
        assertEquals(Terrain.block(0, -1, 1), besideWall.getType());
    }

    private static int packed(org.bukkit.block.Block block) {
        return (block.getY() << 8) | ((block.getX() & 15) << 4) | (block.getZ() & 15);
    }

    @Test
    void chunkRecoveryRestoresOnlyMarkedIceAndRespectsLaterChanges() {
        var w = a.getWorld();
        var floor = w.getBlockAt(-2, Terrain.BASE - 1, -10);
        var changed = w.getBlockAt(-1, Terrain.BASE - 1, -10);
        var untouched = w.getBlockAt(-3, Terrain.BASE - 1, -10);
        floor.setType(Material.POLISHED_ANDESITE);
        changed.setType(Material.STONE);
        untouched.setType(Material.ICE);
        for (var old : java.util.List.of(floor, changed)) {
            var key = new NamespacedKey("augmentbrawl", "ice-floor-" + packed(old));
            old.getChunk()
                    .getPersistentDataContainer()
                    .set(
                            key,
                            org.bukkit.persistence.PersistentDataType.STRING,
                            old.getBlockData().getAsString());
            old.setType(Material.ICE);
        }
        changed.setType(Material.GOLD_BLOCK);
        TerrainLedger.repair(floor.getChunk(), b -> false);
        assertEquals(Material.POLISHED_ANDESITE, floor.getType());
        assertEquals(Material.GOLD_BLOCK, changed.getType());
        assertEquals(Material.ICE, untouched.getType());
        floor.setType(Material.ICE);
        TerrainLedger.repair(floor.getChunk(), b -> false);
        assertEquals(Material.ICE, floor.getType());
    }

    @Test
    void iceIsReversibleEvenIfChunkWasSaved() {
        var w = a.getWorld();
        var first = w.getBlockAt(-2, Terrain.BASE, -10);
        var second = w.getBlockAt(-1, Terrain.BASE, -10);
        var existing = w.getBlockAt(-3, Terrain.BASE, -10);
        existing.setType(Material.BLUE_ICE);
        first.getChunk()
                .getPersistentDataContainer()
                .set(
                        new NamespacedKey("augmentbrawl", "ice-v1"),
                        org.bukkit.persistence.PersistentDataType.INTEGER_ARRAY,
                        new int[] {packed(first), packed(second)});
        first.setType(Material.BLUE_ICE);
        second.setType(Material.BLUE_ICE);
        assertEquals(Material.BLUE_ICE, first.getType());
        TerrainLedger.repair(first.getChunk(), first::equals);
        assertEquals(Material.BLUE_ICE, first.getType());
        assertTrue(second.getType().isAir());
        TerrainLedger.repair(first.getChunk(), b -> false);
        assertTrue(first.getType().isAir());
        assertEquals(Material.BLUE_ICE, existing.getType());
    }

    @Test
    void emergencyStopRemovesWallAndRestoresPlayer() {
        var b = player("Bravo");
        var plugin = practice(b);
        var field = a.getWorld();
        a.teleport(new Location(field, 0, Terrain.BASE, 0));
        b.teleport(new Location(field, -5, Terrain.BASE, -5));
        a.performCommand("ab give G30");
        var swap = new PlayerSwapHandItemsEvent(a, null, null);
        server.getPluginManager().callEvent(swap);
        for (int x = -1; x <= 1; x++)
            for (int h = 0; h < 2; h++)
                assertEquals(Material.BLUE_ICE, field.getBlockAt(x, Terrain.BASE + h, 7).getType());
        server.getPluginManager().disablePlugin(plugin);
        for (int x = -1; x <= 1; x++)
            for (int h = 0; h < 2; h++)
                assertTrue(field.getBlockAt(x, Terrain.BASE + h, 7).isEmpty());
        assertNotSame(field, a.getWorld());
        assertNotSame(field, b.getWorld());
        assertFalse(plugin.journal.saved(a));
        assertFalse(plugin.journal.saved(b));
    }

    @Test
    void nativeBorderShrinksInArenaAndResetsWithoutTouchingLobby() {
        var plugin = MockBukkit.load(AugmentBrawl.class);
        var world = server.addSimpleWorld("shrinking");
        var lobby = a.getWorld().getWorldBorder();
        double initial = lobby.getSize();
        var port = new PaperArena(plugin, world, null);
        var border = world.getWorldBorder();
        for (int width : new int[] {32, 48, 64, 80}) {
            port.startBorder(width, 0);
            assertEquals(width, border.getSize(), .01);
            assertEquals(0, border.getCenter().getX(), .01);
            assertEquals(0, border.getCenter().getZ(), .01);
        }
        port.startBorder(32, 1200);
        assertEquals(0, border.getDamageAmount());
        server.getScheduler().performTicks(600);
        assertEquals(19, border.getSize(), .15);
        assertEquals(border.getSize(), port.borderWidth(12));
        server.getScheduler().performTicks(600);
        assertEquals(6, border.getSize(), .15);
        port.clearRound();
        assertEquals(32, border.getSize(), .001);
        assertEquals(initial, lobby.getSize());
    }

    @Test
    void unlimitedArrowsBeforeAndAfterRewindAndInventoryRestoredOnStop() {
        var inv = a.getInventory();
        inv.setItem(1, new ItemStack(Material.BOW));
        inv.setItem(17, new ItemStack(Material.ARROW, 7));
        var b = player("Bravo");
        var plugin = practice(b);
        a.teleport(new Location(a.getWorld(), 0, Terrain.BASE, 0));
        b.teleport(new Location(a.getWorld(), 0, Terrain.BASE, 2));
        server.getScheduler().performTicks(1);
        inv.setHeldItemSlot(1);
        for (int shot = 0; shot < 3; shot++) {
            if (shot == 1) {
                a.performCommand("ab give P11");
                assertTrue(plugin.live(a).has(Augment.P11));
            }
            var bow = inv.getItemInMainHand();
            assertEquals(Material.BOW, bow.getType());
            assertEquals(1, bow.getEnchantmentLevel(org.bukkit.enchantments.Enchantment.INFINITY));
            var arrow = inv.getItem(17);
            assertEquals(Material.ARROW, arrow.getType());
            assertEquals(1, arrow.getAmount());
            var projectile = a.getWorld().spawn(a.getEyeLocation(), org.bukkit.entity.Arrow.class);
            var event =
                    new org.bukkit.event.entity.EntityShootBowEvent(
                            a,
                            bow,
                            arrow,
                            projectile,
                            org.bukkit.inventory.EquipmentSlot.HAND,
                            1f,
                            false);
            server.getPluginManager().callEvent(event);
            assertTrue(event.isCancelled());
            projectile.remove();
            assertEquals(1, plugin.game.battle().flights().size());
            double before = plugin.live(b).hp();
            server.getScheduler().performTicks(20);
            assertEquals(0, plugin.game.battle().flights().size());
            assertEquals(shot == 0 ? 12 : 18.6, before - plugin.live(b).hp(), .001);
            assertEquals(new ItemStack(Material.ARROW), inv.getItem(17));
        }
        a.performCommand("ab stop");
        assertEquals(new ItemStack(Material.BOW), inv.getItem(1));
        assertEquals(new ItemStack(Material.ARROW, 7), inv.getItem(17));
    }

    @Test
    void settingsArePersonalInLobbyAndMidFightAndPersistAfterStop() {
        var b = player("Bravo");
        var plugin = practice(b);
        b.performCommand("ab list");
        assertEquals(
                Material.NOTE_BLOCK, b.getOpenInventory().getTopInventory().getItem(47).getType());
        click(b, 47);
        server.getScheduler().performTicks(1);
        assertTrue(Feedback.reduced(b));
        assertFalse(Feedback.reduced(a));
        var event =
                new InventoryClickEvent(
                        b.getOpenInventory(),
                        InventoryType.SlotType.CONTAINER,
                        47,
                        ClickType.RIGHT,
                        InventoryAction.PICKUP_HALF);
        server.getPluginManager().callEvent(event);
        assertTrue(event.isCancelled());
        server.getScheduler().performTicks(1);
        assertEquals(50, Feedback.volume(b));
        assertEquals(100, Feedback.volume(a));
        a.performCommand("ab stop");
        assertNull(plugin.game);
        b.performCommand("ab");
        assertEquals(
                Material.NOTE_BLOCK, b.getOpenInventory().getTopInventory().getItem(40).getType());
        assertTrue(Feedback.reduced(b));
        assertEquals(50, Feedback.volume(b));
        click(b, 40);
        server.getScheduler().performTicks(1);
        assertFalse(Feedback.reduced(b));
    }

    @Test
    void overheadBarsRespectViewersWallsAndCleanup() {
        var b = player("Bravo");
        var app = practice(b);
        var world = a.getWorld();
        a.teleport(new Location(world, .5, Terrain.BASE, .5));
        b.teleport(new Location(world, .5, Terrain.BASE, 2.5));
        server.getScheduler().performTicks(2);
        var labels = world.getEntitiesByClass(org.bukkit.entity.TextDisplay.class);
        assertEquals(2, labels.size());
        var target =
                labels.stream().filter(e -> e.getLocation().getZ() > 1).findFirst().orElseThrow();
        assertTrue(a.canSee(target));
        assertFalse(b.canSee(target));
        assertFalse(target.isPersistent());
        assertFalse(target.isSeeThrough());
        assertEquals(org.bukkit.entity.Display.Billboard.CENTER, target.getBillboard());
        assertTrue(app.game.battle().combat().swing(app.live(a), app.live(b), 1));
        server.getScheduler().performTicks(1);
        var meter = app.arena.bars.meter(app.live(b), app.game.now(), 24);
        assertEquals(102, meter.hp());
        assertTrue(meter.trailing() > 0);
        assertEquals(meter.overhead(), target.text());
        server.getScheduler().performTicks(9);
        assertEquals(0, app.arena.bars.meter(app.live(b), app.game.now(), 24).trailing());
        a.teleport(new Location(world, 10.5, Terrain.BASE, 1.5));
        b.teleport(new Location(world, 14.5, Terrain.BASE, 1.5));
        server.getScheduler().performTicks(2);
        assertFalse(a.canSee(target));
        b.performCommand("ab leave");
        server.getScheduler().performTicks(2);
        assertTrue(world.getEntitiesByClass(org.bukkit.entity.TextDisplay.class).isEmpty());
        a.performCommand("ab stop");
    }

    @Test
    void practiceDummyHasAVisibleBarAndNoSelfBar() {
        var plugin = practice(null);
        var dummy =
                a.getWorld()
                        .getEntitiesByClass(org.bukkit.entity.Mannequin.class)
                        .iterator()
                        .next();
        var at = dummy.getLocation();
        a.teleport(at.clone().add(.3, 0, 0));
        server.getScheduler().performTicks(1);
        var labels = a.getWorld().getEntitiesByClass(org.bukkit.entity.TextDisplay.class);
        assertEquals(1, labels.stream().filter(a::canSee).count());
        var bar = labels.stream().filter(a::canSee).findFirst().orElseThrow();
        assertEquals(at.getX(), bar.getLocation().getX(), .01);
        a.performCommand("ab stop");
        assertFalse(bar.isValid());
    }

    @Test
    void snowRefillMovesToTheNewCardWithoutKeepingAStalePracticeTimer() {
        var app = practice(null);
        var f = app.live(a);
        var text =
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        assertTrue(app.game.battle().flights().snow(f));
        assertTrue(text.serialize(app.hud.line(f)).contains("❄1(5초)"));
        a.performCommand("ab give S26");
        assertEquals(3, f.snow());
        assertEquals(0, f.snowIn(app.game.now()));
        assertTrue(app.game.battle().flights().snow(f));
        assertEquals(80, app.hud.timers(f).getFirst().ticks());
        assertFalse(text.serialize(app.hud.line(f)).contains("❄2("));
        a.performCommand("ab stop");
    }

    @Test
    void ownedCardRefreshesItsDeadlineButCatalogAndEquipmentStayUnchanged() {
        var app = practice(null);
        a.performCommand("ab give P29");
        a.performCommand("ab give P17");
        var text =
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        a.performCommand("ab list");
        var window = a.getOpenInventory().getTopInventory();
        assertTrue(
                window.getItem(10).lore().stream()
                        .map(text::serialize)
                        .anyMatch(line -> line.contains("3초 남음")));
        assertEquals(
                2,
                window.getItem(11).lore().stream()
                        .map(text::serialize)
                        .filter(line -> line.contains("준비"))
                        .count());
        server.getScheduler().performTicks(22);
        assertSame(window, a.getOpenInventory().getTopInventory());
        assertTrue(
                window.getItem(10).lore().stream()
                        .map(text::serialize)
                        .anyMatch(line -> line.contains("2초 남음")));
        server.getScheduler().performTicks(40);
        assertTrue(
                window.getItem(10).lore().stream()
                        .map(text::serialize)
                        .anyMatch(line -> line.contains("준비")));
        for (int i = 3; i <= 7; i++) {
            var item = a.getInventory().getItem(i);
            assertTrue(item == null || item.getType().isAir());
        }
        app.menus.cards(a, false, 2);
        var catalog = a.getOpenInventory().getTopInventory();
        server.getScheduler().performTicks(4);
        assertTrue(
                catalog.getItem(37).lore().stream()
                        .map(text::serialize)
                        .noneMatch(line -> line.contains("쿨타임  ·")));
        a.performCommand("ab stop");
    }

    @Test
    void actionBarKeepsExactHealthSkillsAndChargesAlongsideHearts() {
        var b = player("Bravo");
        var app = practice(b);
        b.performCommand("ab give P01");
        // Practice grants require admin permission.
        a.performCommand("ab give Bravo P01");
        a.performCommand("ab give Bravo S10");
        a.performCommand("ab give Bravo S30");
        a.performCommand("ab give Bravo P29");
        var f = app.live(b);
        assertEquals(159, f.maxHealth());
        var text =
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        String line = text.serialize(app.hud.line(f));
        assertTrue(line.contains("♥".repeat(10) + " 159/159"), line);
        assertTrue(
                line.contains("❄2")
                        && line.contains("↑1")
                        && line.contains("[F]")
                        && line.contains("[⇧F]"));
        a.teleport(new Location(a.getWorld(), .5, Terrain.BASE, .5));
        b.teleport(new Location(b.getWorld(), .5, Terrain.BASE, 2.5));
        server.getScheduler().performTicks(1);
        assertTrue(app.game.battle().combat().swing(app.live(a), f, 1));
        assertTrue(text.serialize(app.hud.line(f)).contains("147/159"));
        assertEquals(1, app.arena.bars.meter(f, app.game.now(), 10).trailing());
        server.getScheduler().performTicks(10);
        assertEquals(0, app.arena.bars.meter(f, app.game.now(), 10).trailing());
        a.performCommand("ab stop");
    }

    @Test
    void deathAndRespawnReplaceTheBarWithoutCarryingDamageForward() {
        var app = practice(null);
        var w = a.getWorld();
        var dummy = w.getEntitiesByClass(org.bukkit.entity.Mannequin.class).iterator().next();
        var target = app.game.player(app.arena.target(dummy));
        var here = dummy.getLocation().add(.4, 0, 0);
        a.teleport(here);
        server.getScheduler().performTicks(2);
        var old =
                w.getEntitiesByClass(org.bukkit.entity.TextDisplay.class).stream()
                        .filter(a::canSee)
                        .findFirst()
                        .orElseThrow();
        for (int i = 0; i < 9; i++) {
            assertTrue(app.game.battle().combat().swing(app.live(a), target, 1));
            if (target.alive()) server.getScheduler().performTicks(5);
        }
        assertFalse(target.alive());
        assertFalse(old.isValid());
        assertEquals(1, w.getEntitiesByClass(org.bukkit.entity.TextDisplay.class).size());
        server.getScheduler().performTicks(61);
        assertTrue(target.alive());
        assertEquals(2, w.getEntitiesByClass(org.bukkit.entity.TextDisplay.class).size());
        var meter = app.arena.bars.meter(target, app.game.now(), 24);
        assertEquals(24, meter.filled());
        assertEquals(0, meter.trailing());
        a.performCommand("ab stop");
        assertTrue(w.getEntitiesByClass(org.bukkit.entity.TextDisplay.class).isEmpty());
    }
}
