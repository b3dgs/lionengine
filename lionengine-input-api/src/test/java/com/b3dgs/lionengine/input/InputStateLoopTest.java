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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.runtime.ControllableClock;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.sun.management.ThreadMXBean;

/**
 * Test {@link InputState} advanced by the update callback of a {@link GameLoop} on a controllable clock, with events
 * posted by a {@link FakeDevice} (REQ-IN-001, REQ-IN-003, REQ-DET-001, ADR-0035, ADR-0040, ADR-0096).
 *
 * <p>
 * Covers 30, 60 and 120 steps per second, iterations running zero, one and several steps, taps inside one step, the
 * same steps for the same events (determinism) and no allocation per step.
 * </p>
 */
final class InputStateLoopTest
{
    /** Nanoseconds per second. */
    private static final long NANOS = 1_000_000_000L;
    /** Lag cap of the loop, in seconds. */
    private static final double LAG_CAP = 0.25;
    /** Snap tolerance of the loop, in seconds. */
    private static final double SNAP = 0.000_25;
    /** Inbox capacity of the loop. */
    private static final int INBOX = 1024;
    /** Bytes tolerated for the allocation measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Digital action bound to space and the gamepad A button. */
    private static final Action JUMP = new Action(0, "jump", ActionKind.DIGITAL);
    /** Bindings of the tests. */
    private static final Bindings BINDINGS = new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                                  .bind(JUMP, GamepadButton.A)
                                                                  .build();

    /** Input state under test. */
    private final InputState input = new InputState(BINDINGS);
    /** State of the action at each step, from {@link InputStateTest#state(InputState, Action)}. */
    private final List<String> steps = new ArrayList<>();
    /** Clock of the loop. */
    private final ControllableClock clock = new ControllableClock();
    /** Loop. */
    private GameLoop loop;
    /** Device posting to the loop's inbox. */
    private FakeDevice device;

    /**
     * Creates the loop, wired as ADR-0040 says: advance the input, then update the scene (here: record the state).
     *
     * @param rate The steps per second.
     */
    private void start(int rate)
    {
        loop = new GameLoop(new LoopConfig(rate, LAG_CAP, 1.0, SNAP, INBOX), clock, new Log(), step ->
        {
            input.advance();
            steps.add(InputStateTest.state(input, JUMP));
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        });
        device = new FakeDevice(loop.getInbox(), input);
        loop.iterate();
    }

    /**
     * Advances the clock by a number of steps, then iterates once.
     *
     * @param rate The steps per second.
     * @param count The number of steps of the frame, 0 or more.
     */
    private void frame(int rate, int count)
    {
        clock.advance(count * NANOS / rate);
        loop.iterate();
    }

    /**
     * An edge is seen by exactly one step: waiting through iterations without a step, and by the first step only of
     * an iteration with several.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testZeroOneSeveralSteps(int rate)
    {
        start(rate);
        device.press(Key.SPACE);
        frame(rate, 0);
        frame(rate, 0);
        assertEquals(List.of(), steps);
        frame(rate, 3);
        assertEquals(List.of("DP", "D", "D"), steps);
        device.release(Key.SPACE);
        frame(rate, 1);
        frame(rate, 2);
        assertEquals(List.of("DP", "D", "D", "R", "-", "-"), steps);
    }

    /**
     * A tap inside one step is seen as pressed and released by one step, whatever the step rate.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testTap(int rate)
    {
        start(rate);
        device.tap(GamepadButton.A);
        frame(rate, 2);
        device.tap(Key.SPACE);
        frame(rate, 0);
        frame(rate, 1);

        assertEquals(List.of("PR", "-", "PR"), steps);
    }

    /**
     * With a display rate unrelated to the step rate, every press and every release is seen by exactly one step.
     *
     * @param rate The steps per second.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        30, 60, 120
    })
    void testEachEdgeOnce(int rate)
    {
        start(rate);
        final int frames = 1000;
        final long frameNanos = NANOS / 75;
        int presses = 0;
        int releases = 0;
        for (int i = 0; i < frames; i++)
        {
            final int phase = i % 10;
            if (phase == 0)
            {
                device.tap(Key.SPACE);
                presses++;
                releases++;
            }
            else if (phase == 3)
            {
                device.press(GamepadButton.A);
                presses++;
            }
            else if (phase == 6)
            {
                device.release(GamepadButton.A);
                releases++;
            }
            clock.advance(frameNanos);
            loop.iterate();
        }
        clock.advance(NANOS);
        loop.iterate();

        assertEquals(presses, count("P"));
        assertEquals(releases, count("R"));
    }

    /**
     * Counts the steps whose state contains a letter.
     *
     * @param letter The letter.
     * @return The number of steps.
     */
    private long count(String letter)
    {
        return steps.stream().filter(s -> s.contains(letter)).count();
    }

