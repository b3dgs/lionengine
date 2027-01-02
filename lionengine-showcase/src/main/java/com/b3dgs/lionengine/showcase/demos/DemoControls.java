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
package com.b3dgs.lionengine.showcase.demos;

import java.util.List;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.showcase.MenuInput;

/**
 * The controls of the demos, the same in all of them: a direction, two actions that the panel names, and a pointer.
 *
 * @since 11.0.0
 */
public final class DemoControls
{
    /** To the left. */
    public static final Action LEFT = Action.digital(0, "left");
    /** To the right. */
    public static final Action RIGHT = Action.digital(1, "right");
    /** Up. */
    public static final Action UP = Action.digital(2, "up");
    /** Down. */
    public static final Action DOWN = Action.digital(UP.id() + 2, "down");
    /** The stick, to the right. */
    public static final Action STICK_X = Action.analog(DOWN.id() + 1, "stickX");
    /** The stick, up. */
    public static final Action STICK_Y = Action.analog(STICK_X.id() + 1, "stickY");
    /** The first action of a demo; the choice in the menu. */
    public static final Action FIRST = Action.digital(STICK_Y.id() + 1, "first");
    /** The second action of a demo. */
    public static final Action SECOND = Action.digital(FIRST.id() + 1, "second");
    /** The demo before. */
    public static final Action PREVIOUS = Action.digital(SECOND.id() + 1, "previous");
    /** The next demo. */
    public static final Action NEXT = Action.digital(PREVIOUS.id() + 1, "next");
    /** Shows or hides the panel. */
    public static final Action PANEL = Action.digital(NEXT.id() + 1, "panel");
    /** The next language. */
    public static final Action LANGUAGE = Action.digital(PANEL.id() + 1, "language");
    /** The next display. */
    public static final Action DISPLAY = Action.digital(LANGUAGE.id() + 1, "display");
    /** Back to the menu, out of the program. */
    public static final Action QUIT = Action.digital(DISPLAY.id() + 1, "quit");
    /** The pointer pressed. */
    public static final Action CLICK = Action.digital(QUIT.id() + 1, "click");

    /** The center of the frame, as a part of its size. */
    private static final double HALF = 0.5;
    /** Distance from the center of the frame at which a held pointer steers fully, as a part of its size. */
    private static final double REACH = 0.25;

    /**
     * Creates the bindings.
     *
     * @return The bindings.
     */
    private static Bindings createBindings()
    {
        return new BindingsBuilder().bind(LEFT, Key.LEFT, Key.A, GamepadButton.DPAD_LEFT)
                                    .bind(RIGHT, Key.RIGHT, Key.D, GamepadButton.DPAD_RIGHT)
                                    .bind(UP, Key.UP, Key.W, GamepadButton.DPAD_UP)
                                    .bind(DOWN, Key.DOWN, Key.S, GamepadButton.DPAD_DOWN)
                                    .bind(STICK_X, GamepadAxis.LEFT_X)
                                    .bindNegative(STICK_Y, GamepadAxis.LEFT_Y)
                                    .bind(FIRST, Key.SPACE, Key.ENTER, GamepadButton.A)
                                    .bind(SECOND, Key.X, GamepadButton.X)
                                    .bind(PREVIOUS, Key.P, Key.PAGE_UP, GamepadButton.LEFT_SHOULDER)
                                    .bind(NEXT, Key.N, Key.PAGE_DOWN, GamepadButton.RIGHT_SHOULDER)
                                    .bind(PANEL, Key.H, GamepadButton.Y)
                                    .bind(LANGUAGE, Key.L)
                                    .bind(DISPLAY, Key.F)
                                    .bind(QUIT, Key.ESCAPE, Key.BACK, GamepadButton.B)
                                    .bind(CLICK, PointerButton.LEFT)
                                    .build();
    }

    /**
     * Returns the actions of the demos.
     *
     * @return The actions, unmodifiable, in the order of their identifiers.
     */
    public static List<Action> getActions()
    {
        return createBindings().getActions();
    }

    /** The input. */
    private final MenuInput input = new MenuInput(createBindings());
    /** {@code true} while the pointer pressed belongs to the panel. */
    private boolean taken;
    /** The action tapped on the panel at this step, {@code null} for none. */
    private Action tapped;
    /** {@code true} while the demo keeps the keys for itself. */
    private boolean reserved;
    /** The action that the keys still give while they are reserved, {@code null} for none. */
    private Action spared;
    /** The platform, {@code null} if not set. */
    private Platform platform;
    /** The keyboard, {@code null} if the platform has none. */
    private InputDevice keyboard;
    /** The places of the gamepads. */
    private List<InputDevice> gamepads = List.of();

    /**
     * Creates the controls.
     */
    public DemoControls()
    {
        super();
    }

    /**
     * Returns the input.
     *
     * @return The input.
     */
    public MenuInput getInput()
    {
        return input;
    }

    /**
     * Returns the state of the input.
     *
     * @return The state.
     */
    private InputState getState()
    {
        return input.getState();
    }

    /**
     * Gives the pointer to the panel until it is released: the demo does not see it.
     *
     * @param action The action of the button under the pointer, {@code null} for none.
     */
    public void take(Action action)
    {
        taken = true;
        tapped = action;
    }

