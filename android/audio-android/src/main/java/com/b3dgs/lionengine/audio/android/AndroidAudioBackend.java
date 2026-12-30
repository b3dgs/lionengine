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
package com.b3dgs.lionengine.audio.android;

import java.util.function.Supplier;

import android.content.Context;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.audio.mixer.MixedBackend;
import com.b3dgs.lionengine.audio.mixer.SoftwareMixer;

/**
 * Android audio backend: mixes its voices in software into one streaming {@code AudioTrack}, on its own thread, with
 * the {@link SoftwareMixer} shared with the desktop backend (ADR-0018, ADR-0027, ADR-0069, ADR-0070, ADR-0071,
 * ADR-0126, REQ-AUDIO-001, REQ-AUDIO-002, REQ-AUDIO-003, REQ-AUDIO-012).
 *
 * <p>
 * Output: 16-bit PCM stereo at the output rate of the device ({@link #getSampleRate()}, 48,000 Hz on most devices),
 * with the usage of games, played on the media stream: the media volume applies, and an activity calling
 * {@code setVolumeControlStream(AudioManager.STREAM_MUSIC)} keeps the volume keys on it. The mixing thread, at the
 * priority of audio threads, mixes {@link #BUFFER_FRAMES} frames at a time and writes them to a track holding at least
 * {@link #TRACK_BUFFERS} buffers, which blocks it at the pace of the device. The track asks for the low latency output
 * (ADR-0623); a device that refuses it may need a larger minimum, and a track that ran dry holds one buffer more. A
 * sound played now is mixed into the next buffer, so its first frame reaches the platform mixer after at most the
 * buffers queued in the track and the one being mixed: 4 × 512 frames, 42.7 ms at 48,000 Hz with the smallest track,
 * within the 100 ms best-effort target of Android (ADR-0027), plus the latency of the device, measured on a device
 * outside CI.
 * </p>
 *
 * <p>
 * Voices: {@link #DEFAULT_MAX_VOICES} by default, as on the desktop: the 16 short voices of {@code Audio} and 16
 * voices for the long sounds (ADR-0070). Every voice is converted to the output as it is mixed: mono is played on both
 * channels, another sample rate is resampled by linear interpolation. The gain of a voice is read once per buffer; a
 * buffer loops in the mixer without gap; a stream is pulled from the mixing thread, only while its voice plays and
 * neither it nor the output is paused. A fade ramps the gain of its voice once per buffer, over its duration rounded
 * up to whole buffers (at least one), and posts its completion once the buffer at its target is mixed (ADR-0071). A
 * voice that ends posts its end to the inbox from the mixing thread; the mixing allocates nothing and never touches
 * simulation state.
 * </p>
 *
 * <p>
 * Device: {@link #openOrSilent(Context, Inbox, Log)} gives a backend on every device, even when no audio track can be
 * created (ADR-0464).
 * </p>
 *
 * <p>
 * Audio focus: the backend requests the audio focus of the application ({@code AUDIOFOCUS_GAIN}) when the first voice,
 * a sound or a stream, is played, not before, so that a game that plays no sound leaves the music of another
 * application alone; then at each {@link #resumeOutput()} when it does not hold it. A first voice played while the
 * output is paused leaves the request to the resume. It gives the focus up at each {@link #pauseOutput()} and at the
 * close, also after a refusal or a loss. While the output is paused or the focus is refused or lost, the output is
 * held: every voice is kept as during an output pause and the track is paused, so that the device sleeps while the game
 * is in the background. A loss for a while (a call, a notification) lasts until the focus comes back; after a loss for
 * good (another application playing) the output stays held until the next {@link #resumeOutput()}. The game pauses the
 * output when it goes to the background with {@code Audio.setMasterPaused} (ADR-0117), from its activity: {@code true}
 * in {@code onPause()} after {@code super.onPause()}, {@code false} in {@code onResume()} before
 * {@code super.onResume()}, while the platform has parked the loop (ADR-0146).
 * </p>
 *
 * <p>
 * Threads: the constructors and every method of the backend SPI on the runtime thread, or on the main thread before the
 * start of the loop; {@link #getSampleRate()}, {@link #getMixedFrames()} and {@link #getPlayedFrames()} from any
 * thread. A control never waits for a sound to be read, but for {@link #stop(int)} and {@link #pause(int)} of the voice
 * being read at that instant, {@link #pauseOutput()} and {@link #close()}: they wait for the end of that read, one
 * buffer of one voice, so that once they return the streams concerned are no longer read (ADR-0160). The focus changes
 * arrive on the main thread. {@link #close()} also stops the mixing thread, releases the track and gives the focus up.
 * </p>
 *
 * @since 11.0.0
 */
