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
package com.b3dgs.lionengine.showcase.hollow;

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * The trait of a monster: its kind, what it has in mind, the place it walks to and what its death leaves behind.
 */
final class Monster
{
    /** Type of the trait. */
    static final TraitType<Monster> TYPE = new TraitType<>()
    {
        @Override
        public Monster create()
        {
            return new Monster();
        }

        @Override
        public void reset(Monster trait)
        {
            trait.spawn(Kind.SKELETON, 0.0);
        }
    };

    /** Time before the drop meaning that nothing is to fall. */
    private static final double NO_DROP = -1.0;

    /** Kind. */
    private Kind kind = Kind.SKELETON;
    /** What it has in mind. */
    private Mind mind = Mind.REST;
    /** Time left in this mind, in seconds. */
    private double timer;
    /** Horizontal coordinate of the place it walks to, in meters. */
    private double targetX;
    /** Vertical coordinate of the place it walks to, in meters. */
    private double targetY;
    /** {@code true} once the blow of the current strike was dealt. */
    private boolean dealt;
    /** {@code true} if its blow landed in this step, until the rules take it. */
    private boolean blow;
    /** Time left before what it drops reaches the ground, in seconds; negative when nothing is to fall. */
    private double drop = NO_DROP;

    /**
     * Creates a resting skeleton.
     */
    Monster()
    {
        super();
    }

    /**
     * Makes the monster appear.
     *
     * @param appeared Its kind.
     * @param rest The time it rests before its first walk, in seconds.
     */
    void spawn(Kind appeared, double rest)
    {
        kind = appeared;
        mind = Mind.REST;
        timer = rest;
        targetX = 0.0;
        targetY = 0.0;
        dealt = false;
        blow = false;
        drop = NO_DROP;
    }

    /**
     * Changes what the monster has in mind.
     *
     * @param next The new mind.
     * @param seconds The time it lasts.
     */
    void think(Mind next, double seconds)
    {
        mind = next;
        timer = seconds;
        dealt = false;
    }

    /**
     * Sets the place the monster walks to.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    void aim(double x, double y)
    {
        targetX = x;
        targetY = y;
    }

    /**
     * Advances the time of the mind.
     *
     * @param seconds The step, in seconds.
     */
    void tick(double seconds)
    {
        timer -= seconds;
    }

    /**
     * Deals the blow of the current strike, once: the calls after the first one of a strike do nothing.
     *
     * @param landed {@code true} if the soldier is in reach, {@code false} if the blow misses.
     */
    void deal(boolean landed)
    {
        if (!dealt)
        {
            dealt = true;
            blow = landed;
        }
    }

    /**
     * Takes the blow that landed in this step.
     *
     * @return {@code true} if a blow landed, which is then forgotten.
     */
    boolean takeBlow()
    {
        final boolean landed = blow;
        blow = false;
        return landed;
    }

    /**
     * Slays the monster: what it drops falls after {@value Tuning#DROP_DELAY} s.
     *
     * @param loot {@code true} if it drops something.
     */
    void die(boolean loot)
    {
        mind = Mind.DEAD;
        blow = false;
        drop = loot ? Tuning.DROP_DELAY : NO_DROP;
    }

    /**
     * Advances the fall of what the monster drops.
     *
     * @param seconds The step, in seconds.
     * @return {@code true} in the step it reaches the ground, once.
     */
    boolean fall(double seconds)
    {
        boolean landed = false;
        if (drop >= 0.0)
        {
            drop -= seconds;
            if (drop < 0.0)
            {
                drop = NO_DROP;
                landed = true;
            }
        }
        return landed;
    }

    /**
     * Returns the kind.
     *
     * @return The kind.
     */
    Kind getKind()
    {
        return kind;
    }

    /**
     * Returns what the monster has in mind.
     *
     * @return The mind.
     */
    Mind getMind()
    {
        return mind;
    }

    /**
     * Returns the time left in the mind.
     *
     * @return The time, in seconds, negative once over.
     */
    double getTimer()
    {
        return timer;
    }

    /**
     * Returns the horizontal coordinate of the place walked to.
     *
     * @return The coordinate, in meters.
     */
    double getTargetX()
    {
        return targetX;
    }

    /**
     * Returns the vertical coordinate of the place walked to.
     *
     * @return The coordinate, in meters.
     */
    double getTargetY()
    {
        return targetY;
    }
}
