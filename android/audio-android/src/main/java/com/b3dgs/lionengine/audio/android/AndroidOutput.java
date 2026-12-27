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

import com.b3dgs.lionengine.audio.mixer.SoftwareMixer;

/**
 * Output state of the {@link AndroidAudioBackend}: the output pause of the engine combined with the audio focus of the
 * application (ADR-0069, ADR-0117, ADR-0126).
 *
 * <p>
 * The output plays while the engine has not paused it and the focus is held, or not needed yet: until the first voice
 * nothing is heard and no focus is requested, so that a silent game leaves the music of another application alone.
 * Otherwise the output is held: the mixer holds every voice (none ends, no stream is read, a voice played meanwhile
 * waits) and the device is paused, so that the device does not run while the game is in the background. The focus is
 * requested by the first voice, or by the resume of the output when it is paused then, and at each later resume when it
 * is not held, and given up at each pause of the output and at the close, also when it was refused or lost, since the
 * platform keeps a request until it is given up; a loss of the focus, for good or for a while (a call, another
 * application playing, a notification asking to duck), holds the output until the focus comes back, or until the next
 * resume of the output after a loss for good.
 * </p>
 *
 * <p>
 * Threads: the engine calls on the runtime thread, the focus changes on the main thread; every method holds the
 * monitor of this object, then the lock of the mixer.
 * </p>
 */
final class AndroidOutput implements AndroidFocusListener
{
    /** The mixer. */
    private final SoftwareMixer mixer;
    /** The device. */
    private final AndroidAudioDevice device;
    /** {@code true} while the engine pauses the output. */
    private boolean paused;
    /** {@code true} once a voice was played: the output needs the focus. */
    private boolean needed;
    /** {@code true} while the focus is held. */
    private boolean focused;
    /** {@code true} while a request is registered with the platform, granted or not, until it is given up. */
    private boolean requested;
    /** {@code true} while the output is held. */
    private boolean held;
    /** {@code true} once closed. */
    private boolean closed;

    /**
     * Creates the state: the output plays, without focus until {@link #play()}.
     *
     * @param mixer The mixer.
     * @param device The device.
     */
    AndroidOutput(SoftwareMixer mixer, AndroidAudioDevice device)
    {
        this.mixer = mixer;
        this.device = device;
    }

    /**
     * Prepares the output for a voice about to play: the first one requests the focus, holding the output if refused,
     * or leaves the request to the resume of a paused output; the next ones change nothing.
     */
    synchronized void play()
    {
        if (!closed && !needed)
        {
            needed = true;
            if (!paused)
            {
                focused = request();
                apply();
            }
        }
    }

    /**
     * Pauses the output for the engine and gives the focus up.
     */
    synchronized void pause()
    {
        if (!closed)
        {
            paused = true;
            abandon();
            apply();
        }
    }

    /**
     * Resumes the output for the engine, requesting the focus if needed and not held.
     */
    synchronized void resume()
    {
        if (!closed)
        {
            paused = false;
            if (needed && !focused)
            {
                focused = request();
            }
            apply();
        }
    }

    /**
     * Gives the focus up for good; the later calls do nothing.
     */
    synchronized void close()
    {
        if (!closed)
        {
            abandon();
            closed = true;
        }
    }

    /**
     * Tells whether the focus is held, for the tests.
     *
     * @return {@code true} while held.
     */
    synchronized boolean isFocused()
    {
        return focused;
    }

    /**
     * Tells whether the output is held, for the tests.
     *
     * @return {@code true} while the engine pauses it or the focus is needed and not held.
     */
    synchronized boolean isHeld()
    {
        return held;
    }

    /**
     * Follows a change of the focus, unless the engine pauses the output or the state is closed: the focus was given
     * up then, and a late change is ignored.
     *
     * @param gained {@code true} when the focus is gained.
     */
    @Override
    public synchronized void onFocusChanged(boolean gained)
    {
        if (!closed && !paused)
        {
            focused = gained;
            apply();
        }
    }

    /**
     * Requests the focus; the request stays registered with the platform until it is given up, even when refused or
     * lost.
     *
     * @return {@code true} if granted.
     */
    private boolean request()
    {
        requested = true;
        return device.requestFocus(this);
    }

    /**
     * Gives the focus up when a request is registered, held or not, so that the platform keeps no request of a paused
     * or closed output and gives it no focus back in the background.
     */
    private void abandon()
    {
        focused = false;
        if (requested)
        {
            requested = false;
            device.abandonFocus();
        }
    }

    /**
     * Holds or plays the output as the pause and the focus ask, when it changes.
     */
    private void apply()
    {
        final boolean hold = paused || needed && !focused;
        if (hold != held)
        {
            held = hold;
            if (hold)
            {
                mixer.pauseOutput();
                device.pause();
            }
            else
            {
                device.play();
                mixer.resumeOutput();
            }
        }
    }
}
