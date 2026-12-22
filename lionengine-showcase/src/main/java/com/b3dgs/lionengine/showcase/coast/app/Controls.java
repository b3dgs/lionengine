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
package com.b3dgs.lionengine.showcase.coast.app;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.Rumbles;
import com.b3dgs.lionengine.showcase.TouchButtons;

/**
 * The input of the game: its actions and their bindings, over the {@link MenuInput} of the showcase (ADR-0455).
 *
 * <p>
 * The roadster reads three analog actions: the steering, from {@code -1} to {@code 1}, full with the arrows,
 * {@code A} and {@code D} or the D-pad, and as far as the left stick of a gamepad is pushed; the throttle and the
 * brake, held with the arrows, {@code W} and {@code S}, the buttons {@code A} and {@code X} or the triggers. The space
 * bar, the button {@code Y} or the right shoulder fires a turbo charge. The menu keys are fixed: arrows or the pad,
 * {@code ENTER} or {@code A}, {@code ESCAPE}, {@code B} or the back key of Android; {@code P} or {@code START} pauses a
 * run; the pointer chooses and clicks in the menu, and leaves the end of a run.
 * </p>
 *
 * <p>
 * Touch (ADR-0145): once {@link #enableTouch()} is called, five virtual buttons ({@link TouchButtons}) steer at the
 * bottom left, brake and fire the turbo at the bottom right and pause at the top right, and the throttle opens by
 * itself while the brake is not held. A finger that touches down beside the buttons confirms, even while others hold
 * them. While a gamepad is connected it plays instead: the buttons are hidden and read as released, and the throttle is
 * its own.
 * </p>
 */
final class Controls
{
    /** Steer right, or left when negative. */
    static final Action STEER = new Action(0, "steer", ActionKind.ANALOG);
    /** Throttle. */
    static final Action GAS = new Action(1, "gas", ActionKind.ANALOG);
    /** Brake. */
    static final Action BRAKE = new Action(2, "brake", ActionKind.ANALOG);
    /** Fire a turbo charge. */
    static final Action TURBO = new Action(BRAKE.id() + 1, "turbo", ActionKind.DIGITAL);
    /** Menu: previous option. */
    static final Action UP = new Action(TURBO.id() + 1, "up", ActionKind.DIGITAL);
    /** Menu: next option. */
    static final Action DOWN = new Action(UP.id() + 1, "down", ActionKind.DIGITAL);
    /** Menu: previous value. */
    static final Action LEFT = new Action(DOWN.id() + 1, "left", ActionKind.DIGITAL);
    /** Menu: next value. */
    static final Action RIGHT = new Action(LEFT.id() + 1, "right", ActionKind.DIGITAL);
    /** Menu: activate the option; after a run: back to the menu. */
    static final Action CONFIRM = new Action(RIGHT.id() + 1, "confirm", ActionKind.DIGITAL);
    /** Back to the menu, or quit from the menu. */
    static final Action BACK = new Action(CONFIRM.id() + 1, "back", ActionKind.DIGITAL);
    /** Pause or resume a run. */
    static final Action PAUSE = new Action(BACK.id() + 1, "pause", ActionKind.DIGITAL);
    /** Button of the pointer: choice in the menu, end of a run. */
    static final Action CLICK = new Action(PAUSE.id() + 1, "click", ActionKind.DIGITAL);

    /** Layer of the touch buttons, under their labels on the text layer. */
    static final int TOUCH_LAYER = Assets.TEXT_LAYER - 1;

    /** The mouse, or the first finger. */
    private static final int POINTER = 0;
    /** Width of a driving button, in pixels. */
    private static final int BUTTON_WIDTH = 84;
    /** Height of a driving button, in pixels. */
    private static final int BUTTON_HEIGHT = 80;
    /** Margin of the buttons to the edges of the frame, and between two buttons, in pixels. */
    private static final int MARGIN = 8;
    /** Width of the pause button, in pixels. */
    private static final int PAUSE_WIDTH = 40;
    /** Height of the pause button, in pixels. */
    private static final int PAUSE_HEIGHT = 32;
    /** Label of a button until it is first drawn, in the language of the player. */
    private static final String NO_LABEL = "";
    /** Keys of the labels of the touch buttons, in the order of their addition. */
    private static final String[] LABELS =
    {
        "touch.left", "touch.right", "touch.brake", "touch.turbo", "touch.pause"
    };

