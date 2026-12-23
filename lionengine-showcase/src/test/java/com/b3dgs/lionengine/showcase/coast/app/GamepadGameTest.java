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
package com.b3dgs.lionengine.showcase.coast.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays Copper Coast with gamepads in the slots of the desktop adapter (here fake devices): the first one drives the
 * menu and the roadster, hot-plug included, the second one nothing, and the rumble of the first one and of the built-in
 * device follows its option, kept in the settings file (REQ-IN-002, REQ-IN-007, ADR-0138, ADR-0202, ADR-0455).
 */
final class GamepadGameTest
{
    /** Name of the game: the folder of its settings file. */
    private static final String NAME = "coast";
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;

    /** The saves, which stay between the starts of a test. */
    private final SettingsFixture saves = new SettingsFixture();
    /** Time of the clock of the loop. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The game. */
    private Game game;
    /** The built-in device. */
    private FakeDevice builtIn;
    /** The first gamepad slot. */
    private FakeDevice first;
    /** The second gamepad slot, which plays for nobody. */
    private FakeDevice second;

    /**
     * Creates the test.
     */
    GamepadGameTest()
    {
        super();
    }

    /**
     * Starts the game with a built-in device and two gamepad slots, all with motors, the gamepads disconnected.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        saves.getLog().getSink());
        final RecordingBackend renderer = new RecordingBackend();
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()));
        game.keepSettings(saves.getStore());
        game.attach(new FakeAudioBackend(game.getInbox()));
        builtIn = device(0, true);
        first = device(1, false);
        second = device(2, false);
        game.attachBuiltIn(builtIn);
        game.attachGamepads(List.<InputDevice>of(first, second));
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
     * Creates a device with motors.
     *
     * @param index The index of the device.
     * @param connected {@code true} if connected.
     * @return The device.
     */
    private FakeDevice device(int index, boolean connected)
    {
        final FakeDevice device = new FakeDevice(game.getInbox(),
                                                 new InputState(new BindingsBuilder().build()),
                                                 index,
                                                 connected);
        device.setMotors(true);
        return device;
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
     * Presses and releases a button of a gamepad, with a frame after each.
     *
     * @param pad The gamepad.
     * @param code The button.
     */
    private void tap(FakeDevice pad, int code)
    {
        pad.press(code);
        frames(1);
        pad.release(code);
        frames(1);
    }

    /**
     * The first gamepad, plugged in after the start, moves in the menu, starts the race with {@code A}, pauses it
     * with {@code B} and goes back with a second {@code B}; the second one does nothing.
     */
    @Test
    void testMenu()
    {
        first.connect();
        second.connect();
        frames(1);
        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        tap(second, GamepadButton.DPAD_DOWN);
        assertEquals(Options.PLAY, menu.getSelected());
        tap(first, GamepadButton.DPAD_DOWN);
        assertEquals(Options.OPTIONS, menu.getSelected());
        tap(first, GamepadButton.DPAD_UP);

        tap(first, GamepadButton.A);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        tap(first, GamepadButton.B);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        tap(first, GamepadButton.B);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * The first gamepad steers with its stick and drives with its triggers; unplugged while held, it lets go.
     */
    @Test
    void testDrive()
    {
        final Controls controls = game.getControls();
        first.connect();
        second.connect();
        second.axis(GamepadAxis.LEFT_X, 1.0);
        frames(1);
        assertEquals(0.0, controls.getSteer());

        first.axis(GamepadAxis.LEFT_X, -1.0);
        first.axis(GamepadAxis.RIGHT_TRIGGER, 1.0);
        frames(1);
        assertEquals(-1.0, controls.getSteer());
        assertTrue(controls.isGas());

        first.disconnect();
        frames(1);
        assertEquals(0.0, controls.getSteer());
        assertFalse(controls.isGas());
    }

    /**
     * The built-in device and the first gamepad rumble while the option is on; turned off, the rumble stops, and the
     * next start finds the option off.
     */
    @Test
    void testRumble()
    {
        first.connect();
        second.connect();
        frames(1);
        game.getPlayer().rumble(0.5, 0.25, 1.0);
        assertEquals(1, builtIn.getRumbleCount());
        assertEquals(0.5, first.getRumbleLow());
        assertEquals(0, second.getRumbleCount());

        game.getSettings().toggleRumble();
        game.applyRumble();
        assertEquals(0.0, first.getRumbleLow());
        game.getPlayer().rumble(0.5, 0.25, 1.0);
        assertEquals(1, first.getRumbleCount());
        game.saveSettings();
        assertTrue(saves.get(NAME).contains("\"rumble\""));
        game.close();

        start();
        assertFalse(game.getPlayer().isRumbleEnabled());
    }
}
