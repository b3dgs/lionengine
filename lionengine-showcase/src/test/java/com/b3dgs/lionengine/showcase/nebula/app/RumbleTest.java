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
package com.b3dgs.lionengine.showcase.nebula.app;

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
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.MenuOption;
import com.b3dgs.lionengine.showcase.SettingsFixture;
import com.b3dgs.lionengine.showcase.nebula.Kind;
import com.b3dgs.lionengine.showcase.nebula.Phase;
import com.b3dgs.lionengine.showcase.nebula.Stage;
import com.b3dgs.lionengine.showcase.nebula.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests the rumble of Star Moth: a shield lost rumbles the built-in device and the first gamepad slot, the last one
 * rumbles more, the pause and the end of the flight stop it, the menu option turns it off, and the option is kept in
 * the settings file (REQ-IN-007, ADR-0202).
 */
final class RumbleTest
{
    /** Name of the game: the folder of its settings file. */
    private static final String NAME = "nebula";
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the waves. */
    private static final long SEED = 3L;
    /** Most rows of the menu. */
    private static final int MAX_ROWS = 12;
    /** Frames of a press, and of a release. */
    private static final int TAP_FRAMES = 4;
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
    /** The first gamepad slot. */
    private FakeDevice pad;

    /**
     * Creates the test.
     */
    RumbleTest()
    {
        super();
    }

