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
package com.b3dgs.lionengine.showcase.rally.app;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.PointerFilter;
import com.b3dgs.lionengine.input.touch.TouchDrag;
import com.b3dgs.lionengine.showcase.GamepadSeats;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.TouchButtons;
import com.b3dgs.lionengine.showcase.rally.Settings;

/**
 * The input of the game: its actions and their bindings, over the {@link MenuInput} of the showcase (pointer motion and
 * key capture).
 *
 * <p>
 * The game reads actions only. One {@link InputState} receives the keyboard and the mouse; the mouse player reads the
 * pointer and {@link #CLICK}, the keyboard player {@link #MOVE} and {@link #SERVE}. {@link #MOVE} is analog: its keys
 * follow the view ({@link Settings#KEY_UP} and {@link Settings#KEY_DOWN} in the horizontal view,
 * {@link Settings#KEY_LEFT} and {@link Settings#KEY_RIGHT} in the vertical one), so {@link #apply(Settings)} builds the
 * bindings again when the view or a key changes. The menu keys are fixed: arrows, {@code ENTER}, {@code ESCAPE} and the
 * back key of Android, {@code TAB}. Played by touch (ADR-0145, ADR-0640), {@link #enableTouch()}, the paddle of player
 * 1 goes the way of a finger, from a distance: the finger slides anywhere, beside the picture too, and hides neither
 * the paddle nor the ball. A tap serves and chooses in the menu, and a button pauses.
 * </p>
 *
 * <p>
 * Gamepads (ADR-0138): the first gamepad plays for player 1 and drives the menu through the same state, with its own
 * actions {@link #PAD_MOVE} (the left stick and the D-pad along the paddle axis of the view) and {@link #PAD_SERVE}
 * ({@code A}); the second plays for player 2 through the state of the {@link GamepadSeats}, with {@link #MOVE} and
 * {@link #SERVE} bound to the gamepad only. Menu: the D-pad moves, {@code A} confirms, {@code B} or {@code BACK} goes
 * back, {@code Y} switches the view.
 * </p>
 */
final class Controls
{
    /** Paddle of the keyboard player, from {@code -1} to {@code 1}. */
    static final Action MOVE = new Action(0, "move", ActionKind.ANALOG);
    /** Serve of the keyboard player. */
    static final Action SERVE = new Action(1, "serve", ActionKind.DIGITAL);
    /** Left mouse button: serve of the mouse player, and choice in the menu. */
    static final Action CLICK = new Action(2, "click", ActionKind.DIGITAL);
    /** Menu: previous option. */
    static final Action UP = new Action(3, "up", ActionKind.DIGITAL);
    /** Menu: next option. */
    static final Action DOWN = new Action(4, "down", ActionKind.DIGITAL);
    /** Menu: previous value. */
    static final Action LEFT = new Action(5, "left", ActionKind.DIGITAL);
    /** Menu: next value. */
    static final Action RIGHT = new Action(6, "right", ActionKind.DIGITAL);
    /** Menu: activate the option. */
    static final Action CONFIRM = new Action(7, "confirm", ActionKind.DIGITAL);
    /** Back to the menu, or quit from the menu. */
    static final Action BACK = new Action(8, "back", ActionKind.DIGITAL);
    /** Switch between the horizontal and the vertical view. */
    static final Action ROTATE = new Action(9, "rotate", ActionKind.DIGITAL);
    /** Paddle of the first gamepad, from {@code -1} to {@code 1}. */
    static final Action PAD_MOVE = new Action(10, "padMove", ActionKind.ANALOG);
    /** Serve of the first gamepad. */
    static final Action PAD_SERVE = new Action(11, "padServe", ActionKind.DIGITAL);

    /** Way of the paddle for one pixel of the finger: the court is crossed by a short way of the thumb. */
    static final double TOUCH_GAIN = 1.5;

    /**
     * Builds the bindings of the game for the current view and keys.
     *
     * @param settings The settings.
     * @return The bindings.
     */
    static Bindings bindings(Settings settings)
    {
        final boolean horizontal = settings.getView() == Settings.View.HORIZONTAL;
        final int negative = settings.getKeys().get(horizontal ? Settings.KEY_UP : Settings.KEY_LEFT);
        final int positive = settings.getKeys().get(horizontal ? Settings.KEY_DOWN : Settings.KEY_RIGHT);
        final BindingsBuilder builder = new BindingsBuilder().bindNegative(MOVE, negative)
                                                             .bind(MOVE, positive)
                                                             .bind(SERVE, settings.getKeys().get(Settings.KEY_SERVE))
                                                             .bind(CLICK, PointerButton.LEFT)
                                                             .bind(UP, Key.UP)
                                                             .bind(DOWN, Key.DOWN)
                                                             .bind(LEFT, Key.LEFT)
                                                             .bind(RIGHT, Key.RIGHT)
                                                             .bind(CONFIRM, Key.ENTER)
                                                             .bind(BACK, Key.ESCAPE, Key.BACK)
                                                             .bind(ROTATE, Key.TAB)
                                                             .bind(UP, GamepadButton.DPAD_UP)
                                                             .bind(DOWN, GamepadButton.DPAD_DOWN)
                                                             .bind(LEFT, GamepadButton.DPAD_LEFT)
                                                             .bind(RIGHT, GamepadButton.DPAD_RIGHT)
                                                             .bind(CONFIRM, GamepadButton.A)
                                                             .bind(BACK, GamepadButton.B, GamepadButton.BACK)
                                                             .bind(ROTATE, GamepadButton.Y)
                                                             .bind(PAD_SERVE, GamepadButton.A);
        bindPad(builder, PAD_MOVE, horizontal);
        return builder.build();
    }