public final class AndroidAudioBackend extends MixedBackend
{
    /** Frames mixed at a time: 512, 10.7 ms at 48,000 Hz; the gain of a voice is read once per buffer. */
    public static final int BUFFER_FRAMES = 512;
    /** Buffers the track holds at least: 3, 1,536 frames, 32 ms at 48,000 Hz; more if the device needs more. */
    public static final int TRACK_BUFFERS = 3;
    /** Default voice limit: 32, the 16 short voices of {@code Audio} and 16 voices for the long sounds. */
    public static final int DEFAULT_MAX_VOICES = 32;

    /** Name of the mixing thread. */
    private static final String THREAD_NAME = "lionengine-audio-android";
    /** Line logged when the backend is silent, before the reason. */
    private static final String NO_TRACK = "No audio track: the game runs without sound";

    /**
     * Opens the track with {@link #DEFAULT_MAX_VOICES} voices, or gives a {@link SilentAudioBackend} when no audio
     * track can be created, so that a game runs the same code without sound (ADR-0464): the log gets one line with the
     * reason, and no stack trace (ADR-0542).
     *
     * @param context The context of the application or of the activity, for the audio manager (never {@code null}).
     * @param inbox The inbox of the loop, receiving the ends of the voices and of the fades (never {@code null}).
     * @param log The log, receiving a warning of one line with the reason when the backend is silent (never
     *            {@code null}).
     * @return The backend, open, to close as any other.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static AudioBackend openOrSilent(Context context, Inbox inbox, Log log)
    {
        return openOrSilent(log, () -> new AndroidAudioBackend(context, inbox));
    }

    /**
     * Opens a backend, or gives a silent one when its track cannot be created, told to the log in one line.
     *
     * @param log The log (never {@code null}).
     * @param opener Opens the backend; an {@link IllegalStateException} tells that no track can be created.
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
            log.log(LogLevel.WARNING, NO_TRACK + " (" + exception.getMessage() + ")");
            backend = new SilentAudioBackend();
        }
        return backend;
    }

    /**
     * Opens the device after checking the arguments, so that nothing is opened for invalid arguments.
     *
     * @param context The context.
     * @param inbox The inbox.
     * @param maxVoices The voice limit.
     * @return The device, playing.
     * @throws IllegalArgumentException If the context or the inbox is {@code null} or the voice limit is not positive.
     * @throws IllegalStateException If no track can be created.
     */
    private static AndroidAudioDevice openDevice(Context context, Inbox inbox, int maxVoices)
    {
        if (context == null || inbox == null || maxVoices <= 0)
        {
            throw new IllegalArgumentException("Invalid Android audio backend: " + maxVoices + " voices");
        }
        return AndroidTrack.open(context, BUFFER_FRAMES * TRACK_BUFFERS, BUFFER_FRAMES);
    }

    /** The device. */
    private final AndroidAudioDevice device;
    /** The output pause combined with the focus. */
    private final AndroidOutput output;

