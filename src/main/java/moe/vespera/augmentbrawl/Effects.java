package moe.vespera.augmentbrawl;

import static moe.vespera.augmentbrawl.EffectShapes.*;
import static moe.vespera.augmentbrawl.Ui.*;
import static moe.vespera.augmentbrawl.core.Arena.*;
import static moe.vespera.augmentbrawl.core.Augment.*;

import moe.vespera.augmentbrawl.EffectAudience.View;
import moe.vespera.augmentbrawl.core.*;

import org.bukkit.*;
import org.bukkit.Particle.DustOptions;
import org.bukkit.entity.Firework;
import org.bukkit.entity.LightningStrike;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.function.Supplier;

/** Combat visuals have no additional damage or terrain effects. */
final class Effects {
    private final EffectAudience audience;
    private final Game game;
    private final RoundEffects round;
    private final ArrayDeque<Wave> waves = new ArrayDeque<>();

    private record Wave(
            Fighter shooter, Vec at, int start, double radius, double height, DustOptions color) {}

    Effects(World world, Game game) {
        audience = new EffectAudience(world, game);
        this.game = game;
        round = new RoundEffects(game, audience);
    }

    void clear() {
        waves.clear();
        round.clear();
        audience.clear();
    }

    private static DustOptions dust(int rgb, float size) {
        return new DustOptions(Color.fromRGB(rgb), size);
    }

    private static final DustOptions ICE = dust(0x58DFFF, 1.62f),
            LIGHT = dust(WHITE, 1.25f),
            LIFE = dust(MINT, 1.57f),
            SUN = dust(GOLD, 1.8f),
            FIRE = dust(0xFF532C, 1.86f),
            VIOLET = dust(LILAC, 1.7f),
            TWILIGHT = dust(0x8533F4, 1.92f),
            HONEY = dust(0xFFA114, 1.48f),
            PINK = dust(0xFF529A, 1.7f),
            AURORA = fade(0x87FEFF, 0x467CED, 1.48f),
            AMBER = fade(0xFFF3A3, 0xFF8535, 1.65f),
            BLOOM = fade(0xDEFF8C, MINT, 1.54f),
            EMBER = fade(0xFFDB66, 0xFF3116, 1.87f),
            LEECH = fade(0xFF3659, 0xAB1C51, 1.44f),
            ARCANE = fade(0xF4C4FF, 0x8343FF, 1.5f);

    // Short, identifiable cues. The same per-viewer budgets and shot masking as combat trails
    // apply.
    void signal(Fighter owner, Augment id, Vec p) {
        if (id == P29 || id == P12 || id == P18 || id == S03 || id == S04) {
            Player player = PaperArena.player(owner);
            if (player != null) audience.only(player, v -> signal(v, id, p));
            return;
        }
        audience.near(id == G34 || id == G31 ? owner : null, p, 22, v -> signal(v, id, p));
    }

    void slashes(Vec p, int marks) {
        // The private HUD gives the exact count even for custom thresholds.
        int count = Math.clamp(marks, 1, 5);
        audience.near(
                p,
                22,
                v -> {
                    var plane = Plane.facing(p.minus(v.position()).horizontal());
                    for (int j = 0; j < count; j++) {
                        double x = (j - (count - 1) * .5) * .23;
                        var start = p.add(plane.offset(x + .14, .33));
                        if (v.simple()) v.dot(start, LEECH, true);
                        else
                            v.streak(
                                    start, p.add(plane.offset(x - .14, -.36)), LEECH.getColor(), 5);
                    }
                    v.chips(p, Material.REDSTONE_BLOCK, 2 * count, .21, .22);
                    v.sound(
                            p,
                            "block.sweet_berry_bush.pick_berries",
                            .42f,
                            .65f + .12f * count,
                            7,
                            false);
                });
    }

