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
 * Action state seen by the update steps, with per-step edges (REQ-IN-001, REQ-IN-003, ADR-0035, ADR-0040, ADR-0096).
 *
 * <p>
 * Raw input reaches it on the runtime thread: an adapter posts {@link com.b3dgs.lionengine.InboxEvent}s to the loop's
 * inbox, and their {@code deliver()} calls {@link #press(int)} and {@link #release(int)} with engine codes. These
 * calls change a pending state only. The loop's update callback calls {@link #advance()} once per update step, before
 * the scene update: the step then reads {@link #isDown(Action)}, {@link #wasPressed(Action)} and
 * {@link #wasReleased(Action)}, which stay constant until the next {@link #advance()}.
 * </p>
 *
 * <p>
 * Edges: an action is pressed when it goes from no held code to one held code, released when its last held code is
 * released. An edge belongs to exactly one step, the first {@link #advance()} after it arrived: when an iteration runs
 * no step it waits, when it runs several only the first sees it. A press and a release before the same step make
 * {@link #wasPressed(Action)} and {@link #wasReleased(Action)} both {@code true} in that step, {@link #isDown(Action)}
 * {@code false}: a short tap is never lost. A press of a held code (key repeat) and a release of a code that is not
 * held are ignored.
 * </p>
 *
 * <p>
 * Runtime thread only; allocates nothing except in {@link #setBindings(Bindings)}.
 * </p>
 *
 * @since 11.0.0
 */
public final class InputState
{
    /** Error start: action not declared in the bindings. */
    static final String ERROR_UNDECLARED = "Action not declared in the bindings: ";
    /** Error start: action not digital. */
    static final String ERROR_NOT_DIGITAL = "Action not digital: ";

    /** State bit: the action is down in the current step. */
    private static final int DOWN = 1;
    /** State bit: the action was pressed in the current step. */
    private static final int PRESSED = 1 << 1;
    /** State bit: the action was released in the current step. */
    private static final int RELEASED = 1 << 2;
    /** Pending bit: the action was pressed since the last step. */
    private static final int PENDING_PRESSED = 1 << 3;
    /** Pending bit: the action was released since the last step. */
    private static final int PENDING_RELEASED = 1 << 4;

    /**
     * Checks bindings.
     *
     * @param bindings The bindings.
     * @return The bindings.
     * @throws IllegalArgumentException If {@code null}.
     */
    private static Bindings check(Bindings bindings)
    {
        if (bindings == null)
        {
            throw new IllegalArgumentException("Bindings must not be null");
        }
        return bindings;
    }

    /** Whether each code is held, by code (pending state). */
    private final boolean[] held = new boolean[InputCodes.LIMIT];
    /** Current bindings. */
    private Bindings bindings;
    /** Number of held codes of each action, by id (pending state). */
    private int[] heldCount;
    /** State bits of each action, by id: {@link #DOWN}, {@link #PRESSED}, {@link #RELEASED} and the pending edges. */
    private int[] flags;

    /**
     * Creates a state with no code held and no action down.
     *
     * @param bindings The bindings (never {@code null}).
     * @throws IllegalArgumentException If {@code bindings} is {@code null}.
     */
    public InputState(Bindings bindings)
    {
        this.bindings = check(bindings);
        heldCount = new int[bindings.getIdLimit()];
        flags = new int[bindings.getIdLimit()];
    }

    /**
     * Returns the current bindings.
     *
     * @return The bindings.
     */
    public Bindings getBindings()
    {
        return bindings;
    }

    /**
     * Replaces the bindings (rebinding), keeping the held codes.
     *
     * <p>
     * The pending state of each action is derived again from the held codes. An action declared by both bindings (same
     * id and equal value) keeps its pending edges and its state in the current step, and gets a pressed or released
     * edge at the next step if the new codes change whether it is held. An action new to these bindings starts up in
     * the current step and gets a pressed edge at the next step if one of its codes is held. Allocates the per-action
     * tables.
     * </p>
     *
     * @param bindings The new bindings (never {@code null}).
     * @throws IllegalArgumentException If {@code bindings} is {@code null}.
     */
    public void setBindings(Bindings bindings)
    {
        final Bindings next = check(bindings);
        final int[] counts = countHeld(next);
        final int[] nextFlags = new int[counts.length];
        for (int id = 0; id < counts.length; id++)
        {
            final Action action = next.getAction(id);
            boolean wasHeld = false;
            if (action != null && this.bindings.contains(action))
            {
                wasHeld = heldCount[id] > 0;
                nextFlags[id] = flags[id];
            }
            final boolean isHeld = counts[id] > 0;
            if (isHeld && !wasHeld)
            {
                nextFlags[id] |= PENDING_PRESSED;
            }
            else if (!isHeld && wasHeld)
            {
                nextFlags[id] |= PENDING_RELEASED;
            }
        }
        this.bindings = next;
        heldCount = counts;
        flags = nextFlags;
    }

    /**
     * Applies the press of a code to the pending state. Runtime thread, from an inbox event.
     *
     * @param code The input code, such as {@link Key#SPACE}.
     * @throws IllegalArgumentException If the code is not defined.
     */
    public void press(int code)
    {
        InputCodes.checkCode(code);
        if (!held[code])
        {
            held[code] = true;
            final int[] ids = bindings.getActionIds(code);
            for (int i = 0; i < ids.length; i++)
            {
                final int id = ids[i];
                if (heldCount[id] == 0)
                {
                    flags[id] |= PENDING_PRESSED;
                }
                heldCount[id]++;
            }
        }
    }

    /**
     * Applies the release of a code to the pending state. Runtime thread, from an inbox event.
     *
     * @param code The input code, such as {@link Key#SPACE}.
     * @throws IllegalArgumentException If the code is not defined.
     */
    public void release(int code)
    {
        InputCodes.checkCode(code);
        if (held[code])
        {
            held[code] = false;
            final int[] ids = bindings.getActionIds(code);
            for (int i = 0; i < ids.length; i++)
            {
                final int id = ids[i];
                heldCount[id]--;
                if (heldCount[id] == 0)
                {
                    flags[id] |= PENDING_RELEASED;
                }
            }
        }
    }

    /**
     * Advances to the next update step: the pending state becomes the state of the step and the pending edges are
     * consumed. Called once per update step, before the scene update, by the loop's update callback (ADR-0040).
     */
    public void advance()
    {
        for (int id = 0; id < flags.length; id++)
        {
            final int pending = flags[id];
            int state = 0;
            if (heldCount[id] > 0)
            {
                state = DOWN;
            }
            if ((pending & PENDING_PRESSED) != 0)
            {
                state |= PRESSED;
            }
            if ((pending & PENDING_RELEASED) != 0)
            {
                state |= RELEASED;
            }
            flags[id] = state;
        }
    }

    /**
     * Checks whether an action is down in the current step.
     *
     * @param action A digital action of the bindings.
     * @return {@code true} if at least one of its codes was held at the last {@link #advance()}.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not digital.
     */
    public boolean isDown(Action action)
    {
        return (flags[checkDigital(action)] & DOWN) != 0;
    }

    /**
     * Checks whether an action was pressed in the current step.
     *
     * @param action A digital action of the bindings.
     * @return {@code true} if it was pressed between the previous {@link #advance()} and the last one.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not digital.
     */
    public boolean wasPressed(Action action)
    {
        return (flags[checkDigital(action)] & PRESSED) != 0;
    }

    /**
     * Checks whether an action was released in the current step.
     *
     * @param action A digital action of the bindings.
     * @return {@code true} if it was released between the previous {@link #advance()} and the last one.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not digital.
     */
    public boolean wasReleased(Action action)
    {
        return (flags[checkDigital(action)] & RELEASED) != 0;
    }

    /**
     * Counts the held codes of each action of bindings.
     *
     * @param next The bindings.
     * @return The number of held codes per action id.
     */
    private int[] countHeld(Bindings next)
    {
        final int[] counts = new int[next.getIdLimit()];
        for (int code = 0; code < InputCodes.LIMIT; code++)
        {
            if (held[code])
            {
                final int[] ids = next.getActionIds(code);
                for (int i = 0; i < ids.length; i++)
                {
                    counts[ids[i]]++;
                }
            }
        }
        return counts;
    }

    /**
     * Checks that an action can be read as digital.
     *
     * @param action The action.
     * @return The action id.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not digital.
     */
    private int checkDigital(Action action)
    {
        if (!bindings.contains(action))
        {
            throw new IllegalArgumentException(ERROR_UNDECLARED + action);
        }
        if (action.kind() != ActionKind.DIGITAL)
        {
            throw new IllegalArgumentException(ERROR_NOT_DIGITAL + action);
        }
        return action.id();
    }
}
