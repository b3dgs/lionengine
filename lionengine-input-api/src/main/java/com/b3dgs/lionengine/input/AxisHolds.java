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

/**
 * Half axes an {@link InputState} counts as held codes: those bound to its digital actions, each with its threshold,
 * and the first one pushed in the step, for a key capture (REQ-IN-001, REQ-IN-004, ADR-0472).
 *
 * <p>
 * The value of a half axis is the raw value of the axis times the sign of the half, without dead zone, the largest
 * among the devices. It is held from the threshold on, and released under {@link #RELEASE_RATIO} times the threshold,
 * so that a stick kept at the threshold does not flicker. Runtime thread only; allocates nothing except in
 * {@link #rebind(Bindings, Bindings, int[])}.
 * </p>
 */
final class AxisHolds
{
    /** Part of its threshold under which a held half axis is released. */
    static final double RELEASE_RATIO = 0.8;
    /** Number of halves of an axis. */
    private static final int HALVES = 2;

    /**
     * Tells whether a half axis is held.
     *
     * @param value The value of the half axis, in {@code [0, 1]}.
     * @param threshold The threshold, in {@code (0, 1]}.
     * @param held {@code true} if it was held.
     * @return {@code true} if it is held now.
     */
    private static boolean isHeld(double value, double threshold, boolean held)
    {
        return value >= (held ? threshold * RELEASE_RATIO : threshold);
    }

    /**
     * Creates the table of the bindings held.
     *
     * @param bindings The bindings.
     * @return For each action id, one flag per binding, none held.
     */
    private static boolean[][] createHeld(Bindings bindings)
    {
        final boolean[][] table = new boolean[bindings.getIdLimit()][];
        for (int id = 0; id < table.length; id++)
        {
            table[id] = new boolean[bindings.getAction(id) == null ? 0 : bindings.codesOf(id).length];
        }
        return table;
    }

    /** Raw values of the axes. */
    private final AxisValues axes;
    /** Whether each binding of each action holds it as a half axis, by action id then binding (pending state). */
    private boolean[][] held;
    /** Whether each half axis is pushed, the positive then the negative half of each axis (pending state). */
    private final boolean[] pushed = new boolean[GamepadAxis.NAMES.length * HALVES];
    /** First axis pushed since the last step, {@link InputState#NO_CODE} if none (pending state). */
    private int pendingAxis = InputState.NO_CODE;
    /** Sign of the half of the first axis pushed since the last step, {@code 0} if none (pending state). */
    private int pendingSign;
    /** First axis pushed in the current step, {@link InputState#NO_CODE} if none. */
    private int stepAxis = InputState.NO_CODE;
    /** Sign of the half of the first axis pushed in the current step, {@code 0} if none. */
    private int stepSign;

    /**
     * Creates the holds, none held.
     *
     * @param axes The raw values of the axes.
     * @param bindings The bindings of the state.
     */
    AxisHolds(AxisValues axes, Bindings bindings)
    {
        this.axes = axes;
        held = createHeld(bindings);
    }

    /**
     * Applies a change of the raw value of an axis: holds and releases the digital actions it is bound to.
     *
     * @param state The state whose actions are held and released.
     * @param axis The axis code.
     */
    void update(InputState state, int axis)
    {
        updatePush(axis, 1);
        updatePush(axis, -1);
        final Bindings bindings = state.getBindings();
        final int[] ids = bindings.getActionIds(axis);
        for (int i = 0; i < ids.length; i++)
        {
            final int id = ids[i];
            if (bindings.isDigital(id))
            {
                updateBinding(state, id, bindings.indexOf(id, axis));
            }
        }
    }

    /**
     * Holds or releases a digital action from one of its half axes.
     *
     * @param state The state.
     * @param id The action id.
     * @param index The index of the binding in the action.
     */
    private void updateBinding(InputState state, int id, int index)
    {
        final Bindings bindings = state.getBindings();
        final double value = axes.getPush(bindings.codesOf(id)[index], bindings.signsOf(id)[index]);
        final boolean now = isHeld(value, bindings.limitsOf(id)[index], held[id][index]);
        if (now != held[id][index])
        {
            held[id][index] = now;
            if (now)
            {
                state.hold(id);
            }
            else
            {
                state.free(id);
            }
        }
    }

    /**
     * Follows whether a half axis is pushed, whatever is bound to it.
     *
     * @param axis The axis code.
     * @param sign The sign of the half.
     */
    private void updatePush(int axis, int sign)
    {
        final int half = (axis - GamepadAxis.FIRST) * HALVES + (sign < 0 ? 1 : 0);
        final boolean now = isHeld(axes.getPush(axis, sign), Bindings.DEFAULT_THRESHOLD, pushed[half]);
        if (now && !pushed[half] && pendingAxis == InputState.NO_CODE)
        {
            pendingAxis = axis;
            pendingSign = sign;
        }
        pushed[half] = now;
    }

    /**
     * Follows other bindings: a half axis bound to an action by both tables stays held above its release value, another
     * one is held from its threshold on.
     *
     * @param current The bindings until now.
     * @param next The bindings from now on.
     * @param counts The number of held codes of each action of the next bindings, by id, to which the half axes held
     *            are added.
     */
    void rebind(Bindings current, Bindings next, int[] counts)
    {
        final boolean[][] nextHeld = createHeld(next);
        for (int id = 0; id < nextHeld.length; id++)
        {
            for (int i = 0; i < nextHeld[id].length; i++)
            {
                final int code = next.codesOf(id)[i];
                if (next.isDigital(id) && InputCodes.isAxis(code))
                {
                    final int sign = next.signsOf(id)[i];
                    final boolean before = current.contains(next.getAction(id)) && wasHeld(current, id, code, sign);
                    nextHeld[id][i] = isHeld(axes.getPush(code, sign), next.limitsOf(id)[i], before);
                    counts[id] += nextHeld[id][i] ? 1 : 0;
                }
            }
        }
        held = nextHeld;
    }

    /**
     * Tells whether a half axis holds an action.
     *
     * @param current The current bindings, which declare the action.
     * @param id The action id.
     * @param axis The axis code.
     * @param sign The sign of the half.
     * @return {@code true} if it is bound to the action and held.
     */
    private boolean wasHeld(Bindings current, int id, int axis, int sign)
    {
        final int index = current.indexOf(id, axis);
        return index >= 0 && current.signsOf(id)[index] == sign && held[id][index];
    }

    /**
     * Takes the first axis pushed since the last step as the one of the step.
     */
    void advance()
    {
        stepAxis = pendingAxis;
        stepSign = pendingSign;
        pendingAxis = InputState.NO_CODE;
        pendingSign = 0;
    }

    /**
     * Returns the first axis pushed in the current step.
     *
     * @return The axis code, {@link InputState#NO_CODE} if none.
     */
    int getAxis()
    {
        return stepAxis;
    }

    /**
     * Returns the half of the first axis pushed in the current step.
     *
     * @return {@code 1} or {@code -1}, {@code 0} if no axis was pushed.
     */
    int getSign()
    {
        return stepSign;
    }
}