    private void signal(View v, Augment id, Vec p) {
        switch (id) {
            case S02 -> v.chips(p, Material.STONE, 6, .23, .18);
            case S03 -> v.sound(p, "block.note_block.hat", .19f, 1.87f, 6, true);
            case S04 -> v.sound(p, "block.wool.step", .48f, 1.6f, 6, true);
            case S06 -> {
                circle(v, p.up(.075), .49, 9, AMBER, false);
                v.chips(p.up(.08), Material.TUFF, 8, .25, .05);
                v.sound(p, "block.stone.step", .38f, .68f, 6, false);
            }
            case S07, G06 -> {
                v.particles(p, Particle.SMALL_GUST, 2, .29, .02, false);
                if (!v.simple()) circle(v, p, .55, 7, id == S07 ? LIGHT : ICE, false);
                v.sound(p, "entity.breeze.slide", .26f, 1.6f, 8, false);
            }
            case S08 -> {
                v.particles(p.up(.35), Particle.HAPPY_VILLAGER, 4, .28, .03, false);
                v.sound(p, "block.note_block.chime", .17f, 1.5f, 16, false);
            }
            case S15 -> {
                for (int i = 0; i < (v.simple() ? 2 : 5); i++) {
                    var edge = p.add(radial(i * TAU / 5, .43));
                    v.streak(edge, edge.up(1.55), AMBER.getColor(), 5);
                }
                burst(
                        v,
                        p.up(.22),
                        Particle.SMALL_GUST,
                        2,
                        "entity.wind_charge.wind_burst",
                        .48f,
                        1.47f);
            }
            case S24, P17 -> {
                v.chips(p, Material.PRISMARINE, 10, .33, .47);
                v.sound(p, "block.amethyst_block.break", .38f, 1.3f, 8, false);
            }
            case S28 -> v.chips(p, Material.WHITE_WOOL, 9, .29, .24);
            case G19 -> {
                v.particles(p, Particle.WAX_ON, 8, .25, .12, false);
                v.sound(p, "entity.bee.pollinate", .57f, 1.68f, 4, false);
            }
            case G26 -> {
                circle(v, p.up(.11), .74, 11, ICE, true);
                v.sound(p, "item.armor.equip_chain", .45f, 1.75f, 6, false);
            }
            case G31 -> {
                circle(v, p.up(.11), .55, 8, EMBER, true);
                v.sound(p, "block.note_block.hat", .52f, 1.22f, 2, false);
            }
            case G33 -> {
                v.dot(p, LEECH, true);
                v.streak(p, p.up(-.46), LEECH.getColor(), 6);
                v.chips(p, Material.REDSTONE_BLOCK, 4, .17, .18);
            }
            case G34 -> {
                if (v.simple() || v.room(false) < 8) {
                    v.dot(p, ARCANE, true);
                    break;
                }
                // A compact crescent faces the viewer both on the arrow and above its victim.
                var plane = Plane.facing(p.minus(v.position()).horizontal());
                for (int j = -3; j <= 3; j++) {
                    double angle = Math.PI + j * .67;
                    v.dot(p.add(plane.polar(angle, .28)), Math.abs(j) == 3 ? LIGHT : ARCANE, false);
                }
                v.dot(p.add(plane.offset(-.13, 0)), VIOLET, false);
            }
            case P04 ->
                    burst(v, p.up(.21), Particle.SMALL_GUST, 3, "entity.breeze.jump", .35f, 1.75f);
            case P09 -> {
                circle(v, p.up(-.65), .54, 8, VIOLET, false);
                v.particles(p, Particle.REVERSE_PORTAL, 10, .21, .4, .034, false);
                v.sound(p, "entity.illusioner.mirror_move", .42f, 1.64f, 5, false);
            }
            case P10, P32 -> {
                v.chips(p, Material.CRACKED_STONE_BRICKS, 22, .4, .51);
                v.particles(p, Particle.SMALL_GUST, 3, .21, .023, false);
                v.sound(
                        p,
                        id == P10 ? "block.anvil.land" : "block.stone.break",
                        .59f,
                        id == P10 ? 1.57f : .83f,
                        4,
                        false);
            }
            case P12, P18 -> {
                if (id == P12) {
                    circle(v, p.up(.09), game.tuning().v(P12, "radius"), 24, BLOOM, true);
                    circle(v, p.up(.11), .54, 7, LIFE, false);
                    break;
                }
                circle(v, p.up(.11), .81, 14, AURORA, true);
                if (!v.simple()) v.particles(p.up(.26), Particle.SPLASH, 10, .38, .055, false);
                v.sound(p, "block.amethyst_block.chime", .39f, id == P12 ? 1.38f : 1.76f, 14, true);
            }
            case P23 -> {
                v.dot(p, TWILIGHT, true);
                v.dot(p.add(.15, .17, 0), ARCANE, false);
                v.dot(p.add(-.15, .17, 0), ARCANE, false);
            }
            case P29 -> {
                circle(v, p.up(.09), .36, 7, AURORA, false);
                v.dot(p.up(1.55), VIOLET, false);
                if (!v.simple())
                    for (int sign : new int[] {1, -1}) {
                        Vec foot = p.add(.15 * sign, .15, 0);
                        v.streak(foot, foot.up(1.08), AURORA.getColor(), 6);
                    }
            }
            case P30 -> {
                v.warning(() -> circle(v, p.up(.2), .6, 8, ARCANE, true));
                v.sound(p, "block.note_block.bit", .45f, 1.42f, 3, false);
            }
            default -> {}
        }
    }

    void acquired(Player player, Augment chosen) {
        round.card(player, chosen.grade);
        var f = game.player(player.getUniqueId());
        if (f != null
                && (chosen == S05 || chosen == G03 || chosen == P03)
                && f.crit() >= 1
                && f.critWithout(chosen) < 1) {
            audience.local(player, "entity.player.levelup", .38f, 1.52f, 8);
            player.sendMessage(txt("✦  치명타 확률 100% 달성", GOLD));
        }
    }

    private void wave(Vec at, double radius, double height, DustOptions color) {
        wave(null, at, radius, height, color);
    }

    private void wave(Fighter shooter, Vec at, double radius, double height, DustOptions color) {
        if (waves.size() >= 32) waves.removeFirst();
        waves.addLast(new Wave(shooter, at, game.now(), radius, height, color));
    }

    // The match clock drives four follow-up frames. Draw after the combat cues so warnings,
    // impacts and live zone edges take precedence over the decorative tail.
    void tick() {
        round.tick();
        for (var it = waves.iterator(); it.hasNext(); ) {
            Wave wave = it.next();
            int age = game.now() - wave.start();
            if (age >= 8) it.remove();
            if (age <= 0 || age > 8 || age % 2 != 0) continue;
            double progress = age / 8.0;
            double r = wave.radius() * (1 - Math.pow(1 - progress, 2));
            Vec center = wave.at().up(progress * wave.height());
            audience.near(
                    wave.shooter(),
                    center,
                    26 + r,
                    v -> {
                        if (v.simple() || v.room(false) < 4) return;
                        if (wave.height() < 1) {
                            circle(
                                    v,
                                    center,
                                    r,
                                    Math.clamp((int) (r * 6), 10, 22),
                                    wave.color(),
                                    false);
                        } else {
                            // Twin rising spirals with bright leading tips.
                            for (int arm = 0; arm < 2; arm++)
                                for (int j = 0; j < 5; j++) {
                                    double phase = progress - .035 * j;
                                    double angle = arm * Math.PI + phase * Math.PI * 2;
                                    double width =
                                            wave.radius() * (.48 + .52 * Math.sin(phase * Math.PI));
                                    Vec p =
                                            wave.at()
                                                    .add(
                                                            Math.cos(angle) * width,
                                                            phase * wave.height(),
                                                            Math.sin(angle) * width);
                                    v.dot(p, j == 0 ? LIGHT : wave.color(), false);
                                }
                        }
                    });
        }
    }

