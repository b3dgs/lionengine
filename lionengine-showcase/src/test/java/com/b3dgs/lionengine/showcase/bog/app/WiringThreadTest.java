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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.DisplayMode;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.showcase.DisplayOptions;
import com.b3dgs.lionengine.showcase.GameContexts;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The game wired on one thread, which stays alive, and run on another, as on Android: the activity creates the game,
 * attaches its audio and starts it on the main thread, and the loop runs on the GL thread (ADR-0018, ADR-0290). The
 * menu, a match started by a tap, a few seconds of it and the way back to the menu run on the second thread.
 */
final class WiringThreadTest
{
    /** Longest wait of the wiring thread, in seconds. */
    private static final long WAIT = 20L;

    /** The time of the clock, in nanoseconds. */
    private final long[] now = new long[1];

    /**
     * Creates the test.
     */
    WiringThreadTest()
    {
        super();
    }

    /**
     * Runs frames of the game on the calling thread.
     *
     * @param platform The platform.
     * @param audio The audio backend.
     * @param count The frames.
     */
    private void frames(HeadlessPlatform platform, FakeAudioBackend audio, int count)
    {
        for (int i = 0; i < count; i++)
        {
            now[0] += Harness.FRAME;
            platform.iterate();
            audio.advance(FakeAudioBackend.PULL_FRAMES);
        }
    }

    /**
     * Waits for a latch, the interruption kept.
     *
     * @param latch The latch.
     */
    private static void awaitQuietly(CountDownLatch latch)
    {
        try
        {
            latch.await(WAIT, TimeUnit.SECONDS);
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * The game wired on a thread kept alive plays its menu, a match started by a tap and the menu again on another.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testWiredOnAnotherThread() throws InterruptedException
    {
        final HeadlessPlatform platform = new HeadlessPlatform(Game.WIDTH,
                                                               Game.HEIGHT,
                                                               DisplayOptions.initialRequest(ScreenMode.FULL_WINDOW,
                                                                                             Game.WIDTH,
                                                                                             Game.HEIGHT),
                                                               new Log().getSink());
        platform.setDisplayModes(List.of(new DisplayMode(1920, 1080, 60, 32)));
        final RecordingBackend renderer = new RecordingBackend();
        platform.attach(renderer);
        final AtomicReference<Game> wired = new AtomicReference<>();
        final AtomicReference<FakeAudioBackend> sound = new AtomicReference<>();
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final CountDownLatch ready = new CountDownLatch(1);
        final CountDownLatch finished = new CountDownLatch(1);
        final Thread main = new Thread(() ->
        {
            try
            {
                final Game game = Game.create(GameContexts.create(platform, renderer, () -> now[0], new Log()),
                                              Assets.createResources(),
                                              1L);
                final FakeAudioBackend audio = new FakeAudioBackend(game.getInbox());
                game.attach(audio);
                game.enableTouch();
                game.start();
                sound.set(audio);
                wired.set(game);
            }
            catch (final RuntimeException exception)
            {
                failure.set(exception);
            }
            ready.countDown();
            awaitQuietly(finished);
        });
        main.start();
        try
        {
            assertTrue(ready.await(WAIT, TimeUnit.SECONDS));
            assertNull(failure.get());
            final Game game = wired.get();
            final FakeAudioBackend audio = sound.get();
            frames(platform, audio, Harness.SECOND);
            assertInstanceOf(MenuScene.class, game.getScenes().getActive());
            final InputState input = game.getInput();
            input.setPointer(0, 200.0, 187.5, true);
            input.press(PointerButton.LEFT);
            frames(platform, audio, 2);
            input.setPointer(0, 200.0, 187.5, false);
            input.release(PointerButton.LEFT);
            frames(platform, audio, 2);
            assertInstanceOf(PlayScene.class, game.getScenes().getActive());
            frames(platform, audio, Harness.SECOND * 3);
            input.press(Key.BACK);
            frames(platform, audio, 1);
            input.release(Key.BACK);
            frames(platform, audio, 1);
            assertTrue(game.getPlay().isPaused());
            game.showMenu();
            frames(platform, audio, Harness.SECOND);
            assertInstanceOf(MenuScene.class, game.getScenes().getActive());
        }
        finally
        {
            finished.countDown();
            main.join();
        }
        wired.get().close();
    }
}
