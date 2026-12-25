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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Integration tests of the end margin of a {@link Hanger} with the standard pipeline, on a flat line and on one that
 * follows a slope: held past the end within the margin, let go after it, stopped without margin, and the climb down
 * past an end (REQ-STD-024, ADR-0517).
 */
final class HangEndTest
{
    /** The tolerance on a position, in meters. */
    private static final double EPSILON = 1.0E-9;
    /** The mark of the line. */
    private static final int MARK = 1;
    /** The flat line, from 5 to 7 m at 6 m. */
    private static final HangKind FLAT = new HangKind(MARK, true, true);
    /** The step of the moves, in seconds: exact in binary. */
    private static final double EIGHTH = 0.125;
    /** The most steps of a catch from just over a line. */
    private static final int MOST = 10;

    /**
     * Creates a scene with the line and a box hanging from it.
     *
     * @param kind The kind of the line: a slope of 45 degrees from 7 m down to the right to 5 m if it follows its
     *            cells.
     * @param margin The end margin, in meters.
     * @param x The horizontal center of the box, in meters.
     * @param y The height of the line there, in meters.
     * @return The scene, its box the first object.
     */
    private static HangScene createHanging(HangKind kind, double margin, double x, double y)
    {
        final HangScene scene = new HangScene(20, 14, kind);
        scene.marks.set(5, kind.surface() ? 6 : 5, 1, MARK);
        scene.marks.set(6, 5, 1, MARK);
        scene.slopes.set(5, 6, 1.0, 0.0);
        scene.slopes.set(6, 5, 1.0, 0.0);
        scene.collision.setTiles(null);
        final long id = scene.add(x, y + 0.001);
        scene.hanger(id).setEndMargin(margin);
        assertTrue(scene.stepUntilHanging(id, MOST) < MOST);
        assertEquals(y, scene.getTop(id), EPSILON);
        return scene;
    }

    /**
     * A box moving past an end is held at its height until the margin, reached exactly included, then let go where it
     * is, its velocity kept, its delay started and the event reported.
     *
     * @param surface {@code true} for the line that follows its cells.
     * @param side {@code 1} for the right end, {@code -1} for the left one.
     * @param margin The margin, in meters.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "false, 1, 0.0", "false, -1, 0.0", "false, 1, 0.25", "false, -1, 0.25", "true, 1, 0.0", "true, -1, 0.25",
        "true, 1, 0.25", "true, 1, 1.5"
    })
    void testMargin(boolean surface, int side, double margin)
    {
        final double end = side > 0 ? 7.0 : 5.0;
        final double endY = surface ? 6.0 - side : 6.0;
        final double startY = surface ? endY + side * 0.25 : endY;
        final HangKind kind = surface ? HangKind.surface(MARK, true, true) : FLAT;
        final HangScene scene = createHanging(kind, margin, end - side * 0.25, startY);
        final long id = scene.system.getQuery().getId(0);
        final Hanger hanger = scene.hanger(id);
        scene.setVelocity(id, side, 0.0);
        scene.world.update(EIGHTH);

        final int held = 1 + (int) (margin / EIGHTH);
        for (int i = 0; i < held; i++)
        {
            scene.world.update(EIGHTH);

            assertTrue(hanger.isHanging());
            assertEquals(end + side * i * EIGHTH, scene.getX(id));
            assertEquals(endY, scene.getTop(id), EPSILON);
            assertEquals(surface ? -1.0 : 0.0, hanger.getLineGradient(), EPSILON);
            assertEquals(5.0, hanger.getLineMinX(), EPSILON);
            assertEquals(7.0, hanger.getLineMaxX(), EPSILON);
        }
        assertEquals(1, scene.events.size());

        scene.world.update(EIGHTH);

        assertEquals(HangState.FREE, hanger.getState());
        assertEquals(end + side * held * EIGHTH, scene.getX(id));
        assertTrue(scene.getTop(id) < endY);
        assertEquals(side, scene.movables.get(id).getVelocityX());
        assertEquals(Hanger.DEFAULT_DELAY, hanger.getDelayLeft());
        assertEquals(id + " RELEASE 0 5.0 7.0 " + endY, scene.events.get(1));
    }

    /**
     * A box past the end within the margin comes back onto the line.
     */
    @Test
    void testComeBack()
    {
        final HangScene scene = createHanging(HangKind.surface(MARK, true, true), 0.5, 6.875, 5.125);
        final long id = scene.system.getQuery().getId(0);
        scene.setVelocity(id, 1.0, 0.0);
        scene.world.update(0.5);
        assertEquals(7.375, scene.getX(id));
        assertEquals(5.0, scene.getTop(id), EPSILON);

        scene.setVelocity(id, -1.0, 0.0);
        scene.world.update(0.5);

        assertTrue(scene.hanger(id).isHanging());
        assertEquals(6.875, scene.getX(id));
        assertEquals(5.125, scene.getTop(id), EPSILON);
    }

