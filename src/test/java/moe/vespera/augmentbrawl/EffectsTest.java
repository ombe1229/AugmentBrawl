package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.core.Arena.*;
import static moe.vespera.augmentbrawl.core.Augment.*;

import static org.junit.jupiter.api.Assertions.*;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.*;
import org.junit.jupiter.api.*;
import org.mockbukkit.mockbukkit.*;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.*;

/** Capture what an individual client would be sent, including positions and dust colors. */
class EffectsTest {
    private ServerMock server;
    private ArenaMock world;
    private Game game;
    private PaperArena arena;
    private Listener a, b;

    record Point(Particle particle, Vec pos, int color) {}

    record Note(String sound, float gain, Vec pos, SoundCategory category) {}

    static final class Listener extends PlayerMock {
        final List<Point> points = new ArrayList<>();
        final List<Note> notes = new ArrayList<>();
        final List<Particle.Trail> streaks = new ArrayList<>();
        final List<Material> fragments = new ArrayList<>();
        int particleCount;
        float hurtYaw;

        Listener(ServerMock server, String name) {
            super(server, name);
        }

        @Override
        public <T> void spawnParticle(
                Particle type,
                double x,
                double y,
                double z,
                int count,
                double dx,
                double dy,
                double dz,
                double speed,
                T data) {
            assertTrue(Double.isFinite(x + y + z));
            assertTrue(count > 0 && count <= 40);
            if (data == null) assertEquals(Void.class, type.getDataType(), type.toString());
            else assertTrue(type.getDataType().isInstance(data));
            particleCount += count;
            if (data instanceof Particle.Trail t) {
                assertSame(getWorld(), t.getTarget().getWorld());
                assertTrue(t.getDuration() > 0 && t.getDuration() <= 16);
                assertTrue(
                        Double.isFinite(
                                t.getTarget().getX()
                                        + t.getTarget().getY()
                                        + t.getTarget().getZ()));
                streaks.add(t);
            }
            if (data instanceof org.bukkit.block.data.BlockData d) fragments.add(d.getMaterial());
            int color = data instanceof Particle.DustOptions d ? d.getColor().asRGB() : -1;
            points.add(new Point(type, new Vec(x, y - Terrain.BASE, z), color));
        }

        @Override
        public void playSound(Location pos, String key, float gain, float pitch) {
            playSound(pos, key, SoundCategory.MASTER, gain, pitch);
        }

        @Override
        public void playSound(
                Location pos, String key, SoundCategory category, float gain, float pitch) {
            assertSame(getWorld(), pos.getWorld());
            assertTrue(gain > 0 && gain <= 1);
            assertTrue(pitch >= .5 && pitch <= 2);
            notes.add(new Note(key, gain, Kit.feet(pos), category));
        }

        @Override
        public void playHurtAnimation(float yaw) {
            hurtYaw = yaw;
        }

        void clearFrame() {
            points.clear();
            notes.clear();
            streaks.clear();
            fragments.clear();
            particleCount = 0;
        }

        boolean heard(String key) {
            return notes.stream().anyMatch(n -> n.sound.equals(key));
        }
    }

    Listener join(String name) {
        var p = new Listener(server, name);
        server.addPlayer(p);
        p.teleport(new Location(world, 0, Terrain.BASE, 0));
        p.clearFrame();
        return p;
    }

    @BeforeEach
    void open() {
        server = MockBukkit.mock(new PackServerMock());
        world = new ArenaMock(server);
        var plugin = MockBukkit.load(AugmentBrawl.class);
        a = join("Alpha");
        b = join("Bravo");
        arena = new PaperArena(plugin, world, null);
        plugin.arena = arena;
        bind(List.of(a, b));
    }

    void bind(List<Listener> players) {
        List<Game.Seat> seats = new ArrayList<>();
        for (Listener p : players)
            seats.add(new Game.Seat(p.getUniqueId(), p.getName(), seats.size() + 1));
        game =
                new Game(
                        new Rules().set(Option.COUNTDOWN, 20),
                        new Tuning(),
                        seats,
                        arena,
                        1,
                        false);
        arena.bind(game);
    }

    @AfterEach
    void close() {
        MockBukkit.unmock();
    }

    @Test
    void crescentAndCutsRespectTheShooterAndLowDensityMode() {
        var owner = game.player(a.getUniqueId());
        owner.pose(Vec.ZERO, new Vec(0, 0, 1), Vec.ZERO, true, false, false, 1.62);
        Vec point = owner.eye().add(0, 0, 5);
        arena.signal(owner, G34, point);
        assertTrue(a.points.isEmpty());
        assertEquals(8, b.points.size());
        assertTrue(b.points.stream().allMatch(p -> p.pos.distance(point) < .29));

        Feedback.toggle(b);
        game.tick();
        b.clearFrame();
        arena.signal(owner, G34, point);
        assertEquals(1, b.points.size());
        for (int n = 1; n <= 3; n++) {
            game.tick();
            a.clearFrame();
            b.clearFrame();
            arena.slashes(point, n);
            assertEquals(n, a.streaks.size());
            assertEquals(List.of(Material.REDSTONE_BLOCK), a.fragments);
            assertTrue(b.streaks.isEmpty() && b.fragments.isEmpty());
            assertEquals(n, b.points.size());
        }
    }

