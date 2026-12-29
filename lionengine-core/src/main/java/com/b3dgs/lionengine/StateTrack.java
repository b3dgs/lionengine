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

import java.util.Arrays;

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
 * <p>
 * In a machine with nested states, the state of a track is always one that holds no other: the states that hold it are
 * known by the machine ({@link StateMachine#isIn(StateTrack, Enum)}, {@link StateMachine#getTime(StateTrack, Enum)}).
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
    /** Time in each state that holds the current one, the outermost first, without {@link #pending}. */
    private double[] outerTimes;
    /** Seconds of the last update, not yet added to {@link #outerTimes}. */
    private double pending;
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
        clearOuterTimes(0);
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
     * @param levels The most states that hold another one in the machine, {@code 0} without nested states.
     */
    void begin(S initial, int levels)
    {
        if (levels > 0 && (outerTimes == null || outerTimes.length < levels))
        {
            outerTimes = new double[levels];
        }
        clearOuterTimes(0);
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
     * Advances the time in the current state and in the states that hold it, and clears the entered flag, before an
     * update of the handlers.
     *
     * @param seconds The step.
     */
    void advance(double seconds)
    {
        commit(0.0);
        pending = seconds;
        time += seconds;
        entered = false;
    }

    /**
     * Takes back the last {@link #advance(double)}.
     *
     * @param seconds The time in the current state before it.
     * @param enteredFlag The entered flag before it.
     */
    void takeBack(double seconds, boolean enteredFlag)
    {
        pending = 0.0;
        time = seconds;
        entered = enteredFlag;
    }

    /**
     * Returns the time in a state that holds the current one.
     *
     * @param level The level of the state, {@code 0} for the outermost.
     * @return The time, in seconds.
     */
    double getOuterTime(int level)
    {
        return outerTimes[level] + pending;
    }

    /**
     * Changes the state: the previous state set, the time {@code 0}, the entered flag set.
     *
     * @param next The new state.
     * @param kept The number of states, from the outermost, that hold both the state left and the new one.
     * @param seconds The seconds to add to the time in the states kept.
     */
    void change(S next, int kept, double seconds)
    {
        commit(seconds);
        clearOuterTimes(kept);
        previous = state;
        state = next;
        time = 0.0;
        entered = true;
    }

    /**
     * Adds the seconds of the last update to the time in the states that hold the current one.
     *
     * @param seconds More seconds to add.
     */
    private void commit(double seconds)
    {
        if (outerTimes != null)
        {
            for (int i = 0; i < outerTimes.length; i++)
            {
                outerTimes[i] += pending + seconds;
            }
        }
        pending = 0.0;
    }

    /**
     * Sets to {@code 0} the time in the states that hold the current one.
     *
     * @param first The first level cleared.
     */
    private void clearOuterTimes(int first)
    {
        if (outerTimes != null)
        {
            Arrays.fill(outerTimes, first, outerTimes.length, 0.0);
        }
        pending = 0.0;
    }
}
