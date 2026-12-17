package moe.vespera.augmentbrawl;

import moe.vespera.augmentbrawl.EffectAudience.View;
import moe.vespera.augmentbrawl.core.Vec;

import org.bukkit.Color;
import org.bukkit.Particle;
import org.bukkit.Particle.DustOptions;

/**
 * Geometry in arena coordinates. Every point, including a client-animated trail, uses the viewer
 * budget.
 */
final class EffectShapes {
    static final double TAU = Math.PI * 2;

    private EffectShapes() {}

    static DustOptions fade(int from, int to, float size) {
        return new Particle.DustTransition(Color.fromRGB(from), Color.fromRGB(to), size);
    }

    static Vec radial(double angle, double radius) {
        return new Vec(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    // Orient a glyph in the viewer's plane or perpendicular to a projectile, including vertical
    // shots.
    record Plane(Vec side, Vec up) {
        static Plane facing(Vec direction) {
            Vec forward = direction.unit();
            if (forward.length() < .001) forward = new Vec(0, 0, 1);
            Vec side = new Vec(-forward.z(), 0, forward.x()).unit();
            if (side.length() < .001) side = new Vec(1, 0, 0);
            Vec up =
                    new Vec(
                            side.y() * forward.z() - side.z() * forward.y(),
                            side.z() * forward.x() - side.x() * forward.z(),
                            side.x() * forward.y() - side.y() * forward.x());
            return new Plane(side, up);
        }

        Vec offset(double x, double y) {
            return side.times(x).add(up.times(y));
        }

        Vec polar(double angle, double radius) {
            return offset(Math.cos(angle) * radius, Math.sin(angle) * radius);
        }
    }

    static void rays(
            View v,
            Vec hub,
            int count,
            double radius,
            double lift,
            double phase,
            DustOptions color,
            int ticks) {
        if (v.simple()) return;
        int n = Math.min(count, v.room(false));
        if (n < 3) return;
        for (int i = 0; i < n; i++) {
            Vec dir = radial(phase + TAU * i / n, 1);
            v.streak(
                    hub.add(dir.times(.12)),
                    hub.add(dir.times(radius)).up(lift),
                    color.getColor(),
                    ticks);
        }
    }

    static void converge(View v, Vec at, double radius, DustOptions color) {
        if (v.simple()) return;
        for (int i = 0; i < 7; i++) {
            Vec start = at.add(radial(TAU * i / 7, radius)).up((i % 3 - 1) * .32);
            v.streak(start, at, color.getColor(), 5 + i % 3);
        }
    }

    /** A continuous corkscrew perpendicular to the actual segment, including the return journey. */
    static void corkscrew(
            View v,
            Vec from,
            Vec to,
            double phase,
            double twist,
            double radius,
            int samples,
            DustOptions color) {
        if (v.simple() || v.room(false) < 2 || from.distanceSq(to) < .04) return;
        Vec segment = to.minus(from);
        Plane plane = Plane.facing(segment);
        int n = Math.min(samples, v.room(false));
        for (int i = 0; i < n; i++) {
            double t = (i + .5) / n;
            v.dot(
                    from.add(segment.times(t)).add(plane.polar(phase + twist * t, radius)),
                    color,
                    false);
        }
    }

    // The tilt is independent of the viewer, so teammates see the same curved transfer.
    static void transfer(View v, Vec from, Vec to, DustOptions color, DustOptions edge) {
        if (v.simple() || v.room(false) < 2) return;
        Vec delta = to.minus(from);
        double length = delta.length();
        double bend = Math.clamp(length * .14, .22, 1.65);
        Vec side = Plane.facing(delta).side();
        int ticks = Math.clamp((int) (length * 1.4), 5, 13);
        for (int arm = -1; arm <= 1; arm += 2) {
            Vec offset = side.times(.2 * arm);
            v.streak(from.add(offset), to.up(.08 * arm), color.getColor(), ticks + arm);
        }
        if (length < 1.2) return;
        int n = Math.min(Math.clamp((int) Math.ceil(length * 1.8), 4, 10), v.room(false));
        for (int i = 0; i < n; i++) {
            double t = (i + .5) / n;
            Vec p = from.add(delta.times(t)).up(4 * t * (1 - t) * bend);
            v.dot(p, i % 3 == 1 ? edge : color, false);
        }
    }

    static void wings(View v, Vec at, DustOptions flame, DustOptions tip) {
        if (v.simple() || v.room(false) < 4) return;
        Vec side = Plane.facing(at.minus(v.position()).horizontal()).side();
        int count = Math.min(7, v.room(false) / 2);
        for (int i = 0; i < count; i++) {
            double u = (i + 1.0) / count;
            for (int sign = -1; sign <= 1; sign += 2) {
                Vec shoulder = at.add(side.times(sign * .28)).up(.18);
                Vec wing = at.add(side.times(sign * (.35 + 2.25 * u))).up(.12 + 1.9 * u * u);
                v.streak(shoulder, wing, (i % 2 == 0 ? tip : flame).getColor(), 6 + i);
                if (v.room(false) > 2 * (count - i))
                    v.dot(wing, i == count - 1 ? tip : flame, false);
            }
        }
    }

    static void cross(View v, Vec at, DustOptions color) {
        if (v.simple() || v.room(false) < 5) return;
        Plane plane = Plane.facing(at.minus(v.position()).horizontal());
        v.dot(at, color, false);
        for (int sign = -1; sign <= 1; sign += 2) {
            v.dot(at.add(plane.offset(.21 * sign, 0)), color, false);
            v.dot(at.up(.21 * sign), color, false);
        }
    }

    static void diamond(View v, Vec center, double width, double height, DustOptions color) {
        if (v.simple() || v.room(false) < 8) return;
        Vec side = Plane.facing(center.minus(v.position()).horizontal()).side();
        for (int i = 0; i < 8; i++) {
            double x = i < 4 ? i * .5 - 1 : 3 - i * .5;
            double y = (1 - Math.abs(x)) * (i < 4 ? 1 : -1);
            v.dot(center.add(side.times(width * x)).up(y * height), color, false);
        }
    }
}
