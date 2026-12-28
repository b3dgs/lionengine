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
package com.b3dgs.lionengine.audio.javasound;

import java.util.concurrent.TimeUnit;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.mixer.MixOutput;

/**
 * Output on a Java Sound {@link SourceDataLine} (ADR-0070): 16-bit signed little-endian PCM, opened and started at its
 * creation with a line buffer of a given number of frames.
 *
 * <p>
 * A line whose device is lost accepts fewer bytes than asked, at once and without failing. The output then waits for
 * the duration of the frames refused, so that the mixing thread keeps the pace of the sound: the voices and the
 * playlists go on, unheard, at their normal speed (ADR-0464).
 * </p>
 */
final class LineOutput implements MixOutput
{
    /** Bytes per sample. */
    private static final int SAMPLE_BYTES = Short.BYTES;
    /** Nanoseconds of a second. */
    private static final long SECOND_NANOS = 1_000_000_000L;

    /**
     * Creates the Java Sound format of a PCM format.
     *
     * @param format The PCM format.
     * @return The 16-bit signed little-endian format.
     */
    static AudioFormat toAudioFormat(PcmFormat format)
    {
        return new AudioFormat((float) format.sampleRate(), Short.SIZE, format.channels(), true, false);
    }

    /**
     * Tells whether a mixer supports a line for a format.
     *
     * @param format The PCM format.
     * @return {@code true} if a line can be asked for it; it may still be busy when opened.
     */
    static boolean isAvailable(PcmFormat format)
    {
        return AudioSystem.isLineSupported(new DataLine.Info(SourceDataLine.class, toAudioFormat(format)));
    }

    /**
     * Opens and starts a line.
     *
     * @param format The PCM format of the line.
     * @param frames The size of the line buffer, in frames.
     * @return The output, started.
     * @throws IllegalStateException If no line is available for the format: its message ends with the reason Java
     *             Sound gives.
     */
    static LineOutput open(PcmFormat format, int frames)
    {
        final AudioFormat audio = toAudioFormat(format);
        try
        {
            final SourceDataLine line = AudioSystem.getSourceDataLine(audio);
            line.open(audio, frames * format.channels() * SAMPLE_BYTES);
            line.start();
            return new LineOutput(line, format);
        }
        catch (final LineUnavailableException | IllegalArgumentException | SecurityException exception)
        {
            throw new IllegalStateException("No Java Sound output line for " + format + ": " + exception.getMessage(),
                                            exception);
        }
    }

    /** The line, open and started. */
    private final SourceDataLine line;
    /** The bytes the line plays in a second. */
    private final long secondBytes;

    /**
     * Creates the output.
     *
     * @param line The line, open and started.
     * @param format The PCM format of the line.
     */
    LineOutput(SourceDataLine line, PcmFormat format)
    {
        this.line = line;
        secondBytes = (long) format.sampleRate() * format.channels() * SAMPLE_BYTES;
    }

    /**
     * Waits for the duration of the bytes the line refused.
     *
     * @param bytes The bytes refused (positive).
     * @return {@code true} once waited, {@code false} if the thread is interrupted, its interruption kept.
     */
    private boolean await(int bytes)
    {
        boolean waited;
        try
        {
            // Rounded up, so that a lost device is never faster than the sound.
            TimeUnit.NANOSECONDS.sleep(bytes * SECOND_NANOS / secondBytes + 1L);
            waited = true;
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
            waited = false;
        }
        return waited;
    }

    /**
     * Writes a mixed buffer to the line, blocking until the line accepted it, or for the duration of the part it
     * refused while it is open.
     *
     * @param data The samples.
     * @param length The number of bytes.
     * @return {@code true}: once the output is closed, the mixer is closed too and ends the loop; {@code false} only if
     *         the mixing thread is interrupted while it waits.
     */
    @Override
    public boolean write(byte[] data, int length)
    {
        final int missing = length - line.write(data, 0, length);
        return missing <= 0 || !line.isOpen() || await(missing);
    }

    @Override
    public long getPlayedFrames()
    {
        return line.getLongFramePosition();
    }

    @Override
    public void close()
    {
        line.stop();
        line.flush();
        line.close();
    }
}
