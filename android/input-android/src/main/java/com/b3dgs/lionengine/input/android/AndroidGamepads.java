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
package com.b3dgs.lionengine.input.android;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReferenceArray;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;

/**
 * Gamepad slots: one engine device per slot, each kept by a plugged gamepad for as long as it stays connected
 * (REQ-IN-002, REQ-IN-004, REQ-IN-005, ADR-0098, ADR-0099, ADR-0122, ADR-0465, ADR-0472).
 *
 * <p>
 * There are {@link #SLOTS} slots, one per device index after the built-in device: slot {@code s} is the device of
 * index {@code s + 1}, created detached and disconnected, so that a game attaches the slots it waits on before any
 * gamepad is plugged. A gamepad, named by its Android device id, takes the lowest free slot when it connects (when
 * the system reports it, or at its first button or axis if that comes first) and posts its connection; it keeps the
 * slot until it disconnects, which posts the disconnection (releasing what it held) and frees the slot. A gamepad that
 * connects while every slot is taken is ignored. Buttons are pressed and released by their engine code, axes take
 * their raw values (the dead zone is the state's), and the hat posts the D-pad: a hat value below {@code -0.5} presses
 * the left or up button, above {@code 0.5} the right or down button, the other released. The hat posts only when its
 * direction changes: a gamepad whose D-pad sends keys keeps its hat at rest, and moving a stick, which gives the hat
 * too, does not release the direction held as a key (ADR-0465).
 * </p>
 *
 * <p>
 * Triggers (ADR-0472): a gamepad with an axis for its triggers gives their values, its trigger keys are not read; one
 * without, as the {@link TriggerSource} tells when it takes its slot, gives {@code 1} while a trigger key is down and
 * {@code 0} otherwise, so that the same binding plays on both.
 * </p>
 *
 * <p>
 * Rumble (REQ-IN-007, ADR-0202): a gamepad that takes a slot brings its motors, asked of the {@link MotorSource} when
 * it connects; the device of the slot can rumble while it is connected and has motors. A request of the runtime thread
 * drives the motors at once; it is ignored without the input focus. A focus loss stops every rumble, a disconnection
 * the rumble of its gamepad, a detachment the rumble of its slot.
 * </p>
 *
 * <p>
 * Called from the main thread, the platform thread of the devices; plain Java, allocation-free; the rumble methods from
 * the runtime thread.
 * </p>
 */
final class AndroidGamepads
{
    /** Number of slots: every device index after the built-in device ({@link InputState#DEVICES} minus one). */
    static final int SLOTS = InputState.DEVICES - 1;

    /** No slot. */
    private static final int FREE = -1;
    /** Hat value beyond which a direction of the D-pad is pressed. */
    private static final double HAT = 0.5;
    /** Milliseconds per second. */
    private static final double MILLIS = 1000.0;

    /** Events of each slot. */
    private final DeviceEvents[] events = new DeviceEvents[SLOTS];
    /** Device of each slot, given to the game. */
    private final InputDevice[] devices = new InputDevice[SLOTS];
    /** Android device id of each slot, {@link #FREE} when free. */
    private final int[] ids = new int[SLOTS];
    /** Horizontal direction last posted by the hat of each slot: {@code -1} left, {@code 0} none, {@code 1} right. */
    private final int[] hatX = new int[SLOTS];
    /** Vertical direction last posted by the hat of each slot: {@code -1} up, {@code 0} none, {@code 1} down. */
    private final int[] hatY = new int[SLOTS];
    /** Whether the gamepad of each slot sends its triggers as keys only. */
    private final boolean[] triggerKeys = new boolean[SLOTS];
    /** Motors of the gamepad of each slot, {@link Motors#NONE} when free. */
    private final AtomicReferenceArray<Motors> motors = new AtomicReferenceArray<>(SLOTS);
    /** Source of the motors. */
    private final MotorSource source;
    /** Source of the kind of the triggers. */
    private final TriggerSource triggers;
    /** Whether the window has the input focus. */
    private final AtomicBoolean focused = new AtomicBoolean(true);

    /**
     * Creates the slots, disconnected and detached, of gamepads without motors and with axes for their triggers.
     *
     * @param inbox The inbox of the loop.
     */
    AndroidGamepads(Inbox inbox)
    {
        this(inbox, MotorSource.NONE, id -> true);
    }