    /**
     * Builds the bindings of the game.
     *
     * @return The bindings.
     */
    static Bindings bindings()
    {
        final BindingsBuilder builder = new BindingsBuilder();
        builder.bind(STEER, Key.LEFT, -1)
               .bind(STEER, Key.RIGHT, 1)
               .bind(STEER, Key.A, -1)
               .bind(STEER, Key.D, 1)
               .bind(STEER, GamepadButton.DPAD_LEFT, -1)
               .bind(STEER, GamepadButton.DPAD_RIGHT, 1)
               .bind(STEER, GamepadAxis.LEFT_X, 1, Bindings.DEFAULT_DEAD_ZONE)
               .bind(GAS, Key.UP)
               .bind(GAS, Key.W)
               .bind(GAS, GamepadButton.A)
               .bind(GAS, GamepadAxis.RIGHT_TRIGGER)
               .bind(BRAKE, Key.DOWN)
               .bind(BRAKE, Key.S)
               .bind(BRAKE, GamepadButton.X)
               .bind(BRAKE, GamepadAxis.LEFT_TRIGGER)
               .bind(TURBO, Key.SPACE)
               .bind(TURBO, GamepadButton.Y)
               .bind(TURBO, GamepadButton.RIGHT_SHOULDER);
        builder.bind(UP, Key.UP)
               .bind(UP, GamepadButton.DPAD_UP)
               .bind(DOWN, Key.DOWN)
               .bind(DOWN, GamepadButton.DPAD_DOWN)
               .bind(LEFT, Key.LEFT)
               .bind(LEFT, GamepadButton.DPAD_LEFT)
               .bind(RIGHT, Key.RIGHT)
               .bind(RIGHT, GamepadButton.DPAD_RIGHT);
        return builder.bind(CONFIRM, Key.ENTER)
                      .bind(CONFIRM, GamepadButton.A)
                      .bind(BACK, Key.ESCAPE)
                      .bind(BACK, Key.BACK)
                      .bind(BACK, GamepadButton.B)
                      .bind(PAUSE, Key.P)
                      .bind(PAUSE, GamepadButton.START)
                      .bind(CLICK, PointerButton.LEFT)
                      .build();
    }

    /** Input of the keyboard, the pointer and the gamepad. */
    private final MenuInput input = new MenuInput(bindings());
    /** Rumble of the devices of the player. */
    private final Rumbles rumbles = new Rumbles();
    /** Virtual buttons, enabled when played by touch. */
    private final TouchButtons touch = new TouchButtons(LABELS.length);
    /** {@code true} for each finger on the frame at the last step. */
    private final boolean[] fingers = new boolean[InputState.POINTERS];
    /** Button steering left. */
    private final int touchLeft;
    /** Button steering right. */
    private final int touchRight;
    /** Button braking. */
    private final int touchBrake;
    /** Button firing the turbo. */
    private final int touchTurbo;
    /** Button pausing. */
    private final int touchPause;
    /** Gamepad of the first slot, {@code null} without gamepads. */
    private InputDevice gamepad;
    /** {@code true} if a finger touched down beside the buttons at this step. */
    private boolean tapped;
    /** Revision of the texts the labels were written from. */
    private int revision = -1;

    /**
     * Creates the input of the game.
     */
    Controls()
    {
        super();

        final double bottom = (double) Game.HEIGHT - BUTTON_HEIGHT;
        final double brake = (double) Game.WIDTH - MARGIN - BUTTON_WIDTH;
        final double pause = (double) Game.WIDTH - MARGIN - PAUSE_WIDTH;
        touchLeft = touch.add(NO_LABEL, MARGIN, bottom, BUTTON_WIDTH, BUTTON_HEIGHT);
        touchRight = touch.add(NO_LABEL, 2.0 * MARGIN + BUTTON_WIDTH, bottom, BUTTON_WIDTH, BUTTON_HEIGHT);
        touchBrake = touch.add(NO_LABEL, brake, bottom, BUTTON_WIDTH, BUTTON_HEIGHT);
        touchTurbo = touch.add(NO_LABEL, brake - MARGIN - BUTTON_WIDTH, bottom, BUTTON_WIDTH, BUTTON_HEIGHT);
        touchPause = touch.add(NO_LABEL, pause, MARGIN, PAUSE_WIDTH, PAUSE_HEIGHT);
    }

    /**
     * Sets the gamepad that plays.
     *
     * @param gamepad The gamepad of the first slot.
     */
    void setGamepad(InputDevice gamepad)
    {
        this.gamepad = gamepad;
    }

    /**
     * Tells whether a gamepad slot can play, connected or not: none where the platform has no gamepads.
     *
     * @return {@code true} once a gamepad is set.
     */
    boolean hasGamepad()
    {
        return gamepad != null;
    }

    /**
     * Tells whether the gamepad that plays is connected.
     *
     * @return {@code true} if a gamepad is set and connected.
     */
    boolean isGamepadConnected()
    {
        return hasGamepad() && gamepad.isConnected();
    }

    /**
     * Plays by touch: enables the virtual buttons.
     */
    void enableTouch()
    {
        touch.enable();
    }

    /**
     * Tells whether the game is played on a touch screen, whose player taps rather than presses a key.
     *
     * @return {@code true} once {@link #enableTouch()} is called.
     */
    boolean isTouch()
    {
        return touch.isEnabled();
    }

