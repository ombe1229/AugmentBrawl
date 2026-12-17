package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.Ui.*;

import moe.vespera.augmentbrawl.core.*;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

final class PaperArena implements Arena {
    private final World world;
    private final Plugin plugin;
    private Location strikeAt;
    private Firework stagingRocket;
    private final Set<LightningStrike> bolts = new HashSet<>();
    private final UUID dummy;
    private final Visuals visual;
    final HealthBars bars;
    private final Map<Block, Integer> walls = new HashMap<>();
    private final CollisionGrid collisions = new CollisionGrid();
    final GroundEffects ground;
    private final List<Map<String, Object>> trace = new ArrayList<>();
    private List<Vec> spawns;
    private double roundWidth;
    private Game game;
    private Effects effects;

    PaperArena(Plugin plugin, World world, UUID dummy) {
        this.world = world;
        this.plugin = plugin;
        this.dummy = dummy;
        visual = new Visuals(plugin, world);
        ground = new GroundEffects(world);
        bars = new HealthBars(plugin, this);
    }

    void bind(Game game) {
        this.game = game;
        effects = new Effects(world, game);
        spawns = Terrain.spots(game.rules().diameter(game.players().size()) * .5);
    }

    World world() {
        return world;
    }

    UUID target(Entity e) {
        return visual.target(e);
    }

    List<Map<String, Object>> trace() {
        return List.copyOf(trace);
    }

    static Player player(Fighter f) {
        return f.present() ? Bukkit.getPlayer(f.id()) : null;
    }

    void each(Consumer<Player> action) {
        for (Fighter f : game.players()) {
            Player p = player(f);
            if (p != null) action.accept(p);
        }
    }

    @Override
    public boolean solid(Vec pos) {
        return collisions.solid(
                (int) Math.floor(pos.x()), (int) Math.floor(pos.y()), (int) Math.floor(pos.z()));
    }

