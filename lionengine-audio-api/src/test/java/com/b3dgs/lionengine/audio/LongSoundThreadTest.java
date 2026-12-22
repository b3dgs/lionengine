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
package com.b3dgs.lionengine.audio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.b3dgs.lionengine.AsyncHandle;
import com.b3dgs.lionengine.AsyncState;
import com.b3dgs.lionengine.FakeWorkerPool;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of what a {@link LongSound} does beside the runtime thread: the decoder thread of its loader, which never
 * outlives the sounds playing, and its preparation on a loading worker, whose result is freed when no sound takes it
 * (ADR-0473, REQ-AUDIO-006, REQ-RT-004).
 */
@Timeout(value = 60L, unit = TimeUnit.SECONDS)
final class LongSoundThreadTest
{
    /** Frames of the music, longer than the default buffer. */
    private static final int MUSIC_FRAMES = 40_000;
    /** Key of the music. */
    private static final ResourceKey MUSIC = new ResourceKey("music/theme.wav");
    /** Key of a sound that does not exist. */
    private static final ResourceKey MISSING = new ResourceKey("music/missing.wav");

    /** The workers. */
    private final FakeWorkerPool workers = new FakeWorkerPool(1);
    /** The inbox. */
    private final InboxSpy inbox = new InboxSpy();
    /** The backend. */
    private final FakeAudioBackend backend = new FakeAudioBackend(inbox, 4);
    /** The audio system. */
    private final Audio audio = new Audio(backend, 2, VoicePolicy.STEAL);
    /** The resources. */
    private FakeResourceProvider provider;
    /** The loader. */
    private LongSoundLoader loader;

    /**
     * Creates the resources and the loader.
     */
    @BeforeEach
    void prepare()
    {
        provider = new FakeResourceProvider(false);
        provider.put(MUSIC, LongSoundTest.wav(MUSIC_FRAMES));
        loader = new LongSoundLoader(new Resources(provider));
    }

    /**
     * Returns the decoder thread, which a sound playing has.
     *
     * @return The thread, running.
     */
    private Thread thread()
    {
        final Thread thread = loader.getFeeder().getThread();
        assertNotNull(thread);
        assertTrue(thread.isAlive());
        return thread;
    }

    /**
     * Checks that a decoder thread ends, without other help than what the test did.
     *
     * @param thread The thread.
     * @throws InterruptedException If interrupted.
     */
    private void assertEnds(Thread thread) throws InterruptedException
    {
        thread.join();
        assertNull(loader.getFeeder().getThread());
    }

