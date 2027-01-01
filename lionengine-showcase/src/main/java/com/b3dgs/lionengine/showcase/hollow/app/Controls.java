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
package com.b3dgs.lionengine.showcase.hollow.app;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.MenuInput;

/**
 * The input of the game: the keyboard moves the soldier, the mouse aims its blows and handles the backpack.
 *
 * <p>
 * The soldier walks with the arrows or W, A, S and D, runs while a shift key is held, swings toward the pointer while
 * the left button is held (or the space bar), raises its shield toward the pointer while the right button is held,
 * and drinks the flasks of its belt with the keys 1 to 4. The mouse wheel, {@code +} and {@code -} (and those of the
 * numeric keypad) zoom the camera in and out (ADR-0352). I or the
 * tabulation opens and closes the backpack; there, the left button picks and puts the items (half a stack while a
 * control key is held) and the right button uses one. In the menu the arrows or the pointer choose, Enter or a click
 * selects. P pauses, Escape closes the backpack, then leaves; so does the back key of Android.
 * </p>
 *
 * <p>
 * The keys of the walk, the run, the swing and the backpack are those of the {@link Settings}, which the menu changes
 * ({@link #apply(Settings)} builds the bindings again, ADR-0188). The arrows, the right shift and the tabulation keep
 * their role beside them as long as no slot of the settings takes them. The zoom in and the zoom out are slots too,
 * {@code +} and {@code -} by default, each of which also takes a notch of the wheel; the notches of the wheel and the
 * add and subtract keys of the keypad keep their zoom beside them on the same terms (ADR-0352).
 * </p>
 *
 * <p>
 * Played by touch once {@link #enableTouch()} is called (ADR-0184, ADR-0640): the left thumb walks and runs with the
 * stick of {@link TouchPad}, its virtual buttons pause and switch the inspect mode of the backpack, and the first
 * finger that touched down elsewhere is the pointer: the hunt swings at the nearest monster or the way the finger
 * slides, and the inventory screen reads its taps, long presses and carries ({@link TouchGesture}). Two fingers that
 * touched down elsewhere pinch to zoom the camera while the hunt runs (ADR-0353). In the menu, a tap chooses and
 * activates an option, as a click.
 * </p>
 */
