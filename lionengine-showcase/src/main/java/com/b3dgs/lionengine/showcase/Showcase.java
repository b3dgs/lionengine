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
package com.b3dgs.lionengine.showcase;

import java.util.List;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.audio.AudioBackend;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * A game of the showcase, as its launcher sees it: the input state to attach the devices to, the inbox of the loop,
 * the audio backend, and its run (ADR-0104, ADR-0112).
 *
 * <p>
 * Use: attach the input devices to {@link #getInput()} and the audio backend with {@link #attach(AudioBackend)}, then
 * {@link #run()}. On the desktop the run returns when the window is closed or the player quits; on the headless
 * platform a test calls {@link #start()}, runs the frames, then {@link #close()}.
 * </p>
 *
 * @since 11.0.0
 */
public interface Showcase
{
    /**
     * Returns the action state the input devices are attached to.
     *
     * @return The input state of the keyboard and the mouse.
     */
    InputState getInput();

    /**
     * Returns the inbox of the loop, given to the input devices and the audio backend.
     *
     * @return The inbox.
     */
    Inbox getInbox();

    /**
     * Attaches the audio backend and loads the sounds, before the start.
     *
     * @param backend The audio backend, {@code null} to play silently.
     */
    void attach(AudioBackend backend);

    /**
     * Attaches the gamepad slots to the players, before the start: slot {@code n} plays for player {@code n}, with the
     * hot-plug of the slots (ADR-0138). Does nothing by default, for a game without gamepads.
     *
     * @param slots The gamepad slots, in order.
     */
    default void attachGamepads(List<InputDevice> slots)
    {
        // A game without gamepads leaves them unattached.
    }

    /**
     * Offers the standard CRT in the settings of the game, before the start (ADR-0138, ADR-0143): the renderer draws
     * it on the GPU or on the CPU. Does nothing by default, for a game without a CRT setting.
     */
    default void enableCrt()
    {
        // A game without a CRT setting offers none.
    }

    /**
     * Plays the game by touch, before the start (ADR-0145): the virtual buttons or the gestures of the game, beside its
     * pointer play. Does nothing by default, for a game whose pointer play needs nothing more.
     */
    default void enableTouch()
    {
        // A game played with the pointer alone, such as a paddle following the finger, adds nothing.
    }

    /**
     * Pauses or resumes the output of the sounds of the game, as the application goes to the background and comes
     * back (ADR-0117 decision 3, ADR-0145): a frontend calls it while the loop is paused, so that the audio system is
     * never used by two threads at once. Does nothing without an audio backend.
     *
     * @param paused {@code true} to pause the output, {@code false} to resume it.
     */
    void setAudioPaused(boolean paused);

    /**
     * Returns the time of the last frames of the loop, read on the runtime thread (REQ-PERF-002, ADR-0145).
     *
     * @return The frame times, once the game is created.
     */
    FrameTimes getFrameTimes();

    /**
     * Starts the platform with the loop.
     */
    void start();

    /**
     * Exits the active scene and releases the images and sounds; called once, after the loop has ended.
     */
    void close();

    /**
     * Runs the game until the window is closed or the player quits, then releases it.
     */
    default void run()
    {
        try
        {
            start();
        }
        finally
        {
            close();
        }
    }
}
