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
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.platform.FocusListener;
import com.b3dgs.lionengine.platform.Platform;

/**
 * The gamepads of the desktop, read with SDL3 through LWJGL, as a fixed number of device slots (REQ-IN-002,
 * REQ-IN-004, REQ-IN-005, REQ-IN-007, ADR-0035, ADR-0099, ADR-0121, ADR-0202).
 *
 * <p>
 * Created with the platform and the inbox of the loop, before the start, it starts a daemon thread named
 * {@value #THREAD_NAME} that initializes the gamepad subsystem of SDL alone (no window, so it works beside any
 * platform), waits for the SDL events and posts them to the slots; the constructor returns once SDL is initialized.
 * Each slot is an {@link InputDevice} with a constant device index, from {@code 1} to {@link #getSlotCount()}: index
 * {@code 0} stays the keyboard and mouse of the platform. A slot starts disconnected; a gamepad plugged in, or present
 * at the start, takes the lowest free slot and keeps it while it stays connected, which gives the attached state the
 * edge {@link InputState#wasConnected(int)}; unplugging it gives {@link InputState#wasDisconnected(int)} and releases
 * what it held. When every slot is taken, more gamepads wait, in the order they came, and take the slots freed.
 * </p>
 *
 * <p>
 * Mapping: the buttons by position, south, east, west and north giving {@link GamepadButton#A}, {@link
 * GamepadButton#B}, {@link GamepadButton#X} and {@link GamepadButton#Y}, then the shoulders, the stick clicks, the
 * D-pad, {@link GamepadButton#START} and {@link GamepadButton#BACK}; the sticks in {@code [-1, 1]}, Y down, and the
 * triggers in {@code [0, 1]} ({@link GamepadAxis}). The guide button, the paddles, the touchpad and the joysticks that
 * SDL does not know as gamepads (no mapping in its controller database) are dropped. Every press and release is posted,
 * so a tap between two steps is never lost; the events go through the {@link DeviceEvents} of each slot, so nothing is
 * allocated per event. Focus: the adapter is a {@link FocusListener} of the platform; when the application loses the
 * input focus, every slot releases what it holds, with released edges at the next step, and buttons and axes are
 * dropped until the focus comes back.
 * </p>
 *
 * <p>
 * Rumble (REQ-IN-007, ADR-0202): a slot whose gamepad has motors, as SDL tells when it opens the gamepad, can rumble
 * ({@link InputDevice#canRumble()}); the request of the runtime thread reaches SDL on the gamepad thread within
 * {@code 10} ms, the two intensities as SDL's heavy low-frequency and light high-frequency motors, and SDL stops the
 * rumble at the end of its duration. A focus loss stops every rumble and drops the requests until the focus comes back;
 * the detachment of a slot, the removal of its gamepad and {@link #close()} stop its rumble. Asking a rumble allocates
 * nothing.
 * </p>
 *
 * <p>
 * The JVM needs no option to load the natives of LWJGL on a Java 21 runtime. On a later one,
 * {@code -Djdk.util.jar.version=21} keeps the JNI bindings of LWJGL, which allocate nothing, and
 * {@code --enable-native-access=ALL-UNNAMED --sun-misc-unsafe-memory-access=allow} silence the JDK warnings
 * (ADR-0393). One adapter at a time per process: SDL has one event queue.
 * </p>
 *
 * <p>
 * Threads: the constructors on the application thread, before the platform starts; {@link #getSlot(int)},
 * {@link #getSlotCount()} and {@link #getDroppedCount()} from any thread; the methods of the slots as for any
 * {@link InputDevice}; {@link #close()} on the application thread once the loop stopped, or on the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class SdlGamepads implements AutoCloseable
{
    /** Default number of slots: four local players. */
    public static final int DEFAULT_SLOTS = 4;
    /** Largest number of slots: every device index but {@code 0}, the keyboard and mouse. */
    public static final int MAX_SLOTS = InputState.DEVICES - 1;
    /** Name of the gamepad thread. */
    public static final String THREAD_NAME = "lionengine-gamepad";

    /** Device index of the first slot. */
    private static final int FIRST_INDEX = 1;

    /** Slots. */
    private final GamepadSlots slots;
    /** Gamepad loop. */
    private final SdlLoop loop;
    /** Gamepad thread. */
    private final Thread thread;

    /**
     * Creates {@link #DEFAULT_SLOTS} gamepad slots, detached, and starts the gamepad thread.
     *
     * @param platform The platform, told the focus changes (never {@code null}).
     * @param inbox The inbox of the loop (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If SDL cannot initialize its gamepads: no natives for this system, SDL failed, or
     *             another adapter is open.
     */
    public SdlGamepads(Platform platform, Inbox inbox)
    {
        this(platform, inbox, DEFAULT_SLOTS);
    }

    /**
     * Creates gamepad slots, detached, and starts the gamepad thread.
     *
     * @param platform The platform, told the focus changes (never {@code null}).
     * @param inbox The inbox of the loop (never {@code null}).
     * @param slots The number of slots, in {@code [1, }{@link #MAX_SLOTS}{@code ]}: the slots have the device indices
     *            {@code 1} to {@code slots}.
     * @throws IllegalArgumentException If an argument is {@code null} or {@code slots} is out of range.
     * @throws IllegalStateException If SDL cannot initialize its gamepads: no natives for this system, SDL failed, or
     *             another adapter is open.
     */
    public SdlGamepads(Platform platform, Inbox inbox, int slots)
    {
        this(platform, inbox, slots, new LwjglSdl());
    }

    /**
     * Creates gamepad slots on given SDL calls, detached, and starts the gamepad thread.
     *
     * @param platform The platform, told the focus changes (never {@code null}).
     * @param inbox The inbox of the loop (never {@code null}).
     * @param slots The number of slots, in {@code [1, }{@link #MAX_SLOTS}{@code ]}.
     * @param backend The SDL calls.
     * @throws IllegalArgumentException If an argument is {@code null} or {@code slots} is out of range.
     * @throws IllegalStateException If SDL cannot initialize its gamepads.
     */
    SdlGamepads(Platform platform, Inbox inbox, int slots, SdlBackend backend)
    {
        if (platform == null || inbox == null)
        {
            throw new IllegalArgumentException("Platform and inbox must not be null");
        }
        if (slots < 1 || slots > MAX_SLOTS)
        {
            throw new IllegalArgumentException("Slots must be in [1, " + MAX_SLOTS + "]: " + slots);
        }
        this.slots = new GamepadSlots(backend, inbox, slots, FIRST_INDEX);
        loop = new SdlLoop(backend, this.slots);
        thread = new Thread(loop, THREAD_NAME);
        thread.setDaemon(true);
        thread.start();
        loop.awaitStart();
        platform.addFocusListener(loop);
    }

    /**
     * Returns a gamepad slot. Any thread.
     *
     * @param index The device index of the slot, in {@code [1, }{@link #getSlotCount()}{@code ]}.
     * @return The slot, an {@link InputDevice} with this index, disconnected until a gamepad takes it.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public InputDevice getSlot(int index)
    {
        if (index < FIRST_INDEX || index >= FIRST_INDEX + slots.getCount())
        {
            throw new IllegalArgumentException("No gamepad slot " + index + " in [1, " + slots.getCount() + "]");
        }
        return slots.get(index - FIRST_INDEX);
    }

    /**
     * Returns the number of slots. Any thread.
     *
     * @return The number of slots, in {@code [1, }{@link #MAX_SLOTS}{@code ]}.
     */
    public int getSlotCount()
    {
        return slots.getCount();
    }

    /**
     * Returns the number of presses, releases and axis values dropped because too many waited for one delivery. Any
     * thread.
     *
     * @return The number of dropped events since the creation, every slot together (zero or more).
     */
    public long getDroppedCount()
    {
        return slots.getDroppedCount();
    }

    /**
     * Stops the gamepad thread: every connected slot is disconnected, which releases what it held at its delivery,
     * the gamepads are closed and SDL quits. Waits for the end of the thread, which takes at most a few milliseconds;
     * an interrupted wait returns at once, with the interrupt flag set, and the thread ends by itself. Nothing happens
     * once closed. The focus listener stays registered on the platform and does nothing.
     */
    @Override
    public void close()
    {
        loop.stop();
        try
        {
            thread.join();
        }
        catch (final InterruptedException exception)
        {
            Thread.currentThread().interrupt();
        }
    }
}