    void hit(Player from, Player victim, Combat.Hit hit, Vec target, double lost, boolean crit) {
        if (hit.skill() == G09 || hit.skill() == G19) {
            boolean bee = hit.skill() == G19;
            Vec p = target.up(bee ? 1.1 : .32);
            audience.near(
                    p,
                    22,
                    v -> {
                        v.chips(
                                p,
                                bee ? Material.HONEYCOMB_BLOCK : Material.SLIME_BLOCK,
                                16,
                                .34,
                                .24);
                        rays(v, p, 6, 1.04, .35, game.now() * .13, bee ? AMBER : BLOOM, 6);
                        burst(
                                v,
                                p,
                                bee ? Particle.WAX_ON : Particle.ITEM_SLIME,
                                8,
                                bee ? "entity.bee.sting" : "entity.slime.squish",
                                .45f,
                                1.15f);
                    });
        }
        if (hit.swordStrike() != null && lost > 0) {
            String attack =
                    crit
                            ? "entity.player.attack.crit"
                            : switch (hit.swordStrike()) {
                                case WEAK -> "entity.player.attack.weak";
                                case STRONG -> "entity.player.attack.strong";
                                case SPRINT -> "entity.player.attack.knockback";
                            };
            audience.playerSound(hit.origin(), from, victim, attack, 1, 3);
            audience.playerSound(target, from, victim, "entity.player.hurt", .8f, 4);
            if (!crit && hit.swordStrike() != Combat.SwordStrike.WEAK) {
                Vec direction = target.minus(hit.origin()).horizontal().unit();
                Vec contact = target.up(.95).minus(direction.times(.35));
                audience.near(
                        contact,
                        22,
                        v -> {
                            if (v.simple()) return;
                            if (hit.swordStrike() == Combat.SwordStrike.SPRINT)
                                v.particles(contact, Particle.SMALL_GUST, 2, .15, .035, false);
                            else v.particles(contact, Particle.SWEEP_ATTACK, 1, 0, 0, false);
                        });
            }
            return;
        }
        if (victim != null && lost > 0) audience.local(victim, "entity.player.hurt", .51f, 1, 4);
        if (hit.skill() == G24) link(hit.skill(), hit.origin().up(1), target.up(1));
        if (from == null) return;
        if (lost <= 0) audience.local(from, "item.shield.block", .33f, 1.52f, 5);
        else if (crit) audience.local(from, "entity.player.attack.crit", .58f, 1.09f, 3);
        else if (hit.type() == Combat.Type.ARROW)
            audience.local(
                    from, "entity.arrow.hit_player", .41f, hit.skill() == P11 ? 1.66f : 1.13f, 2);
        else if (hit.type() != Combat.Type.ECHO)
            audience.local(from, "block.note_block.hat", .25f, 1.5f, 6);
    }

    void arrowTrail(Fighter shooter, Vec from, Vec to, boolean returning) {
        audience.near(
                shooter,
                to,
                30,
                v -> {
                    DustOptions core = returning ? VIOLET : LIFE;
                    if (!returning) line(v, from, to, core, 7, false);
                    double spin = returning ? -2.24 : 2.24;
                    corkscrew(
                            v,
                            from,
                            to,
                            game.now() * spin,
                            spin,
                            returning ? .24 : .18,
                            4,
                            returning ? ARCANE : AURORA);
                    if (returning) {
                        if (!v.simple()) v.particles(to, Particle.END_ROD, 2, .075, .01, false);
                        line(v, from, to, core, 7, false);
                    }
                });
    }

    void trail(Fighter shooter, Model model, Vec from, Vec to) {
        audience.near(
                shooter,
                to,
                22,
                v -> {
                    if (model == Model.BLADE) {
                        blade(v, from, to);
                        return;
                    }
                    if (v.simple()) return;
                    switch (model) {
                        case ROCKET -> {
                            line(v, from, to, EMBER, 5, false);
                            v.particles(to, Particle.FIREWORK, 5, .11, .035, false);
                            v.particles(from, Particle.SMALL_FLAME, 3, .09, .02, false);
                        }
                        case RAIN_ARROW, RAIN_ROCKET -> {
                            v.streak(
                                    from,
                                    to,
                                    (model == Model.RAIN_ROCKET ? PINK : SUN).getColor(),
                                    3);
                            v.dot(to, model == Model.RAIN_ROCKET ? EMBER : LIGHT, false);
                        }
                        case ARROW -> {
                            line(v, from, to, LIGHT, 4, false);
                            if (from.distanceSq(to) > 4)
                                v.particles(to, Particle.CRIT, 3, .07, .025, false);
                        }
                        case SNOW -> {
                            line(v, from, to, ICE, 4, false);
                            v.particles(to, Particle.SNOWFLAKE, 5, .115, .018, false);
                            if (game.now() % 2 == 0)
                                v.particles(to, Particle.ITEM_SNOWBALL, 3, .11, .035, false);
                        }
                        case SHARD -> {
                            line(v, from, to, AURORA, 2, false);
                            v.dot(to, LIGHT, false);
                        }
                        case PEARL -> {
                            line(v, from, to, TWILIGHT, 4, false);
                            corkscrew(v, from, to, game.now() * 2.6, 2.6, .26, 5, ARCANE);
                            v.particles(to, Particle.REVERSE_PORTAL, 9, .16, .065, false);
                        }
                        default -> {}
                    }
                });
    }

    private void blade(View v, Vec from, Vec to) {
        Vec forward = to.minus(from).unit();
        var plane = Plane.facing(forward);
        int segments = v.simple() ? 4 : 10;
        for (int i = 0; i <= segments; i++) {
            double x = 2.0 * i / segments - 1;
            Vec tip = to.add(plane.offset(x * .93, x * .38)).minus(forward.times(.5 * x * x));
            v.dot(tip, i == segments / 2 ? LIGHT : AURORA, true);
            if (!v.simple() && i % 2 == 0)
                v.streak(tip.minus(forward.times(.7)), tip, ICE.getColor(), 3);
        }
        if (!v.simple()) v.particles(to, Particle.ELECTRIC_SPARK, 5, .17, .04, false);
    }

    void firework(Fighter shooter, Vec at, boolean rain, Plugin plugin, Supplier<Firework> create) {
        var viewers = new ArrayList<View>();
        audience.near(
                shooter,
                at,
                26,
                v -> {
                    // A native firework bursts on the client and cannot be clipped particle by
                    // particle.
                    if (v.obscuresAim(at, 1.5)) edgeSparks(v, at, rain);
                    else if (v.wantsFirework()) viewers.add(v);
                    else sparks(v, at, rain);
                });
        if (viewers.isEmpty()) return;
        Firework rocket = create.get();
        try {
            for (View view : viewers) {
                if (rocket != null && rocket.isValid()) view.showFirework(plugin, rocket);
                else sparks(view, at, rain);
            }
        } finally {
            if (rocket != null) rocket.remove();
        }
    }

    private void edgeSparks(View v, Vec at, boolean rain) {
        if (!v.simple()) {
            Plane plane = Plane.facing(at.minus(v.position().up(1.5)));
            for (int side : new int[] {-1, 1}) {
                Vec edge = at.add(plane.offset(side * (rain ? .72 : 1.04), .16));
                v.dot(edge, rain ? SUN : PINK, false);
                if (!rain)
                    v.streak(edge, at.add(plane.offset(side * 1.46, .42)), LIGHT.getColor(), 3);
            }
        }
        v.sound(at, "entity.firework_rocket.blast", .52f, rain ? 1.55f : 1.17f, 5, true);
    }

