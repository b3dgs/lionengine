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
package com.b3dgs.lionengine.examples.launcher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.composition.GameLaunch;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays {@link LaunchExample} without a window, from its options and its factory, as a launcher does: the way to test a
 * whole game headless (REQ-DOC-001, ADR-0487).
 */
final class LaunchExampleTest
{
    /** The folder of the saves, kept between two launches. */
    private final MemoryProvider folder = new MemoryProvider();
    /** The time. */
    private final ControllableClock clock = new ControllableClock();
    /** The platform. */
    private final HeadlessPlatform platform = new HeadlessPlatform(LaunchExample.WIDTH, LaunchExample.HEIGHT);
    /** The renderer. */
    private final RecordingBackend renderer = new RecordingBackend();
    /** The launch of the game. */
    private final GameLaunch launch = new GameLaunch(LaunchExample.createOptions(), platform, renderer, clock);
    /** The keyboard. */
    private final FakeDevice keyboard = new FakeDevice(launch.getInbox(),
                                                       new InputState(new BindingsBuilder().build()));

    /**
     * Creates the test.
     */
    LaunchExampleTest()
    {
        super();
    }

    /**
     * Runs one step.
     */
    private void step()
    {
        clock.advance(LaunchExample.createOptions().loop().stepNanos());
        platform.iterate();
    }

    /**
     * Presses a key for one step, then runs the step where its scene is seen.
     *
     * @param key The key.
     */
    private void tap(int key)
    {
        keyboard.press(key);
        step();
        keyboard.release(key);
        step();
    }

    /**
     * Returns the color of the last frame.
     *
     * @return The tint of its only command.
     */
    private int getColor()
    {
        return renderer.getLastFrame().get(0).getTint();
    }

    /**
     * The title comes first, enter goes to the level and back, escape ends the game, and the launch is counted.
     */
    @Test
    void testPlay()
    {
        launch.setDevice(keyboard);
        launch.openStorage((name, log, readLimit) -> new SaveStore(folder, readLimit));
        launch.start(LaunchExample::create);
        step();
        step();
        assertEquals(LaunchExample.TITLE_COLOR, getColor());
        assertEquals(1, LaunchExample.readLaunches(launch.getContext().getSaves()));
        assertTrue(folder.has(LaunchExample.LAUNCHES));

        tap(Key.ENTER);
        assertEquals(LaunchExample.LEVEL_COLOR, getColor());
        tap(Key.ENTER);
        assertEquals(LaunchExample.TITLE_COLOR, getColor());

        tap(Key.ESCAPE);
        assertFalse(launch.getContext().getWiring().getLoop().isRunning());
        launch.close();
    }
}
