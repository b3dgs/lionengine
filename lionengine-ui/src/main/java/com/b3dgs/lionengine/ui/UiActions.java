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
package com.b3dgs.lionengine.ui;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputState;

/**
 * The actions of a game that drive its menus, and the filling of a {@link UiInput} from them at each step (REQ-UI-001,
 * REQ-UI-002, REQ-UI-003, ADR-0467).
 *
 * <p>
 * Every game declares its own actions and binds them to its keys, its gamepad buttons, its sticks and the back key of
 * Android; this record names the ones its interface reads. The same instance fills the input of any number of screens.
 * An action may be {@code null}: the interface then never hears it, as an editor drawn over a game reads the pointer
 * only ({@link #pointer(Action)}).
 * </p>
 *
 * @param up The action that moves the focus up, {@code null} for none.
 * @param down The action that moves the focus down, {@code null} for none.
 * @param left The action that moves the focus left, or changes a value, {@code null} for none.
 * @param right The action that moves the focus right, or changes a value, {@code null} for none.
 * @param confirm The action that activates the focused widget, {@code null} for none.
 * @param back The action that goes back to the previous page, {@code null} for none.
 * @param click The action of the primary button of the pointer, the left mouse button or a finger, {@code null} for
 *            none.
 * @since 11.0.0
 */
public record UiActions(Action up, Action down, Action left, Action right, Action confirm, Action back, Action click)
{
    /** The mouse pointer, or the first finger. */
    private static final int POINTER = 0;

    /**
     * Names the pointer only: no key and no gamepad button drives the interface.
     *
     * @param click The action of the primary button of the pointer.
     * @return The actions.
     */
    public static UiActions pointer(Action click)
    {
        return new UiActions(null, null, null, null, null, null, click);
    }

    /**
     * Tells whether a direction is held, or was pressed in this step: a tap shorter than a step still moves once.
     *
     * @param state The input state, advanced.
     * @param action The action, {@code null} for none.
     * @return {@code true} if down or pressed.
     */
    private static boolean isHeld(InputState state, Action action)
    {
        return action != null && (state.isDown(action) || state.wasPressed(action));
    }

    /**
     * Tells whether an action was pressed in this step.
     *
     * @param state The input state, advanced.
     * @param action The action, {@code null} for none.
     * @return {@code true} if pressed.
     */
    private static boolean isPressed(InputState state, Action action)
    {
        return action != null && state.wasPressed(action);
    }

    /**
     * Fills the input of a step from the actions, after {@link InputState#advance()}: the four directions held, or
     * pressed in this step so that a tap shorter than a step still moves once; {@code confirm} and {@code back} pressed
     * in this step, and whether a gamepad button was the first one pressed in it; the text typed, for a {@link
     * TextField}; the pointer {@code 0} with the edges of its button. Replaces every value of the input, the shortcut
     * codes, the scroll and the secondary button included: a game with shortcuts, a wheel or a secondary button adds
     * the codes of the step, sets the rows scrolled and the secondary press after this call. Allocates nothing.
     *
     * @param state The input state of the game, advanced for the step (never {@code null}).
     * @param input The input of the screen, reused at each step (never {@code null}).
     * @param hover {@code true} for a mouse, whose pointer hovers; {@code false} for a finger, seen only while it
     *            touches.
     * @throws IllegalArgumentException If an argument is {@code null}, or the bindings of the state do not hold an
     *             action.
     */
    public void fill(InputState state, UiInput input, boolean hover)
    {
        Checks.notNull(state, "State");
        Checks.notNull(input, "Input");
        input.clearShortcuts();
        input.setScroll(0);
        input.setSecondaryPressed(false);
        input.setHeld(Direction.UP, isHeld(state, up));
        input.setHeld(Direction.DOWN, isHeld(state, down));
        input.setHeld(Direction.LEFT, isHeld(state, left));
        input.setHeld(Direction.RIGHT, isHeld(state, right));
        input.setConfirmPressed(isPressed(state, confirm));
        input.setBackPressed(isPressed(state, back));
        input.setGamepadPressed(InputCodes.isGamepad(state.getPressedCode()));
        input.setText(state.getTextEdits(), state.getComposition());
        input.setPointer(state.getPointerX(POINTER),
                         state.getPointerY(POINTER),
                         state.isPointerInside(POINTER),
                         hover);
        final boolean clicked = click != null;
        input.setPrimary(clicked && state.wasPressed(click),
                         clicked && state.isDown(click),
                         clicked && state.wasReleased(click));
    }
}
