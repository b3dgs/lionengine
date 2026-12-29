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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Tests of the nested states of {@link StateMachine}: the order of the calls, the state that holds others deciding
 * first, the transitions it gives to them, the times, the re-entry and the refusals (REQ-FSM-002, ADR-0588).
 *
 * <p>
 * ALIVE holds CALM and COMBAT, COMBAT holds CHASE then ATTACK; DEAD stands alone.
 * </p>
 */
final class StateMachineNestedTest
{
    /** A step of a quarter of a second, exact in binary. */
    private static final double STEP = 0.25;

    /** Calls made, in order. */
    private final List<String> log = new ArrayList<>();
    /** State returned by the update of a state; the state of the track when absent. */
    private final Map<Mode, Mode> returns = new EnumMap<>(Mode.class);
    /** Track of the tests. */
    private final StateTrack<Mode> track = new StateTrack<>();

    /**
     * Creates the test.
     */
    StateMachineNestedTest()
    {
        super();
    }

    /**
     * Returns the builder of the nested states with a recording handler each, and no transition.
     *
     * @return The builder.
     */
    private static StateMachineBuilder<Mode, StateMachineNestedTest> nested()
    {
        final StateMachineBuilder<Mode, StateMachineNestedTest> builder = new StateMachineBuilder<>(Mode.class);
        for (final Mode mode : Mode.values())
        {
            builder.handler(mode, new Recorder(mode));
        }
        return builder.nest(Mode.COMBAT, Mode.CHASE)
                      .nest(Mode.COMBAT, Mode.ATTACK)
                      .nest(Mode.ALIVE, Mode.CALM)
                      .nest(Mode.ALIVE, Mode.COMBAT);
    }

    /**
     * Returns the calls made since the last time, and forgets them.
     *
     * @return The calls, separated by a comma.
     */
    private String calls()
    {
        final String calls = String.join(", ", log);
        log.clear();
        return calls;
    }

    /**
     * The start enters the first state nested in the one named, the outermost states first, and the object is in each.
     */
    @Test
    void testStart()
    {
        final StateMachine<Mode, StateMachineNestedTest> machine = nested().build();

        machine.start(track, this, Mode.COMBAT);

        assertSame(Mode.CHASE, track.getState());
        assertTrue(track.isEntered());
        assertEquals("+ALIVE, +COMBAT, +CHASE", calls());
        assertTrue(machine.isIn(track, Mode.ALIVE));
        assertTrue(machine.isIn(track, Mode.COMBAT));
        assertTrue(machine.isIn(track, Mode.CHASE));
        assertFalse(machine.isIn(track, Mode.ATTACK));
        assertFalse(machine.isIn(track, Mode.CALM));
        assertFalse(machine.isIn(track, Mode.DEAD));

        machine.start(track, this, Mode.ALIVE);
        assertSame(Mode.CALM, track.getState());
    }

    /**
     * An update runs the handlers from the outermost state; a handler that returns its own state stays.
     */
    @Test
    void testUpdateOrder()
    {
        final StateMachine<Mode, StateMachineNestedTest> machine = nested().build();
        machine.start(track, this, Mode.COMBAT);
        calls();
        returns.put(Mode.COMBAT, Mode.COMBAT);
        returns.put(Mode.CHASE, Mode.CHASE);

        machine.update(track, this, STEP);

        assertEquals("ALIVE, COMBAT, CHASE", calls());
        assertSame(Mode.CHASE, track.getState());
        assertFalse(track.isEntered());
    }

    /**
     * A change returned by a state that holds others wins: those are not updated.
     */
    @Test
    void testOuterDecidesFirst()
    {
        final StateMachine<Mode, StateMachineNestedTest> machine = nested().allowAll().build();
        machine.start(track, this, Mode.COMBAT);
        calls();
        returns.put(Mode.COMBAT, Mode.CALM);
        returns.put(Mode.CHASE, Mode.ATTACK);

        machine.update(track, this, STEP);

        assertEquals("ALIVE, COMBAT, -CHASE, -COMBAT, +CALM", calls());
        assertSame(Mode.CALM, track.getState());
        assertSame(Mode.CHASE, track.getPrevious());
    }

    /**
     * A change leaves and enters only the states that do not hold both ends.
     */
    @Test
    void testChanges()
    {
        final StateMachine<Mode, StateMachineNestedTest> machine = nested().allowAll().build();
        machine.start(track, this, Mode.CALM);
        calls();

        machine.request(track, Mode.COMBAT);
        assertSame(Mode.COMBAT, track.getRequest());
        machine.update(track, this, STEP);
        assertEquals("-CALM, +COMBAT, +CHASE", calls());

        returns.put(Mode.CHASE, Mode.ATTACK);
        machine.update(track, this, STEP);
        assertEquals("ALIVE, COMBAT, CHASE, -CHASE, +ATTACK", calls());

        machine.request(track, Mode.DEAD);
        machine.update(track, this, STEP);
        assertEquals("-ATTACK, -COMBAT, -ALIVE, +DEAD", calls());
        assertSame(Mode.ATTACK, track.getPrevious());

        machine.request(track, Mode.ATTACK);
        machine.update(track, this, STEP);
        assertEquals("-DEAD, +ALIVE, +COMBAT, +ATTACK", calls());
    }

