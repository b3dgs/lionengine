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

import java.util.Map;

/**
 * An immutable state machine over the constants of an enum, shared by the objects of a kind, each holding its own
 * {@link StateTrack} (REQ-FSM-001, ADR-0230, ADR-0235).
 *
 * <p>
 * A machine is built once per kind of object by a {@link StateMachineBuilder}: the {@link StateHandler} of each state
 * and the allowed transitions. The game starts the track of each object with
 * {@link #start(StateTrack, Object, Enum)}, then calls {@link #update(StateTrack, Object, double)} once per step, in
 * a system of its decision band; a listener or another system asks for a change with
 * {@link #request(StateTrack, Enum)}. An update makes at most one change:
 * </p>
 *
 * <ol>
 * <li>a request is pending: it is taken and applied, and no handler update runs;</li>
 * <li>otherwise the entered flag is cleared, the time in the state grows by the step and the handler's
 * {@link StateHandler#update(StateTrack, Object, double)} returns the state to have, a change being applied at the
 * end of the update.</li>
 * </ol>
 *
 * <p>
 * A change calls {@link StateHandler#exit(StateTrack, Object)} of the state left, then sets the previous state, the
 * new state, a time of {@code 0} and the entered flag, then calls {@link StateHandler#enter(StateTrack, Object)} of
 * the new state. A request made by a handler during a change or an update stays pending for the next update; the last
 * request wins. A change the machine does not allow from the current state, whether requested or returned by a
 * handler, throws {@link IllegalStateException} naming both states and changes nothing: a request is checked when it
 * is made and again when it is applied, since a change returned by a handler may come in between. A handler that
 * throws leaves the update with the track as it was at the throw.
 * </p>
 *
 * <p>
 * States may be nested ({@link StateMachineBuilder#nest(Enum, Enum)}, ADR-0588). The state of a track is then always
 * one that holds no other, and the object is in the states that hold it too ({@link #isIn(StateTrack, Enum)}). An
 * update runs the handlers from the outermost state to the state of the track and stops at the first one that returns a
 * change: a state that holds others decides before them. A change exits the states left from the innermost to the
 * outermost, then enters the new ones from the outermost to the innermost; a state that holds both the state left and
 * the state named is neither left nor entered. Naming a state that holds others enters the first one nested in it, and
 * naming one the object is in leaves it and enters it again.
 * </p>
 *
 * <p>
 * The machine holds no state of an object and may be shared by any number of tracks. Runtime thread only, with its
 * tracks; {@link #start(StateTrack, Object, Enum)}, {@link #update(StateTrack, Object, double)} and
 * {@link #request(StateTrack, Enum)} allocate nothing, but for the first start of a track in a machine with nested
 * states, which makes room for the times in the states that hold others.
 * </p>
 *
 * @param <S> The type of the states, an enum.
 * @param <C> The type of the context given to every call of a handler (the world, the traits of the object).
 * @since 11.0.0
 */
public final class StateMachine<S extends Enum<S>, C>
{
    /** Message of a transition not allowed. */
    private static final String ERROR_TRANSITION = "Transition not allowed: ";
    /** Separator of the two states of a transition in a message. */
    private static final String ARROW = " -> ";
    /** Name of the argument in the message of a check. */
    private static final String TRACK_NAME = "Track";
    /** Name of the argument in the message of a check. */
    private static final String STATE_NAME = "State";
    /** Name of the argument in the message of a check. */
    private static final String CONTEXT_NAME = "Context";

    /** Number of states. */
    private final int count;
    /** Handlers by state; a state without one does nothing and keeps itself. */
    private final Map<S, StateHandler<S, C>> handlers;
    /** Nested states. */
    private final StateTree<S> tree;
    /** Allowed transitions, {@code from.ordinal() * count + to.ordinal()}. */
    private final boolean[] allowed;

    /**
     * Creates a machine; built by {@link StateMachineBuilder#build()}.
     *
     * @param handlers The handlers by state, owned by the machine.
     * @param tree The nested states; its size is the number of states.
     * @param allowed The allowed transitions, owned by the machine.
     */
    StateMachine(Map<S, StateHandler<S, C>> handlers, StateTree<S> tree, boolean[] allowed)
    {
        super();

        count = tree.size();
        this.handlers = handlers;
        this.tree = tree;
        this.allowed = allowed;
    }

