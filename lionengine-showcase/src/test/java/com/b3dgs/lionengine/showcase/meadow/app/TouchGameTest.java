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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Headless tests of the game played by touch, as on Android (ADR-0145): a full window at the start, a tap in the menu,
 * the thumbs running and jumping from the borders, the pause button, the back key, a tap after the game, the sounds
 * paused in the background and the frame times.
 */
final class TouchGameTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Top of the options row of the main menu, in the middle of its line. */
    private static final double OPTIONS_ROW_Y = 104.0 + 22.0 * 4 + 5.0;
    /** Height of the thumbs, in the middle of the screen. */
    private static final double THUMBS_Y = Game.HEIGHT / 2.0;
    /** Place of the left thumb, beside the picture. */
    private static final double LEFT_X = -40.0;
    /** Way of the left thumb that runs. */
    private static final double WAY = 12.0;
    /** Place of the right thumb, beside the picture. */
    private static final double RIGHT_X = Game.WIDTH + 40.0;
    /** Center of the pause button, 32 pixels wide, under the band. */
    private static final double PAUSE_X = Game.WIDTH - 12.0 - 16.0;
    /** Center of the pause button. */
    private static final double PAUSE_Y = 32.0 + 16.0;
    /** Layer of the virtual buttons. */
    private static final int TOUCH_LAYER = 11;
    /** A display mode of the device. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);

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
        platform.setDisplayModes(List.of(MODE));
        renderer = new RecordingBackend();
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()), Assets.createResources());
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
        game.enableTouch();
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
     * Taps the frame with the first finger, as the touch adapter posts it: the position and the button together, then
     * the release and the finger outside.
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
     * Starts a game from the menu and waits for the end of the ready pause.
     *
     * @return The stage.
     */
    private Stage play()
    {
        tap(Key.ENTER);
        final Stage stage = assertInstanceOf(PlayScene.class, game.getScenes().getActive()).getStage();
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        return stage;
    }

    /**
     * Counts the virtual buttons drawn in the last frame.
     *
     * @return The number of rectangles on their layer.
     */
    private long countButtons()
    {
        final int white = game.getAssets().getWhite().getTexture();
        return renderer.getLastFrame()
                       .stream()
                       .filter(command -> command.getLayer() == TOUCH_LAYER && command.getTexture() == white)
                       .count();
    }

    /**
     * The game starts in the screen mode of the first request, which the display options show.
     */
    @Test
    void testFullWindow()
    {
        assertEquals(ScreenMode.FULL_WINDOW, platform.getEffectiveResult().effective().screenMode());
        assertEquals("BORDERLESS", game.getDisplay().getScreenLabel(game.getStrings()));
    }

    /**
     * A tap on an option of the menu chooses and activates it, the finger and the button arriving together.
     */
    @Test
    void testMenuTap()
    {
        tapAt(Game.WIDTH / 2.0, OPTIONS_ROW_Y);

        final MenuScene menu = assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertEquals(1, menu.getPage());
    }

    /**
     * Moves a thumb beside the picture, or lifts it.
     *
     * @param pointer The pointer, not the first one, whose touch is a button.
     * @param x The horizontal position.
     * @param touching {@code true} while it touches.
     */
    private void thumb(int pointer, double x, boolean touching)
    {
        game.getInput().setPointer(pointer, x, THUMBS_Y, false, touching);
        frames(1);
    }

    /**
     * The fox runs the way of the left thumb, jumps as soon as the right one touches, and turns when the left one goes
     * back; the controls are drawn in the corners, with the pause button.
     */
    @Test
    void testThumbs()
    {
        final Stage stage = play();
        final Actors actors = stage.getActors();
        final double startX = actors.getTransformables().get(actors.getHero()).getX();
        assertEquals(1L, countButtons());
        assertTrue(renderer.getLastFrame().stream().filter(command -> command.getLayer() == TOUCH_LAYER).count() > 2L);

        thumb(1, LEFT_X, true);
        thumb(1, LEFT_X + WAY, true);
        frames(SECOND / 2);
        final double rightX = actors.getTransformables().get(actors.getHero()).getX();
        assertTrue(rightX > startX + 1.0);

        thumb(2, RIGHT_X, true);
        frames(10);
        assertTrue(actors.getMovables().get(actors.getHero()).getVelocityY() > 0.0);

        thumb(1, LEFT_X + WAY, false);
        thumb(2, RIGHT_X, false);
        frames(SECOND);
        final double stopX = actors.getTransformables().get(actors.getHero()).getX();
        thumb(1, LEFT_X, true);
        thumb(1, LEFT_X - WAY, true);
        frames(SECOND);
        assertTrue(actors.getTransformables().get(actors.getHero()).getX() < stopX - 1.0);
    }

    /**
     * The pause button pauses and resumes the game.
     */
    @Test
    void testPause()
    {
        play();
        final PlayScene scene = assertInstanceOf(PlayScene.class, game.getScenes().getActive());

        tapAt(PAUSE_X, PAUSE_Y);
        assertTrue(scene.isPaused());

        tapAt(PAUSE_X, PAUSE_Y);
        assertFalse(scene.isPaused());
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
        game.getSettings().cycleLives(-2);
        game.getSettings().cycleHealth(-2);
        final Stage stage = play();
        game.getInput().press(Key.RIGHT);
        int frames = 0;
        while (stage.getState() != StageState.OVER && frames < SECOND * 15)
        {
            frames(1);
            frames++;
        }
        game.getInput().release(Key.RIGHT);
        assertEquals(StageState.OVER, stage.getState());
        frames(SECOND);
        assertInstanceOf(PlayScene.class, game.getScenes().getActive());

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

    /**
     * Each frame of the loop is measured.
     */
    @Test
    void testFrameTimes()
    {
        final long count = game.getFrameTimes().getCount();

        frames(3);

        assertEquals(count + 3L, game.getFrameTimes().getCount());
    }
}
