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

import com.b3dgs.lionengine.audio.mixer.MixOutput;

/**
 * Audio device of the {@link AndroidAudioBackend}: the output its mixing thread writes to, paused and played with the
 * output of the engine, and the audio focus of the application (ADR-0126).
 *
 * <p>
 * {@link AndroidTrack} implements it over an {@code AudioTrack} and the {@code AudioManager}; the JVM tests replace it,
 * so that the backend, its thread and its focus rules run without a device.
 * </p>
 *
 * <p>
 * Threads: {@link #write(byte[], int)} and {@link #raisePriority()} on the mixing thread; {@link #getPlayedFrames()}
 * from any thread; the other methods on the thread that calls the backend, the runtime thread, or on the main thread
 * for the focus changes; {@link #release()} once the mixing thread has ended.
 * </p>
 */
interface AndroidAudioDevice extends MixOutput
{
    /**
     * Returns the sample rate of the output.
     *
     * @return The sample rate, in Hz (positive).
     */
    int getSampleRate();

    /**
     * Raises the priority of the calling thread, the mixing thread, to the priority of audio threads; called once,
     * before the first buffer.
     */
    void raisePriority();

    /**
     * Plays the output again after {@link #pause()}: the writes go on.
     */
    void play();

    /**
     * Pauses the output: what was written stays queued, and the writes wait until {@link #play()} or
     * {@link #close()}.
     */
    void pause();

    /**
     * Requests the audio focus of the application, for as long as it is held.
     *
     * @param listener The listener of the later changes of the focus, called on the main thread.
     * @return {@code true} if the focus is granted, {@code false} if refused (during a call, for example).
     */
    boolean requestFocus(AndroidFocusListener listener);

    /**
     * Gives the audio focus up; the listener receives no more changes.
     */
    void abandonFocus();

    /**
     * Releases the device, once the mixing thread has ended.
     */
    void release();
}