    @Test
    void personalisedGainAndDensityKeepTheTelegraphVisible() {
        assertTrue(b.performCommand("ab fx"));
        assertTrue(b.performCommand("ab sound 25"));
        assertTrue(Feedback.reduced(b));
        assertEquals(25, Feedback.volume(b));
        assertEquals(100, Feedback.volume(a));
        assertFalse(Feedback.reduced(a));
        b.performCommand("ab sound -5");
        b.performCommand("ab sound 101");
        assertEquals(25, Feedback.volume(b));
        b.clearFrame();
        arena.cue(Cue.WARN, Vec.ZERO);
        arena.ring(G17, Vec.ZERO, 2);
        assertTrue(a.points.size() > b.points.size());
        assertTrue(b.points.size() >= 5);
        assertTrue(b.heard("block.note_block.bit"));
        assertEquals(a.notes.getFirst().gain * .25, b.notes.getFirst().gain, .0001);
        b.performCommand("ab sound 0");
        game.tick();
        b.clearFrame();
        arena.cue(Cue.STRIKE, Vec.ZERO);
        Feedback.acquired(b, P14);
        Feedback.phase(b, game);
        assertTrue(b.notes.isEmpty());
        assertTrue(b.points.stream().anyMatch(point -> point.pos.y() > 3));
    }

    @Test
    void soundOncePerZoneAndOnlyArenaParticipantsHearIt() {
        Listener outside = join("Outside");
        arena.ring(P30, Vec.ZERO, 4);
        assertEquals(1, a.notes.size());
        assertTrue(
                a.points.stream().anyMatch(p -> Math.abs(p.pos.horizontal().length() - 4) < .01));
        assertTrue(a.points.stream().anyMatch(p -> p.pos.horizontal().length() < 2));
        assertTrue(outside.points.isEmpty() && outside.notes.isEmpty());
        game.leave(b.getUniqueId());
        b.clearFrame();
        arena.cue(Cue.JUMP, Vec.ZERO);
        assertTrue(b.points.isEmpty() && b.notes.isEmpty());
        a.clearFrame();
        for (int i = 0; i < 8; i++) {
            game.tick();
            arena.pulse(P30, Vec.ZERO, 4);
        }
        assertTrue(a.notes.isEmpty());
        assertFalse(a.points.isEmpty());
        a.clearFrame();
        arena.cue(Cue.WARN, new Vec(70, 0, 0));
        assertTrue(a.points.isEmpty() && a.notes.isEmpty());
    }

    @Test
    void impactWavesExpandAndRiseOnlyDuringTheRoundInFullDetail() {
        Feedback.toggle(b);
        arena.cue(Cue.PHOENIX, new Vec(0, .9, 0));
        arena.cue(Cue.JUMP, Vec.ZERO);
        a.clearFrame();
        b.clearFrame();
        for (int i = 0; i < 8; i++) {
            game.tick();
            arena.tick();
        }
        assertTrue(a.points.stream().anyMatch(point -> point.pos.y() > 3.2));
        assertTrue(a.points.stream().anyMatch(point -> point.pos.horizontal().length() > 1.3));
        assertTrue(b.points.isEmpty());
        assertTrue(a.notes.isEmpty() && b.notes.isEmpty());
        a.clearFrame();
        game.tick();
        arena.tick();
        assertTrue(a.points.isEmpty());
        arena.cue(Cue.RESPAWN, Vec.ZERO);
        arena.clearRound();
        a.clearFrame();
        for (int i = 0; i < 8; i++) {
            game.tick();
            arena.tick();
        }
        assertTrue(a.points.isEmpty());
    }

    @Test
    void groundAndProjectilesHaveDistinctTrailsWithoutRepeatingTheOpeningSound() {
        arena.ring(G28, Vec.ZERO, .92);
        assertTrue(a.points.stream().anyMatch(pt -> pt.particle == Particle.FALLING_HONEY));
        assertTrue(a.heard("block.honey_block.slide"));
        a.clearFrame();
        for (int i = 0; i < 15; i++) game.tick();
        arena.pulse(G28, Vec.ZERO, .92);
        assertTrue(a.notes.isEmpty());
        arena.ring(P19, Vec.ZERO, 3);
        assertTrue(a.points.stream().anyMatch(pt -> pt.particle == Particle.CRIMSON_SPORE));
        assertTrue(
                a.points.stream()
                        .anyMatch(pt -> Math.abs(pt.pos.horizontal().length() - 3) < .001));
        game.tick();
        a.clearFrame();
        arena.trail(null, Model.SNOW, Vec.ZERO, new Vec(1.5, 0, 0));
        assertTrue(a.points.stream().anyMatch(pt -> pt.particle == Particle.SNOWFLAKE));
        assertTrue(a.points.stream().filter(pt -> pt.particle == Particle.DUST).count() >= 3);
    }

