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
package com.b3dgs.lionengine.input.android;

import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.platform.android.AndroidInputListener;

/**
 * Input listener of the surface: reads the Android key, touch and joystick events and the window focus, and gives them
 * to the routing (REQ-IN-002, REQ-IN-004, REQ-IN-005, ADR-0098, ADR-0099, ADR-0122, ADR-0472).
 *
 * <p>
 * Keys: a key down or up, with its source (gamepad class or not), device id and repeat count; other key actions are
 * passed on. A key down of a source that is not a gamepad also gives its character, if it has one, as typed text; the
 * input method gives its own while the text entry is started. Touches: a pointer going down starts a touch at its
 * position, a move posts the position of every pointer, a pointer going up ends its touch, a cancel ends them all;
 * positions are those of the event, in pixels of the surface. Joystick: a move event of a source with the joystick
 * class sets the axes of its gamepad, the left stick from {@link MotionEvent#AXIS_X} and {@link MotionEvent#AXIS_Y},
 * the right stick from {@link MotionEvent#AXIS_Z} and {@link MotionEvent#AXIS_RZ} (the standard layout of Android),
 * each trigger from the larger of its trigger axis and its brake or gas axis (some gamepads report one, some the
 * other), and the D-pad from the hat; other generic motions (a hovering mouse) are passed on. Focus loss releases
 * everything held. Every event first posts again what the gamepad slots could not post ({@link
 * AndroidGamepads#recover()}). Main thread.
 * </p>
 */
final class AndroidListener implements AndroidInputListener
{
    /** Routing of the events. */
    private final AndroidRouter router;

    /**
     * Creates the listener.
     *
     * @param router The routing of the events.
     */
    AndroidListener(AndroidRouter router)
    {
        this.router = router;
    }

    /**
     * Tells whether a source has a class.
     *
     * @param source The source of an event.
     * @param type The source type, such as {@link InputDevice#SOURCE_GAMEPAD}.
     * @return {@code true} if the source has every bit of the type.
     */
    static boolean isFrom(int source, int type)
    {
        return (source & type) == type;
    }

    /**
     * Tells whether a gamepad has an axis for its triggers: one of the four this listener reads.
     *
     * @param id The Android device id.
     * @return {@code true} if it has one, or if it is gone.
     */
    static boolean hasTriggerAxes(int id)
    {
        final InputDevice device = InputDevice.getDevice(id);
        return device == null
               || device.getMotionRange(MotionEvent.AXIS_LTRIGGER) != null
               || device.getMotionRange(MotionEvent.AXIS_BRAKE) != null
               || hasRightTriggerAxis(device);
    }

    /**
     * Tells whether a gamepad has an axis for its right trigger.
     *
     * @param device The gamepad.
     * @return {@code true} if it has one.
     */
    private static boolean hasRightTriggerAxis(InputDevice device)
    {
        return device.getMotionRange(MotionEvent.AXIS_RTRIGGER) != null
               || device.getMotionRange(MotionEvent.AXIS_GAS) != null;
    }

    @Override
    public boolean onKey(KeyEvent event)
    {
        router.getGamepads().recover();
        final int action = event.getAction();
        boolean consumed = false;
        if (action == KeyEvent.ACTION_DOWN && !isFrom(event.getSource(), InputDevice.SOURCE_GAMEPAD))
        {
            // A dead key sets the combining bit: its negative value is no character.
            router.type(event.getUnicodeChar());
        }
        if (action == KeyEvent.ACTION_DOWN && event.getKeyCode() == KeyEvent.KEYCODE_DEL)
        {
            // Repeats included, unlike the press.
            router.getKeys().erase(1);
        }
        if (action == KeyEvent.ACTION_DOWN || action == KeyEvent.ACTION_UP)
        {
            consumed = router.key(event.getKeyCode(),
                                  isFrom(event.getSource(), InputDevice.SOURCE_GAMEPAD),
                                  event.getDeviceId(),
                                  action == KeyEvent.ACTION_DOWN,
                                  event.getRepeatCount());
        }
        return consumed;
    }

    @Override
    public boolean onTouch(MotionEvent event)
    {
        router.getGamepads().recover();
        final AndroidTouches touches = router.getTouches();
        switch (event.getActionMasked())
        {
            case MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
            {
                final int index = event.getActionIndex();
                touches.down(event.getPointerId(index), event.getX(index), event.getY(index));
            }
            case MotionEvent.ACTION_MOVE ->
            {
                for (int index = 0; index < event.getPointerCount(); index++)
                {
                    touches.move(event.getPointerId(index), event.getX(index), event.getY(index));
                }
            }
            case MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP ->
            {
                final int index = event.getActionIndex();
                touches.up(event.getPointerId(index), event.getX(index), event.getY(index));
            }
            case MotionEvent.ACTION_CANCEL -> touches.cancel();
            default ->
            {
                // Other actions carry no touch.
            }
        }
        return true;
    }

    @Override
    public boolean onGenericMotion(MotionEvent event)
    {
        router.getGamepads().recover();
        final boolean joystick = isFrom(event.getSource(), InputDevice.SOURCE_JOYSTICK)
                                 && event.getActionMasked() == MotionEvent.ACTION_MOVE;
        if (joystick)
        {
            final int id = event.getDeviceId();
            final AndroidGamepads gamepads = router.getGamepads();
            gamepads.axis(id, GamepadAxis.LEFT_X, event.getAxisValue(MotionEvent.AXIS_X));
            gamepads.axis(id, GamepadAxis.LEFT_Y, event.getAxisValue(MotionEvent.AXIS_Y));
            gamepads.axis(id, GamepadAxis.RIGHT_X, event.getAxisValue(MotionEvent.AXIS_Z));
            gamepads.axis(id, GamepadAxis.RIGHT_Y, event.getAxisValue(MotionEvent.AXIS_RZ));
            gamepads.trigger(id,
                             GamepadAxis.LEFT_TRIGGER,
                             trigger(event, MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE));
            gamepads.trigger(id,
                             GamepadAxis.RIGHT_TRIGGER,
                             trigger(event, MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS));
            gamepads.hat(id, event.getAxisValue(MotionEvent.AXIS_HAT_X), event.getAxisValue(MotionEvent.AXIS_HAT_Y));
        }
        return joystick;
    }

    @Override
    public void onText(String text)
    {
        router.text(text);
    }

    @Override
    public void onErase(int characters)
    {
        router.erase(characters);
    }

    @Override
    public void onComposition(String text, int caret)
    {
        router.getKeys().compose(text, caret);
    }

    @Override
    public void onFocusChanged(boolean focused)
    {
        router.getGamepads().recover();
        if (focused)
        {
            router.focusGained();
        }
        else
        {
            router.focusLost();
        }
    }

    /**
     * Returns the value of a trigger: the larger of its trigger axis and its other axis.
     *
     * @param event The joystick event.
     * @param trigger The trigger axis.
     * @param other The brake or gas axis.
     * @return The raw value of the trigger.
     */
    private static double trigger(MotionEvent event, int trigger, int other)
    {
        return Math.max(event.getAxisValue(trigger), event.getAxisValue(other));
    }
}
