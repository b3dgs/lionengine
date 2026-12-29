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

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays {@link PagesExample} without a display (REQ-DOC-001, REQ-UI-010, ADR-0594).
 */
final class PagesExampleTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /**
     * Creates the test.
     */
    PagesExampleTest()
    {
        super();
    }

    /**
     * Presses a key for one step, then releases it.
     *
     * @param scene The scene.
     * @param state The input.
     * @param code The code.
     */
    private static void tap(PagesExample scene, InputState state, int code)
    {
        state.press(code);
        scene.update(STEP);
        state.release(code);
        scene.update(STEP);
    }

    /**
     * The settings are opened from the title and the volume changed, back gives the title, and the game is started;
     * every image is released.
     */
    @Test
    void testPlay()
    {
        final InputState state = new InputState(PagesExample.bindings());
        final RecordingBackend backend = new RecordingBackend();
        final Resources resources = MenuDemoSetup.createResources();
        final ImageCache cache = MenuDemoSetup.createCache(resources, backend);
        final CommandBuffer commands = new CommandBuffer(PagesExample.WIDTH, PagesExample.HEIGHT, 256);
        final PagesExample scene = new PagesExample(state, resources, cache, commands, backend);

        scene.enter();
        assertEquals(PagesExample.VOLUME, scene.getVolume());
        tap(scene, state, Key.DOWN);
        tap(scene, state, Key.ENTER);
        tap(scene, state, Key.RIGHT);
        assertEquals(PagesExample.VOLUME + 10, scene.getVolume());
        scene.render(0.0, STEP);
        assertTrue(commands.size() > 0);
        tap(scene, state, Key.ESCAPE);
        tap(scene, state, Key.UP);
        assertFalse(scene.isPlayed());
        tap(scene, state, Key.ENTER);
        assertTrue(scene.isPlayed());

        scene.exit();
        assertEquals(0, cache.size());
    }
}