    /**
     * Without margin the box is stopped at the end of a line, on a slope as on a flat one, however long it moves.
     *
     * @param surface {@code true} for the line that follows its cells.
     * @param y The height of the end, in meters.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "false, 6.0", "true, 5.0"
    })
    void testNoMargin(boolean surface, double y)
    {
        final HangKind kind = surface ? HangKind.surface(MARK, true, true) : FLAT;
        final HangScene scene = createHanging(kind, Hanger.NO_END_MARGIN, 6.875, surface ? 5.125 : 6.0);
        final long id = scene.system.getQuery().getId(0);
        for (int i = 0; i < 20; i++)
        {
            scene.setVelocity(id, 1.0, 0.0);
            scene.world.update(EIGHTH);

            assertTrue(scene.hanger(id).isHanging());
        }

        assertEquals(7.0, scene.getX(id));
        assertEquals(y, scene.getTop(id), EPSILON);
        assertEquals(0.0, scene.movables.get(id).getVelocityX());
        assertEquals(1, scene.events.size());
    }

    /**
     * A box that stands on the last cell with its middle past the end climbs down to hang past it by the margin at
     * most, at the end without margin, and stays held there, whatever the rounding of its place.
     *
     * @param standX The middle of the box standing, in meters.
     * @param handsX The horizontal place of its hands, in meters from the middle of its top.
     * @param margin The end margin, in meters, negative for none.
     * @param hangX The place of its hands hanging, in meters.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "7.125, 0.0, -1.0, 7.0", "7.125, 0.0, 0.0, 7.0", "7.125, 0.0, 0.25, 7.125", "7.2, 0.0, 0.1, 7.1",
        "7.125, 0.48, 0.011, 7.011", "4.875, 0.0, -1.0, 5.0", "4.875, 0.0, 0.25, 4.875", "4.8, 0.0, 0.1, 4.9"
    })
    void testDescendPastEnd(double standX, double handsX, double margin, double hangX)
    {
        final HangScene scene = new HangScene(20, 14, FLAT);
        scene.marks.set(5, 5, 2, MARK);
        scene.platforms.fill(5, 5, 2, 1);
        final long id = scene.add(standX, 6.0 + HangScene.HEIGHT);
        final Hanger hanger = scene.hanger(id);
        hanger.setEndMargin(margin < 0.0 ? Hanger.NO_END_MARGIN : margin);
        hanger.setHands(handsX, 0.0);
        scene.step(2);
        assertTrue(scene.jumpables.get(id).isGrounded());

        assertTrue(scene.system.descend(id));
        scene.step(1);

        assertTrue(hanger.isHanging());
        assertEquals(hangX, scene.getX(id) + handsX, EPSILON);

        scene.step(30);

        assertTrue(hanger.isHanging());
        assertEquals(hangX, scene.getX(id) + handsX, EPSILON);
        assertEquals(6.0, scene.getTop(id), EPSILON);
        assertEquals(List.of(id + " CLIMB 0 5.0 7.0 6.0", id + " CATCH 0 5.0 7.0 6.0"), scene.events);
        assertFalse(scene.jumpables.get(id).isGrounded());
    }

    /**
     * A box that stands past the end of a slope climbs down to hang past it, at the height of the end.
     *
     * @param margin The end margin, in meters, negative for none.
     * @param hangX The place of its hands hanging, in meters.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "0.25, 7.125", "-1.0, 7.0"
    })
    void testDescendPastSlope(double margin, double hangX)
    {
        final HangScene scene = new HangScene(20, 14, HangKind.surface(MARK, true, true));
        scene.marks.set(6, 5, 1, MARK);
        scene.slopes.set(6, 5, 1.0, 0.0);
        final long id = scene.add(7.125, 5.0 + HangScene.HEIGHT);
        scene.jumpables.get(id).setGrounded(true);
        scene.hanger(id).setEndMargin(margin < 0.0 ? Hanger.NO_END_MARGIN : margin);

        assertTrue(scene.system.descend(id));
        scene.step(2);

        assertTrue(scene.hanger(id).isHanging());
        assertEquals(hangX, scene.getX(id), EPSILON);
        assertEquals(5.0, scene.getTop(id), EPSILON);
        assertEquals(-1.0, scene.hanger(id).getLineGradient(), EPSILON);
    }
}
