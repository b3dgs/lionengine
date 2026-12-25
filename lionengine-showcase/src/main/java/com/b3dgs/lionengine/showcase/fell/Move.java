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
package com.b3dgs.lionengine.showcase.fell;

/**
 * What a soldier does. A view poses it from its move, its zone and its progress ({@link Soldier#getProgress()}).
 *
 * @since 11.0.0
 */
public enum Move
{
    /** Stands ready. */
    STAND,
    /** Walks, forward or backward: the pose follows {@link Soldier#getStride()}. */
    WALK,
    /** Hops: the height is {@link Soldier#getHeight()}. */
    JUMP,
    /** Raises its weapon before a strike of its zone; it can still step, at a slower pace. */
    WINDUP,
    /** Strikes its zone: the only moment an attack lands. */
    STRIKE,
    /** Brings its weapon back after a strike, open to an attack. */
    RECOVER,
    /** Holds a guard of its zone; it can still step, at a slower pace. */
    GUARD,
    /** Thrown off balance: its strike was parried. */
    PARRIED,
    /** Shaken by a hit of its zone, or by a clash. */
    STAGGER,
    /** Out of breath, its guard broken: it can only drag its feet. */
    EXHAUSTED,
    /** Falls, killed by a blow of its zone, then lies on the ground with a progress of {@code 1}. */
    FALL,
    /** Raises its weapon, the round won. */
    VICTORY;

    /**
     * Tells whether the soldier may start an attack, a guard, a hop or a walk.
     *
     * @return {@code true} for {@link #STAND}, {@link #WALK} and {@link #GUARD}.
     */
    boolean isFree()
    {
        return this == STAND || this == WALK || this == GUARD;
    }

    /**
     * Tells whether the soldier is defenseless for a while after its own mistake.
     *
     * @return {@code true} for {@link #PARRIED} and {@link #EXHAUSTED}.
     */
    boolean isOpen()
    {
        return this == PARRIED || this == EXHAUSTED;
    }

    /**
     * Tells whether the move is a part of an attack.
     *
     * @return {@code true} for {@link #WINDUP}, {@link #STRIKE} and {@link #RECOVER}.
     */
    boolean isAttack()
    {
        return this == WINDUP || this == STRIKE || this == RECOVER;
    }

    /**
     * Tells whether the move stops the return of the endurance.
     *
     * @return {@code true} for {@link #WINDUP}, {@link #STRIKE} and {@link #GUARD}.
     */
    boolean isEffort()
    {
        return this == WINDUP || this == STRIKE || this == GUARD;
    }
}
