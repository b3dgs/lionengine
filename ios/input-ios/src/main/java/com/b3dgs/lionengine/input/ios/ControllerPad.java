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
package com.b3dgs.lionengine.input.ios;

import org.robovm.apple.gamecontroller.GCControllerButtonInput;
import org.robovm.apple.gamecontroller.GCControllerDirectionPad;
import org.robovm.apple.gamecontroller.GCExtendedGamepad;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;

/**
 * Gamepad of the framework {@code GameController}, whose buttons are named by their place on the pad as those of
 * {@link GamepadButton}; its sticks are positive upward, turned here to the engine convention. Main thread.
 */
final class ControllerPad implements Pad
{
    /** Buttons, by code less {@link GamepadButton#A}, {@code null} for one the pad lacks. */
    private final GCControllerButtonInput[] buttons;
    /** Left stick. */
    private final GCControllerDirectionPad left;
    /** Right stick. */
    private final GCControllerDirectionPad right;
    /** Left trigger. */
    private final GCControllerButtonInput leftTrigger;
    /** Right trigger. */
    private final GCControllerButtonInput rightTrigger;

    /**
     * Creates the state of a gamepad.
     *
     * @param pad The gamepad.
     */
    ControllerPad(GCExtendedGamepad pad)
    {
        super();
        final GCControllerDirectionPad cross = pad.getDpad();
        buttons = new GCControllerButtonInput[GamepadButton.BACK - GamepadButton.A + 1];
        set(GamepadButton.A, pad.getButtonA());
        set(GamepadButton.B, pad.getButtonB());
        set(GamepadButton.X, pad.getButtonX());
        set(GamepadButton.Y, pad.getButtonY());
        set(GamepadButton.LEFT_SHOULDER, pad.getLeftShoulder());
        set(GamepadButton.RIGHT_SHOULDER, pad.getRightShoulder());
        set(GamepadButton.LEFT_STICK, pad.getLeftThumbstickButton());
        set(GamepadButton.RIGHT_STICK, pad.getRightThumbstickButton());
        set(GamepadButton.DPAD_UP, cross.getUp());
        set(GamepadButton.DPAD_DOWN, cross.getDown());
        set(GamepadButton.DPAD_LEFT, cross.getLeft());
        set(GamepadButton.DPAD_RIGHT, cross.getRight());
        set(GamepadButton.START, pad.getButtonMenu());
        set(GamepadButton.BACK, pad.getButtonOptions());
        left = pad.getLeftThumbstick();
        right = pad.getRightThumbstick();
        leftTrigger = pad.getLeftTrigger();
        rightTrigger = pad.getRightTrigger();
    }

    /**
     * Keeps a button.
     *
     * @param code The code.
     * @param button The button, {@code null} if the pad lacks it.
     */
    private void set(int code, GCControllerButtonInput button)
    {
        buttons[code - GamepadButton.A] = button;
    }

    @Override
    public boolean isPressed(int code)
    {
        final GCControllerButtonInput button = buttons[code - GamepadButton.A];
        return button != null && button.isPressed();
    }

    @Override
    public double getAxis(int code)
    {
        return switch (code)
        {
            case GamepadAxis.LEFT_X -> left.getXAxis().getValue();
            case GamepadAxis.LEFT_Y -> -left.getYAxis().getValue();
            case GamepadAxis.RIGHT_X -> right.getXAxis().getValue();
            case GamepadAxis.RIGHT_Y -> -right.getYAxis().getValue();
            case GamepadAxis.LEFT_TRIGGER -> leftTrigger.getValue();
            default -> rightTrigger.getValue();
        };
    }
}
