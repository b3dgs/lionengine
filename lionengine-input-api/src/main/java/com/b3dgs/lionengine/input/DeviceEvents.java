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

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxEvent;

/**
 * The raw events of one input device on their way to an {@link InputState}: what an adapter calls from its platform
 * thread, and the {@link InputDevice} it gives the game (REQ-IN-002, REQ-IN-003, REQ-IN-004, REQ-IN-005, REQ-IN-008,
 * REQ-IN-009, ADR-0035, ADR-0040, ADR-0046, ADR-0097, ADR-0098, ADR-0099, ADR-0205, ADR-0351).
 *
 * <p>
 * {@link #press(int)}, {@link #release(int)}, {@link #wheel(double)}, {@link #type(int)}, {@link #axis(int, double)},
 * {@link #move(int, double, double)} and {@link #exit(int)} post an inbox event taken from a ring of {@code capacity}
 * preallocated events, so posting allocates nothing, and the events of one device keep their order. The moves of a
 * pointer are merged: while the move event of a pointer waits for its delivery, a new position of that pointer
 * replaces the waiting one instead of taking another event, so a fast mouse cannot fill the ring during a slow frame;
 * the state of a step is the same, since a step sees the last position only. A move that follows an exit of its
 * pointer, or a connection change, is never merged into an event posted before it. Each event is freed at its
 * delivery, on the runtime thread, where it applies the press, release, axis value or pointer position to the
 * attached state. When the next event of the ring still waits for its delivery, or the inbox rejects it, the event is
 * dropped and counted ({@link #getDroppedCount()}). A press of a code already pressed (key repeat), a release of a
 * code not pressed and an axis value equal to the last one posted are not posted.
 * </p>
 *
 * <p>
 * Focus loss and hot-plug: {@link #releaseAll()}, posted by the adapter when the application loses the input focus,
 * releases at its delivery every code the device holds in the attached state and sets its axes to {@code 0}, which
 * gives released edges at the next step; pointer positions are kept. {@link #connect()} and {@link #disconnect()} post
 * the connection and disconnection of the device; a disconnection also releases what the device holds and flags its
 * pointers outside. While the device is posted as disconnected, its presses, releases, axis values and pointer events
 * are not posted. The index of the device ({@link #getIndex()}) never changes.
 * </p>
 *
 * <p>
 * Pointer positions are posted in device pixels of the output surface and converted at delivery by the
 * {@link PointerConversion} of the device, with the presentation geometry current at that frame boundary (ADR-0046).
 * A device created without one posts positions already in logical-frame pixels, always inside.
 * </p>
 *
 * <p>
 * Threads: the posting methods from one platform thread at a time; {@link #getDroppedCount()} and {@link #getIndex()}
 * from any thread; {@link #attach(InputState)}, {@link #detach()}, {@link #isAttached()},
 * {@link #isAttachedTo(InputState)} and {@link #isConnected()} on the runtime thread, or on the application thread
 * before the loop starts.
 * </p>
 *
 * @since 11.0.0
 */
public final class DeviceEvents implements InputDevice
{
    /** Default number of events that may wait for one delivery: the default inbox capacity of the loop. */
    public static final int DEFAULT_CAPACITY = 1024;

    /** Distance to a whole number of notches under which a sum of wheel fractions counts as whole. */
    private static final double NOTCH_EPSILON = 1.0E-9;

    /** Event kind: press or release of a button. */
    private static final int BUTTON = 0;
    /** Event kind: axis value. */
    private static final int AXIS = 1;
    /** Event kind: pointer position. */
    private static final int MOVE = 2;
    /** Event kind: pointer exit. */
    private static final int EXIT = 3;
    /** Event kind: release of everything held (focus loss). */
    private static final int RELEASE_ALL = 4;
    /** Event kind: connection of the device. */
    private static final int CONNECT = 5;
    /** Event kind: disconnection of the device. */
    private static final int DISCONNECT = 6;
    /** Event kind: typed character. */
    private static final int TYPED = 7;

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

