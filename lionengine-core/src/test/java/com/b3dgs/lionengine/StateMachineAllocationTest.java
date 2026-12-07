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
package com.b3dgs.lionengine;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Allocation measure of {@link StateMachine}: the start, the update with and without a change, and the request
 * allocate nothing (REQ-FSM-001, REQ-PERF-001, ADR-0030, ADR-0235).
 */
final class StateMachineAllocationTest
{
    /** Measured steps of a round. */
    private static final int STEPS = 10_000;
    /** Steps between two starts. */
    private static final int RUN = 50;
    /** Steps between two requests. */
    private static final int REQUEST = 7;
    /** Seconds in a state before its handler returns the next one. */
    private static final double HOLD = 0.1;
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Allocation tolerance, in bytes, over a measured round. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Creates the test.
     */
    StateMachineAllocationTest()
    {
        super();
    }

    /**
     * Rounds of starts, updates, changes returned by the handlers and requests allocate nothing in steady state,
     * measured by {@link AllocationMeasure}.
     */
    @Test
    void testStartUpdateRequestAllocateNothing()
    {
        final StateHandler<Phase, Counter> cycle = new Cycle();
        final StateMachineBuilder<Phase, Counter> builder = new StateMachineBuilder<>(Phase.class);
        for (final Phase phase : Phase.values())
        {
            builder.handler(phase, cycle);
        }
        final StateMachine<Phase, Counter> machine = builder.allowAll().build();
        final StateTrack<Phase> track = new StateTrack<>();
        final Counter counter = new Counter();

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                if (i % RUN == 0)
                {
                    machine.start(track, counter, Phase.ONE);
                }
                if (i % REQUEST == 0)
                {
                    machine.request(track, track.getState() == Phase.THREE ? Phase.ONE : Phase.THREE);
                }
                machine.update(track, counter, STEP);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(counter.entries > 0);
        assertTrue(counter.exits > 0);
    }

    /**
     * States of the test.
     */
    private enum Phase
    {
        /** First phase. */
        ONE,
        /** Second phase. */
        TWO,
        /** Third phase. */
        THREE
    }

    /**
     * Context of the test: counts the calls.
     */
    private static final class Counter
    {
        /** Entries. */
        private int entries;
        /** Exits. */
        private int exits;

        /**
         * Creates the counter.
         */
        Counter()
        {
            super();
        }
    }

    /**
     * Handler that counts the entries and exits and moves on to the next phase after a while.
     */
    private static final class Cycle implements StateHandler<Phase, Counter>
    {
        /** The phases. */
        private static final Phase[] PHASES = Phase.values();

        /**
         * Creates the handler.
         */
        Cycle()
        {
            super();
        }

        @Override
        public void enter(StateTrack<Phase> track, Counter context)
        {
            context.entries++;
        }

        @Override
        public Phase update(StateTrack<Phase> track, Counter context, double stepSeconds)
        {
            final Phase phase = track.getState();
            final Phase next;
            if (track.getTime() >= HOLD)
            {
                next = PHASES[(phase.ordinal() + 1) % PHASES.length];
            }
            else
            {
                next = phase;
            }
            return next;
        }

        @Override
        public void exit(StateTrack<Phase> track, Counter context)
        {
            context.exits++;
        }
    }
}