    /**
     * The same events at the same times give the same states at the same steps.
     */
    @Test
    void testDeterminism()
    {
        final List<String> first = script();
        final List<String> second = new InputStateLoopTest().script();

        assertEquals(first, second);
        assertTrue(first.contains("PR"));
    }

    /**
     * Plays a fixed script of events and irregular frames.
     *
     * @return The states of every step.
     */
    private List<String> script()
    {
        start(LoopConfig.DEFAULT_UPDATE_RATE);
        final long[] frames =
        {
            NANOS / 50, NANOS / 200, NANOS / 30, NANOS / 1000, NANOS / 60, NANOS / 20
        };
        for (int i = 0; i < 120; i++)
        {
            if (i % 5 == 0)
            {
                device.press(Key.SPACE);
            }
            if (i % 5 == 2 || i % 9 == 0)
            {
                device.release(Key.SPACE);
            }
            if (i % 13 == 0)
            {
                device.tap(GamepadButton.A);
            }
            clock.advance(frames[i % frames.length]);
            loop.iterate();
        }
        return new ArrayList<>(steps);
    }

    /**
     * Posting, delivering and advancing allocate nothing per step.
     */
    @Test
    void testNoAllocation()
    {
        final ThreadMXBean bean = (ThreadMXBean) ManagementFactory.getThreadMXBean();
        final int[] presses = new int[1];
        final InputState state = new InputState(BINDINGS);
        final GameLoop driven = new GameLoop(LoopConfig.DEFAULT, clock, new Log(), step ->
        {
            state.advance();
            if (state.wasPressed(JUMP))
            {
                presses[0]++;
            }
        }, (alpha, delta) ->
        {
            // No rendering in this test.
        });
        final FakeDevice pad = new FakeDevice(driven.getInbox(), state);
        driven.iterate();
        play(driven, pad);

        final long before = bean.getCurrentThreadAllocatedBytes();
        play(driven, pad);
        final long allocated = bean.getCurrentThreadAllocatedBytes() - before;

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(presses[0] > 0);
    }

    /**
     * Plays many frames with presses, releases and taps.
     *
     * @param driven The loop.
     * @param pad The device.
     */
    private void play(GameLoop driven, FakeDevice pad)
    {
        for (int i = 0; i < 10_000; i++)
        {
            if (i % 3 == 0)
            {
                pad.press(Key.SPACE);
            }
            else if (i % 3 == 1)
            {
                pad.release(Key.SPACE);
            }
            else
            {
                pad.tap(GamepadButton.A);
            }
            clock.advance(NANOS / 60);
            driven.iterate();
        }
    }

    /**
     * The fake device refuses invalid arguments and reports a full inbox.
     */
    @Test
    void testFakeDevice()
    {
        final InboxSpy inbox = new InboxSpy(1);
        final FakeDevice full = new FakeDevice(inbox, input);
        full.press(Key.SPACE);

        assertThrows(IllegalStateException.class, () -> full.release(Key.SPACE));
        assertThrows(IllegalArgumentException.class, () -> new FakeDevice(null, input));
        assertThrows(IllegalArgumentException.class, () -> new FakeDevice(inbox, null));
    }
}
