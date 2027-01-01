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

import java.util.function.Supplier;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.PcmFormat;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.audio.mixer.MixOutput;
import com.b3dgs.lionengine.audio.mixer.MixedBackend;
import com.b3dgs.lionengine.audio.mixer.SoftwareMixer;

/**
 * Desktop audio backend on Java Sound: mixes its voices in software into one {@code SourceDataLine}, on its own thread,
 * with the {@link SoftwareMixer} shared with the Android backend (ADR-0018, ADR-0027, ADR-0069, ADR-0070, ADR-0071,
 * ADR-0126, ADR-0213, REQ-AUDIO-002, REQ-AUDIO-012, REQ-AUDIO-014, REQ-AUDIO-016).
 *
 * <p>
 * Output: {@link #FORMAT}, 44,100 Hz stereo, 16-bit signed little-endian. The mixing thread mixes
 * {@link #BUFFER_FRAMES} frames at a time, as late as possible, and writes them to a line holding {@link
 * #LINE_BUFFERS} buffers, which blocks it at the pace of the device. A sound played now is mixed into the next buffer,
 * so its first frame reaches the device after at most the buffers of the line: 16 × 120 frames, 43.5 ms, plus the
 * latency of the device and its driver. Java Sound adds about 30 ms of its own on Windows, where the line holds 7
 * buffers, 19 ms: the median stays within the 50 ms desktop target (ADR-0027), measured by the platform tests. A line
 * that runs dry holds 2 buffers more from then on, 20 at most (ADR-0632).
 * </p>
 *
 * <p>
 * Voices: {@link #DEFAULT_MAX_VOICES} by default, twice the 16 short voices of {@code Audio}, so that the long sounds
 * and the playlists have their own voices (ADR-0070). Every voice is converted to the output as it
 * is mixed: mono is played on both channels, another sample rate is resampled by linear interpolation. The gain of a
 * voice is read once per buffer; a buffer loops in the mixer without gap; a stream is pulled from the mixing thread,
 * only while its voice plays and neither it nor the output is paused. While the output is paused the line keeps
 * playing silence. A fade ramps the gain of its voice once per buffer, over its duration rounded up to whole buffers
 * (at least one), and posts its completion once the buffer at its target is mixed (ADR-0071). A voice that ends posts
 * its end to the inbox from the mixing thread; the mixing allocates nothing and never touches simulation state.
 * </p>
 *
 * <p>
 * Threads: every method is called on the runtime thread. A control never waits for a sound to be read, but for {@link
 * #stop(int)} and {@link #pause(int)} of the voice being read at that instant, {@link #pauseOutput()} and {@link
 * #close()}: they wait for the end of that read, one buffer of one voice, so that once they return the streams
 * concerned are no longer read (ADR-0160). {@link #close()} also stops the mixing thread and releases the line.
 * </p>
 *
 * <p>
 * Device: {@link #openOrSilent(Inbox, Log)} gives a backend on every machine, with or without a sound device. A device
 * lost while playing, unplugged for example, does not end the mixing: the voices and the playlists go on, unheard, at
 * their normal pace (ADR-0464).
 * </p>
 *
 * @since 11.0.0
 */
public final class JavaSoundBackend extends MixedBackend
{
    /** Sample rate of the output, in Hz. */
    public static final int SAMPLE_RATE = 44_100;
    /** Format of the output: {@link #SAMPLE_RATE}, stereo, 16 bits. */
    public static final PcmFormat FORMAT = new PcmFormat(SAMPLE_RATE, PcmFormat.STEREO);
    /** Frames mixed at a time: 120, 2.7 ms; the gain of a voice is read once per buffer. */
    public static final int BUFFER_FRAMES = 120;
    /** Buffers held by the line at first: 16, 1,920 frames, 43.5 ms; 7 on Windows, 840 frames, 19 ms. */
    public static final int LINE_BUFFERS = 16;
    /** Default voice limit: 32, the 16 short voices of {@code Audio} and 16 voices for the long sounds. */
    public static final int DEFAULT_MAX_VOICES = 32;

    /** Buffers held by the line of Windows at first: what the line counts there comes after 30 ms of the system. */
    private static final int WINDOWS_BUFFERS = 7;
    /** Most buffers held by the line, once it ran dry several times. */
    private static final int MOST_BUFFERS = 20;
    /** Start of the name of every Windows system. */
    private static final String WINDOWS = "Windows";
    /** Name of the mixing thread. */
    private static final String THREAD_NAME = "lionengine-audio-javasound";
    /** Line logged when the backend is silent, before the reason. */
    private static final String NO_DEVICE = "No sound device: the game runs without sound";

