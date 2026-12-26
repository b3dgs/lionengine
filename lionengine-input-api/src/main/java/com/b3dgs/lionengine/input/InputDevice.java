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
package com.b3dgs.lionengine.input;

/**
 * An input device as the game wires it: a source of presses and releases of engine codes that reach the {@link
 * InputState} it is attached to, or each of those that share it (REQ-IN-002, REQ-IN-003, REQ-IN-005, REQ-IN-016,
 * ADR-0035, ADR-0040, ADR-0097, ADR-0099, ADR-0472, ADR-0519).
 *
 * <p>
 * An adapter ({@code input-awt}, {@code input-android}), usually an {@link AdapterDevice}, maps its platform events to
 * engine codes on the platform thread and posts them to the loop's inbox; their delivery, on the runtime thread,
 * applies them to the attached state. A device created detached drops its events until {@link #attach(InputState)}. A
 * press of a code the device already holds (key repeat) is not posted. The abstract suite {@code InputDeviceContract}
 * of the {@code input-api} test JAR checks every implementation.
 * </p>
 *
 * <p>
 * Shared device: {@link #attach(InputState)} gives the device to one state, {@link #share(InputState)} adds a state to
 * those it feeds, so that two players play on one keyboard, each with bindings of its own keys. Every state gets every
 * event and keeps its own account of what the device holds: {@link #detach(InputState)} releases it in that state
 * alone, and the others see nothing.
 * </p>
 *
 * <p>
 * Focus loss and hot-plug: when the application loses the input focus, the adapter releases everything the device
 * holds, which gives released edges at the next step. A device has an index, in {@code [0, }{@link InputState#DEVICES}
 * {@code )}, chosen by its adapter and kept for its whole life, so a gamepad keeps its index while it is connected. Its
 * connection and disconnection are posted like its presses: their delivery changes {@link #isConnected()} and gives
 * the attached state the edges {@link InputState#wasConnected(int)} and {@link InputState#wasDisconnected(int)} at the
 * next step; a disconnection first releases what the device holds. A built-in device, such as the keyboard and mouse of
 * a desktop, is always connected.
 * </p>
 *
 * <p>
 * Rumble (REQ-IN-007, ADR-0202): a device with motors, a gamepad or the vibrator of a phone, rumbles when the game asks
 * it to, with a heavy low-frequency motor and a light high-frequency one, each from {@code 0} to {@code 1}, for a
 * duration in seconds. A device that has no motor, such as a keyboard and mouse, keeps the default methods: it tells
 * that it cannot rumble and ignores the requests, so a game rumbles the devices of its players with the same code on
 * every platform. The rumble stops at its end, at a new request, on focus loss, at the disconnection, at the
 * detachment from its last state and when the adapter closes.
 * </p>
 *
 * <p>
 * Character of a key (ADR-0472): a key code names a position on a US layout, so a key menu asks the keyboard what the
 * key prints for its player with {@link #getKeyCharacter(int)}, and shows the name of the code where the device does
 * not know.
 * </p>
 *
 * <p>
 * Threads: {@link #getKeyCharacter(int)}, {@link #attach(InputState)}, {@link #share(InputState)}, {@link #detach()},
 * {@link #detach(InputState)} and {@link #isAttached()} on the runtime thread, or on the application thread before the
 * loop starts; {@link #canRumble()}, {@link #rumble(double, double, double)} and {@link #stopRumble()} on the runtime
 * thread; the platform events on the platform thread.
 * </p>
 *
 * @since 11.0.0
 */
public interface InputDevice
{
    /** Longest rumble, in seconds: a longer effect is made of several requests. */
    double MAX_RUMBLE_SECONDS = 10.0;

    /**
     * Routes the events delivered from now on to a state alone. When the device is attached to other states, it is
     * detached from them first ({@link #detach(InputState)}); attaching it to its only state does nothing.
     *
     * <p>
     * Codes held on the platform at the attachment are not pressed in the new state: they count from their next
     * press.
     * </p>
     *
     * @param state The state the events are applied to (never {@code null}).
     * @throws IllegalArgumentException If {@code state} is {@code null}.
     */
    void attach(InputState state);

