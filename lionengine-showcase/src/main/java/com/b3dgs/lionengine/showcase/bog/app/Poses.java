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
package com.b3dgs.lionengine.showcase.bog.app;

import java.util.List;

import com.b3dgs.lionengine.showcase.bog.Chore;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Load;
import com.b3dgs.lionengine.showcase.bog.Unit;

/**
 * The pose a unit is drawn in (real-time-strategy.md, "Files and formats"), read from its trait by the view: the rows
 * of the sheets of the units, idle and walk for every unit, and for the workers the walk with wood or gold, the stroke
 * on a tree and the hammer stroke on a site.
 */
final class Poses
{
    /** Pose: standing. */
    static final int IDLE = 0;
    /** Pose: walking. */
    static final int WALK = 1;
    /** Pose: walking with wood. */
    static final int CARRY_WOOD = 2;
    /** Pose: walking with gold. */
    static final int CARRY_GOLD = 3;
    /** Pose: striking a tree. */
    static final int STRIKE = 4;
    /** Pose: hammering a site. */
    static final int HAMMER = 5;
    /** An attack (ADR-0286). */
    static final int ATTACK = 6;
    /** The starts of the names of the animations of the poses, by pose. */
    static final List<String> NAMES = List.of("idle-",
                                              "walk-",
                                              "carrywood-",
                                              "carrygold-",
                                              "strike-",
                                              "build-",
                                              "attack-");

    /**
     * Hides the constructor of a utility class.
     */
    private Poses()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Tells whether a kind of unit has a pose.
     *
     * @param kind The kind.
     * @param pose The pose.
     * @return {@code true} for every pose of a worker, and for the rest, the walk and the attack of a soldier.
     */
    static boolean has(Kind kind, int pose)
    {
        return kind.isWorker() || pose == IDLE || pose == WALK || pose == ATTACK;
    }

    /**
     * Returns the pose of a unit.
     *
     * @param unit The unit.
     * @return The pose: a unit attacking; a worker walking (with wood or gold), striking, hammering, or idle; another
     *         unit walking or idle.
     */
    static int of(Unit unit)
    {
        final int pose;
        if (unit.getFight().isStriking())
        {
            pose = ATTACK;
        }
        else if (!unit.getKind().isWorker())
        {
            pose = unit.isWalking() ? WALK : IDLE;
        }
        else if (unit.isWalking())
        {
            pose = walking(unit.getChore().getLoad());
        }
        else
        {
            pose = working(unit.getChore().getAction());
        }
        return pose;
    }

    /**
     * Returns the pose of a worker walking.
     *
     * @param load What it carries.
     * @return The walk, with wood or with gold.
     */
    private static int walking(Load load)
    {
        final int pose;
        if (load == Load.WOOD)
        {
            pose = CARRY_WOOD;
        }
        else
        {
            pose = load == Load.GOLD ? CARRY_GOLD : WALK;
        }
        return pose;
    }

    /**
     * Returns the pose of a worker standing.
     *
     * @param action Its action.
     * @return The stroke, the hammer stroke, or idle.
     */
    private static int working(int action)
    {
        final int pose;
        if (action == Chore.STRIKE)
        {
            pose = STRIKE;
        }
        else
        {
            pose = action == Chore.BUILD ? HAMMER : IDLE;
        }
        return pose;
    }
}
