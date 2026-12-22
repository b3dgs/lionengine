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
package com.b3dgs.lionengine.examples.audio;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.audio.PcmBuffer;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.mixer.MixLoop;
import com.b3dgs.lionengine.audio.mixer.MixOutput;
import com.b3dgs.lionengine.audio.mixer.SoftwareMixer;

/**
 * Mixes sounds offline with the software mixer of {@code audio-mixer}, the mixer of the desktop and Android backends:
 * the voices are mixed into 16-bit stereo PCM in memory instead of a device (REQ-AUDIO-001, REQ-AUDIO-002,
 * REQ-DOC-001, ADR-0070, ADR-0126).
 *
 * <p>
 * A backend over another output library does the same with a thread of its own: it creates a {@link SoftwareMixer} at
 * the rate of its output, implements {@link MixOutput} over the output (a blocking {@code write} paces the mixing; its
 * result {@code false} ends the loop), and extends {@link com.b3dgs.lionengine.audio.mixer.MixedBackend}, which runs a
 * {@link MixLoop} on the mixing thread and gives every call of the backend SPI to the mixer, as {@code
 * JavaSoundBackend} and {@code AndroidAudioBackend} do. Here the loop runs on the calling thread and the output refuses
 * a buffer once it has the frames asked, which ends the loop. Sounds of another rate are resampled and mono sounds
 * played on both channels as they are mixed.
 * </p>
 *
 * @since 11.0.0
 */
public final class MixdownExample
{
    /** Sample rate of the mixdown, in Hz. */
    public static final int RATE = 44_100;
    /** Frames mixed at a time. */
    public static final int BUFFER_FRAMES = 256;
    /** Voices of the mixer. */
    public static final int VOICES = 8;
    /** Bytes of a stereo frame of 16-bit samples. */
    public static final int FRAME_BYTES = PcmFormat.STEREO * (Short.SIZE / Byte.SIZE);

    /**
     * Private constructor.
     */
    private MixdownExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Mixes sounds started together into 16-bit signed little-endian stereo at {@link #RATE}.
     *
     * @param inbox The inbox receiving the ends of the voices (never {@code null}).
     * @param sounds The sounds, started together on their own voices, at most {@link #VOICES}.
     * @param gain The gain of every sound, in {@code [0, 1]}.
     * @param frames The frames of the mixdown (positive).
     * @return The mixed bytes, {@code frames} times {@link #FRAME_BYTES} long.
     */
    public static byte[] mixdown(Inbox inbox, PcmBuffer[] sounds, double gain, int frames)
    {
        final SoftwareMixer mixer = new SoftwareMixer(inbox, VOICES, RATE, BUFFER_FRAMES);
        for (final PcmBuffer sound : sounds)
        {
            mixer.play(sound, gain, false);
        }
        final Capture capture = new Capture(frames * FRAME_BYTES);
        new MixLoop(mixer, capture).run();
        mixer.close();
        return capture.getBytes();
    }

    /**
     * Output keeping the mixed bytes in memory until it is full.
     */
    private static final class Capture implements MixOutput
    {
        /** The bytes kept. */
        private final byte[] bytes;
        /** The bytes written. */
        private int written;

        /**
         * Creates the output.
         *
         * @param length The bytes to keep.
         */
        Capture(int length)
        {
            bytes = new byte[length];
        }

        /**
         * Returns the bytes kept.
         *
         * @return The bytes, owned by the caller.
         */
        byte[] getBytes()
        {
            return bytes;
        }

        @Override
        public boolean write(byte[] data, int length)
        {
            final int copied = Math.min(length, bytes.length - written);
            System.arraycopy(data, 0, bytes, written, copied);
            written += copied;
            return written < bytes.length;
        }

        @Override
        public long getPlayedFrames()
        {
            return (long) written / FRAME_BYTES;
        }

        @Override
        public void close()
        {
            // Nothing to release: the bytes stay with the caller.
        }
    }
}
