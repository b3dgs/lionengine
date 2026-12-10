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
package com.b3dgs.lionengine.examples.tutorial.platformer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.WavDecoder;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.awt.AwtSurface;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Plays the {@link Platformer} headless, wired by {@link PlatformerDesktop.Game#wire} on a headless platform carrying a
 * canvas: AWT key events are sent to the listeners of the canvas, as the AWT event thread would, and go through the
 * input adapter and the inbox of the loop; the frames are recorded by {@link RecordingBackend} and the sounds by
 * {@link FakeAudioBackend}. Checks the landing and the jump, the coins and their sound, a hedgehog and a pit sending
 * the fox back to the start, the den clearing the level, what is drawn, and the release of the images on close.
 */
final class PlatformerTest
{
    /** Steps per second of the default loop configuration. */
    private static final int RATE = 60;
    /** Nanoseconds per step. */
    private static final long STEP_NANOS = 1_000_000_000L / RATE;
    /** Top of the ground, in meters. */
    private static final double GROUND = 2.0;
    /** The center of the fox at the start, in meters. */
    private static final double START_X = 3.0;
    /** The feet of the fox at the start, in meters: one meter above the ground. */
    private static final double START_BOTTOM = 3.0;
    /** Longest wait for an event, in steps: five seconds. */
    private static final int TIMEOUT = 5 * RATE;
    /** Tolerance on positions, in meters. */
    private static final double TOLERANCE = 1.0E-9;
    /** A place on the ground left of the first hedgehog, right of the crates, in meters. */
    private static final double BEFORE_HEDGEHOG = 31.5;
    /** A place on the ground left of the first pit, in meters. */
    private static final double BEFORE_PIT = 16.0;
    /** A place on the ground left of the den, right of the second hedgehog, in meters. */
    private static final double BEFORE_DEN = 57.0;

    /**
     * Returns the frames of a sound of the game, decoded from its file.
     *
     * @param key The key of the sound.
     * @return The frames of the sound.
     * @throws IOException If the sound cannot be read.
     */
    private static int frames(ResourceKey key) throws IOException
    {
        try (InputStream input = Platformer.createResources().open(key))
        {
            return new WavDecoder().decode(input).getFrames();
        }
    }

    /** Canvas of the headless platform, whose listeners receive the events. */
    private final Canvas canvas = new Canvas();
    /** Clock of the loop. */
    private final ControllableClock clock = new ControllableClock();
    /** Renderer recording the frames. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The headless platform. */
    private final HeadlessPlatform platform;
    /** The game, wired on the headless platform. */
    private final PlatformerDesktop.Game game;
    /** The level of the game. */
    private final Level level;
    /** {@code true} once the test has closed the game itself. */
    private boolean closed;

    /**
     * Creates the test: the game wired, started, and its scene entered after a first iteration.
     */
    PlatformerTest()
    {
        final Log log = new Log();
        platform = new HeadlessPlatform(Platformer.WIDTH,
                                        Platformer.HEIGHT,
                                        new DisplayRequest(ScreenMode.WINDOWED,
                                                           null,
                                                           null,
                                                           ScalingPolicy.FIT,
                                                           Collections.emptyList()),
                                        log.getSink());
        platform.setCapability(AwtSurface.class, () -> canvas);
        game = PlatformerDesktop.Game.wire(platform, backend, clock, log, FakeAudioBackend::new);
        game.platformer().start();
        platform.iterate();
        level = game.platformer().getLevel();
    }

    /**
     * Stops the loop, releases the game and closes the audio backend.
     */
    @AfterEach
    void close()
    {
        if (!closed)
        {
            game.platformer().stop();
            game.platformer().close();
        }
        game.audio().close();
    }

    /**
     * Runs steps, one iteration each.
     *
     * @param steps The number of steps.
     */
    private void step(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            clock.advance(STEP_NANOS);
            platform.iterate();
        }
    }

    /**
     * Runs steps until the fox has gone back to the start once, at most {@link #TIMEOUT}.
     */
    private void stepUntilRestart()
    {
        for (int i = 0; i < TIMEOUT && level.getRestarts() == 0; i++)
        {
            step(1);
        }
    }

    /**
     * Sends a key event to the canvas.
     *
     * @param id {@link KeyEvent#KEY_PRESSED} or {@link KeyEvent#KEY_RELEASED}.
     * @param keyCode The AWT key code.
     */
    private void key(int id, int keyCode)
    {
        final KeyEvent event = new KeyEvent(canvas,
                                            id,
                                            0L,
                                            0,
                                            keyCode,
                                            KeyEvent.CHAR_UNDEFINED,
                                            KeyEvent.KEY_LOCATION_STANDARD);
        for (final KeyListener listener : canvas.getKeyListeners())
        {
            if (id == KeyEvent.KEY_PRESSED)
            {
                listener.keyPressed(event);
            }
            else
            {
                listener.keyReleased(event);
            }
        }
    }

    /**
     * Returns the frames of each sound played so far, in the order they were requested.
     *
     * @return The frames of each played sound.
     */
    private int[] played()
    {
        final List<PcmBuffer> played = ((FakeAudioBackend) game.audio()).getPlayed();
        return played.stream().mapToInt(PcmBuffer::getFrames).toArray();
    }

    /**
     * The fox falls from its start and lands on the ground; the space bar makes it jump, with the jump sound, and it
     * lands again.
     *
     * @throws IOException If a sound cannot be read.
     */
    @Test
    void testLandAndJump() throws IOException
    {
        final Fox fox = level.getFox();
        assertEquals(START_BOTTOM, fox.getBottom(), TOLERANCE);

        step(RATE / 2);

        assertTrue(fox.isGrounded());
        assertEquals(GROUND, fox.getBottom(), TOLERANCE);
        assertEquals(START_X, fox.getX(), TOLERANCE);
        assertEquals(0, played().length);

        key(KeyEvent.KEY_PRESSED, KeyEvent.VK_SPACE);
        step(RATE / 4);
        key(KeyEvent.KEY_RELEASED, KeyEvent.VK_SPACE);

        assertFalse(fox.isGrounded());
        assertTrue(fox.getBottom() > GROUND + 1.0);
        assertEquals(1, fox.getJumps());
        assertArrayEquals(new int[]
        {
            frames(PlatformerSounds.JUMP)
        }, played());

        step(RATE);

        assertTrue(fox.isGrounded());
        assertEquals(GROUND, fox.getBottom(), TOLERANCE);
    }

    /**
     * Running right takes the three coins on the ground, one sound each, and the counter shows them.
     *
     * @throws IOException If a sound cannot be read.
     */
    @Test
    void testCollect() throws IOException
    {
        final Coins coins = level.getCoins();
        assertEquals(12, coins.size());

        key(KeyEvent.KEY_PRESSED, KeyEvent.VK_RIGHT);
        step(RATE);

        assertEquals(3, coins.getCount());
        assertTrue(coins.isTaken(0));
        assertTrue(coins.isTaken(2));
        assertFalse(coins.isTaken(3));
        final int coin = frames(PlatformerSounds.COIN);
        assertArrayEquals(new int[]
        {
            coin, coin, coin
        }, played());
        assertEquals(1, level.getFox().getFacing());
    }

    /**
     * Running into a hedgehog puts the fox back at the start, with the hurt sound; the coins taken stay taken.
     *
     * @throws IOException If a sound cannot be read.
     */
    @Test
    void testHedgehog() throws IOException
    {
        final Fox fox = level.getFox();
        step(1);
        fox.respawn(BEFORE_HEDGEHOG, GROUND);
        key(KeyEvent.KEY_PRESSED, KeyEvent.VK_RIGHT);

        stepUntilRestart();

        assertEquals(1, level.getRestarts());
        assertEquals(START_X, fox.getX(), TOLERANCE);
        assertEquals(START_BOTTOM, fox.getBottom(), TOLERANCE);
        assertArrayEquals(new int[]
        {
            frames(PlatformerSounds.HURT)
        }, played());
        assertFalse(level.isCleared());
    }

    /**
     * Running into a pit puts the fox back at the start, with the hurt sound.
     *
     * @throws IOException If a sound cannot be read.
     */
    @Test
    void testPit() throws IOException
    {
        final Fox fox = level.getFox();
        step(1);
        fox.respawn(BEFORE_PIT, GROUND);
        key(KeyEvent.KEY_PRESSED, KeyEvent.VK_RIGHT);

        stepUntilRestart();

        assertEquals(1, level.getRestarts());
        assertEquals(START_X, fox.getX(), TOLERANCE);
        assertArrayEquals(new int[]
        {
            frames(PlatformerSounds.HURT)
        }, played());
    }

    /**
     * Reaching the den clears the level, with its sound: the fox stops, the keys no longer move it, and the message is
     * drawn.
     *
     * @throws IOException If a sound cannot be read.
     */
    @Test
    void testGoal() throws IOException
    {
        final Fox fox = level.getFox();
        step(1);
        fox.respawn(BEFORE_DEN, GROUND);
        key(KeyEvent.KEY_PRESSED, KeyEvent.VK_RIGHT);
        step(RATE / 2);

        assertTrue(level.isCleared());
        assertArrayEquals(new int[]
        {
            frames(PlatformerSounds.CLEAR)
        }, played());
        final double x = fox.getX();

        step(RATE / 2);

        assertEquals(x, fox.getX(), TOLERANCE);
        assertEquals(0, level.getRestarts());
        assertEquals(1, played().length);
        // The den is drawn with the fox inside: its second cell.
        assertTrue(backend.getLastFrame()
                          .stream()
                          .anyMatch(command -> command.getSourceX() == PlatformerAssets.DEN_WIDTH
                                               && command.getSourceHeight() == PlatformerAssets.DEN_HEIGHT));
    }

    /**
     * A frame draws the sky first, at the logical size of the game; closing the game releases its images.
     */
    @Test
    void testRenderAndRelease()
    {
        step(1);
        final List<RecordedCommand> frame = backend.getLastFrame();
        assertFalse(frame.isEmpty());
        assertEquals(Platformer.WIDTH, frame.get(0).getSourceWidth());
        assertEquals(Platformer.HEIGHT, frame.get(0).getSourceHeight());
        final int sky = frame.get(0).getTexture();
        assertTrue(backend.isAlive(sky));

        game.platformer().stop();
        game.platformer().close();
        closed = true;

        assertFalse(backend.isAlive(sky));
    }
}
