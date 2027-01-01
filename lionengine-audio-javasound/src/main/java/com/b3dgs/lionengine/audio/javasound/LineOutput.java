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
 * creation.
 *
 * <p>
 * A write returns once the line has room for the next buffer, which is then mixed as late as possible: a sound played
 * meanwhile does not wait behind a buffer already mixed. What the line holds is decided by a {@link LineFill}
 * (ADR-0632).
 * </p>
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
    /** Time between two looks at the room of the line, in nanoseconds. */
    private static final long LOOK_NANOS = 1_000_000L;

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
     * @param buffer The frames written at a time.
     * @param held The frames the line holds at first.
     * @param most The most frames the line holds.
     * @return The output, started.
     * @throws IllegalStateException If no line is available for the format: its message ends with the reason Java
     *             Sound gives.
     */
    static LineOutput open(PcmFormat format, int buffer, int held, int most)
    {
        final AudioFormat audio = toAudioFormat(format);
        try
        {
            final SourceDataLine line = AudioSystem.getSourceDataLine(audio);
            final int frameBytes = format.channels() * SAMPLE_BYTES;
            line.open(audio, most * frameBytes);
            line.start();
            return new LineOutput(line,
                                  format,
                                  new LineFill(buffer * frameBytes, held * frameBytes, line.getBufferSize()));
        }
        catch (final LineUnavailableException | IllegalArgumentException | SecurityException exception)
        {
            throw new IllegalStateException("No Java Sound output line for " + format + ": " + exception.getMessage(),
                                            exception);
        }
    }

    /**
     * Waits.
     *
     * @param nanos The duration, in nanoseconds (positive).
     * @return {@code true} once waited, {@code false} if the thread is interrupted, its interruption kept.
     */
    private static boolean await(long nanos)
    {
        boolean waited;
        try
        {
            TimeUnit.NANOSECONDS.sleep(nanos);
            waited = true;
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
            waited = false;
        }
        return waited;
    }

    /** The line, open and started. */
    private final SourceDataLine line;
    /** The bytes the line plays in a second. */
    private final long secondBytes;
    /** What the line holds. */
    private final LineFill fill;

    /**
     * Creates the output.
     *
     * @param line The line, open and started.
     * @param format The PCM format of the line.
     * @param fill What the line holds.
     */
    LineOutput(SourceDataLine line, PcmFormat format, LineFill fill)
    {
        this.line = line;
        this.fill = fill;
        secondBytes = (long) format.sampleRate() * format.channels() * SAMPLE_BYTES;
    }

    /**
     * Returns the bytes the line has not played yet.
     *
     * @return The bytes.
     */
    private int getQueued()
    {
        return line.getBufferSize() - line.available();
    }

    /**
     * Waits until the line has room for the next buffer, at most for the duration of what it holds: a device that
     * plays nothing is left to the next write.
     *
     * @return {@code true} once waited, {@code false} if the thread is interrupted, its interruption kept.
     */
    private boolean awaitRoom()
    {
        final long start = System.nanoTime();
        final long most = fill.getHeld() * SECOND_NANOS / secondBytes;
        boolean mixing = true;
        while (mixing && line.isOpen() && !fill.hasRoom(getQueued()) && System.nanoTime() - start < most)
        {
            mixing = await(LOOK_NANOS);
        }
        return mixing;
    }

    /**
     * Writes a mixed buffer to the line, blocking until the line accepted it and has room for the next one, or for the
     * duration of the part it refused while it is open.
     *
     * @param data The samples.
     * @param length The number of bytes.
     * @return {@code true}: once the output is closed, the mixer is closed too and ends the loop; {@code false} only if
     *         the mixing thread is interrupted while it waits.
     */
    @Override
    public boolean write(byte[] data, int length)
    {
        fill.checkDry(getQueued());
        final int missing = length - line.write(data, 0, length);
        final boolean mixing;
        if (missing <= 0)
        {
            mixing = awaitRoom();
        }
        else
        {
            // Rounded up, so that a lost device is never faster than the sound.
            mixing = !line.isOpen() || await(missing * SECOND_NANOS / secondBytes + 1L);
        }
        return mixing;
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