    /**
     * Creates a backend with {@link #DEFAULT_MAX_VOICES} voices, opens the track and starts the mixing thread; the
     * audio focus is requested by the first voice.
     *
     * @param context The context of the application or of the activity, for the audio manager (never {@code null}).
     * @param inbox The inbox of the loop, receiving the ends of the voices and of the fades (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If no audio track can be created, so that a game may go on without sound.
     */
    public AndroidAudioBackend(Context context, Inbox inbox)
    {
        this(context, inbox, DEFAULT_MAX_VOICES);
    }

    /**
     * Creates a backend, opens the track and starts the mixing thread; the audio focus is requested by the first voice.
     *
     * @param context The context of the application or of the activity, for the audio manager (never {@code null}).
     * @param inbox The inbox of the loop, receiving the ends of the voices and of the fades (never {@code null}).
     * @param maxVoices The voice limit (positive); keep it above the short-voice limit of {@code Audio}, so that the
     *            long sounds have voices.
     * @throws IllegalArgumentException If an argument is {@code null} or {@code maxVoices} is not positive.
     * @throws IllegalStateException If no audio track can be created, so that a game may go on without sound.
     */
    public AndroidAudioBackend(Context context, Inbox inbox, int maxVoices)
    {
        this(inbox, maxVoices, openDevice(context, inbox, maxVoices));
    }

    /**
     * Creates a backend on a device and starts the mixing thread; the audio focus is requested by the first voice.
     *
     * @param inbox The inbox.
     * @param maxVoices The voice limit.
     * @param device The device, playing, owned by the backend from now on.
     */
    AndroidAudioBackend(Inbox inbox, int maxVoices, AndroidAudioDevice device)
    {
        super(new SoftwareMixer(inbox, maxVoices, device.getSampleRate(), BUFFER_FRAMES), device, THREAD_NAME);

        this.device = device;
        output = new AndroidOutput(getMixer(), device);
        start();
    }

    /**
     * Returns the sample rate of the output: the output rate of the device, every sound being resampled to it.
     *
     * @return The sample rate, in Hz.
     */
    public int getSampleRate()
    {
        return device.getSampleRate();
    }

    /**
     * Returns the frames mixed so far, silent buffers included: a voice played now starts at this output frame.
     *
     * @return The frames mixed since the creation, at {@link #getSampleRate()}.
     */
    public long getMixedFrames()
    {
        return getMixer().getMixedFrames();
    }

    /**
     * Returns the frames the track reports played so far: the playback head position of the track, which stays while
     * the output is held; the difference with {@link #getMixedFrames()} is what waits in the track.
     *
     * @return The frames played since the creation, at {@link #getSampleRate()}; after the close, the last count.
     */
    public long getPlayedFrames()
    {
        return device.getPlayedFrames();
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
     * Tells whether the output is held, for the tests.
     *
     * @return {@code true} while the output is paused, or once a voice was played while the focus is not held.
     */
    boolean isHeld()
    {
        return output.isHeld();
    }

    /**
     * Tells whether the focus is held, for the tests.
     *
     * @return {@code true} while held.
     */
    boolean isFocused()
    {
        return output.isFocused();
    }

    /**
     * Pauses the output: every voice is held, the track is paused and the audio focus given up; pausing twice has no
     * effect.
     */
    @Override
    public void pauseOutput()
    {
        output.pause();
    }

    /**
     * Resumes the output: the audio focus is requested if a voice was played and it is not held, and the voices play on
     * once it is held.
     */
    @Override
    public void resumeOutput()
    {
        output.resume();
    }

    /**
     * Stops every voice, gives the audio focus up, stops the mixing thread and releases the track; idempotent.
     */
    @Override
    public void close()
    {
        output.close();
        super.close();
    }

    /**
     * Raises the mixing thread to the priority of audio threads.
     */
    @Override
    protected void enterThread()
    {
        device.raisePriority();
    }

    /**
     * Requests the audio focus for the first voice.
     */
    @Override
    protected void prepareVoice()
    {
        output.play();
    }

    /**
     * Releases the track, which the mixing thread no longer writes to.
     */
    @Override
    protected void releaseOutput()
    {
        device.release();
    }
}