    /**
     * Creates the slots, disconnected and detached, with the motors and the triggers of sources.
     *
     * @param inbox The inbox of the loop.
     * @param source The source of the motors of the gamepads.
     * @param triggers The source of the kind of their triggers.
     */
    AndroidGamepads(Inbox inbox, MotorSource source, TriggerSource triggers)
    {
        this.source = source;
        this.triggers = triggers;
        Arrays.fill(ids, FREE);
        for (int slot = 0; slot < SLOTS; slot++)
        {
            events[slot] = new DeviceEvents(inbox, slot + 1, false);
            devices[slot] = new AndroidGamepad(events[slot], motors, slot, focused);
            motors.set(slot, Motors.NONE);
        }
    }

    /**
     * Returns the device of a slot.
     *
     * @param slot The slot, in {@code [0, }{@link #SLOTS}{@code )}.
     * @return The device, of index {@code slot + 1}.
     * @throws IllegalArgumentException If the slot is out of range.
     */
    InputDevice getDevice(int slot)
    {
        if (slot < 0 || slot >= SLOTS)
        {
            throw new IllegalArgumentException("Gamepad slot out of [0, " + SLOTS + "): " + slot);
        }
        return devices[slot];
    }

    /**
     * Connects a gamepad: it takes the lowest free slot, which posts its connection. Nothing when it already has a
     * slot or every slot is taken.
     *
     * @param id The Android device id.
     * @return The slot of the gamepad, {@code -1} if it has none.
     */
    int connect(int id)
    {
        int slot = slotOf(id);
        if (slot == FREE)
        {
            slot = slotOf(FREE);
            if (slot != FREE)
            {
                ids[slot] = id;
                restHat(slot);
                triggerKeys[slot] = !triggers.hasAxes(id);
                motors.set(slot, source.getGamepad(id));
                events[slot].connect();
            }
        }
        return slot;
    }

    /**
     * Disconnects a gamepad: posts its disconnection, which releases what it held, and frees its slot. Nothing for a
     * gamepad without slot.
     *
     * @param id The Android device id.
     */
    void disconnect(int id)
    {
        final int slot = slotOf(id);
        if (slot != FREE)
        {
            motors.getAndSet(slot, Motors.NONE).stop();
            events[slot].disconnect();
            ids[slot] = FREE;
        }
    }

    /**
     * Tells whether a gamepad has a slot.
     *
     * @param id The Android device id.
     * @return {@code true} if it has one.
     */
    boolean isConnected(int id)
    {
        return slotOf(id) != FREE;
    }

    /**
     * Presses or releases a button of a gamepad, connecting it first.
     *
     * @param id The Android device id.
     * @param code The engine code of the button.
     * @param down {@code true} for a press, {@code false} for a release.
     */
    void button(int id, int code, boolean down)
    {
        final int slot = connect(id);
        if (slot != FREE)
        {
            if (down)
            {
                events[slot].press(code);
            }
            else
            {
                events[slot].release(code);
            }
        }
    }

    /**
     * Sets the raw value of an axis of a gamepad, connecting it first.
     *
     * @param id The Android device id.
     * @param axis The engine axis code.
     * @param value The raw value.
     */
    void axis(int id, int axis, double value)
    {
        final int slot = connect(id);
        if (slot != FREE)
        {
            events[slot].axis(axis, value);
        }
    }

    /**
     * Sets the raw value a joystick event gives a trigger, connecting its gamepad first. Nothing for a gamepad that
     * sends its triggers as keys: its events always give {@code 0}, which would release the key.
     *
     * @param id The Android device id.
     * @param axis The engine code of the trigger.
     * @param value The raw value.
     */
    void trigger(int id, int axis, double value)
    {
        final int slot = connect(id);
        if (slot != FREE && !triggerKeys[slot])
        {
            events[slot].axis(axis, value);
        }
    }

    /**
     * Sets a trigger of a gamepad that sends its triggers as keys only, connecting it first: {@code 1} while the key is
     * down. Nothing for a gamepad with an axis for its triggers, not even its connection.
     *
     * @param id The Android device id.
     * @param axis The engine code of the trigger.
     * @param down {@code true} for a press, {@code false} for a release.
     * @return {@code true} if the key is read, {@code false} to pass it on.
     */
    boolean triggerKey(int id, int axis, boolean down)
    {
        final int known = slotOf(id);
        final boolean keysOnly = known == FREE ? !triggers.hasAxes(id) : triggerKeys[known];
        final int slot = keysOnly ? connect(id) : FREE;
        final boolean read = slot != FREE;
        if (read)
        {
            events[slot].axis(axis, down ? 1.0 : 0.0);
        }
        return read;
    }

