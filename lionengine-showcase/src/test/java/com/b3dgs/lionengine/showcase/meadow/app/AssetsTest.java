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
package com.b3dgs.lionengine.showcase.meadow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the images of the game: the picture of the loop fits the track the fox runs on (ADR-0312).
 */
final class AssetsTest
{
    /** Radius of the track of the loop drawn, the inner edge of its ring, in meters (56 pixels). */
    private static final double LOOP_RADIUS = 1.75;
    /** Degrees of a full turn. */
    private static final int FULL_TURN = 360;
    /** First angle of the ring of the loop above the ground, from its bottom, in degrees. */
    private static final int RING_FIRST = 30;
    /** Angle between two checks of the ring of the loop, in degrees. */
    private static final int RING_STEP = 10;
    /** Distance inside the circle of the loop that is empty, in pixels. */
    private static final double RING_HOLE = 3.0;
    /** Depth of the ring of the loop beyond its circle, in pixels. */
    private static final int RING_DEPTH = 7;

    /** The renderer holding the textures of the assets. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The assets. */
    private final Assets assets = new Assets(Assets.createResources(), backend.getTextureStore());

    /**
     * Creates the test.
     */
    AssetsTest()
    {
        super();
    }

    /**
     * Releases the assets.
     */
    @AfterEach
    void release()
    {
        assets.release();
    }

    /**
     * The picture of the loop holds its back and its front, of {@value Assets#LOOP_WIDTH} by
     * {@value Assets#LOOP_HEIGHT} pixels, together a ring on the circle the fox runs on: empty well inside
     * {@value #LOOP_RADIUS} meters, opaque from it to the outer edge of the ring at every angle above the ground.
     */
    @Test
    void testLoopPicture()
    {
        final SpriteSheet sheet = assets.getLoop();
        assertEquals(2, sheet.getCellCount());
        assertEquals(Assets.LOOP_WIDTH, sheet.getCellWidth());
        assertEquals(Assets.LOOP_HEIGHT, sheet.getCellHeight());
        final double radius = LOOP_RADIUS * Assets.CELL;
        for (int angle = RING_FIRST; angle <= FULL_TURN - RING_FIRST; angle += RING_STEP)
        {
            assertFalse(isRing(sheet, angle, radius - RING_HOLE), "Hole at " + angle);
            for (int depth = 0; depth < RING_DEPTH; depth++)
            {
                assertTrue(isRing(sheet, angle, radius + depth), "Ring at " + angle + ", " + depth);
            }
        }
    }

    /**
     * Tells whether the back or the front of the loop is opaque at a point of the picture.
     *
     * @param sheet The picture of the loop.
     * @param angle The angle from the bottom of the ring, counterclockwise, in degrees.
     * @param distance The distance from the center of the ring, in pixels.
     * @return {@code true} if one of the two cells is opaque there.
     */
    private boolean isRing(SpriteSheet sheet, int angle, double distance)
    {
        final int texture = sheet.getImage().getTexture();
        final int[] pixels = backend.getPixels(texture);
        final int width = backend.getTextureWidth(texture);
        final double radians = Math.toRadians(angle);
        final int x = (int) Math.floor(Assets.LOOP_WIDTH / 2.0 + Math.sin(radians) * distance);
        final int y = (int) Math.floor(Assets.LOOP_WIDTH / 2.0 + Math.cos(radians) * distance);
        boolean opaque = false;
        for (int cell = 0; cell < sheet.getCellCount(); cell++)
        {
            final int pixel = pixels[(sheet.getCellY(cell) + y) * width + sheet.getCellX(cell) + x];
            opaque = opaque || pixel >>> 24 == 0xFF;
        }
        return opaque;
    }
}
