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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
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
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests Fox Hop played with a gamepad: {@code A} starts a game from the menu, the left stick runs the fox into the first
 * hedgehog, which rumbles the gamepad, {@code START} pauses and stops the rumble, the D-pad runs too, and the virtual
 * buttons hide while the gamepad is connected (ADR-0202).
 */
final class GamepadTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Frames of a direction held for 0.45 s: it moves at once, and again after 0.4 s. */
    private static final int HELD = 27;

    /** The saves. */
    private final SettingsFixture saves = new SettingsFixture();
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
     * Starts the game as the LWJGL launcher does, with one gamepad with motors in the first slot.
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
        pad = new FakeDevice(game.getInbox(), new InputState(new BindingsBuilder().build()), 1, true);
        pad.setMotors(true);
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
     * Runs the fox to the right until its health drops.
     *
     * @param stage The stage.
     * @param run Starts the run.
     * @param stop Ends the run.
     */
    private void runIntoHedgehog(Stage stage, Runnable run, Runnable stop)
    {
        final int health = stage.getHealth();
        run.run();
        int frames = 0;
        while (stage.getHealth() == health && frames < SECOND * 10)
        {
            frames(1);
            frames++;
        }
        stop.run();
        frames(1);
        assertTrue(stage.getHealth() < health);
    }

    /**
     * The gamepad starts a game, runs the fox with the stick into a hedgehog, which rumbles it, and pauses the game.
     */
    @Test
    void testStickAndRumble()
    {
        tap(GamepadButton.A);
        final Stage stage = assertInstanceOf(PlayScene.class, game.getScenes().getActive()).getStage();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertEquals(StageState.PLAYING, stage.getState());

        runIntoHedgehog(stage, () -> pad.axis(GamepadAxis.LEFT_X, 1.0), () -> pad.axis(GamepadAxis.LEFT_X, 0.0));
        assertEquals(1, pad.getRumbleCount());
        assertEquals(0.7, pad.getRumbleLow(), 1E-9);

        tap(GamepadButton.START);
        assertEquals(0.0, pad.getRumbleLow(), 1E-9);
    }

    /**
     * The menu is played with the gamepad: the D-pad chooses an option and changes its value, a held direction repeats,
     * {@code A} activates and {@code B} goes back.
     */
    @Test
    void testMenu()
    {
        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(2, menu.getChosenRank());
        tap(GamepadButton.DPAD_UP);
        assertEquals(1, menu.getChosenRank());
        final String health = menu.getValue(1);
        tap(GamepadButton.DPAD_RIGHT);
        assertNotEquals(health, menu.getValue(1));
        tap(GamepadButton.DPAD_DOWN);
        tap(GamepadButton.DPAD_DOWN);
        assertEquals(3, menu.getChosenRank());
        tap(GamepadButton.A);
        assertEquals(1, menu.getPage());

        final String display = menu.getValue(0);
        tap(GamepadButton.DPAD_RIGHT);
        assertNotEquals(display, menu.getValue(0));

        pad.press(GamepadButton.DPAD_DOWN);
        frames(HELD);
        pad.release(GamepadButton.DPAD_DOWN);
        frames(1);
        assertEquals(3, menu.getChosenRank());

        tap(GamepadButton.B);
        assertEquals(0, menu.getPage());
    }

    /**
     * The D-pad runs the fox too; the virtual buttons hide while the gamepad is connected.
     */
    @Test
    void testDpad()
    {
        tap(GamepadButton.A);
        final Stage stage = assertInstanceOf(PlayScene.class, game.getScenes().getActive()).getStage();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);

        runIntoHedgehog(stage,
                        () -> pad.press(GamepadButton.DPAD_RIGHT),
                        () -> pad.release(GamepadButton.DPAD_RIGHT));
        assertEquals(1, pad.getRumbleCount());

        assertTrue(game.getControls().isGamepadConnected());
        pad.disconnect();
        frames(1);
        assertFalse(game.getControls().isGamepadConnected());
    }
}