    /** Inbox posted to. */
    private final Inbox inbox;
    /** Ring of reused events. */
    private final DeviceEvent[] events;
    /** Whether each code is posted as pressed, by code (platform thread). */
    private final boolean[] posted = new boolean[InputCodes.LIMIT];
    /** Last value posted for each axis, by code minus {@link GamepadAxis#FIRST} (platform thread). */
    private final double[] postedAxes = new double[GamepadAxis.NAMES.length];
    /** Runtime side: the attached state and what the device changed in it. */
    private final DeviceRoute route;
    /** Number of dropped events. */
    private final AtomicLong dropped = new AtomicLong();
    /** Index of the device. */
    private final int index;
    /** Move event of each pointer, which takes the last position of the moves posted since its last delivery. */
    private final PointerMove[] moves = new PointerMove[InputState.POINTERS];
    /** Whether the move event of each pointer waits and may take a newer position (platform thread). */
    private final boolean[] moveOpen = new boolean[InputState.POINTERS];
    /** Index of the next event of the ring (platform thread). */
    private int next;
    /** Whether the device is posted as connected (platform thread). */
    private boolean postedConnected;
    /** Wheel turn not posted yet, a fraction of one notch, signed as {@link #wheel(double)} (platform thread). */
    private double wheelRest;

    /**
     * Creates the events of a built-in device without pointer conversion, detached, at index {@code 0} and always
     * connected: positions are posted in logical-frame pixels.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param capacity The number of events that may wait for one delivery (strictly positive), usually
     *            {@link #DEFAULT_CAPACITY} or the inbox capacity of the loop.
     * @throws IllegalArgumentException If {@code inbox} is {@code null} or {@code capacity} is not strictly positive.
     */
    public DeviceEvents(Inbox inbox, int capacity)
    {
        this(inbox, capacity, IDENTITY);
    }

    /**
     * Creates the events of a built-in device, detached, at index {@code 0} and always connected.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param capacity The number of events that may wait for one delivery (strictly positive), usually
     *            {@link #DEFAULT_CAPACITY} or the inbox capacity of the loop.
     * @param conversion The conversion of the pointer positions at delivery (never {@code null}).
     * @throws IllegalArgumentException If {@code inbox} or {@code conversion} is {@code null}, or {@code capacity} is
     *             not strictly positive.
     */
    public DeviceEvents(Inbox inbox, int capacity, PointerConversion conversion)
    {
        this(inbox, capacity, conversion, 0, true);
    }

    /**
     * Creates the events of a device, detached, with its index and its initial connection: a gamepad slot is created
     * disconnected, then posts {@link #connect()} when a gamepad is plugged in.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param capacity The number of events that may wait for one delivery (strictly positive), usually
     *            {@link #DEFAULT_CAPACITY} or the inbox capacity of the loop.
     * @param conversion The conversion of the pointer positions at delivery (never {@code null}).
     * @param index The index of the device, in {@code [0, }{@link InputState#DEVICES}{@code )}, chosen by the adapter.
     * @param connected {@code true} if the device starts connected.
     * @throws IllegalArgumentException If {@code inbox} or {@code conversion} is {@code null}, {@code capacity} is not
     *             strictly positive, or {@code index} is out of range.
     */
    public DeviceEvents(Inbox inbox, int capacity, PointerConversion conversion, int index, boolean connected)
    {
        if (inbox == null || conversion == null)
        {
            throw new IllegalArgumentException("Inbox and conversion must not be null");
        }
        if (capacity < 1)
        {
            throw new IllegalArgumentException("Capacity must be strictly positive: " + capacity);
        }
        InputState.checkDevice(index);
        this.inbox = inbox;
        this.index = index;
        postedConnected = connected;
        route = new DeviceRoute(index, connected);
        events = new DeviceEvent[capacity];
        for (int i = 0; i < capacity; i++)
        {
            events[i] = new DeviceEvent(route, conversion);
        }
        for (int i = 0; i < moves.length; i++)
        {
            moves[i] = new PointerMove(route, conversion, i);
        }
    }

