/*
 * Copyright (C) 2013-2026 Byron 3D Games Studio (www.b3dgs.com) Pierre-Alexandre (contact@b3dgs.com)
 * 
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 * 
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package com.b3dgs.lionengine.showcase.fell.app.stage;

/**
 * What the weather carries at each depth: far, just behind the soldiers and nearer than them, where it is sparse.
 */
enum Falling
{
    /** The far rain. */
    RAIN_FAR("rain-far", 0, 900, 10.0, 1.7),
    /** The rain behind the soldiers. */
    RAIN_MIDDLE("rain-middle", 1, 300, 2.5, 0.9),
    /** The near rain. */
    RAIN_NEAR("rain-near", 2, 128, -2.2, 0.45),
    /** The far snow. */
    SNOW_FAR("snow-far", 0, 900, 10.0, 1.7),
    /** The snow behind the soldiers. */
    SNOW_MIDDLE("snow-middle", 1, 384, 2.5, 1.2),
    /** The near snow. */
    SNOW_NEAR("snow-near", 2, 160, -2.2, 0.6),
    /** The far grains of the dust. */
    GRIT_FAR("grit-far", 0, 420, 9.0, 2.8, 2.9),
    /** The grains of the dust behind the soldiers. */
    GRIT_MIDDLE("grit-middle", 1, 200, 2.2, 2.2, 2.3),
    /** The near grains of the dust. */
    GRIT_NEAR("grit-near", 2, 80, -2.0, 1.1, 1.6),
    /** The puffs of the dust behind the soldiers, close to the ground. */
    PUFFS_MIDDLE("puffs-middle", 1, 64, 3.0, 0.75, 0.8),
    /** The near puffs of the dust. */
    PUFFS_NEAR("puffs-near", 2, 32, -2.6, 0.45, 0.5);

    /** Depth of what is behind the soldiers and far. */
    static final int FAR = 0;
    /** Depth of what is just behind the soldiers. */
    static final int MIDDLE = 1;
    /** Depth of what is nearer than them. */
    static final int NEAR = 2;
    /** Number of depths: that of the falls of a rain, and of a snow. */
    private static final int DEPTHS = 3;

    /** The rains, by depth. */
    private static final Falling[] RAINS =
    {
        RAIN_FAR, RAIN_MIDDLE, RAIN_NEAR
    };
    /** Depths of the ground each rain lands on, its nearest edge then its farthest one, in meters. */
    private static final double[][] BANDS =
    {
        {
            4.0, 18.0
        },
        {
            0.6, 5.0
        },
        {
            -4.0, 0.4
        }
    };

    /**
     * Returns a rain.
     *
     * @param depth Its depth among the three.
     * @return The rain.
     */
    static Falling getRain(int depth)
    {
        return RAINS[depth];
    }

    /** Name of its particle file. */
    private final String file;
    /** Its depth among the three. */
    private final int depth;
    /** Most in flight, over the widest view. */
    private final int capacity;
    /** Its depth, in meters, how many in a square meter at full strength, then the height it stays under, if any. */
    private final double[] place;

    /**
     * Creates what the weather carries.
     *
     * @param file The name of its particle file.
     * @param depth Its depth among the three.
     * @param capacity The most in flight.
     * @param place Its depth, in meters, how many in a square meter at full strength, then the height in meters it
     *            stays under, if any.
     */
    Falling(String file, int depth, int capacity, double... place)
    {
        this.file = file;
        this.depth = depth;
        this.capacity = capacity;
        this.place = place;
    }

    /**
     * Returns the name of its particle file.
     *
     * @return The name, without folder and extension.
     */
    String getFile()
    {
        return file;
    }

    /**
     * Returns its depth among the three.
     *
     * @return {@link #FAR}, {@link #MIDDLE} or {@link #NEAR}.
     */
    int getDepth()
    {
        return depth;
    }

    /**
     * Returns the most in flight.
     *
     * @return The number.
     */
    int getCapacity()
    {
        return capacity;
    }

    /**
     * Returns its depth.
     *
     * @return The depth, in meters.
     */
    double getZ()
    {
        return place[0];
    }

    /**
     * Returns the depth of the nearest edge of the ground it lands on.
     *
     * @return The depth, in meters: its own for what is not a rain, whose particles end in one line.
     */
    double getNearest()
    {
        return isRain() ? BANDS[depth][0] : getZ();
    }

    /**
     * Returns the depth of the farthest edge of the ground it lands on.
     *
     * @return The depth, in meters.
     */
    double getFarthest()
    {
        return isRain() ? BANDS[depth][1] : getZ();
    }

    /**
     * Returns how many there are at full strength.
     *
     * @return The number in a square meter.
     */
    double getDensity()
    {
        return place[1];
    }

    /**
     * Returns the height it stays under.
     *
     * @return The height, in meters, infinite for what falls from the sky.
     */
    double getCeiling()
    {
        return place.length > 2 ? place[2] : Double.POSITIVE_INFINITY;
    }

    /**
     * Tells whether it is a rain.
     *
     * @return {@code true} for a rain.
     */
    boolean isRain()
    {
        return ordinal() < DEPTHS;
    }

    /**
     * Tells whether it is a snow.
     *
     * @return {@code true} for a snow.
     */
    boolean isSnow()
    {
        return !isRain() && ordinal() < 2 * DEPTHS;
    }

    /**
     * Tells whether it is made of puffs.
     *
     * @return {@code true} for the puffs of a dust.
     */
    boolean isPuff()
    {
        return this == PUFFS_MIDDLE || this == PUFFS_NEAR;
    }
}
