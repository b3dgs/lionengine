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
package com.b3dgs.lionengine.showcase.bog;

import com.b3dgs.lionengine.ecs.TraitType;

/**
 * The trait of a projectile (real-time-strategy.md, "World, steps and orders" and "Combat"; ADR-0286): an arrow or a
 * sling stone, the side and the unit that shot it, its target and its damage. It flies at the speed of its kind to its
 * target, following it while it lives, and always hits it; at a target gone, it falls where the target was. Its
 * position is its {@link com.b3dgs.lionengine.traits.Transformable}, half a meter above the ground in the drawing.
 *
 * @since 11.0.0
 */
public final class Shot
{
    /** Type of the trait. */
    static final TraitType<Shot> TYPE = new TraitType<>()
    {
        @Override
        public Shot create()
        {
            return new Shot();
        }

        @Override
        public void reset(Shot trait)
        {
            trait.launch(Kind.GOBLIN_SLINGER, 0, Board.NONE, Board.NONE, 0);
        }
    };

    /** Speed of an arrow, in meters per second. */
    static final double ARROW_SPEED = 8.0;
    /** Speed of a sling stone, in meters per second. */
    static final double STONE_SPEED = 9.0;

    /** The kind of the unit that shot it. */
    private Kind kind = Kind.GOBLIN_SLINGER;
    /** The side that shot it. */
    private int side;
    /** The unit that shot it. */
    private long shooter = Board.NONE;
    /** The target. */
    private long target = Board.NONE;
    /** The damage. */
    private int damage;
    /** Where it flies, horizontal coordinate, in meters. */
    private double aimX;
    /** Where it flies, vertical coordinate, in meters. */
    private double aimY;

    /**
     * Creates a shot.
     */
    Shot()
    {
        super();
    }

    /**
     * Sets the shot as it leaves.
     *
     * @param shot The kind of the unit that shot it.
     * @param from The side that shot it.
     * @param unit The unit that shot it.
     * @param at The target.
     * @param amount The damage.
     */
    void launch(Kind shot, int from, long unit, long at, int amount)
    {
        kind = shot;
        side = from;
        shooter = unit;
        target = at;
        damage = amount;
    }

    /**
     * Sets where it flies.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     */
    void aim(double x, double y)
    {
        aimX = x;
        aimY = y;
    }

    /**
     * Returns the kind of the unit that shot it.
     *
     * @return The kind.
     */
    Kind getKind()
    {
        return kind;
    }

    /**
     * Tells whether it is an arrow; else a sling stone.
     *
     * @return {@code true} for an arrow.
     */
    public boolean isArrow()
    {
        return kind.getFaction() == Faction.SKELETONS;
    }

    /**
     * Returns its speed.
     *
     * @return The speed, in meters per second.
     */
    double getSpeed()
    {
        return isArrow() ? ARROW_SPEED : STONE_SPEED;
    }

    /**
     * Returns the side that shot it.
     *
     * @return {@code 1} or {@code 2}.
     */
    int getSide()
    {
        return side;
    }

    /**
     * Returns the unit that shot it.
     *
     * @return The unit, perhaps gone.
     */
    long getShooter()
    {
        return shooter;
    }

    /**
     * Returns the target.
     *
     * @return The target, perhaps gone.
     */
    long getTarget()
    {
        return target;
    }

    /**
     * Returns the damage.
     *
     * @return The damage.
     */
    int getDamage()
    {
        return damage;
    }

    /**
     * Returns where it flies, horizontal coordinate.
     *
     * @return The coordinate, in meters.
     */
    public double getAimX()
    {
        return aimX;
    }

    /**
     * Returns where it flies, vertical coordinate.
     *
     * @return The coordinate, in meters.
     */
    public double getAimY()
    {
        return aimY;
    }
}
