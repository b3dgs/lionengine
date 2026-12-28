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

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.composition.GameLaunch;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays {@link FrameBarExample} without a window: the bar is drawn over each scene, as long as the frame took time, in
 * a command buffer that never grows (REQ-DOC-001, ADR-0542).
 */
final class FrameBarExampleTest
{
    /** The time. */
    private final ControllableClock clock = new ControllableClock();
    /** The platform. */
    private final HeadlessPlatform platform = new HeadlessPlatform(LaunchExample.WIDTH, LaunchExample.HEIGHT);
    /** The renderer. */
    private final RecordingBackend renderer = new RecordingBackend();
    /** The launch of the game. */
    private final GameLaunch launch = new GameLaunch(FrameBarExample.createOptions(), platform, renderer, clock);
    /** The keyboard. */
    private final FakeDevice keyboard = new FakeDevice(launch.getInbox(),
                                                       new InputState(new BindingsBuilder().build()));

    /**
     * Creates the test.
     */
    FrameBarExampleTest()
    {
        super();
    }

    /**
     * Runs frames that each take a part of the step of the loop.
     *
     * @param count The number of frames.
     * @param divisor The part of the step a frame takes: 1 for a whole step, 2 for half of it.
     */
    private void frames(int count, int divisor)
    {
        for (int i = 0; i < count; i++)
        {
            clock.advance(FrameBarExample.createOptions().loop().stepNanos() / divisor);
            platform.iterate();
        }
    }

    /**
     * Checks the last frame: the color of a scene, then the bar over it.
     *
     * @param color The color of the scene.
     * @param length The length of the bar, in logical pixels.
     */
    private void assertFrame(int color, float length)
    {
        final List<RecordedCommand> frame = renderer.getLastFrame();
        assertEquals(2, frame.size());
        assertEquals(color, frame.get(0).getTint());
        final RecordedCommand bar = frame.get(1);
        assertEquals(FrameBarExample.COLOR, bar.getTint());
        assertEquals(FrameBarExample.LAYER, bar.getLayer());
        assertEquals(0.0F, bar.getX());
        assertEquals(0.0F, bar.getY());
        assertEquals(length, bar.getScaleX());
        assertEquals(FrameBarExample.BAR_HEIGHT, bar.getScaleY());
    }

    /**
     * The bar is over the title and over the level, half the frame long for a frame of a step of 60 Hz and a quarter
     * for half of it; the command buffer keeps the capacity of the options.
     */
    @Test
    void testBarOverEveryScene()
    {
        final CommandBuffer commands = launch.getContext().getWiring().getCommands();
        launch.setDevice(keyboard);
        launch.start(FrameBarExample::create);
        frames(2, 1);

        assertFrame(LaunchExample.TITLE_COLOR, LaunchExample.WIDTH / 2.0F);

        frames(2, 2);
        assertFrame(LaunchExample.TITLE_COLOR, LaunchExample.WIDTH / 4.0F);

        keyboard.press(Key.ENTER);
        frames(1, 1);
        keyboard.release(Key.ENTER);
        frames(1, 1);

        assertFrame(LaunchExample.LEVEL_COLOR, LaunchExample.WIDTH / 2.0F);
        assertEquals(FrameBarExample.CAPACITY, commands.getCapacity());
        launch.close();
    }
}
