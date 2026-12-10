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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests a group ordered to attack a target at short range (owner's report "buggy collision on group attack too close
 * to target"): the melee units spread around the target into free posts ({@link Posts}) and stop there, apart and
 * still, instead of walking into its middle, stacking on each other and drifting while they strike.
 */
final class SurroundTest
{
    /** The middle of the field. */
    private static final double MIDDLE = 32.5;
    /** Steps given to a group to reach its posts around a unit: 4 s. */
    private static final int SETTLE = 240;
    /** Steps given to a group to reach its posts around a building, the farthest walking round it: 6 s. */
    private static final int SETTLE_BUILDING = 360;
    /** Steps the group is watched once at its posts: 1 s. */
    private static final int WATCH = 60;
    /** Tolerance of a distance, in meters. */
    private static final double EPSILON = 1E-9;
    /** Least distance between two attackers, in meters: no overlap. */
    private static final double APART = 0.7;
    /** Most way an attacker walks while it holds its post for the watch, in meters: no drift, no jitter. */
    private static final double STILL = 0.15;

    /**
     * Places a block of units of side 1, three by row, 0.6 m apart, left of a point.
     *
     * @param arena The match.
     * @param kind Their kind.
     * @param count Their number.
     * @param x The horizontal coordinate of the first one, in meters.
     * @param y The vertical coordinate of the first one, in meters.
     * @return Their ids.
     */
    private static long[] block(Arena arena, Kind kind, int count, double x, double y)
    {
        final long[] units = new long[count];
        for (int i = 0; i < count; i++)
        {
            units[i] = arena.unit(kind, 1, x - i % 3 * 0.6, y + i / 3 * 0.6);
        }
        return units;
    }

    /**
     * Runs the attack of a group and checks the group: every unit within the reach of its blows of the target (its
     * range and {@link Combat#REACH}) unless it waits on a waiting post, no two units nearer than {@value #APART} m, none walking more than {@value #STILL} m while the
     * group is watched.
     *
     * @param arena The match.
     * @param units The group.
     * @param target The target.
     * @param settle The steps given to the group to reach its posts.
     * @return The positions of the group at the end, {@code x, y} pairs.
     */
    private static double[] surround(Arena arena, long[] units, long target, int settle)
    {
        final Board board = arena.getMatch().getBoard();
        arena.attack(1, units, target);
        arena.run(settle);
        final double[] last = positions(board, units);
        final double[] walked = new double[units.length];
        for (int step = 0; step < WATCH; step++)
        {
            arena.step();
            final double[] now = positions(board, units);
            for (int i = 0; i < units.length; i++)
            {
                walked[i] += Math.hypot(now[i * 2] - last[i * 2], now[i * 2 + 1] - last[i * 2 + 1]);
            }
            System.arraycopy(now, 0, last, 0, now.length);
            for (int i = 0; i < units.length; i++)
            {
                final double reach = Combat.distance(board, now[i * 2], now[i * 2 + 1], target);
                final int post = board.getUnit(units[i]).getFight().getPost();
                final boolean waits = post >= Posts.countInner(board, target);
                final int index = i;
                assertTrue(waits || reach <= board.getUnit(units[i]).getKind().getRange() + Combat.REACH,
                           () -> "Unit " + index + " out of reach: " + reach);
                for (int j = i + 1; j < units.length; j++)
                {
                    final double apart = Math.hypot(now[i * 2] - now[j * 2], now[i * 2 + 1] - now[j * 2 + 1]);
                    final int other = j;
                    assertTrue(apart >= APART, () -> "Units " + index + " and " + other + " overlap: " + apart);
                }
            }
        }
        for (int i = 0; i < units.length; i++)
        {
            final double way = walked[i];
            final int index = i;
            assertTrue(way <= STILL, () -> "Unit " + index + " drifts: " + way);
        }
        return last;
    }

    /**
     * Returns the positions of units.
     *
     * @param board The objects.
     * @param units The units.
     * @return Their positions, {@code x, y} pairs.
     */
    private static double[] positions(Board board, long[] units)
    {
        final double[] positions = new double[units.length * 2];
        for (int i = 0; i < units.length; i++)
        {
            final Transformable position = board.getPosition(units[i]);
            positions[i * 2] = position.getX();
            positions[i * 2 + 1] = position.getY();
        }
        return positions;
    }

    /**
     * Runs the attack of six thralls on an archer standing 1 m from them: one blow takes 2 from the archer, which needs
     * five shots to kill a thrall, longer than the test.
     *
     * @return The positions of the thralls at the end.
     */
    private static double[] surroundArcher()
    {
        try (Arena arena = new Arena(Fog.OFF))
        {
            final long archer = arena.unit(Kind.SKELETON_ARCHER, 2, MIDDLE, MIDDLE);
            final long[] thralls = block(arena, Kind.BONE_THRALL, 6, MIDDLE - 1.0, MIDDLE - 0.3);
            final double[] positions = surround(arena, thralls, archer, SETTLE);
            final Board board = arena.getMatch().getBoard();
            final Transformable middle = board.getPosition(archer);
            assertTrue(Math.hypot(middle.getX() - MIDDLE, middle.getY() - MIDDLE) < Steer.SEPARATION_RADIUS,
                       "Target pushed away");
            int waiting = 0;
            for (final long thrall : thralls)
            {
                waiting += board.getUnit(thrall).getFight().getPost() >= Posts.INNER_POSTS ? 1 : 0;
            }
            assertEquals(thralls.length - Posts.INNER_POSTS, waiting);
            return positions;
        }
    }

    /**
     * Six thralls ordered to attack an archer 1 m from them: five stand around it on its first posts, in range, the
     * sixth waits on a waiting post; apart and still, the archer not pushed away; two runs give the same positions
     * (lockstep).
     */
    @Test
    void testSurroundUnit()
    {
        final double[] first = surroundArcher();
        assertArrayEquals(first, surroundArcher());
    }

    /**
     * Nine thralls ordered to attack a crypt 0.5 m from them stand beside it, in range, apart and still.
     */
    @Test
    void testSurroundBuilding()
    {
        try (Arena arena = new Arena(Fog.OFF))
        {
            final int x = (int) MIDDLE;
            final long crypt = arena.building(Kind.CRYPT, 2, x, x);
            final long[] thralls = block(arena, Kind.BONE_THRALL, 9, x - 0.5, x - 0.3);
            surround(arena, thralls, crypt, SETTLE_BUILDING);
        }
    }

    /**
     * The first posts around a unit are within the close range and apart by more than the separation radius, out of
     * it from the target; the posts around a building are distinct cells around it, the first ones beside its sides,
     * within the close range.
     */
    @Test
    void testPosts()
    {
        try (Arena arena = new Arena(Fog.OFF))
        {
            final Board board = arena.getMatch().getBoard();
            final Posts posts = new Posts(board, arena.getMatch().getGround());
            final long archer = arena.unit(Kind.SKELETON_ARCHER, 2, MIDDLE, MIDDLE);
            final double[] point = new double[2];
            final double[] first = new double[2];
            assertEquals(Posts.INNER_POSTS + Posts.OUTER_POSTS, Posts.count(board, archer));
            for (int post = 0; post < Posts.INNER_POSTS; post++)
            {
                assertTrue(posts.locate(archer, post, point));
                final double away = Combat.distance(board, point[0], point[1], archer);
                assertEquals(Posts.INNER, away, EPSILON);
                assertTrue(away >= Steer.SEPARATION_RADIUS - EPSILON && away <= Kind.BONE_THRALL.getRange());
                posts.locate(archer, (post + 1) % Posts.INNER_POSTS, first);
                assertTrue(Math.hypot(point[0] - first[0], point[1] - first[1]) > Steer.SEPARATION_RADIUS);
            }

            final int x = (int) MIDDLE;
            final long crypt = arena.building(Kind.CRYPT, 2, x, x);
            final int size = Kind.CRYPT.getSize();
            final int count = Posts.count(board, crypt);
            assertEquals((size + 2) * (size + 2) - size * size + (size + 4) * (size + 4) - (size + 2) * (size + 2), count);
            assertEquals(4 * size, Posts.countInner(board, crypt));
            final boolean[] cells = new boolean[(size + 4) * (size + 4)];
            for (int post = 0; post < count; post++)
            {
                assertTrue(posts.locate(crypt, post, point));
                final int cell = ((int) point[1] - x + 2) * (size + 4) + (int) point[0] - x + 2;
                assertTrue(!cells[cell], "Post " + post + " on a cell taken");
                cells[cell] = true;
                final double away = Combat.distance(point[0], point[1], board.getBuilding(crypt));
                if (post < Posts.countInner(board, crypt))
                {
                    assertEquals(0.5, away, EPSILON);
                }
                else
                {
                    assertTrue(away > 0.5 && away <= Math.hypot(1.5, 1.5) + EPSILON, "Post " + post + " at " + away);
                }
            }
        }
    }
}