    /**
     * The decoder thread runs from the play of a streamed sound until its end, its stop or its release; a sound
     * prepared, refused by the backend or fully decoded has none.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testDecoderThreadLife() throws InterruptedException
    {
        final LongSound music = loader.stream(MUSIC);
        music.prepare();
        final LongSound decoded = loader.decode(MUSIC);
        audio.play(decoded);
        final Audio busy = new Audio(new FakeAudioBackend(inbox, 1), 1, VoicePolicy.STEAL);
        busy.play(loader.decode(MUSIC));
        assertEquals(AudioBackend.NO_VOICE, busy.play(music));
        assertNull(loader.getFeeder().getThread());

        audio.play(music);
        final Thread ended = thread();
        backend.advance(MUSIC_FRAMES + 1);
        inbox.deliverAll();
        assertFalse(music.isPlaying());
        assertEnds(ended);

        audio.play(music);
        final Thread stopped = thread();
        music.stop();
        assertEnds(stopped);

        audio.play(music);
        final Thread released = thread();
        music.release();
        assertEnds(released);
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A game that closes: its sounds released, before or after its backend is closed, leave no thread and no open
     * resource, a looping one with its next pass open included.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testClosedGame() throws InterruptedException
    {
        final LongSound music = loader.stream(MUSIC);
        final LongSound ambient = loader.stream(MUSIC);
        music.setLooping(true);
        audio.play(music);
        audio.play(ambient);
        backend.advance(MUSIC_FRAMES);
        final Thread thread = thread();
        assertEquals(3, provider.getUnclosed());

        ambient.release();
        backend.close();
        music.release();

        assertEnds(thread);
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A sound prepared on a worker is prepared at the delivery only, streamed or fully decoded, and plays then; a sound
     * already prepared gives a ready handle.
     */
    @Test
    void testPrepareAsync()
    {
        final LongSound music = loader.stream(MUSIC);
        final LongSound loop = loader.decode(MUSIC);

        final AsyncHandle<LongSound> streamed = music.prepareAsync(workers, inbox);
        final AsyncHandle<LongSound> decoded = loop.prepareAsync(workers, inbox);
        assertEquals(0, provider.getOpened());
        workers.runAll();
        assertEquals(2, provider.getOpened());
        assertEquals(AsyncState.PENDING, streamed.getState());
        assertFalse(music.isPrepared());
        inbox.deliverAll();

        assertSame(music, streamed.get());
        assertSame(loop, decoded.get());
        assertTrue(music.isPrepared());
        assertTrue(loop.isPrepared());
        final AsyncHandle<LongSound> again = music.prepareAsync(workers, inbox);
        assertEquals(AsyncState.READY, again.getState());
        assertSame(music, again.get());
        assertTrue(audio.play(music) > 0);
        assertTrue(audio.play(loop) > 0);
        assertEquals(2, provider.getOpened());
        music.release();
        loop.release();
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * What no sound takes is closed: the result of a request cancelled before or after its work, of a sound prepared
     * meanwhile, which keeps its own, and of a sound released meanwhile, whose request fails.
     */
    @Test
    void testPrepareAsyncDiscarded()
    {
        final LongSound music = loader.stream(MUSIC);
        final AsyncHandle<LongSound> cancelled = music.prepareAsync(workers, inbox);
        workers.runAll();
        assertEquals(1, provider.getUnclosed());
        assertTrue(cancelled.cancel());
        inbox.deliverAll();
        assertEquals(0, provider.getUnclosed());
        assertFalse(music.isPrepared());

        final AsyncHandle<LongSound> late = music.prepareAsync(workers, inbox);
        music.prepare();
        final StreamBuffer kept = music.getStream();
        workers.runAll();
        inbox.deliverAll();
        assertSame(music, late.get());
        assertSame(kept, music.getStream());
        assertEquals(1, provider.getUnclosed());

        music.stop();
        final LongSound gone = loader.stream(MUSIC);
        final AsyncHandle<LongSound> released = gone.prepareAsync(workers, inbox);
        workers.runAll();
        gone.release();
        inbox.deliverAll();
        assertEquals(AsyncState.FAILED, released.getState());
        assertInstanceOf(IllegalStateException.class, released.getFailure());
        assertFalse(gone.isPrepared());

        final AsyncHandle<LongSound> decoded = loader.decode(MUSIC).prepareAsync(workers, inbox);
        decoded.cancel();
        workers.runAll();
        inbox.deliverAll();
        music.release();
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * The errors of the resource are the failure of the handle, as those of {@link LongSound#prepare()}; a released
     * sound and invalid arguments are refused at once.
     */
    @Test
    void testPrepareAsyncErrors()
    {
        final LongSound missing = loader.stream(MISSING);
        final AsyncHandle<LongSound> failed = missing.prepareAsync(workers, inbox);
        workers.runAll();
        inbox.deliverAll();
        assertInstanceOf(ResourceException.class, failed.getFailure());
        assertFalse(missing.isPrepared());

        final LongSound music = loader.stream(MUSIC);
        assertThrows(IllegalArgumentException.class, () -> music.prepareAsync(null, inbox));
        assertThrows(IllegalArgumentException.class, () -> music.prepareAsync(workers, null));
        music.release();
        assertThrows(IllegalStateException.class, () -> music.prepareAsync(workers, inbox));
        assertEquals(0, workers.getPendingCount());
    }
}