    /**
     * Ends a step: what was tapped on the panel is over.
     */
    public void endStep()
    {
        tapped = null;
        if (!getState().isDown(CLICK))
        {
            taken = false;
        }
    }

    /**
     * Checks if an action was pressed since the last step, by a key, a button or a tap on the panel.
     *
     * @param action The action.
     * @return {@code true} if it was.
     */
    public boolean wasPressed(Action action)
    {
        return action.equals(tapped) || (!reserved || action.equals(spared)) && input.wasPressed(action);
    }

    /**
     * Keeps the keys for the demo, which types a text or shows every key: they give no action any more, the buttons of
     * the panel still do.
     *
     * @param kept The action that the keys still give, {@code null} for none.
     */
    public void reserve(Action kept)
    {
        reserved = true;
        spared = kept;
    }

    /**
     * Gives the keys back to the actions.
     */
    public void free()
    {
        reserved = false;
        spared = null;
    }

    /**
     * Sets the platform, for the demos that type a text and show the keys.
     *
     * @param newPlatform The platform.
     * @param newKeyboard The keyboard, {@code null} if the platform has none.
     */
    public void setPlatform(Platform newPlatform, InputDevice newKeyboard)
    {
        platform = newPlatform;
        keyboard = newKeyboard;
    }

    /**
     * Returns the platform, which opens the on-screen keyboard.
     *
     * @return The platform, {@code null} if not set.
     */
    public Platform getPlatform()
    {
        return platform;
    }

    /**
     * Sets the places of the gamepads, for the demo that shows them.
     *
     * @param places The places, each with a gamepad or not.
     */
    public void setGamepads(List<InputDevice> places)
    {
        gamepads = places;
    }

    /**
     * Returns what a key prints on the keyboard of the player.
     *
     * @param code The code of the key.
     * @return The character, {@code null} if not known.
     */
    public String getKeyCharacter(int code)
    {
        return keyboard == null ? null : keyboard.getKeyCharacter(code);
    }

    /**
     * Returns the places of the gamepads.
     *
     * @return The places, each with a gamepad or not.
     */
    public List<InputDevice> getGamepads()
    {
        return gamepads;
    }

    /**
     * Checks if the pointer is pressed on the demo.
     *
     * @return {@code true} if it is.
     */
    public boolean isPointing()
    {
        return !taken && getState().isDown(CLICK);
    }

    /**
     * Checks if the pointer was pressed on the demo since the last step.
     *
     * @return {@code true} if it was.
     */
    public boolean wasPointed()
    {
        return !taken && input.wasPressed(CLICK);
    }

    /**
     * Returns the horizontal place of the pointer.
     *
     * @return The place, in pixels from the left.
     */
    public double getPointerX()
    {
        return input.getPointerX();
    }

    /**
     * Returns the vertical place of the pointer.
     *
     * @return The place, in pixels from the top.
     */
    public double getPointerY()
    {
        return input.getPointerY();
    }

    /**
     * Checks if a key moves, for one step at least, even released before that step.
     *
     * @param action The action of the key.
     * @return {@code true} if it does.
     */
    private boolean isHeld(Action action)
    {
        return getState().isDown(action) || input.wasPressed(action);
    }

    /**
     * Returns an axis of the keys and of the stick.
     *
     * @param less The action of the negative direction.
     * @param more The action of the positive direction.
     * @param stick The action of the stick.
     * @return The axis, in {@code [-1, 1]}.
     */
    private double getAxis(Action less, Action more, Action stick)
    {
        double axis = getState().getValue(stick);
        if (isHeld(less))
        {
            axis -= 1.0;
        }
        if (isHeld(more))
        {
            axis += 1.0;
        }
        return Math.clamp(axis, -1.0, 1.0);
    }

    /**
     * Returns the horizontal direction of the keys and of the stick.
     *
     * @return The direction, in {@code [-1, 1]}, positive to the right.
     */
    public double getMoveX()
    {
        return getAxis(LEFT, RIGHT, STICK_X);
    }

    /**
     * Returns the vertical direction of the keys and of the stick.
     *
     * @return The direction, in {@code [-1, 1]}, positive up.
     */
    public double getMoveY()
    {
        return getAxis(DOWN, UP, STICK_Y);
    }

    /**
     * Returns whether the keys or the stick ask for a direction.
     *
     * @return {@code true} if they do.
     */
    public boolean isMoving()
    {
        return Math.abs(getMoveX()) + Math.abs(getMoveY()) > 0.0;
    }

    /**
     * Returns the horizontal direction, which a pointer held beside the center of the frame gives too.
     *
     * @return The direction, in {@code [-1, 1]}, positive to the right.
     */
    public double getSteerX()
    {
        final double held = isPointing() ? (getPointerX() / DemoKit.WIDTH - HALF) / REACH : 0.0;
        return Math.clamp(getMoveX() + held, -1.0, 1.0);
    }

    /**
     * Returns the vertical direction, which a pointer held over or under the center of the frame gives too.
     *
     * @return The direction, in {@code [-1, 1]}, positive up.
     */
    public double getSteerY()
    {
        final double held = isPointing() ? (HALF - getPointerY() / DemoKit.HEIGHT) / REACH : 0.0;
        return Math.clamp(getMoveY() + held, -1.0, 1.0);
    }
}
