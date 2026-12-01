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
package com.b3dgs.lionengine.showcase.reef;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.GamepadSeats;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.TouchButtons;

/**
 * The input of the game: its actions and their bindings, over the {@link MenuInput} of the showcase (pointer motion and
 * key capture).
 *
 * <p>
 * The game reads actions only. Each player has four move actions, bound to the keys of the settings;
 * {@link #apply(Settings)} builds the bindings again when a key changes. The menu keys are fixed: arrows,
 * {@code ENTER}, {@code ESCAPE}; {@code P} pauses a game; the mouse chooses and clicks in the menu.
 * </p>
 *
 * <p>
 * Gamepads (ADR-0138): the first gamepad plays for player 1 and drives the menu through the same state, the second
 * plays for player 2 through the state of the {@link GamepadSeats}. A gamepad turns its player with the left stick or
 * the D-pad, read as two analog actions, {@link #PAD_X} and {@link #PAD_Y}: the dominant axis past half of its range
 * gives a direction, which counts as a press when it changes, as a key does. Menu: the D-pad moves, {@code A}
 * confirms, {@code B} or {@code BACK} goes back, {@code START} pauses.
 * </p>
 *
 * <p>
 * Touch (ADR-0145): a tap chooses and activates a menu option, as a click, and the back key of Android goes back.
 * Once {@link #enableTouch()} is called, a swipe of the first finger turns player 1 as the first gamepad does
 * ({@link Swipe}), a virtual button
 * in the right margin pauses ({@link TouchButtons}), and a tap goes back to the menu after a game, as {@code ENTER};
 * the button is hidden while the first gamepad is connected.
 * </p>
 */
final class Controls
{
    /** Menu: previous option. */
    static final Action UP = new Action(Settings.KEY_COUNT, "up", ActionKind.DIGITAL);
    /** Menu: next option. */
    static final Action DOWN = new Action(Settings.KEY_COUNT + 1, "down", ActionKind.DIGITAL);
    /** Menu: previous value. */
    static final Action LEFT = new Action(Settings.KEY_COUNT + 2, "left", ActionKind.DIGITAL);
    /** Menu: next value. */
    static final Action RIGHT = new Action(Settings.KEY_COUNT + 3, "right", ActionKind.DIGITAL);
    /** Menu: activate the option; after a game: back to the menu. */
    static final Action CONFIRM = new Action(Settings.KEY_COUNT + 4, "confirm", ActionKind.DIGITAL);
    /** Back to the menu, or quit from the main menu. */
    static final Action BACK = new Action(Settings.KEY_COUNT + 5, "back", ActionKind.DIGITAL);
    /** Pause or resume a game. */
    static final Action PAUSE = new Action(Settings.KEY_COUNT + 6, "pause", ActionKind.DIGITAL);
    /** Left mouse button: choice in the menu. */
    static final Action CLICK = new Action(Settings.KEY_COUNT + 7, "click", ActionKind.DIGITAL);
    /** Stick and D-pad of a gamepad, horizontal: {@code -1} left, {@code 1} right. */
    static final Action PAD_X = new Action(Settings.KEY_COUNT + 8, "padX", ActionKind.ANALOG);
    /** Stick and D-pad of a gamepad, vertical: {@code -1} up, {@code 1} down. */
    static final Action PAD_Y = new Action(Settings.KEY_COUNT + 9, "padY", ActionKind.ANALOG);

    /** Share of the range of an axis from which it gives a direction. */
    private static final double THRESHOLD = 0.5;
    /** Side of the pause button, in pixels: it fits the margin right of the maze. */
    private static final int PAUSE_BUTTON = 32;
    /** Left of the pause button, in pixels. */
    private static final int PAUSE_LEFT = Game.WIDTH - 4 - PAUSE_BUTTON;
    /** Top of the pause button, under the band of the display, in pixels. */
    private static final int PAUSE_TOP = 32;

    /** Move actions, by key slot. */
    private static final Action[] MOVES = new Action[Settings.KEY_COUNT];

    static
    {
        for (int slot = 0; slot < Settings.KEY_COUNT; slot++)
        {
            MOVES[slot] = new Action(slot, "move" + slot, ActionKind.DIGITAL);
        }
    }

    /**
     * Builds the bindings of the game for the current keys.
     *
     * @param settings The settings.
     * @return The bindings.
     */
    static Bindings bindings(Settings settings)
    {
        final BindingsBuilder builder = new BindingsBuilder();
        for (int slot = 0; slot < Settings.KEY_COUNT; slot++)
        {
            builder.bind(MOVES[slot], settings.getKeys().get(slot));
        }
        builder.bind(UP, Key.UP)
               .bind(DOWN, Key.DOWN)
               .bind(LEFT, Key.LEFT)
               .bind(RIGHT, Key.RIGHT)
               .bind(CONFIRM, Key.ENTER)
               .bind(BACK, Key.ESCAPE)
               .bind(BACK, Key.BACK)
               .bind(PAUSE, Key.P)
               .bind(CLICK, PointerButton.LEFT)
               .bind(UP, GamepadButton.DPAD_UP)
               .bind(DOWN, GamepadButton.DPAD_DOWN)
               .bind(LEFT, GamepadButton.DPAD_LEFT)
               .bind(RIGHT, GamepadButton.DPAD_RIGHT)
               .bind(CONFIRM, GamepadButton.A)
               .bind(BACK, GamepadButton.B)
               .bind(BACK, GamepadButton.BACK)
               .bind(PAUSE, GamepadButton.START);
        return bindPad(builder).build();
    }