    private void sparks(View v, Vec at, boolean rain) {
        v.particles(at, Particle.FIREWORK, rain ? 12 : 24, .23, .17, true);
        v.dot(at, rain ? SUN : PINK, true);
        if (!v.simple()) {
            rays(
                    v,
                    at,
                    rain ? 5 : 9,
                    rain ? .95 : 1.8,
                    .48,
                    game.now() * .18,
                    rain ? AMBER : ARCANE,
                    5);
            v.particles(at, Particle.END_ROD, 6, .15, .11, false);
        }
        v.sound(at, "entity.firework_rocket.blast", .52f, rain ? 1.55f : 1.17f, 5, false);
    }

    void companion(Model model, Vec at) {
        switch (model) {
            case WOLF -> wave(at.up(.08), .93, 1.4, LIFE);
            case GOLEM -> wave(at.up(.05), 1.04, 2.32, ICE);
            case SLIME -> wave(at, .82, .15, BLOOM);
            default -> {}
        }
        audience.near(at, 20, v -> companion(v, model, at));
    }

    void companionStep(long key, Model model, Vec at, Vec heading) {
        int period =
                switch (model) {
                    case WOLF, GOLEM -> 6;
                    case BEE, SLIME -> 2;
                    case FAIRY -> 5;
                    default -> 0;
                };
        if (period == 0 || (game.now() + key) % period != 0) return;
        audience.near(
                at,
                18,
                v -> {
                    if (v.simple() || v.room(false) < 2) return;
                    double angle = game.now() * .24 + key;
                    switch (model) {
                        case WOLF -> {
                            Vec p = at.up(.62).add(radial(angle, .43));
                            v.streak(p, p.up(.56), LIFE.getColor(), 7);
                            v.particles(p, Particle.GLOW, 2, .13, .012, false);
                        }
                        case GOLEM -> {
                            v.particles(at.up(1.2), Particle.SNOWFLAKE, 5, .44, .62, .018, false);
                            for (int i = 0; i < 3; i++)
                                v.dot(
                                        at.up(.18).add(radial(angle + i * TAU / 3, .63)),
                                        AURORA,
                                        false);
                        }
                        case FAIRY -> {
                            v.dot(at.add(radial(angle, .26)), BLOOM, false);
                            v.particles(at, Particle.GLOW, 2, .15, .02, false);
                        }
                        case BEE -> {
                            Vec p = at.minus(heading.times(.36)).up(.21);
                            v.dot(p, AMBER, false);
                            v.particles(p, Particle.WAX_ON, 3, .09, .022, false);
                        }
                        case SLIME -> {
                            Vec p = at.minus(heading.times(.22)).up(.15);
                            v.dot(p, BLOOM, false);
                            v.particles(p, Particle.ITEM_SLIME, 4, .1, .035, false);
                        }
                        default -> {}
                    }
                });
    }

    private void companion(View v, Model model, Vec at) {
        if (model == Model.GOLEM) v.chips(at.up(.4), Material.SNOW_BLOCK, 22, .46, .38);
        if (model == Model.BEE) rays(v, at, 5, .72, .44, 0, AMBER, 7);
        switch (model) {
            case SLIME -> burst(v, at, Particle.SNEEZE, 8, "entity.slime.jump_small", .4f, 1.18f);
            case FAIRY -> burst(v, at, Particle.GLOW, 5, "entity.allay.item_given", .41f, 1.42f);
            case BEE -> burst(v, at, Particle.WAX_ON, 5, "entity.bee.pollinate", .29f, 1.43f);
            case WOLF -> burst(v, at, Particle.HEART, 3, "entity.wolf.ambient", .35f, 1.18f);
            case GOLEM -> burst(v, at, Particle.SNOWFLAKE, 10, "block.snow.place", .6f, .82f);
            default -> {}
        }
    }

    private static void line(View v, Vec from, Vec to, DustOptions color, int cap, boolean jagged) {
        Vec delta = to.minus(from);
        int n = Math.clamp((int) Math.ceil(delta.length() / (jagged ? .24 : .4)), 1, cap);
        if (v.simple()) n = Math.max(1, n / 2);
        n = Math.min(n, v.room(jagged));
        Vec side = new Vec(-delta.z(), 0, delta.x()).unit();
        if (side.length() < .001) side = new Vec(1, 0, 0);
        for (int i = 0; i < n; i++) {
            Vec p = from.add(delta.times((i + .5) / n));
            if (jagged) p = p.add(side.times(.24 * Math.sin(i * 1.6)));
            v.dot(p, jagged && (i % 3 == 0) ? LIGHT : color, jagged);
        }
    }

    void link(Augment id, Vec from, Vec to) {
        launch(null, id, from, to);
    }

    void launch(Fighter shooter, Augment id, Vec from, Vec to) {
        if (id == P29) wave(to.up(.08), 1.16, 2.4, VIOLET);
        Vec mid = from.add(to).times(.5);
        audience.near(shooter, mid, 24 + from.distance(to) / 2, v -> link(v, id, from, to));
    }