final class Controls
{
    /** Walk right, or left when negative. */
    static final Action MOVE_X = new Action(0, "moveX", ActionKind.ANALOG);
    /** Walk up, or down when negative. */
    static final Action MOVE_Y = new Action(1, "moveY", ActionKind.ANALOG);
    /** Run. */
    static final Action RUN = new Action(2, "run", ActionKind.DIGITAL);
    /** Swing, from the keyboard. */
    static final Action SWING = new Action(RUN.id() + 1, "swing", ActionKind.DIGITAL);
    /** Open or close the backpack. */
    static final Action BAG = new Action(SWING.id() + 1, "bag", ActionKind.DIGITAL);
    /** Pick half of a stack. */
    static final Action SPLIT = new Action(BAG.id() + 1, "split", ActionKind.DIGITAL);
    /** Right button of the pointer: use an item in the backpack, raise the shield in a hunt. */
    static final Action USE = new Action(SPLIT.id() + 1, "use", ActionKind.DIGITAL);
    /** Menu: previous option. */
    static final Action UP = new Action(USE.id() + 1, "up", ActionKind.DIGITAL);
    /** Menu: next option. */
    static final Action DOWN = new Action(UP.id() + 1, "down", ActionKind.DIGITAL);
    /** Menu: previous value. */
    static final Action LEFT = new Action(DOWN.id() + 1, "left", ActionKind.DIGITAL);
    /** Menu: next value. */
    static final Action RIGHT = new Action(LEFT.id() + 1, "right", ActionKind.DIGITAL);
    /** Menu: activate the option; after a hunt: back to the menu. */
    static final Action CONFIRM = new Action(RIGHT.id() + 1, "confirm", ActionKind.DIGITAL);
    /** Close the backpack, go back to the menu, or quit from the menu. */
    static final Action BACK = new Action(CONFIRM.id() + 1, "back", ActionKind.DIGITAL);
    /** Pause or resume a hunt. */
    static final Action PAUSE = new Action(BACK.id() + 1, "pause", ActionKind.DIGITAL);
    /** Left button of the pointer: choice in the menu, swing in a hunt, pick and put in the backpack. */
    static final Action CLICK = new Action(PAUSE.id() + 1, "click", ActionKind.DIGITAL);
    /** Drink from the first cell of the belt; the other cells follow. */
    static final Action BELT_1 = new Action(CLICK.id() + 1, "belt1", ActionKind.DIGITAL);
    /** Drink from the second cell of the belt. */
    static final Action BELT_2 = new Action(BELT_1.id() + 1, "belt2", ActionKind.DIGITAL);
    /** Drink from the third cell of the belt. */
    static final Action BELT_3 = new Action(BELT_2.id() + 1, "belt3", ActionKind.DIGITAL);
    /** Drink from the fourth cell of the belt. */
    static final Action BELT_4 = new Action(BELT_3.id() + 1, "belt4", ActionKind.DIGITAL);
    /** Zoom the camera in: a press, or a notch of the wheel (ADR-0352). */
    static final Action ZOOM_IN = new Action(BELT_4.id() + 1, "zoomIn", ActionKind.DIGITAL);
    /** Zoom the camera out: a press, or a notch of the wheel (ADR-0352). */
    static final Action ZOOM_OUT = new Action(ZOOM_IN.id() + 1, "zoomOut", ActionKind.DIGITAL);
    /** Switch the inspect mode of the inventory screen: the information button of the touch play only. */
    static final Action INSPECT = new Action(ZOOM_OUT.id() + 1, "inspect", ActionKind.DIGITAL);
    /** Switch the split of a stack: the split button of the touch play only. */
    static final Action SPLIT_MODE = new Action(INSPECT.id() + 1, "splitMode", ActionKind.DIGITAL);

    /** The pointer: the mouse. */
    private static final int POINTER = 0;
    /** The actions of the belt, by cell. */
    private static final Action[] BELT =
    {
        BELT_1, BELT_2, BELT_3, BELT_4
    };

    /**
     * Creates the bindings of the game.
     *
     * @param settings The settings, with the keys of the hunt.
     * @return The bindings of the keyboard and the mouse.
     */
    static Bindings bindings(Settings settings)
    {
        final KeySlots keys = settings.getKeys();
        final BindingsBuilder builder = new BindingsBuilder();
        builder.bind(MOVE_Y, keys.get(Settings.UP))
               .bindNegative(MOVE_Y, keys.get(Settings.DOWN))
               .bindNegative(MOVE_X, keys.get(Settings.LEFT))
               .bind(MOVE_X, keys.get(Settings.RIGHT))
               .bind(RUN, keys.get(Settings.RUN))
               .bind(SWING, keys.get(Settings.SWING))
               .bind(BAG, keys.get(Settings.BAG))
               .bind(ZOOM_IN, keys.get(Settings.ZOOM_IN))
               .bind(ZOOM_OUT, keys.get(Settings.ZOOM_OUT))
               .bind(SPLIT, Key.CONTROL_LEFT, Key.CONTROL_RIGHT)
               .bind(USE, PointerButton.RIGHT);
        spare(builder, keys, MOVE_X, Key.LEFT, -1);
        spare(builder, keys, MOVE_X, Key.RIGHT, 1);
        spare(builder, keys, MOVE_Y, Key.UP, 1);
        spare(builder, keys, MOVE_Y, Key.DOWN, -1);
        spare(builder, keys, RUN, Key.SHIFT_RIGHT, 1);
        spare(builder, keys, BAG, Key.TAB, 1);
        spare(builder, keys, ZOOM_IN, PointerButton.WHEEL_UP, 1);
        spare(builder, keys, ZOOM_IN, Key.NUMPAD_ADD, 1);
        spare(builder, keys, ZOOM_OUT, PointerButton.WHEEL_DOWN, 1);
        spare(builder, keys, ZOOM_OUT, Key.NUMPAD_SUBTRACT, 1);
        builder.bind(BELT_1, Key.DIGIT_1)
               .bind(BELT_2, Key.DIGIT_2)
               .bind(BELT_3, Key.DIGIT_3)
               .bind(BELT_4, Key.DIGIT_4)
               .bind(UP, Key.UP, GamepadButton.DPAD_UP)
               .bind(DOWN, Key.DOWN, GamepadButton.DPAD_DOWN)
               .bind(LEFT, Key.LEFT, GamepadButton.DPAD_LEFT)
               .bind(RIGHT, Key.RIGHT, GamepadButton.DPAD_RIGHT);
        return builder.bind(CONFIRM, Key.ENTER, GamepadButton.A)
                      .bind(BACK, Key.ESCAPE, Key.BACK, GamepadButton.B)
                      .bind(PAUSE, Key.P)
                      .bind(CLICK, PointerButton.LEFT)
                      .declare(INSPECT)
                      .declare(SPLIT_MODE)
                      .build();
    }

