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
package com.b3dgs.lionengine.examples.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays {@link ThumbsExample} with scripted fingers, beside the picture as well: walk, hit, jump and block, then the
 * ship moved from a distance (REQ-DOC-001, REQ-IN-022, ADR-0640).
 */
final class ThumbsExampleTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 0.1;
    /** Left thumb. */
    private static final int LEFT = 1;
    /** Right thumb. */
    private static final int RIGHT = 2;

    /** The game. */
    private final ThumbsExample game = new ThumbsExample(new RecordingBackend());

    /**
     * Releases the game.
     */
    @AfterEach
    void tearDown()
    {
        game.close();
    }

    /**
     * Moves a finger, and runs one step.
     *
     * @param pointer The finger.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param touching {@code true} while it touches.
     */
    private void step(int pointer, double x, double y, boolean touching)
    {
        final boolean inside = touching && x >= 0.0 && x < ThumbsExample.WIDTH && y >= 0.0 && y < ThumbsExample.HEIGHT;
        game.getInput().setPointer(pointer, x, y, inside, touching);
        game.getInput().advance();
        game.update(STEP);
    }

    /**
     * The left thumb walks from the border, the right one hits, jumps and blocks.
     */
    @Test
    void testThumbs()
    {
        final double start = game.getX();
        step(LEFT, -60.0, 100.0, true);
        step(LEFT, -60.0 + ThumbsExample.STICK_RADIUS, 100.0, true);
        assertEquals(start + ThumbsExample.SPEED * STEP, game.getX(), 1E-9);

        step(RIGHT, 350.0, 100.0, true);
        assertEquals(1, game.getHits());
        step(RIGHT, 350.0, 80.0, true);
        assertEquals(1, game.getJumps());
        step(RIGHT, 350.0, 130.0, true);
        assertTrue(game.isBlocking());
        step(RIGHT, 350.0, 130.0, false);
        assertFalse(game.isBlocking());

        final CommandBuffer commands = new CommandBuffer(ThumbsExample.WIDTH, ThumbsExample.HEIGHT, 256);
        game.render(commands);
        assertTrue(commands.size() > 0);
    }

    /**
     * The ship goes the way of the finger, which stays away from it.
     */
    @Test
    void testShip()
    {
        game.setShip(true);
        final double x = game.getX();
        final double y = game.getY();
        step(RIGHT, 300.0, 170.0, true);
        step(RIGHT, 290.0, 160.0, true);
        assertEquals(x - 10.0 * ThumbsExample.SHIP_GAIN, game.getX(), 1E-9);
        assertEquals(y - 10.0 * ThumbsExample.SHIP_GAIN, game.getY(), 1E-9);
        assertEquals(0, game.getHits());
    }
}