    private void link(View v, Augment id, Vec from, Vec to) {
        switch (id) {
            case P31 -> {
                v.sound(from, "entity.arrow.shoot", .52f, 1.52f, 3, false);
                v.particles(to, Particle.CRIT, 6, .12, .025, false);
                if (!v.simple()) v.dot(to, AMBER, false);
            }
            case G32 -> {
                v.sound(from, "entity.player.attack.sweep", .78f, 1.26f, 4, false);
                v.particles(to, Particle.SWEEP_ATTACK, 1, 0, 0, true);
                v.particles(to, Particle.ENCHANTED_HIT, 10, .29, .09, false);
            }
            case S25, P22, G21, P12, G28 -> transfer(v, from, to, id == G28 ? AMBER : BLOOM, LIGHT);
            case S09, S13, P18 ->
                    transfer(v, from, to, id == S13 ? AURORA : LEECH, id == P18 ? ICE : PINK);
            case P06 -> transfer(v, from, to, AURORA, ICE);
            case P25 -> {
                if (v.simple()) return;
                Plane plane = Plane.facing(to.minus(from));
                for (int i = 0; i < 7; i++) {
                    double angle = Math.PI * i / 6;
                    Vec outer = plane.polar(angle, .64);
                    v.streak(
                            from.add(outer),
                            to.add(outer.times(.55)),
                            (i % 2 == 0 ? SUN : LIGHT).getColor(),
                            4);
                }
                v.particles(to, Particle.CRIT, 6, .17, .035, false);
            }
            case G13 -> transfer(v, from, to, AURORA, SUN);
            case G20 -> transfer(v, from, to, AMBER, LIFE);
            case P28 -> transfer(v, from, to, ARCANE, ICE);
            case P15 -> {
                line(v, from, to, ICE, 17, true);
                if (!v.simple()) {
                    Vec delta = to.minus(from);
                    for (int i = 1; i < 4; i++)
                        v.particles(
                                from.add(delta.times(i * .25)),
                                Particle.ELECTRIC_SPARK,
                                3,
                                .085,
                                .03,
                                true);
                }
                burst(v, to, Particle.ELECTRIC_SPARK, 9, "entity.breeze.shoot", .48f, 1.55f);
            }
            case G24 -> {
                if (v.simple()) line(v, from, to, SUN, 10, false);
                else transfer(v, from, to, AMBER, LIGHT);
                burst(v, to, Particle.CRIT, 5, "entity.fishing_bobber.splash", .36f, 1.7f);
            }
            case P35 -> {
                line(v, from, to, AURORA, 14, false);
                v.particles(to, Particle.SWEEP_ATTACK, 1, 0, 0, true);
                v.sound(to, "entity.player.attack.sweep", .75f, 1.6f, 3, false);
                if (!v.simple()) {
                    v.streak(from.up(.39), to.up(-.21), LIGHT.getColor(), 4);
                    v.streak(from.up(-.26), to.up(.43), ICE.getColor(), 4);
                }
            }
            case P09 -> {
                line(v, from, to, VIOLET, 14, false);
                if (!v.simple()) {
                    Vec side = Plane.facing(to.minus(from).horizontal()).side().times(.62);
                    for (int sign : new int[] {-1, 1})
                        v.streak(
                                to.add(side.times(sign)).up(.58),
                                to.minus(side.times(sign)).up(-.55),
                                VIOLET.getColor(),
                                5);
                }
                burst(v, to, Particle.SWEEP_ATTACK, 1, "entity.player.attack.sweep", .48f, .82f);
            }
            case S30 -> {
                if (!v.simple()) {
                    Vec side = Plane.facing(to.minus(from).horizontal()).side().times(.32);
                    for (int sign : new int[] {-1, 1})
                        v.streak(
                                from.add(side.times(sign)).up(.93),
                                to.add(side.times(sign)).up(.21),
                                ICE.getColor(),
                                5);
                }
                line(v, from.up(.35), to.up(.35), ICE, 11, false);
                if (!v.simple()) line(v, from.up(.82), to.up(.51), LIGHT, 9, false);
                v.particles(from.up(.2), Particle.CLOUD, 10, .32, .05, false);
                burst(v, to.up(.2), Particle.SMALL_GUST, 1, "entity.ender_dragon.flap", .32f, 1.9f);
            }
            case P29 -> {
                v.particles(from.up(.7), Particle.REVERSE_PORTAL, 14, .38, .09, false);
                for (int i = 0; i < 5; i++) {
                    Vec radial = radial(i * TAU / 5, .52);
                    v.streak(
                            from.add(radial).up(.38 + i * .28),
                            to.minus(radial).up(1.54 - i * .28),
                            (i % 2 == 0 ? LIFE : VIOLET).getColor(),
                            7 + i);
                }
                line(v, from.up(.65), to.up(.65), VIOLET, 14, false);
                circle(v, to.up(.1), 1.05, 15, LIFE, false);
                burst(
                        v,
                        to.up(.65),
                        Particle.PORTAL,
                        16,
                        "block.respawn_anchor.charge",
                        .46f,
                        1.62f);
            }
            default -> {}
        }
    }

    private static void burst(
            View v, Vec p, Particle type, int count, String sound, float vol, float pitch) {
        if (v.simple() || count == 1) v.particles(p, type, count, .21, .065, false);
        else v.particles(p, type, Math.min(36, count * 2), .41, .11, false);
        v.sound(p, sound, vol, pitch, 6, false);
    }

    void strike(Vec p, Plugin plugin, Supplier<LightningStrike> spawn) {
        wave(p.up(.12), 1.8, .22, ICE);
        var viewers = new ArrayList<View>();
        audience.near(
                p,
                28,
                v -> {
                    if (v.wantsBolt()) viewers.add(v);
                    else cue(v, Cue.STRIKE, p);
                });
        if (viewers.isEmpty()) return;
        // One entity for the entire audience. Never play a second thunder sound over it.
        LightningStrike bolt = spawn.get();
        for (View v : viewers) {
            if (bolt == null) {
                cue(v, Cue.STRIKE, p);
                continue;
            }
            v.showBolt(plugin, bolt);
            v.particles(p.up(.42), Particle.ELECTRIC_SPARK, 32, .56, .32, true);
            circle(v, p.up(.12), 1.1, 14, LIGHT, true);
        }
    }

    void shotCue(Fighter shooter, Cue cue, Vec p) {
        switch (cue) {
            case CRITICAL -> wave(shooter, p, 1.22, .18, SUN);
            case JUMP -> wave(p, 1.36, .15, ICE);
            case PHOENIX -> wave(p.up(-.78), 1.46, 3.45, FIRE);
            case TELEPORT -> wave(p.up(.08), 1.08, 2.2, VIOLET);
            case RESPAWN -> wave(p.up(.06), 1.15, 2.65, LIFE);
            case DOWN -> wave(p.up(.1), 1.05, 2.55, PINK);
            case BREAK -> wave(p, 1.28, .1, ICE);
            case SHATTER -> wave(shooter, p, 1.44, .24, LIGHT);
            case ORE -> wave(p.up(-.44), .98, 2.1, AURORA);
            case GROW -> wave(p.up(-.44), .95, 1.98, BLOOM);
            case CHIME -> wave(p, 1.58, .36, AMBER);
            case ARROW_TURN -> wave(shooter, p, .85, .21, ARCANE);
            case ICE_WALL -> wave(p, .97, 2.47, AURORA);
            case RELEASE -> wave(p, 1.16, .35, ARCANE);
            default -> {}
        }
        audience.near(shooter, p, 28, v -> cue(v, cue, p));
    }

