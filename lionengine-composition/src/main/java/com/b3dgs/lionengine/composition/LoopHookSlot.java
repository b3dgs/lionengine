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
package com.b3dgs.lionengine.composition;

/**
 * The loop hook of a {@link GameWiring}, read by its callbacks at each step and each render (ADR-0152). Used on the
 * runtime thread only.
 */
final class LoopHookSlot
{
    /** The hook that does nothing, set until the game sets its own. */
    private static final LoopHook NONE = new LoopHook()
    {
        // Every call does nothing.
    };

    /** The current hook (never {@code null}). */
    private LoopHook hook = NONE;

    /**
     * Creates the slot, holding the hook that does nothing.
     */
    LoopHookSlot()
    {
        super();
    }

    /**
     * Sets the hook.
     *
     * @param hook The hook (never {@code null}).
     * @throws IllegalArgumentException If {@code hook} is {@code null}.
     */
    void set(LoopHook hook)
    {
        if (hook == null)
        {
            throw new IllegalArgumentException("Loop hook must not be null");
        }
        this.hook = hook;
    }

    /**
     * Returns the hook.
     *
     * @return The current hook (never {@code null}).
     */
    LoopHook get()
    {
        return hook;
    }
}
