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
 * Checks of the actions an {@link InputState} is asked for, against its bindings. Any thread; no state.
 */
final class ActionChecks
{
    /**
     * Checks that an action is declared in the bindings.
     *
     * @param bindings The bindings.
     * @param action The action.
     * @throws IllegalArgumentException If the action is {@code null} or not declared in the bindings.
     */
    static void checkDeclared(Bindings bindings, Action action)
    {
        if (!bindings.contains(action))
        {
            throw new IllegalArgumentException(InputState.ERROR_UNDECLARED + action);
        }
    }

    /**
     * Checks that an action can be read as analog.
     *
     * @param bindings The bindings.
     * @param action The action.
     * @return The action id.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not analog.
     */
    static int checkAnalog(Bindings bindings, Action action)
    {
        checkDeclared(bindings, action);
        if (action.kind() != ActionKind.ANALOG)
        {
            throw new IllegalArgumentException(InputState.ERROR_NOT_ANALOG + action);
        }
        return action.id();
    }

    /**
     * Checks that an action can be read as digital.
     *
     * @param bindings The bindings.
     * @param action The action.
     * @return The action id.
     * @throws IllegalArgumentException If the action is {@code null}, not declared in the bindings, or not digital.
     */
    static int checkDigital(Bindings bindings, Action action)
    {
        checkDeclared(bindings, action);
        if (action.kind() != ActionKind.DIGITAL)
        {
            throw new IllegalArgumentException(InputState.ERROR_NOT_DIGITAL + action);
        }
        return action.id();
    }

    /**
     * Checks that a frame declares the actions of the bindings.
     *
     * @param bindings The bindings.
     * @param frame The frame.
     * @throws IllegalArgumentException If {@code null} or of other actions.
     */
    static void checkFrame(Bindings bindings, ActionFrame frame)
    {
        if (frame == null || !frame.matches(bindings))
        {
            throw new IllegalArgumentException(InputState.ERROR_FRAME + frame);
        }
    }

    /**
     * Private constructor.
     */
    private ActionChecks()
    {
        throw new UnsupportedOperationException();
    }
}
