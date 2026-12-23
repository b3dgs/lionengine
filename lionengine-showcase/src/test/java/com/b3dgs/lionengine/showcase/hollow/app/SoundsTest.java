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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.render.OutputFilter;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.showcase.GameSounds;
import com.b3dgs.lionengine.showcase.hollow.Events;
import com.b3dgs.lionengine.showcase.hollow.Tuning;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the ambience of a hunt of Grim Hollow: silenced at once on the pause and once the hunt is left, heard again
 * when it resumes, the fire only near one.
 */
final class SoundsTest
{
    /** One frame at 60 frames per second, in nanoseconds. */
    private static final long FRAME = 16_666_667L;
    /** Frames per second. */
    private static final int SECOND = 60;
    /** Seed of the hunts. */
    private static final long SEED = 4L;
    /** Tolerance of a gain. */
    private static final double DELTA = 1.0e-9;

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
    SoundsTest()
    {
        super();
    }

    /**
     * Creates and starts the game on the headless platform, the menu shown.
     */
    @BeforeEach
    void start()
    {
        final RecordingBackend renderer = new RecordingBackend(OutputFilter.NONE);
        platform = new HeadlessPlatform(Game.WIDTH,
                                        Game.HEIGHT,
                                        DisplayOptions.initialRequest(Game.WIDTH, Game.HEIGHT),
                                        new Log().getSink());
        platform.attach(renderer);
        game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                           Assets.createResources(),
                           SEED);
        audio = new FakeAudioBackend(game.getInbox());
        game.attach(audio);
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
     * @param code The key.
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
     * Tells whether the whole ambience is silent.
     *
     * @return {@code true} if the rain, the wind, the thunder and the fire are silent.
     */
    private boolean isSilent()
    {
        final GameSounds sounds = game.getSounds();
        return sounds.getGain(Events.RAIN) + sounds.getGain(Events.WIND) + sounds.getGain(Events.THUNDER)
               + sounds.getGain(Events.FIRE) < DELTA;
    }

    /**
     * The pause silences the ambience, the sounds still playing included; the resume lets it be heard again; the
     * fire is heard only near one.
     */
    @Test
    void testPaused()
    {
        tap(Key.ENTER);
        final PlayScene scene = assertInstanceOf(PlayScene.class, game.getScenes().getActive());
        frames((int) (Tuning.READY_TIME * SECOND) + 2);
        final GameSounds sounds = game.getSounds();
        assertEquals(1.0, sounds.getGain(Events.WIND), DELTA);
        assertEquals(scene.getStage().isFireNear() ? 1.0 : 0.0, sounds.getGain(Events.FIRE), DELTA);

        tap(Key.P);
        assertTrue(scene.isPaused());
        assertTrue(isSilent());
        frames(SECOND);
        assertTrue(isSilent());

        tap(Key.P);
        assertFalse(scene.isPaused());
        assertEquals(1.0, sounds.getGain(Events.WIND), DELTA);
        assertEquals(1.0, sounds.getGain(Events.THUNDER), DELTA);
        assertEquals(scene.getWeather().getRainVolume(), sounds.getGain(Events.RAIN), DELTA);
    }

    /**
     * Leaving the hunt for the menu silences the ambience at once.
     */
    @Test
    void testLeft()
    {
        tap(Key.ENTER);
        frames((int) (Tuning.READY_TIME * SECOND) + 2);

        tap(Key.ESCAPE);

        assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        assertTrue(isSilent());
    }
}
