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
package com.b3dgs.lionengine.showcase.bog.app;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.network.NetworkTime;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.FakeSystemCursor;
import com.b3dgs.lionengine.platform.HardwareKeyboard;
import com.b3dgs.lionengine.platform.SystemCursor;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The whole game on the headless platform, the recording renderer, the fake audio backend and, if asked, the fake
 * system cursor, driven frame by frame with scripted input.
 */
final class Harness implements AutoCloseable
{
    /** One frame at 60 frames per second, in nanoseconds. */
    static final long FRAME = 16_666_667L;
    /** Frames per second. */
    static final int SECOND = 60;
    /** Seed of the matches. */
    static final long SEED = 4L;
    /** Steps of the loop for each frame drawn by {@link #steps(int)}. */
    static final int BATCH = 10;
    /** A display mode of the monitor. */
    private static final DisplayMode MODE = new DisplayMode(1920, 1080, 60, 32);

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];
    /** The platform. */
    private final HeadlessPlatform platform;
    /** The renderer, which implements the CRT. */
    private final RecordingBackend renderer = new RecordingBackend(OutputFilter.CRT);
    /** The system cursor, {@code null} without the capability. */
    private final FakeSystemCursor cursor;
    /** The audio backend. */
    private final FakeAudioBackend audio;
    /** The game. */
    private final Game game;

    /**
     * Creates and starts the game, the menu shown, the CRT offered.
     *
     * @param systemCursor {@code true} to offer the system cursor capability.
     */
    Harness(boolean systemCursor)
    {
        this(systemCursor, false);
    }

    /**
     * Creates and starts the game, the menu shown, the CRT offered, played by touch as on Android if asked.
     *
     * @param systemCursor {@code true} to offer the system cursor capability.
     * @param touch {@code true} to play by touch ({@link Game#enableTouch()}).
     */
    Harness(boolean systemCursor, boolean touch)
    {
        this(systemCursor, touch, null);
    }

    /**
     * Creates and starts the game, the menu shown, the CRT offered, played by touch as on Android if asked, the
     * platform telling whether a hardware keyboard is attached if a capability is given (ADR-0293).
     *
     * @param systemCursor {@code true} to offer the system cursor capability.
     * @param touch {@code true} to play by touch ({@link Game#enableTouch()}).
     * @param keyboard The capability of the keyboard, {@code null} for none, as on a desktop.
     */
    Harness(boolean systemCursor, boolean touch, HardwareKeyboard keyboard)
    {
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        platform.setDisplayModes(List.of(MODE));
        platform.attach(renderer);
        cursor = systemCursor ? new FakeSystemCursor() : null;
        if (cursor != null)
        {
            platform.setCapability(SystemCursor.class, cursor);
        }
        if (keyboard != null)
        {
            platform.setCapability(HardwareKeyboard.class, keyboard);
        }
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        game.enableCrt();
        if (touch)
        {
            game.enableTouch();
        }
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
        game.start();
        frames(2);
    }

    /**
     * Runs frames, one update step each.
     *
     * @param count The frames.
     */
    void frames(int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += FRAME;
            platform.iterate();
            audio.advance(FakeAudioBackend.PULL_FRAMES);
        }
    }

    /**
     * Runs steps of the game quickly: {@value #BATCH} steps of the loop for each frame drawn, within its lag cap.
     *
     * @param steps The steps, a multiple of {@value #BATCH}.
     */
    void steps(int steps)
    {
        for (int i = 0; i < steps / BATCH; i++)
        {
            now[0] += FRAME * BATCH;
            platform.iterate();
            audio.advance(FakeAudioBackend.PULL_FRAMES);
        }
    }

    /**
     * Presses and releases a key or a button, with a frame after each.
     *
     * @param code The code.
     */
    void tap(int code)
    {
        final InputState input = game.getInput();
        input.press(code);
        frames(1);
        input.release(code);
        frames(1);
    }

    /**
     * Presses and releases a key several times.
     *
     * @param code The code.
     * @param times The times.
     */
    void tap(int code, int times)
    {
        for (int i = 0; i < times; i++)
        {
            tap(code);
        }
    }

    /**
     * Moves the pointer to a place of the frame, with a frame after.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     */
    void point(double x, double y)
    {
        game.getInput().setPointer(0, x, y, true);
        frames(1);
    }

    /**
     * Clicks a button at a place.
     *
     * @param button The button.
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     */
    void click(int button, double x, double y)
    {
        point(x, y);
        tap(button);
    }

    /**
     * Returns the menu, the active scene.
     *
     * @return The menu.
     */
    MenuScene menu()
    {
        return assertInstanceOf(MenuScene.class, game.getScenes().getActive());
    }

    /**
     * Returns the match, the active scene.
     *
     * @return The match.
     */
    PlayScene play()
    {
        return assertInstanceOf(PlayScene.class, game.getScenes().getActive());
    }

    /**
     * Starts a match from the main menu with the keys.
     *
     * @return The match.
     */
    PlayScene startMatch()
    {
        tap(com.b3dgs.lionengine.input.Key.ENTER);
        frames(1);
        return play();
    }

    /**
     * Returns the game.
     *
     * @return The game.
     */
    Game getGame()
    {
        return game;
    }

    /**
     * Returns the clock of the game, as the time of a network.
     *
     * @return The time.
     */
    NetworkTime getTime()
    {
        return () -> now[0];
    }

    /**
     * Types a text, one character a frame.
     *
     * @param text The text.
     */
    void type(String text)
    {
        for (int i = 0; i < text.length(); i++)
        {
            game.getInput().type(text.charAt(i));
            frames(1);
        }
    }

    /**
     * Returns the platform.
     *
     * @return The platform.
     */
    HeadlessPlatform getPlatform()
    {
        return platform;
    }

    /**
     * Returns the renderer.
     *
     * @return The renderer.
     */
    RecordingBackend getRenderer()
    {
        return renderer;
    }

    /**
     * Returns the system cursor.
     *
     * @return The fake cursor, {@code null} without the capability.
     */
    FakeSystemCursor getCursor()
    {
        return cursor;
    }

    /**
     * Returns the audio backend.
     *
     * @return The fake backend.
     */
    FakeAudioBackend getAudio()
    {
        return audio;
    }

    @Override
    public void close()
    {
        game.close();
    }
}