    @Test
    void feedbackIsBoundedForSixteenPlayersAndResets() {
        List<Listener> listeners = new ArrayList<>(List.of(a, b));
        for (int i = 2; i < 16; i++) listeners.add(join("Player" + i));
        bind(listeners);
        Feedback.toggle(b);
        int sounds = 0;
        for (int i = 0; i < 40; i++) {
            for (var p : listeners) p.clearFrame();
            for (int j = 0; j < 16; j++) {
                arena.cue(Cue.CRITICAL, Vec.ZERO);
                arena.cue(Cue.HEAL, Vec.ZERO);
                arena.cue(Cue.SHIELD, Vec.ZERO);
                arena.cue(Cue.JUMP, Vec.ZERO);
                arena.trail(null, Model.SNOW, Vec.ZERO, new Vec(1, 0, 0));
            }
            arena.cue(Cue.WARN, Vec.ZERO);
            arena.ring(G17, Vec.ZERO, 2);
            arena.tick();
            for (var p : listeners) {
                assertTrue(p.points.size() <= (p == b ? 32 : 64));
                assertTrue(p.particleCount <= (p == b ? 96 : 320));
                assertTrue(
                        p.points.stream()
                                .anyMatch(point -> point.particle == Particle.ELECTRIC_SPARK));
                assertTrue(p.notes.size() <= 3);
            }
            sounds += a.notes.size();
            game.tick();
        }
        assertTrue(sounds > 0 && sounds <= 26);
        arena.clearRound();
        a.clearFrame();
        arena.cue(Cue.WARN, Vec.ZERO);
        assertEquals(1, a.notes.size());
    }

    @Test
    void muzzleIsClearOnlyForTheShooterEvenAtTheSameCoordinates() {
        var shooter = game.player(a.getUniqueId());
        var other = game.player(b.getUniqueId());
        Vec forward = new Vec(0, 0, 1);
        for (var f : List.of(shooter, other))
            f.pose(Vec.ZERO, forward, Vec.ZERO, true, false, false, 1.62);
        var origin = shooter.eye();
        for (var skill : List.of(P31, P25, G32)) {
            game.tick();
            a.clearFrame();
            b.clearFrame();
            arena.launch(shooter, skill, origin, origin.add(forward.times(1.25)));
            assertTrue(a.points.isEmpty(), skill.name());
            assertFalse(b.points.isEmpty(), skill.name());
            if (skill == P31) assertTrue(a.heard("entity.arrow.shoot"));
            if (skill == G32) assertTrue(a.heard("entity.player.attack.sweep"));
            game.tick();
            a.clearFrame();
            b.clearFrame();
            arena.launch(other, skill, origin, origin.add(forward.times(1.25)));
            assertFalse(a.points.isEmpty(), skill.name());
            assertTrue(b.points.isEmpty(), skill.name());
        }
    }

    @Test
    void currentAimClipsOnlyOwnTrailsAndKeepsOuterEdgesAndHazards() {
        var f = game.player(a.getUniqueId());
        f.pose(Vec.ZERO, new Vec(0, 0, 1), Vec.ZERO, true, true, false, 1.3);
        Vec eye = f.eye();
        var sight = new ShotSight(eye, f.aim());
        Vec near = eye.add(0, 0, 2.5);
        Vec far = eye.add(0, 0, 6);
        for (var model :
                List.of(
                        Model.ARROW,
                        Model.ROCKET,
                        Model.SNOW,
                        Model.PEARL,
                        Model.SHARD,
                        Model.BLADE,
                        Model.RAIN_ARROW,
                        Model.RAIN_ROCKET)) {
            game.tick();
            a.clearFrame();
            b.clearFrame();
            arena.trail(f, model, near, far);
            assertFalse(b.points.isEmpty(), model.name());
            assertTrue(a.points.size() < b.points.size(), model.name());
            assertTrue(a.points.stream().noneMatch(p -> sight.covers(p.pos(), 0)), model.name());
            if (model == Model.BLADE) assertFalse(a.points.isEmpty());
        }
        for (boolean returning : List.of(true, false)) {
            game.tick();
            a.clearFrame();
            b.clearFrame();
            arena.arrowTrail(f, returning ? far : near, returning ? near : far, returning);
            assertTrue(a.points.isEmpty());
            assertFalse(b.points.isEmpty());
        }
        game.tick();
        a.clearFrame();
        b.clearFrame();
        // Turning the camera makes the same projectile visible again.
        f.pose(Vec.ZERO, new Vec(1, 0, 0), Vec.ZERO, true, true, false, 1.3);
        arena.arrowTrail(f, near, far, false);
        assertEquals(b.points, a.points);
        assertFalse(a.points.isEmpty());
        f.pose(Vec.ZERO, new Vec(0, 0, 1), Vec.ZERO, true, true, false, 1.3);
        for (var hazard : List.of(G17, G31)) {
            game.tick();
            a.clearFrame();
            b.clearFrame();
            arena.trail(f, Model.ARROW, eye, near);
            assertTrue(a.points.isEmpty());
            b.clearFrame();
            game.tick();
            arena.ring(hazard, near, 2);
            assertFalse(a.points.isEmpty());
            assertEquals(b.points, a.points);
        }
    }