    /**
     * Checks that a track is started.
     *
     * @param track The track.
     * @throws IllegalArgumentException If the track is {@code null}.
     * @throws IllegalStateException If the track is not started.
     */
    private static void checkStarted(StateTrack<?> track)
    {
        Checks.notNull(track, TRACK_NAME);
        if (!track.isStarted())
        {
            throw new IllegalStateException("Track is not started");
        }
    }

    /**
     * Starts a track in a state: sets the state, clears the previous state, the time and the request, sets the
     * entered flag, then calls {@link StateHandler#enter(StateTrack, Object)} of the state. A track already started is
     * started again, its state left without {@link StateHandler#exit(StateTrack, Object)}. With nested states, the
     * states that hold the state are entered before it. Allocates nothing, but for the first start of a track in a
     * machine with nested states.
     *
     * @param track The track of the object, not {@code null}.
     * @param context The context given to the handler, not {@code null}.
     * @param initial The initial state, not {@code null}; the first state nested in it is entered if it holds others.
     * @throws IllegalArgumentException If an argument is {@code null}; the track is then unchanged.
     */
    public void start(StateTrack<S> track, C context, S initial)
    {
        Checks.notNull(track, TRACK_NAME);
        Checks.notNull(context, CONTEXT_NAME);
        Checks.notNull(initial, "Initial state");
        final S entered = tree.getEntered(initial);
        track.begin(entered, tree.getDepth());
        enter(track, context, entered, null);
    }

    /**
     * Updates a track once per step: applies the pending request if any, otherwise advances the time in the state and
     * applies the state returned by the handler (see the class description). Allocates nothing.
     *
     * @param track The track of the object, started.
     * @param context The context given to the handlers, not {@code null}.
     * @param stepSeconds The step, in seconds, finite and not negative.
     * @throws IllegalArgumentException If the track or the context is {@code null}, or the step is {@code NaN},
     *             infinite or negative; the track is then unchanged.
     * @throws IllegalStateException If the track is not started, or the change to apply is not allowed from the
     *             current state or is a {@code null} state returned by a handler; the track is then unchanged.
     */
    public void update(StateTrack<S> track, C context, double stepSeconds)
    {
        checkStarted(track);
        Checks.notNull(context, CONTEXT_NAME);
        Checks.notNegative(stepSeconds, "Step");
        final S request = track.getRequest();
        if (request == null)
        {
            advance(track, context, stepSeconds);
        }
        else
        {
            checkAllowed(track.getState(), request);
            track.setRequest(null);
            change(track, context, request, stepSeconds);
        }
    }

    /**
     * Requests a change of state, applied at the next update of the track; replaces a pending request. Allocates
     * nothing.
     *
     * @param track The track of the object, started.
     * @param next The state to change to, not {@code null}.
     * @throws IllegalArgumentException If the track or the state is {@code null}; the track is then unchanged.
     * @throws IllegalStateException If the track is not started, or the change is not allowed from its current state;
     *             the track is then unchanged.
     */
    public void request(StateTrack<S> track, S next)
    {
        checkStarted(track);
        Checks.notNull(next, "Requested state");
        checkAllowed(track.getState(), next);
        track.setRequest(next);
    }

    /**
     * Returns whether an object is in a state: the state of its track, or one that holds it.
     *
     * @param track The track of the object, started.
     * @param state The state, not {@code null}.
     * @return {@code true} if the object is in the state.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the track is not started.
     */
    public boolean isIn(StateTrack<S> track, S state)
    {
        checkStarted(track);
        return tree.holds(Checks.notNull(state, STATE_NAME), track.getState());
    }

    /**
     * Returns the time spent in a state the object is in: since the state was entered, whatever the changes among the
     * states it holds. It grows at each update that keeps the state, also when a request is applied.
     *
     * @param track The track of the object, started by this machine.
     * @param state The state, not {@code null}.
     * @return The time in the state, in seconds: {@link StateTrack#getTime()} for the state of the track, {@code 0} for
     *         a state the object is not in.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the track is not started.
     */
    public double getTime(StateTrack<S> track, S state)
    {
        final double time;
        if (!isIn(track, state))
        {
            time = 0.0;
        }
        else if (state.equals(track.getState()))
        {
            time = track.getTime();
        }
        else
        {
            time = track.getOuterTime(tree.getLevel(state));
        }
        return time;
    }

