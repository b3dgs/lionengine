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

import com.b3dgs.lionengine.Timer;
import com.b3dgs.lionengine.ecs.TraitType;

/**
 * Game trait of a foe: its kind, the bolts it still takes, its spin, and the times of its flight, of its next orb and
 * of its white flash, read and written by the {@link FoeSystem} and the {@link Stage}.
 *
 * @since 11.0.0
 */
public final class Foe
{
    /** Type of the trait. */
    static final TraitType<Foe> TYPE = new TraitType<>()
    {
        @Override
        public Foe create()
        {
            return new Foe();
        }

        @Override
        public void reset(Foe trait)
        {
            trait.spawn(Kind.ROCK);
        }
    };

    /** Kind. */
    private Kind kind = Kind.ROCK;
    /** Bolts it still takes. */
    private int health = Kind.ROCK.getHealth();
    /** Spin of a stone, in degrees per second. */
    private double spin;
    /** Time flown, in seconds. */
    private double age;
    /** Time left before the next orb of a wasp, in seconds. */
    private double reload;
    /** Time left of the white flash of a hit, in seconds. */
    private final Timer flash = new Timer();

    /**
     * Creates the trait.
     */
    Foe()
    {
        super();
    }

    /**
     * Sets up a foe as it appears, without spin.
     *
     * @param kind The kind.
     */
    void spawn(Kind kind)
    {
        this.kind = kind;
        spin = 0.0;
        health = kind.getHealth();
        age = 0.0;
        reload = Tuning.WASP_RELOAD;
        flash.stop();
    }

    /**
     * Sets the spin of a stone.
     *
     * @param spin The spin, in degrees per second, counter-clockwise.
     */
    void setSpin(double spin)
    {
        this.spin = spin;
    }

    /**
     * Starts the flight at a given time, so that the foes of a row do not weave together.
     *
     * @param seconds The time already flown, in seconds.
     */
    void setAge(double seconds)
    {
        age = seconds;
    }

    /**
     * Counts the times of a step.
     *
     * @param seconds The time of the step, in seconds.
     */
    void tick(double seconds)
    {
        age += seconds;
        reload -= seconds;
        flash.update(seconds);
    }

    /**
     * Takes a bullet: its damage off the health, and the foe shows white for a moment.
     *
     * @param damage The damage of the bullet, in bolts.
     */
    void hit(int damage)
    {
        health -= damage;
        flash.start(Tuning.FLASH_TIME, false);
    }

    /**
     * Breaks the foe at once, whatever its health.
     */
    void destroy()
    {
        health = 0;
    }

    /**
     * Tells whether the foe took its last bolt.
     *
     * @return {@code true} once destroyed, removed at the end of the step.
     */
    boolean isDestroyed()
    {
        return health <= 0;
    }

    /**
     * Tells whether a wasp is ready to shoot, and starts the wait of its next orb if so.
     *
     * @return {@code true} if it shoots now.
     */
    boolean shoot()
    {
        final boolean ready = reload <= 0.0;
        if (ready)
        {
            reload = Tuning.WASP_RELOAD;
        }
        return ready;
    }

    /**
     * Returns the kind.
     *
     * @return The kind.
     */
    public Kind getKind()
    {
        return kind;
    }

    /**
     * Returns the angle of a stone.
     *
     * @return The angle, in degrees.
     */
    public double getAngle()
    {
        return spin * age;
    }

    /**
     * Returns the time flown.
     *
     * @return The time, in seconds.
     */
    double getAge()
    {
        return age;
    }

    /**
     * Tells whether the foe shows white, just hit.
     *
     * @return {@code true} during the flash.
     */
    public boolean isFlashing()
    {
        return flash.isRunning();
    }
}