    /**
     * A transition declared from a state is allowed from the states it holds; one to a state that holds others does not
     * allow those by name.
     */
    @Test
    void testTransitions()
    {
        final StateMachine<Mode, StateMachineNestedTest> machine = nested().allow(Mode.ALIVE, Mode.DEAD)
                                                                           .allow(Mode.CALM, Mode.COMBAT)
                                                                           .allow(Mode.COMBAT, Mode.CHASE)
                                                                           .build();

        assertTrue(machine.isAllowed(Mode.CHASE, Mode.DEAD));
        assertTrue(machine.isAllowed(Mode.CALM, Mode.DEAD));
        assertTrue(machine.isAllowed(Mode.CALM, Mode.COMBAT));
        assertFalse(machine.isAllowed(Mode.CALM, Mode.CHASE));
        assertTrue(machine.isAllowed(Mode.ATTACK, Mode.CHASE));
        assertFalse(machine.isAllowed(Mode.CHASE, Mode.CHASE));
        assertFalse(machine.isAllowed(Mode.CHASE, Mode.COMBAT));

        machine.start(track, this, Mode.CALM);
        final IllegalStateException exception = assertThrows(IllegalStateException.class,
                                                             () -> machine.request(track, Mode.CHASE));
        assertEquals("Transition not allowed: CALM -> CHASE", exception.getMessage());
    }

    /**
     * Naming a state the object is in leaves it and enters it again, only when its re-entry is declared, or the change
     * from inside it.
     */
    @Test
    void testReentry()
    {
        assertFalse(nested().allowAll().build().isAllowed(Mode.ATTACK, Mode.COMBAT));
        assertTrue(nested().allow(Mode.ATTACK, Mode.COMBAT).build().isAllowed(Mode.ATTACK, Mode.COMBAT));

        final StateMachine<Mode, StateMachineNestedTest> machine = nested().allowAll()
                                                                           .allow(Mode.COMBAT, Mode.COMBAT)
                                                                           .build();
        machine.start(track, this, Mode.ATTACK);
        machine.update(track, this, STEP);
        calls();

        machine.request(track, Mode.COMBAT);
        machine.update(track, this, STEP);

        assertEquals("-ATTACK, -COMBAT, +COMBAT, +CHASE", calls());
        assertEquals(0.0, machine.getTime(track, Mode.COMBAT));
        assertEquals(0.5, machine.getTime(track, Mode.ALIVE));
    }

    /**
     * The time in a state that holds others goes on over the changes among them, and starts again when it is entered.
     */
    @Test
    void testTimes()
    {
        final StateMachine<Mode, StateMachineNestedTest> machine = nested().allowAll().build();
        machine.start(track, this, Mode.COMBAT);
        machine.update(track, this, STEP);
        machine.update(track, this, STEP);
        assertEquals(0.5, machine.getTime(track, Mode.COMBAT));
        assertEquals(0.5, machine.getTime(track, Mode.CHASE));
        assertEquals(0.0, machine.getTime(track, Mode.CALM));

        returns.put(Mode.CHASE, Mode.ATTACK);
        machine.update(track, this, STEP);
        assertEquals(0.0, machine.getTime(track, Mode.ATTACK));
        assertEquals(0.75, machine.getTime(track, Mode.COMBAT));

        machine.request(track, Mode.CHASE);
        machine.update(track, this, STEP);
        assertEquals(1.0, machine.getTime(track, Mode.COMBAT));

        machine.request(track, Mode.CALM);
        machine.update(track, this, STEP);
        assertEquals(0.0, machine.getTime(track, Mode.COMBAT));
        assertEquals(1.25, machine.getTime(track, Mode.ALIVE));

        machine.request(track, Mode.COMBAT);
        machine.update(track, this, STEP);
        assertEquals(0.0, machine.getTime(track, Mode.COMBAT));

        machine.start(track, this, Mode.COMBAT);
        assertEquals(0.0, machine.getTime(track, Mode.ALIVE));
    }

    /**
     * A change refused takes back the time of the update in every state.
     */
    @Test
    void testRefusedChange()
    {
        final StateMachine<Mode, StateMachineNestedTest> machine = nested().build();
        machine.start(track, this, Mode.COMBAT);
        machine.update(track, this, STEP);
        returns.put(Mode.CHASE, Mode.DEAD);

        final IllegalStateException exception = assertThrows(IllegalStateException.class,
                                                             () -> machine.update(track, this, STEP));

        assertEquals("Transition not allowed: CHASE -> DEAD", exception.getMessage());
        assertSame(Mode.CHASE, track.getState());
        assertEquals(STEP, track.getTime());
        assertEquals(STEP, machine.getTime(track, Mode.COMBAT));
        returns.clear();
        machine.update(track, this, STEP);
        assertEquals(0.5, machine.getTime(track, Mode.ALIVE));
    }

