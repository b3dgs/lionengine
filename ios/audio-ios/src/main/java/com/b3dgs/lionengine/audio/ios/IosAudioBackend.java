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
package com.b3dgs.lionengine.audio.ios;

import org.robovm.apple.avfoundation.AVAudioSession;
import org.robovm.apple.avfoundation.AVAudioSessionInterruptionType;
import org.robovm.apple.foundation.NSNotificationCenter;
import org.robovm.apple.foundation.NSObject;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.audio.SilentAudioBackend;
import com.b3dgs.lionengine.audio.mixer.MixedBackend;
import com.b3dgs.lionengine.audio.mixer.SoftwareMixer;

/**
 * Audio backend of iOS: the shared software mixer over an audio queue of the system (REQ-AUDIO-001 to REQ-AUDIO-003,
 * REQ-PLATFORM-008, ADR-0543).
 *
 * <p>
 * The audio session keeps the category of the system for an application that asks for none: the ring switch silences
 * the game, and its sound stops that of the other applications. A call or an alarm holds the sound until it ends. The
 * game, or the wiring of {@code composition}, pauses the output in the background. Threads: created, used and closed on
 * the main thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class IosAudioBackend extends MixedBackend
{
    /** Number of frames of a buffer. */
    public static final int BUFFER_FRAMES = 512;
    /** Number of buffers of the queue. */
    public static final int BUFFERS = 3;
    /** Default number of voices. */
    public static final int DEFAULT_MAX_VOICES = 32;
    /** Name of the mixing thread. */
    private static final String THREAD_NAME = "lionengine-audio-ios";
    /** Message logged when the game plays without sound. */
    private static final String NO_QUEUE = "No audio queue: the game runs without sound";

    /**
     * Opens the backend, or gives a silent one when the system has no output.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param log The log, told why the game is silent (never {@code null}).
     * @return The backend, which the caller closes.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static AudioBackend openOrSilent(Inbox inbox, Log log)
    {
        Checks.notNull(inbox, "Inbox");
        Checks.notNull(log, "Log");
        AudioBackend backend;
        try
        {
            backend = new IosAudioBackend(inbox);
        }
        catch (final IllegalStateException exception)
        {
            log.log(LogLevel.WARNING, NO_QUEUE + " (" + exception.getMessage() + ")");
            backend = new SilentAudioBackend();
        }
        return backend;
    }

    /** Output. */
    private final IosAudioDevice device;
    /** Hold of the output. */
    private final IosOutput output;
    /** Observer of the interruptions, {@code null} without one. */
    private final NSObject observer;

    /**
     * Opens the output of the system with {@link #DEFAULT_MAX_VOICES} voices.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @throws IllegalStateException If the system has no output.
     */
    public IosAudioBackend(Inbox inbox)
    {
        this(inbox, IosQueue.open(BUFFERS, BUFFER_FRAMES));
    }

    /**
     * Creates the backend of a queue.
     *
     * @param inbox The inbox of the loop.
     * @param queue The queue, playing.
     */
    private IosAudioBackend(Inbox inbox, IosQueue queue)
    {
        super(new SoftwareMixer(inbox, DEFAULT_MAX_VOICES, queue.getSampleRate(), BUFFER_FRAMES), queue, THREAD_NAME);
        device = queue;
        output = new IosOutput(getMixer(), queue);
        observer = AVAudioSession.Notifications.observeInterruption(notification ->
            output.setInterrupted(notification.getType() == AVAudioSessionInterruptionType.Began));
        start();
    }

    /**
     * Returns the number of frames the system played.
     *
     * @return The frames played since the creation.
     */
    public long getPlayedFrames()
    {
        return device.getPlayedFrames();
    }

    @Override
    public void pauseOutput()
    {
        output.setPaused(true);
    }

    @Override
    public void resumeOutput()
    {
        output.setPaused(false);
    }

    @Override
    public void close()
    {
        NSNotificationCenter.getDefaultCenter().removeObserver(observer);
        super.close();
    }

    @Override
    protected void enterThread()
    {
        Thread.currentThread().setPriority(Thread.MAX_PRIORITY);
    }

    @Override
    protected void releaseOutput()
    {
        device.release();
    }
}
