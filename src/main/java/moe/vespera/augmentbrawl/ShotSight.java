package moe.vespera.augmentbrawl;

import moe.vespera.augmentbrawl.core.Vec;

/** First-person clearance for one draw call. The aim is the current unit view direction. */
record ShotSight(Vec eye, Vec aim) {
    private static final double NEAR = 2.0;
    private static final double CENTER = .18;
    private static final double SLOPE = .055; // about three degrees on either side of the crosshair

    boolean covers(Vec point, double spread) {
        Vec offset = point.minus(eye);
        double distance2 = offset.dot(offset);
        double close = NEAR + spread;
        if (distance2 <= close * close) return true;
        double depth = offset.dot(aim);
        if (depth <= 0) return false;
        double radius = CENTER + SLOPE * depth + spread;
        return distance2 - depth * depth <= radius * radius;
    }

    /** A client trail can cross the crosshair even when both endpoints are visible. */
    boolean crosses(Vec from, Vec to) {
        if (covers(from, 0) || covers(to, 0)) return true;
        Vec offset = from.minus(eye);
        Vec step = to.minus(from);
        double length2 = step.dot(step);
        if (length2 < 1e-12) return false;
        double dot = offset.dot(step);
        double nearest = -dot / length2;
        if (nearest > 0 && nearest < 1 && offset.dot(offset) + nearest * dot <= NEAR * NEAR)
            return true;

        // Minimise squared distance from the axis minus squared cone radius along the segment.
        double depth = offset.dot(aim);
        double advance = step.dot(aim);
        double curvature = length2 - advance * advance * (1 + SLOPE * SLOPE);
        if (curvature <= 0) return false;
        double t = (advance * (depth + SLOPE * (CENTER + SLOPE * depth)) - dot) / curvature;
        return t > 0 && t < 1 && covers(from.add(step.times(t)), 0);
    }
}
