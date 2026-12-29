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

import java.util.List;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputDevice;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.ridge.Command;
import com.b3dgs.lionengine.showcase.ridge.Crop;
import com.b3dgs.lionengine.showcase.ridge.Pouch;
import com.b3dgs.lionengine.ui.UiActions;

/**
 * The input of the game, as the scenes use it: what the person who plays asks its cart, and the buttons that pause,
 * confirm and leave.
 *
 * <p>
 * The crews play in turn, so every device plays the one whose turn it is: the keyboard, the mouse and each gamepad
 * plugged in. The mouse points the barrel once it moved ({@link #isPointing()}): the scene, which knows where the world
 * is seen, turns the place of the pointer into an angle.
 * </p>
 *
 * <p>
 * Runtime thread only; reading the input of a step allocates nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Controls
{
    /** Part of the way of a stick from which it asks something. */
    private static final double THRESHOLD = 0.4;

    /**
     * Returns the actions the game declares.
     *
     * @return The actions of its default bindings.
     */
    public static List<Action> getActions()
    {
        return Actions.create().getActions();
    }

    /**
     * Returns the actions that play the menu.
     *
     * @return The actions.
     */
    public static UiActions getMenuActions()
    {
        return new UiActions(Actions.UP,
                             Actions.DOWN,
                             Actions.LEFT,
                             Actions.RIGHT,
                             Actions.CONFIRM,
                             Actions.BACK,
                             Actions.CLICK);
    }

    /**
     * Returns the way an analog action asks for.
     *
     * @param value The value of the action, from {@code -1} to {@code 1}.
     * @return {@code -1}, {@code 0} or {@code 1}.
     */
    private static int getWay(double value)
    {
        return Math.abs(value) < THRESHOLD ? 0 : (int) Math.signum(value);
    }

    /**
     * Returns the next crop there is one of.
     *
     * @param pouch The crops of the crew.
     * @param current The crop chosen.
     * @param step {@code 1} for the next one, {@code -1} for the one before.
     * @return The crop, the current one when there is no other.
     */
    private static Crop cycle(Pouch pouch, Crop current, int step)
    {
        int rank = current.ordinal();
        do
        {
            rank = Math.floorMod(rank + step, Crop.COUNT);
        }
        while (rank != current.ordinal() && !pouch.has(Crop.get(rank)));
        return Crop.get(rank);
    }

    /** The state of every device. */
    private final MenuInput input = new MenuInput(Actions.create());
    /** {@code true} while the last button pressed is one of a gamepad. */
    private boolean padUsed;

    /**
     * Creates the input of the game.
     */
    public Controls()
    {
        super();
    }

    /**
     * Assigns the built-in device of the platform to the players, for the rumble.
     *
     * @param device The device, the vibrator of the phone on Android.
     */
    public void attachBuiltIn(InputDevice device)
    {
        input.getPlayer().assign(device);
    }

    /**
     * Attaches the gamepads: each one plays the menu and the crew whose turn it is.
     *
     * @param devices The gamepad slots.
     */
    public void attachGamepads(List<InputDevice> devices)
    {
        for (final InputDevice device : devices)
        {
            input.getPlayer().share(device);
        }
    }

    /**
     * Advances the input by one step, before the scene.
     */
    public void advance()
    {
        input.advance();
        final InputState state = input.getState();
        final int code = state.getPressedCode();
        if (InputCodes.isKey(code) || InputCodes.isPointer(code))
        {
            padUsed = false;
        }
        else if (code != InputState.NO_CODE || state.getPushedAxis() != InputState.NO_CODE)
        {
            padUsed = true;
        }
    }

    /**
     * Reads what the person asks the cart that plays, but the angle of the pointer.
     *
     * @param command The command to fill.
     * @param pouch The crops of the crew that plays.
     * @param crop The crop chosen.
     */
    public void read(Command command, Pouch pouch, Crop crop)
    {
        final InputState state = input.getState();
        command.clear();
        command.setDrive(getWay(state.getValue(Actions.DRIVE)));
        command.setTurn(getWay(state.getValue(Actions.TURN)));
        command.setCharge(state.isDown(Actions.CHARGE));
        if (state.wasPressed(Actions.NEXT))
        {
            command.setCrop(cycle(pouch, crop, 1));
        }
        else if (state.wasPressed(Actions.PREVIOUS))
        {
            command.setCrop(cycle(pouch, crop, -1));
        }
    }

    /**
     * Tells whether the pointer moved at this step, to point the barrel at it.
     *
     * @return {@code true} if it moved.
     */
    public boolean isPointing()
    {
        return input.hasPointerMoved();
    }

    /**
     * Returns the horizontal place of the pointer.
     *
     * @return The place, in pixels of the frame.
     */
    public double getPointerX()
    {
        return input.getPointerX();
    }

    /**
     * Returns the vertical place of the pointer.
     *
     * @return The place, in pixels of the frame.
     */
    public double getPointerY()
    {
        return input.getPointerY();
    }

    /**
     * Tells whether the whole map is asked for.
     *
     * @return {@code true} while it is.
     */
    public boolean isOverview()
    {
        return input.getState().isDown(Actions.OVERVIEW);
    }

    /**
     * Tells whether the pause was pressed at this step.
     *
     * @return {@code true} if pressed.
     */
    public boolean wasPause()
    {
        return input.wasPressed(Actions.PAUSE);
    }

    /**
     * Tells whether the confirmation was pressed at this step.
     *
     * @return {@code true} if pressed.
     */
    public boolean wasConfirm()
    {
        return input.wasPressed(Actions.CONFIRM);
    }

    /**
     * Tells whether the way back was pressed at this step.
     *
     * @return {@code true} if pressed.
     */
    public boolean wasBack()
    {
        return input.wasPressed(Actions.BACK);
    }

    /**
     * Tells whether the player used a gamepad last, to name its buttons rather than the keys.
     *
     * @return {@code true} from a button of a gamepad until a key or a click.
     */
    public boolean isPadUsed()
    {
        return padUsed;
    }

    /**
     * Returns the input of the menu.
     *
     * @return The input.
     */
    public MenuInput getInput()
    {
        return input;
    }
}