    @Test
    void ownFlashBecomesPeripheralWhileIncomingFireworksAreUnaffected() {
        var shooter = game.player(a.getUniqueId());
        shooter.pose(Vec.ZERO, new Vec(0, 0, 1), Vec.ZERO, true, false, false, 1.62);
        var fx = new Effects(world, game);
        var plugin = server.getPluginManager().getPlugin("AugmentBrawl");
        b.performCommand("ab fx");
        a.clearFrame();
        b.clearFrame();
        Vec blast = shooter.eye().add(0, 0, 8);
        var sight = new ShotSight(shooter.eye(), shooter.aim());
        fx.firework(shooter, blast, false, plugin, () -> fail("no full-size blast in own scope"));
        assertTrue(a.heard("entity.firework_rocket.blast"));
        assertTrue(a.points.stream().noneMatch(p -> sight.covers(p.pos(), 0)));
        assertTrue(a.points.stream().anyMatch(p -> p.pos().x() > 0));
        assertTrue(a.points.stream().anyMatch(p -> p.pos().x() < 0));
        assertTrue(b.points.stream().anyMatch(p -> p.particle() == Particle.FIREWORK));
        game.tick();
        a.clearFrame();
        var calls = new java.util.concurrent.atomic.AtomicInteger();
        fx.firework(
                shooter,
                blast.add(6, 0, 0),
                false,
                plugin,
                () -> {
                    calls.incrementAndGet();
                    return null;
                });
        assertEquals(1, calls.get());
        assertTrue(a.points.stream().anyMatch(p -> p.particle() == Particle.FIREWORK));
        a.performCommand("ab sound 0");
        a.performCommand("ab fx");
        game.tick();
        a.clearFrame();
        fx.firework(shooter, blast, true, plugin, () -> fail("muted native blast"));
        assertTrue(a.notes.isEmpty());
        assertTrue(a.points.isEmpty());
    }

    @Test
    void projectileFilterCannotSpillOntoWarningsOrSpendReservedBudget() {
        var f = game.player(a.getUniqueId());
        f.pose(Vec.ZERO, new Vec(0, 0, 1), Vec.ZERO, true, false, false, 1.62);
        var audience = new EffectAudience(world, game);
        Vec at = f.eye().add(0, 0, 5);
        int[] available = {0};
        audience.near(
                f,
                at,
                10,
                v -> {
                    int room = v.room(false);
                    for (int i = 0; i < 50; i++) v.particles(at, Particle.CRIT, 4, .12, .01, false);
                    if (v.room(false) == room) available[0]++;
                    v.streak(at.add(-1, 0, 0), at.add(1, 0, 0), Color.RED, 3);
                });
        assertEquals(1, available[0]);
        assertTrue(a.points.isEmpty());
        assertFalse(b.points.isEmpty());
        audience.near(
                f,
                at,
                10,
                v -> v.warning(() -> v.particles(at, Particle.ELECTRIC_SPARK, 2, .1, 0, true)));
        assertTrue(a.points.stream().anyMatch(p -> p.particle() == Particle.ELECTRIC_SPARK));
        audience.only(a, v -> v.particles(at, Particle.CRIT, 1, 0, 0, false));
        assertTrue(a.points.stream().anyMatch(p -> p.particle() == Particle.CRIT));
    }

    @Test
    void everyCueAndEffectUsesValidParticles() {
        for (Cue cue : Cue.values()) {
            game.tick();
            a.clearFrame();
            arena.cue(cue, Vec.ZERO);
            assertFalse(a.points.isEmpty(), cue.name());
        }
        for (var skill :
                List.of(
                        S16, P08, P12, G21, P18, P23, P30, P19, G13, G20, G22, P17, S29, G25, P13,
                        G28, G31)) {
            game.tick();
            a.clearFrame();
            arena.ring(skill, Vec.ZERO, 3);
            assertFalse(a.points.isEmpty(), skill.name());
        }
        var fx = new Effects(world, game);
        for (var skill :
                List.of(
                        P15, P09, G24, S30, P29, S25, P22, G21, P12, G28, S09, S13, P18, P06, P25,
                        G13, G20, P28, G32, P31)) {
            game.tick();
            a.clearFrame();
            fx.link(skill, Vec.ZERO, new Vec(5, 0, 0));
            assertFalse(a.points.isEmpty(), skill.name());
        }
        for (var model : Model.values()) {
            game.tick();
            a.clearFrame();
            fx.companion(model, Vec.ZERO);
            fx.trail(null, model, Vec.ZERO, new Vec(2, 0, 0));
            assertFalse(a.points.isEmpty(), model.name());
        }
        a.clearFrame();
        arena.arrowTrail(null, Vec.ZERO, new Vec(3, 0, 0), false);
        arena.arrowTrail(null, new Vec(3, 0, 0), Vec.ZERO, true);
        assertEquals(Ui.MINT, a.points.getFirst().color);
        assertEquals(Ui.LILAC, a.points.getLast().color);
    }