    /**
     * Binds a spare key or wheel notch to an action, unless a slot of the settings took it.
     *
     * @param builder The builder of the bindings.
     * @param keys The keys of the settings.
     * @param action The action.
     * @param code The spare key or wheel notch.
     * @param sign The sign of the key for the action, {@code -1} or {@code 1}.
     */
    private static void spare(BindingsBuilder builder, KeySlots keys, Action action, int code, int sign)
    {
        boolean taken = false;
        for (int slot = 0; slot < keys.size(); slot++)
        {
            taken = taken || keys.get(slot) == code;
        }
        if (!taken)
        {
            if (sign < 0)
            {
                builder.bindNegative(action, code);
            }
            else
            {
                builder.bind(action, code);
            }
        }
    }

    /** Input of the keyboard and the pointer. */
    private final MenuInput input;
    /** The virtual buttons and the finger that aims, enabled when played by touch. */
    private final TouchPad touch;

    /**
     * Creates the input.
     *
     * @param settings The settings, with the keys of the hunt.
     */
    Controls(Settings settings)
    {
        input = new MenuInput(bindings(settings));
        touch = new TouchPad(input.getState());
    }

    /**
     * Builds the bindings again after a change of key.
     *
     * @param settings The settings, with the keys of the hunt.
     */
    void apply(Settings settings)
    {
        input.setBindings(bindings(settings));
    }

    /**
     * Plays by touch: enables the virtual buttons and the finger that aims.
     */
    void enableTouch()
    {
        touch.enable();
    }

    /**
     * Tells whether the game is played by touch.
     *
     * @return {@code true} once {@link #enableTouch()} was called.
     */
    boolean isTouch()
    {
        return touch.isEnabled();
    }

    /**
     * Advances the input by one update step and reads the fingers.
     */
    void advance()
    {
        input.advance();
        touch.update();
    }

    /**
     * Returns the horizontal move asked.
     *
     * @return The move, from {@code -1} (left) to {@code 1} (right).
     */
    double getMoveX()
    {
        return input.getState().getValue(MOVE_X);
    }

    /**
     * Returns the vertical move asked.
     *
     * @return The move, from {@code -1} (down) to {@code 1} (up).
     */
    double getMoveY()
    {
        return input.getState().getValue(MOVE_Y);
    }

    /**
     * Tells whether the soldier is asked to run.
     *
     * @return {@code true} while a shift key or the run button is held.
     */
    boolean isRun()
    {
        return input.getState().isDown(RUN) || touch.isRun();
    }

    /**
     * Tells whether a swing is asked: the swing key, or the pointer button or the finger that aims when the inventory
     * screen leaves it to the hunt.
     *
     * @param pointerFree {@code true} if the pointer is not used by the inventory screen.
     * @return {@code true} while a swing is asked.
     */
    boolean isSwing(boolean pointerFree)
    {
        return input.getState().isDown(SWING) || pointerFree && isPointerDown();
    }

    /**
     * Tells whether the shield is to be raised: the right button, when the inventory screen leaves the pointer to the
     * hunt. Played by touch, no control raises it.
     *
     * @param pointerFree {@code true} if the pointer is not used by the inventory screen.
     * @return {@code true} while the shield is asked.
     */
    boolean isGuard(boolean pointerFree)
    {
        return pointerFree && !touch.isEnabled() && input.getState().isDown(USE);
    }