    private void cue(View v, Cue cue, Vec p) {
        switch (cue) {
            case HIT -> v.particles(p, Particle.CRIT, 9, .31, .16, false);
            case CRITICAL -> {
                v.particles(p, Particle.CRIT, 21, .38, .28, false);
                v.particles(p, Particle.ENCHANTED_HIT, 14, .42, .24, false);
                circle(v, p, .72, 12, SUN, false);
                if (!v.simple()) v.particles(p, Particle.FIREWORK, 8, .25, .11, false);
            }
            case SHIELD -> {
                rays(v, p.up(-.68), 6, .76, 1.38, game.now() * .1, AURORA, 9);
                circle(v, p.up(-.4), .78, 10, ICE, false);
                if (!v.simple()) circle(v, p.up(.38), .78, 10, LIGHT, false);
                burst(v, p, Particle.WAX_ON, 6, "block.amethyst_block.resonate", .32f, 1.35f);
            }
            case BREAK -> {
                v.chips(p, Material.LIGHT_BLUE_STAINED_GLASS, 24, .42, .54);
                rays(v, p, 8, 1.52, .28, .32, AURORA, 6);
                burst(v, p, Particle.WAX_OFF, 12, "block.glass.break", .42f, 1.25f);
            }
            case HEAL -> {
                v.particles(p, Particle.HAPPY_VILLAGER, 7, .43, .035, false);
                if (!v.simple()) {
                    v.particles(p, Particle.GLOW, 5, .48, .05, false);
                    Vec side = Plane.facing(p.minus(v.position()).horizontal()).side();
                    cross(v, p.add(side.times(.62)).up(.22), BLOOM);
                }
                v.sound(p, "block.note_block.harp", .17f, 1.68f, 18, false);
            }
            case BOOST, HASTE -> {
                rays(v, p.up(.14), 7, 1.03, .46, .16, BLOOM, 6);
                burst(v, p.up(.13), Particle.CLOUD, 5, "entity.breeze.jump", .22f, 1.7f);
            }
            case JUMP -> {
                circle(v, p, .8, 12, LIGHT, false);
                rays(v, p, 7, 1.34, -.45, game.now() * .11, AURORA, 7);
                burst(v, p, Particle.CLOUD, 5, "entity.breeze.jump", .36f, 1.38f);
            }
            case BURN -> {
                v.particles(p, Particle.FLAME, 10, .39, .065, true);
                if (!v.simple())
                    v.particles(p.up(.25), Particle.SMALL_FLAME, 12, .44, .51, .043, false);
                v.sound(p, "block.fire.extinguish", .21f, 1.55f, 18, true);
            }
            case PHOENIX -> {
                v.particles(p, Particle.TOTEM_OF_UNDYING, 40, .55, .34, true);
                if (!v.simple()) {
                    v.particles(p, Particle.FLAME, 26, .7, .22, true);
                    v.particles(p.up(1), Particle.FIREWORK, 22, .58, .17, true);
                }
                wings(v, p, EMBER, SUN);
                circle(v, p.up(-.68), 1.42, 19, SUN, true);
                v.sound(p, "item.totem.use", .68f, 1.12f, 8, true);
            }
            case TELEPORT -> {
                rays(v, p.up(.14), 7, .95, 1.94, .35, ARCANE, 8);
                burst(v, p.up(.6), Particle.PORTAL, 14, "entity.enderman.teleport", .46f, 1.42f);
            }
            case WARN ->
                    v.warning(
                            () -> {
                                v.particles(
                                        p.up(.6), Particle.ELECTRIC_SPARK, 16, .32, .45, .14, true);
                                v.sound(p, "block.note_block.bit", .69f, 1.9f, 4, true);
                            });
            case STRIKE -> {
                line(v, p.up(5), p, SUN, 17, true);
                v.particles(p.up(.4), Particle.ELECTRIC_SPARK, 26, .45, .31, true);
                v.sound(p, "entity.lightning_bolt.impact", .41f, 1.3f, 5, true);
            }
            case SLOW -> {
                v.chips(p, Material.PACKED_ICE, 10, .32, .11);
                burst(v, p, Particle.SNOWFLAKE, 7, "block.powder_snow.step", .45f, .75f);
            }
            case MARK -> {
                diamond(v, p.up(.95), .28, .36, AURORA);
                burst(v, p, Particle.END_ROD, 3, "block.note_block.pling", .27f, 1.9f);
            }
            case ARROW_TURN -> {
                rays(v, p, 6, .86, .24, .51, ARCANE, 6);
                diamond(v, p, .49, .66, LIFE);
                burst(v, p, Particle.END_ROD, 5, "item.trident.return", .55f, 1.45f);
            }
            case ARROW_CAUGHT -> {
                converge(v, p, .94, ARCANE);
                burst(v, p, Particle.ENCHANTED_HIT, 5, "block.amethyst_block.hit", .35f, 1.8f);
            }
            case SNOW_HIT -> burst(v, p, Particle.ITEM_SNOWBALL, 6, "block.snow.hit", .46f, 1.22f);
            case SHATTER -> {
                v.chips(p, Material.BLUE_ICE, 18, .24, .22);
                rays(v, p, 8, 1.15, .32, 0, AURORA, 5);
                burst(v, p, Particle.SNOWFLAKE, 13, "block.glass.break", .35f, 1.85f);
            }
            case ROOT -> {
                v.chips(p.up(.23), Material.IRON_BARS, 13, .37, .16);
                circle(v, p.up(.18), .74, 12, FIRE, true);
                if (!v.simple()) circle(v, p.up(.53), .62, 10, SUN, false);
                burst(v, p.up(.18), Particle.SMOKE, 5, "block.chain.place", .67f, .78f);
            }
            case GUARD -> {
                diamond(v, p, .53, .72, AMBER);
                burst(v, p, Particle.SCRAPE, 7, "item.shield.block", .42f, 1.5f);
            }
            case COMBO -> {
                rays(v, p, 6, .86, .46, .47, AMBER, 5);
                burst(
                        v,
                        p,
                        Particle.ENCHANTED_HIT,
                        6,
                        "entity.player.attack.knockback",
                        .34f,
                        1.44f);
            }
            case CHIME -> {
                rays(v, p, 9, 1.11, .22, .1, AMBER, 6);
                burst(v, p, Particle.GLOW, 7, "block.bell.use", .39f, 1.85f);
            }
            case GROW -> {
                v.chips(p, Material.OAK_LEAVES, 16, .51, .63);
                if (!v.simple())
                    v.particles(p.up(1), Particle.CHERRY_LEAVES, 11, .61, .24, .045, false);
                burst(
                        v,
                        p,
                        Particle.HAPPY_VILLAGER,
                        8,
                        "entity.experience_orb.pickup",
                        .34f,
                        1.25f);
            }
            case ORE -> {
                v.chips(p, Material.DIAMOND_ORE, 22, .44, .39);
                diamond(v, p.up(2.5), .34, .43, AURORA);
                burst(v, p, Particle.GLOW, 9, "block.amethyst_cluster.hit", .49f, 1.15f);
            }
            case GOLEM_SHOT -> {
                v.chips(p, Material.SNOW_BLOCK, 9, .23, .16);
                burst(v, p, Particle.ITEM_SNOWBALL, 5, "entity.snow_golem.shoot", .41f, 1.26f);
            }
            case CHARGE -> {
                converge(v, p, 1.28, ARCANE);
                burst(v, p, Particle.REVERSE_PORTAL, 9, "block.respawn_anchor.charge", .31f, 1.37f);
            }
            case ICY -> {
                v.chips(p, Material.ICE, 16, .4, .42);
                burst(v, p, Particle.SNOWFLAKE, 9, "block.amethyst_cluster.break", .38f, 1.45f);
            }
            case PIERCE -> {
                rays(v, p, 6, .78, .27, .45, AMBER, 5);
                burst(v, p, Particle.CRIT, 7, "item.trident.hit", .41f, 1.7f);
            }
            case RELEASE -> {
                rays(v, p, 8, 1.37, .19, .19, ARCANE, 6);
                burst(v, p, Particle.REVERSE_PORTAL, 9, "block.respawn_anchor.deplete", .27f, 1.7f);
            }
            case RESPAWN -> {
                if (!v.simple())
                    for (int i = 0; i < 8; i++) {
                        Vec end = p.add(radial(i * TAU / 8, .82)).up(.11);
                        v.streak(
                                end.up(3.1),
                                end,
                                (i % 2 == 0 ? LIFE : LIGHT).getColor(),
                                6 + i % 3);
                    }
                circle(v, p.up(.18), 1.2, 15, LIFE, false);
                burst(v, p.up(.8), Particle.END_ROD, 9, "entity.experience_orb.pickup", .45f, .95f);
            }
            case DOWN -> {
                v.particles(p.up(.86), Particle.POOF, 22, .47, .1, true);
                if (!v.simple())
                    for (int i = 0; i < 8; i++)
                        v.streak(
                                p.add(radial(i * TAU / 8, .72)).up(.16),
                                p.up(3.38),
                                PINK.getColor(),
                                9 + i % 4);
                if (!v.simple()) v.particles(p.up(1.4), Particle.SOUL, 8, .42, .075, false);
                circle(v, p.up(.1), 1.08, 14, PINK, true);
            }
            case ICE_WALL -> {
                v.chips(p.up(.74), Material.BLUE_ICE, 20, .75, .42);
                burst(v, p.up(1), Particle.SNOWFLAKE, 16, "block.glass.place", .8f, .69f);
                if (!v.simple()) v.particles(p.up(2.1), Particle.END_ROD, 14, .89, .1, .08, false);
            }
            case PEARL_THROW ->
                    burst(v, p, Particle.PORTAL, 4, "entity.ender_pearl.throw", .48f, 1.18f);
            case PEARL_MISS -> burst(v, p, Particle.SMOKE, 5, "block.note_block.bass", .39f, .7f);
            case PULL -> {
                converge(v, p.up(.37), 2.1, ARCANE);
                burst(
                        v,
                        p.up(.2),
                        Particle.REVERSE_PORTAL,
                        10,
                        "entity.breeze.inhale",
                        .37f,
                        1.76f);
            }
        }
    }