    /**
     * Builds the bindings of the second gamepad: its paddle and its serve.
     *
     * @param settings The settings giving the view.
     * @return The bindings.
     */
    static Bindings secondBindings(Settings settings)
    {
        final BindingsBuilder builder = new BindingsBuilder().bind(SERVE, GamepadButton.A);
        bindPad(builder, MOVE, settings.getView() == Settings.View.HORIZONTAL);
        return builder.build();
    }

    /**
     * Binds the left stick and the D-pad to the paddle action of a gamepad, along the paddle axis of the view.
     *
     * @param builder The builder.
     * @param action The analog action.
     * @param horizontal {@code true} for the horizontal view, whose paddles move up and down.
     */
    private static void bindPad(BindingsBuilder builder, Action action, boolean horizontal)
    {
        if (horizontal)
        {
            builder.bind(action, GamepadAxis.LEFT_Y)
                   .bindNegative(action, GamepadButton.DPAD_UP)
                   .bind(action, GamepadButton.DPAD_DOWN);
        }
        else
        {
            builder.bind(action, GamepadAxis.LEFT_X)
                   .bindNegative(action, GamepadButton.DPAD_LEFT)
                   .bind(action, GamepadButton.DPAD_RIGHT);
        }
    }

    /** Input of the keyboard, the mouse and the first gamepad. */
    private final MenuInput input;
    /** The gamepad seats: the first gamepad reads {@link #input}, the second its own state. */
    private final GamepadSeats seats;
    /** The back button, enabled when played by touch. */
    private final TouchButtons touch;
    /** The finger that moves the paddle. */
    private final TouchDrag drag = new TouchDrag(TOUCH_GAIN);
    /** The fingers that move the paddle: those that are not on the button. */
    private final PointerFilter free;

    /**
     * Creates the input of the game.
     *
     * @param settings The settings giving the view and the keys.
     */
    Controls(Settings settings)
    {
        input = new MenuInput(bindings(settings));
        seats = new GamepadSeats(input.getState(), secondBindings(settings));
        touch = new TouchButtons(input.getState());
        touch.addPause(BACK, Game.WIDTH);
        free = input.getState().getTouchAreas()::isFree;
    }

    /**
     * Plays by touch: the paddle goes the way of a finger.
     */
    void enableTouch()
    {
        touch.setEnabled(true);
    }

    /**
     * Shows or hides the button that leaves a match, useless in the menu.
     *
     * @param shown {@code true} during a match.
     */
    void showBack(boolean shown)
    {
        touch.setShown(0, shown);
        drag.reset();
    }

    /**
     * Returns the button that leaves a match.
     *
     * @return The button, enabled when the game is played by touch.
     */
    TouchButtons getTouch()
    {
        return touch;
    }

    /**
     * Returns the finger that moves the paddle.
     *
     * @return The drag, held by no finger unless the game is played by touch.
     */
    TouchDrag getDrag()
    {
        return drag;
    }

    /**
     * Builds the bindings again after a change of view or key.
     *
     * @param settings The settings.
     */
    void apply(Settings settings)
    {
        input.setBindings(bindings(settings));
        seats.setBindings(secondBindings(settings));
    }

    /**
     * Advances the input states, once per update step.
     */
    void advance()
    {
        input.advance();
        seats.advance();
        if (touch.isEnabled())
        {
            drag.update(input.getState(), free);
        }
    }

    /**
     * Returns the value of {@link #MOVE}.
     *
     * @return The value, from {@code -1} to {@code 1}, {@code 0} while a key is captured.
     */
    double getMove()
    {
        return input.isCapturing() ? 0.0 : input.getState().getValue(MOVE);
    }

    /**
     * Returns the value of {@link #PAD_MOVE}: the paddle of the first gamepad.
     *
     * @return The value, from {@code -1} to {@code 1}, {@code 0} while a key is captured.
     */
    double getPadMove()
    {
        return input.isCapturing() ? 0.0 : input.getState().getValue(PAD_MOVE);
    }

    /**
     * Returns the value of {@link #MOVE} of the second gamepad.
     *
     * @return The value, from {@code -1} to {@code 1}.
     */
    double getSecondMove()
    {
        return seats.getState(1).getValue(MOVE);
    }

    /**
     * Tells whether the second gamepad serves.
     *
     * @return {@code true} in the step its serve button was pressed.
     */
    boolean wasSecondServe()
    {
        return seats.getState(1).wasPressed(SERVE);
    }

    /**
     * Returns the gamepad seats.
     *
     * @return The seats.
     */
    GamepadSeats getSeats()
    {
        return seats;
    }

    /**
     * Returns the input of the keyboard and the mouse.
     *
     * @return The input.
     */
    MenuInput getInput()
    {
        return input;
    }
}
