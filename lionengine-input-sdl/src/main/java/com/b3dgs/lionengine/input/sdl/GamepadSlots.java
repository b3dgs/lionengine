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
package com.b3dgs.lionengine.input.sdl;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.InputState;

/**
 * The gamepad slots of the adapter and what the SDL events do to them, on the gamepad thread (REQ-IN-002, REQ-IN-005,
 * ADR-0035, ADR-0099, ADR-0121).
 *
 * <p>
 * Each slot is one {@link DeviceEvents} with a constant device index, created disconnected. A gamepad added to the
 * system takes the lowest free slot, is opened and connects the slot, and keeps it while it stays connected; when every
 * slot is taken it waits, in the order it came, up to {@link InputState#DEVICES} gamepads, and takes the slot of the
 * next gamepad removed. A removed gamepad is closed and disconnects its slot, which releases what it held. A button or
 * axis of a gamepad in a slot is mapped by {@link SdlCodes} and posted to its slot; an unmapped one, or one of a
 * gamepad without a slot, is dropped. Focus loss releases what every slot holds; until the focus comes back, buttons
 * and axes are dropped, so a button held through it counts from its next press. Nothing is allocated per event. When
 * too many events wait for one delivery, what a slot misses is posted again by {@link #recover()}, called by the
 * gamepad thread between two events (ADR-0465).
 * </p>
 *
 * <p>
 * Rumble (REQ-IN-007, ADR-0202): each slot is given to the game as an {@link SdlSlot}, which tells whether its gamepad
 * has motors, read from SDL when the gamepad is opened. {@link #applyRumble()} gives SDL the request each slot waits
 * with; a request is dropped while the application does not have the input focus, and a focus loss stops the rumble of
 * every gamepad. Closing a gamepad stops its rumble.
 * </p>
 */
final class GamepadSlots
{
    /** Free slot, or no gamepad: SDL never gives the instance id {@code 0}. */
    private static final int FREE = 0;

    /** SDL calls. */
    private final SdlBackend backend;
    /** Events of each slot. */
    private final DeviceEvents[] slots;
    /** Device of each slot, given to the game. */
    private final SdlSlot[] devices;
    /** SDL instance id of the gamepad of each slot, {@link #FREE} if none. */
    private final int[] ids;
    /** Handle of the opened gamepad of each slot. */
    private final long[] handles;
    /** SDL instance ids of the waiting gamepads, oldest first. */
    private final int[] waiting = new int[InputState.DEVICES];
    /** Number of waiting gamepads. */
    private int waitingCount;
    /** Whether the application has the input focus. */
    private boolean focused = true;

    /**
     * Creates the slots, disconnected and detached.
     *
     * @param backend The SDL calls.
     * @param inbox The inbox of the loop.
     * @param count The number of slots, {@code 0} for an adapter without gamepads.
     * @param first The device index of the first slot; the others follow it.
     * @throws IllegalArgumentException If the inbox is {@code null} or an index is out of the device range.
     */
    GamepadSlots(SdlBackend backend, Inbox inbox, int count, int first)
    {
        this.backend = backend;
        slots = new DeviceEvents[count];
        devices = new SdlSlot[count];
        ids = new int[count];
        handles = new long[count];
        for (int i = 0; i < count; i++)
        {
            slots[i] = new DeviceEvents(inbox, first + i, false);
            devices[i] = new SdlSlot(slots[i]);
        }
    }

    /**
     * Returns the device of a slot.
     *
     * @param slot The slot, in {@code [0, }{@link #getCount()}{@code )}.
     * @return The device of the slot.
     */
    SdlSlot get(int slot)
    {
        return devices[slot];
    }

    /**
     * Returns the number of slots.
     *
     * @return The number of slots.
     */
    int getCount()
    {
        return slots.length;
    }

    /**
     * Returns the number of events dropped by every slot because too many waited for one delivery.
     *
     * @return The number of dropped events since the creation.
     */
    long getDroppedCount()
    {
        long dropped = 0L;
        for (int i = 0; i < slots.length; i++)
        {
            dropped += slots[i].getDroppedCount();
        }
        return dropped;
    }

    /**
     * Returns the SDL instance id of the gamepad of a slot.
     *
     * @param slot The slot.
     * @return The id, {@code 0} if the slot is free.
     */
    int getId(int slot)
    {
        return ids[slot];
    }

    /**
     * Returns the number of gamepads waiting for a slot.
     *
     * @return The number of waiting gamepads.
     */
    int getWaitingCount()
    {
        return waitingCount;
    }

    /**
     * Applies an SDL event.
     *
     * @param event The event.
     */
    void handle(SdlEvent event)
    {
        switch (event.getKind())
        {
            case SdlEvent.ADDED -> added(event.getId());
            case SdlEvent.REMOVED -> removed(event.getId());
            case SdlEvent.BUTTON -> button(event.getId(), event.getControl(), event.getValue() != 0);
            case SdlEvent.AXIS -> axis(event.getId(), event.getControl(), event.getValue());
            default ->
            {
                // Joystick, sensor, touchpad and other events: not used.
            }
        }
    }

    /**
     * Gives the lowest free slot to a gamepad added to the system, or makes it wait. A gamepad already known is
     * ignored.
     *
     * @param id The SDL instance id of the gamepad.
     */
    void added(int id)
    {
        if (id != FREE && find(id) < 0 && findWaiting(id) < 0)
        {
            final int slot = find(FREE);
            if (slot >= 0)
            {
                assign(slot, id);
            }
            else if (waitingCount < waiting.length)
            {
                waiting[waitingCount] = id;
                waitingCount++;
            }
        }
    }

