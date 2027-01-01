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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.FakeDevice;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.touch.TouchSwipes;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.reef.Direction;
import com.b3dgs.lionengine.showcase.reef.Round;
import com.b3dgs.lionengine.showcase.reef.RoundState;
import com.b3dgs.lionengine.showcase.reef.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Headless tests of the game played by touch, as on Android (ADR-0145): a swipe turns player 1, the pause button
 * pauses and hides while a gamepad is connected, the back key goes back and quits, a tap goes back after the game,
 * and the sounds pause in the background.
 */
final class TouchGameTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the games. */
    private static final long SEED = 7L;
    /** Left of the pause button, in the margin right of the maze. */
    private static final float PAUSE_LEFT = Game.WIDTH - 4.0F - 32.0F;
    /** Top of the pause button. */
    private static final float PAUSE_TOP = 32.0F;
    /** Center of the pause button. */
    private static final double PAUSE_X = PAUSE_LEFT + 16.0;
    /** Center of the pause button. */
    private static final double PAUSE_Y = PAUSE_TOP + 16.0;
    /** Start of a swipe, in the maze. */
    private static final double START = 200.0;

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The renderer. */
    private RecordingBackend renderer;
    /** The audio backend. */
    private FakeAudioBackend audio;
    /** The game. */
    private Game game;
    /** The first gamepad slot, disconnected. */
    private FakeDevice pad;

    /**
     * Creates the test.
     */
    TouchGameTest()
    {
        super();
    }

    /**
     * Creates and starts the game played by touch in a full window, with a gamepad slot, the menu shown.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(ScreenMode.FULL_WINDOW, Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        renderer = new RecordingBackend();
        // A test plays a whole round: every frame kept is over 200 MB, the heap of the 32-bit job (ADR-0394, ADR-0396).
        renderer.keepLastFrames(1);
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
        pad = new FakeDevice(game.getInbox(), new InputState(new BindingsBuilder().build()), 1, false);
        game.attachGamepads(List.<InputDevice>of(pad));
        game.enableTouch();
        game.start();
        frames(2);
    }

    /**
     * Releases the game.
     */
    @AfterEach
    void close()
    {
        if (game != null)
        {
            game.close();
        }
    }

    /**
     * Runs frames.
     *
     * @param count The frames.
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
     * Presses and releases a key.
     *
     * @param code The code.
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
     * Taps the frame with the first finger: the position and the button together, then the release outside.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private void tapAt(double x, double y)
    {
        final InputState input = game.getInput();
        input.setPointer(0, x, y, true);
        input.press(PointerButton.LEFT);
        frames(2);
        input.setPointer(0, x, y, false);
        input.release(PointerButton.LEFT);
        frames(1);
    }

    /**
     * Moves the first finger, one frame.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param inside {@code true} while the finger touches.
     */
    private void finger(double x, double y, boolean inside)
    {
        game.getInput().setPointer(0, x, y, inside);
        if (inside)
        {
            game.getInput().press(PointerButton.LEFT);
        }
        else
        {
            game.getInput().release(PointerButton.LEFT);
        }
        frames(1);
    }

    /**
     * Starts a game from the menu and waits for the end of the ready message.
     *
     * @return The round.
     */
    private Round play()
    {
        tap(Key.ENTER);
        final Round round = assertInstanceOf(MatchScene.class, game.getScenes().getActive()).getRound();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        assertEquals(RoundState.PLAYING, round.getState());
        return round;
    }

    /**
     * Tells whether the pause button is drawn in the last frame.
     *
     * @return {@code true} if drawn.
     */
    private boolean isPauseDrawn()
    {
        final int white = game.getAssets().getWhite().getTexture();
        return renderer.getLastFrame()
                       .stream()
                       .anyMatch(command -> command.getTexture() == white
                                            && Float.compare(command.getX(), PAUSE_LEFT) == 0
                                            && Float.compare(command.getY(), PAUSE_TOP) == 0);
    }

    /**
     * A swipe of the first finger turns player 1 once per change of direction, the screen Y down.
     */
    @Test
    void testSwipe()
    {
        final Round round = play();

        finger(START, START, true);
        assertEquals(Direction.NONE, round.getIntent(0));
        finger(START, START - TouchSwipes.DEFAULT_DISTANCE, true);
        assertEquals(Direction.UP, round.getIntent(0));
        finger(START, START - 2.0 * TouchSwipes.DEFAULT_DISTANCE, true);
        assertEquals(Direction.NONE, round.getIntent(0));
        finger(START + TouchSwipes.DEFAULT_DISTANCE, START - 2.0 * TouchSwipes.DEFAULT_DISTANCE, true);
        assertEquals(Direction.RIGHT, round.getIntent(0));
        finger(START + TouchSwipes.DEFAULT_DISTANCE, START - 2.0 * TouchSwipes.DEFAULT_DISTANCE, false);
        assertEquals(Direction.NONE, round.getIntent(0));
    }

    /**
     * The pause button pauses and resumes; it is drawn while no gamepad is connected.
     */
    @Test
    void testPauseButton()
    {
        play();
        final MatchScene scene = assertInstanceOf(MatchScene.class, game.getScenes().getActive());
        assertTrue(isPauseDrawn());

        tapAt(PAUSE_X, PAUSE_Y);
        assertTrue(scene.isPaused());
        tapAt(PAUSE_X, PAUSE_Y);
        assertFalse(scene.isPaused());

        pad.connect();
        frames(1);
        assertFalse(isPauseDrawn());
        pad.disconnect();
        frames(1);
        assertTrue(isPauseDrawn());
    }

    /**
     * The back key of Android goes back to the menu from a game, and quits from the main menu: the loop stops.
     */
    @Test
    void testBackKey()
    {
        play();
        tap(Key.BACK);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());

        game.getInput().press(Key.BACK);
        frames(1);
        assertThrows(IllegalStateException.class, platform::iterate);
    }

    /**
     * Once the game is over, a tap goes back to the menu, as {@code ENTER}.
     */
    @Test
    void testTapAfterGame()
    {
        final Round round = play();
        int frames = 0;
        while (round.getState() != RoundState.OVER && frames < SECOND * 120)
        {
            frames(1);
            frames++;
        }
        assertEquals(RoundState.OVER, round.getState());
        assertInstanceOf(MatchScene.class, game.getScenes().getActive());

        tapAt(Game.WIDTH / 2.0, Game.HEIGHT / 2.0);

        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * The application going to the background pauses the output of the audio backend, coming back resumes it
     * (ADR-0147, ADR-0153).
     */
    @Test
    void testAudioPaused()
    {
        platform.post(PlatformEvent.Kind.BACKGROUND);
        frames(1);
        assertTrue(audio.isOutputPaused());

        platform.post(PlatformEvent.Kind.FOREGROUND);
        frames(1);
        assertFalse(audio.isOutputPaused());
    }
}