    @Test
    void rocketsRespectVolumeAndReducedEffectsWithoutSpawningANativeEntity() {
        var fx = new Effects(world, game);
        var plugin = server.getPluginManager().getPlugin("AugmentBrawl");
        a.performCommand("ab sound 0");
        b.performCommand("ab fx");
        b.performCommand("ab sound 25");
        a.clearFrame();
        b.clearFrame();
        fx.firework(null, Vec.ZERO, false, plugin, () -> fail("native blast bypasses volume"));
        assertTrue(a.notes.isEmpty());
        assertTrue(b.heard("entity.firework_rocket.blast"));
        assertEquals(.13, b.notes.getFirst().gain, .001);
        for (Listener listener : List.of(a, b)) {
            assertTrue(listener.points.stream().anyMatch(pt -> pt.particle == Particle.FIREWORK));
        }
        assertFalse(a.streaks.isEmpty());
        assertTrue(b.streaks.isEmpty());
        game.tick();
        a.performCommand("ab sound 100");
        a.clearFrame();
        fx.firework(null, Vec.ZERO, true, plugin, () -> null);
        assertTrue(a.points.stream().anyMatch(pt -> pt.particle == Particle.FIREWORK));
        assertTrue(a.heard("entity.firework_rocket.blast"));
    }

    @Test
    void privateCardsFaceThePlayerAndDistinguishAllThreeGrades() {
        a.teleport(new Location(world, 3, Terrain.BASE, 1, 46, -78));
        int[] expected = {4, 6, 8};
        int i = 0;
        for (var id : List.of(S05, G03, P03)) {
            game.tick();
            a.clearFrame();
            arena.acquired(a, id);
            assertEquals(expected[i++], a.streaks.size());
            var eye = a.getEyeLocation();
            for (var trail : a.streaks) {
                var delta = trail.getTarget().toVector().subtract(eye.toVector());
                assertEquals(2.15, delta.dot(eye.getDirection()), .0001);
            }
            assertFalse(a.notes.isEmpty());
            assertTrue(b.points.isEmpty() && b.notes.isEmpty());
        }
        Feedback.toggle(a);
        game.tick();
        a.clearFrame();
        arena.acquired(a, P03);
        assertTrue(a.points.isEmpty());
        assertTrue(a.heard("block.amethyst_block.resonate"));
    }

    @Test
    void nativeTrailsChipsAndWingTipsUseTheArenaHeightAndRespectReducedEffects() {
        Feedback.toggle(b);
        Vec p = new Vec(0, .9, 4);
        arena.cue(Cue.PHOENIX, p);
        assertTrue(a.streaks.stream().anyMatch(t -> t.getTarget().getX() > 2.4));
        assertTrue(a.streaks.stream().anyMatch(t -> t.getTarget().getX() < -2.4));
        assertTrue(a.streaks.stream().anyMatch(t -> t.getTarget().getY() > Terrain.BASE + 2.8));
        assertTrue(b.streaks.isEmpty());
        assertTrue(b.points.stream().anyMatch(pt -> pt.particle == Particle.TOTEM_OF_UNDYING));
        game.tick();
        arena.cue(Cue.BREAK, p);
        arena.cue(Cue.ORE, p);
        assertTrue(a.fragments.contains(Material.LIGHT_BLUE_STAINED_GLASS));
        assertTrue(a.fragments.contains(Material.DIAMOND_ORE));
        assertTrue(b.fragments.isEmpty());
        game.tick();
        a.clearFrame();
        arena.link(P22, p, p.up(1));
        assertEquals(2, a.streaks.size());
        assertTrue(
                a.streaks.stream()
                        .allMatch(t -> Math.abs(t.getTarget().getY() - Terrain.BASE - 1.9) < .09));
    }

    @Test
    void projectilesSpiralAroundTheDirectionOfFlightIncludingVerticalShots() {
        Feedback.toggle(b);
        for (Vec end : List.of(new Vec(0, 3, 0), new Vec(3, 0, 0), new Vec(0, -3, 0))) {
            game.tick();
            a.clearFrame();
            b.clearFrame();
            arena.arrowTrail(null, Vec.ZERO, end, true);
            assertTrue(
                    a.points.stream()
                            .anyMatch(
                                    pt ->
                                            pt.particle == Particle.DUST_COLOR_TRANSITION
                                                    && Math.abs(
                                                                    pt.pos
                                                                                    .minus(
                                                                                            end.unit()
                                                                                                    .times(
                                                                                                            pt
                                                                                                                    .pos
                                                                                                                    .dot(
                                                                                                                            end
                                                                                                                                    .unit())))
                                                                                    .length()
                                                                            - .24)
                                                            < .001));
            assertTrue(b.points.stream().allMatch(pt -> pt.particle == Particle.DUST));
            assertFalse(b.points.isEmpty());
        }
    }