    @Override
    public Optional<Vec> obstruction(Vec start, Vec end) {
        // Match Arena's sample positions exactly. Only Paper's solidity is constant per block.
        Vec delta = end.minus(start);
        int steps = Math.max(1, (int) Math.ceil(delta.length() / .15));
        int lastX = 0, lastY = 0, lastZ = 0;
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / steps;
            double px = start.x() + delta.x() * t;
            double py = start.y() + delta.y() * t;
            double pz = start.z() + delta.z() * t;
            int x = (int) Math.floor(px), y = (int) Math.floor(py), z = (int) Math.floor(pz);
            if (i > 1 && x == lastX && y == lastY && z == lastZ) continue;
            if (collisions.solid(x, y, z)) return Optional.of(new Vec(px, py, pz));
            lastX = x;
            lastY = y;
            lastZ = z;
        }
        return Optional.empty();
    }

    @Override
    public boolean breach(Vec pos) {
        int x = (int) Math.floor(pos.x()),
                y = (int) Math.floor(pos.y()),
                z = (int) Math.floor(pos.z());
        if (Terrain.block(x, y, z) != Material.CRACKED_STONE_BRICKS) return false;
        Block cell = world.getBlockAt(x, Terrain.BASE + y, z);
        if (!ground.breach(cell)) return false;
        collisions.open(cell);
        if (effects != null) effects.signal(null, Augment.P32, new Vec(x + .5, y + .5, z + .5));
        return true;
    }

    @Override
    public void signal(Fighter f, Augment id, Vec at) {
        if (effects != null) effects.signal(f, id, at);
    }

    @Override
    public void slashes(Vec at, int marks) {
        if (effects != null) effects.slashes(at, marks);
    }

    @Override
    public List<Vec> spawnPoints(double radius) {
        return Math.abs(radius * 2 - game.rules().diameter(game.players().size())) < .01
                ? spawns
                : Arena.super.spawnPoints(radius);
    }

    private void tp(Player p, Location point) {
        p.setFallDistance(0);
        if (!p.teleport(point))
            throw new IllegalStateException(p.getName() + "님의 전장 이동을 완료할 수 없습니다.");
    }

    void spectate(Player p) {
        p.closeInventory();
        p.setGameMode(GameMode.SPECTATOR);
        Location view = visual.loc(new Vec(.5, 10, .5));
        view.setPitch(52);
        tp(p, view);
    }

    @Override
    public boolean selectsCards(Fighter f) {
        return !f.id().equals(dummy);
    }

    @Override
    public void automaticPick(Fighter f, Augment chosen) {
        Player p = player(f);
        if (p != null && chosen != null) {
            acquired(p, chosen);
            p.sendMessage(txt("시간 종료  ·  " + chosen.title + " 자동 선택", chosen.grade.rgb));
        }
    }

    void acquired(Player player, Augment chosen) {
        Feedback.acquired(player, chosen);
        effects.acquired(player, chosen);
    }

    @Override
    public void enter(Fighter f, Vec pos, boolean respawn) {
        if (f.id().equals(dummy)) {
            visual.mannequin(f);
            return;
        }
        Player p = player(f);
        if (p == null) return;
        p.closeInventory();
        tp(p, visual.loc(pos).setDirection(Kit.vector(f.aim())));
        Kit.equip(p, f, game.rules());
        if (respawn) cue(Cue.RESPAWN, pos);
    }

    @Override
    public void warp(Fighter f, Vec pos) {
        Player p = player(f);
        if (p != null) tp(p, visual.loc(pos).setDirection(Kit.vector(f.aim())));
    }

    @Override
    public void velocity(Fighter f, Vec v, Motion motion) {
        Player p = player(f);
        if (p == null) return;
        Vector value = Kit.vector(v), before = p.getVelocity();
        switch (motion) {
            case ADD -> value.add(before);
            case HORIZONTAL -> value.setY(before.getY());
            case VERTICAL -> value.setX(before.getX()).setZ(before.getZ());
            default -> {}
        }
        Vec from = Kit.feet(p.getLocation());
        Vec allowed =
                Arena.constrain(
                        from, from.add(Kit.vector(value)), world.getWorldBorder().getSize() * .5);
        p.setVelocity(Kit.vector(allowed.minus(from)));
    }

    @Override
    public void down(Fighter f, Fighter killer, List<Fighter> helpers, boolean overtime) {
        bars.remove(f);
        cue(Cue.DOWN, f.pos());
        visual.deleteMannequin(f);
        Player finisher = killer == null ? null : player(killer);
        if (finisher != null) Feedback.play(finisher, "entity.experience_orb.pickup", .65f, 1.72f);
        for (Fighter helper : helpers) {
            Player ally = player(helper);
            if (ally != null) Feedback.play(ally, "block.note_block.chime", .38f, 1.26f);
        }
        Player p = player(f);
        if (p != null) {
            p.closeInventory();
            p.setGameMode(GameMode.SPECTATOR);
            Feedback.play(p, "entity.player.death", .65f, 1.05f);
        }
        String names = helpers.stream().map(Fighter::name).collect(Collectors.joining(", "));
        message(
                (killer == null ? "경계" : killer.name())
                        + "  ›  "
                        + f.name()
                        + (overtime ? " 탈락" : names.isEmpty() ? " 처치" : "  ·  도움 " + names));
    }

    @Override
    public void hit(
            Fighter source,
            Fighter victim,
            Combat.Hit h,
            double absorbed,
            double lost,
            boolean crit) {
        bars.damage(victim, lost, game.now());
        Player target = player(victim);
        if (target != null && lost > 0) {
            Vec incoming = h.origin().minus(victim.pos()).horizontal();
            float yaw = 0;
            if (h.swordStrike() != null && incoming.length() > .001) {
                double relative =
                        Math.toDegrees(Math.atan2(-incoming.x(), incoming.z()))
                                - target.getLocation().getYaw();
                yaw = (float) ((relative % 360 + 360) % 360);
            }
            target.playHurtAnimation(yaw);
        }
        Player from = source == null ? null : player(source);
        effects.hit(from, target, h, victim.pos(), lost, crit);
        if (from != null && victim.id().equals(dummy))
            from.sendMessage(
                    txt("연습 상대  −" + number(lost) + "  ·  남은 체력 " + number(victim.hp()), GOLD));
        if (game.rules().get(Option.TRACE) == 1)
            trace.add(
                    Map.of(
                            "tick",
                            game.now(),
                            "round",
                            game.round(),
                            "source",
                            source == null ? "border" : source.id().toString(),
                            "victim",
                            victim.id().toString(),
                            "cause",
                            h.skill() == null ? h.type().name() : h.skill().name(),
                            "absorbed",
                            absorbed,
                            "damage",
                            lost,
                            "crit",
                            crit));
    }

    @Override
    public void model(long key, Model type, Vec p, Vec dir) {
        if (visual.move(key, type, p, dir)) {
            switch (type) {
                case SLIME, GOLEM, WOLF, BEE -> effects.companion(type, p);
                default -> {}
            }
        } else effects.companionStep(key, type, p, dir);
    }

    @Override
    public void arrowTrail(Fighter shooter, Vec from, Vec to, boolean returning) {
        effects.arrowTrail(shooter, from, to, returning);
    }

    @Override
    public void trail(Fighter shooter, Model model, Vec from, Vec to) {
        effects.trail(shooter, model, from, to);
    }

    @Override
    public void launch(Fighter shooter, Augment skill, Vec from, Vec to) {
        effects.launch(shooter, skill, from, to);
    }

    @Override
    public void link(Augment skill, Vec from, Vec to) {
        effects.link(skill, from, to);
    }

    @Override
    public void hide(long key) {
        visual.hide(key);
    }

    boolean cosmetic(Projectile projectile) {
        return stagingRocket == projectile;
    }

    @Override
    public void firework(Fighter shooter, Vec at, boolean rain) {
        effects.firework(shooter, at, rain, plugin, () -> makeRocket(at, rain));
    }

    private Firework makeRocket(Vec at, boolean rain) {
        // Only this short-lived entity may pass our normal arena projectile filter.
        // The client sees an explosion event. The server never detonates the firework.
        try {
            return world.spawn(
                    visual.loc(at),
                    Firework.class,
                    rocket -> {
                        stagingRocket = rocket;
                        rocket.setVisibleByDefault(false);
                        rocket.setPersistent(false);
                        rocket.setSilent(true);
                        rocket.setGravity(false);
                        var meta = rocket.getFireworkMeta();
                        meta.clearEffects();
                        meta.addEffect(
                                FireworkEffect.builder()
                                        .with(FireworkEffect.Type.BALL)
                                        .withColor(
                                                Color.fromRGB(rain ? 0xffcd48 : 0xff547c),
                                                Color.fromRGB(0xfff2b0))
                                        .withFade(Color.fromRGB(rain ? 0xff5628 : 0x955cfa))
                                        .build());
                        rocket.setFireworkMeta(meta);
                    });
        } finally {
            stagingRocket = null;
        }
    }

    // Paper fires LightningStrikeEvent before the bolt starts tracking clients.
    void prepareBolt(LightningStrike bolt) {
        if (strikeAt == null
                || !bolt.isEffect()
                || bolt.getWorld() != world
                || strikeAt.distanceSquared(bolt.getLocation()) > 1e-6) return;
        bolt.setVisibleByDefault(false);
        bolt.setFlashCount(0);
    }

    private LightningStrike strike(Vec p) {
        strikeAt = visual.loc(p);
        try {
            LightningStrike bolt = world.strikeLightningEffect(strikeAt);
            if (!bolt.isValid()) return null;
            bolts.add(bolt);
            return bolt;
        } finally {
            strikeAt = null;
        }
    }

    @Override
    public void cue(Cue type, Vec p) {
        if (type == Cue.STRIKE) effects.strike(p, plugin, () -> strike(p));
        else effects.shotCue(null, type, p);
    }

    @Override
    public void shotCue(Fighter shooter, Cue type, Vec p) {
        effects.shotCue(shooter, type, p);
    }

    @Override
    public void ring(Augment a, Vec p, double r) {
        effects.ring(a, p, r, true);
    }

    @Override
    public void pulse(Augment a, Vec p, double r) {
        effects.ring(a, p, r, false);
    }

    @Override
    public void mark(Fighter f, Fighter target, int ticks) {
        visual.mark(game, f, target, ticks);
    }

    @Override
    public void startBorder(double width, int shrinkTicks) {
        roundWidth = width;
        WorldBorder border = world.getWorldBorder();
        border.setCenter(0, 0);
        border.setDamageAmount(0); // The arena's HP and phoenix rules handle border damage.
        border.setWarningDistance(2);
        border.setWarningTimeTicks(60);
        border.setSize(width);
        if (shrinkTicks > 0) border.changeSize(Arena.FINAL_WIDTH, shrinkTicks);
    }

    @Override
    public double borderWidth(double simulatedWidth) {
        return world.getWorldBorder().getSize();
    }

    @Override
    public void message(String text) {
        each(p -> tell(p, text));
    }

    @Override
    public boolean iceWall(Vec pos, Vec facing, int duration, double limit) {
        boolean alongZ = Math.abs(facing.x()) > Math.abs(facing.z());
        List<Block> plan = new ArrayList<>();
        int centerX = (int) Math.floor(pos.x()), centerZ = (int) Math.floor(pos.z());
        int y = (int) Math.round(pos.y());
        for (int i = -1; i <= 1; i++) {
            int x = centerX + (alongZ ? 0 : i), z = centerZ + (alongZ ? i : 0);
            if (!new Vec(x + .5, y, z + .5).inside(limit - .49)) return false;
            for (Fighter f : game.players())
                if (f.alive()
                        && Math.abs(f.pos().x() - x - .5) < .51 + f.bodyRadius()
                        && Math.abs(f.pos().z() - z - .5) < .51 + f.bodyRadius()
                        && f.pos().y() + f.bodyHeight() > y
                        && f.pos().y() < y + 2) return false;
            for (int dy = 0; dy < 2; dy++) {
                Block block = world.getBlockAt(x, Terrain.BASE + y + dy, z);
                if ((!block.isEmpty() && !ground.bush(block)) || walls.containsKey(block))
                    return false;
                plan.add(block);
            }
        }
        for (Block b : plan) {
            walls.put(b, game.now() + duration);
            collisions.setWall(b, true);
            ground.wall(b);
        }
        cue(Cue.ICE_WALL, pos);
        return true;
    }

    boolean ownsTerrain(Block b) {
        return ground.owns(b);
    }

    @Override
    public Runnable coverGround(Fighter owner, Augment skill, Vec center, double radius) {
        return ground.cover(owner, skill, center, radius);
    }

    void tick() {
        bolts.removeIf(b -> !b.isValid());
        effects.tick();
        visual.tick(game.now());
        bars.tick(game);
        walls.entrySet()
                .removeIf(
                        e -> {
                            if (game.now() < e.getValue()) return false;
                            ground.meltWall(e.getKey());
                            collisions.setWall(e.getKey(), false);
                            return true;
                        });
    }

    @Override
    public void clearRound() {
        if (roundWidth > 0) world.getWorldBorder().setSize(roundWidth);
        bolts.forEach(Entity::remove);
        bolts.clear();
        visual.clear();
        bars.clear();
        if (effects != null) effects.clear();
        ground.clear();
        walls.clear();
        collisions.clearRound();
    }
}