    /**
     * A track goes from a machine without nested states to one with, and back; a cleared track is not started.
     */
    @Test
    void testTrackReused()
    {
        final StateMachine<Mode, StateMachineNestedTest> flat = new StateMachineBuilder<Mode, StateMachineNestedTest>(
            Mode.class).build();
        final StateMachine<Mode, StateMachineNestedTest> machine = nested().build();
        flat.start(track, this, Mode.COMBAT);
        assertSame(Mode.COMBAT, track.getState());
        flat.update(track, this, STEP);
        assertEquals(STEP, flat.getTime(track, Mode.COMBAT));

        machine.start(track, this, Mode.COMBAT);
        machine.update(track, this, STEP);
        assertEquals(STEP, machine.getTime(track, Mode.ALIVE));

        track.clear();
        assertThrows(IllegalStateException.class, () -> machine.isIn(track, Mode.ALIVE));
        assertThrows(IllegalStateException.class, () -> machine.getTime(track, Mode.ALIVE));
        machine.start(track, this, Mode.CALM);
        assertEquals(0.0, machine.getTime(track, Mode.ALIVE));
    }

    /**
     * The refusals of the builder and of the reads.
     */
    @Test
    void testRefusals()
    {
        final StateMachineBuilder<Mode, StateMachineNestedTest> builder = nested();

        assertThrows(IllegalArgumentException.class, () -> builder.nest(null, Mode.DEAD));
        assertThrows(IllegalArgumentException.class, () -> builder.nest(Mode.DEAD, null));
        assertThrows(IllegalArgumentException.class, () -> builder.nest(Mode.DEAD, Mode.CHASE));
        assertThrows(IllegalArgumentException.class, () -> builder.nest(Mode.DEAD, Mode.DEAD));
        assertThrows(IllegalArgumentException.class, () -> builder.nest(Mode.CHASE, Mode.ALIVE));

        final StateMachine<Mode, StateMachineNestedTest> machine = builder.build();
        machine.start(track, this, Mode.ALIVE);
        assertThrows(IllegalArgumentException.class, () -> machine.isIn(null, Mode.ALIVE));
        assertThrows(IllegalArgumentException.class, () -> machine.isIn(track, null));
        assertThrows(IllegalArgumentException.class, () -> machine.getTime(track, null));
    }

    /**
     * Starts, updates and changes among nested states allocate nothing in steady state.
     */
    @Test
    void testAllocatesNothing()
    {
        final StateMachineBuilder<Mode, int[]> builder = new StateMachineBuilder<>(Mode.class);
        final StateHandler<Mode, int[]> counting = new StateHandler<>()
        {
            @Override
            public void enter(StateTrack<Mode> entered, int[] context)
            {
                context[0]++;
            }
        };
        final StateMachine<Mode, int[]> machine = builder.nest(Mode.ALIVE, Mode.CALM)
                                                         .nest(Mode.ALIVE, Mode.COMBAT)
                                                         .nest(Mode.COMBAT, Mode.CHASE)
                                                         .nest(Mode.COMBAT, Mode.ATTACK)
                                                         .handler(Mode.COMBAT, counting)
                                                         .handler(Mode.CHASE, counting)
                                                         .allowAll()
                                                         .build();
        final int[] entries = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 2000; i++)
            {
                machine.start(track, entries, Mode.CALM);
                machine.request(track, Mode.COMBAT);
                machine.update(track, entries, STEP);
                machine.request(track, Mode.ATTACK);
                machine.update(track, entries, STEP);
                machine.update(track, entries, STEP);
                machine.request(track, Mode.DEAD);
                machine.update(track, entries, machine.getTime(track, Mode.COMBAT));
            }
        }, 1024L);

        assertTrue(allocated < 1024L, () -> "Allocated bytes: " + allocated);
        assertTrue(entries[0] > 0);
    }

    /**
     * States of the tests, declared so that a state may come before the ones it holds.
     */
    private enum Mode
    {
        /** Chases, in combat. */
        CHASE,
        /** Holds the calm and the combat. */
        ALIVE,
        /** Calm. */
        CALM,
        /** Holds the chase and the attack. */
        COMBAT,
        /** Attacks, in combat. */
        ATTACK,
        /** Dead. */
        DEAD
    }

    /**
     * Handler recording its calls: the state for an update, after a plus for its entry and a minus for its exit.
     *
     * @param mode The state handled.
     */
    private record Recorder(Mode mode) implements StateHandler<Mode, StateMachineNestedTest>
    {
        @Override
        public void enter(StateTrack<Mode> track, StateMachineNestedTest context)
        {
            context.log.add("+" + mode);
        }

        @Override
        public Mode update(StateTrack<Mode> track, StateMachineNestedTest context, double stepSeconds)
        {
            context.log.add(mode.name());
            return context.returns.getOrDefault(mode, track.getState());
        }

        @Override
        public void exit(StateTrack<Mode> track, StateMachineNestedTest context)
        {
            context.log.add("-" + mode);
        }
    }
}
