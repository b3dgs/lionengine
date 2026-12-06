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

import com.b3dgs.lionengine.Inbox;

/**
 * Fake input device: posts presses and releases of engine codes, axis values, pointer positions, focus loss and
 * hot-plug to an inbox, as an adapter does from its platform thread, and applies them to the attached
 * {@link InputState} at delivery (REQ-IN-001, REQ-IN-003, REQ-IN-004, REQ-IN-005, ADR-0040, ADR-0045, ADR-0096,
 * ADR-0097, ADR-0098, ADR-0099).
 *
 * <p>
 * Published in the {@code input-api} test JAR. Built on {@link DeviceEvents}, so it follows the device contract: posting
 * allocates nothing, at most {@link #CAPACITY} posts may wait for one delivery, a press of a pressed code (key repeat)
 * is not posted. Posts come from one thread at a time (the test thread, or one producer thread).
 * </p>
 *
 * <p>
 * Rumble (REQ-IN-007, ADR-0202): created without motor, the device cannot rumble, as a keyboard; after
 * {@link #setMotors(boolean)} it can while connected, and records the last rumble asked by the game
 * ({@link #getRumbleLow()}, {@link #getRumbleHigh()}, {@link #getRumbleSeconds()}, {@link #getRumbleCount()}), which a
 * focus loss, a detachment, a disconnection and {@link #stopRumble()} stop. The recorded rumble never ends by itself:
 * a game test reads what was asked, not the time it lasts.
 * </p>
 *
 * @since 11.0.0
 */
public final class FakeDevice implements InputDevice
{
    /** Number of events that may wait for one delivery. */
    public static final int CAPACITY = 256;

    /** Conversion of a device without one: positions already in logical-frame pixels, always inside. */
    private static final PointerConversion IDENTITY = new PointerConversion()
    {
        @Override
        public boolean contains(double deviceX, double deviceY)
        {
            return true;
        }

        @Override
        public double toLogicalX(double deviceX)
        {
            return deviceX;
        }

        @Override
        public double toLogicalY(double deviceY)
        {
            return deviceY;
        }
    };

    /** Events of the device. */
    private final DeviceEvents events;
    /** Whether the device has motors. */
    private boolean motors;
    /** Intensity of the heavy motor, {@code 0} when stopped. */
    private double low;
    /** Intensity of the light motor, {@code 0} when stopped. */
    private double high;
    /** Duration of the rumble asked last, {@code 0} when stopped. */
    private double seconds;
    /** Number of rumbles started. */
    private int count;

    /**
     * Creates a device attached to a state.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param target The state the events are applied to (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public FakeDevice(Inbox inbox, InputState target)
    {
        events = new DeviceEvents(inbox, CAPACITY);
        events.attach(target);
    }

    /**
     * Creates a device attached to a state, with its index and its initial connection, such as a gamepad slot.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param target The state the events are applied to (never {@code null}).
     * @param index The device index, in {@code [0, }{@link InputState#DEVICES}{@code )}.
     * @param connected {@code true} if the device starts connected.
     * @throws IllegalArgumentException If an argument is {@code null} or the index is out of range.
     */
    public FakeDevice(Inbox inbox, InputState target, int index, boolean connected)
    {
        events = new DeviceEvents(inbox, CAPACITY, IDENTITY, index, connected);
        events.attach(target);
    }

    /**
     * Creates a device attached to a state, whose pointer positions are in device pixels converted at delivery.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param target The state the events are applied to (never {@code null}).
     * @param conversion The conversion of the pointer positions (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public FakeDevice(Inbox inbox, InputState target, PointerConversion conversion)
    {
        events = new DeviceEvents(inbox, CAPACITY, conversion);
        events.attach(target);
    }

    /**
     * Posts the press of a code.
     *
     * @param code The input code.
     * @throws IllegalStateException If the event is dropped.
     */
    public void press(int code)
    {
        check(events.press(code));
    }

    /**
     * Posts the release of a code.
     *
     * @param code The input code.
     * @throws IllegalStateException If the event is dropped.
     */
    public void release(int code)
    {
        check(events.release(code));
    }