    /**
     * Frees the slot of a gamepad removed from the system, given to the oldest waiting gamepad, or forgets a waiting
     * gamepad.
     *
     * @param id The SDL instance id of the gamepad.
     */
    void removed(int id)
    {
        final int slot = find(id);
        if (slot >= 0)
        {
            release(slot);
            while (ids[slot] == FREE && waitingCount > 0)
            {
                final int next = waiting[0];
                dequeue(0);
                assign(slot, next);
            }
        }
        else
        {
            final int index = findWaiting(id);
            if (index >= 0)
            {
                dequeue(index);
            }
        }
    }

    /**
     * Posts the press or release of a button of a gamepad.
     *
     * @param id The SDL instance id of the gamepad.
     * @param button The SDL button number.
     * @param down {@code true} for a press.
     */
    void button(int id, int button, boolean down)
    {
        final int slot = find(id);
        final int code = SdlCodes.getButton(button);
        if (isAccepted(slot, code))
        {
            if (down)
            {
                slots[slot].press(code);
            }
            else
            {
                slots[slot].release(code);
            }
        }
    }

    /**
     * Posts the value of an axis of a gamepad.
     *
     * @param id The SDL instance id of the gamepad.
     * @param axis The SDL axis number.
     * @param raw The raw SDL value.
     */
    void axis(int id, int axis, int raw)
    {
        final int slot = find(id);
        final int code = SdlCodes.getAxis(axis);
        if (isAccepted(slot, code))
        {
            slots[slot].axis(code, SdlCodes.scale(code, raw));
        }
    }

    /**
     * Releases what every connected slot holds, when the application loses the input focus, and drops the buttons and
     * axes until it gains it back.
     */
    void focusLost()
    {
        focused = false;
        for (int i = 0; i < slots.length; i++)
        {
            if (ids[i] != FREE)
            {
                slots[i].releaseAll();
                devices[i].takeRequest();
                if (devices[i].hasMotors())
                {
                    backend.rumble(handles[i], 0, 0, 0);
                }
            }
        }
    }

    /**
     * Gives SDL the rumble request each slot waits with, dropped without the input focus or without a gamepad.
     */
    void applyRumble()
    {
        for (int i = 0; i < slots.length; i++)
        {
            final long request = devices[i].takeRequest();
            if (request != SdlSlot.NONE && focused && ids[i] != FREE)
            {
                if (request == SdlSlot.STOP)
                {
                    backend.rumble(handles[i], 0, 0, 0);
                }
                else
                {
                    backend.rumble(handles[i],
                                   SdlSlot.getLow(request),
                                   SdlSlot.getHigh(request),
                                   SdlSlot.getMillis(request));
                }
            }
        }
    }

    /**
     * Posts again what the slots could not post because too many events waited, such as the disconnection of a gamepad
     * unplugged, without waiting for the next event of its gamepad (ADR-0465).
     */
    void recover()
    {
        for (int i = 0; i < slots.length; i++)
        {
            // Nothing is posted when nothing was dropped: the slot is already told as it is.
            if (ids[i] == FREE)
            {
                slots[i].disconnect();
            }
            else
            {
                slots[i].connect();
            }
        }
    }

    /**
     * Sets whether the application has the input focus: without it, buttons and axes are dropped.
     *
     * @param focused {@code true} if the application has the input focus.
     */
    void setFocused(boolean focused)
    {
        this.focused = focused;
    }

    /**
     * Closes every gamepad and disconnects its slot, and forgets the waiting ones, when the adapter closes.
     */
    void closeAll()
    {
        for (int i = 0; i < slots.length; i++)
        {
            if (ids[i] != FREE)
            {
                release(i);
            }
        }
        waitingCount = 0;
    }

    /**
     * Tells whether a button or axis is posted: the gamepad has a slot, the code exists and the application has the
     * focus.
     *
     * @param slot The slot of the gamepad, negative if none.
     * @param code The engine code, {@link SdlCodes#NONE} if none.
     * @return {@code true} if posted.
     */
    private boolean isAccepted(int slot, int code)
    {
        return focused && slot >= 0 && code != SdlCodes.NONE;
    }

    /**
     * Opens a gamepad and connects its slot; a gamepad that cannot be opened is ignored.
     *
     * @param slot The free slot.
     * @param id The SDL instance id of the gamepad.
     */
    private void assign(int slot, int id)
    {
        final long handle = backend.open(id);
        if (handle != 0L)
        {
            ids[slot] = id;
            handles[slot] = handle;
            devices[slot].setMotors(backend.canRumble(handle));
            slots[slot].connect();
        }
    }

    /**
     * Closes the gamepad of a slot and disconnects the slot.
     *
     * @param slot The slot.
     */
    private void release(int slot)
    {
        devices[slot].setMotors(false);
        backend.close(handles[slot]);
        ids[slot] = FREE;
        handles[slot] = 0L;
        slots[slot].disconnect();
    }

    /**
     * Removes a waiting gamepad, keeping the order of the others.
     *
     * @param index The index in the waiting list.
     */
    private void dequeue(int index)
    {
        System.arraycopy(waiting, index + 1, waiting, index, waitingCount - index - 1);
        waitingCount--;
    }

    /**
     * Finds the slot of a gamepad.
     *
     * @param id The SDL instance id, or {@link #FREE} for the lowest free slot.
     * @return The slot, {@code -1} if none.
     */
    private int find(int id)
    {
        for (int i = 0; i < ids.length; i++)
        {
            if (ids[i] == id)
            {
                return i;
            }
        }
        return -1;
    }

    /**
     * Finds a waiting gamepad.
     *
     * @param id The SDL instance id.
     * @return The index in the waiting list, {@code -1} if it does not wait.
     */
    private int findWaiting(int id)
    {
        for (int i = 0; i < waitingCount; i++)
        {
            if (waiting[i] == id)
            {
                return i;
            }
        }
        return -1;
    }
}