    private void circle(
            View v, Vec center, double radius, int count, DustOptions color, boolean important) {
        int n = Math.min(v.simple() ? Math.max(4, count / 2) : count, v.room(important));
        if (n < 3) return;
        double rotation = game.now() * .08;
        for (int i = 0; i < n; i++) {
            double a = rotation + i * Math.PI * 2 / n;
            v.dot(center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius), color, important);
        }
    }

    void ring(Augment id, Vec at, double radius, boolean start) {
        DustOptions color =
                switch (id) {
                    case P12, G21, G20 -> LIFE;
                    case P13, G25, S29, G13, G22, P18, P33 -> ICE;
                    case G28 -> HONEY;
                    case G17, P17, G31 -> SUN;
                    case P08 -> FIRE;
                    case P19 -> PINK;
                    case P30 -> VIOLET;
                    case P23 -> TWILIGHT;
                    default -> LIGHT;
                };
        boolean path = id == G28 || id == P13;
        if (start && !path && id != G17 && radius > 0) {
            if (id == P30 || id == P12 || id == G21 || id == P23)
                wave(at.up(.06), Math.min(1.65, radius * .5), 2.25, color);
            else wave(at.up(.07), radius, .16, color);
        }
        audience.near(
                at, path ? 18 : 26 + radius, v -> ring(v, id, at, radius, start, path, color));
    }

    private void ring(
            View v,
            Augment id,
            Vec at,
            double radius,
            boolean start,
            boolean path,
            DustOptions color) {
        if (path) {
            v.dot(at.up(.12), color, false);
            if (start) {
                if (id == G28) {
                    v.sound(at, "block.honey_block.slide", .37f, 1.24f, 12, false);
                    if (v.simple()) return;
                    v.particles(at.up(.48), Particle.FALLING_HONEY, 6, .31, .15, .01, false);
                    v.particles(at.up(.21), Particle.WAX_ON, 6, .36, .05, false);
                } else {
                    v.sound(at, "block.glass.place", .34f, 1.64f, 8, false);
                    if (!v.simple())
                        v.particles(at.up(.2), Particle.SNOWFLAKE, 7, .42, .08, .05, false);
                }
            }
            return;
        }
        if (id == G31) {
            v.warning(
                    () ->
                            circle(
                                    v,
                                    at.up(.1),
                                    radius,
                                    v.simple() ? 9 : 20,
                                    start ? SUN : AMBER,
                                    true));
            if (start) {
                v.sound(at, "item.crossbow.loading_end", .68f, .87f, 5, true);
                if (!v.simple()) converge(v, at.up(.32), radius, SUN);
            } else {
                v.sound(at, "entity.arrow.hit", .64f, 1.22f, 3, false);
                v.particles(at.up(.22), Particle.CRIT, 18, radius * .56, .16, .05, false);
            }
            return;
        }
        if (id == G17) {
            v.warning(
                    () -> {
                        circle(
                                v,
                                at.up(.13),
                                radius,
                                v.simple() ? 10 : 22,
                                start ? color : LIGHT,
                                true);
                        if (!start && !v.simple())
                            v.particles(
                                    at.up(.93), Particle.ELECTRIC_SPARK, 22, .32, .64, .13, true);
                    });
            return;
        }
        if (id == P33) {
            circle(v, at.up(.09), radius, 21, AURORA, true);
            if (start) v.sound(at, "item.shield.block", .46f, 1.52f, 8, false);
            if (!v.simple())
                for (int i = 0; i < 6; i++) {
                    Vec p = at.add(radial(game.now() * .04 + i * TAU / 6, radius));
                    v.streak(p.up(.11), p.up(.95), ICE.getColor(), 5);
                }
            return;
        }
        if (start) opening(v, id, at, radius);
        circle(v, at.up(.13), radius, Math.clamp((int) (radius * 7), 10, 30), color, true);
        if (v.simple()) return;
        switch (id) {
            case P30 -> {
                v.particles(at.up(.65), Particle.REVERSE_PORTAL, 17, .52, .3, true);
                for (int i = 1; i <= 14; i++) {
                    double angle = game.now() * .16 + i * .52;
                    double r = radius * (.99 - i * .067);
                    v.dot(
                            at.add(Math.cos(angle) * r, .17 + .091 * i, Math.sin(angle) * r),
                            i % 3 == 0 ? LIGHT : TWILIGHT,
                            true);
                }
            }
            case P12, G21 -> {
                v.particles(at.up(.43), Particle.HAPPY_VILLAGER, 11, radius * .38, .21, .03, false);
                v.particles(at.up(.85), Particle.SPLASH, 18, .29, .6, .11, false);
                v.particles(at.up(1.16), Particle.GLOW, 8, .35, .49, .07, false);
            }
            case S29, G25 -> {
                v.particles(at.up(.81), Particle.SNOWFLAKE, 24, radius * .45, .57, .1, false);
                v.particles(at.up(.22), Particle.ITEM_SNOWBALL, 10, radius * .36, .15, .045, false);
            }
            case P19 -> {
                v.particles(at.up(.85), Particle.CRIMSON_SPORE, 18, radius * .42, .3, .02, false);
                v.particles(
                        at.up(.91), Particle.SPORE_BLOSSOM_AIR, 12, radius * .4, .27, .025, false);
            }
            case P23 -> {
                v.particles(at.up(.72), Particle.REVERSE_PORTAL, 16, radius * .35, .5, .08, false);
                v.particles(at.up(.32), Particle.SOUL, 5, radius * .32, .2, .06, false);
            }
            case P08 -> v.particles(at.up(.34), Particle.FLAME, 22, radius * .35, .13, .13, false);
            case S16 -> v.particles(at.up(.32), Particle.GUST, 2, .24, .02, false);
            default -> {}
        }
    }

    private static void opening(View v, Augment id, Vec at, double radius) {
        Vec p = at.up(.28);
        switch (id) {
            case S16 -> {
                v.chips(p, Material.STONE, 16, .46, .11);
                rays(v, p, 7, radius, .02, .18, LIGHT, 5);
                burst(v, p, Particle.CLOUD, 9, "entity.player.small_fall", .52f, .7f);
            }
            case P08 -> {
                v.chips(p, Material.MAGMA_BLOCK, 26, .69, .26);
                if (!v.simple()) {
                    if (v.position().distanceSq(p) > 5)
                        v.particles(p.up(.48), Particle.EXPLOSION, 1, 0, 0, false);
                    for (int i = 0; i < 10; i++) {
                        Vec dir = radial(i * TAU / 10, 1);
                        Vec edge = p.add(dir.times(radius * (i % 2 == 0 ? .94 : .64)));
                        v.streak(
                                p.add(dir.times(.22)),
                                edge.up(i % 2 == 0 ? .21 : 1.05),
                                EMBER.getColor(),
                                7 + i % 3);
                    }
                }
                burst(v, p, Particle.DUST_PLUME, 12, "entity.generic.explode", .43f, 1.35f);
            }
            case P12, G21 ->
                    burst(v, p, Particle.SPLASH, 10, "block.bubble_column.bubble_pop", .36f, 1.67f);
            case P18 -> {
                rays(v, p, 9, radius, .66, .38, AURORA, 8);
                if (!v.simple())
                    v.particles(p.up(.86), Particle.FALLING_WATER, 25, .76, .42, .04, false);
                burst(v, p, Particle.SPLASH, 13, "entity.generic.splash", .42f, 1.18f);
            }
            case P23 ->
                    burst(
                            v,
                            p,
                            Particle.REVERSE_PORTAL,
                            10,
                            "block.beacon.deactivate",
                            .49f,
                            1.72f);
            case P30 -> burst(v, p, Particle.PORTAL, 12, "block.end_portal_frame.fill", .73f, .74f);
            case P19 ->
                    burst(
                            v,
                            p,
                            Particle.CRIMSON_SPORE,
                            10,
                            "block.sweet_berry_bush.place",
                            .67f,
                            .79f);
            case G13 -> burst(v, p, Particle.GLOW, 7, "block.note_block.bell", .43f, 1.38f);
            case G20 -> burst(v, p, Particle.CLOUD, 5, "block.note_block.basedrum", .64f, .83f);
            case G22, P17 -> {
                v.chips(p.up(.41), id == G22 ? Material.GLASS : Material.GOLD_BLOCK, 18, .46, .31);
                rays(v, p, 8, radius, .41, .27, id == G22 ? AURORA : AMBER, 7);
                burst(v, p, Particle.WAX_OFF, 10, "block.bell.use", .46f, .93f);
            }
            case S29, G25 ->
                    burst(v, p, Particle.SNOWFLAKE, 8, "block.powder_snow.place", .54f, 1.25f);
            default -> {}
        }
    }
}