    /**
     * Starts the game as a launcher does, with a built-in device and a gamepad slot, both with motors.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        saves.getLog().getSink());
        platform.setDisplayModes(List.of(MODE));
        final RecordingBackend renderer = new RecordingBackend(OutputFilter.CRT);
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], saves.getLog()),
                           Assets.createResources(),
                           SEED);
        game.keepSettings(saves.getStore());
        game.enableCrt();
        game.attach(new FakeAudioBackend(game.getInbox()));
        builtIn = device(0);
        pad = device(1);
        game.attachBuiltIn(builtIn);
        game.attachGamepads(List.<InputDevice>of(pad));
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
     * Creates a connected device with motors.
     *
     * @param index The index of the device.
     * @return The device.
     */
    private FakeDevice device(int index)
    {
        final FakeDevice device = new FakeDevice(game.getInbox(),
                                                 new InputState(new BindingsBuilder().build()),
                                                 index,
                                                 true);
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
     * Presses and releases a key, with a few frames after each: a slow motion runs fewer update steps than frames.
     *
     * @param code The input code.
     */
    private void tap(int code)
    {
        final InputState input = game.getInput();
        input.press(code);
        frames(TAP_FRAMES);
        input.release(code);
        frames(TAP_FRAMES);
    }

    /**
     * Moves the choice of the menu down with the arrow key until it is on an entry, going to the page of the entry.
     *
     * @param entry The entry.
     */
    private void choose(MenuOption<Game> entry)
    {
        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        if (menu.isMain() != Options.isMain(entry))
        {
            if (Options.isMain(entry))
            {
                tap(Key.ESCAPE);
            }
            else
            {
                choose(Options.OPTIONS);
                tap(Key.ENTER);
            }
        }
        for (int i = 0; i < MAX_ROWS && menu.getSelected() != entry; i++)
        {
            tap(Key.DOWN);
        }
        assertEquals(entry, menu.getSelected());
    }

    /**
     * Starts a flight from the menu, waits for the end of the ready pause, then keeps the nebula from being crossed.
     *
     * @return The stage.
     */
    private Stage play()
    {
        tap(Key.ENTER);
        final Stage stage = assertInstanceOf(PlayScene.class, game.getScenes().getActive()).getStage();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertEquals(Phase.FLYING, stage.getPhase());
        stage.getSky().addFoe(Kind.ROCK, 100.0, 5.0, 0.0, 0.0);
        stage.setTime(Tuning.FLIGHT_TIME);
        frames(1);
        return stage;
    }

    /**
     * Throws a pebble on the moth.
     *
     * @param stage The stage.
     */
    private void hit(Stage stage)
    {
        final Transformable moth = stage.getSky().getMothPosition();
        stage.getSky().addFoe(Kind.PEBBLE, moth.getX(), moth.getY(), 0.0, 0.0);
        frames(2);
    }

    /**
     * Checks the rumble running on a device.
     *
     * @param device The device.
     * @param low The heavy motor.
     * @param high The light motor.
     * @param seconds The duration.
     */
    private static void assertRumble(FakeDevice device, double low, double high, double seconds)
    {
        assertEquals(1, device.getRumbleCount());
        assertEquals(low, device.getRumbleLow());
        assertEquals(high, device.getRumbleHigh());
        assertEquals(seconds, device.getRumbleSeconds());
    }

    /**
     * A shield lost rumbles the built-in device and the gamepad, and the pause stops it.
     */
    @Test
    void testHurt()
    {
        final Stage stage = play();
        assertEquals(0, builtIn.getRumbleCount());

        hit(stage);

        assertEquals(Tuning.DEFAULT_SHIELDS - 1, stage.getShields());
        assertRumble(builtIn, 0.8, 0.4, 0.25);
        assertRumble(pad, 0.8, 0.4, 0.25);
        tap(Key.P);
        assertEquals(0.0, builtIn.getRumbleLow());
        assertEquals(0.0, pad.getRumbleHigh());
    }

    /**
     * The last shield lost rumbles longer and harder, and leaving the flight stops it.
     */
    @Test
    void testLost()
    {
        game.getSettings().changeShields(-2);
        final Stage stage = play();
        assertEquals(1, stage.getShields());

        hit(stage);

        assertEquals(Phase.LOST, stage.getPhase());
        assertRumble(builtIn, 1.0, 0.6, 0.6);
        assertRumble(pad, 1.0, 0.6, 0.6);
        tap(Key.ESCAPE);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(0.0, builtIn.getRumbleLow());
        assertEquals(0.0, pad.getRumbleLow());
    }

    /**
     * The option is on by default, turns the rumble off and on from the menu, and off stops a rumble running.
     */
    @Test
    void testOption()
    {
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        choose(Options.RUMBLE);
        assertEquals("ON", Options.RUMBLE.getValue(game));
        assertTrue(game.getPlayer().isRumbleEnabled());
        game.getPlayer().rumble(0.5, 0.5, 1.0);
        assertEquals(1, builtIn.getRumbleCount());
        assertEquals(0.5, builtIn.getRumbleLow());

        tap(Key.RIGHT);

        assertFalse(game.getSettings().isRumble());
        assertFalse(game.getPlayer().isRumbleEnabled());
        assertEquals("OFF", Options.RUMBLE.getValue(game));
        assertEquals(0.0, builtIn.getRumbleLow());
        assertEquals(0.0, pad.getRumbleLow());

        choose(Options.PLAY);
        final Stage stage = play();
        hit(stage);
        assertEquals(Tuning.DEFAULT_SHIELDS - 1, stage.getShields());
        assertEquals(1, builtIn.getRumbleCount());
        assertEquals(1, pad.getRumbleCount());
    }

    /**
     * Confirm toggles the option too, and a hit rumbles again once it is back on.
     */
    @Test
    void testConfirmToggles()
    {
        choose(Options.RUMBLE);
        tap(Key.ENTER);
        assertFalse(game.getPlayer().isRumbleEnabled());
        tap(Key.ENTER);
        assertTrue(game.getPlayer().isRumbleEnabled());

        choose(Options.PLAY);
        hit(play());

        assertEquals(1, pad.getRumbleCount());
    }

    /**
     * The option is kept in the settings file, and applied to the rumble at the next start.
     */
    @Test
    void testSettingsRoundTrip()
    {
        assertTrue(game.getSettings().isRumble());
        choose(Options.RUMBLE);
        tap(Key.LEFT);
        game.saveSettings();
        assertTrue(saves.get(NAME).contains("\"rumble\""), saves.get(NAME));
        game.close();

        start();
        assertFalse(game.getSettings().isRumble());
        assertFalse(game.getPlayer().isRumbleEnabled());
    }
}