    /**
     * Posts the press of a button. Platform thread.
     *
     * @param code The input code of a button, such as {@link Key#SPACE}.
     * @return {@code true} if the press was posted, was a repeat or the device is disconnected, {@code false} if it was
     *         dropped.
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    public boolean press(int code)
    {
        return post(code, true);
    }

    /**
     * Posts the release of a button. Platform thread.
     *
     * @param code The input code of a button, such as {@link Key#SPACE}.
     * @return {@code true} if the release was posted or the code was not pressed, {@code false} if it was dropped.
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    public boolean release(int code)
    {
        return post(code, false);
    }

    /**
     * Posts a turn of the mouse wheel, as notches of {@link PointerButton#WHEEL_DOWN} or {@link PointerButton#WHEEL_UP}
     * (REQ-IN-009, ADR-0351). Platform thread.
     *
     * <p>
     * A whole notch is posted as a press and a release of its code together, so the step that sees it gets a press
     * and a release edge: the notches turned before one step give one press edge of their code, not a count. A
     * fraction of a notch, from a smooth wheel or a touchpad, is kept and added to the next turns in the same
     * direction until it makes a whole notch; a turn in the other direction drops it. A release of everything and a
     * disconnection drop it too. Nothing is posted when the device is disconnected. The engine gives the wheel codes no
     * meaning of their own: a game binds them like any other code.
     * </p>
     *
     * @param notches The notches turned, positive toward the player ({@link PointerButton#WHEEL_DOWN}), negative away
     *            from the player ({@link PointerButton#WHEEL_UP}), as a fraction for a smooth wheel.
     * @return {@code true} if posted, nothing to post or the device is disconnected, {@code false} if dropped.
     * @throws IllegalArgumentException If the value is not finite.
     */
    public boolean wheel(double notches)
    {
        if (!Double.isFinite(notches))
        {
            throw new IllegalArgumentException("Wheel notches must be finite: " + notches);
        }
        boolean accepted = true;
        if (postedConnected)
        {
            if (wheelRest * notches < 0.0)
            {
                wheelRest = 0.0;
            }
            final double total = wheelRest + notches;
            final double whole = Math.abs(total - Math.rint(total)) < NOTCH_EPSILON ? Math.rint(total) : (long) total;
            wheelRest = total - whole;
            if (whole > 0.0)
            {
                accepted = notch(PointerButton.WHEEL_DOWN);
            }
            else if (whole < 0.0)
            {
                accepted = notch(PointerButton.WHEEL_UP);
            }
        }
        return accepted;
    }

    /**
     * Posts the raw value of an axis, before the dead zone. Platform thread.
     *
     * @param axis The axis code, such as {@link GamepadAxis#LEFT_X}.
     * @param value The raw value, in {@code [-1, 1]} for a stick axis and {@code [0, 1]} for a trigger (clamped at
     *            delivery).
     * @return {@code true} if the value was posted, equals the last one posted or the device is disconnected,
     *         {@code false} if it was dropped.
     * @throws IllegalArgumentException If the code is not an axis, or the value is not a number.
     */
    public boolean axis(int axis, double value)
    {
        InputCodes.checkAxis(axis);
        if (Double.isNaN(value))
        {
            throw new IllegalArgumentException("Axis value must be a number");
        }
        final int slot = axis - GamepadAxis.FIRST;
        boolean accepted = true;
        if (postedConnected && Double.compare(postedAxes[slot], value) != 0)
        {
            accepted = send(AXIS, axis, false, value, 0.0);
            if (accepted)
            {
                postedAxes[slot] = value;
            }
        }
        return accepted;
    }

    /**
     * Posts a typed character: the character the keyboard layout produced for the player, which the attached state
     * gives to the step as {@link InputState#getTypedText()} (REQ-IN-008, ADR-0205). Platform thread.
     *
     * <p>
     * Unlike a press, a repeat is posted: a key held down types its character again, as the system repeats it. A
     * character is posted whatever the key codes held. Nothing is posted when the device is disconnected.
     * </p>
     *
     * @param codePoint The Unicode code point, a character that {@link TypedText#isTypable(int)} accepts (never a
     *            control character such as backspace or enter, which are key codes, nor half of a surrogate pair).
     * @return {@code true} if posted or the device is disconnected, {@code false} if dropped.
     * @throws IllegalArgumentException If the code point is a control character, a surrogate half or out of range.
     */
    public boolean type(int codePoint)
    {
        if (!TypedText.isTypable(codePoint))
        {
            throw new IllegalArgumentException("Not a typable code point: " + codePoint);
        }
        return !postedConnected || send(TYPED, codePoint, false, 0.0, 0.0);
    }

    /**
     * Posts the position of a pointer, converted at delivery. Platform thread.
     *
     * @param pointer The pointer index, in {@code [0, }{@link InputState#POINTERS}{@code )}, {@code 0} for the mouse.
     * @param deviceX The horizontal position in device pixels of the output surface.
     * @param deviceY The vertical position in device pixels of the output surface, Y down.
     * @return {@code true} if posted or the device is disconnected, {@code false} if dropped.
     * @throws IllegalArgumentException If the index is out of range or a position is not finite.
     */
    public boolean move(int pointer, double deviceX, double deviceY)
    {
        InputState.checkPointer(pointer);
        if (!Double.isFinite(deviceX) || !Double.isFinite(deviceY))
        {
            throw new IllegalArgumentException("Pointer position must be finite");
        }
        return !postedConnected || sendMove(pointer, deviceX, deviceY);
    }

