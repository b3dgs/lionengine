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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Tests the pace of the game (ADR-0314): the units walk 1.5 times faster than the values of the page (ADR-0283
 * decision 9), the training and the building take 0.8 times their time (ADR-0272, "Units and buildings"), a stroke on
 * a tree and a trip in a mine 0.8 times theirs (ADR-0272 decision 15), so that every ratio between two kinds stays.
 */
final class SpeedTest
{
    /** Factor of the walk. */
    private static final double WALK = 1.5;
    /** Factor of the times. */
    private static final double TIME = 0.8;
    /** Tolerance of a value. */
    private static final double EPSILON = 1E-9;
    /** The speeds of the page, in meters per second. */
    private static final Map<Kind, Double> PAGE_SPEEDS = Map.of(Kind.GOBLIN_DIGGER,
                                                                Double.valueOf(1.85),
                                                                Kind.GOBLIN_RAIDER,
                                                                Double.valueOf(1.6),
                                                                Kind.GOBLIN_SLINGER,
                                                                Double.valueOf(1.6),
                                                                Kind.BONE_THRALL,
                                                                Double.valueOf(1.6),
                                                                Kind.SKELETON_GUARD,
                                                                Double.valueOf(1.3),
                                                                Kind.SKELETON_ARCHER,
                                                                Double.valueOf(1.3));
    /** The times of the page to train a unit, in seconds. */
    private static final Map<Kind, Double> PAGE_TRAINING = Map.of(Kind.GOBLIN_DIGGER,
                                                                  Double.valueOf(8.0),
                                                                  Kind.GOBLIN_RAIDER,
                                                                  Double.valueOf(13.0),
                                                                  Kind.GOBLIN_SLINGER,
                                                                  Double.valueOf(15.0),
                                                                  Kind.BONE_THRALL,
                                                                  Double.valueOf(10.0),
                                                                  Kind.SKELETON_GUARD,
                                                                  Double.valueOf(16.0),
                                                                  Kind.SKELETON_ARCHER,
                                                                  Double.valueOf(18.0));
    /** The work of the page to build a building, in seconds of one worker. */
    private static final Map<Kind, Double> PAGE_WORK = Map.of(Kind.GREAT_HUT,
                                                              Double.valueOf(50.0),
                                                              Kind.CRYPT,
                                                              Double.valueOf(60.0),
                                                              Kind.MUSHROOM_FARM,
                                                              Double.valueOf(20.0),
                                                              Kind.GRAVEYARD,
                                                              Double.valueOf(25.0),
                                                              Kind.WAR_CAMP,
                                                              Double.valueOf(38.0),
                                                              Kind.BONE_KEEP,
                                                              Double.valueOf(45.0));

    /**
     * Each unit walks 1.5 times the speed of the page; a building does not walk; the goblins stay faster.
     */
    @Test
    void testWalk()
    {
        for (final Kind kind : Kind.values())
        {
            final double page = kind.isUnit() ? PAGE_SPEEDS.get(kind).doubleValue() : 0.0;
            assertEquals(page * WALK, kind.getSpeed(), EPSILON, kind.name());
        }
        assertTrue(Kind.GOBLIN_RAIDER.getSpeed() > Kind.SKELETON_GUARD.getSpeed());
        assertTrue(Kind.GOBLIN_DIGGER.getSpeed() > Kind.BONE_THRALL.getSpeed());
    }

    /**
     * Each unit trains and each building is built in 0.8 times the time of the page.
     */
    @Test
    void testTimes()
    {
        for (final Kind kind : Kind.values())
        {
            final Map<Kind, Double> page = kind.isUnit() ? PAGE_TRAINING : PAGE_WORK;
            assertEquals(page.get(kind).doubleValue() * TIME, kind.getTime(), EPSILON, kind.name());
        }
    }

    /**
     * A stroke on a tree takes 0.48 s and a trip in a mine 1.6 s, 0.8 times the values of the page; the hammer of a site
     * keeps its stroke, the work of a building being its time.
     */
    @Test
    void testWork()
    {
        assertEquals(0.6 * TIME, Labor.STROKE, EPSILON);
        assertEquals(2.0 * TIME, Labor.MINE_TIME, EPSILON);
        assertEquals(0.8, Labor.HAMMER, EPSILON);
    }
}
