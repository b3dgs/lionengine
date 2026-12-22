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
package com.b3dgs.lionengine.showcase.nebula;

import java.util.Locale;

/**
 * The weapons of the moth: its bolts, which it always has back after a hit, and two weapons found as a bonus.
 *
 * <p>
 * A weapon is a pattern of shots: how long to wait between two shots, the direction of each bullet, its speed, its
 * life (the speed and the life make the range), its length and the damage it does to a foe. The bolts follow the power
 * of the moth (one, two or three, {@link Stage}); the pattern of a weapon found grows with the power too, its full
 * pattern at the largest power, so that a weapon taken shoots at the power the moth has.
 * </p>
 *
 * @since 11.0.0
 */
public enum Weapon
{
    /** The bolts: the base weapon, a long cyan beam, the number of bolts following the power of the moth. */
    BOLT(Tuning.RELOAD, 1, Tuning.BOLT_SPEED, Tuning.BOLT_LIFE, Tuning.BOLT_WIDTH),
    /** The spread: three to five short orange bullets in a fan ahead, of a shorter range. */
    SPREAD(0.32, 1, 20.0, 0.5, 0.5,
           new double[]
           {
               -12.0, 0.0, 12.0
           },
           new double[]
           {
               -18.0, -6.0, 6.0, 18.0
           },
           new double[]
           {
               -24.0, -12.0, 0.0, 12.0, 24.0
           }),
    /**
     * The all-round: green bullets ahead and behind, then ahead, up and down at an angle, then all four; each hurts
     * twice.
     */
    AROUND(0.4, 2, 18.0, 0.8, 0.5,
           new double[]
           {
               0.0, 180.0
           },
           new double[]
           {
               0.0, 45.0, -45.0
           },
           new double[]
           {
               0.0, 45.0, -45.0, 180.0
           });

    /** Degrees per radian. */
    private static final double DEGREES = 180.0 / Math.PI;

    /** Key of the name shown by the display. */
    private final String key = "weapon." + name().toLowerCase(Locale.ROOT);
    /** Time between two shots, in seconds. */
    private final double reload;
    /** Damage of a bullet: the bolts it takes from a foe. */
    private final int damage;
    /** Speed of a bullet, in meters per second. */
    private final double speed;
    /** Life of a bullet, in seconds. */
    private final double life;
    /** Width of the box of a bullet, in meters. */
    private final double width;
    /**
     * Directions of the bullets, in degrees counter-clockwise from straight ahead, by power minus one then bullet;
     * empty for the bolts, which {@link Stage} shoots from the power.
     */
    private final double[][] angles;

    /**
     * Creates a weapon.
     *
     * @param reload The time between two shots, in seconds.
     * @param damage The damage of a bullet.
     * @param speed The speed of a bullet, in meters per second.
     * @param life The life of a bullet, in seconds.
     * @param width The width of the box of a bullet, in meters.
     * @param angles The directions of the bullets at each power, in degrees; none for the bolts.
     */
    Weapon(double reload, int damage, double speed, double life, double width, double[]... angles)
    {
        this.reload = reload;
        this.damage = damage;
        this.speed = speed;
        this.life = life;
        this.width = width;
        this.angles = angles;
    }

    /**
     * Returns the key of the name of the weapon, for the display.
     *
     * @return The key, such as {@code weapon.spread}.
     */
    public String getKey()
    {
        return key;
    }

    /**
     * Returns the time between two shots.
     *
     * @return The reload, in seconds.
     */
    double getReload()
    {
        return reload;
    }

    /**
     * Returns the damage of a bullet.
     *
     * @return The bolts it takes from a foe.
     */
    int getDamage()
    {
        return damage;
    }

    /**
     * Returns the life of a bullet.
     *
     * @return The life, in seconds.
     */
    double getLife()
    {
        return life;
    }

    /**
     * Returns the width of the box of a bullet.
     *
     * @return The width, in meters.
     */
    double getWidth()
    {
        return width;
    }

    /**
     * Returns the range of a bullet.
     *
     * @return The distance it flies in its life, in meters.
     */
    double getRange()
    {
        return speed * life;
    }

    /**
     * Returns the number of bullets of the pattern at a power, for a weapon found.
     *
     * @param power The power of the moth, from {@code 1} to {@link Tuning#MAX_POWER}.
     * @return The bullets of a shot, at least one.
     */
    public int getCount(int power)
    {
        return angles[power - 1].length;
    }

    /**
     * Returns the direction of a bullet.
     *
     * @param power The power of the moth, from {@code 1} to {@link Tuning#MAX_POWER}.
     * @param index The bullet, from {@code 0} to {@link #getCount(int)} excluded.
     * @return The angle, in degrees counter-clockwise from straight ahead (to the right).
     */
    private double getAngle(int power, int index)
    {
        return angles[power - 1][index];
    }

    /**
     * Returns the horizontal velocity of a bullet.
     *
     * @param power The power of the moth.
     * @param index The bullet.
     * @return The velocity, in meters per second, positive to the right.
     */
    double getVelocityX(int power, int index)
    {
        return speed * Math.cos(getAngle(power, index) / DEGREES);
    }

    /**
     * Returns the vertical velocity of a bullet.
     *
     * @param power The power of the moth.
     * @param index The bullet.
     * @return The velocity, in meters per second, positive up.
     */
    double getVelocityY(int power, int index)
    {
        return speed * Math.sin(getAngle(power, index) / DEGREES);
    }
}