    /**
     * Builds the bindings of the second gamepad: its stick and D-pad.
     *
     * @return The bindings.
     */
    static Bindings secondBindings()
    {
        return bindPad(new BindingsBuilder()).build();
    }

    /**
     * Binds the left stick and the D-pad to the two directions of a gamepad.
     *
     * @param builder The builder.
     * @return The builder.
     */
    private static BindingsBuilder bindPad(BindingsBuilder builder)
    {
        return builder.bind(PAD_X, GamepadAxis.LEFT_X)
                      .bind(PAD_X, GamepadButton.DPAD_LEFT, -1)
                      .bind(PAD_X, GamepadButton.DPAD_RIGHT, 1)
                      .bind(PAD_Y, GamepadAxis.LEFT_Y)
                      .bind(PAD_Y, GamepadButton.DPAD_UP, -1)
                      .bind(PAD_Y, GamepadButton.DPAD_DOWN, 1);
    }

    /**
     * Gives the direction a stick and D-pad point to.
     *
     * @param state The action state of the gamepad.
     * @return The direction of the dominant axis if it is past the threshold, {@link Direction#NONE} otherwise.
     */
    private static Direction getDirection(InputState state)
    {
        final double x = state.getValue(PAD_X);
        final double y = state.getValue(PAD_Y);
        final Direction direction;
        if (Math.max(Math.abs(x), Math.abs(y)) < THRESHOLD)
        {
            direction = Direction.NONE;
        }
        else if (Math.abs(y) >= Math.abs(x))
        {
            direction = y < 0.0 ? Direction.UP : Direction.DOWN;
        }
        else
        {
            direction = x < 0.0 ? Direction.LEFT : Direction.RIGHT;
        }
        return direction;
    }

    /** Input of the keyboard, the mouse and the first gamepad. */
    private final MenuInput input;
    /** The gamepad seats: the first gamepad reads {@link #input}, the second its own state. */
    private final GamepadSeats seats;
    /** Direction each gamepad points to, at the last step. */
    private final Direction[] padHeld = {Direction.NONE, Direction.NONE};
    /** Direction each gamepad pressed at this step, {@link Direction#NONE} if none. */
    private final Direction[] padPressed = {Direction.NONE, Direction.NONE};
    /** The pause button, enabled when played by touch. */
    private final TouchButtons touch = new TouchButtons(1);
    /** The swipes of player 1. */
    private final Swipe swipe = new Swipe();
    /** Index of the pause button. */
    private final int touchPause;

    /**
     * Creates the input of the game.
     *
     * @param settings The settings giving the keys.
     */
    Controls(Settings settings)
    {
        input = new MenuInput(bindings(settings));
        seats = new GamepadSeats(input.getState(), secondBindings());
        touchPause = touch.add("II", PAUSE_LEFT, PAUSE_TOP, PAUSE_BUTTON, PAUSE_BUTTON);
    }

    /**
     * Plays by touch: enables the swipes and the pause button.
     */
    void enableTouch()
    {
        touch.enable();
    }

    /**
     * Builds the bindings again after a change of key.
     *
     * @param settings The settings.
     */
    void apply(Settings settings)
    {
        input.setBindings(bindings(settings));
    }

    /**
     * Advances the input states, once per update step, and finds what the gamepads pressed.
     */
    void advance()
    {
        input.advance();
        seats.advance();
        for (int seat = 0; seat < GamepadSeats.SEATS; seat++)
        {
            final Direction direction = getDirection(seats.getState(seat));
            padPressed[seat] = direction == padHeld[seat] ? Direction.NONE : direction;
            padHeld[seat] = direction;
        }
        touch.update(input.getState());
        swipe.update(input.getState(), touch.isEnabled());
        if (swipe.getPressed() != Direction.NONE)
        {
            padPressed[0] = swipe.getPressed();
        }
    }

    /**
     * Tells whether the pause key or button was pressed at this step.
     *
     * @return {@code true} if pressed.
     */
    boolean wasPause()
    {
        return input.wasPressed(PAUSE) || touch.wasPressed(touchPause);
    }

    /**
     * Tells whether the confirmation was pressed at this step: {@code ENTER}, or a tap when played by touch.
     *
     * @return {@code true} if pressed.
     */
    boolean wasConfirm()
    {
        return input.wasPressed(CONFIRM) || touch.isEnabled() && input.wasPressed(CLICK);
    }

    /**
     * Returns the pause button.
     *
     * @return The button, drawn by the match scene while no gamepad plays.
     */
    TouchButtons getTouch()
    {
        return touch;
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
     * Returns the direction a player pressed at this step.
     *
     * @param player The player.
     * @param alone {@code true} if player 1 plays alone: the keys and the gamepad of player 2 move it too.
     * @return The direction, {@link Direction#NONE} if none.
     */
    Direction getPressed(int player, boolean alone)
    {
        Direction pressed = Direction.NONE;
        for (int move = 0; move < Settings.MOVES && pressed == Direction.NONE; move++)
        {
            final boolean second = alone && input.wasPressed(MOVES[Settings.MOVES + move]);
            if (input.wasPressed(MOVES[player * Settings.MOVES + move]) || second)
            {
                pressed = Direction.MOVES[move];
            }
        }
        if (pressed == Direction.NONE)
        {
            pressed = padPressed[player];
        }
        if (pressed == Direction.NONE && alone)
        {
            pressed = padPressed[1];
        }
        return pressed;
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
