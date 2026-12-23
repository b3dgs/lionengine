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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests the rumble of Fox Hop: a hit rumbles the built-in device, a life lost rumbles longer and harder, the pause and
 * the end of the game stop it, the menu option turns it off, and the option is kept in the settings file (REQ-IN-007,
 * ADR-0202).
 */
final class RumbleTest
{
    /** Name of the game: the folder of its settings file. */
    private static final String NAME = "meadow";
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Rows between the first option of the options page and the rumble. */
    private static final int RUMBLE_ROW = 4;
    /** A display mode of the monitor. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);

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

    /**
     * Creates the test.
     */
    RumbleTest()
    {
        super();
    }

    /**
     * Starts the game as a launcher does, with a built-in device with motors.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        saves.getLog().getSink());
        platform.setDisplayModes(List.of(MODE));
        final RecordingBackend renderer = new RecordingBackend();
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()));
        game.keepSettings(saves.getStore());
        game.attach(new FakeAudioBackend(game.getInbox()));
        builtIn = new FakeDevice(game.getInbox(), new InputState(new BindingsBuilder().build()), 0, true);
        builtIn.setMotors(true);
        game.attachBuiltIn(builtIn);
        game.start();
        frames(2);
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        if (game != null)
        {
            game.close();
            game = null;
        }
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
     * Presses and releases a key, with a frame after each.
     *
     * @param code The input code.
     */
    private void tap(int code)
    {
        final InputState input = game.getInput();
        input.press(code);
        frames(1);
        input.release(code);
        frames(1);
    }

    /**
     * Opens the options page and moves the choice down to the rumble.
     *
     * @return The menu.
     */
    private MenuScene chooseRumble()
    {
        tap(Key.DOWN);
        tap(Key.ENTER);
        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(1, menu.getPage());
        for (int i = 0; i < RUMBLE_ROW; i++)
        {
            tap(Key.DOWN);
        }
        assertEquals("RUMBLE", menu.getLabel(RUMBLE_ROW));
        return menu;
    }

    /**
     * Starts a game from the menu and waits for the end of the ready pause.
     *
     * @return The stage.
     */
    private Stage play()
    {
        tap(Key.ENTER);
        final Stage stage = assertInstanceOf(PlayScene.class, game.getScenes().getActive()).getStage();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertEquals(StageState.PLAYING, stage.getState());
        return stage;
    }

    /**
     * Runs the fox to the right until it is hit by the first hedgehog.
     *
     * @param stage The stage.
     */
    private void runIntoHedgehog(Stage stage)
    {
        final int health = stage.getHealth();
        game.getInput().press(Key.RIGHT);
        int frames = 0;
        while (stage.getHealth() == health && frames < SECOND * 10)
        {
            frames(1);
            frames++;
        }
        game.getInput().release(Key.RIGHT);
        assertTrue(stage.getHealth() < health);
    }

    /**
     * Checks the rumble running on the built-in device.
     *
     * @param low The heavy motor.
     * @param high The light motor.
     * @param seconds The duration.
     */
    private void assertRumble(double low, double high, double seconds)
    {
        assertEquals(1, builtIn.getRumbleCount());
        assertEquals(low, builtIn.getRumbleLow());
        assertEquals(high, builtIn.getRumbleHigh());
        assertEquals(seconds, builtIn.getRumbleSeconds());
    }

    /**
     * A hit rumbles the device, and the pause stops it.
     */
    @Test
    void testHurt()
    {
        final Stage stage = play();
        assertEquals(0, builtIn.getRumbleCount());

        runIntoHedgehog(stage);

        assertEquals(Tuning.DEFAULT_HEALTH - 1, stage.getHealth());
        assertRumble(0.7, 0.3, 0.2);
        tap(Key.P);
        assertEquals(0.0, builtIn.getRumbleLow());
        assertEquals(0.0, builtIn.getRumbleHigh());
    }

    /**
     * A life lost rumbles longer and harder, and leaving the stage stops it.
     */
    @Test
    void testLifeLost()
    {
        game.getSettings().cycleHealth(-2);
        final Stage stage = play();
        assertEquals(1, stage.getHealth());
        final int lives = stage.getLives();

        runIntoHedgehog(stage);

        assertEquals(lives - 1, stage.getLives());
        assertRumble(1.0, 0.5, 0.5);
        tap(Key.ESCAPE);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(0.0, builtIn.getRumbleLow());
    }

    /**
     * The option is on by default, turns the rumble off from the menu, and off stops a rumble running and gives none.
     */
    @Test
    void testOption()
    {
        final MenuScene menu = chooseRumble();
        assertEquals("ON", menu.getValue(RUMBLE_ROW));
        game.getControls().getPlayer().rumble(0.5, 0.5, 1.0);
        assertEquals(0.5, builtIn.getRumbleLow());

        tap(Key.RIGHT);

        assertFalse(game.getSettings().isRumble());
        assertFalse(game.getControls().getPlayer().isRumbleEnabled());
        assertEquals("OFF", menu.getValue(RUMBLE_ROW));
        assertEquals(0.0, builtIn.getRumbleLow());

        tap(Key.ESCAPE);
        tap(Key.UP);
        runIntoHedgehog(play());
        assertEquals(1, builtIn.getRumbleCount());
    }

    /**
     * The option is kept in the settings file, and applied to the rumble at the next start.
     */
    @Test
    void testSettingsRoundTrip()
    {
        assertTrue(game.getSettings().isRumble());
        chooseRumble();
        tap(Key.LEFT);
        game.saveSettings();
        assertTrue(saves.get(NAME).contains("\"rumble\""), saves.get(NAME));
        game.close();

        start();
        assertFalse(game.getSettings().isRumble());
        assertFalse(game.getControls().getPlayer().isRumbleEnabled());
    }
}