    @Test
    void eachCompanionLeavesAnAccentWithoutReplayingItsSummonSound() {
        Feedback.toggle(b);
        var effects = new Effects(world, game);
        for (Model m : List.of(Model.BEE, Model.GOLEM, Model.WOLF, Model.SLIME)) {
            a.clearFrame();
            b.clearFrame();
            for (int t = 0; t < 6; t++) {
                game.tick();
                effects.companionStep(1, m, Vec.ZERO, new Vec(1, 0, 0));
            }
            assertFalse(a.points.isEmpty(), m.name());
            assertTrue(a.notes.isEmpty() && b.notes.isEmpty());
            assertTrue(b.points.isEmpty());
        }
    }

    @Test
    void crowdedBurstsStillLeaveBothPacketAndParticleRoomForLightning() {
        Feedback.toggle(b);
        for (int i = 0; i < 20; i++) arena.cue(Cue.PHOENIX, Vec.ZERO);
        arena.cue(Cue.WARN, Vec.ZERO);
        arena.ring(G17, Vec.ZERO, 2);
        for (var listener : List.of(a, b)) {
            assertTrue(listener.points.size() <= (listener == b ? 32 : 64));
            assertTrue(listener.particleCount <= (listener == b ? 96 : 320));
            assertTrue(
                    listener.points.stream()
                            .anyMatch(pt -> pt.particle == Particle.ELECTRIC_SPARK));
            assertTrue(
                    listener.points.stream()
                                    .filter(
                                            pt ->
                                                    pt.color == Ui.GOLD
                                                            && Math.abs(
                                                                            pt.pos
                                                                                            .horizontal()
                                                                                            .length()
                                                                                    - 2)
                                                                    < .001)
                                    .count()
                            >= 4);
        }
    }

    @Test
    void meteorAndStompUseDifferentMaterialsAndRespectTheRadius() {
        Feedback.toggle(b);
        arena.ring(S16, Vec.ZERO, 2);
        assertTrue(a.fragments.contains(Material.STONE));
        assertTrue(
                a.streaks.stream()
                        .allMatch(t -> Kit.feet(t.getTarget()).horizontal().length() <= 2.001));
        game.tick();
        a.clearFrame();
        arena.ring(P08, Vec.ZERO, 4);
        assertTrue(a.fragments.contains(Material.MAGMA_BLOCK));
        assertTrue(
                a.streaks.stream()
                        .anyMatch(t -> Kit.feet(t.getTarget()).horizontal().length() > 3.5));
        for (var listener : List.of(a, b)) {
            assertTrue(
                    listener.points.stream()
                            .anyMatch(pt -> Math.abs(pt.pos.horizontal().length() - 4) < .001));
            assertTrue(listener.points.stream().noneMatch(pt -> pt.particle == Particle.EXPLOSION));
        }
        assertTrue(b.fragments.isEmpty() && b.streaks.isEmpty());
    }

    @Test
    void phaseAccentsReachOnlyPresentPlayersAndMutedWinnersStillSeeTheirFireworks() {
        var outsider = join("Outsider");
        var quiet = join("Muted");
        var reduced = join("Minimal");
        Feedback.volume(quiet, 0);
        Feedback.toggle(reduced);
        var participants = List.of(a, b, quiet, reduced);
        var seats =
                participants.stream()
                        .map(p -> new Game.Seat(p.getUniqueId(), p.getName(), p == b ? 2 : 1))
                        .toList();
        var rules =
                new Rules()
                        .set(Option.COUNTDOWN, 1)
                        .set(Option.FIRST_PICKS, 1)
                        .set(Option.ROUND_SECONDS, 10)
                        .set(Option.ROUNDS, 1)
                        .set(Option.SILVER, 100)
                        .set(Option.GOLD, 0)
                        .set(Option.PRISM, 0);
        var tuning = new Tuning();
        for (var id : Augment.values()) tuning.enable(id, id == S01);
        game = new Game(rules, tuning, seats, arena, 10, true);
        arena.bind(game);
        for (int i = 0; i < 20; i++) game.tick();
        for (var seat : seats) assertTrue(game.draft(seat.id()).pick(0));
        game.tick();
        arena.tick();
        assertEquals(Game.Phase.FIGHT, game.phase());
        assertTrue(a.streaks.stream().anyMatch(t -> t.getColor().asRGB() == 0xA4FFDE));
        participants.forEach(Listener::clearFrame);
        for (int i = 0; i < 200; i++) game.tick();
        assertEquals(Game.Phase.ROUND_END, game.phase());
        arena.tick();
        assertFalse(a.streaks.isEmpty());
        participants.forEach(Listener::clearFrame);
        for (int i = 0; i < 60; i++) game.tick();
        assertEquals(Game.Phase.OVERTIME, game.phase());
        arena.tick();
        assertTrue(a.streaks.stream().anyMatch(t -> t.getColor().asRGB() == 0xFFD37A));
        game.leave(b.getUniqueId());
        participants.forEach(Listener::clearFrame);
        game.tick();
        arena.tick();
        assertEquals(Game.Phase.RESULT, game.phase());
        for (int i = 0; i < 41; i++) {
            game.tick();
            arena.tick();
        }
        for (Listener p : List.of(a, quiet))
            assertEquals(
                    3, p.points.stream().filter(pt -> pt.particle == Particle.FIREWORK).count());
        assertTrue(a.heard("entity.firework_rocket.twinkle"));
        assertTrue(quiet.notes.isEmpty());
        assertTrue(outsider.points.isEmpty() && outsider.notes.isEmpty());
        assertTrue(reduced.points.isEmpty() && b.points.isEmpty());
        assertTrue(world.getEntitiesByClass(org.bukkit.entity.Firework.class).isEmpty());
    }

