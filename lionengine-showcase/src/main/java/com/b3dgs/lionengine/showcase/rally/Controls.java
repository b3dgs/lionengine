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
package com.b3dgs.lionengine.showcase.rally;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;

/**
 * The input of the game: its actions, their bindings, and the capture of a key for the menu.
 *
 * <p>
 * The game reads actions only. One {@link InputState} receives the keyboard and the mouse; the mouse player reads the
 * pointer and {@link #CLICK}, the keyboard player {@link #MOVE} and {@link #SERVE}. {@link #MOVE} is analog: its keys
 * follow the view ({@link Settings#KEY_UP} and {@link Settings#KEY_DOWN} in the horizontal view,
 * {@link Settings#KEY_LEFT} and {@link Settings#KEY_RIGHT} in the vertical one), so {@link #apply(Settings)} builds the
 * bindings again when the view or a key changes. The menu keys are fixed: arrows, {@code ENTER}, {@code ESCAPE},
 * {@code TAB}.
 * </p>
 *
 * <p>
 * To bind a key, the menu swaps in, for a moment, bindings with one action per key ({@link #startCapture()}), and reads
 * which one was pressed ({@link #pollCapture()}).
 * </p>
 */
final class Controls
{
    /** Code returned by {@link #pollCapture()} while no key was pressed. */
    static final int NONE = -1;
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

    /** The mouse pointer. */
    private static final int MOUSE = 0;

    /**
     * Builds the bindings of the game for the current view and keys.
     *
     * @param settings The settings.
     * @return The bindings.
     */
    static Bindings bindings(Settings settings)
    {
        final boolean horizontal = settings.getView() == Settings.View.HORIZONTAL;
        final int negative = settings.getKey(horizontal ? Settings.KEY_UP : Settings.KEY_LEFT);
        final int positive = settings.getKey(horizontal ? Settings.KEY_DOWN : Settings.KEY_RIGHT);
        return new BindingsBuilder().bind(MOVE, negative, -1)
                                    .bind(MOVE, positive, 1)
                                    .bind(SERVE, settings.getKey(Settings.KEY_SERVE))
                                    .bind(CLICK, PointerButton.LEFT)
                                    .bind(UP, Key.UP)
                                    .bind(DOWN, Key.DOWN)
                                    .bind(LEFT, Key.LEFT)
                                    .bind(RIGHT, Key.RIGHT)
                                    .bind(CONFIRM, Key.ENTER)
                                    .bind(BACK, Key.ESCAPE)
                                    .bind(ROTATE, Key.TAB)
                                    .build();
    }

    /**
     * Tells whether a value is the code of a key; the key codes follow each other from {@link Key#A}.
     *
     * @param code The value.
     * @return {@code true} for a key code.
     */
    private static boolean isKey(int code)
    {
        return InputCodes.isCode(code) && InputCodes.getName(code).startsWith(InputCodes.KEY_PREFIX);
    }

    /** Action state of the keyboard and the mouse. */
    private final InputState state;
    /** Key codes, one per capture action. */
    private final int[] captureCodes;
    /** Capture actions, one per key. */
    private final Action[] captureActions;
    /** Bindings of the capture actions. */
    private final Bindings capture;
    /** {@code true} while a key is captured. */
    private boolean capturing;
    /** {@code true} once no key is held since the capture started. */
    private boolean armed;
    /** Pointer position at the previous step, in logical-frame pixels. */
    private double pointerX;
    /** Pointer position at the previous step, in logical-frame pixels. */
    private double pointerY;
    /** {@code true} if the pointer moved at the last step. */
    private boolean pointerMoved;

    /**
     * Creates the input of the game.
     *
     * @param settings The settings giving the view and the keys.
     */
    Controls(Settings settings)
    {
        state = new InputState(bindings(settings));
        int count = 0;
        while (isKey(Key.A + count))
        {
            count++;
        }
        captureCodes = new int[count];
        captureActions = new Action[count];
        final BindingsBuilder builder = new BindingsBuilder();
        for (int i = 0; i < count; i++)
        {
            captureCodes[i] = Key.A + i;
            captureActions[i] = new Action(i, InputCodes.getName(captureCodes[i]), ActionKind.DIGITAL);
            builder.bind(captureActions[i], captureCodes[i]);
        }
        capture = builder.build();
    }

    /**
     * Advances the action state to the next step; called once per update step, before the scene.
     */
    void advance()
    {
        state.advance();
        final double x = state.getPointerX(MOUSE);
        final double y = state.getPointerY(MOUSE);
        pointerMoved = Double.compare(x, pointerX) != 0 || Double.compare(y, pointerY) != 0;
        pointerX = x;
        pointerY = y;
    }

    /**
     * Builds the bindings again after a change of view or key.
     *
     * @param settings The settings.
     */
    void apply(Settings settings)
    {
        state.setBindings(bindings(settings));
    }

    /**
     * Starts capturing the next key pressed.
     */
    void startCapture()
    {
        capturing = true;
        armed = false;
        state.setBindings(capture);
    }

    /**
     * Returns the key pressed at this step while capturing. The capture starts once every key is released, so the key
     * that started it ({@code ENTER}) is not captured.
     *
     * @return The key code, {@link #NONE} if none.
     */
    int pollCapture()
    {
        int code = NONE;
        if (armed)
        {
            for (int i = 0; i < captureActions.length && code == NONE; i++)
            {
                if (state.wasPressed(captureActions[i]))
                {
                    code = captureCodes[i];
                }
            }
        }
        else
        {
            armed = !isAnyKeyDown();
        }
        return code;
    }

    /**
     * Tells whether a key is held.
     *
     * @return {@code true} if a capture action is down.
     */
    private boolean isAnyKeyDown()
    {
        boolean down = false;
        for (int i = 0; i < captureActions.length && !down; i++)
        {
            down = state.isDown(captureActions[i]);
        }
        return down;
    }

    /**
     * Stops capturing and restores the game bindings.
     *
     * @param settings The settings, with the captured key.
     */
    void stopCapture(Settings settings)
    {
        capturing = false;
        apply(settings);
    }

    /**
     * Tells whether a key is being captured.
     *
     * @return {@code true} between {@link #startCapture()} and {@link #stopCapture(Settings)}.
     */
    boolean isCapturing()
    {
        return capturing;
    }

    /**
     * Tells whether an action was pressed at this step.
     *
     * @param action The action, a digital one of the game bindings.
     * @return {@code true} if pressed at this step.
     */
    boolean wasPressed(Action action)
    {
        return !capturing && state.wasPressed(action);
    }

    /**
     * Returns the value of {@link #MOVE}.
     *
     * @return The value, from {@code -1} to {@code 1}.
     */
    double getMove()
    {
        return capturing ? 0.0 : state.getValue(MOVE);
    }

    /**
     * Tells whether the mouse pointer moved at the last step, inside the presented frame.
     *
     * @return {@code true} if it moved inside.
     */
    boolean hasPointerMoved()
    {
        return pointerMoved && state.isPointerInside(MOUSE);
    }

    /**
     * Returns the horizontal position of the mouse pointer.
     *
     * @return The position in logical-frame pixels.
     */
    double getPointerX()
    {
        return pointerX;
    }

    /**
     * Returns the vertical position of the mouse pointer.
     *
     * @return The position in logical-frame pixels.
     */
    double getPointerY()
    {
        return pointerY;
    }

    /**
     * Returns the action state, to attach the input devices to.
     *
     * @return The state.
     */
    InputState getState()
    {
        return state;
    }
}