    /**
     * Tells whether the pointer is down: the left button, or a finger that aims when played by touch.
     *
     * @return {@code true} while down.
     */
    boolean isPointerDown()
    {
        return touch.isEnabled() ? touch.isAimDown() : input.getState().isDown(CLICK);
    }

    /**
     * Tells whether the pointer was pressed at this step: the left button, or the finger that aims touching down when
     * played by touch.
     *
     * @return {@code true} if pressed.
     */
    boolean wasPointerPressed()
    {
        return touch.isEnabled() ? touch.wasAimPressed() : input.wasPressed(CLICK);
    }

    /**
     * Tells whether the right button was pressed at this step, to use a thing.
     *
     * @return {@code true} if pressed.
     */
    boolean wasUse()
    {
        return input.wasPressed(USE);
    }

    /**
     * Tells whether half of a stack is to be taken.
     *
     * @return {@code true} while a control key is held.
     */
    boolean isSplit()
    {
        return input.getState().isDown(SPLIT);
    }

    /**
     * Tells whether the backpack is to be opened or closed at this step.
     *
     * @return {@code true} if the bag key was pressed.
     */
    boolean wasBag()
    {
        return input.wasPressed(BAG);
    }

    /**
     * Tells whether the pause was asked at this step.
     *
     * @return {@code true} if {@code P} or the pause button was pressed.
     */
    boolean wasPause()
    {
        return input.wasPressed(PAUSE);
    }

    /**
     * Returns the cell of the belt asked.
     *
     * @return The cell whose key was pressed in this step, {@code -1} if none.
     */
    int getBelt()
    {
        int cell = -1;
        for (int i = 0; i < BELT.length; i++)
        {
            if (input.wasPressed(BELT[i]))
            {
                cell = i;
            }
        }
        return cell;
    }

    /**
     * Returns the zoom factor of the pinch of this step, when played by touch (ADR-0353).
     *
     * @return The scale of the pinch, {@code 1} with no pinch.
     */
    double getPinchScale()
    {
        return touch.getPinchScale();
    }

    /**
     * Returns the zoom asked in this step.
     *
     * @return {@code 1} to zoom in, {@code -1} to zoom out, {@code 0} for none or both.
     */
    int getZoom()
    {
        int zoom = 0;
        if (input.wasPressed(ZOOM_IN))
        {
            zoom++;
        }
        if (input.wasPressed(ZOOM_OUT))
        {
            zoom--;
        }
        return zoom;
    }

    /**
     * Tells whether a choice was confirmed in this step.
     *
     * @return {@code true} at the press of Enter or of the left button.
     */
    boolean wasConfirm()
    {
        return input.wasPressed(CONFIRM) || input.wasPressed(CLICK);
    }

    /**
     * Returns the horizontal position of the pointer: the mouse, or the finger that aims when played by touch (where
     * it was lifted when none is down).
     *
     * @return The position, in pixels of the logical frame.
     */
    double getPointerX()
    {
        return touch.isEnabled() ? touch.getAimX() : input.getState().getPointerX(POINTER);
    }

    /**
     * Returns the vertical position of the pointer.
     *
     * @return The position, in pixels of the logical frame, Y down.
     */
    double getPointerY()
    {
        return touch.isEnabled() ? touch.getAimY() : input.getState().getPointerY(POINTER);
    }

    /**
     * Tells whether the pointer is inside the frame.
     *
     * @return {@code true} if inside: the mouse, or a finger that aims when played by touch.
     */
    boolean isPointerInside()
    {
        return touch.isEnabled() ? touch.isAimDown() : input.getState().isPointerInside(POINTER);
    }

    /**
     * Returns the virtual buttons.
     *
     * @return The buttons and the finger that aims.
     */
    TouchPad getTouch()
    {
        return touch;
    }

    /**
     * Returns the input.
     *
     * @return The input.
     */
    MenuInput getInput()
    {
        return input;
    }
}