    /**
     * Posts the press then the release of a code, as a short tap.
     *
     * @param code The input code.
     * @throws IllegalStateException If an event is dropped.
     */
    public void tap(int code)
    {
        press(code);
        release(code);
    }

    /**
     * Posts the raw value of an axis.
     *
     * @param axis The axis code.
     * @param value The raw value.
     * @throws IllegalStateException If the event is dropped.
     */
    public void axis(int axis, double value)
    {
        check(events.axis(axis, value));
    }

    /**
     * Posts the position of a pointer: in logical-frame pixels, or in device pixels with a conversion.
     *
     * @param pointer The pointer index.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @throws IllegalStateException If the event is dropped.
     */
    public void move(int pointer, double x, double y)
    {
        check(events.move(pointer, x, y));
    }

    /**
     * Posts the exit of a pointer from the surface.
     *
     * @param pointer The pointer index.
     * @throws IllegalStateException If the event is dropped.
     */
    public void exit(int pointer)
    {
        check(events.exit(pointer));
    }

    /**
     * Posts the loss of the input focus: everything held is released at the next step.
     *
     * @throws IllegalStateException If the event is dropped.
     */
    public void focusLost()
    {
        check(events.releaseAll());
        stopRumble();
    }

    /**
     * Posts the connection of the device.
     *
     * @throws IllegalStateException If the event is dropped.
     */
    public void connect()
    {
        check(events.connect());
    }

    /**
     * Posts the disconnection of the device.
     *
     * @throws IllegalStateException If the event is dropped.
     */
    public void disconnect()
    {
        check(events.disconnect());
        stopRumble();
    }

    /**
     * Gives the device motors, or takes them away, as a gamepad with or without rumble. Taking them stops the rumble.
     *
     * @param motors {@code true} if the device can rumble while connected.
     */
    public void setMotors(boolean motors)
    {
        this.motors = motors;
        if (!motors)
        {
            stopRumble();
        }
    }

    /**
     * Returns the intensity of the heavy low-frequency motor.
     *
     * @return The intensity of the rumble running, {@code 0} when stopped.
     */
    public double getRumbleLow()
    {
        return low;
    }

    /**
     * Returns the intensity of the light high-frequency motor.
     *
     * @return The intensity of the rumble running, {@code 0} when stopped.
     */
    public double getRumbleHigh()
    {
        return high;
    }

    /**
     * Returns the duration of the rumble running.
     *
     * @return The seconds asked, {@code 0} when stopped.
     */
    public double getRumbleSeconds()
    {
        return seconds;
    }

    /**
     * Returns the number of rumbles started since the creation, a stop excluded.
     *
     * @return The number of rumbles started.
     */
    public int getRumbleCount()
    {
        return count;
    }

    /**
     * Throws when an event was dropped.
     *
     * @param accepted The result of the post.
     * @throws IllegalStateException If the event was dropped.
     */
    private static void check(boolean accepted)
    {
        if (!accepted)
        {
            throw new IllegalStateException("Inbox full");
        }
    }

    @Override
    public void attach(InputState state)
    {
        events.attach(state);
    }

    @Override
    public void detach()
    {
        events.detach();
        stopRumble();
    }

    @Override
    public boolean isAttached()
    {
        return events.isAttached();
    }

    @Override
    public boolean isAttachedTo(InputState state)
    {
        return events.isAttachedTo(state);
    }

    @Override
    public int getIndex()
    {
        return events.getIndex();
    }

    @Override
    public boolean isConnected()
    {
        return events.isConnected();
    }

    @Override
    public boolean canRumble()
    {
        return motors && events.isConnected();
    }

    @Override
    public void rumble(double low, double high, double seconds)
    {
        InputDevice.super.rumble(low, high, seconds);
        if (canRumble())
        {
            if (low > 0.0 || high > 0.0)
            {
                this.low = low;
                this.high = high;
                this.seconds = seconds;
                count++;
            }
            else
            {
                stopRumble();
            }
        }
    }

    @Override
    public void stopRumble()
    {
        low = 0.0;
        high = 0.0;
        seconds = 0.0;
    }
}
