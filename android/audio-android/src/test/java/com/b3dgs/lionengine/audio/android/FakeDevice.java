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

import com.b3dgs.lionengine.audio.mixer.ManualOutput;

/**
 * Audio device of the JVM tests: the writes go to a {@link ManualOutput}, the clock of the mixing thread, and the
 * calls of the backend are recorded; the focus is granted or refused as set, and its changes are sent by the test
 * (ADR-0126). Thread-safe.
 */
final class FakeDevice implements AndroidAudioDevice
{
    /** The output, the clock of the mixing thread. */
    private final ManualOutput output;
    /** The sample rate, in Hz. */
    private final int rate;
    /** {@code true} when a focus request is granted. */
    private boolean grant = true;
    /** The listener of the last focus request, {@code null} before. */
    private AndroidFocusListener listener;
    /** The focus requests. */
    private int requests;
    /** The focus abandons. */
    private int abandons;
    /** The calls of {@link #play()}. */
    private int plays;
    /** The calls of {@link #pause()}. */
    private int pauses;
    /** {@code true} while paused. */
    private boolean paused;
    /** The thread whose priority was raised, {@code null} before. */
    private Thread raised;
    /** The raises. */
    private int raises;
    /** {@code true} once released. */
    private boolean released;
    /** {@code true} if the raised thread was alive at the release. */
    private boolean aliveAtRelease;

    /**
     * Creates the device.
     *
     * @param rate The sample rate, in Hz.
     * @param bufferFrames The frames of a buffer of the backend.
     */
    FakeDevice(int rate, int bufferFrames)
    {
        this.rate = rate;
        output = new ManualOutput(bufferFrames);
    }

    /**
     * Returns the output.
     *
     * @return The manual output.
     */
    ManualOutput getOutput()
    {
        return output;
    }

    /**
     * Grants or refuses the next focus requests.
     *
     * @param granted {@code true} to grant.
     */
    synchronized void setGrant(boolean granted)
    {
        grant = granted;
    }

    /**
     * Sends a change of the focus to the listener of the last request, as the main thread does.
     *
     * @param gained {@code true} when gained.
     */
    void changeFocus(boolean gained)
    {
        final AndroidFocusListener current;
        synchronized (this)
        {
            current = listener;
        }
        current.onFocusChanged(gained);
    }

    /**
     * Returns the focus requests.
     *
     * @return The requests.
     */
    synchronized int getRequests()
    {
        return requests;
    }

    /**
     * Returns the focus abandons.
     *
     * @return The abandons.
     */
    synchronized int getAbandons()
    {
        return abandons;
    }

    /**
     * Returns the calls of {@link #play()}.
     *
     * @return The plays.
     */
    synchronized int getPlays()
    {
        return plays;
    }

    /**
     * Returns the calls of {@link #pause()}.
     *
     * @return The pauses.
     */
    synchronized int getPauses()
    {
        return pauses;
    }

    /**
     * Tells whether the device is paused.
     *
     * @return {@code true} while paused.
     */
    synchronized boolean isPaused()
    {
        return paused;
    }

    /**
     * Returns the thread whose priority was raised.
     *
     * @return The thread, {@code null} before.
     */
    synchronized Thread getRaised()
    {
        return raised;
    }

    /**
     * Returns the raises of the priority.
     *
     * @return The raises.
     */
    synchronized int getRaises()
    {
        return raises;
    }

    /**
     * Tells whether the device was released.
     *
     * @return {@code true} once released.
     */
    synchronized boolean isReleased()
    {
        return released;
    }

    /**
     * Tells whether the mixing thread was alive at the release.
     *
     * @return {@code true} if released before the thread ended.
     */
    synchronized boolean isAliveAtRelease()
    {
        return aliveAtRelease;
    }

    @Override
    public int getSampleRate()
    {
        return rate;
    }

    @Override
    public synchronized void raisePriority()
    {
        raised = Thread.currentThread();
        raises++;
    }

    @Override
    public boolean write(byte[] data, int length)
    {
        return output.write(data, length);
    }

    @Override
    public long getPlayedFrames()
    {
        return output.getPlayedFrames();
    }

    @Override
    public synchronized void play()
    {
        plays++;
        paused = false;
    }

    @Override
    public synchronized void pause()
    {
        pauses++;
        paused = true;
    }

    @Override
    public synchronized boolean requestFocus(AndroidFocusListener focusListener)
    {
        requests++;
        listener = focusListener;
        return grant;
    }

    @Override
    public synchronized void abandonFocus()
    {
        abandons++;
    }

    @Override
    public void close()
    {
        output.close();
    }

    @Override
    public synchronized void release()
    {
        released = true;
        aliveAtRelease = raised != null && raised.isAlive();
    }
}