    /**
     * Tells whether the virtual buttons play: on a touch screen, while no gamepad is connected.
     *
     * @return {@code true} while the buttons are drawn and read.
     */
    private boolean hasButtons()
    {
        return touch.isEnabled() && !isGamepadConnected();
    }

    /**
     * Tells whether a virtual button is held.
     *
     * @param button The button.
     * @return {@code true} while a finger is on it and the buttons play.
     */
    private boolean isHeld(int button)
    {
        return touch.isDown(button) && hasButtons();
    }

    /**
     * Tells whether a virtual button was pressed at this step.
     *
     * @param button The button.
     * @return {@code true} if pressed while the buttons play.
     */
    private boolean wasTouched(int button)
    {
        return touch.wasPressed(button) && hasButtons();
    }

    /**
     * Advances the input state and reads the virtual buttons, once per update step.
     */
    void advance()
    {
        input.advance();
        final InputState state = input.getState();
        touch.update(state);
        tapped = false;
        for (int pointer = 0; pointer < fingers.length; pointer++)
        {
            final boolean inside = isTouch() && state.isPointerInside(pointer);
            if (inside && !fingers[pointer])
            {
                tapped |= isBeside(pointer);
            }
            fingers[pointer] = inside;
        }
        // A tap shorter than a step has already left the frame, at the place it touched
        tapped |= input.wasPressed(CLICK) && isBeside(POINTER);
    }

    /**
     * Tells whether a pointer is beside the virtual buttons.
     *
     * @param pointer The index of the pointer.
     * @return {@code true} if on no button, or if the buttons do not play.
     */
    private boolean isBeside(int pointer)
    {
        final InputState state = input.getState();
        return !hasButtons() || !touch.isOnButton(state.getPointerX(pointer), state.getPointerY(pointer));
    }

    /**
     * Returns the steering.
     *
     * @return The steering, from {@code -1} full left to {@code 1} full right, {@code 0} straight.
     */
    double getSteer()
    {
        final int left = isHeld(touchLeft) ? -1 : 0;
        final int right = isHeld(touchRight) ? 1 : 0;
        return Math.clamp(input.getState().getValue(STEER) + left + right, -1.0, 1.0);
    }

    /**
     * Tells whether the throttle is open: its key, button or trigger held, or by itself while the virtual buttons play
     * and the brake is not held.
     *
     * @return {@code true} while open.
     */
    boolean isGas()
    {
        return input.getState().getValue(GAS) > 0.0 || hasButtons() && !isBrake();
    }

    /**
     * Tells whether the brake is held.
     *
     * @return {@code true} while held.
     */
    boolean isBrake()
    {
        return input.getState().getValue(BRAKE) > 0.0 || isHeld(touchBrake);
    }

    /**
     * Tells whether a turbo charge was fired at this step.
     *
     * @return {@code true} if pressed.
     */
    boolean wasTurbo()
    {
        return input.wasPressed(TURBO) || wasTouched(touchTurbo);
    }

    /**
     * Tells whether the pause key or button was pressed at this step.
     *
     * @return {@code true} if pressed.
     */
    boolean wasPause()
    {
        return input.wasPressed(PAUSE) || wasTouched(touchPause);
    }

    /**
     * Tells whether the way back was pressed at this step: {@code ESCAPE}, the button {@code B} or the back key of
     * Android.
     *
     * @return {@code true} if pressed.
     */
    boolean wasBack()
    {
        return input.wasPressed(BACK);
    }

    /**
     * Tells whether the confirmation was pressed at this step: {@code ENTER}, the button {@code A}, a click, or a tap
     * beside the virtual buttons.
     *
     * @return {@code true} if pressed.
     */
    boolean wasConfirm()
    {
        return input.wasPressed(CONFIRM) || tapped;
    }

    /**
     * Draws the virtual buttons, their labels in the language of the player; nothing on a desktop nor while a gamepad
     * plays.
     *
     * @param game The game.
     */
    void renderTouch(Game game)
    {
        if (hasButtons())
        {
            final GameStrings strings = game.getStrings();
            if (revision != strings.getRevision())
            {
                revision = strings.getRevision();
                for (int button = 0; button < LABELS.length; button++)
                {
                    touch.setLabel(button, strings.get(LABELS[button]));
                }
            }
            touch.render(game.getCommands(), game.getAssets().getWhite(), game.getText(), TOUCH_LAYER);
        }
    }

    /**
     * Returns the rumble of the devices of the player.
     *
     * @return The rumble.
     */
    Rumbles getRumbles()
    {
        return rumbles;
    }

    /**
     * Returns the input of the keyboard, the pointer and the gamepad.
     *
     * @return The input.
     */
    MenuInput getInput()
    {
        return input;
    }
}
