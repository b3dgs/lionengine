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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Inbox;

/**
 * The raw events of one input device on their way to an {@link InputState}: what an adapter calls from its platform
 * thread, and the {@link InputDevice} it gives the game (REQ-IN-002, REQ-IN-003, REQ-IN-004, REQ-IN-005, REQ-IN-008,
 * REQ-IN-009, REQ-IN-018, ADR-0035, ADR-0040, ADR-0046, ADR-0097, ADR-0098, ADR-0099, ADR-0161, ADR-0205, ADR-0351,
 * ADR-0465, ADR-0550, ADR-0593).
 *
 * <p>
 * {@link #press(int)}, {@link #release(int)}, {@link #wheel(double)}, {@link #type(int)}, {@link #axis(int, double)},
 * {@link #move(int, double, double)} and {@link #exit(int)} post an inbox event taken from a ring of {@code capacity}
 * preallocated events, so posting allocates nothing, and the events of one device keep their order. The moves of a
 * pointer and the values of an axis are merged: while the event of a pointer or an axis waits for its delivery, a new
 * position or value replaces the waiting one instead of taking another event, so neither a fast mouse nor the sticks of
 * a gamepad can fill the ring during a slow frame; the state of a step is the same, since a step sees the last one
 * only. A move that follows an exit of its pointer, and a move or a value that follows a connection change or, for a
 * value, a release of everything, is never merged into an event posted before it. Each event is freed at its delivery,
 * on the runtime thread, where it applies the press, release, axis value or pointer position to the attached state. A
 * press of a code already pressed (key repeat), a release of a code not pressed and an axis value equal to the last one
 * posted are not posted, but for the repeat of a key that edits a text ({@link #repeat(int)}).
 * </p>
 *
 * <p>
 * Drops: when the next event of the ring still waits for its delivery, or the inbox rejects it, the event is dropped
 * and counted ({@link #getDroppedCount()}). A dropped move is lost, the next one replaces it. After any other drop the
 * state catches up with the device at the next event that is posted: its delivery first releases everything the device
 * holds, flags outside the pointers whose exit was dropped, and applies the disconnection and the connection that were
 * dropped, then applies the event itself. So a dropped release, focus loss or disconnection never leaves a code held,
 * and a code still held on the platform counts from its next press, a key repeat included (ADR-0465). Any call that has
 * nothing to post, such as a repeated {@link #disconnect()} or the release of a code not pressed, tries again to post
 * what is missing.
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
    /** Name of a state in the refusals. */
    private static final String STATE_NAME = "State";
    /** Default number of events that may wait for one delivery: the default inbox capacity of the loop. */
    public static final int DEFAULT_CAPACITY = 1024;

    /** Distance to a whole number of notches under which a sum of wheel fractions counts as whole. */
    private static final double NOTCH_EPSILON = 1.0E-9;

    /** Conversion of a device without one: positions already in logical-frame pixels, always inside. */
    static final PointerConversion IDENTITY = new PointerConversion()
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

    /** Posting side: the ring of events, the drops and what they owe. */
    private final EventRing ring;
    /** Whether each code is posted as pressed, by code (platform thread). */
    private final boolean[] posted = new boolean[InputCodes.LIMIT];
    /** Last value posted for each axis, by code minus {@link GamepadAxis#FIRST} (platform thread). */
    private final double[] postedAxes = new double[GamepadAxis.NAMES.length];
    /** Runtime side: the attached state and what the device changed in it. */
    private final DeviceRoute route;
    /** Index of the device. */
    private final int index;
    /** Move event of each pointer, which takes the last position of the moves posted since its last delivery. */
    private final PointerMove[] moves = new PointerMove[InputState.POINTERS];
    /** Value event of each axis, by code minus {@link GamepadAxis#FIRST}, which takes the last value posted. */
    private final AxisMove[] axes = new AxisMove[GamepadAxis.NAMES.length];
    /** Commands of a text asked with a letter (platform thread). */
    private final TextCommands commands = new TextCommands();
    /** Whether the device is posted as connected (platform thread). */
    private boolean postedConnected;
    /** Wheel turn not posted yet, a fraction of one notch, signed as {@link #wheel(double)} (platform thread). */
    private double wheelRest;

    /**
     * Creates the events of a built-in device without pointer conversion, detached, at index {@code 0} and always
     * connected, with {@link #DEFAULT_CAPACITY} events: positions are posted in logical-frame pixels.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @throws IllegalArgumentException If {@code inbox} is {@code null}.
     */
    public DeviceEvents(Inbox inbox)
    {
        this(inbox, IDENTITY);
    }

    /**
     * Creates the events of a built-in device, detached, at index {@code 0} and always connected, with
     * {@link #DEFAULT_CAPACITY} events.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param conversion The conversion of the pointer positions at delivery (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public DeviceEvents(Inbox inbox, PointerConversion conversion)
    {
        this(inbox, DEFAULT_CAPACITY, conversion, 0, true);
    }

    /**
     * Creates the events of a device without pointer conversion, detached, with its index and its initial connection,
     * with {@link #DEFAULT_CAPACITY} events: a gamepad slot is created disconnected, then posts {@link #connect()} when
     * a gamepad is plugged in.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param index The index of the device, in {@code [0, }{@link InputState#DEVICES}{@code )}, chosen by the adapter.
     * @param connected {@code true} if the device starts connected.
     * @throws IllegalArgumentException If {@code inbox} is {@code null} or {@code index} is out of range.
     */
    public DeviceEvents(Inbox inbox, int index, boolean connected)
    {
        this(inbox, DEFAULT_CAPACITY, IDENTITY, index, connected);
    }

    /**
     * Creates the events of a device, detached, with every setting: a test that needs a small ring gives its capacity.
     *
     * @param inbox The inbox of the loop (never {@code null}).
     * @param capacity The number of events that may wait for one delivery (strictly positive), the moves and axis
     *            values merged apart.
     * @param conversion The conversion of the pointer positions at delivery (never {@code null}).
     * @param index The index of the device, in {@code [0, }{@link InputState#DEVICES}{@code )}, chosen by the adapter.
     * @param connected {@code true} if the device starts connected.
     * @throws IllegalArgumentException If {@code inbox} or {@code conversion} is {@code null}, {@code capacity} is not
     *             strictly positive, or {@code index} is out of range.
     */
    public DeviceEvents(Inbox inbox, int capacity, PointerConversion conversion, int index, boolean connected)
    {
        Checks.notNull(inbox, "Inbox");
        Checks.notNull(conversion, "Conversion");
        Checks.positive(capacity, "Capacity");
        checkDevice(index);
        this.index = index;
        postedConnected = connected;
        route = new DeviceRoute(index, connected);
        ring = new EventRing(inbox, capacity, route, conversion);
        for (int i = 0; i < moves.length; i++)
        {
            moves[i] = new PointerMove(route, conversion, i);
        }
        for (int i = 0; i < axes.length; i++)
        {
            axes[i] = new AxisMove(route, GamepadAxis.FIRST + i);
        }
    }

    /**
     * Sets where the layout of the keyboard and the clipboard are read, for the shortcuts of a text (REQ-IN-021). Once,
     * by the adapter of a keyboard, before it posts. Without it, the shortcuts follow the codes and nothing is pasted.
     *
     * @param source The source, called on the platform thread (never {@code null}).
     * @throws IllegalArgumentException If {@code source} is {@code null}.
     */
    public void setTextSource(TextSource source)
    {
        commands.setSource(Checks.notNull(source, "Text source"));
    }

    /**
     * Posts the press of a button. Platform thread. With a control or a system key held, and no alt key, the press of
     * the key that types {@code A}, {@code C}, {@code X} or {@code V} is also posted as an edit of a text: the
     * selection of all of it, a copy, a cut, or a paste of the clipboard ({@link #setTextSource(TextSource)}).
     *
     * @param code The input code of a button, such as {@link Key#SPACE}.
     * @return {@code true} if the press was posted, was a repeat or the device is disconnected, {@code false} if it was
     *         dropped.
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    public boolean press(int code)
    {
        InputCodes.checkButton(code);
        final boolean accepted;
        if (posted[code])
        {
            accepted = repeat(code);
        }
        else
        {
            accepted = post(code, true);
            if (posted[code])
            {
                command(code);
            }
        }
        return accepted;
    }

    /**
     * Posts the repeat of a key held down, as the system repeats it, for the keys that edit a text again at each
     * repeat: the arrows to the sides, the delete key and the commands of {@link #press(int)}. It is no press for the
     * actions. A press of a code already pressed does the same. Platform thread.
     *
     * @param code The input code of a button.
     * @return {@code true} if posted, or nothing to post, {@code false} if dropped (counted).
     * @throws IllegalArgumentException If the code is not defined, or is an axis.
     */
    public boolean repeat(int code)
    {
        InputCodes.checkButton(code);
        final boolean wanted = posted[code] && TextKeys.isRepeated(code);
        final boolean accepted = wanted ? check(ring.send(EventRing.REPEATED, code, false, 0.0, 0.0)) : ring.retry();
        if (posted[code])
        {
            command(code);
        }
        return accepted;
    }

    /**
     * Posts a text the player pastes, for an adapter whose system gives the text by itself, such as a browser; the
     * others give their clipboard ({@link #setTextSource(TextSource)}). The attached state gives it to the step as an
     * edit ({@link TextEdits}) and as typed characters. Allocates one event. Platform thread.
     *
     * @param text The text (never {@code null}), nothing posted if empty.
     * @return {@code true} if posted, empty or if the device is disconnected, {@code false} if dropped (counted).
     * @throws IllegalArgumentException If {@code text} is {@code null}.
     */
    public boolean paste(String text)
    {
        Checks.notNull(text, "Pasted text");
        final boolean wanted = postedConnected && !text.isEmpty();
        return wanted ? check(ring.paste(text)) : ring.retry();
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
        Checks.finite(notches, "Wheel notches");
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
        final boolean accepted;
        if (postedConnected && Double.compare(postedAxes[slot], value) != 0)
        {
            accepted = check(ring.send(axes[slot], EventRing.AXIS, axis, value, 0.0));
            if (accepted)
            {
                postedAxes[slot] = value;
            }
        }
        else
        {
            accepted = ring.retry();
        }
        return accepted;
    }

    /**
     * Posts the erasing of characters by the player, a key repeat included, which the attached state gives to the step
     * as {@link TypedText#getErasedCount()} (REQ-IN-018, ADR-0550). Platform thread.
     *
     * @param characters The number of characters erased, from the last typed (one or more).
     * @return {@code true} if posted or if the device is disconnected, {@code false} if dropped (counted).
     * @throws IllegalArgumentException If the number is not positive.
     */
    public boolean erase(int characters)
    {
        Checks.positive(characters, "Erased characters");
        return postedConnected ? check(ring.send(EventRing.ERASED, characters, false, 0.0, 0.0)) : ring.retry();
    }

    /**
     * Posts the text an input method composes and has not typed yet, which the attached state gives to the step as
     * {@link InputState#getComposition()} (REQ-IN-018, ADR-0550): at each change, and empty when the text is typed or
     * cancelled. Allocates one event. Platform thread.
     *
     * @param text The text composed, empty if none (never {@code null}).
     * @param caret The index of the {@code char} the caret stands before, clamped to the text.
     * @return {@code true} if posted or if the device is disconnected, {@code false} if dropped (counted).
     * @throws IllegalArgumentException If {@code text} is {@code null}.
     */
    public boolean compose(String text, int caret)
    {
        Checks.notNull(text, "Composed text");
        return postedConnected ? check(ring.send(new ComposeEvent(route, text, caret))) : ring.retry();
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
        return postedConnected ? check(ring.send(EventRing.TYPED, codePoint, false, 0.0, 0.0)) : ring.retry();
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
        PointerPositions.checkPointer(pointer);
        Checks.finite(deviceX, deviceY, "Pointer position");
        return postedConnected ? ring.send(moves[pointer], EventRing.MOVE, pointer, deviceX, deviceY) : ring.retry();
    }

    /**
     * Posts the exit of a pointer from the surface: at delivery it keeps its last position, flagged outside. Platform
     * thread.
     *
     * @param pointer The pointer index, in {@code [0, }{@link InputState#POINTERS}{@code )}, {@code 0} for the mouse.
     * @return {@code true} if posted or the device is disconnected, {@code false} if dropped: the next event posted
     *         delivers it.
     * @throws IllegalArgumentException If the index is out of range.
     */
    public boolean exit(int pointer)
    {
        PointerPositions.checkPointer(pointer);
        final boolean accepted;
        if (postedConnected)
        {
            // A later position of this pointer must be delivered after the exit: it starts a new move event.
            moves[pointer].close();
            ring.owe(DeviceRoute.EXIT << pointer);
            accepted = ring.flush();
        }
        else
        {
            accepted = ring.retry();
        }
        return accepted;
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
     * @return {@code true} if posted, {@code false} if dropped: the next event posted releases everything first.
     */
    public boolean releaseAll()
    {
        clearPosted();
        ring.owe(DeviceRoute.RELEASE);
        return ring.flush();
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
     * @return {@code true} if posted or already connected, {@code false} if dropped: the next event posted delivers the
     *         connection first.
     */
    public boolean connect()
    {
        final boolean accepted;
        if (postedConnected)
        {
            accepted = ring.retry();
        }
        else
        {
            postedConnected = true;
            reset();
            ring.connect();
            accepted = ring.flush();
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
     * @return {@code true} if posted or already disconnected, {@code false} if dropped: a repeated call posts it again,
     *         and the next event posted, such as the next {@link #connect()}, delivers it first.
     */
    public boolean disconnect()
    {
        final boolean accepted;
        if (postedConnected)
        {
            postedConnected = false;
            reset();
            ring.disconnect();
            accepted = ring.flush();
        }
        else
        {
            accepted = ring.retry();
        }
        return accepted;
    }

    /**
     * Returns the number of events dropped because the ring or the inbox was full, whatever their kind.
     *
     * @return The number of dropped events since the creation (zero or more).
     */
    public long getDroppedCount()
    {
        return ring.getDroppedCount();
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
        final boolean accepted;
        if (postedConnected && posted[code] != down)
        {
            accepted = check(ring.send(EventRing.BUTTON, code, down, 0.0, 0.0));
            if (accepted)
            {
                posted[code] = down;
            }
        }
        else
        {
            accepted = ring.retry();
        }
        return accepted;
    }

    /**
     * Posts the edit of a text that a key just pressed asks with the keys held, if any.
     *
     * @param code The input code of the key.
     */
    private void command(int code)
    {
        final TextEdit command = commands.get(code, posted);
        if (command == TextEdit.PASTE)
        {
            paste(commands.getPasted());
        }
        else if (command != null)
        {
            check(ring.send(EventRing.EDITED, command.ordinal(), false, 0.0, 0.0));
        }
    }

    /**
     * After the drop of a press, a release, an axis value or a character, forgets what is posted and owes the release
     * of everything.
     *
     * @param sent {@code false} if the event was dropped.
     * @return The argument.
     */
    private boolean check(boolean sent)
    {
        if (!sent)
        {
            clearPosted();
            ring.owe(DeviceRoute.RELEASE);
        }
        return sent;
    }

    /**
     * Forgets what is posted at a connection change: the next moves and values are delivered after it.
     */
    private void reset()
    {
        clearPosted();
        for (int i = 0; i < moves.length; i++)
        {
            moves[i].close();
        }
    }

    /**
     * Forgets the posted codes, axis values and wheel fraction, at a release of everything or a connection change: the
     * next axis values are delivered after it.
     */
    private void clearPosted()
    {
        Arrays.fill(posted, false);
        Arrays.fill(postedAxes, 0.0);
        wheelRest = 0.0;
        for (int i = 0; i < axes.length; i++)
        {
            axes[i].close();
        }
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

    @Override
    public void attach(InputState state)
    {
        Checks.notNull(state, STATE_NAME);
        route.attach(state);
    }

    @Override
    public void share(InputState state)
    {
        Checks.notNull(state, STATE_NAME);
        route.share(state);
    }

    @Override
    public void detach()
    {
        route.detach();
    }

    @Override
    public void detach(InputState state)
    {
        route.detach(state);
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
     * Checks a device index.
     *
     * @param index The index.
     * @throws IllegalArgumentException If out of {@code [0, }{@link InputState#DEVICES}{@code )}.
     */
    static void checkDevice(int index)
    {
        if (index < 0 || index >= InputState.DEVICES)
        {
            throw new IllegalArgumentException(InputState.ERROR_DEVICE + index);
        }
    }
}
