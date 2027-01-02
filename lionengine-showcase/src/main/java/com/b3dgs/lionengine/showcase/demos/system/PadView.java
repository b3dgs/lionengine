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
package com.b3dgs.lionengine.showcase.demos.system;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.demos.DemoKit;

/**
 * The mouse and the gamepad of the demo of the devices.
 *
 * @since 11.0.0
 */
final class PadView
{
    /** The buttons drawn as circles. */
    private static final int[] ROUND_BUTTONS =
    {
        GamepadButton.A, GamepadButton.B, GamepadButton.X, GamepadButton.Y, GamepadButton.DPAD_UP,
        GamepadButton.DPAD_DOWN, GamepadButton.DPAD_LEFT, GamepadButton.DPAD_RIGHT, GamepadButton.BACK,
        GamepadButton.START, GamepadButton.LEFT_SHOULDER, GamepadButton.RIGHT_SHOULDER
    };
    /** The labels of these buttons. */
    private static final String[] LABELS =
    {
        "A", "B", "X", "Y", "^", "V", "<", ">", "", "", "LB", "RB"
    };
    /** The place of these buttons from the middle of the gamepad and their radius, in pixels. */
    private static final int[][] PLACES =
    {
        {
            76, 14, 9
        },
        {
            94, -4, 9
        },
        {
            58, -4, 9
        },
        {
            76, -22, 9
        },
        {
            -38, 16, 8
        },
        {
            -38, 48, 8
        },
        {
            -54, 32, 8
        },
        {
            -22, 32, 8
        },
        {
            -16, -12, 5
        },
        {
            16, -12, 5
        },
        {
            -76, -46, 12
        },
        {
            76, -46, 12
        }
    };
    /** The places of the two sticks from the middle of the gamepad, in pixels. */
    private static final int[][] STICK_PLACES =
    {
        {
            -76, -4
        },
        {
            38, 32
        }
    };
    /** The middle of the gamepad, in pixels. */
    private static final int PAD_X = 496;
    /** The middle of the gamepad, in pixels. */
    private static final int PAD_Y = 242;
    /** The radius of its two sides, in pixels. */
    private static final int SIDE = 46;
    /** The distance of its sides from its middle, in pixels. */
    private static final int SPREAD = 76;
    /** The radius of a stick, in pixels. */
    private static final int STICK = 17;
    /** How far a stick moves, in pixels. */
    private static final int THROW = 9;
    /** The radius of the top of a stick, in pixels. */
    private static final int TOP = 10;
    /** The distance of the triggers from the middle, in pixels. */
    private static final int TRIGGER_X = 46;
    /** The place of the triggers above the middle, in pixels. */
    private static final int TRIGGER_Y = 66;
    /** The width of a trigger, in pixels. */
    private static final int TRIGGER_WIDTH = 30;
    /** The height of a trigger, in pixels. */
    private static final int TRIGGER_HEIGHT = 8;
    /** The left of the mouse, in pixels. */
    private static final int MOUSE_X = 466;
    /** The top of the mouse, in pixels. */
    private static final int MOUSE_Y = 52;
    /** The width of a button of the mouse, in pixels. */
    private static final int MOUSE_BUTTON = 26;
    /** The height of the buttons of the mouse, in pixels. */
    private static final int MOUSE_TOP = 34;
    /** The height of the back of the mouse, in pixels. */
    private static final int MOUSE_BACK = 48;
    /** The side of the wheel, in pixels. */
    private static final int WHEEL = 8;
    /** The space between two parts, in pixels. */
    private static final int GAP = 2;
    /** The top of a label from the middle of its button, in pixels. */
    private static final int LABEL = 4;
    /** The color of the bodies. */
    private static final int BODY = 0xFF232C4C;
    /** The color of the body of a gamepad that is missing. */
    private static final int MISSING = 0xFF1B2240;
    /** The color of a button. */
    private static final int UP = 0xFF46548A;
    /** The color of a button down. */
    private static final int DOWN = 0xFFFFC83C;
    /** The color of a label. */
    private static final int TEXT = 0xFFC8D4F0;
    /** The layer of the bodies. */
    private static final int LAYER = 1;
    /** How far an axis moves before it shows. */
    private static final float REST = 0.5F;

    /** What the demo is given. */
    private final DemoKit kit;
    /** The actions of the round buttons. */
    private final Action[] round;
    /** The actions of the axes of the sticks: left and right, across and along. */
    private final Action[] axes;
    /** The actions of the sticks pressed. */
    private final Action[] sticks;
    /** The actions of the triggers. */
    private final Action[] triggers;
    /** The actions of the mouse. */
    private final Action[] mouse;
    /** {@code true} if the player has a gamepad. */
    private boolean connected;

