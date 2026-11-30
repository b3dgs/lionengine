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

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * The action states of one update step as plain values, to record and replay them (REQ-MP-001, ADR-0024, ADR-0035,
 * ADR-0038, ADR-0099).
 *
 * <p>
 * A frame declares a list of actions (its layout); for each digital action it holds whether the action is down, was
 * pressed and was released, for each analog action its value in {@code [-1, 1]}. {@link
 * InputState#capture(ActionFrame)} fills it from the current step and {@link InputState#advance(ActionFrame)} drives a
 * state from it, when the frame declares the same actions as the bindings of the state (same ids, names and kinds, in
 * any order). A frame starts with every action up and every value at {@code 0}. Mutable and reused: allocates nothing
 * after its creation, so a game keeps a ring of frames for a replay, and {@code multiplayer} quantizes it into its
 * input frames.
 * </p>
 *
 * <p>
 * Not thread-safe: one thread at a time, usually the runtime thread.
 * </p>
 *
 * @since 11.0.0
 */
public final class ActionFrame
{
    /** State bit: the action is down. */
    static final int DOWN = 1;
    /** State bit: the action was pressed. */
    static final int PRESSED = 1 << 1;
    /** State bit: the action was released. */
    static final int RELEASED = 1 << 2;

    /** Actions of the layout, in the given order. */
    private final List<Action> layout;
    /** Actions of the layout by id, {@code null} for an id not declared. */
    private final Action[] actions;
    /** State bits of each action, by id. */
    private final int[] states;
    /** Value of each analog action, by id. */
    private final double[] values;

    /**
     * Creates a frame with every action up and every value at {@code 0}.
     *
     * @param actions The actions of the frame, usually {@link Bindings#getActions()} (never {@code null}, no
     *            {@code null} action, no id declared twice).
     * @throws IllegalArgumentException If {@code actions} is {@code null}, holds {@code null} or declares an id twice.
     */
    public ActionFrame(List<Action> actions)
    {
        if (actions == null)
        {
            throw new IllegalArgumentException("Actions must not be null");
        }
        for (final Action action : actions)
        {
            if (action == null)
            {
                throw new IllegalArgumentException("Action must not be null");
            }
        }
        layout = List.copyOf(actions);
        int limit = 0;
        for (final Action action : layout)
        {
            limit = Math.max(limit, action.id() + 1);
        }
        this.actions = new Action[limit];
        for (final Action action : layout)
        {
            if (this.actions[action.id()] != null)
            {
                throw new IllegalArgumentException("Action id declared twice: " + action);
            }
            this.actions[action.id()] = action;
        }
        states = new int[limit];
        values = new double[limit];
    }

    /**
     * Returns the actions of the frame.
     *
     * @return The actions, in the order given at the creation (unmodifiable).
     */
    public List<Action> getActions()
    {
        return layout;
    }

    /**
     * Checks whether a digital action is down.
     *
     * @param action A digital action of the frame.
     * @return {@code true} if down.
     * @throws IllegalArgumentException If the action is {@code null}, not declared by the frame, or not digital.
     */
    public boolean isDown(Action action)
    {
        return (states[checkKind(action, ActionKind.DIGITAL)] & DOWN) != 0;
    }

    /**
     * Checks whether a digital action was pressed.
     *
     * @param action A digital action of the frame.
     * @return {@code true} if pressed in the step of the frame.
     * @throws IllegalArgumentException If the action is {@code null}, not declared by the frame, or not digital.
     */
    public boolean wasPressed(Action action)
    {
        return (states[checkKind(action, ActionKind.DIGITAL)] & PRESSED) != 0;
    }

    /**
     * Checks whether a digital action was released.
     *
     * @param action A digital action of the frame.
     * @return {@code true} if released in the step of the frame.
     * @throws IllegalArgumentException If the action is {@code null}, not declared by the frame, or not digital.
     */
    public boolean wasReleased(Action action)
    {
        return (states[checkKind(action, ActionKind.DIGITAL)] & RELEASED) != 0;
    }

    /**
     * Returns the value of an analog action.
     *
     * @param action An analog action of the frame.
     * @return The value, in {@code [-1, 1]}.
     * @throws IllegalArgumentException If the action is {@code null}, not declared by the frame, or not analog.
     */
    public double getValue(Action action)
    {
        return values[checkKind(action, ActionKind.ANALOG)];
    }

    /**
     * Sets the state of a digital action, as decoded from a recording or a network input frame. Any combination is
     * accepted: a tap within one step is pressed and released, not down.
     *
     * @param action A digital action of the frame.
     * @param down {@code true} if down.
     * @param pressed {@code true} if pressed in the step.
     * @param released {@code true} if released in the step.
     * @throws IllegalArgumentException If the action is {@code null}, not declared by the frame, or not digital.
     */
    public void setDigital(Action action, boolean down, boolean pressed, boolean released)
    {
        // Boolean.compare(flag, false) is 1 for true and 0 for false: each flag becomes its bit with no branch.
        states[checkKind(action, ActionKind.DIGITAL)] = Boolean.compare(down, false) * DOWN
                                                        | Boolean.compare(pressed, false) * PRESSED
                                                        | Boolean.compare(released, false) * RELEASED;
    }

    /**
     * Sets the value of an analog action, as decoded from a recording or a network input frame.
     *
     * @param action An analog action of the frame.
     * @param value The value, in {@code [-1, 1]}.
     * @throws IllegalArgumentException If the action is {@code null}, not declared by the frame, or not analog, or the
     *             value is out of {@code [-1, 1]} or not a number.
     */
    public void setValue(Action action, double value)
    {
        final int id = checkKind(action, ActionKind.ANALOG);
        values[id] = checkValue(value);
    }

    /**
     * Copies the states and values of another frame of the same actions.
     *
     * @param other The frame to copy (never {@code null}).
     * @throws IllegalArgumentException If {@code other} is {@code null} or declares other actions.
     */
    public void copy(ActionFrame other)
    {
        if (other == null || !Arrays.equals(actions, other.actions))
        {
            throw new IllegalArgumentException("Frame of other actions: " + other);
        }
        System.arraycopy(other.states, 0, states, 0, states.length);
        System.arraycopy(other.values, 0, values, 0, values.length);
    }

    /**
     * Sets every action up and every value to {@code 0}.
     */
    public void clear()
    {
        Arrays.fill(states, 0);
        Arrays.fill(values, 0.0);
    }

    /**
     * Tells whether the frame declares the actions of bindings.
     *
     * @param bindings The bindings.
     * @return {@code true} if the same action for each id.
     */
    boolean matches(Bindings bindings)
    {
        boolean same = bindings.getIdLimit() == actions.length;
        for (int id = 0; id < actions.length && same; id++)
        {
            same = actions[id] == null ? bindings.getAction(id) == null : actions[id].equals(bindings.getAction(id));
        }
        return same;
    }

    /**
     * Returns the state bits by id, shared with {@link InputState}.
     *
     * @return The state bits.
     */
    int[] getStates()
    {
        return states;
    }

    /**
     * Returns the values by id, shared with {@link InputState}.
     *
     * @return The values.
     */
    double[] getValues()
    {
        return values;
    }

    /**
     * Checks an analog value.
     *
     * @param value The value.
     * @return The value.
     * @throws IllegalArgumentException If out of {@code [-1, 1]} or not a number.
     */
    private static double checkValue(double value)
    {
        if (!(value >= -1.0 && value <= 1.0))
        {
            throw new IllegalArgumentException("Value out of [-1, 1]: " + value);
        }
        return value;
    }

    /**
     * Checks that an action is declared by the frame with a kind.
     *
     * @param action The action.
     * @param kind The expected kind.
     * @return The action id.
     * @throws IllegalArgumentException If the action is {@code null}, not declared, or of another kind.
     */
    private int checkKind(Action action, ActionKind kind)
    {
        if (action == null || action.id() >= actions.length || !action.equals(actions[action.id()]))
        {
            throw new IllegalArgumentException("Action not declared by the frame: " + action);
        }
        if (action.kind() != kind)
        {
            throw new IllegalArgumentException("Action not " + kind + ": " + action);
        }
        return action.id();
    }

    @Override
    public boolean equals(Object object)
    {
        return this == object
               || object instanceof final ActionFrame other
                  && Arrays.equals(actions, other.actions)
                  && Arrays.equals(states, other.states)
                  && Arrays.equals(values, other.values);
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(Integer.valueOf(Arrays.hashCode(states)), Integer.valueOf(Arrays.hashCode(values)));
    }

    @Override
    public String toString()
    {
        return "ActionFrame" + layout;
    }
}
