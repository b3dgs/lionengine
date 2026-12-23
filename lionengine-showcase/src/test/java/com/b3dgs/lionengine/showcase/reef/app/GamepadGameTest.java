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
package com.b3dgs.lionengine.showcase.reef.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.reef.Direction;
import com.b3dgs.lionengine.showcase.reef.Round;
import com.b3dgs.lionengine.showcase.reef.RoundState;
import com.b3dgs.lionengine.showcase.reef.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays Pearl Puff with two gamepads in the slots of the desktop adapter (here fake devices), and with the CRT offered:
 * the gamepads drive the menu and turn the players, hot-plug included, and the CRT page requests the filter
 * (REQ-IN-002, REQ-IN-004, REQ-IN-005, REQ-FILTER-001, REQ-FILTER-005, ADR-0138).
 */
final class GamepadGameTest
{
    /** Duration of a frame, in nanoseconds: one update step per frame. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second of the game. */
    private static final int SECOND = 60;
    /** Seed of the game. */
    private static final long SEED = 7L;
    /** Number of rows between the first option of the main page and the play option. */
    private static final int ROWS_ABOVE_PLAY = 6;

    /** Time of the clock of the loop. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer, which implements the CRT. */
    private RecordingBackend renderer;
    /** The audio backend. */
    private FakeAudioBackend audio;
    /** The game. */
    private Game game;
    /** Gamepad slots, disconnected. */
    private List<FakeDevice> pads;

    /**
     * Creates and starts the game with two gamepad slots.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        renderer = new RecordingBackend(OutputFilter.CRT);
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()), SEED);
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
        final InputState idle = new InputState(new BindingsBuilder().build());
        pads = List.of(new FakeDevice(game.getInbox(), idle, 1, false), new FakeDevice(game.getInbox(), idle, 2, false));
        game.attachGamepads(List.<InputDevice>copyOf(pads));
        game.start();
        frames(2);
    }

    /**
     * Releases the game.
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
            audio.advance(FakeAudioBackend.PULL_FRAMES);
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
     * Starts a game from the main page with the first gamepad and waits for the end of the ready message.
     *
     * @return The round.
     */
    private Round play()
    {
        pads.get(0).connect();
        pads.get(1).connect();
        frames(1);
        tap(pads.get(0), GamepadButton.A);
        final Round round = assertInstanceOf(MatchScene.class, game.getScenes().getActive()).getRound();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertEquals(RoundState.PLAYING, round.getState());
        return round;
    }

    /**
     * The seats of the menu tell the gamepads plugged in and out, the D-pad moves in the menu (a sound), {@code A}
     * opens the options and {@code B} goes back to the main page.
     */
    @Test
    void testMenuAndHotPlug()
    {
        assertEquals("PAD 1: OFF   PAD 2: OFF", game.getControls().getSeats().getLabel(game.getStrings()));
        pads.get(1).connect();
        frames(1);
        assertEquals("PAD 1: OFF   PAD 2: ON", game.getControls().getSeats().getLabel(game.getStrings()));
        pads.get(1).disconnect();
        pads.get(0).connect();
        frames(1);
        assertEquals("PAD 1: ON   PAD 2: OFF", game.getControls().getSeats().getLabel(game.getStrings()));

        final int played = audio.getPlayed().size();
        tap(pads.get(0), GamepadButton.DPAD_DOWN);
        assertEquals(played + 1, audio.getPlayed().size());
        tap(pads.get(0), GamepadButton.A);
        assertEquals(MenuScene.OPTIONS, assertInstanceOf(MenuScene.class, game.getScenes().getActive()).getPage());
        tap(pads.get(0), GamepadButton.B);
        assertEquals(MenuScene.MAIN, assertInstanceOf(MenuScene.class, game.getScenes().getActive()).getPage());
    }