    @Test
    void warnEvenOverlappingFields() {
        Feedback.toggle(b);
        for (int i = 0; i < 16; i++) arena.pulse(P30, Vec.ZERO, 4);
        arena.cue(Cue.WARN, Vec.ZERO);
        arena.ring(G17, Vec.ZERO, 2);
        for (Listener p : List.of(a, b)) {
            assertTrue(p.points.stream().anyMatch(pt -> pt.particle == Particle.ELECTRIC_SPARK));
            assertTrue(p.points.stream().filter(pt -> pt.color == Ui.GOLD).count() >= 4);
            assertTrue(p.points.size() <= (p == b ? 32 : 64));
        }
    }

    @Test
    void oneSharedVisualBoltOnlyForNearbyFullEffectsPlayers() {
        var reduced = join("Reduced");
        var muted = join("Muted");
        var quiet = join("Quiet");
        var far = join("Far");
        var outside = join("Outside");
        bind(List.of(a, b, reduced, muted, quiet, far));
        Feedback.toggle(reduced);
        Feedback.volume(muted, 0);
        Feedback.volume(quiet, 25);
        far.teleport(new Location(world, 70, Terrain.BASE, 0));
        var at = new Vec(1.25, 3, -2.75);
        arena.cue(Cue.STRIKE, at);
        assertEquals(1, world.bolts.size());
        var bolt = world.bolts.getFirst();
        assertTrue(bolt.isEffect());
        assertFalse(bolt.isVisibleByDefault());
        assertEquals(0, bolt.getFlashCount());
        assertEquals(at, Kit.feet(bolt.getLocation()));
        assertTrue(a.canSee(bolt) && b.canSee(bolt));
        for (var p : List.of(reduced, muted, quiet, far, outside)) assertFalse(p.canSee(bolt));
        assertTrue(reduced.heard("entity.lightning_bolt.impact"));
        assertTrue(quiet.heard("entity.lightning_bolt.impact"));
        assertTrue(muted.notes.isEmpty());
        assertTrue(muted.points.stream().anyMatch(pt -> pt.particle == Particle.ELECTRIC_SPARK));
        assertTrue(outside.points.isEmpty() && far.points.isEmpty());
        arena.cue(Cue.STRIKE, at);
        assertEquals(1, world.bolts.size());
        for (int i = 0; i < 6; i++) game.tick();
        arena.cue(Cue.STRIKE, at);
        assertEquals(2, world.bolts.size());
        arena.clearRound();
        assertTrue(world.bolts.stream().noneMatch(org.bukkit.entity.Entity::isValid));
    }

    @Test
    void noNativeFlashWhenEveryoneOptsOutOrWhenRenderingChainLinks() {
        Feedback.toggle(a);
        Feedback.volume(b, 0);
        arena.cue(Cue.STRIKE, Vec.ZERO);
        assertTrue(world.bolts.isEmpty());
        Feedback.toggle(a);
        game.tick();
        a.clearFrame();
        arena.link(P15, Vec.ZERO, new Vec(4, 1, 0));
        assertTrue(
                a.points.stream()
                        .anyMatch(pt -> pt.particle == Particle.ELECTRIC_SPARK && pt.pos.x() == 2));
        assertTrue(world.bolts.isEmpty());
    }

