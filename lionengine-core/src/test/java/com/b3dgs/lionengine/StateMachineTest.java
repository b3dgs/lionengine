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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link StateMachine}, {@link StateMachineBuilder}, {@link StateHandler} and {@link StateTrack}: the order of
 * the calls, one change per update, the requests, the transitions allowed and refused, and the refused arguments
 * (REQ-FSM-001, ADR-0230, ADR-0235).
 */
final class StateMachineTest
{
    /** A step of a quarter of a second, exact in binary. */
    private static final double STEP = 0.25;

    /**
     * Creates the test.
     */
    StateMachineTest()
    {
        super();
    }

    /**
     * Builds a machine with a recording handler for each state and the transitions IDLE to WALK, IDLE to JUMP, WALK to
     * IDLE and JUMP to IDLE.
     *
     * @return The builder.
     */
    private static StateMachineBuilder<Mode, Script> recording()
    {
        final StateMachineBuilder<Mode, Script> builder = new StateMachineBuilder<>(Mode.class);
        for (final Mode mode : Mode.values())
        {
            builder.handler(mode, new Recorder(mode));
        }
        return builder.allow(Mode.IDLE, Mode.WALK)
                      .allow(Mode.IDLE, Mode.JUMP)
                      .allow(Mode.WALK, Mode.IDLE)
                      .allow(Mode.JUMP, Mode.IDLE);
    }

    /**
     * Creates a script for a machine.
     *
     * @param machine The machine.
     * @return The script.
     */
    private static Script script(StateMachine<Mode, Script> machine)
    {
        final Script script = new Script();
        script.machine = machine;
        return script;
    }

    /**
     * Checks the values of a track.
     *
     * @param track The track.
     * @param state The expected state.
     * @param previous The expected previous state.
     * @param time The expected time in the state.
     * @param entered The expected entered flag.
     */
    private static void assertTrack(StateTrack<Mode> track, Mode state, Mode previous, double time, boolean entered)
    {
        assertSame(state, track.getState());
        assertSame(previous, track.getPrevious());
        assertEquals(time, track.getTime());
        assertEquals(Boolean.valueOf(entered), Boolean.valueOf(track.isEntered()));
    }

    /**
     * The start sets the state, no previous state, a time of 0 and the entered flag, then calls enter.
     */
    @Test
    void testStart()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();

        assertFalse(track.isStarted());
        assertNull(track.getState());

        machine.start(track, script, Mode.IDLE);

