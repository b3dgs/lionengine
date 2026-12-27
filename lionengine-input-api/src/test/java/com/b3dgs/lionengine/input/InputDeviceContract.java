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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LoopDriver;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Contract suite of {@link InputDevice} (REQ-IN-002, REQ-IN-003, REQ-IN-004, REQ-IN-005, ADR-0035, ADR-0040, ADR-0045,
 * ADR-0046, ADR-0097, ADR-0098, ADR-0099).
 *
 * <p>
 * Published in the {@code input-api} test JAR: every device binds it by extending this class, creating a device on
 * an inbox and emitting its platform events for engine codes, on the calling thread, as its platform thread would.
 * The suite checks the routing to the attached state, key repeat, taps, detachment, the change of state, the
 * hand-off from another thread, where each press must be seen by exactly one update step, the release of everything
 * held on focus loss, and the index and connection of the device. A device with hot-plug ({@link #hasConnection()}) is
 * also checked for its connection and disconnection edges, a device without it for being always connected. A device
 * with axes
 * ({@link #hasAxes()}) is also checked for its axis values, a device with a pointer ({@link #hasPointer()}) for the
 * conversion of its positions at delivery, its exit, its detachment and positions posted from another thread. Every
 * device is checked for the arguments of a rumble; a device with motors ({@link #hasRumble()}) is also checked for the
 * rumble its motors take and for its stop on focus loss, detachment and disconnection (REQ-IN-007, ADR-0202), a
 * device without them for never rumbling. The tests of a capability the device lacks are skipped.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class InputDeviceContract
{
    /** Update steps per second of the threaded test. */
    private static final int RATE = 60;
    /** Lag cap of the threaded test, in seconds. */
    private static final double LAG_CAP = 0.25;
    /** Snap tolerance of the threaded test, in seconds. */
    private static final double SNAP = 0.000_25;
    /** Inbox capacity of the threaded test. */
    private static final int INBOX = 1024;
    /** Nanoseconds per second. */
    private static final long NANOS = 1_000_000_000L;
    /** Taps of the threaded test. */
    private static final int TAPS = 200;
    /** Steps per iteration of the threaded test, in turn. */
    private static final int[] STEPS =
    {
        0, 1, 2, 1, 0, 3
    };
    /** Longest wait of the threaded test, in nanoseconds. */
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(30L);
    /** Action of the first code. */
    private static final Action FIRST = new Action(0, "first", ActionKind.DIGITAL);
    /** Action of the second code. */
    private static final Action SECOND = new Action(1, "second", ActionKind.DIGITAL);
    /** Analog action of the right trigger, with no dead zone. */
    private static final Action THROTTLE = new Action(2, "throttle", ActionKind.ANALOG);
    /** Positions posted by the threaded pointer test. */
    private static final int MOVES = 200;
    /** Column of a pointer sample: horizontal device position. */
    private static final int DEVICE_X = 0;
    /** Column of a pointer sample: vertical device position. */
    private static final int DEVICE_Y = 1;
    /** Column of a pointer sample: expected horizontal logical position. */
    private static final int LOGICAL_X = 2;
    /** Column of a pointer sample: expected vertical logical position. */
    private static final int LOGICAL_Y = 3;
    /** Column of a pointer sample: {@code 1} if expected inside, {@code 0} if outside. */
    private static final int INSIDE = 4;
    /** Column of the motors: intensity of the heavy motor. */
    private static final int LOW = 0;
    /** Column of the motors: intensity of the light motor. */
    private static final int HIGH = 1;
    /** Column of the motors: duration, in seconds. */
    private static final int SECONDS = 2;
    /** Tolerance of a rumble duration, in seconds: platforms count milliseconds. */
    private static final double SECONDS_TOLERANCE = 0.000_5;

    /**
     * Creates a device, detached, posting to an inbox. A device with hot-plug is created connected, and may post its
     * connection.
     *
     * @param inbox The inbox.
     * @return The device.
     */
    protected abstract InputDevice createDevice(Inbox inbox);

    /**
     * Emits the platform event that presses an engine code, as the platform thread of the device would.
     *
     * @param device The device.
     * @param code One of {@link #getCodes()}.
     */
    protected abstract void press(InputDevice device, int code);

    /**
     * Emits the platform event that releases an engine code, as the platform thread of the device would.
     *
     * @param device The device.
     * @param code One of {@link #getCodes()}.
     */
    protected abstract void release(InputDevice device, int code);

    /**
     * Returns two distinct engine codes the device produces.
     *
     * @return The two codes.
     */
    protected abstract int[] getCodes();

    /**
     * Emits the loss of the input focus by the application, as the platform would.
     *
     * @param device The device.
     */
    protected abstract void focusLost(InputDevice device);

    /**
     * Tells whether the device can be connected and disconnected (a gamepad slot).
     *
     * @return {@code true} if {@link #createSlot(Inbox, int)}, {@link #connect(InputDevice)} and
     *         {@link #disconnect(InputDevice)} are implemented.
     */
    protected boolean hasConnection()
    {
        return false;
    }

    /**
     * Creates a disconnected device of an index on an inbox.
     *
     * @param inbox The inbox.
     * @param index The device index.
     * @return The device, detached and disconnected.
     */
    protected InputDevice createSlot(Inbox inbox, int index)
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Emits the connection of the device, as the platform would.
     *
     * @param device The device.
     */
    protected void connect(InputDevice device)
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Emits the disconnection of the device, as the platform would.
     *
     * @param device The device.
     */
    protected void disconnect(InputDevice device)
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Tells whether the device posts axis values; {@link #axis(InputDevice, int, double)} is then implemented.
     *
     * @return {@code true} if it does, {@code false} by default.
     */
    protected boolean hasAxes()
    {
        return false;
    }

    /**
     * Emits the platform event that sets an axis, as the platform thread of the device would.
     *
     * @param device The device.
     * @param axis The axis code.
     * @param value The raw value.
     */
    protected void axis(InputDevice device, int axis, double value)
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the largest difference between an axis value emitted by {@link #axis(InputDevice, int, double)} and the
     * value the state reads: {@code 0} by default, the step of its integer values for a platform that reads axes as
     * integers (SDL reads 16-bit values).
     *
     * @return The tolerance, zero or positive.
     */
    protected double getAxisTolerance()
    {
        return 0.0;
    }

    /**
     * Tells whether the device posts the positions of pointer {@code 0}; {@link #move(InputDevice, double, double)},
     * {@link #exit(InputDevice)} and {@link #getPointerSamples()} are then implemented.
     *
     * @return {@code true} if it does, {@code false} by default.
     */
    protected boolean hasPointer()
    {
        return false;
    }

    /**
     * Emits the platform event that moves pointer {@code 0} to a device-pixel position, as the platform thread of the
     * device would.
     *
     * @param device The device.
     * @param deviceX The horizontal position in device pixels, from {@link #getPointerSamples()}.
     * @param deviceY The vertical position in device pixels, from {@link #getPointerSamples()}.
     */
    protected void move(InputDevice device, double deviceX, double deviceY)
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Emits the platform event of pointer {@code 0} leaving the surface, as the platform thread of the device would.
     *
     * @param device The device.
     */
    protected void exit(InputDevice device)
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns positions of pointer {@code 0} with their conversion by the device: rows of device X, device Y, logical
     * X, logical Y, and {@code 1} inside or {@code 0} outside the presented frame. The first row is inside; at least
     * two rows, with distinct logical positions.
     *
     * @return The samples.
     */
    protected double[][] getPointerSamples()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Tells whether the device has motors and rumbles once created, or once connected for a device with hot-plug;
     * {@link #getMotors(InputDevice)} is then implemented.
     *
     * @return {@code true} if it does, {@code false} by default.
     */
    protected boolean hasRumble()
    {
        return false;
    }

    /**
     * Applies the rumble requests that wait for the platform, as the platform thread of the device would, then returns
     * what the motors were last told: the intensity of the heavy motor, of the light motor, and the duration in
     * seconds, all {@code 0} when stopped.
     *
     * @param device The device.
     * @return The motors, three values.
     */
    protected double[] getMotors(InputDevice device)
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the largest difference between an intensity asked and the one the motors take: {@code 0} by default, the
     * step of the integer values of a platform that drives its motors with integers (SDL with 16 bits, Android with 8).
     *
     * @return The tolerance, zero or positive.
     */
    protected double getRumbleTolerance()
    {
        return 0.0;
    }

    /**
     * Checks the motors of a device.
     *
     * @param device The device.
     * @param low The expected intensity of the heavy motor.
     * @param high The expected intensity of the light motor.
     * @param seconds The expected duration.
     */
    private void assertMotors(InputDevice device, double low, double high, double seconds)
    {
        final double[] motors = getMotors(device);
        assertEquals(low, motors[LOW], getRumbleTolerance(), "Low");
        assertEquals(high, motors[HIGH], getRumbleTolerance(), "High");
        assertEquals(seconds, motors[SECONDS], SECONDS_TOLERANCE, "Seconds");
    }

    /**
     * Creates a state with the two codes bound to two actions, and the right trigger bound to an analog action.
     *
     * @return The state.
     */
    private InputState state()
    {
        final int[] codes = getCodes();
        return new InputState(new BindingsBuilder().bind(FIRST, codes[0])
                                                   .bind(SECOND, codes[1])
                                                   .bindAxis(THROTTLE, GamepadAxis.RIGHT_TRIGGER, 1, 0.0)
                                                   .build());
    }

    /**
     * Moves pointer {@code 0} to a sample.
     *
     * @param device The device.
     * @param sample The sample.
     */
    private void move(InputDevice device, double[] sample)
    {
        move(device, sample[DEVICE_X], sample[DEVICE_Y]);
    }

    /**
     * Checks that the state of a step has pointer {@code 0} at a sample.
     *
     * @param state The state.
     * @param sample The sample.
     * @param inside {@code true} if expected inside.
     */
    private static void assertPointer(InputState state, double[] sample, boolean inside)
    {
        assertEquals(sample[LOGICAL_X], state.getPointerX(0));
        assertEquals(sample[LOGICAL_Y], state.getPointerY(0));
        assertEquals(inside, state.isPointerInside(0));
    }

    /**
     * Delivers the inbox and runs one step of a state.
     *
     * @param inbox The inbox.
     * @param state The state.
     */
    private static void step(InboxSpy inbox, InputState state)
    {
        inbox.deliverAll();
        state.advance();
    }

    /**
     * Returns the state of an action as text: down, pressed, released.
     *
     * @param state The state.
     * @param action The action.
     * @return The text, for example {@code "D P -"}.
     */
    private static String edges(InputState state, Action action)
    {
        return (state.isDown(action) ? "D" : "-")
               + (state.wasPressed(action) ? " P" : " -")
               + (state.wasReleased(action) ? " R" : " -");
    }

    /**
     * A device starts detached and drops its events; once attached, a code held before counts from its next press.
     */
    @Test
    void testDetachedAtCreation()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        final int code = getCodes()[0];

        assertFalse(device.isAttached());
        press(device, code);
        step(inbox, state);
        assertEquals("- - -", edges(state, FIRST));

        device.attach(state);
        assertTrue(device.isAttached());
        press(device, code);
        step(inbox, state);
        assertEquals("- - -", edges(state, FIRST));

        release(device, code);
        press(device, code);
        step(inbox, state);
        assertEquals("D P -", edges(state, FIRST));
    }

    /**
     * A press, a hold and a release give one edge each, at the step after they arrived.
     */
    @Test
    void testPressHoldRelease()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);
        final int code = getCodes()[0];

        press(device, code);
        step(inbox, state);
        assertEquals("D P -", edges(state, FIRST));
        assertEquals("- - -", edges(state, SECOND));

        step(inbox, state);
        assertEquals("D - -", edges(state, FIRST));

        release(device, code);
        step(inbox, state);
        assertEquals("- - R", edges(state, FIRST));

        step(inbox, state);
        assertEquals("- - -", edges(state, FIRST));
    }

    /**
     * Key repeat: presses of a held code are not posted, and give no edge.
     */
    @Test
    void testRepeatIgnored()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);
        final int code = getCodes()[1];
        final int created = inbox.getPosted().size();

        press(device, code);
        press(device, code);
        press(device, code);
        assertEquals(created + 1, inbox.getPosted().size());
        step(inbox, state);
        assertEquals("D P -", edges(state, SECOND));

        press(device, code);
        step(inbox, state);
        assertEquals("D - -", edges(state, SECOND));
        assertEquals(created + 1, inbox.getPosted().size());
    }

    /**
     * A press and a release before one step give both edges in that step.
     */
    @Test
    void testTapWithinOneStep()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);
        final int code = getCodes()[0];

        press(device, code);
        release(device, code);
        step(inbox, state);
        assertEquals("- P R", edges(state, FIRST));

        step(inbox, state);
        assertEquals("- - -", edges(state, FIRST));
    }

    /**
     * Detaching releases every code the device holds in the state, then drops its events.
     */
    @Test
    void testDetachReleasesHeld()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);
        final int[] codes = getCodes();

        press(device, codes[0]);
        press(device, codes[1]);
        step(inbox, state);
        device.detach();
        assertFalse(device.isAttached());
        step(inbox, state);
        assertEquals("- - R", edges(state, FIRST));
        assertEquals("- - R", edges(state, SECOND));

        release(device, codes[0]);
        press(device, codes[0]);
        step(inbox, state);
        assertEquals("- - -", edges(state, FIRST));

        device.detach();
        assertFalse(device.isAttached());
    }

    /**
     * Attaching to another state detaches from the first one; attaching to the current state keeps the held codes.
     */
    @Test
    void testAttachAnotherState()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState first = state();
        final InputState second = state();
        final int code = getCodes()[0];
        device.attach(first);

        press(device, code);
        inbox.deliverAll();
        device.attach(first);
        first.advance();
        assertEquals("D P -", edges(first, FIRST));

        device.attach(second);
        first.advance();
        second.advance();
        assertEquals("- - R", edges(first, FIRST));
        assertEquals("- - -", edges(second, FIRST));

        release(device, code);
        press(device, code);
        step(inbox, second);
        first.advance();
        assertEquals("D P -", edges(second, FIRST));
        assertEquals("- - -", edges(first, FIRST));
    }

    /**
     * A code held by another device of the state stays held when this device releases it or is detached.
     */
    @Test
    void testSharedState()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);
        final FakeDevice other = new FakeDevice(inbox, state, (device.getIndex() + 1) % InputState.DEVICES, true);
        final int[] codes = getCodes();

        other.press(codes[0]);
        press(device, codes[0]);
        step(inbox, state);
        assertEquals("D P -", edges(state, FIRST));

        release(device, codes[0]);
        press(device, codes[1]);
        step(inbox, state);
        assertEquals("D - -", edges(state, FIRST));

        press(device, codes[0]);
        step(inbox, state);
        device.detach();
        state.advance();
        assertEquals("D - -", edges(state, FIRST));
        assertEquals("- - R", edges(state, SECOND));

        other.release(codes[0]);
        step(inbox, state);
        assertEquals("- - R", edges(state, FIRST));
    }

    /**
     * A device shared by two states gives its edges to both; leaving one releases there alone, and a code held when a
     * state joins counts there from its next press.
     */
    @Test
    void testShare()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState first = state();
        final InputState second = state();
        final int code = getCodes()[0];
        device.share(first);
        assertTrue(device.isAttachedTo(first));

        press(device, code);
        step(inbox, first);
        device.share(second);
        device.share(second);
        second.advance();
        assertTrue(device.isAttachedTo(first));
        assertTrue(device.isAttachedTo(second));
        assertEquals("- - -", edges(second, FIRST));

        release(device, code);
        step(inbox, first);
        second.advance();
        assertEquals("- - R", edges(first, FIRST));
        assertEquals("- - -", edges(second, FIRST));

        press(device, code);
        step(inbox, first);
        second.advance();
        assertEquals("D P -", edges(first, FIRST));
        assertEquals("D P -", edges(second, FIRST));

        device.detach(first);
        first.advance();
        second.advance();
        assertEquals("- - R", edges(first, FIRST));
        assertEquals("D - -", edges(second, FIRST));
        assertFalse(device.isAttachedTo(first));
        assertTrue(device.isAttached());

        device.detach(first);
        device.detach(null);
        assertTrue(device.isAttached());
        device.detach(second);
        second.advance();
        assertEquals("- - R", edges(second, FIRST));
        assertFalse(device.isAttached());
    }

    /**
     * Attaching a shared device to one of its states takes it from the others and keeps what it holds there; detaching
     * it leaves them all; a focus loss releases in each.
     */
    @Test
    void testShareEnded()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState first = state();
        final InputState second = state();
        final int code = getCodes()[0];
        device.attach(first);
        device.share(second);

        press(device, code);
        step(inbox, first);
        second.advance();
        device.attach(second);
        first.advance();
        second.advance();
        assertFalse(device.isAttachedTo(first));
        assertEquals("- - R", edges(first, FIRST));
        assertEquals("D - -", edges(second, FIRST));

        device.share(first);
        focusLost(device);
        step(inbox, first);
        second.advance();
        assertEquals("- - R", edges(second, FIRST));

        press(device, code);
        step(inbox, first);
        second.advance();
        device.detach();
        first.advance();
        second.advance();
        assertFalse(device.isAttached());
        assertEquals("- - R", edges(first, FIRST));
        assertEquals("- - R", edges(second, FIRST));
        assertThrows(IllegalArgumentException.class, () -> device.share(null));
    }

    /**
     * Attaching to no state is refused.
     */
    @Test
    void testAttachNull()
    {
        final InputDevice device = createDevice(new InboxSpy());

        assertThrows(IllegalArgumentException.class, () -> device.attach(null));
        assertFalse(device.isAttached());
    }

    /**
     * Events emitted on another thread while the loop runs zero, one or several steps per iteration: each tap is seen
     * by exactly one step.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testOtherThreadExactlyOnce() throws InterruptedException
    {
        final InputState state = state();
        final AtomicInteger pressed = new AtomicInteger();
        final AtomicInteger released = new AtomicInteger();
        final ControllableClock clock = new ControllableClock();
        final GameLoop loop = new GameLoop(new LoopConfig(RATE, LAG_CAP, 1.0, SNAP, INBOX, LoopDriver.UNCAPPED), clock, new Log(), step ->
        {
            state.advance();
            pressed.addAndGet(state.wasPressed(FIRST) ? 1 : 0);
            released.addAndGet(state.wasReleased(FIRST) ? 1 : 0);
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        });
        final InputDevice device = createDevice(loop.getInbox());
        device.attach(state);
        loop.iterate();
        final AtomicReference<AssertionError> failure = new AtomicReference<>();
        final Thread producer = new Thread(() -> produce(device, pressed, released, failure));

        producer.start();
        int frame = 0;
        final long end = System.nanoTime() + TIMEOUT;
        while (producer.isAlive() && System.nanoTime() < end)
        {
            clock.advance(STEPS[frame % STEPS.length] * NANOS / RATE);
            loop.iterate();
            frame++;
        }
        producer.join();

        assertNull(failure.get());
        assertEquals(TAPS, pressed.get());
        assertEquals(TAPS, released.get());
    }

    /**
     * Emits the taps of the threaded test, each one once both edges of the previous one were seen by a step (a step
     * reports edges, not counts: two taps before one step give one press and one release).
     *
     * @param device The device.
     * @param pressed The number of steps that saw a press.
     * @param released The number of steps that saw a release.
     * @param failure The failure, set when a tap is not seen in time.
     */
    private void produce(InputDevice device,
                         AtomicInteger pressed,
                         AtomicInteger released,
                         AtomicReference<AssertionError> failure)
    {
        final int code = getCodes()[0];
        final long end = System.nanoTime() + TIMEOUT;
        for (int i = 0; i < TAPS && failure.get() == null; i++)
        {
            press(device, code);
            release(device, code);
            while ((pressed.get() <= i || released.get() <= i) && failure.get() == null)
            {
                if (System.nanoTime() > end)
                {
                    failure.set(new AssertionError("Tap not seen in time: " + i));
                }
                Thread.onSpinWait();
            }
        }
    }

    /**
     * Checks that focus loss releases every held code at the next step, keeps the device attached, and that a code
     * still held counts from its next press.
     */
    @Test
    void testFocusLostReleasesHeld()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);
        final int[] codes = getCodes();

        press(device, codes[0]);
        press(device, codes[1]);
        step(inbox, state);
        assertEquals("D P -", edges(state, FIRST));
        focusLost(device);
        inbox.deliverAll();
        assertEquals("D P -", edges(state, FIRST));
        state.advance();
        assertEquals("- - R", edges(state, FIRST));
        assertEquals("- - R", edges(state, SECOND));
        assertTrue(device.isAttached());
        assertTrue(device.isAttachedTo(state));

        step(inbox, state);
        assertEquals("- - -", edges(state, FIRST));

        press(device, codes[0]);
        step(inbox, state);
        assertEquals("D P -", edges(state, FIRST));
        release(device, codes[0]);
        step(inbox, state);
        assertEquals("- - R", edges(state, FIRST));
    }

    /**
     * Checks that a press followed by focus loss before one step gives both edges in that step.
     */
    @Test
    void testFocusLostTap()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);
        final int code = getCodes()[0];

        press(device, code);
        focusLost(device);
        step(inbox, state);
        assertEquals("- P R", edges(state, FIRST));

        focusLost(device);
        step(inbox, state);
        assertEquals("- - -", edges(state, FIRST));
    }

    /**
     * Checks that focus loss of a detached device changes nothing.
     */
    @Test
    void testFocusLostDetached()
    {
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();

        focusLost(device);
        step(inbox, state);
        assertFalse(device.isAttached());
        assertFalse(device.isAttachedTo(state));
        assertFalse(device.isAttachedTo(null));
        assertEquals("- - -", edges(state, FIRST));
    }

    /**
     * Checks the index and connection of a device without hot-plug: always connected, constant index.
     */
    @Test
    void testAlwaysConnected()
    {
        Assumptions.assumeFalse(hasConnection(), "Hot-plug");
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        final int index = device.getIndex();
        device.attach(state);

        assertTrue(index >= 0 && index < InputState.DEVICES);
        assertTrue(device.isConnected());
        focusLost(device);
        step(inbox, state);
        device.detach();
        assertTrue(device.isConnected());
        assertEquals(index, device.getIndex());
        assertFalse(state.wasConnected(index));
        assertFalse(state.wasDisconnected(index));
    }

    /**
     * Checks hot-plug: connection and disconnection edges at the next step, the index kept, what the device holds
     * released at its disconnection, its events ignored while disconnected.
     */
    @Test
    void testHotPlug()
    {
        Assumptions.assumeTrue(hasConnection(), "No hot-plug");
        final InboxSpy inbox = new InboxSpy();
        final int index = InputState.DEVICES - 1;
        final InputDevice device = createSlot(inbox, index);
        final InputState state = state();
        device.attach(state);
        final int code = getCodes()[0];

        assertFalse(device.isConnected());
        press(device, code);
        step(inbox, state);
        assertEquals("- - -", edges(state, FIRST));
        assertEquals(0, inbox.getPosted().size());

        connect(device);
        connect(device);
        assertEquals(1, inbox.getPosted().size());
        inbox.deliverAll();
        assertTrue(device.isConnected());
        assertFalse(state.wasConnected(index));
        state.advance();
        assertTrue(state.wasConnected(index));
        assertFalse(state.wasDisconnected(index));
        assertFalse(state.wasConnected(0));
        assertEquals(index, device.getIndex());

        press(device, code);
        step(inbox, state);
        assertEquals("D P -", edges(state, FIRST));
        assertFalse(state.wasConnected(index));

        disconnect(device);
        disconnect(device);
        press(device, getCodes()[1]);
        inbox.deliverAll();
        assertFalse(device.isConnected());
        state.advance();
        assertEquals("- - R", edges(state, FIRST));
        assertEquals("- - -", edges(state, SECOND));
        assertTrue(state.wasDisconnected(index));
        assertEquals(index, device.getIndex());
        assertTrue(device.isAttached());

        connect(device);
        press(device, code);
        step(inbox, state);
        assertTrue(state.wasConnected(index));
        assertEquals("D P -", edges(state, FIRST));
        assertEquals(index, device.getIndex());
    }

    /**
     * Checks that a disconnection and a connection before one step give both edges in that step, and that a detached
     * slot changes its connection without edges.
     */
    @Test
    void testHotPlugWithinOneStep()
    {
        Assumptions.assumeTrue(hasConnection(), "No hot-plug");
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createSlot(inbox, 0);
        final InputState state = state();

        connect(device);
        step(inbox, state);
        assertTrue(device.isConnected());
        assertFalse(state.wasConnected(0));

        device.attach(state);
        disconnect(device);
        connect(device);
        step(inbox, state);
        assertTrue(state.wasDisconnected(0));
        assertTrue(state.wasConnected(0));
        assertTrue(device.isConnected());

        step(inbox, state);
        assertFalse(state.wasDisconnected(0));
        assertFalse(state.wasConnected(0));
    }

    /**
     * Checks that focus loss sets the axes back to {@code 0} at the next step and keeps the pointer position.
     */
    @Test
    void testFocusLostAxesAndPointer()
    {
        Assumptions.assumeTrue(hasAxes() || hasPointer(), "No axis and no pointer");
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);

        if (hasAxes())
        {
            axis(device, GamepadAxis.RIGHT_TRIGGER, 0.5);
        }
        if (hasPointer())
        {
            move(device, getPointerSamples()[0]);
        }
        step(inbox, state);
        focusLost(device);
        step(inbox, state);

        assertEquals(0.0, state.getValue(THROTTLE));
        if (hasPointer())
        {
            assertPointer(state, getPointerSamples()[0], true);
        }
        if (hasAxes())
        {
            axis(device, GamepadAxis.RIGHT_TRIGGER, 0.5);
            step(inbox, state);
            assertEquals(0.5, state.getValue(THROTTLE), getAxisTolerance());
        }
    }

    /**
     * An axis value reaches the state at the step after it arrived; detaching sets it back to 0.
     */
    @Test
    void testAxis()
    {
        Assumptions.assumeTrue(hasAxes(), "No axis");
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);

        axis(device, GamepadAxis.RIGHT_TRIGGER, 0.5);
        assertEquals(0.0, state.getValue(THROTTLE));
        step(inbox, state);
        assertEquals(0.5, state.getValue(THROTTLE), getAxisTolerance());

        axis(device, GamepadAxis.RIGHT_TRIGGER, 0.5);
        step(inbox, state);
        assertEquals(0.5, state.getValue(THROTTLE), getAxisTolerance());

        device.detach();
        state.advance();
        assertEquals(0.0, state.getValue(THROTTLE));
    }

    /**
     * Each sample position reaches the state at the step after it arrived, converted to logical-frame pixels and
     * flagged inside or outside the presented frame.
     */
    @Test
    void testPointerSamples()
    {
        Assumptions.assumeTrue(hasPointer(), "No pointer");
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);

        for (final double[] sample : getPointerSamples())
        {
            move(device, sample);
            step(inbox, state);
            assertPointer(state, sample, sample[INSIDE] > 0.0);
        }
    }

    /**
     * Leaving the surface and detaching keep the last position, flagged outside.
     */
    @Test
    void testPointerExitAndDetach()
    {
        Assumptions.assumeTrue(hasPointer(), "No pointer");
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);
        final double[] sample = getPointerSamples()[0];

        move(device, sample);
        step(inbox, state);
        assertPointer(state, sample, true);
        exit(device);
        step(inbox, state);
        assertPointer(state, sample, false);

        move(device, sample);
        step(inbox, state);
        assertPointer(state, sample, true);
        device.detach();
        state.advance();
        assertPointer(state, sample, false);
    }

    /**
     * Positions posted on another thread while the loop runs zero, one or several steps per iteration: each is seen by
     * a step with both coordinates of the same post, converted at its delivery.
     *
     * @throws InterruptedException If interrupted.
     */
    @Test
    void testPointerOtherThread() throws InterruptedException
    {
        Assumptions.assumeTrue(hasPointer(), "No pointer");
        final double[][] samples = getPointerSamples();
        final InputState state = state();
        final AtomicInteger seen = new AtomicInteger(-1);
        final AtomicReference<AssertionError> failure = new AtomicReference<>();
        final ControllableClock clock = new ControllableClock();
        final GameLoop loop = new GameLoop(new LoopConfig(RATE, LAG_CAP, 1.0, SNAP, INBOX, LoopDriver.UNCAPPED), clock, new Log(), step ->
        {
            state.advance();
            observe(state, samples, seen, failure);
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        });
        final InputDevice device = createDevice(loop.getInbox());
        device.attach(state);
        loop.iterate();
        final Thread producer = new Thread(() -> produceMoves(device, samples, seen, failure));

        producer.start();
        int frame = 0;
        final long end = System.nanoTime() + TIMEOUT;
        while (producer.isAlive() && System.nanoTime() < end)
        {
            clock.advance(STEPS[frame % STEPS.length] * NANOS / RATE);
            loop.iterate();
            frame++;
        }
        producer.join();

        assertNull(failure.get());
        assertEquals((MOVES - 1) % samples.length, seen.get());
    }

    /**
     * Records the sample of pointer {@code 0} seen by a step, or a failure when the position is no sample or mixes two.
     *
     * @param state The state of the step.
     * @param samples The samples.
     * @param seen The index of the sample seen, {@code -1} before any.
     * @param failure The failure, set on a position that is no sample.
     */
    private static void observe(InputState state,
                                double[][] samples,
                                AtomicInteger seen,
                                AtomicReference<AssertionError> failure)
    {
        if (seen.get() >= 0 || state.isPointerInside(0))
        {
            int found = -1;
            for (int i = 0; i < samples.length && found < 0; i++)
            {
                if (Double.compare(samples[i][LOGICAL_X], state.getPointerX(0)) == 0
                    && Double.compare(samples[i][LOGICAL_Y], state.getPointerY(0)) == 0)
                {
                    found = i;
                }
            }
            if (found < 0)
            {
                failure.compareAndSet(null, new AssertionError("Position of no sample: " + state.getPointerX(0)));
            }
            seen.set(found);
        }
    }

    /**
     * Posts the positions of the threaded pointer test, each one once a step saw the previous one.
     *
     * @param device The device.
     * @param samples The samples, posted in turn.
     * @param seen The index of the sample seen by the last step.
     * @param failure The failure, set when a position is not seen in time.
     */
    private void produceMoves(InputDevice device,
                              double[][] samples,
                              AtomicInteger seen,
                              AtomicReference<AssertionError> failure)
    {
        final long end = System.nanoTime() + TIMEOUT;
        for (int i = 0; i < MOVES && failure.get() == null; i++)
        {
            final int index = i % samples.length;
            move(device, samples[index]);
            while (seen.get() != index && failure.get() == null)
            {
                if (System.nanoTime() > end)
                {
                    failure.set(new AssertionError("Position not seen in time: " + i));
                }
                Thread.onSpinWait();
            }
        }
    }

    /**
     * The character of a key is one printable character or none; a code that is no key, a key of the keypad and a key
     * that types nothing have none; an unknown code is refused.
     */
    @Test
    void testKeyCharacter()
    {
        final InputDevice device = createDevice(new InboxSpy());

        for (int i = 0; i < Key.NAMES.length; i++)
        {
            final String character = device.getKeyCharacter(Key.FIRST + i);
            assertTrue(character == null || !character.isBlank(), InputCodes.getName(Key.FIRST + i));
        }
        assertNull(device.getKeyCharacter(Key.LEFT));
        assertNull(device.getKeyCharacter(Key.NUMPAD_1));
        assertNull(device.getKeyCharacter(PointerButton.LEFT));
        assertNull(device.getKeyCharacter(GamepadAxis.LEFT_X));
        assertThrows(IllegalArgumentException.class, () -> device.getKeyCharacter(InputState.NO_CODE));
    }

    /**
     * Every device refuses intensities outside {@code [0, 1]} and durations outside {@code (0, 10]}, and accepts the
     * bounds and a stop, whether it can rumble or not.
     */
    @Test
    void testRumbleArguments()
    {
        final InputDevice device = createDevice(new InboxSpy());
        final double[][] refused =
        {
            {
                -0.1, 0.0, 1.0
            },
            {
                1.1, 0.0, 1.0
            },
            {
                Double.NaN, 0.0, 1.0
            },
            {
                0.0, -0.1, 1.0
            },
            {
                0.0, 1.1, 1.0
            },
            {
                0.0, Double.NaN, 1.0
            },
            {
                0.5, 0.5, 0.0
            },
            {
                0.5, 0.5, -1.0
            },
            {
                0.5, 0.5, InputDevice.MAX_RUMBLE_SECONDS + 0.001
            },
            {
                0.5, 0.5, Double.NaN
            },
            {
                0.5, 0.5, Double.POSITIVE_INFINITY
            }
        };
        for (final double[] arguments : refused)
        {
            assertThrows(IllegalArgumentException.class,
                         () -> device.rumble(arguments[LOW], arguments[HIGH], arguments[SECONDS]),
                         Arrays.toString(arguments));
        }
        device.rumble(0.0, 1.0, InputDevice.MAX_RUMBLE_SECONDS);
        device.rumble(1.0, 0.0, 0.001);
        device.stopRumble();
        device.stopRumble();
    }

    /**
     * A device without motors never rumbles and ignores the requests.
     */
    @Test
    void testNoRumble()
    {
        Assumptions.assumeFalse(hasRumble(), "Motors");
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);
        step(inbox, state);

        assertFalse(device.canRumble());
        device.rumble(1.0, 1.0, 1.0);
        device.stopRumble();
        assertFalse(device.canRumble());
    }

    /**
     * A device with motors rumbles as asked; a new rumble replaces the running one; both intensities at {@code 0} and
     * {@link InputDevice#stopRumble()} stop it.
     */
    @Test
    void testRumble()
    {
        Assumptions.assumeTrue(hasRumble(), "No motor");
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);
        step(inbox, state);

        assertTrue(device.canRumble());
        assertMotors(device, 0.0, 0.0, 0.0);
        device.rumble(0.25, 0.75, 0.5);
        assertMotors(device, 0.25, 0.75, 0.5);
        device.rumble(1.0, 0.0, InputDevice.MAX_RUMBLE_SECONDS);
        assertMotors(device, 1.0, 0.0, InputDevice.MAX_RUMBLE_SECONDS);
        device.stopRumble();
        assertMotors(device, 0.0, 0.0, 0.0);
        device.rumble(0.0, 0.5, 0.2);
        assertMotors(device, 0.0, 0.5, 0.2);
        device.rumble(0.0, 0.0, 0.2);
        assertMotors(device, 0.0, 0.0, 0.0);
    }

    /**
     * Focus loss and detachment stop the rumble; the device still rumbles afterwards.
     */
    @Test
    void testRumbleStopped()
    {
        Assumptions.assumeTrue(hasRumble(), "No motor");
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState state = state();
        device.attach(state);
        step(inbox, state);

        device.rumble(0.5, 0.5, 1.0);
        assertMotors(device, 0.5, 0.5, 1.0);
        focusLost(device);
        step(inbox, state);
        assertMotors(device, 0.0, 0.0, 0.0);

        device.rumble(0.5, 0.5, 1.0);
        assertMotors(device, 0.5, 0.5, 1.0);
        device.detach();
        assertMotors(device, 0.0, 0.0, 0.0);
        assertTrue(device.canRumble());

        final InputState other = state();
        device.attach(state);
        device.share(other);
        device.rumble(0.5, 0.5, 1.0);
        device.detach(state);
        assertMotors(device, 0.5, 0.5, 1.0);
        device.detach(other);
        assertMotors(device, 0.0, 0.0, 0.0);
    }

    /**
     * A device attached to another state stops the rumble the states it leaves asked for; attached to a state it has,
     * alone or shared, it goes on, as it does when the state is refused.
     */
    @Test
    void testRumbleAttachedAgain()
    {
        Assumptions.assumeTrue(hasRumble(), "No motor");
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createDevice(inbox);
        final InputState first = state();
        final InputState second = state();
        device.attach(first);
        step(inbox, first);

        device.rumble(0.5, 0.5, 1.0);
        device.attach(first);
        assertThrows(IllegalArgumentException.class, () -> device.attach(null));
        assertTrue(device.isAttachedTo(first));
        assertMotors(device, 0.5, 0.5, 1.0);
        device.attach(second);
        assertMotors(device, 0.0, 0.0, 0.0);
        assertTrue(device.isAttachedTo(second));
        assertFalse(device.isAttachedTo(first));

        device.share(first);
        device.rumble(0.5, 0.5, 1.0);
        device.attach(second);
        assertMotors(device, 0.5, 0.5, 1.0);
        assertFalse(device.isAttachedTo(first));

        device.share(first);
        device.attach(state());
        assertMotors(device, 0.0, 0.0, 0.0);
        assertFalse(device.isAttachedTo(first));
        assertFalse(device.isAttachedTo(second));
    }

    /**
     * A disconnected slot cannot rumble and ignores the requests; a connected one rumbles until its disconnection.
     */
    @Test
    void testRumbleHotPlug()
    {
        Assumptions.assumeTrue(hasRumble() && hasConnection(), "No motor or no hot-plug");
        final InboxSpy inbox = new InboxSpy();
        final InputDevice device = createSlot(inbox, InputState.DEVICES - 1);
        final InputState state = state();
        device.attach(state);

        assertFalse(device.canRumble());
        device.rumble(0.5, 0.5, 1.0);
        assertMotors(device, 0.0, 0.0, 0.0);

        connect(device);
        step(inbox, state);
        assertTrue(device.canRumble());
        device.rumble(0.5, 0.5, 1.0);
        assertMotors(device, 0.5, 0.5, 1.0);

        disconnect(device);
        step(inbox, state);
        assertFalse(device.canRumble());
        assertMotors(device, 0.0, 0.0, 0.0);
        device.rumble(0.5, 0.5, 1.0);
        assertMotors(device, 0.0, 0.0, 0.0);
    }
}
