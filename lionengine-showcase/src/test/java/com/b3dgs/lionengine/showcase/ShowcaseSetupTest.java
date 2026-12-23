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
package com.b3dgs.lionengine.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.composition.GameLaunch;
import com.b3dgs.lionengine.composition.LaunchOptions;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.Gamepads;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.Scene;
import com.b3dgs.lionengine.showcase.rally.app.Game;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests what a game of the showcase gets from its launcher, through {@link ShowcaseSetup}, and the options of its
 * desktop launch (REQ-DOC-001, ADR-0487).
 */
final class ShowcaseSetupTest
{
    /** Width of the frame. */
    private static final int WIDTH = Game.WIDTH;
    /** Height of the frame. */
    private static final int HEIGHT = Game.HEIGHT;

    /** An input state the devices leave. */
    private final InputState idle = new InputState(new BindingsBuilder().build());
    /** The time. */
    private final ControllableClock clock = new ControllableClock();
    /** The platform. */
    private final HeadlessPlatform platform = new HeadlessPlatform(WIDTH, HEIGHT);
    /** The launch. */
    private final GameLaunch launch = new GameLaunch(LaunchOptions.of("Rally", WIDTH, HEIGHT),
                                                     platform,
                                                     new RecordingBackend(),
                                                     clock);

    /**
     * Creates the test.
     */
    ShowcaseSetupTest()
    {
        super();
    }

    /**
     * The devices of the launcher play the game, its CRT is offered, its music plays, and the close of the launch
     * releases it.
     */
    @Test
    void testPrepare()
    {
        final FakeDevice keyboard = new FakeDevice(launch.getInbox(), idle);
        final FakeDevice gamepad = new FakeDevice(launch.getInbox(), idle, 1, true);
        final FakeAudioBackend audio = new FakeAudioBackend(launch.getInbox());
        keyboard.detach();
        gamepad.detach();
        launch.setDevice(keyboard);
        launch.setGamepads(new Gamepads()
        {
            @Override
            public int getGamepadCount()
            {
                return 1;
            }

            @Override
            public InputDevice getGamepad(int slot)
            {
                return gamepad;
            }
        });
        launch.setAudioBackend(audio);
        final Game[] game = new Game[1];
        final Scene[] first = new Scene[1];
        launch.start(context ->
        {
            game[0] = Game.create(context, 1L);
            first[0] = ShowcaseSetup.prepare(game[0], context);
            return first[0];
        });
        platform.iterate();
        clock.advance(launch.getContext().getOptions().loop().stepNanos());
        platform.iterate();

        assertSame(first[0], game[0].getScenes().getActive());
        assertTrue(game[0].getDisplay().hasCrt());
        assertTrue(keyboard.isAttached());
        assertTrue(gamepad.isAttached());
        assertTrue(audio.getPlayingCount() > 0);

        launch.close();
        assertEquals(0, audio.getPlayingCount());
        assertFalse(audio.isClosed());
    }

    /**
     * The games start in a full window scaled by whole factors, with their icon, and keep their settings in the folder
     * of the showcase.
     */
    @Test
    void testOptions()
    {
        final WindowIcon icon = GameIcon.load(Game.class);
        final LaunchOptions options = DesktopLauncher.createOptions("Rally", WIDTH, HEIGHT, icon);

        assertEquals("Rally", options.title());
        assertSame(icon, options.icon());
        assertEquals(WIDTH, options.size().width());
        assertEquals(HEIGHT, options.size().height());
        assertEquals(ScreenMode.FULL_WINDOW, options.display().screenMode());
        assertEquals(ScalingPolicy.INTEGER, options.display().scalingPolicy());
        assertEquals(ShowcaseSetup.STORAGE, options.storage());
        assertNotNull(options.log());
    }
}