    /**
     * Posts again what the slots could not post because too many events waited, such as the disconnection of a gamepad
     * unplugged. Called at every event of the window, a key or a touch included, so that a slot does not wait for the
     * next gamepad (ADR-0472).
     */
    void recover()
    {
        for (int slot = 0; slot < SLOTS; slot++)
        {
            // Nothing is posted when nothing was dropped: the slot is already told as it is.
            if (ids[slot] == FREE)
            {
                events[slot].disconnect();
            }
            else
            {
                events[slot].connect();
            }
        }
    }

    /**
     * Sets the hat of a gamepad, connecting it first: posts the D-pad buttons it presses and releases, nothing while
     * its direction stays the same.
     *
     * @param id The Android device id.
     * @param x The horizontal hat value, {@code -1} left, {@code 1} right.
     * @param y The vertical hat value, {@code -1} up, {@code 1} down.
     */
    void hat(int id, double x, double y)
    {
        final int slot = connect(id);
        if (slot != FREE)
        {
            hatX[slot] = direction(slot, x, hatX[slot], GamepadButton.DPAD_LEFT, GamepadButton.DPAD_RIGHT);
            hatY[slot] = direction(slot, y, hatY[slot], GamepadButton.DPAD_UP, GamepadButton.DPAD_DOWN);
        }
    }

    /**
     * Sets whether the window has the input focus: without it, the rumble requests are ignored. Main thread.
     *
     * @param focused {@code true} if the window has the input focus.
     */
    void setFocused(boolean focused)
    {
        this.focused.set(focused);
    }

    /**
     * Tells whether the window has the input focus. Any thread.
     *
     * @return {@code true} if the window has the input focus, as last told.
     */
    boolean isFocused()
    {
        return focused.get();
    }

    /**
     * Starts a rumble on motors, or stops it when both intensities are {@code 0}.
     *
     * @param motors The motors.
     * @param low The intensity of the heavy motor, in {@code [0, 1]}.
     * @param high The intensity of the light motor, in {@code [0, 1]}.
     * @param seconds The duration, in seconds, above {@code 0}.
     */
    static void start(Motors motors, double low, double high, double seconds)
    {
        if (motors.isAvailable())
        {
            if (low > 0.0 || high > 0.0)
            {
                motors.start(low, high, Math.max(1L, Math.round(seconds * MILLIS)));
            }
            else
            {
                motors.stop();
            }
        }
    }

    /**
     * Releases what every connected gamepad holds and stops its rumble, on focus loss.
     */
    void releaseAll()
    {
        for (int slot = 0; slot < SLOTS; slot++)
        {
            if (ids[slot] != FREE)
            {
                events[slot].releaseAll();
                restHat(slot);
                motors.get(slot).stop();
            }
        }
    }

    /**
     * Returns the number of events the slots dropped.
     *
     * @return The dropped events of every slot.
     */
    long getDroppedCount()
    {
        long dropped = 0L;
        for (int slot = 0; slot < SLOTS; slot++)
        {
            dropped += events[slot].getDroppedCount();
        }
        return dropped;
    }

    /**
     * Returns the slot of a gamepad.
     *
     * @param id The Android device id, or {@link #FREE} for the lowest free slot.
     * @return The slot, {@link #FREE} if none.
     */
    private int slotOf(int id)
    {
        int found = FREE;
        for (int slot = 0; slot < SLOTS && found == FREE; slot++)
        {
            if (ids[slot] == id)
            {
                found = slot;
            }
        }
        return found;
    }

    /**
     * Forgets the directions the hat of a slot posted: the hat is at rest.
     *
     * @param slot The slot.
     */
    private void restHat(int slot)
    {
        hatX[slot] = 0;
        hatY[slot] = 0;
    }

    /**
     * Posts one direction of the hat as two D-pad buttons, when it is not the direction posted last.
     *
     * @param slot The slot of the gamepad.
     * @param value The hat value of the direction.
     * @param last The direction posted last: {@code -1}, {@code 0} or {@code 1}.
     * @param negative The button of the negative side.
     * @param positive The button of the positive side.
     * @return The direction posted: {@code -1}, {@code 0} or {@code 1}, {@code 0} when its press was dropped, so that
     *         the next event of the hat posts it again.
     */
    private int direction(int slot, double value, int last, int negative, int positive)
    {
        final int side;
        if (value < -HAT)
        {
            side = -1;
        }
        else if (value > HAT)
        {
            side = 1;
        }
        else
        {
            side = 0;
        }
        boolean pressed = true;
        if (side != last)
        {
            if (last != 0)
            {
                events[slot].release(last < 0 ? negative : positive);
            }
            if (side != 0)
            {
                pressed = events[slot].press(side < 0 ? negative : positive);
            }
        }
        return pressed ? side : 0;
    }
}
