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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.audio.FakeAudioBackend;
import com.b3dgs.lionengine.showcase.bog.Kind;
import com.b3dgs.lionengine.showcase.bog.Match;
import com.b3dgs.lionengine.showcase.bog.MatchProbe;
import com.b3dgs.lionengine.showcase.bog.Order;
import com.b3dgs.lionengine.showcase.bog.OrderType;

/**
 * Tests of the music of a match (real-time-strategy.md, "Sounds and music"; ADR-0286): the march and its battle layer
 * started in the same step, the layer silent; faded to {@code 1} in {@value Drums#FADE_IN} s while a fight is seen, and
 * to {@code 0} in {@value Drums#FADE_OUT} s after {@value Drums#CALM} s of calm; at the end, both faded out and the
 * theme of the result played once.
 */
final class MusicTest
{
    /** Steps of the calm before the battle layer fades out. */
    private static final int CALM = (int) (Drums.CALM * Harness.SECOND);

    /** The game. */
    private Harness harness;
    /** The scene of the match. */
    private PlayScene scene;

    /**
     * Starts a match.
     */
    @BeforeEach
    void start()
    {
        harness = new Harness(false);
        scene = harness.startMatch();
    }

    /**
     * Closes the game.
     */
    @AfterEach
    void close()
    {
        harness.close();
    }

    /**
     * The sounds attached on one thread, the thread that wires the game, still alive, play the music on another, the
     * runtime thread, as on Android where the activity wires the game on the main thread and the loop runs on the GL
     * thread (regression of ADR-0290: the music was streamed when attached, its loader then refusing the runtime
     * thread).
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testAttachedOnAnotherThread() throws InterruptedException
    {
        final Soundboard sounds = new Soundboard(Assets.createResources());
        final FakeAudioBackend backend = new FakeAudioBackend(harness.getGame().getInbox());
        final CountDownLatch attached = new CountDownLatch(1);
        final CountDownLatch played = new CountDownLatch(1);
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        final Thread wiring = new Thread(() ->
        {
            try
            {
                sounds.attach(backend);
            }
            catch (final RuntimeException exception)
            {
                failure.set(exception);
            }
            attached.countDown();
            awaitQuietly(played);
        });
        wiring.start();
        try
        {
            assertTrue(attached.await(10L, TimeUnit.SECONDS));
            assertNull(failure.get());
            sounds.getMusic().playMenu();
            sounds.getMusic().playMarch();
            assertEquals(2, sounds.getMusic().getPlaying());
            assertTrue(sounds.getMusic().getBattle().isPlaying());
            assertEquals(2, backend.getStreamVoices().size());
        }
        finally
        {
            played.countDown();
            wiring.join();
        }
        sounds.release();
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
            latch.await(10L, TimeUnit.SECONDS);
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * The battle layer by itself: it rises at the first fight, stays while fights go on, falls after the calm, and
     * rises again at the next fight.
     */
    @Test
    void testDrums()
    {
        final Drums drums = new Drums();
        final double step = 1.0 / Harness.SECOND;
        assertEquals(Drums.NONE, drums.update(step, false));
        assertEquals(Drums.RISE, drums.update(step, true));
        assertEquals(Drums.NONE, drums.update(step, true));
        for (int i = 0; i < CALM - 1; i++)
        {
            assertEquals(Drums.NONE, drums.update(step, false), Integer.toString(i));
        }
        assertEquals(Drums.FALL, drums.update(step, false));
        assertEquals(Drums.NONE, drums.update(step, false));
        assertEquals(Drums.RISE, drums.update(step, true));
    }

    /**
     * The march and the battle layer start in the same step: both voices have played as many frames, the layer at
     * gain {@code 0}.
     */
    @Test
    void testStartTogether()
    {
        final Soundboard sounds = harness.getGame().getSounds();
        final FakeAudioBackend audio = harness.getAudio();
        final int march = audio.getStreamVoices().get(0);
        final int battle = audio.getStreamVoices().get(1);
        assertTrue(sounds.getMusic().getBattle().isPlaying());
        harness.frames(Harness.SECOND);
        assertTrue(audio.getPlayedFrames(march) > 0);
        assertEquals(audio.getPlayedFrames(march), audio.getPlayedFrames(battle));
        assertEquals(0.0, audio.getGain(battle));
        assertEquals(0.0, sounds.getMusic().getBattleGain());
    }

    /**
     * A fight in the view fades the battle layer in; after the calm it fades out.
     */
    @Test
    void testFadeInAndOut()
    {
        final Soundboard sounds = harness.getGame().getSounds();
        final Match match = scene.getMatch();
        final double x = match.getLevel().getStartX(Match.PLAYER) + 6.5;
        final double y = match.getLevel().getStartY(Match.PLAYER) + 1.5;
        final long raider = MatchProbe.addUnit(match, Kind.GOBLIN_RAIDER, Match.PLAYER, x, y);
        final long thrall = MatchProbe.addUnit(match, Kind.BONE_THRALL, Match.COMPUTER, x + 0.7, y);
        harness.frames(1);
        assertTrue(scene.getView().getLens().isInView(x, y));
        match.give(Order.toward(OrderType.ATTACK, Match.PLAYER, new long[]
        {
            raider
        }, thrall));
        int frames = 0;
        while (sounds.getMusic().getBattleGain() < 1.0 && frames < Harness.SECOND * 2)
        {
            harness.frames(1);
            frames++;
        }
        assertEquals(1.0, sounds.getMusic().getBattleGain());
        assertTrue(harness.getAudio().isFading(harness.getAudio().getStreamVoices().get(1)));
        MatchProbe.kill(match, thrall, Match.PLAYER);
        MatchProbe.calm(match, raider);
        harness.frames(CALM + Harness.SECOND);
        assertEquals(0.0, sounds.getMusic().getBattleGain());
    }

    /**
     * At the end of a match the march and its layer fade out in {@value Music#END_FADE} s, then the theme of
     * the result plays.
     */
    @Test
    void testEnd()
    {
        final Soundboard sounds = harness.getGame().getSounds();
        final int march = harness.getAudio().getStreamVoices().get(0);
        scene.surrender();
        harness.frames(2);
        assertTrue(harness.getAudio().isFading(march));
        assertEquals(2, sounds.getMusic().getPlaying());
        harness.frames(Harness.SECOND + 2);
        assertEquals(Music.THEME, sounds.getMusic().getPlaying());
        assertFalse(sounds.getMusic().getBattle().isPlaying());
        assertEquals(1, harness.getAudio().getStreamVoices().size());
    }
}
