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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.concurrent.CountDownLatch;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link AudioDecoders} (ADR-0020, ADR-0119, ADR-0464): the WAV decoder built in, one registration for the
 * short and the long sounds, the arguments and the thread.
 */
final class AudioDecodersTest
{
    /** Key of a WAV sound. */
    private static final ResourceKey WAV = new ResourceKey("sounds/beep.wav");
    /** Key of a sound of another extension. */
    private static final ResourceKey RAW = new ResourceKey("sounds/beep.raw");

    /** The decoders. */
    private final AudioDecoders decoders = new AudioDecoders();

    /**
     * WAV is built in and may be replaced; another extension is refused until it is registered.
     */
    @Test
    void testSet()
    {
        assertInstanceOf(WavDecoder.class, decoders.get(WAV));
        assertThrows(AudioDecodingException.class, () -> decoders.get(RAW));
        final WavDecoder decoder = new WavDecoder(10);

        decoders.set("raw", decoder);
        decoders.set("wav", decoder);

        assertSame(decoder, decoders.get(RAW));
        assertSame(decoder, decoders.get(WAV));
    }

    /**
     * One registration serves the short and the long sounds.
     */
    @Test
    void testShared()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(RAW, LongSoundTest.wav(5));
        final Resources resources = new Resources(provider);
        decoders.set("raw", new WavDecoder());

        final ShortSound effect = new ShortSoundCache(resources, decoders).load(RAW);
        final LongSound music = new LongSoundLoader(resources, decoders).decode(RAW);
        music.prepare();

        assertEquals(5, effect.getBuffer().getFrames());
        assertEquals(effect.getFormat(), music.getFormat());
    }

    /**
     * The extension and the decoder are checked.
     */
    @Test
    void testArguments()
    {
        final WavDecoder decoder = new WavDecoder();

        assertThrows(IllegalArgumentException.class, () -> decoders.set(null, decoder));
        assertThrows(IllegalArgumentException.class, () -> decoders.set("", decoder));
        assertThrows(IllegalArgumentException.class, () -> decoders.set("a.b", decoder));
        assertThrows(IllegalArgumentException.class, () -> decoders.set("wav", null));
    }

    /**
     * Any thread registers before the first use; afterwards only the thread of the use does, while it lives.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testThread() throws InterruptedException
    {
        decoders.set("raw", new WavDecoder());
        final CountDownLatch used = new CountDownLatch(1);
        final CountDownLatch checked = new CountDownLatch(1);
        final Thread runtime = new Thread(() ->
        {
            decoders.get(RAW);
            used.countDown();
            try
            {
                checked.await();
            }
            catch (final InterruptedException exception)
            {
                Thread.currentThread().interrupt();
            }
        });
        runtime.start();
        used.await();
        final WavDecoder decoder = new WavDecoder();

        assertThrows(IllegalStateException.class, () -> decoders.set("wav", decoder));

        checked.countDown();
        runtime.join();
        assertDoesNotThrow(() -> decoders.set("wav", decoder));
    }
}
