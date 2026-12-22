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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Regression tests of the rounding of {@link HangSystem}: a climb onto a ledge and a climb down along its side are
 * never refused because a side of the box computed from its center is one unit in the last place beyond the solid tile
 * it touches (REQ-STD-024, ADR-0426, ADR-0444, ADR-0463).
 */
final class HangRoundingTest
{
    /** Columns of the grids. */
    private static final int COLUMNS = 14;
    /** Rows of the grids. */
    private static final int ROWS = 14;
    /** The column of the ledge. */
    private static final int LEDGE = 10;
    /** The highest top of a ledge, in meters. */
    private static final int TOPS = 8;
    /** The place of the hands beyond the side of the box, in meters. */
    private static final double REACH = 0.1;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** The column of the ledge before a wall, where the sides of {@link #WIDTHS} round beyond the wall. */
    private static final int WALL_LEDGE = 2;
    /** Widths of the boxes put against a wall, in meters. */
    private static final double[] WIDTHS =
    {
        0.36, 0.44, 0.5
    };
    /** Steps enough to catch the edge. */
    private static final int CATCH = 60;
    /** Steps enough to stand still. */
    private static final int SETTLE = 10;
    /** Tolerance of a position. */
    private static final double EPSILON = 1.0E-9;

    /**
     * Creates a scene with a ledge and a box hanging from its edge, against its left side.
     *
     * @param ledge The column of the ledge.
     * @param top The top of the ledge, in rows.
     * @param width The width of the box, in meters.
     * @param height The height of the box, in meters.
     * @return The scene, its box the first object, hanging.
     */
    private static HangScene createHanging(int ledge, int top, double width, double height)
    {
        final HangScene scene = new HangScene(COLUMNS, ROWS);
        scene.tiles.fill(ledge, 0, COLUMNS - ledge, top);
        scene.marks.set(ledge, top - 1, 1, HangScene.EDGE.marks());
        final long id = scene.add(ledge - width * HALF, top + 1.0);
        scene.collidables.get(id).setSize(width, height);
        scene.hanger(id).setHands(width * HALF + REACH, 0.0);
        scene.stepUntilHanging(id, CATCH);
        assertTrue(scene.hanger(id).isHanging());
        return scene;
    }

    /**
     * A box climbs onto a ledge of any height, stands on it, then climbs down along its side and climbs up again.
     *
     * @param width The width of the box, in meters.
     * @param height The height of the box, in meters.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.5, 1.1", "0.5, 1.3", "0.5, 1.8", "0.3, 1.1", "0.7, 1.3", "0.9, 1.8"
    })
    void testClimbAndDescend(double width, double height)
    {
        for (int top = 1; top <= TOPS; top++)
        {
            final String at = "Top " + top;
            final HangScene scene = createHanging(LEDGE, top, width, height);
            final long id = scene.system.getQuery().getId(0);

            assertTrue(scene.system.climb(id), at);
            scene.step(SETTLE);

            assertEquals(HangState.FREE, scene.hanger(id).getState(), at);
            assertEquals(top + height * HALF, scene.transformables.get(id).getY(), EPSILON, at);
            assertEquals(LEDGE + REACH, scene.getX(id), EPSILON, at);
            assertTrue(scene.jumpables.get(id).isGrounded(), at);

            assertTrue(scene.system.descend(id), at);
            scene.step(SETTLE);

            assertTrue(scene.hanger(id).isHanging(), at);
            assertTrue(scene.system.climb(id), at);
        }
    }

    /**
     * A box that climbs onto a ledge as wide as it, against a wall, stands there: the rounding of its side does not
     * make the push-out take the wall for a floor.
     *
     * @param height The height of the box, in meters.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        1.1, 1.3, 1.8
    })
    void testClimbAgainstWall(double height)
    {
        for (final double width : WIDTHS)
        {
            for (int top = 1; top <= TOPS; top++)
            {
                final HangScene scene = createHanging(WALL_LEDGE, top, width, height);
                final long id = scene.system.getQuery().getId(0);
                scene.hanger(id).setHands(1.0, 0.0);
                scene.tiles.fill(WALL_LEDGE + 1, top, 1, 3);

                assertTrue(scene.system.climb(id));
                scene.step(SETTLE);

                assertEquals(top + height * HALF, scene.transformables.get(id).getY(), EPSILON, "Top " + top);
                assertTrue(scene.jumpables.get(id).isGrounded());
            }
        }
    }

    /**
     * A box that climbed down along the side of a ledge, then lets go, falls along that side: it is not put back on the
     * ledge by the push-out.
     *
     * @param width The width of the box, in meters.
     * @param height The height of the box, in meters.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.38, 1.1", "0.63, 1.3", "0.88, 1.8", "0.5, 1.8"
    })
    void testFallAfterDescent(double width, double height)
    {
        for (int top = 1; top <= TOPS; top++)
        {
            final HangScene scene = createHanging(LEDGE, top, width, height);
            final long id = scene.system.getQuery().getId(0);
            assertTrue(scene.system.climb(id));
            scene.step(SETTLE);
            assertTrue(scene.system.descend(id));
            scene.step(2);

            assertTrue(scene.system.release(id));
            scene.step(SETTLE);

            assertTrue(scene.transformables.get(id).getY() < top - height * HALF, "Top " + top);
        }
    }
}