    /**
     * Returns whether the machine allows a change from a state to another, or the re-entry of a state when both are
     * the same. A transition declared from a state that holds {@code from} counts.
     *
     * @param from The state left, not {@code null}.
     * @param to The state entered, not {@code null}.
     * @return {@code true} if the transition was declared.
     * @throws IllegalArgumentException If a state is {@code null}.
     */
    public boolean isAllowed(S from, S to)
    {
        if (from == null || to == null)
        {
            throw new IllegalArgumentException("Transition states must not be null: " + from + ARROW + to);
        }
        return allowed[from.ordinal() * count + to.ordinal()];
    }

    /**
     * Advances the time in the state and runs the updates of the handlers, then applies the state returned.
     *
     * @param track The track, started.
     * @param context The context.
     * @param stepSeconds The step, in seconds.
     * @throws IllegalStateException If the handler returns {@code null} or a change not allowed; the time and the
     *             entered flag are then restored.
     */
    private void advance(StateTrack<S> track, C context, double stepSeconds)
    {
        final double time = track.getTime();
        final boolean entered = track.isEntered();
        track.advance(stepSeconds);
        final S current = track.getState();
        final S next = update(track, context, stepSeconds, current);
        if (next != current)
        {
            applyReturned(track, context, next, time, entered);
        }
    }

    /**
     * Runs the updates of the handlers of the states that hold a state, the outermost first, then its own, until one
     * returns a change.
     *
     * @param track The track, started, its time advanced.
     * @param context The context.
     * @param stepSeconds The step, in seconds.
     * @param state The state.
     * @return The state returned by the last handler run, the current one to stay.
     */
    private S update(StateTrack<S> track, C context, double stepSeconds, S state)
    {
        final S current = track.getState();
        final S parent = tree.getParent(state);
        S next = current;
        if (parent != null)
        {
            next = update(track, context, stepSeconds, parent);
        }
        final StateHandler<S, C> handler = handlers.get(state);
        if (current.equals(next) && handler != null)
        {
            next = handler.update(track, context, stepSeconds);
            if (state.equals(next))
            {
                next = current;
            }
        }
        return next;
    }

    /**
     * Applies the state returned by a handler's update, different from the current one.
     *
     * @param track The track, started, its time advanced.
     * @param context The context.
     * @param next The state returned by the handler.
     * @param time The time in the state before the update, restored on a refusal.
     * @param entered The entered flag before the update, restored on a refusal.
     * @throws IllegalStateException If the state is {@code null} or the change is not allowed.
     */
    private void applyReturned(StateTrack<S> track, C context, S next, double time, boolean entered)
    {
        final S current = track.getState();
        if (next == null || !allowed[current.ordinal() * count + next.ordinal()])
        {
            track.takeBack(time, entered);
            throw new IllegalStateException(ERROR_TRANSITION + current + ARROW + next);
        }
        change(track, context, next, 0.0);
    }

    /**
     * Applies a change: the exit of the states left, the new state set, the entry of the new states.
     *
     * @param track The track, started.
     * @param context The context.
     * @param next The state named by the change, allowed from the current one.
     * @param keptSeconds The seconds to add to the time in the states that are neither left nor entered.
     */
    private void change(StateTrack<S> track, C context, S next, double keptSeconds)
    {
        final S kept = tree.getKept(track.getState(), next);
        S left = track.getState();
        while (left != kept)
        {
            final StateHandler<S, C> handler = handlers.get(left);
            if (handler != null)
            {
                handler.exit(track, context);
            }
            left = tree.getParent(left);
        }
        final S entered = tree.getEntered(next);
        track.change(entered, kept == null ? 0 : tree.getLevel(kept) + 1, keptSeconds);
        enter(track, context, entered, kept);
    }

    /**
     * Calls the entry of a state and, before it, of the states that hold it, the outermost first.
     *
     * @param track The track, in its new state.
     * @param context The context.
     * @param state The state entered.
     * @param kept The state that holds it and is not entered, {@code null} if none.
     */
    private void enter(StateTrack<S> track, C context, S state, S kept)
    {
        final S parent = tree.getParent(state);
        if (parent != kept)
        {
            enter(track, context, parent, kept);
        }
        final StateHandler<S, C> handler = handlers.get(state);
        if (handler != null)
        {
            handler.enter(track, context);
        }
    }

    /**
     * Checks that a change is allowed.
     *
     * @param from The current state.
     * @param to The state to change to.
     * @throws IllegalStateException If the change is not allowed.
     */
    private void checkAllowed(S from, S to)
    {
        if (!allowed[from.ordinal() * count + to.ordinal()])
        {
            throw new IllegalStateException(ERROR_TRANSITION + from + ARROW + to);
        }
    }
}