    /**
     * Posts the exit of a pointer from the surface: at delivery it keeps its last position, flagged outside. Platform
     * thread.
     *
     * @param pointer The pointer index, in {@code [0, }{@link InputState#POINTERS}{@code )}, {@code 0} for the mouse.
     * @return {@code true} if posted or the device is disconnected, {@code false} if dropped.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public boolean exit(int pointer)
    {
        InputState.checkPointer(pointer);
        // A later position of this pointer must be delivered after the exit: it starts a new move event.
        moveOpen[pointer] = false;
        return !postedConnected || send(EXIT, pointer, false, 0.0, 0.0);
    }

    /**
     * Posts the release of everything the device holds, when the application loses the input focus. Platform thread.
     *
     * <p>
     * At its delivery every code the device holds in the attached state is released and every axis it set goes back
     * to {@code 0}, which gives released edges at the next step; the device stays attached and its pointer positions
     * are kept. A key still held on the platform counts from its next press.
     * </p>
     *
     * @return {@code true} if posted, {@code false} if dropped (nothing is then released).
     */
    public boolean releaseAll()
    {
        final boolean accepted = send(RELEASE_ALL, 0, false, 0.0, 0.0);
        if (accepted)
        {
            clearPosted();
        }
        return accepted;
    }

    /**
     * Posts the connection of the device, when its gamepad is plugged in. Platform thread.
     *
     * <p>
     * At its delivery {@link #isConnected()} becomes {@code true} and the attached state gets the edge
     * {@link InputState#wasConnected(int)} for the index of the device at the next step. Nothing is posted when the
     * device is already posted as connected.
     * </p>
     *
     * @return {@code true} if posted or already connected, {@code false} if dropped.
     */
    public boolean connect()
    {
        boolean accepted = true;
        if (!postedConnected)
        {
            accepted = send(CONNECT, 0, false, 0.0, 0.0);
            postedConnected = accepted;
            Arrays.fill(moveOpen, false);
        }
        return accepted;
    }

    /**
     * Posts the disconnection of the device, when its gamepad is unplugged. Platform thread.
     *
     * <p>
     * At its delivery what the device holds is released as by {@link #releaseAll()}, its pointers are flagged
     * outside, {@link #isConnected()} becomes {@code false} and the attached state gets the edge
     * {@link InputState#wasDisconnected(int)} for the index of the device at the next step. Until the next
     * {@link #connect()} the events of the device are not posted. Nothing is posted when the device is already posted
     * as disconnected.
     * </p>
     *
     * @return {@code true} if posted or already disconnected, {@code false} if dropped.
     */
    public boolean disconnect()
    {
        boolean accepted = true;
        if (postedConnected)
        {
            accepted = send(DISCONNECT, 0, false, 0.0, 0.0);
            Arrays.fill(moveOpen, false);
            if (accepted)
            {
                postedConnected = false;
                clearPosted();
            }
        }
        return accepted;
    }

    /**
     * Returns the number of events dropped because the ring or the inbox was full.
     *
     * @return The number of dropped events since the creation (zero or more).
     */
    public long getDroppedCount()
    {
        return dropped.get();
    }

    /**
     * Posts a press or release unless it does not change the posted state of the code.
     *
     * @param code The input code.
     * @param down {@code true} for a press, {@code false} for a release.
     * @return {@code true} if posted or nothing to post, {@code false} if dropped.
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    private boolean post(int code, boolean down)
    {
        InputCodes.checkButton(code);
        boolean accepted = true;
        if (postedConnected && posted[code] != down)
        {
            accepted = send(BUTTON, code, down, 0.0, 0.0);
            if (accepted)
            {
                posted[code] = down;
            }
        }
        return accepted;
    }

    /**
     * Forgets the posted codes, axis values and wheel fraction, after a release of everything or a disconnection.
     */
    private void clearPosted()
    {
        Arrays.fill(posted, false);
        Arrays.fill(postedAxes, 0.0);
        wheelRest = 0.0;
    }

    /**
     * Posts one wheel notch: a press and a release of its code.
     *
     * @param code The wheel code.
     * @return {@code true} if both were posted, {@code false} if one was dropped.
     */
    private boolean notch(int code)
    {
        final boolean pressed = post(code, true);
        return post(code, false) && pressed;
    }

