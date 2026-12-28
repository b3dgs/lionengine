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

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays {@link TouchControlsExample} with scripted fingers: the stick walks and the button jumps while another finger
 * picks a place, drags the view or swipes, and the keys still play (REQ-DOC-001, REQ-IN-019, REQ-IN-020, ADR-0551).
 */
final class TouchControlsExampleTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 0.1;
    /** Finger on the stick. */
    private static final int LEFT_THUMB = 0;
    /** Finger on the button or on the world. */
    private static final int RIGHT_THUMB = 1;

    /** Backend of the test. */
    private final RecordingBackend backend = new RecordingBackend();
    /** Sheet of the font. */
    private SheetGroup sheets;
    /** The game. */
    private TouchControlsExample game;

    /**
     * Creates the game on a font image built in memory.
     *
     * @throws IOException If the image cannot be written.
     */
    @BeforeEach
    void setUp() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(MenuExample.FONT_IMAGE))
        {
            output.write(PngWriter.rgba(128, 24, new int[128 * 24]).write());
        }
        sheets = new SheetGroup(new ImageCache(new Resources(memory), backend));
        game = new TouchControlsExample(TitleMenu.createTheme(sheets), backend);
    }

    /**
     * Releases the game.
     */
    @AfterEach
    void tearDown()
    {
        game.close();
        sheets.release();
    }

    /**
     * Moves a finger, and runs one step.
     *
     * @param pointer The finger.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param inside {@code true} while it touches.
     */
    private void step(int pointer, double x, double y, boolean inside)
    {
        game.getInput().setPointer(pointer, x, y, inside);
        game.getInput().advance();
        game.update(STEP);
    }

    /**
     * The left thumb walks while the right one jumps, without playing the world.
     */
    @Test
    void testControls()
    {
        game.getInput().press(PointerButton.LEFT);
        step(LEFT_THUMB, 60.0, 120.0, true);
        step(LEFT_THUMB, 60.0 + TouchControlsExample.RADIUS, 120.0, true);
        assertEquals(TouchControlsExample.SPEED * STEP, game.getHeroX(), 1E-9);
        assertEquals(0.0, game.getHeroY());

        step(RIGHT_THUMB, TouchControlsExample.BUTTON_X + 4.0, TouchControlsExample.BUTTON_Y + 4.0, true);
        assertEquals(1, game.getJumps());
        assertEquals(2.0 * TouchControlsExample.SPEED * STEP, game.getHeroX(), 1E-9);
        step(RIGHT_THUMB, TouchControlsExample.BUTTON_X + 4.0, TouchControlsExample.BUTTON_Y + 4.0, false);
        assertEquals(0.0, game.getPickedX());

        final CommandBuffer commands = new CommandBuffer(TouchControlsExample.WIDTH, TouchControlsExample.HEIGHT, 256);
        game.render(commands);
        assertTrue(commands.size() > 1 + "JUMP".length());
    }

    /**
     * A tap picks the place under it, in the view a drag moved, and a swipe opens the bag.
     */
    @Test
    void testWorld()
    {
        step(RIGHT_THUMB, 200.0, 40.0, true);
        step(RIGHT_THUMB, 180.0, 50.0, true);
        for (int i = 0; i < 5; i++)
        {
            step(RIGHT_THUMB, 180.0, 50.0, true);
        }
        step(RIGHT_THUMB, 180.0, 50.0, false);
        assertFalse(game.isBagOpen());

        step(RIGHT_THUMB, 100.0, 30.0, true);
        step(RIGHT_THUMB, 100.0, 30.0, false);
        assertEquals(120.0, game.getPickedX());
        assertEquals(20.0, game.getPickedY());

        step(RIGHT_THUMB, 200.0, 40.0, true);
        step(RIGHT_THUMB, 120.0, 40.0, true);
        step(RIGHT_THUMB, 120.0, 40.0, false);
        assertTrue(game.isBagOpen());
        assertEquals(0.0, game.getHeroX());
    }

    /**
     * The keys play the same actions.
     */
    @Test
    void testKeys()
    {
        game.getInput().press(Key.LEFT);
        game.getInput().press(Key.SPACE);
        game.getInput().advance();
        game.update(STEP);
        assertEquals(-TouchControlsExample.SPEED * STEP, game.getHeroX(), 1E-9);
        assertEquals(1, game.getJumps());
    }
}