    /**
     * Routes the events delivered from now on to a state too, those already attached kept: the device is shared. Does
     * nothing when this state is attached; attaches a detached device as {@link #attach(InputState)}.
     *
     * <p>
     * Codes held on the platform at this moment are not pressed in the new state: they count there from their next
     * press.
     * </p>
     *
     * @param state The state the events are applied to as well (never {@code null}).
     * @throws IllegalArgumentException If {@code state} is {@code null}.
     */
    void share(InputState state);

    /**
     * Releases in every attached state the codes this device pressed in it and has not released, which gives their
     * released edges at the next step, then drops the events delivered until the next {@link #attach(InputState)} or
     * {@link #share(InputState)}. Does nothing when the device is not attached.
     */
    void detach();

    /**
     * Detaches the device from one state, as {@link #detach()}, the others that share it seeing nothing; when it was
     * the only one, the device is detached. Does nothing when this state is not attached.
     *
     * @param state The state to leave ({@code null} does nothing).
     */
    void detach(InputState state);

    /**
     * Tells whether the device is attached to a state.
     *
     * @return {@code true} if attached, {@code false} if its events are dropped.
     */
    boolean isAttached();

    /**
     * Tells whether the device is attached to a given state, alone or shared.
     *
     * @param state The state to compare with ({@code null} gives {@code false}).
     * @return {@code true} if the events of the device are routed to this state.
     */
    boolean isAttachedTo(InputState state);

    /**
     * Returns the index of the device, chosen by its adapter and constant for the life of the device.
     *
     * <p>
     * Any thread.
     * </p>
     *
     * @return The index, in {@code [0, }{@link InputState#DEVICES}{@code )}.
     */
    int getIndex();

    /**
     * Tells whether the device is connected, as of the last delivered connection or disconnection.
     *
     * @return {@code true} if connected; a built-in device is always connected.
     */
    boolean isConnected();

    /**
     * Returns the character a key types under the keyboard layout of the player, without modifier, to print it in a key
     * menu: {@code Z} for {@link Key#W} on a French keyboard where codes are positions. A menu falls back on the name
     * of the code ({@link InputCodes#getShortName(int)}).
     *
     * <p>
     * The default implementation, for a device that is no keyboard or whose system does not tell it, returns
     * {@code null}. The layout may change while the game runs, and a call may allocate: ask again when the menu writes
     * its labels, not at each frame.
     * </p>
     *
     * @param code The input code of a key, such as {@link Key#W}.
     * @return The character, a letter in upper case, or {@code null} if the code is no key, the key types no character,
     *         as the arrows, belongs to the numeric keypad, where the character would hide which key it is, or if the
     *         device does not know.
     * @throws IllegalArgumentException If the code is not defined.
     */
    default String getKeyCharacter(int code)
    {
        InputCodes.checkCode(code);
        return null;
    }

    /**
     * Tells whether the device can rumble now: it has at least one motor the adapter can drive, and it is connected.
     *
     * <p>
     * The default implementation, for a device without motor, returns {@code false}.
     * </p>
     *
     * @return {@code true} if {@link #rumble(double, double, double)} moves a motor, {@code false} if it is ignored.
     */
    default boolean canRumble()
    {
        return false;
    }

    /**
     * Starts a rumble, which replaces the one running, if any: the heavy low-frequency motor and the light
     * high-frequency one turn at the given intensities for the given duration, then stop. A device with one motor
     * turns it at the larger intensity of the two. Both intensities at {@code 0} stop the rumble. Ignored when the
     * device cannot rumble ({@link #canRumble()}) or the application does not have the input focus.
     *
     * <p>
     * The default implementation, for a device without motor, checks the arguments and does nothing; an implementation
     * calls it first to check them.
     * </p>
     *
     * @param low The intensity of the heavy low-frequency motor, in {@code [0, 1]}.
     * @param high The intensity of the light high-frequency motor, in {@code [0, 1]}.
     * @param seconds The duration, in {@code (0, }{@link #MAX_RUMBLE_SECONDS}{@code ]}.
     * @throws IllegalArgumentException If an intensity is outside {@code [0, 1]}, or the duration outside
     *             {@code (0, }{@link #MAX_RUMBLE_SECONDS}{@code ]} (NaN included).
     */
    default void rumble(double low, double high, double seconds)
    {
        RumbleChecks.check(low, high, seconds);
    }

    /**
     * Stops the rumble running, if any. Does nothing when the device does not rumble.
     *
     * <p>
     * The default implementation, for a device without motor, does nothing.
     * </p>
     *
     */
    default void stopRumble()
    {
        // No motor.
    }
}