        assertTrue(track.isStarted());
        assertTrack(track, Mode.IDLE, null, 0.0, true);
        assertNull(track.getRequest());
        assertEquals(List.of("enter IDLE from null at 0.0 entered true"), script.log);
    }

    /**
     * An update that keeps the state clears the entered flag, adds the step to the time, then calls update with it.
     */
    @Test
    void testStay()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);
        script.log.clear();

        machine.update(track, script, STEP);
        machine.update(track, script, STEP);
        machine.update(track, script, 0.0);

        assertTrack(track, Mode.IDLE, null, 0.5, false);
        assertEquals(List.of("update IDLE at 0.25 step 0.25 entered false",
                             "update IDLE at 0.5 step 0.25 entered false",
                             "update IDLE at 0.5 step 0.0 entered false"),
                     script.log);
    }

    /**
     * A state returned by update is applied at the end of the update: exit of the state left with its time, then enter
     * of the new state with the previous state, a time of 0 and the entered flag.
     */
    @Test
    void testReturnedChange()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);
        machine.update(track, script, STEP);
        script.log.clear();
        script.returns.put(Mode.IDLE, Mode.WALK);

        machine.update(track, script, STEP);

        assertTrack(track, Mode.WALK, Mode.IDLE, 0.0, true);
        assertEquals(List.of("update IDLE at 0.5 step 0.25 entered false",
                             "exit IDLE at 0.5",
                             "enter WALK from IDLE at 0.0 entered true"),
                     script.log);

        script.log.clear();
        machine.update(track, script, STEP);

        assertTrack(track, Mode.WALK, Mode.IDLE, STEP, false);
        assertEquals(List.of("update WALK at 0.25 step 0.25 entered false"), script.log);
    }

    /**
     * A request is applied at the next update, first and alone: no update of the handler runs and the step is not
     * counted in the new state.
     */
    @Test
    void testRequest()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);
        machine.update(track, script, STEP);
        script.log.clear();

        machine.request(track, Mode.WALK);

        assertSame(Mode.WALK, track.getRequest());
        assertTrack(track, Mode.IDLE, null, STEP, false);
        assertTrue(script.log.isEmpty());

        machine.update(track, script, STEP);

        assertNull(track.getRequest());
        assertTrack(track, Mode.WALK, Mode.IDLE, 0.0, true);
        assertEquals(List.of("exit IDLE at 0.25", "enter WALK from IDLE at 0.0 entered true"), script.log);
    }

    /**
     * The last request wins.
     */
    @Test
    void testLastRequestWins()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);

        machine.request(track, Mode.WALK);
        machine.request(track, Mode.JUMP);
        machine.update(track, script, STEP);

        assertTrack(track, Mode.JUMP, Mode.IDLE, 0.0, true);
    }

    /**
     * A request made by an enter handler stays pending for the next update: one change per update.
     */
    @Test
    void testRequestOnEnterWaits()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        script.enterRequests.put(Mode.WALK, Mode.IDLE);
        machine.start(track, script, Mode.IDLE);
        machine.request(track, Mode.WALK);

        machine.update(track, script, STEP);

        assertTrack(track, Mode.WALK, Mode.IDLE, 0.0, true);
        assertSame(Mode.IDLE, track.getRequest());

        machine.update(track, script, STEP);

        assertTrack(track, Mode.IDLE, Mode.WALK, 0.0, true);
        assertNull(track.getRequest());
    }

    /**
     * A request made by an update handler stays pending for the next update, even when the handler also returns a
     * change: that change is applied at the end of the update, the request at the next one.
     */
    @Test
    void testRequestOnUpdateWaits()
    {
        final StateMachine<Mode, Script> machine = recording().allow(Mode.WALK, Mode.JUMP).build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);
        script.updateRequests.put(Mode.IDLE, Mode.JUMP);
        script.returns.put(Mode.IDLE, Mode.WALK);

        machine.update(track, script, STEP);

        assertTrack(track, Mode.WALK, Mode.IDLE, 0.0, true);
        assertSame(Mode.JUMP, track.getRequest());

        machine.update(track, script, STEP);

        assertTrack(track, Mode.JUMP, Mode.WALK, 0.0, true);
    }

    /**
     * A pending request is checked again when it is applied: a change returned by a handler may have come in between.
     * The refusal changes nothing and keeps the request.
     */
    @Test
    void testRequestCheckedWhenApplied()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);
        script.updateRequests.put(Mode.IDLE, Mode.JUMP);
        script.returns.put(Mode.IDLE, Mode.WALK);
        machine.update(track, script, STEP);
        script.log.clear();

        final IllegalStateException exception = assertThrows(IllegalStateException.class,
                                                             () -> machine.update(track, script, STEP));

        assertEquals("Transition not allowed: WALK -> JUMP", exception.getMessage());
        assertTrack(track, Mode.WALK, Mode.IDLE, 0.0, true);
        assertSame(Mode.JUMP, track.getRequest());
        assertTrue(script.log.isEmpty());
    }

    /**
     * Re-entry is allowed only when declared, and leaves and enters the state again; {@link StateMachineBuilder#allowAll()}
     * allows every change between two different states, not re-entry.
     */
    @Test
    void testReentry()
    {
        final StateMachine<Mode, Script> all = new StateMachineBuilder<Mode, Script>(Mode.class).allowAll().build();

        assertTrue(all.isAllowed(Mode.IDLE, Mode.WALK));
        assertTrue(all.isAllowed(Mode.JUMP, Mode.WALK));
        assertFalse(all.isAllowed(Mode.WALK, Mode.WALK));

        final StateMachine<Mode, Script> machine = recording().allow(Mode.JUMP, Mode.JUMP).build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);

        assertThrows(IllegalStateException.class, () -> machine.request(track, Mode.IDLE));

        machine.request(track, Mode.JUMP);
        machine.update(track, script, STEP);
        machine.update(track, script, STEP);
        script.log.clear();
        machine.request(track, Mode.JUMP);
        machine.update(track, script, STEP);

        assertTrack(track, Mode.JUMP, Mode.JUMP, 0.0, true);
        assertEquals(List.of("exit JUMP at 0.25", "enter JUMP from JUMP at 0.0 entered true"), script.log);
    }

    /**
     * A request not allowed from the current state is refused, naming both states, and nothing changes.
     */
    @Test
    void testRefusedRequest()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);
        machine.request(track, Mode.WALK);
        machine.update(track, script, STEP);

        final IllegalStateException exception = assertThrows(IllegalStateException.class,
                                                             () -> machine.request(track, Mode.JUMP));

        assertEquals("Transition not allowed: WALK -> JUMP", exception.getMessage());
        assertNull(track.getRequest());
        assertTrack(track, Mode.WALK, Mode.IDLE, 0.0, true);
    }

    /**
     * A change returned by a handler and not allowed is refused, naming both states: the state, the time and the
     * entered flag are kept, and no exit or enter runs.
     */
    @Test
    void testRefusedReturnedChange()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);
        machine.request(track, Mode.WALK);
        machine.update(track, script, STEP);
        script.returns.put(Mode.WALK, Mode.JUMP);
        script.log.clear();

        final IllegalStateException exception = assertThrows(IllegalStateException.class,
                                                             () -> machine.update(track, script, STEP));

        assertEquals("Transition not allowed: WALK -> JUMP", exception.getMessage());
        assertTrack(track, Mode.WALK, Mode.IDLE, 0.0, true);
        assertEquals(List.of("update WALK at 0.25 step 0.25 entered false"), script.log);
    }

    /**
     * A handler returning {@code null} is refused and nothing changes.
     */
    @Test
    void testNullReturned()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);
        machine.update(track, script, STEP);
        script.returnNull = true;

        final IllegalStateException exception = assertThrows(IllegalStateException.class,
                                                             () -> machine.update(track, script, STEP));

        assertEquals("Transition not allowed: IDLE -> null", exception.getMessage());
        assertTrack(track, Mode.IDLE, null, STEP, false);
    }

    /**
     * A state without a handler does nothing and keeps itself; the default methods of a handler do the same.
     */
    @Test
    void testWithoutHandler()
    {
        final StateHandler<Mode, Script> defaults = new StateHandler<>()
        {
            // The default methods only.
        };
        final StateMachine<Mode, Script> machine = new StateMachineBuilder<Mode, Script>(Mode.class).handler(Mode.WALK,
                                                                                                         defaults)
                                                                                                .allowAll()
                                                                                                .build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);

        machine.update(track, script, STEP);
        machine.update(track, script, STEP);

        assertTrack(track, Mode.IDLE, null, 0.5, false);

        machine.request(track, Mode.WALK);
        machine.update(track, script, STEP);
        machine.update(track, script, STEP);

        assertTrack(track, Mode.WALK, Mode.IDLE, STEP, false);

        machine.request(track, Mode.JUMP);
        machine.update(track, script, STEP);

        assertTrack(track, Mode.JUMP, Mode.WALK, 0.0, true);
        assertTrue(script.log.isEmpty());
    }

    /**
     * Two tracks share one machine and stay independent.
     */
    @Test
    void testSharedMachine()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> first = new StateTrack<>();
        final StateTrack<Mode> second = new StateTrack<>();
        machine.start(first, script, Mode.IDLE);
        machine.start(second, script, Mode.JUMP);

        machine.request(first, Mode.WALK);
        machine.update(first, script, STEP);
        machine.update(second, script, STEP);

        assertTrack(first, Mode.WALK, Mode.IDLE, 0.0, true);
        assertTrack(second, Mode.JUMP, null, STEP, false);
    }

    /**
     * A started track is started again without the exit of its state; a cleared track is no longer started.
     */
    @Test
    void testRestartAndClear()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);
        machine.request(track, Mode.WALK);
        machine.update(track, script, STEP);
        machine.request(track, Mode.IDLE);
        script.log.clear();

        machine.start(track, script, Mode.JUMP);

        assertTrack(track, Mode.JUMP, null, 0.0, true);
        assertNull(track.getRequest());
        assertEquals(List.of("enter JUMP from null at 0.0 entered true"), script.log);

        machine.update(track, script, STEP);
        track.clear();

        assertFalse(track.isStarted());
        assertTrack(track, null, null, 0.0, false);
        assertNull(track.getRequest());
        assertThrows(IllegalStateException.class, () -> machine.update(track, script, STEP));
    }

    /**
     * An exception thrown by a handler leaves the update; the track is as it was at the throw.
     */
    @Test
    void testHandlerThrows()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();
        machine.start(track, script, Mode.IDLE);
        machine.request(track, Mode.WALK);
        script.failOnEnter = true;

        assertThrows(IllegalStateException.class, () -> machine.update(track, script, STEP));
        assertTrack(track, Mode.WALK, Mode.IDLE, 0.0, true);
        assertNull(track.getRequest());
    }

    /**
     * The machine is built from what was declared when {@link StateMachineBuilder#build()} was called.
     */
    @Test
    void testBuilderGoesOn()
    {
        final StateMachineBuilder<Mode, Script> builder = new StateMachineBuilder<>(Mode.class);
        final StateMachine<Mode, Script> before = builder.build();
        final StateMachine<Mode, Script> after = builder.allow(Mode.IDLE, Mode.WALK).build();

        assertFalse(before.isAllowed(Mode.IDLE, Mode.WALK));
        assertTrue(after.isAllowed(Mode.IDLE, Mode.WALK));
        assertFalse(after.isAllowed(Mode.WALK, Mode.IDLE));
    }

    /**
     * The builder refuses a {@code null} type, state, handler or transition state, and a second handler for a state.
     */
    @Test
    void testBuilderRefusals()
    {
        final StateMachineBuilder<Mode, Script> builder = new StateMachineBuilder<>(Mode.class);
        final StateHandler<Mode, Script> handler = new Recorder(Mode.IDLE);
        builder.handler(Mode.IDLE, handler);

        assertThrows(IllegalArgumentException.class, () -> new StateMachineBuilder<Mode, Script>(null));
        assertThrows(IllegalArgumentException.class, () -> builder.handler(null, handler));
        assertThrows(IllegalArgumentException.class, () -> builder.handler(Mode.WALK, null));
        assertThrows(IllegalArgumentException.class, () -> builder.handler(Mode.IDLE, handler));
        assertThrows(IllegalArgumentException.class, () -> builder.allow(null, Mode.IDLE));
        assertThrows(IllegalArgumentException.class, () -> builder.allow(Mode.IDLE, null));
    }

    /**
     * The machine refuses {@code null} arguments, a bad step and a track never started, and the track is unchanged.
     */
    @Test
    void testRefusals()
    {
        final StateMachine<Mode, Script> machine = recording().build();
        final Script script = script(machine);
        final StateTrack<Mode> track = new StateTrack<>();

        assertThrows(IllegalArgumentException.class, () -> machine.start(null, script, Mode.IDLE));
        assertThrows(IllegalArgumentException.class, () -> machine.start(track, null, Mode.IDLE));
        assertThrows(IllegalArgumentException.class, () -> machine.start(track, script, null));
        assertFalse(track.isStarted());
        assertThrows(IllegalStateException.class, () -> machine.update(track, script, STEP));
        assertThrows(IllegalStateException.class, () -> machine.request(track, Mode.WALK));
        assertThrows(IllegalArgumentException.class, () -> machine.update(null, script, STEP));
        assertThrows(IllegalArgumentException.class, () -> machine.request(null, Mode.WALK));
        assertThrows(IllegalArgumentException.class, () -> machine.isAllowed(null, Mode.WALK));
        assertThrows(IllegalArgumentException.class, () -> machine.isAllowed(Mode.WALK, null));

        machine.start(track, script, Mode.IDLE);
        script.log.clear();

        assertThrows(IllegalArgumentException.class, () -> machine.update(track, null, STEP));
        assertThrows(IllegalArgumentException.class, () -> machine.update(track, script, -STEP));
        assertThrows(IllegalArgumentException.class, () -> machine.update(track, script, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> machine.update(track, script, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> machine.request(track, null));
        assertTrack(track, Mode.IDLE, null, 0.0, true);
        assertNull(track.getRequest());
        assertTrue(script.log.isEmpty());
    }

    /**
     * States of the tests.
     */
    private enum Mode
    {
        /** Rest. */
        IDLE,
        /** Walk. */
        WALK,
        /** Jump. */
        JUMP
    }

    /**
     * Context of the tests: the calls made, and what the handlers return and request.
     */
    private static final class Script
    {
        /** Calls made, in order. */
        private final List<String> log = new ArrayList<>();
        /** State returned by the update of a state; the state itself when absent. */
        private final Map<Mode, Mode> returns = new EnumMap<>(Mode.class);
        /** Request made by the enter handler of a state. */
        private final Map<Mode, Mode> enterRequests = new EnumMap<>(Mode.class);
        /** Request made by the update handler of a state. */
        private final Map<Mode, Mode> updateRequests = new EnumMap<>(Mode.class);
        /** The machine, for the requests of the handlers. */
        private StateMachine<Mode, Script> machine;
        /** {@code true} to return {@code null} from every update. */
        private boolean returnNull;
        /** {@code true} to throw from every enter. */
        private boolean failOnEnter;

        /**
         * Creates an empty script.
         */
        Script()
        {
            super();
        }
    }

    /**
     * Handler recording its calls in the script and doing what the script says.
     */
    private static final class Recorder implements StateHandler<Mode, Script>
    {
        /** State handled. */
        private final Mode mode;

        /**
         * Creates the handler.
         *
         * @param mode The state handled.
         */
        Recorder(Mode mode)
        {
            super();

            this.mode = mode;
        }

        @Override
        public void enter(StateTrack<Mode> track, Script context)
        {
            context.log.add("enter " + mode + " from " + track.getPrevious() + " at " + track.getTime()
                            + " entered " + track.isEntered());
            if (context.failOnEnter)
            {
                throw new IllegalStateException("Enter failed");
            }
            final Mode request = context.enterRequests.get(mode);
            if (request != null)
            {
                context.machine.request(track, request);
            }
        }

        @Override
        public Mode update(StateTrack<Mode> track, Script context, double stepSeconds)
        {
            context.log.add("update " + mode + " at " + track.getTime() + " step " + stepSeconds + " entered "
                            + track.isEntered());
            final Mode request = context.updateRequests.get(mode);
            if (request != null)
            {
                context.machine.request(track, request);
            }
            final Mode next;
            if (context.returnNull)
            {
                next = null;
            }
            else
            {
                next = context.returns.getOrDefault(mode, mode);
            }
            return next;
        }

        @Override
        public void exit(StateTrack<Mode> track, Script context)
        {
            context.log.add("exit " + mode + " at " + track.getTime());
        }
    }
}
