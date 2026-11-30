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
package com.b3dgs.lionengine.examples.input;

import com.b3dgs.lionengine.Inbox;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.input.DeviceEvents;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerConversion;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * What the platform and its input adapters do in {@link PlayersExample}: the inbox of a loop, a keyboard and a gamepad
 * slot posting to it, and the script of their platform events (REQ-IN-005, REQ-MP-001, ADR-0099).
 */
final class PlayersPlatform
{
    /** Step that presses right on the keyboard. */
    private static final int KEYBOARD_RIGHT = 5;
    /** Step that plugs in the gamepad. */
    private static final int PLUG = 10;
    /** Step that taps the A button. */
    private static final int GAMEPAD_JUMP = 12;
    /** Step that pushes the stick fully left. */
    private static final int STICK_LEFT = 15;
    /** Step that presses jump on the keyboard. */
    private static final int KEYBOARD_JUMP = 20;
    /** Step that releases jump on the keyboard. */
    private static final int KEYBOARD_LAND = 22;
    /** Step at which the window loses the focus. */
    private static final int FOCUS_LOST = 30;
    /** Step at which the window has the focus again and both players press again. */
    private static final int AGAIN = 40;
    /** Step that unplugs the gamepad. */
    private static final int UNPLUG = 50;
    /** Step that releases right on the keyboard. */
    private static final int KEYBOARD_STOP = 60;
    /** Conversion of the gamepad slot, which has no pointer. */
    private static final PointerConversion NO_POINTER = new PointerConversion()
    {
        @Override
        public boolean contains(double deviceX, double deviceY)
        {
            return false;
        }

        @Override
        public double toLogicalX(double deviceX)
        {
            return deviceX;
        }

        @Override
        public double toLogicalY(double deviceY)
        {
            return deviceY;
        }
    };

    /** Inbox of the loop. */
    private final Inbox inbox;
    /** Keyboard of player 1, index {@code 0}, always connected. */
    private final DeviceEvents keyboard;
    /** Gamepad slot of player 2, created disconnected. */
    private final DeviceEvents gamepad;

    /**
     * Creates the inbox and the devices.
     *
     * @param log The log of the loop.
     */
    PlayersPlatform(Log log)
    {
        inbox = new GameLoop(LoopConfig.DEFAULT, log, step ->
        {
            // The example runs the steps itself.
        }, (alpha, delta) ->
        {
            // No rendering in this example.
        }).getInbox();
        keyboard = new DeviceEvents(inbox, DeviceEvents.DEFAULT_CAPACITY);
        gamepad = new DeviceEvents(inbox,
                                   DeviceEvents.DEFAULT_CAPACITY,
                                   NO_POINTER,
                                   PlayersExample.GAMEPAD_INDEX,
                                   false);
    }

    /**
     * Returns the inbox, delivered by the example before each step.
     *
     * @return The inbox.
     */
    Inbox getInbox()
    {
        return inbox;
    }

    /**
     * Returns the keyboard.
     *
     * @return The keyboard.
     */
    DeviceEvents getKeyboard()
    {
        return keyboard;
    }

    /**
     * Returns the gamepad slot.
     *
     * @return The gamepad slot.
     */
    DeviceEvents getGamepad()
    {
        return gamepad;
    }

    /**
     * Posts the platform events of a step, as the adapters do from their platform threads.
     *
     * @param step The step.
     */
    void post(int step)
    {
        switch (step)
        {
            case FOCUS_LOST ->
            {
                // Each adapter releases what its devices hold when the application loses the focus.
                keyboard.releaseAll();
                gamepad.releaseAll();
            }
            case AGAIN ->
            {
                // Keys and sticks still held after the focus came back count from their next press or move.
                keyboard.press(Key.D);
                gamepad.axis(GamepadAxis.LEFT_X, -1.0);
            }
            default ->
            {
                postKeyboard(step);
                postGamepad(step);
            }
        }
    }

    /**
     * Posts the keyboard events of a step.
     *
     * @param step The step.
     */
    private void postKeyboard(int step)
    {
        switch (step)
        {
            case KEYBOARD_RIGHT -> keyboard.press(Key.D);
            case KEYBOARD_JUMP -> keyboard.press(Key.W);
            case KEYBOARD_LAND -> keyboard.release(Key.W);
            case KEYBOARD_STOP -> keyboard.release(Key.D);
            default ->
            {
                // No keyboard event at this step.
            }
        }
    }

    /**
     * Posts the gamepad events of a step.
     *
     * @param step The step.
     */
    private void postGamepad(int step)
    {
        switch (step)
        {
            case PLUG -> gamepad.connect();
            case GAMEPAD_JUMP ->
            {
                gamepad.press(GamepadButton.A);
                gamepad.release(GamepadButton.A);
            }
            case STICK_LEFT -> gamepad.axis(GamepadAxis.LEFT_X, -1.0);
            case UNPLUG -> gamepad.disconnect();
            default ->
            {
                // No gamepad event at this step.
            }
        }
    }
}