    /**
     * Posts the position of a pointer: while the move event of the pointer still waits for its delivery and nothing
     * that depends on the order was posted for the pointer since (an exit, a connection change), only its position
     * is replaced, so that any number of moves between two frames take one event; otherwise the move event of the
     * pointer is posted, or an event of the ring when that one still waits behind an exit.
     *
     * @param pointer The pointer index.
     * @param x The horizontal device position.
     * @param y The vertical device position.
     * @return {@code true} if posted or merged, {@code false} if dropped.
     */
    private boolean sendMove(int pointer, double x, double y)
    {
        final PointerMove move = moves[pointer];
        final boolean sent;
        if (moveOpen[pointer] && move.replace(x, y))
        {
            sent = true;
        }
        else if (move.start(x, y))
        {
            sent = postMove(pointer, move);
        }
        else
        {
            moveOpen[pointer] = false;
            sent = send(MOVE, pointer, false, x, y);
        }
        return sent;
    }

    /**
     * Posts the move event of a pointer, marked as waiting, or counts a drop.
     *
     * @param pointer The pointer index.
     * @param move The move event of the pointer.
     * @return {@code true} if posted, {@code false} if dropped.
     */
    private boolean postMove(int pointer, PointerMove move)
    {
        final boolean sent = inbox.post(move);
        moveOpen[pointer] = sent;
        if (!sent)
        {
            move.cancel();
            dropped.incrementAndGet();
        }
        return sent;
    }

    /**
     * Posts the next event of the ring, or counts a drop.
     *
     * @param kind The event kind.
     * @param code The input code, or the pointer index.
     * @param down {@code true} for a press.
     * @param x The axis value, or the horizontal device position.
     * @param y The vertical device position.
     * @return {@code true} if posted, {@code false} if dropped.
     */
    private boolean send(int kind, int code, boolean down, double x, double y)
    {
        final DeviceEvent event = events[next];
        boolean sent = false;
        if (!event.pending)
        {
            event.kind = kind;
            event.code = code;
            event.down = down;
            event.x = x;
            event.y = y;
            event.pending = true;
            sent = inbox.post(event);
            if (sent)
            {
                next = (next + 1) % events.length;
            }
            else
            {
                event.pending = false;
            }
        }
        if (!sent)
        {
            dropped.incrementAndGet();
        }
        return sent;
    }

    @Override
    public void attach(InputState state)
    {
        if (state == null)
        {
            throw new IllegalArgumentException("State must not be null");
        }
        route.attach(state);
    }

    @Override
    public void detach()
    {
        route.detach();
    }

    @Override
    public boolean isAttached()
    {
        return route.isAttached();
    }

    @Override
    public boolean isAttachedTo(InputState state)
    {
        return route.isAttachedTo(state);
    }

    @Override
    public int getIndex()
    {
        return index;
    }

    @Override
    public boolean isConnected()
    {
        return route.isConnected();
    }

    /**
     * One raw event, reused through the ring and applied at its delivery.
     */
    private static final class DeviceEvent implements InboxEvent
    {
        /** Runtime side of the device. */
        private final DeviceRoute route;
        /** Conversion of the pointer positions. */
        private final PointerConversion conversion;
        /** Event kind, written by the platform thread before the post. */
        private int kind;
        /** Code or pointer index, written by the platform thread before the post. */
        private int code;
        /** {@code true} for a press, written by the platform thread before the post. */
        private boolean down;
        /** Axis value or horizontal device position, written by the platform thread before the post. */
        private double x;
        /** Vertical device position, written by the platform thread before the post. */
        private double y;
        /** {@code true} from the post to the end of the delivery. */
        private volatile boolean pending;

        /**
         * Creates an event.
         *
         * @param route The runtime side of the device.
         * @param conversion The conversion of the pointer positions.
         */
        DeviceEvent(DeviceRoute route, PointerConversion conversion)
        {
            this.route = route;
            this.conversion = conversion;
        }

        @Override
        public void deliver()
        {
            switch (kind)
            {
                case BUTTON -> route.apply(code, down);
                case AXIS -> route.applyAxis(code, x);
                case MOVE -> route.applyMove(code,
                                             conversion.toLogicalX(x),
                                             conversion.toLogicalY(y),
                                             conversion.contains(x, y));
                case EXIT -> route.applyExit(code);
                case TYPED -> route.applyTyped(code);
                case RELEASE_ALL -> route.releaseAll();
                case CONNECT -> route.connect();
                default -> route.disconnect();
            }
            pending = false;
        }
    }
}
