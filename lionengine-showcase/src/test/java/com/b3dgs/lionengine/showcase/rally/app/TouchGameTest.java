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
package com.b3dgs.lionengine.showcase.rally.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.rally.Match;
import com.b3dgs.lionengine.showcase.rally.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Headless tests of the game played by touch, as on Android (ADR-0145): the paddle of player 1 goes the way
 * of a finger, a tap serves, the back key goes back and quits, and the sounds pause in the background.
 */
final class TouchGameTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Seed of the computer opponent. */
    private static final long SEED = 3L;

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private HeadlessPlatform platform;
    /** The audio backend. */
    private FakeAudioBackend audio;
    /** The game. */
    private Game game;

    /**
     * Creates the test.
     */
    TouchGameTest()
    {
        super();
    }

    /**
     * Creates and starts the game played by touch in a full window, the menu shown.
     */
    @BeforeEach
    void start()
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(ScreenMode.FULL_WINDOW, Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        final RecordingBackend renderer = new RecordingBackend();
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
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
     * Returns the match of the active scene.
     *
     * @return The match.
     */
    private Match getMatch()
    {
        return assertInstanceOf(MatchScene.class, game.getScenes().getActive()).getMatch();
    }

    /**
     * Moves the first finger, or lifts it, and runs frames.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param touching {@code true} while it touches.
     */
    private void finger(double x, double y, boolean touching)
    {
        final InputState input = game.getInput();
        input.setPointer(0, x, y, touching && x >= 0.0 && x < Game.WIDTH, touching);
        if (touching)
        {
            input.press(PointerButton.LEFT);
        }
        else
        {
            input.release(PointerButton.LEFT);
        }
        frames(30);
    }

    /**
     * A tap serves and leaves the paddle where it is; the paddle then goes the way of the finger, which slides beside
     * the picture, and stays where the finger left it.
     */
    @Test
    void testFinger()
    {
        game.getSettings().cycleSmoothness(-1);
        tap(Key.ENTER);
        final Match match = getMatch();
        finger(-40.0, Game.HEIGHT - 20.0, true);
        assertEquals(Tuning.CENTER, match.getPaddle(Match.FIRST).getY(), 1.0E-9);
        assertFalse(match.isServing());

        finger(-40.0, Game.HEIGHT - 40.0, true);
        final double led = Tuning.CENTER - 20.0 * Controls.TOUCH_GAIN;
        assertEquals(led, match.getPaddle(Match.FIRST).getY(), 1.0E-9);

        finger(-40.0, Game.HEIGHT - 40.0, false);
        finger(Game.WIDTH / 2.0, 200.0, true);
        assertEquals(led, match.getPaddle(Match.FIRST).getY(), 1.0E-9);
    }

    /**
     * The button in the top corner, held from the border beside it, leaves the match.
     */
    @Test
    void testBackButton()
    {
        tap(Key.ENTER);
        assertInstanceOf(MatchScene.class, game.getScenes().getActive());
        finger(Game.WIDTH + 10.0, 10.0, true);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * The back key of Android goes back to the menu from a match, and quits from the main menu: the loop stops.
     */
    @Test
    void testBackKey()
    {
        tap(Key.ENTER);
        assertInstanceOf(MatchScene.class, game.getScenes().getActive());
        tap(Key.BACK);
        assertInstanceOf(MenuScene.class, game.getScenes().getActive());

        game.getInput().press(Key.BACK);
        frames(1);
        assertThrows(IllegalStateException.class, platform::iterate);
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
