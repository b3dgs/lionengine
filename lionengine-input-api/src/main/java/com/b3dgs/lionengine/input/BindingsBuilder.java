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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Builds {@link Bindings} in code: declares the actions and binds input codes to them (REQ-IN-001, REQ-IN-004,
 * ADR-0035, ADR-0096, ADR-0098, ADR-0465, ADR-0472).
 *
 * <p>
 * An action may have several codes and a code may serve several actions. Binding a code declares its action. A digital
 * action takes buttons, and axes ({@link GamepadAxis}), each with a sign that chooses its half and a threshold from
 * which it is held (default {@link Bindings#DEFAULT_THRESHOLD}); an analog action takes buttons, each with a sign
 * ({@code -1} or {@code 1}, the value it gives while held), and axes, each with a sign that inverts it when {@code -1}
 * and a dead zone (default {@link Bindings#DEFAULT_DEAD_ZONE}). Errors are reported at the call that makes them. Not
 * thread-safe; one builder per bindings, usually at startup.
 * </p>
 *
 * <p>
 * A settings menu changes a table by starting from it ({@link #BindingsBuilder(Bindings)}), here to play one action
 * with another key only:
 * </p>
 *
 * <pre>
 * state.setBindings(new BindingsBuilder(state.getBindings()).clear(JUMP).bind(JUMP, code).build());
 * </pre>
 *
 * @since 11.0.0
 */
public final class BindingsBuilder
{
    /** Initial capacity of the codes of an action. */
    private static final int CODES_CAPACITY = 4;

    /** Declared actions, by id, {@code null} where none. */
    private final Action[] actions = new Action[Action.MAX_ID + 1];
    /** Codes of each declared action, by id, the first {@link #counts} entries used. */
    private final int[][] codes = new int[Action.MAX_ID + 1][];
    /** Sign of each code of each declared action, by id, parallel to {@link #codes}. */
    private final int[][] signs = new int[Action.MAX_ID + 1][];
    /**
     * Limit of each code of each declared action, by id, parallel to {@link #codes}: the dead zone of an axis for an
     * analog action, its threshold for a digital one.
     */
    private final double[][] limits = new double[Action.MAX_ID + 1][];
    /** Number of codes of each declared action, by id. */
    private final int[] counts = new int[Action.MAX_ID + 1];
    /** Declared actions, in declaration order. */
    private final List<Action> order = new ArrayList<>();

    /**
     * Creates an empty builder.
     */
    public BindingsBuilder()
    {
        super();
    }

    /**
     * Creates a builder that starts from a table: the same actions in the same order, bound to the same codes with
     * their signs, dead zones and thresholds. The table does not change.
     *
     * @param source The bindings to start from (never {@code null}).
     * @throws IllegalArgumentException If {@code source} is {@code null}.
     */
    public BindingsBuilder(Bindings source)
    {
        if (source == null)
        {
            throw new IllegalArgumentException("Source must not be null");
        }
        final List<Action> declared = source.getActions();
        for (int i = 0; i < declared.size(); i++)
        {
            declare(declared.get(i));
            copy(source, declared.get(i));
        }
    }

    /**
     * Declares an action, bound to no code yet. Declaring the same action again does nothing.
     *
     * @param action The action (never {@code null}).
     * @return This builder.
     * @throws IllegalArgumentException If the action is {@code null}, or another action of the same id or name is
     *             declared.
     */
    public BindingsBuilder declare(Action action)
    {
        if (action == null)
        {
            throw new IllegalArgumentException("Action must not be null");
        }
        final int id = action.id();
        final Action declared = actions[id];
        if (declared == null)
        {
            checkName(action);
            actions[id] = action;
            codes[id] = new int[CODES_CAPACITY];
            signs[id] = new int[CODES_CAPACITY];
            limits[id] = new double[CODES_CAPACITY];
            order.add(action);
        }
        else if (!declared.equals(action))
        {
            throw new IllegalArgumentException("Action id " + id + " already declared by " + declared);
        }
        return this;
    }

    /**
     * Binds codes to an action with the sign {@code 1}, declaring the action if needed: a button holds a digital
     * action, an axis too while it is pushed to its positive half as far as {@link Bindings#DEFAULT_THRESHOLD}; a
     * button gives {@code 1} to an analog action while held, an axis its value with {@link Bindings#DEFAULT_DEAD_ZONE}.
     *
     * @param action The action (never {@code null}).
     * @param codes The input codes, such as {@link Key#SPACE} and {@link GamepadButton#A}, bound in this order; none
     *            only declares the action.
     * @return This builder.
     * @throws IllegalArgumentException If the action cannot be declared ({@link #declare(Action)}), the codes are
     *             {@code null}, or a code is not defined or is already bound to this action; the codes before it are
     *             bound.
     */
    public BindingsBuilder bind(Action action, int... codes)
    {
        return bindAll(action, 1, codes);
    }

    /**
     * Binds codes to an action with the sign {@code -1}, the {@code -} of a bindings file, declaring the action if
     * needed: a button gives {@code -1} to an analog action while held, an axis its value inverted, with
     * {@link Bindings#DEFAULT_DEAD_ZONE}; a stick axis holds a digital action while it is pushed to its negative half,
     * left or up, as far as {@link Bindings#DEFAULT_THRESHOLD}.
     *
     * @param action The action (never {@code null}); a digital one takes stick axes only.
     * @param codes The input codes, such as {@link Key#LEFT} and {@link GamepadButton#DPAD_LEFT}, bound in this order;
     *            none only declares the action.
     * @return This builder.
     * @throws IllegalArgumentException If the action cannot be declared ({@link #declare(Action)}), the codes are
     *             {@code null}, or a code is not defined, is already bound to this action, or is a button or a trigger
     *             and the action digital; the codes before it are bound.
     */
    public BindingsBuilder bindNegative(Action action, int... codes)
    {
        return bindAll(action, -1, codes);
    }

    /**
     * Binds an axis to an analog action with a sign and a dead zone, declaring the action if needed.
     *
     * <p>
     * A stick axis takes the radial dead zone of its stick: below it the magnitude of the stick is {@code 0}, above it
     * the magnitude is rescaled from {@code [deadZone, 1]} to {@code [0, 1]}. A trigger takes it on its own value.
     * </p>
     *
     * @param action The action, analog (never {@code null}).
     * @param axis The axis code, such as {@link GamepadAxis#LEFT_X}.
     * @param sign {@code -1} to invert the axis, or {@code 1}.
     * @param deadZone The dead zone, in {@code [0, 1)}.
     * @return This builder.
     * @throws IllegalArgumentException If the action cannot be declared ({@link #declare(Action)}), is digital, the
     *             code is not an axis or is already bound to this action, the sign is not {@code -1} or {@code 1}, or
     *             the dead zone is outside {@code [0, 1)}.
     */
    public BindingsBuilder bindAxis(Action action, int axis, int sign, double deadZone)
    {
        declare(action);
        InputCodes.checkCode(axis);
        throwIfError(checkDeadZone(action, axis, deadZone));
        throwIfError(checkBinding(action, axis, sign));
        add(action.id(), axis, sign, deadZone);
        return this;
    }

    /**
     * Binds a half of an axis to a digital action with a threshold, declaring the action if needed: "fire with the
     * right trigger", "menu up with the left stick".
     *
     * <p>
     * The action is held, as by a button, from the step the raw value of the axis, without dead zone, reaches the
     * threshold on this half, until it falls under {@code 0.8} times the threshold: a stick kept at the threshold does
     * not flicker.
     * </p>
     *
     * @param action The action, digital (never {@code null}).
     * @param axis The axis code, such as {@link GamepadAxis#RIGHT_TRIGGER}.
     * @param sign The half: {@code 1} for right, down and a trigger, {@code -1} for left and up.
     * @param threshold The threshold, in {@code (0, 1]}.
     * @return This builder.
     * @throws IllegalArgumentException If the action cannot be declared ({@link #declare(Action)}), is analog, the code
     *             is not an axis or is already bound to this action, the sign is not {@code -1} or {@code 1} or is
     *             {@code -1} for a trigger, or the threshold is outside {@code (0, 1]}.
     */
    public BindingsBuilder bindThreshold(Action action, int axis, int sign, double threshold)
    {
        declare(action);
        InputCodes.checkCode(axis);
        throwIfError(checkThreshold(action, axis, threshold));
        throwIfError(checkBinding(action, axis, sign));
        add(action.id(), axis, sign, threshold);
        return this;
    }

    /**
     * Removes the binding of a code to an action, its sign, dead zone and threshold included. Nothing when the code is
     * not bound to the action. The action stays declared.
     *
     * @param action The declared action.
     * @param code The input code.
     * @return This builder.
     * @throws IllegalArgumentException If the action is not declared, or the code not defined.
     */
    public BindingsBuilder unbind(Action action, int code)
    {
        checkDeclared(action);
        InputCodes.checkCode(code);
        final int id = action.id();
        final int index = indexOf(id, code);
        if (index >= 0)
        {
            final int moved = counts[id] - index - 1;
            System.arraycopy(codes[id], index + 1, codes[id], index, moved);
            System.arraycopy(signs[id], index + 1, signs[id], index, moved);
            System.arraycopy(limits[id], index + 1, limits[id], index, moved);
            counts[id]--;
        }
        return this;
    }

    /**
     * Removes every binding of an action, which stays declared.
     *
     * @param action The declared action.
     * @return This builder.
     * @throws IllegalArgumentException If the action is not declared.
     */
    public BindingsBuilder clear(Action action)
    {
        checkDeclared(action);
        counts[action.id()] = 0;
        return this;
    }

    /**
     * Creates the bindings. The builder can be changed and used again afterwards: the bindings keep their own copy.
     *
     * @return The bindings of the declared actions.
     */
    public Bindings build()
    {
        final Action[] byId = new Action[maxId() + 1];
        final int[][] codesById = new int[byId.length][];
        final int[][] signsById = new int[byId.length][];
        final double[][] limitsById = new double[byId.length][];
        for (int i = 0; i < order.size(); i++)
        {
            final int id = order.get(i).id();
            byId[id] = actions[id];
            codesById[id] = Arrays.copyOf(codes[id], counts[id]);
            signsById[id] = Arrays.copyOf(signs[id], counts[id]);
            limitsById[id] = Arrays.copyOf(limits[id], counts[id]);
        }
        return new Bindings(List.copyOf(order), byId, codesById, signsById, limitsById);
    }

    /**
     * Checks whether a code is bound to a declared action.
     *
     * @param action The declared action.
     * @param code The code.
     * @return {@code true} if bound.
     */
    boolean isBound(Action action, int code)
    {
        return indexOf(action.id(), code) >= 0;
    }

    /**
     * Adds to a declared action, bound to no code yet, the bindings it has in a table.
     *
     * @param source The table, which declares the action.
     * @param action The action, declared here.
     */
    void copy(Bindings source, Action action)
    {
        final int id = action.id();
        final int[] bound = source.codesOf(id);
        for (int i = 0; i < bound.length; i++)
        {
            add(id, bound[i], source.signsOf(id)[i], source.limitsOf(id)[i]);
        }
    }

    /**
     * Binds one code to an action with a sign, declaring the action if needed.
     *
     * @param action The action.
     * @param code The input code.
     * @param sign {@code -1} or {@code 1}.
     * @throws IllegalArgumentException If the action cannot be declared, the code is not defined, or the binding is
     *             refused by {@link #checkBinding(Action, int, int)}.
     */
    void bindCode(Action action, int code, int sign)
    {
        declare(action);
        InputCodes.checkCode(code);
        throwIfError(checkBinding(action, code, sign));
        add(action.id(), code, sign, Bindings.getDefaultLimit(action));
    }

    /**
     * Binds codes to an action with a sign.
     *
     * @param action The action.
     * @param sign {@code -1} or {@code 1}.
     * @param list The input codes.
     * @return This builder.
     * @throws IllegalArgumentException If the codes are {@code null} or a binding is refused.
     */
    private BindingsBuilder bindAll(Action action, int sign, int[] list)
    {
        if (list == null)
        {
            throw new IllegalArgumentException("Codes must not be null");
        }
        declare(action);
        for (int i = 0; i < list.length; i++)
        {
            bindCode(action, list[i], sign);
        }
        return this;
    }

    /**
     * Finds a code bound to a declared action.
     *
     * @param id The action id.
     * @param code The code.
     * @return The index of the binding, {@code -1} if none.
     */
    private int indexOf(int id, int code)
    {
        int found = -1;
        for (int i = 0; i < counts[id] && found < 0; i++)
        {
            if (codes[id][i] == code)
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Checks that an action is declared.
     *
     * @param action The action.
     * @throws IllegalArgumentException If {@code null} or not declared here.
     */
    private void checkDeclared(Action action)
    {
        if (action == null || !action.equals(actions[action.id()]))
        {
            throw new IllegalArgumentException("Action not declared in the builder: " + action);
        }
    }

    /**
     * Checks the threshold of a binding.
     *
     * @param action The action.
     * @param code A defined code.
     * @param threshold The threshold.
     * @return The error message, {@code null} if the action is digital, the code an axis and the threshold in
     *         {@code (0, 1]}.
     */
    static String checkThreshold(Action action, int code, double threshold)
    {
        String error = null;
        if (action.kind() != ActionKind.DIGITAL)
        {
            error = Bindings.ERROR_THRESHOLD_ANALOG + action.name();
        }
        else if (!InputCodes.isAxis(code))
        {
            error = Bindings.ERROR_THRESHOLD_BUTTON + InputCodes.getName(code);
        }
        else if (Double.isNaN(threshold) || threshold <= 0.0 || threshold > 1.0)
        {
            error = Bindings.ERROR_THRESHOLD + threshold;
        }
        return error;
    }

    /**
     * Checks the dead zone of a binding.
     *
     * @param action The action.
     * @param code A defined code.
     * @param deadZone The dead zone.
     * @return The error message, {@code null} if the action is analog, the code an axis and the dead zone in
     *         {@code [0, 1)}.
     */
    static String checkDeadZone(Action action, int code, double deadZone)
    {
        String error = null;
        if (action.kind() != ActionKind.ANALOG)
        {
            error = Bindings.ERROR_DEAD_ZONE_DIGITAL + action.name();
        }
        else if (!InputCodes.isAxis(code))
        {
            error = Bindings.ERROR_DEAD_ZONE_BUTTON + InputCodes.getName(code);
        }
        else if (Double.isNaN(deadZone) || deadZone < 0.0 || deadZone >= 1.0)
        {
            error = Bindings.ERROR_DEAD_ZONE + deadZone;
        }
        return error;
    }

    /**
     * Checks a binding of a defined code to a declared action.
     *
     * @param action The declared action.
     * @param code A defined code.
     * @param sign The sign.
     * @return The error message, {@code null} if the binding is valid: the sign is {@code -1} or {@code 1}, {@code -1}
     *         for a digital action only on a stick axis, and the code not yet bound to the action.
     */
    String checkBinding(Action action, int code, int sign)
    {
        String error = null;
        if (sign != 1 && sign != -1)
        {
            error = Bindings.ERROR_SIGN + sign;
        }
        else if (action.kind() == ActionKind.DIGITAL && sign < 0 && !InputCodes.isAxis(code))
        {
            error = Bindings.ERROR_SIGN_DIGITAL + action.name();
        }
        else if (action.kind() == ActionKind.DIGITAL && sign < 0 && !InputCodes.isStick(code))
        {
            error = Bindings.ERROR_SIGN_TRIGGER + InputCodes.getName(code);
        }
        else if (isBound(action, code))
        {
            error = Bindings.ERROR_DUPLICATE + InputCodes.getName(code);
        }
        return error;
    }

    /**
     * Throws an error message, if any.
     *
     * @param error The message, {@code null} if none.
     * @throws IllegalArgumentException If {@code error} is not {@code null}.
     */
    private static void throwIfError(String error)
    {
        if (error != null)
        {
            throw new IllegalArgumentException(error);
        }
    }

    /**
     * Adds a checked binding to a declared action, growing its tables if needed.
     *
     * @param id The action id.
     * @param code The code.
     * @param sign The sign.
     * @param limit The dead zone or the threshold.
     */
    private void add(int id, int code, int sign, double limit)
    {
        if (counts[id] == codes[id].length)
        {
            final int length = counts[id] * 2;
            codes[id] = Arrays.copyOf(codes[id], length);
            signs[id] = Arrays.copyOf(signs[id], length);
            limits[id] = Arrays.copyOf(limits[id], length);
        }
        codes[id][counts[id]] = code;
        signs[id][counts[id]] = sign;
        limits[id][counts[id]] = limit;
        counts[id]++;
    }

    /**
     * Checks that no other declared action has the name of an action.
     *
     * @param action The action to declare.
     * @throws IllegalArgumentException If the name is taken.
     */
    private void checkName(Action action)
    {
        for (int i = 0; i < order.size(); i++)
        {
            if (order.get(i).name().equals(action.name()))
            {
                throw new IllegalArgumentException("Action name already declared: " + action.name());
            }
        }
    }

    /**
     * Returns the largest declared id.
     *
     * @return The largest id, {@code -1} if no action is declared.
     */
    private int maxId()
    {
        int max = -1;
        for (int i = 0; i < order.size(); i++)
        {
            max = Math.max(max, order.get(i).id());
        }
        return max;
    }
}
