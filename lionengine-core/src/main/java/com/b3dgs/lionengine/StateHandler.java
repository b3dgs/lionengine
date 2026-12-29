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

/**
 * What one state of a {@link StateMachine} does when it is entered, at each update while it stays, and when it is left
 * (REQ-FSM-001, ADR-0230, ADR-0235).
 *
 * <p>
 * A handler is given to {@link StateMachineBuilder#handler(Enum, StateHandler)} for one state and shared by every track
 * of the machine, so it keeps no state of an object: that lives in the context and the track it receives. Each method
 * does nothing by default and {@link #update(StateTrack, Object, double)} keeps the state. The track is read only: a
 * handler that wants a change returns it from {@link #update(StateTrack, Object, double)}, or requests it on the
 * machine, which applies it at the next update. Called on the runtime thread only; an exception thrown by a handler
 * leaves the update.
 * </p>
 *
 * <p>
 * The handler of a state that holds others ({@link StateMachineBuilder#nest(Enum, Enum)}) is entered before them, left
 * after them and updated before them: it does what they share, and a state it returns wins over theirs, which are not
 * updated then (ADR-0588).
 * </p>
 *
 * @param <S> The type of the states, an enum.
 * @param <C> The type of the context given to every call (the world, the traits of the object).
 * @since 11.0.0
 */
public interface StateHandler<S extends Enum<S>, C>
{
    /**
     * Called when the state is entered: by the start, or by an update that applies a change, after the {@link #exit}
     * of the state left. The track already holds the new state, its previous state, a time of {@code 0} and the entered
     * flag. Does nothing by default.
     *
     * @param track The track of the object.
     * @param context The context of the call.
     */
    default void enter(StateTrack<S> track, C context)
    {
        // Nothing by default: a state with no action on its entry.
    }

    /**
     * Called by an update that applies no pending request, once the time in the state has grown by the step: returns
     * the state to have at the end of the update. Returns the current state by default. Returning the state
     * handled stays too, so the handler of a state that holds others may return either.
     *
     * @param track The track of the object, its time already advanced by the step.
     * @param context The context of the call.
     * @param stepSeconds The step of the update, in seconds, finite and not negative.
     * @return The current state ({@link StateTrack#getState()}) to stay, another state to change to it at the end of
     *         the update, never {@code null}.
     */
    default S update(StateTrack<S> track, C context, double stepSeconds)
    {
        return track.getState();
    }

    /**
     * Called when the state is left, before the {@link #enter} of the next one. The track still holds the state left
     * and its time. Does nothing by default.
     *
     * @param track The track of the object.
     * @param context The context of the call.
     */
    default void exit(StateTrack<S> track, C context)
    {
        // Nothing by default: a state with no action when it is left.
    }
}
