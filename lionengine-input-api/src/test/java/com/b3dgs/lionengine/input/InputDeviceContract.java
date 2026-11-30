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

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * Contract suite of {@link InputDevice} (REQ-IN-002, REQ-IN-003, REQ-IN-005, ADR-0035, ADR-0040, ADR-0045, ADR-0097).
 *
 * <p>
 * Published in the {@code input-api} test JAR: every device binds it by extending this class, creating a device on
 * an inbox and emitting its platform events for engine codes, on the calling thread, as its platform thread would.
 * The suite checks the routing to the attached state, key repeat, taps, detachment, the change of state and the
 * hand-off from another thread, where each press must be seen by exactly one update step.
 * </p>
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

    /**
     * Creates a device, detached, posting to an inbox.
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
     * Creates a state with the two codes bound to two actions.
     *
     * @return The state.
     */
    private InputState state()
    {
        final int[] codes = getCodes();
        return new InputState(new BindingsBuilder().bind(FIRST, codes[0]).bind(SECOND, codes[1]).build());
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

        press(device, code);
        press(device, code);
        press(device, code);
        assertEquals(1, inbox.getPosted().size());
        step(inbox, state);
        assertEquals("D P -", edges(state, SECOND));

        press(device, code);
        step(inbox, state);
        assertEquals("D - -", edges(state, SECOND));
        assertEquals(1, inbox.getPosted().size());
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
        final GameLoop loop = new GameLoop(new LoopConfig(RATE, LAG_CAP, 1.0, SNAP, INBOX), clock, new Log(), step ->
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
}
