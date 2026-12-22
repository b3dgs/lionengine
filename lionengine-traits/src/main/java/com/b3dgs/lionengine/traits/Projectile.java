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
package com.b3dgs.lionengine.traits;

import com.b3dgs.lionengine.ecs.TraitFactory;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitType;
import com.b3dgs.lionengine.ecs.World;

/**
 * Standard trait: a shot, fired straight or aimed, that ends on the first object it hits, on a solid tile or at the
 * end of its life, with the id of the effect the game creates where it ends (REQ-STD-025, ADR-0428).
 *
 * <p>
 * Data only, the rules being applied by {@link ProjectileSystem}. Settings:
 * </p>
 * <ul>
 * <li>the speed ({@link #getSpeed()}), in meters per second, positive: the speed a fire gives; {@code 0} in a new or
 * reset instance, meaning not set yet, and a projectile without speed cannot be fired;</li>
 * <li>aimed ({@link #isAimed()}), {@code false} by default: a projectile aimed at a point by
 * {@link ProjectileSystem#aim(long, double, double)} takes the lower arc through it under its gravity; one not aimed
 * is fired along the direction to the point;</li>
 * <li>hits tiles ({@link #isHittingTiles()}), {@code true} by default: a contact with a solid tile ends it;</li>
 * <li>the effect ({@link #getEffect()}), {@code null} by default for none: the id of the effect the game creates where
 * the projectile ends, reported with its end and never read by the engine.</li>
 * </ul>
 *
 * <p>
 * The other qualities come from the standard traits it is used with: the gravity from its {@link Gravity} (none
 * without it), the life from its {@link Lifetime} (none without it), what it hits from the layer and the mask of its
 * {@link Collidable}, its box from its {@link Collidable}, swept so that a fast shot crosses nothing between two steps
 * (ADR-0210), and not a trigger, so that the push-out of the collision reports its contacts with the tiles.
 * </p>
 *
 * <p>
 * Interactions: a projectile has a {@link Transformable}, a {@link Movable} and a {@link Projectile};
 * {@link ProjectileSystem} (slot {@value ProjectileSystem#SLOT}) ends it and removes it. Registered in a world with
 * {@link #TYPE}; instances are pooled by the world and must not be kept after their removal. Runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class Projectile
{
    /** The registry id of the trait in the object definition files, given to {@link #FACTORY} (ADR-0463). */
    public static final String ID = "lionengine:projectile";

    /**
     * The trait type to register in a world: creates instances in the reset state and resets them to it on removal.
     * Shared by every world, which each register it once.
     */
    public static final TraitType<Projectile> TYPE = new TraitType<>()
    {
        @Override
        public Projectile create()
        {
            return new Projectile();
        }

        @Override
        public void reset(Projectile trait)
        {
            trait.speed = 0.0;
            trait.aimed = false;
            trait.hittingTiles = true;
            trait.effect = null;
            trait.clearStep();
        }
    };

    /**
     * The factory of the registry id {@code lionengine:projectile} for object definition files (REQ-RT-007,
     * REQ-DEF-002, ADR-0137, ADR-0428): register it with the storage of {@link #TYPE} in a
     * {@link TraitFactoryRegistry}.
     *
     * <p>
     * Parameters: {@code speed} (meters per second, above {@code 0}, required), {@code aimed} (boolean, {@code false}
     * by default), {@code hitsTiles} (boolean, {@code true} by default) and {@code effect} (text of at least one
     * character, optional: the id of the effect).
     * </p>
     */
    public static final TraitFactory<Projectile> FACTORY = new ProjectileFactory();

    /** The speed, in meters per second, {@code 0} when not set. */
    private double speed;
    /** {@code true} if aimed under gravity. */
    private boolean aimed;
    /** {@code true} if a solid tile ends it. */
    private boolean hittingTiles = true;
    /** The id of the effect, {@code null} for none. */
    private String effect;
    /** The lowest object hit in the step, {@link World#NO_OBJECT} for none. */
    private long hit = World.NO_OBJECT;
    /** {@code true} if a solid tile was touched in the step. */
    private boolean touched;

    /**
     * Creates a projectile in its reset state: no speed, not aimed, hitting the tiles, without effect.
     */
    public Projectile()
    {
        super();
    }

    /**
     * Returns the speed.
     *
     * @return The speed a fire gives, in meters per second, {@code 0} when not set.
     */
    public double getSpeed()
    {
        return speed;
    }

    /**
     * Sets the speed.
     *
     * @param speed The speed a fire gives, in meters per second, positive and finite.
     * @throws IllegalArgumentException If the speed is not positive and finite.
     */
    public void setSpeed(double speed)
    {
        if (Double.isNaN(speed) || speed <= 0.0 || Double.isInfinite(speed))
        {
            throw new IllegalArgumentException("Speed not positive and finite: " + speed);
        }
        this.speed = speed;
    }

    /**
     * Tells whether the projectile is aimed under its gravity.
     *
     * @return {@code true} if an aim takes the lower arc through the point, {@code false} if it fires along the
     *         direction to it.
     */
    public boolean isAimed()
    {
        return aimed;
    }

    /**
     * Sets whether the projectile is aimed under its gravity.
     *
     * @param aimed {@code true} if an aim takes the lower arc through the point, {@code false} if it fires along the
     *            direction to it.
     */
    public void setAimed(boolean aimed)
    {
        this.aimed = aimed;
    }

    /**
     * Tells whether a contact with a solid tile ends the projectile.
     *
     * @return {@code true} if a solid tile ends it.
     */
    public boolean isHittingTiles()
    {
        return hittingTiles;
    }

    /**
     * Sets whether a contact with a solid tile ends the projectile.
     *
     * @param hittingTiles {@code true} if a solid tile ends it.
     */
    public void setHittingTiles(boolean hittingTiles)
    {
        this.hittingTiles = hittingTiles;
    }

    /**
     * Returns the id of the effect the game creates where the projectile ends.
     *
     * @return The id, {@code null} for none.
     */
    public String getEffect()
    {
        return effect;
    }

    /**
     * Sets the id of the effect the game creates where the projectile ends.
     *
     * @param effect The id, {@code null} for none; never empty.
     * @throws IllegalArgumentException If the id is empty.
     */
    public void setEffect(String effect)
    {
        if (effect != null && effect.isEmpty())
        {
            throw new IllegalArgumentException("Effect id is empty");
        }
        this.effect = effect;
    }

    /**
     * Records an object hit in the step, the lowest kept.
     *
     * @param other The object hit.
     */
    void hit(long other)
    {
        if (hit == World.NO_OBJECT || other < hit)
        {
            hit = other;
        }
    }

    /**
     * Records a contact with a solid tile in the step.
     */
    void touch()
    {
        touched = true;
    }

    /**
     * Returns the end of the step, by priority: an object hit, a solid tile touched when the tiles end it, the end of
     * the life.
     *
     * @param expiring {@code true} if the life of the projectile ends in the step.
     * @return The end, {@code null} if the projectile flies on.
     */
    ProjectileEnd getEnd(boolean expiring)
    {
        final ProjectileEnd end;
        if (hit != World.NO_OBJECT)
        {
            end = ProjectileEnd.HIT_OBJECT;
        }
        else if (touched && hittingTiles)
        {
            end = ProjectileEnd.HIT_TILE;
        }
        else if (expiring)
        {
            end = ProjectileEnd.EXPIRED;
        }
        else
        {
            end = null;
        }
        return end;
    }

    /**
     * Returns the lowest object hit in the step.
     *
     * @return The object, {@link World#NO_OBJECT} for none.
     */
    long getHit()
    {
        return hit;
    }

    /**
     * Forgets the hits and the contacts of the step.
     */
    void clearStep()
    {
        hit = World.NO_OBJECT;
        touched = false;
    }
}