    @Test
    void swordHitsDistinguishChargeAndSprintAndAreAudibleNearTheFight() {
        var nearby = join("Charlie");
        var distant = join("Delta");
        var outside = join("Outside");
        var seats =
                List.of(
                        new Game.Seat(a.getUniqueId(), a.getName(), 1),
                        new Game.Seat(b.getUniqueId(), b.getName(), 2),
                        new Game.Seat(nearby.getUniqueId(), nearby.getName(), 3),
                        new Game.Seat(distant.getUniqueId(), distant.getName(), 4));
        var rules =
                new Rules()
                        .set(Option.COUNTDOWN, 1)
                        .set(Option.FIRST_PICKS, 1)
                        .set(Option.SILVER, 100)
                        .set(Option.GOLD, 0)
                        .set(Option.PRISM, 0);
        var tuning = new Tuning();
        for (var id : Augment.values()) tuning.enable(id, id == S01);
        game = new Game(rules, tuning, seats, arena, 19, false);
        arena.bind(game);
        for (int i = 0; i < 20; i++) game.tick();
        for (var seat : seats) assertTrue(game.draft(seat.id()).pick(0));
        game.tick();
        assertTrue(game.fighting());

        var attacker = game.player(a.getUniqueId());
        var victim = game.player(b.getUniqueId());
        Vec origin = new Vec(-2, 0, 0);
        a.teleport(new Location(world, -2, Terrain.BASE, 0));
        b.teleport(new Location(world, 0, Terrain.BASE, 0, 0, 0));
        nearby.teleport(new Location(world, 4, Terrain.BASE, 3));
        distant.teleport(new Location(world, 20, Terrain.BASE, 0));
        victim.pose(Vec.ZERO, new Vec(0, 0, 1), Vec.ZERO, true, false, false, 1.62);
        Feedback.volume(nearby, 50);
        for (var p : List.of(a, b, nearby, distant, outside)) p.clearFrame();

        attacker.pose(origin, new Vec(1, 0, 0), Vec.ZERO, true, false, false, 1.62);
        double before = victim.hp();
        assertTrue(game.battle().combat().swing(attacker, victim, .25));
        assertEquals(before - 3, victim.hp(), .001);
        assertTrue(a.heard("entity.player.attack.weak"));
        assertTrue(b.heard("entity.player.hurt"));
        assertEquals(90, b.hurtYaw, .001);
        assertTrue(
                nearby.notes.contains(
                        new Note("entity.player.attack.weak", .5f, origin, SoundCategory.PLAYERS)));
        Note hurt =
                nearby.notes.stream()
                        .filter(n -> n.sound().equals("entity.player.hurt"))
                        .findFirst()
                        .orElseThrow();
        assertEquals(.4f, hurt.gain(), .0001);
        assertEquals(Vec.ZERO, hurt.pos());
        assertEquals(SoundCategory.PLAYERS, hurt.category());
        assertTrue(distant.notes.isEmpty());
        assertTrue(outside.notes.isEmpty());

        for (int i = 0; i < 6; i++) game.tick();
        attacker.pose(origin, new Vec(1, 0, 0), Vec.ZERO, true, false, true, 1.62);
        assertTrue(game.battle().combat().swing(attacker, victim, 1));
        assertTrue(a.heard("entity.player.attack.knockback"));
    }

    @Test
    void actualHitsUseTheRightSoundAndLightningWaitsForTheWarnedTick() {
        var t = new Tuning();
        for (var id : Augment.values()) t.enable(id, id == S01);
        var r =
                new Rules()
                        .set(Option.COUNTDOWN, 1)
                        .set(Option.SILVER, 100)
                        .set(Option.GOLD, 0)
                        .set(Option.PRISM, 0)
                        .set(Option.FIRST_PICKS, 1);
        var seats =
                List.of(
                        new Game.Seat(a.getUniqueId(), a.getName(), 1),
                        new Game.Seat(b.getUniqueId(), b.getName(), 2));
        game = new Game(r, t, seats, arena, 2, true);
        arena.bind(game);
        for (int i = 0; i < 20; i++) game.tick();
        for (var seat : seats) assertTrue(game.draft(seat.id()).pick(0));
        game.tick();
        assertTrue(game.fighting());
        Fighter f = game.player(a.getUniqueId()), enemy = game.player(b.getUniqueId());
        assertTrue(game.grant(f.id(), G17));
        a.teleport(new Location(world, 0, Terrain.BASE, 0));
        b.teleport(new Location(world, 0, Terrain.BASE, 2));
        f.pose(Vec.ZERO, new Vec(0, 0, 1), Vec.ZERO, true, false, false, 1.62);
        enemy.pose(new Vec(0, 0, 2), new Vec(0, 0, -1), Vec.ZERO, true, false, false, 1.62);
        a.clearFrame();
        b.clearFrame();
        for (int i = 0; i < 3; i++) {
            if (i > 0) for (int j = 0; j < 6; j++) game.tick();
            assertTrue(game.battle().combat().swing(f, enemy, 1));
        }
        assertTrue(a.heard("entity.player.attack.strong"));
        assertTrue(b.heard("entity.player.hurt"));
        assertTrue(b.heard("block.note_block.bit"));
        assertEquals(78, enemy.hp(), .001);
        for (int i = 1; i < t.ticks(G17, "delay"); i++) game.tick();
        assertTrue(world.bolts.isEmpty());
        game.tick();
        assertEquals(1, world.bolts.size());
        assertEquals(new Vec(0, 0, 2), Kit.feet(world.bolts.getFirst().getLocation()));
        assertFalse(a.heard("entity.lightning_bolt.impact"));
        assertFalse(a.heard("entity.arrow.hit_player"));
        assertEquals(68, enemy.hp(), .001);
        assertTrue(game.grant(f.id(), P11));
        game.battle().flights().bow(f, 1);
        for (int j = 0; j < 5 + t.ticks(P11, "delay"); j++) game.tick();
        assertTrue(a.heard("entity.arrow.hit_player"));
        assertTrue(a.heard("item.trident.return"));
        assertTrue(a.heard("block.amethyst_block.hit"));
        assertEquals(49.4, enemy.hp(), .001);
    }
}