    /**
     * The D-pad and the left stick of a gamepad press a direction for its player when they cross half of their range
     * or change direction: one press per change, none while held; the dominant axis wins; a single player takes the
     * second gamepad too.
     */
    @Test
    void testDirections()
    {
        final Round round = play();

        pads.get(0).press(GamepadButton.DPAD_LEFT);
        frames(1);
        assertEquals(Direction.LEFT, round.getIntent(0));
        frames(1);
        assertEquals(Direction.NONE, round.getIntent(0));
        pads.get(0).release(GamepadButton.DPAD_LEFT);
        frames(1);

        pads.get(0).axis(GamepadAxis.LEFT_Y, -0.3);
        frames(1);
        assertEquals(Direction.NONE, round.getIntent(0));
        pads.get(0).axis(GamepadAxis.LEFT_Y, -0.9);
        pads.get(0).axis(GamepadAxis.LEFT_X, 0.4);
        frames(1);
        assertEquals(Direction.UP, round.getIntent(0));
        pads.get(0).axis(GamepadAxis.LEFT_X, 0.0);
        pads.get(0).axis(GamepadAxis.LEFT_Y, 0.0);
        frames(1);

        pads.get(1).axis(GamepadAxis.LEFT_Y, 1.0);
        frames(1);
        assertEquals(Direction.DOWN, round.getIntent(0));
    }

    /**
     * Two players: each gamepad turns its own player, and the first moves its puffer.
     */
    @Test
    void testTwoPlayers()
    {
        tapOptionsToTwoPlayers();
        final Round round = play();
        assertEquals(2, round.getPlayers());

        pads.get(1).press(GamepadButton.DPAD_RIGHT);
        frames(1);
        assertEquals(Direction.NONE, round.getIntent(0));
        assertEquals(Direction.RIGHT, round.getIntent(1));
        pads.get(1).release(GamepadButton.DPAD_RIGHT);
        frames(SECOND / 2);
        assertTrue(round.getScore(1) > 0);
    }

    /**
     * Sets two players in the main page with the gamepad: the first option.
     */
    private void tapOptionsToTwoPlayers()
    {
        pads.get(0).connect();
        frames(1);
        for (int i = 0; i < ROWS_ABOVE_PLAY; i++)
        {
            tap(pads.get(0), GamepadButton.DPAD_UP);
        }
        tap(pads.get(0), GamepadButton.DPAD_RIGHT);
        for (int i = 0; i < ROWS_ABOVE_PLAY; i++)
        {
            tap(pads.get(0), GamepadButton.DPAD_DOWN);
        }
    }

    /**
     * {@code START} pauses the game and {@code B} goes back to the menu.
     */
    @Test
    void testPauseAndBack()
    {
        play();
        tap(pads.get(0), GamepadButton.START);
        assertTrue(assertInstanceOf(MatchScene.class, game.getScenes().getActive()).isPaused());
        tap(pads.get(0), GamepadButton.B);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * Without {@code enableCrt} the options page has no CRT row; with it the row opens the CRT page, whose rows follow
     * the display option and request the filter, the parameters going to the renderer.
     */
    @Test
    void testCrtPage()
    {
        final int without = Options.offered(game, MenuScene.OPTIONS).size();
        game.enableCrt();
        assertEquals(without + 1, Options.offered(game, MenuScene.OPTIONS).size());
        assertFalse(Options.SCANLINE.isActive(game));

        Options.CRT_ON.change().accept(game, 1);
        frames(2);
        assertEquals("ON", Options.CRT.getValue(game));
        assertEquals(List.of(OutputFilter.CRT), platform.getEffectiveResult().effective().filters());
        assertTrue(Options.SCANLINE.isActive(game));

        Options.MASK.change().accept(game, 1);
        assertEquals("10%", Options.MASK.getValue(game));
        assertEquals(0.1F, renderer.getParameter(OutputFilter.CRT, "mask"), 0.0F);
        Options.VIGNETTE.change().accept(game, -1);
        assertEquals("10%", Options.VIGNETTE.getValue(game));
        assertEquals(0.1F, renderer.getParameter(OutputFilter.CRT, "vignette"), 0.0F);
    }

    /**
     * The menu opens the CRT page from the options page, and back leaves it on the CRT row.
     */
    @Test
    void testCrtNavigation()
    {
        game.enableCrt();
        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        menu.open(MenuScene.OPTIONS);
        menu.open(MenuScene.CRT);
        assertEquals(MenuScene.CRT, menu.getPage());
        assertEquals(Options.CRT_ON.getLabel(game), menu.getLabel(0));
        assertEquals(6, menu.size());

        menu.back();

        assertEquals(MenuScene.OPTIONS, menu.getPage());
    }
}
