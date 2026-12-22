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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests the posts of the close combat units around the targets they chose themselves (ADR-0308): a group on an
 * attack-move spreads into distinct posts around the enemy it meets, and a unit left without a first post turns to
 * another enemy with one left instead of waiting.
 */
final class AutoPostsTest
{
    /** The middle of the field. */
    private static final double MIDDLE = 32.5;
    /** Most steps given to the group to take its posts: 3 s. */
    private static final int MOST = 180;
    /** Steps given to the group to choose its targets: 1 s. */
    private static final int CHOOSE = 60;

    /**
     * Places a block of six raiders of side 1, three by row, 0.6 m apart, left of a point.
     *
     * @param arena The match.
     * @param x The horizontal coordinate of the first one, in meters.
     * @param y The vertical coordinate of the first one, in meters.
     * @return Their ids.
     */
    private static long[] raiders(Arena arena, double x, double y)
    {
        final long[] units = new long[6];
        for (int i = 0; i < units.length; i++)
        {
            units[i] = arena.unit(Kind.GOBLIN_RAIDER, 1, x - i % 3 * 0.6, y + i / 3 * 0.6);
        }
        return units;
    }

    /**
     * Tells whether every unit of a group holds a post around its target.
     *
     * @param board The objects.
     * @param units The group.
     * @param target The target.
     * @return {@code true} if every one holds a post.
     */
    private static boolean isPosted(Board board, long[] units, long target)
    {
        boolean posted = true;
        for (final long unit : units)
        {
            final Fight fight = board.getUnit(unit).getFight();
            posted &= fight.getTarget() == target && fight.getPost() != Fight.NO_POST;
        }
        return posted;
    }

    /**
     * Sends six raiders on an attack-move past a guard until they hold their posts around it.
     *
     * @return The posts of the raiders, then their positions in millimeters.
     */
    private static long[] meetGuard()
    {
        try (Arena arena = new Arena(Fog.OFF))
        {
            final long guard = arena.unit(Kind.SKELETON_GUARD, 2, MIDDLE, MIDDLE);
            final long[] units = raiders(arena, MIDDLE - 2.0, MIDDLE - 0.3);
            arena.order(OrderType.ATTACK_MOVE, 1, units, MIDDLE + 6.0, MIDDLE);
            final Board board = arena.getMatch().getBoard();
            assertTrue(arena.until(() -> isPosted(board, units, guard), MOST));
            final long[] result = new long[units.length * 3];
            for (int i = 0; i < units.length; i++)
            {
                final Transformable position = board.getPosition(units[i]);
                result[i] = board.getUnit(units[i]).getFight().getPost();
                result[units.length + i * 2] = Math.round(position.getX() * 1000.0);
                result[units.length + i * 2 + 1] = Math.round(position.getY() * 1000.0);
            }
            return result;
        }
    }

    /**
     * Six raiders on an attack-move meet a guard: each takes its own post around it, five on its first posts and the
     * sixth on a waiting one, with no other enemy to turn to; two runs give the same posts and positions (lockstep).
     */
    @Test
    void testPostsOnAttackMove()
    {
        final long[] first = meetGuard();
        int inner = 0;
        for (int i = 0; i < 6; i++)
        {
            inner += first[i] < Posts.INNER_POSTS ? 1 : 0;
            for (int j = i + 1; j < 6; j++)
            {
                assertNotEquals(first[i], first[j]);
            }
        }
        assertEquals(Posts.INNER_POSTS, inner);
        assertArrayEquals(first, meetGuard());
    }

    /**
     * Six raiders on an attack-move meet a guard, five on its first posts and the sixth waiting; a second guard comes
     * near: the sixth turns to it instead of waiting.
     */
    @Test
    void testTurnToFreeTarget()
    {
        try (Arena arena = new Arena(Fog.OFF))
        {
            final long near = arena.unit(Kind.SKELETON_GUARD, 2, MIDDLE, MIDDLE);
            final long[] units = raiders(arena, MIDDLE - 2.0, MIDDLE - 0.3);
            arena.order(OrderType.ATTACK_MOVE, 1, units, MIDDLE + 6.0, MIDDLE);
            final Board board = arena.getMatch().getBoard();
            assertTrue(arena.until(() -> isPosted(board, units, near), MOST));
            final long far = arena.unit(Kind.SKELETON_GUARD, 2, MIDDLE + 1.5, MIDDLE + 2.5);
            arena.run(CHOOSE);
            int nearer = 0;
            int farther = 0;
            for (final long unit : units)
            {
                final long target = board.getUnit(unit).getFight().getTarget();
                nearer += target == near ? 1 : 0;
                farther += target == far ? 1 : 0;
            }
            final String shares = "Guards fought by " + nearer + " and " + farther;
            assertTrue(nearer <= Posts.INNER_POSTS, shares);
            assertTrue(farther >= 1, shares);
            assertEquals(units.length, nearer + farther);
        }
    }
}
