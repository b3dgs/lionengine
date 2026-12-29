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
package com.b3dgs.lionengine.showcase.ridge.app.input;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * The actions of the game and what is bound to them. The crews play in turn: one state serves both, from the keyboard,
 * the mouse and every gamepad.
 */
final class Actions
{
    /** Drives the cart, to the right when positive. */
    static final Action DRIVE = Action.analog(0, "drive");
    /** Turns the barrel, counter-clockwise when positive. */
    static final Action TURN = Action.analog(DRIVE.id() + 1, "turn");
    /** Charges the shot while held, shoots when released. */
    static final Action CHARGE = Action.digital(TURN.id() + 1, "charge");
    /** Chooses the crop before. */
    static final Action PREVIOUS = Action.digital(CHARGE.id() + 1, "previous");
    /** Chooses the crop after. */
    static final Action NEXT = Action.digital(PREVIOUS.id() + 1, "next");
    /** Shows the whole map while held. */
    static final Action OVERVIEW = Action.digital(NEXT.id() + 1, "overview");
    /** Pauses or resumes. */
    static final Action PAUSE = Action.digital(OVERVIEW.id() + 1, "pause");
    /** Menu: previous option. */
    static final Action UP = Action.digital(PAUSE.id() + 1, "up");
    /** Menu: next option. */
    static final Action DOWN = Action.digital(UP.id() + 1, "down");
    /** Menu: previous value. */
    static final Action LEFT = Action.digital(DOWN.id() + 1, "left");
    /** Menu: next value. */
    static final Action RIGHT = Action.digital(LEFT.id() + 1, "right");
    /** Menu: activates the option; during a pause: resumes; after a match: plays again. */
    static final Action CONFIRM = Action.digital(RIGHT.id() + 1, "confirm");
    /** Menu: the way back; in a match: pauses it, then leaves it. */
    static final Action BACK = Action.digital(CONFIRM.id() + 1, "back");
    /** Menu: button of the pointer. */
    static final Action CLICK = Action.digital(BACK.id() + 1, "click");

    /**
     * Builds the bindings.
     *
     * @param touch {@code true} on a touch screen, where a finger pulls the shot and does not charge it.
     * @return The bindings.
     */
    static Bindings create(boolean touch)
    {
        final BindingsBuilder builder = new BindingsBuilder();
        bindPlay(builder);
        builder.bind(CHARGE, Key.SPACE, GamepadButton.A);
        if (!touch)
        {
            // The first finger is this button too, and it pulls the shot
            builder.bind(CHARGE, PointerButton.LEFT);
        }
        builder.bind(UP, Key.UP, GamepadButton.DPAD_UP)
               .bindNegative(UP, GamepadAxis.LEFT_Y)
               .bind(DOWN, Key.DOWN, GamepadButton.DPAD_DOWN, GamepadAxis.LEFT_Y)
               .bind(LEFT, Key.LEFT, GamepadButton.DPAD_LEFT)
               .bindNegative(LEFT, GamepadAxis.LEFT_X)
               .bind(RIGHT, Key.RIGHT, GamepadButton.DPAD_RIGHT, GamepadAxis.LEFT_X)
               .bind(CONFIRM, Key.ENTER, GamepadButton.A)
               .bind(BACK, Key.ESCAPE, Key.BACK, GamepadButton.B, GamepadButton.BACK)
               .bind(CLICK, PointerButton.LEFT);
        return builder.build();
    }

    /**
     * Binds what plays a cart. The stick of a gamepad goes down when positive, the barrel up.
     *
     * @param builder The builder.
     */
    private static void bindPlay(BindingsBuilder builder)
    {
        builder.bind(DRIVE, Key.RIGHT, Key.D, GamepadButton.DPAD_RIGHT, GamepadAxis.LEFT_X)
               .bindNegative(DRIVE, Key.LEFT, Key.A, GamepadButton.DPAD_LEFT)
               .bind(TURN, Key.UP, Key.W, GamepadButton.DPAD_UP)
               .bindNegative(TURN, Key.DOWN, Key.S, GamepadButton.DPAD_DOWN, GamepadAxis.LEFT_Y)
               .bind(PREVIOUS, Key.Q, PointerButton.WHEEL_UP, GamepadButton.LEFT_SHOULDER)
               .bind(NEXT, Key.E, PointerButton.WHEEL_DOWN, GamepadButton.RIGHT_SHOULDER)
               .bind(OVERVIEW, Key.TAB, PointerButton.RIGHT, GamepadButton.Y)
               .bind(PAUSE, Key.P, GamepadButton.START);
    }

    /**
     * Private constructor.
     */
    private Actions()
    {
        throw new UnsupportedOperationException();
    }
}
