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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the menu of Grim Hollow played with a gamepad: the D-pad chooses and changes a value, a held direction repeats,
 * {@code A} activates and starts the hunt, {@code B} goes back (REQ-UI-003, ADR-0225).
 */
final class GamepadTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Frames of a direction held for 0.45 s: it moves at once, and again after 0.4 s. */
    private static final int HELD = 27;

    /** Time of the clock of the loop. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The game. */
    private Game game;
    /** The gamepad of the first slot. */
    private FakeDevice pad;

    /**
     * Creates the test.
     */
    GamepadTest()
    {
        super();
    }

    /**
     * Starts the game as the LWJGL launcher does, with one gamepad in the first slot.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        final RecordingBackend renderer = new RecordingBackend();
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           1L);
        game.attach(new FakeAudioBackend(game.getInbox()));
        pad = new FakeDevice(game.getInbox(), new InputState(new BindingsBuilder().build()), 1, true);
        game.attachGamepads(List.of(pad));
        game.start();
        frames(2);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        game.close();
    }

    /**
     * Runs frames, one update step each.
     *
     * @param count The number of frames.
     */
    private void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
        }
    }

    /**
     * Presses and releases a button of the gamepad, with a frame after each.
     *
     * @param code The button code.
     */
    private void tap(int code)
    {
        pad.press(code);
        frames(1);
        pad.release(code);
        frames(1);
    }

    /**
     * The D-pad chooses an option and changes its value, a held direction repeats, {@code A} opens a page and
     * {@code B} goes back.
     */
    @Test
    void testMenu()
    {
        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals("PLAY", menu.getChosen());
        tap(GamepadButton.DPAD_DOWN);
        assertEquals("OPTIONS", menu.getChosen());
        tap(GamepadButton.A);
        assertEquals(MenuScene.OPTIONS, menu.getPage());

        final String loot = menu.getValue(0);
        tap(GamepadButton.DPAD_RIGHT);
        assertNotEquals(loot, menu.getValue(0));

        pad.press(GamepadButton.DPAD_DOWN);
        frames(HELD);
        pad.release(GamepadButton.DPAD_DOWN);
        frames(1);
        assertEquals("TIME OF DAY", menu.getChosen());

        tap(GamepadButton.B);
        assertEquals(MenuScene.MAIN, menu.getPage());
        assertEquals("OPTIONS", menu.getChosen());
    }

    /**
     * {@code A} on play starts the hunt.
     */
    @Test
    void testPlay()
    {
        tap(GamepadButton.A);
        frames(1);

        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }
}
