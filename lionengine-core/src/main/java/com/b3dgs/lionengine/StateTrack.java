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
 * The state of one object in a {@link StateMachine}: its current and previous states, the time in its current state,
 * a pending request and whether the last call entered its state (REQ-FSM-001, ADR-0230, ADR-0235).
 *
 * <p>
 * A game keeps one track per object, in its own trait, created with the trait and cleared with {@link #clear()} when
 * the trait is recycled; any number of tracks share one {@link StateMachine}. A track is read by the game and by the
 * handlers of its states; only the machine changes it, through {@link StateMachine#start(StateTrack, Object, Enum)},
 * {@link StateMachine#update(StateTrack, Object, double)} and {@link StateMachine#request(StateTrack, Enum)}. A new
 * or cleared track is not started. Runtime thread only; no call allocates.
 * </p>
 *
 * @param <S> The type of the states, an enum.
 * @since 11.0.0
 */
public final class StateTrack<S extends Enum<S>>
{
    /** Current state, {@code null} until started. */
    private S state;
    /** Previous state, {@code null} until the first change after the start. */
    private S previous;
    /** Pending request, {@code null} if none. */
    private S request;
    /** Time in the current state, in seconds. */
    private double time;
    /** Entered flag: the last call of the machine entered the current state. */
    private boolean entered;

    /**
     * Creates a track that is not started.
     */
    public StateTrack()
    {
        super();
    }

    /**
     * Returns the track to its state before the start: no state, no previous state, no request, a time of {@code 0}
     * and the entered flag cleared. Calls no handler.
     */
    public void clear()
    {
        state = null;
        previous = null;
        request = null;
        time = 0.0;
        entered = false;
    }

    /**
     * Returns the current state.
     *
     * @return The current state, {@code null} if the track is not started.
     */
    public S getState()
    {
        return state;
    }

    /**
     * Returns the state before the last change.
     *
     * @return The previous state, {@code null} before the first change after the start.
     */
    public S getPrevious()
    {
        return previous;
    }

    /**
     * Returns the change requested since the last update, applied at the next one.
     *
     * @return The pending request, {@code null} if none.
     */
    public S getRequest()
    {
        return request;
    }

    /**
     * Returns the time spent in the current state: {@code 0} when it is entered, then the sum of the steps of the
     * updates that kept it, this update's included.
     *
     * @return The time in the current state, in seconds, not negative.
     */
    public double getTime()
    {
        return time;
    }

    /**
     * Returns whether the last call of the machine on this track entered the current state: the start, an update that
     * applied a change, not an update that kept the state.
     *
     * @return {@code true} if the current state was entered by the last call.
     */
    public boolean isEntered()
    {
        return entered;
    }

    /**
     * Returns whether the track was started and not cleared since.
     *
     * @return {@code true} if the track has a current state.
     */
    public boolean isStarted()
    {
        return state != null;
    }

    /**
     * Sets the state at the start: no previous state, no request, a time of {@code 0}, the entered flag set.
     *
     * @param initial The initial state.
     */
    void begin(S initial)
    {
        state = initial;
        previous = null;
        request = null;
        time = 0.0;
        entered = true;
    }

    /**
     * Records a request, replacing a pending one.
     *
     * @param next The requested state, {@code null} to take the pending request.
     */
    void setRequest(S next)
    {
        request = next;
    }

    /**
     * Sets the time in the current state and the entered flag, before or after an update of the handler.
     *
     * @param seconds The time in the current state.
     * @param enteredFlag The entered flag.
     */
    void setTime(double seconds, boolean enteredFlag)
    {
        time = seconds;
        entered = enteredFlag;
    }

    /**
     * Changes the state: the previous state set, the time {@code 0}, the entered flag set.
     *
     * @param next The new state.
     */
    void change(S next)
    {
        previous = state;
        state = next;
        time = 0.0;
        entered = true;
    }
}
