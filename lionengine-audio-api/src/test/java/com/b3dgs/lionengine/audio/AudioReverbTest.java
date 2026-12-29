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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of the reverberation through {@link Audio} and its groups on the fake backend, and of {@link Reverb} (ADR-0597,
 * REQ-AUDIO-018).
 */
final class AudioReverbTest
{
    /** Format of the sounds. */
    private static final PcmFormat FORMAT = new PcmFormat(1_000, PcmFormat.MONO);
    /** Key of the short sound. */
    private static final ResourceKey STEP = new ResourceKey("sounds/step.wav");
    /** Key of the music. */
    private static final ResourceKey MUSIC = new ResourceKey("music/theme.wav");
    /** Send of the tests. */
    private static final double SEND = 0.4;

    /** The resources of the sounds. */
    private final Resources resources = createResources();
    /** The backend. */
    private final FakeAudioBackend backend = new FakeAudioBackend(new InboxSpy());
    /** The audio system. */
    private final Audio audio = new Audio(backend);

    /**
     * Creates the resources, a short sound and a music.
     *
     * @return The resources.
     */
    private static Resources createResources()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final byte[] sound = WavWriter.write(new PcmBuffer(FORMAT, new short[2_000]), 16);
        provider.put(STEP, sound);
        provider.put(MUSIC, sound);
        return new Resources(provider);
    }

    /**
     * The place given to the audio system reaches the backend; it is a room at first, and {@code null} is refused.
     */
    @Test
    void testPlace()
    {
        assertSame(Reverb.ROOM, audio.getReverb());
        assertSame(Reverb.ROOM, backend.getReverb());

        audio.setReverb(Reverb.CAVE);

        assertSame(Reverb.CAVE, audio.getReverb());
        assertSame(Reverb.CAVE, backend.getReverb());
        assertThrows(IllegalArgumentException.class, () -> audio.setReverb(null));
        assertSame(Reverb.CAVE, audio.getReverb());
    }

    /**
     * An invalid decay or damping is refused; the limits are accepted.
     */
    @Test
    void testReverbRefused()
    {
        assertEquals(Reverb.MAX_DECAY, new Reverb(Reverb.MAX_DECAY, Audio.NO_LOW_PASS).decay());
        final double damping = Reverb.ROOM.damping();
        final double[] decays =
        {
            0.0, -1.0, Reverb.MAX_DECAY + 1.0, Double.NaN
        };
        for (final double decay : decays)
        {
            assertThrows(IllegalArgumentException.class, () -> new Reverb(decay, damping));
        }
        assertThrows(IllegalArgumentException.class, () -> new Reverb(1.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new Reverb(1.0, Double.NaN));
    }

    /**
     * The send of a group reaches every voice of the group at once, long and short, and a voice played later from its
     * play, streamed or decoded; the voices of the other groups send nothing.
     */
    @Test
    void testGroupSend()
    {
        final MixerGroup effects = audio.getGroup(MixerGroup.EFFECTS);
        final MixerGroup music = audio.getGroup(MixerGroup.MUSIC);
        assertEquals(Audio.MIN_REVERB_SEND, effects.getReverbSend());
        final ShortSound step = new ShortSoundCache(resources).load(STEP);
        final LongSoundLoader loader = new LongSoundLoader(resources);
        final LongSound streamed = loader.stream(MUSIC);
        final int effect = audio.play(step);
        final int first = audio.play(streamed);

        effects.setReverbSend(SEND);

        assertEquals(SEND, effects.getReverbSend());
        assertEquals(SEND, backend.getReverbSend(effect));
        assertEquals(Audio.MIN_REVERB_SEND, backend.getReverbSend(first));
        assertEquals(SEND, backend.getReverbSend(audio.play(step)));

        streamed.stop();
        music.setReverbSend(Audio.MAX_REVERB_SEND);
        assertEquals(Audio.MAX_REVERB_SEND, backend.getReverbSend(audio.play(streamed)));
        final LongSound decoded = loader.decode(MUSIC);
        assertEquals(Audio.MAX_REVERB_SEND, backend.getReverbSend(audio.play(decoded)));
        streamed.release();
        decoded.release();
    }

    /**
     * An invalid send is refused and changes nothing.
     */
    @Test
    void testSendRefused()
    {
        final MixerGroup effects = audio.getGroup(MixerGroup.EFFECTS);
        effects.setReverbSend(SEND);
        assertThrows(IllegalArgumentException.class, () -> effects.setReverbSend(-SEND));
        assertThrows(IllegalArgumentException.class, () -> effects.setReverbSend(1.0 + SEND));
        assertThrows(IllegalArgumentException.class, () -> effects.setReverbSend(Double.NaN));
        assertEquals(SEND, effects.getReverbSend());
    }
}
