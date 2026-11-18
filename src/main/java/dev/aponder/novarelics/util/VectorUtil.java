package dev.aponder.novarelics.util;

import org.bukkit.Location;
import org.bukkit.util.Vector;

public final class VectorUtil {

    private VectorUtil() { }

    /**
     * Unit vector from {@code from} to {@code to}. When both are (almost) the same point,
     * {@code Vector#normalize()} would produce NaN and setVelocity would throw (NR-029); a zero
     * vector is returned instead, so callers end up with a purely vertical push.
     */
    public static Vector direction(Location from, Location to) {
        Vector v = to.toVector().subtract(from.toVector());
        return v.lengthSquared() < 1.0e-8 ? new Vector(0, 0, 0) : v.normalize();
    }
}