    /**
     * Creates the view.
     *
     * @param kit What the demo is given.
     * @param keys The actions of every key.
     */
    PadView(DemoKit kit, KeyActions keys)
    {
        super();

        this.kit = kit;
        round = keys.getAll(ROUND_BUTTONS);
        axes = keys.getAll(GamepadAxis.LEFT_X, GamepadAxis.LEFT_Y, GamepadAxis.RIGHT_X, GamepadAxis.RIGHT_Y);
        sticks = keys.getAll(GamepadButton.LEFT_STICK, GamepadButton.RIGHT_STICK);
        triggers = keys.getAll(GamepadAxis.LEFT_TRIGGER, GamepadAxis.RIGHT_TRIGGER);
        mouse = keys.getAll(PointerButton.LEFT,
                            PointerButton.RIGHT,
                            PointerButton.MIDDLE,
                            PointerButton.WHEEL_UP,
                            PointerButton.WHEEL_DOWN);
    }

    /**
     * Tells whether the player has a gamepad.
     *
     * @param present {@code true} if one is connected.
     */
    void setConnected(boolean present)
    {
        connected = present;
    }

    /**
     * Returns the color of a button.
     *
     * @param state The state of the devices.
     * @param action The action of the button.
     * @return The color.
     */
    private static int getColor(InputState state, Action action)
    {
        return state.isDown(action) ? DOWN : UP;
    }

    /**
     * Draws the mouse.
     *
     * @param commands The commands of the frame.
     * @param state The state of the devices.
     */
    private void renderMouse(CommandBuffer commands, InputState state)
    {
        final int width = MOUSE_BUTTON - GAP;
        kit.fill(commands, LAYER, getColor(state, mouse[0]), MOUSE_X, MOUSE_Y, width, MOUSE_TOP);
        final double right = (double) MOUSE_X + MOUSE_BUTTON;
        kit.fill(commands, LAYER, getColor(state, mouse[1]), right, MOUSE_Y, width, MOUSE_TOP);
        final int back = MOUSE_Y + MOUSE_TOP + GAP;
        kit.fill(commands, LAYER, BODY, MOUSE_X, back, (double) MOUSE_BUTTON + width, MOUSE_BACK);
        final int middle = MOUSE_X + MOUSE_BUTTON - 1;
        for (int i = 2; i < mouse.length; i++)
        {
            final int rank = i == 2 ? 1 : (i - 2 - 1) * 2;
            kit.fill(commands,
                     LAYER + 1,
                     getColor(state, mouse[i]),
                     middle - WHEEL / 2.0,
                     MOUSE_Y + GAP + rank * (WHEEL + 1.0),
                     WHEEL,
                     WHEEL);
        }
    }

    /**
     * Draws the sticks and the triggers of the gamepad.
     *
     * @param commands The commands of the frame.
     * @param state The state of the devices.
     */
    private void renderAxes(CommandBuffer commands, InputState state)
    {
        final Shapes pen = kit.getShapes();
        for (int i = 0; i < sticks.length; i++)
        {
            final double x = (double) PAD_X + STICK_PLACES[i][0];
            final double y = (double) PAD_Y + STICK_PLACES[i][1];
            final double moveX = state.getValue(axes[2 * i]);
            final double moveY = state.getValue(axes[2 * i + 1]);
            pen.layer(LAYER + 1).color(MISSING).fillCircle(commands, (float) x, (float) y, STICK);
            pen.layer(LAYER + 2).color(Math.hypot(moveX, moveY) > REST ? DOWN : getColor(state, sticks[i]));
            pen.fillCircle(commands, (float) (x + moveX * THROW), (float) (y + moveY * THROW), TOP);
            final double left = PAD_X + (i * 2 - 1) * TRIGGER_X - TRIGGER_WIDTH / 2.0;
            final double top = (double) PAD_Y - TRIGGER_Y;
            kit.fill(commands, LAYER, UP, left, top, TRIGGER_WIDTH, TRIGGER_HEIGHT);
            final double pulled = Math.clamp(state.getValue(triggers[i]), 0.0, 1.0);
            kit.fill(commands, LAYER + 1, DOWN, left, top, TRIGGER_WIDTH * pulled, TRIGGER_HEIGHT);
        }
    }

    /**
     * Draws the mouse and the gamepad.
     *
     * @param commands The commands of the frame.
     * @param state The state of the devices.
     */
    void render(CommandBuffer commands, InputState state)
    {
        renderMouse(commands, state);
        final Shapes pen = kit.getShapes();
        final int body = connected ? BODY : MISSING;
        pen.layer(LAYER).color(body);
        pen.fillCircle(commands, (float) ((double) PAD_X - SPREAD), PAD_Y, SIDE);
        pen.fillCircle(commands, (float) ((double) PAD_X + SPREAD), PAD_Y, SIDE);
        kit.fill(commands, LAYER, body, (double) PAD_X - SPREAD, (double) PAD_Y - SIDE, 2.0 * SPREAD, 2.0 * SIDE);
        final GameText text = kit.getGame().getText();
        for (int i = 0; i < round.length; i++)
        {
            final int[] place = PLACES[i];
            final int x = PAD_X + place[0];
            final int y = PAD_Y + place[1];
            pen.layer(LAYER + 1).color(getColor(state, round[i]));
            pen.fillCircle(commands, (float) x, (float) y, (float) place[2]);
            text.drawCentered(LABELS[i], x, (double) y - LABEL, 1, TEXT);
        }
        renderAxes(commands, state);
    }
}