    /**
     * Opens the default line with {@link #DEFAULT_MAX_VOICES} voices, or gives a {@link SilentAudioBackend} when no
     * line is available, so that a game runs the same code on a machine without sound device (ADR-0464). Such a
     * machine is usual, a build server or a remote session: the log gets one line with the reason, and no stack trace
     * (ADR-0542).
     *
     * @param inbox The inbox of the loop, receiving the ends of the voices (never {@code null}).
     * @param log The log, receiving a warning of one line with the reason when the backend is silent (never
     *            {@code null}).
     * @return The backend, open, to close as any other.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static AudioBackend openOrSilent(Inbox inbox, Log log)
    {
        return openOrSilent(log, () -> new JavaSoundBackend(inbox));
    }

    /**
     * Opens a backend, or gives a silent one when its line cannot be open, told to the log in one line.
     *
     * @param log The log (never {@code null}).
     * @param opener Opens the backend; an {@link IllegalStateException} tells that no line is available.
     * @return The backend, open.
     * @throws IllegalArgumentException If the log is {@code null}, or the opener refuses its arguments.
     */
    static AudioBackend openOrSilent(Log log, Supplier<AudioBackend> opener)
    {
        if (log == null)
        {
            throw new IllegalArgumentException("Log must not be null");
        }
        AudioBackend backend;
        try
        {
            backend = opener.get();
        }
        catch (final IllegalStateException exception)
        {
            log.log(LogLevel.WARNING, NO_DEVICE + " (" + exception.getMessage() + ")");
            backend = new SilentAudioBackend();
        }
        return backend;
    }

    /**
     * Returns the buffers held by the line at first.
     *
     * @param system The name of the operating system.
     * @return The number of buffers.
     */
    static int getLineBuffers(String system)
    {
        return system.startsWith(WINDOWS) ? WINDOWS_BUFFERS : LINE_BUFFERS;
    }

    /**
     * Opens the line after checking the arguments, so that nothing is opened for invalid arguments.
     *
     * @param inbox The inbox.
     * @param maxVoices The voice limit.
     * @return The line output.
     * @throws IllegalArgumentException If the inbox is {@code null} or the voice limit is not positive.
     * @throws IllegalStateException If no line is available.
     */
    private static MixOutput openLine(Inbox inbox, int maxVoices)
    {
        if (inbox == null || maxVoices <= 0)
        {
            throw new IllegalArgumentException("Invalid Java Sound backend: " + maxVoices + " voices");
        }
        final int buffers = getLineBuffers(System.getProperty("os.name", ""));
        return LineOutput.open(FORMAT, BUFFER_FRAMES, BUFFER_FRAMES * buffers, BUFFER_FRAMES * MOST_BUFFERS);
    }

    /** The output. */
    private final MixOutput output;

    /**
     * Creates a backend with {@link #DEFAULT_MAX_VOICES} voices, opens the default line and starts the mixing thread.
     *
     * @param inbox The inbox of the loop, receiving the ends of the voices (never {@code null}).
     * @throws IllegalArgumentException If {@code inbox} is {@code null}.
     * @throws IllegalStateException If no Java Sound line is available for {@link #FORMAT}.
     */
    public JavaSoundBackend(Inbox inbox)
    {
        this(inbox, DEFAULT_MAX_VOICES);
    }

    /**
     * Creates a backend, opens the default line and starts the mixing thread.
     *
     * @param inbox The inbox of the loop, receiving the ends of the voices (never {@code null}).
     * @param maxVoices The voice limit (positive); keep it above the short-voice limit of {@code Audio}, so that the
     *            long sounds have voices.
     * @throws IllegalArgumentException If {@code inbox} is {@code null} or {@code maxVoices} is not positive.
     * @throws IllegalStateException If no Java Sound line is available for {@link #FORMAT}.
     */
    public JavaSoundBackend(Inbox inbox, int maxVoices)
    {
        this(inbox, maxVoices, openLine(inbox, maxVoices));
    }

    /**
     * Creates a backend on an output and starts the mixing thread.
     *
     * @param inbox The inbox.
     * @param maxVoices The voice limit.
     * @param output The output, owned by the backend from now on.
     */
    JavaSoundBackend(Inbox inbox, int maxVoices, MixOutput output)
    {
        super(new SoftwareMixer(inbox, maxVoices, SAMPLE_RATE, BUFFER_FRAMES), output, THREAD_NAME);

        this.output = output;
        start();
    }

    /**
     * Tells whether the mixing thread runs, for the tests.
     *
     * @return {@code true} until the close stopped it.
     */
    boolean isMixing()
    {
        return isThreadAlive();
    }

    /**
     * Returns the frames mixed so far, for the latency measurement.
     *
     * @return The output frame at which a voice played now starts.
     */
    long getMixedFrames()
    {
        return getMixer().getMixedFrames();
    }

    /**
     * Returns the frames played by the output, for the latency measurement.
     *
     * @return The frames the output played.
     */
    long getPlayedFrames()
    {
        return output.getPlayedFrames();
    }

    /**
     * Raises the priority of the mixing thread to the highest, since a buffer late is heard.
     */
    @Override
    protected void enterThread()
    {
        Thread.currentThread().setPriority(Thread.MAX_PRIORITY);
    }
}
