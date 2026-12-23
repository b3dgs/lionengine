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
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.Scene;

/**
 * A game of the showcase, as its launcher sees it: the input state to attach the devices to, the inbox of the loop,
 * the audio backend, and its run (ADR-0104, ADR-0112).
 *
 * <p>
 * Use: {@link ShowcaseSetup} attaches what a launcher gives, the input devices to {@link #getInput()}, the saves and
 * the audio backend, then the launcher runs {@link #getFirstScene()}. On the headless platform a test attaches its
 * fakes, calls {@link #start()}, runs the frames, then {@link #close()}.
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
     * Attaches the audio backend and starts the music, before the start; the sounds pause while the application is in
     * the background and resume when it comes back (ADR-0147, ADR-0153).
     *
     * @param backend The audio backend, a {@link com.b3dgs.lionengine.audio.SilentAudioBackend} to play silently.
     */
    void attach(AudioBackend backend);

    /**
     * Keeps the settings of the game in a store, before the start (REQ-SAVE-006, ADR-0193): reads its settings file,
     * which gives the options, the keys, the display and the CRT of the last run, and saves it when the player leaves
     * a page of the menu after a change and when the application goes to the background. Call it before
     * {@link #attach(AudioBackend)}, which gives the sounds their volumes. Does nothing by default, for a game that
     * keeps nothing; without the call a game keeps its settings in memory for the session.
     *
     * @param store The store of the saves, read and written by the settings of the game alone.
     */
    default void keepSettings(SaveStore store)
    {
        // A game that keeps no settings leaves them in memory.
    }

    /**
     * Gives the game the built-in device of the platform, its keyboard, mouse or touch, already attached to the input
     * state, before the start, so that the game can rumble it: the vibrator of the phone on Android, nothing on the
     * desktop (REQ-IN-007, ADR-0202). Does nothing by default, for a game that does not rumble.
     *
     * @param device The built-in device.
     */
    default void attachBuiltIn(InputDevice device)
    {
        // A game that does not rumble leaves the device to its input state.
    }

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
     * Returns the time of the last frames of the loop, read on the runtime thread (REQ-PERF-002, ADR-0145).
     *
     * @return The frame times, once the game is created.
     */
    FrameTimes getFrameTimes();

    /**
     * Returns the first scene of the game, which its launcher starts with.
     *
     * @return The scene.
     */
    Scene getFirstScene();

    /**
     * Starts the platform with the loop and the first scene, for a test: a launcher starts them itself.
     */
    void start();

    /**
     * Exits the active scene, if the launcher did not, and releases the images and sounds; called once, after the loop
     * has ended.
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
