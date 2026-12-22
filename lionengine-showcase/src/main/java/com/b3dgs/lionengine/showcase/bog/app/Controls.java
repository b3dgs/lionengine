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
package com.b3dgs.lionengine.showcase.bog.app;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.TypedText;
import com.b3dgs.lionengine.platform.HardwareKeyboard;
import com.b3dgs.lionengine.showcase.KeySlots;
import com.b3dgs.lionengine.showcase.MenuInput;

/**
 * The input of the game (ADR-0272, "Selection", "Orders by the player"): the mouse selects and orders, the keyboard
 * scrolls the view and gives the commands.
 *
 * <p>
 * In a match, the left button selects (a click, a box dragged, {@code SHIFT} to add or remove, a double click for every
 * unit of a kind in view), the right button orders (a move, a gather, a return, a help to a site, a rally point),
 * the fixed command keys {@code M}, {@code S}, {@code A}, {@code D}, {@code G}, {@code R}, {@code B}, {@code H},
 * {@code F}, {@code K} and {@code W} are the shortcut codes of the buttons of the panel ({@link Panel}), so that a key
 * and a click give the same order; {@code CTRL} and a digit keep the selection as a group, the digit selects it
 * again. The keys of the scroll and of the pause are those of the {@link Settings}, which the menu changes
 * ({@link #apply(Settings)}). {@code ESC} leaves a targeting, else acts as the button of the panel bound to it (the
 * back of the build page, the cancel of a site), else empties the selection, else opens the pause page. In the menu
 * the arrows, the mouse or the first gamepad choose, {@code ENTER}, a click or {@code A} selects, {@code ESC} or
 * {@code B} goes back. Played by touch, the first finger is the pointer and its left button, the back key is
 * {@code ESC} ({@link #enableTouch()}).
 * </p>
 */
final class Controls
{
    /** Scroll right, or left when negative. */
    static final Action SCROLL_X = new Action(0, "scrollX", ActionKind.ANALOG);
    /** Scroll up, or down when negative. */
    static final Action SCROLL_Y = new Action(1, "scrollY", ActionKind.ANALOG);
    /** Pause or resume a match. */
    static final Action PAUSE = new Action(2, "pause", ActionKind.DIGITAL);
    /** Leave a targeting, empty the selection, open the pause page; go back a page of a menu. */
    static final Action BACK = new Action(PAUSE.id() + 1, "back", ActionKind.DIGITAL);
    /** Menu: activate the option. */
    static final Action CONFIRM = new Action(BACK.id() + 1, "confirm", ActionKind.DIGITAL);
    /** Menu: previous option. */
    static final Action UP = new Action(CONFIRM.id() + 1, "up", ActionKind.DIGITAL);
    /** Menu: next option. */
    static final Action DOWN = new Action(UP.id() + 1, "down", ActionKind.DIGITAL);
    /** Menu: previous value. */
    static final Action LEFT = new Action(DOWN.id() + 1, "left", ActionKind.DIGITAL);
    /** Menu: next value. */
    static final Action RIGHT = new Action(LEFT.id() + 1, "right", ActionKind.DIGITAL);
    /** Left button: choice in the menu, selection in a match. */
    static final Action CLICK = new Action(RIGHT.id() + 1, "click", ActionKind.DIGITAL);
    /** Right button: the order of what is under the pointer. */
    static final Action COMMAND = new Action(CLICK.id() + 1, "command", ActionKind.DIGITAL);
    /** A shift key: add to the selection, or remove from it. */
    static final Action ADD = new Action(COMMAND.id() + 1, "add", ActionKind.DIGITAL);
    /** A control key: keep the selection as a group. */
    static final Action GROUP = new Action(ADD.id() + 1, "group", ActionKind.DIGITAL);
    /** The command stop. */
    static final Action STOP = new Action(GROUP.id() + 1, "stop", ActionKind.DIGITAL);
    /** The command move: the next left click gives the move. */
    static final Action MOVE = new Action(STOP.id() + 1, "move", ActionKind.DIGITAL);
    /** Command key {@code G}: the targeting of a gather. */
    static final Action GATHER = new Action(MOVE.id() + 1, "gather", ActionKind.DIGITAL);
    /** Command key {@code R}: the workers home; the distant soldier of the barracks. */
    static final Action RETURN = new Action(GATHER.id() + 1, "return", ActionKind.DIGITAL);
    /** Command key {@code B}: the build page. */
    static final Action BUILD = new Action(RETURN.id() + 1, "build", ActionKind.DIGITAL);
    /** Command key {@code H}: a town hall placed. */
    static final Action HALL = new Action(BUILD.id() + 1, "hall", ActionKind.DIGITAL);
    /** Command key {@code F}: a farm placed; the close combat soldier of the barracks. */
    static final Action FARM = new Action(HALL.id() + 1, "farm", ActionKind.DIGITAL);
    /** Command key {@code K}: the barracks placed. */
    static final Action BARRACKS = new Action(FARM.id() + 1, "barracks", ActionKind.DIGITAL);
    /** Command key {@code W}: a worker trained. */
    static final Action WORKER = new Action(BARRACKS.id() + 1, "worker", ActionKind.DIGITAL);
    /** Command key {@code A}: the attack. */
    static final Action ATTACK = new Action(WORKER.id() + 1, "attack", ActionKind.DIGITAL);
    /** Command key {@code D}: the attack-move. */
    static final Action ATTACK_MOVE = new Action(ATTACK.id() + 1, "attackMove", ActionKind.DIGITAL);
    /** The first of the nine digits of the groups. */
    static final int FIRST_DIGIT = ATTACK_MOVE.id() + 1;
    /** Number of groups. */
    static final int GROUPS = 9;
    /** Erase the last character of a line typed (ADR-0288). */
    static final Action ERASE = new Action(FIRST_DIGIT + GROUPS, "erase", ActionKind.DIGITAL);

    /** The pointer: the mouse. */
    private static final int POINTER = 0;
    /** The actions of the digits, the first one for {@code 1}. */
    private static final Action[] DIGITS = new Action[GROUPS];

    static
    {
        for (int digit = 0; digit < GROUPS; digit++)
        {
            DIGITS[digit] = new Action(FIRST_DIGIT + digit, "digit" + (digit + 1), ActionKind.DIGITAL);
        }
    }

    /**
     * Creates the bindings of the game.
     *
     * @param settings The settings, with the keys of a match.
     * @return The bindings of the keyboard, the mouse and the menu gamepad.
     */
    static Bindings bindings(Settings settings)
    {
        final KeySlots keys = settings.getKeys();
        final BindingsBuilder builder = new BindingsBuilder();
        builder.bind(SCROLL_Y, keys.get(Settings.UP), 1)
               .bind(SCROLL_Y, keys.get(Settings.DOWN), -1)
               .bind(SCROLL_X, keys.get(Settings.LEFT), -1)
               .bind(SCROLL_X, keys.get(Settings.RIGHT), 1)
               .bind(PAUSE, keys.get(Settings.PAUSE))
               .bind(UP, Key.UP)
               .bind(UP, GamepadButton.DPAD_UP)
               .bind(DOWN, Key.DOWN)
               .bind(DOWN, GamepadButton.DPAD_DOWN)
               .bind(LEFT, Key.LEFT)
               .bind(LEFT, GamepadButton.DPAD_LEFT)
               .bind(RIGHT, Key.RIGHT)
               .bind(RIGHT, GamepadButton.DPAD_RIGHT)
               .bind(CONFIRM, Key.ENTER)
               .bind(CONFIRM, GamepadButton.A)
               .bind(BACK, Key.ESCAPE)
               .bind(BACK, Key.BACK)
               .bind(BACK, GamepadButton.B)
               .bind(CLICK, PointerButton.LEFT)
               .bind(COMMAND, PointerButton.RIGHT)
               .bind(ADD, Key.SHIFT_LEFT)
               .bind(ADD, Key.SHIFT_RIGHT)
               .bind(GROUP, Key.CONTROL_LEFT)
               .bind(GROUP, Key.CONTROL_RIGHT)
               .bind(STOP, Key.S)
               .bind(MOVE, Key.M)
               .bind(GATHER, Key.G)
               .bind(RETURN, Key.R)
               .bind(BUILD, Key.B)
               .bind(HALL, Key.H)
               .bind(FARM, Key.F)
               .bind(BARRACKS, Key.K)
               .bind(WORKER, Key.W)
               .bind(ATTACK, Key.A)
               .bind(ATTACK_MOVE, Key.D)
               .bind(ERASE, Key.BACKSPACE);
        for (int digit = 0; digit < GROUPS; digit++)
        {
            builder.bind(DIGITS[digit], Key.DIGIT_1 + digit);
        }
        return builder.build();
    }

    /** Input of the keyboard and the pointer. */
    private final MenuInput input;
    /** {@code true} when played by touch. */
    private boolean touch;
    /** Whether a hardware keyboard is attached, {@code null} when the platform does not tell (ADR-0293). */
    private HardwareKeyboard keyboard;

    /**
     * Creates the input.
     *
     * @param settings The settings, with the keys of a match.
     */
    Controls(Settings settings)
    {
        input = new MenuInput(bindings(settings));
    }

    /**
     * Builds the bindings again after a change of key.
     *
     * @param settings The settings, with the keys of a match.
     */
    void apply(Settings settings)
    {
        input.setBindings(bindings(settings));
    }

    /**
     * Marks the game as played by touch (ADR-0290): the page of the keys is not offered, the first finger is the
     * pointer, a finger on the world plays by gestures ({@link Gesture}) and the panel shows its tooltips to a held
     * press.
     */
    void enableTouch()
    {
        touch = true;
    }

    /**
     * Tells whether the game is played by touch.
     *
     * @return {@code true} once {@link #enableTouch()} was called.
     */
    boolean isTouch()
    {
        return touch;
    }

    /**
     * Sets the capability that tells whether a hardware keyboard is attached (ADR-0291 decision 5, ADR-0296).
     *
     * @param keyboard The capability of the platform, {@code null} when the platform does not give it.
     */
    void setKeyboard(HardwareKeyboard keyboard)
    {
        this.keyboard = keyboard;
    }

    /**
     * Tells whether the player can type a line now (an address, a name, the chat): a platform that does not tell is
     * taken as having a keyboard (ADR-0291 decision 4). Allocates nothing.
     *
     * @return {@code true} without the capability, else whether a hardware keyboard is attached.
     */
    boolean canType()
    {
        return keyboard == null || keyboard.isAttached();
    }

    /**
     * Advances the input by one update step.
     */
    void advance()
    {
        input.advance();
    }

    /**
     * Returns the horizontal scroll asked by the keys.
     *
     * @return The scroll, from {@code -1} (left) to {@code 1} (right).
     */
    double getScrollX()
    {
        return Math.clamp(input.getState().getValue(SCROLL_X), -1.0, 1.0);
    }

    /**
     * Returns the vertical scroll asked by the keys.
     *
     * @return The scroll, from {@code -1} (down) to {@code 1} (up).
     */
    double getScrollY()
    {
        return Math.clamp(input.getState().getValue(SCROLL_Y), -1.0, 1.0);
    }

    /**
     * Tells whether an action was pressed at this step.
     *
     * @param action The action.
     * @return {@code true} if pressed.
     */
    boolean wasPressed(Action action)
    {
        return input.wasPressed(action);
    }

    /**
     * Tells whether an action was released at this step.
     *
     * @param action The action.
     * @return {@code true} if released.
     */
    boolean wasReleased(Action action)
    {
        return input.getState().wasReleased(action);
    }

    /**
     * Tells whether an action is held.
     *
     * @param action The action.
     * @return {@code true} while held.
     */
    boolean isDown(Action action)
    {
        return input.getState().isDown(action);
    }

    /**
     * Returns the digit of a group pressed at this step.
     *
     * @return The digit, from {@code 1} to {@value #GROUPS}, {@code 0} if none.
     */
    int getDigit()
    {
        int digit = 0;
        for (int i = 0; i < GROUPS && digit == 0; i++)
        {
            if (input.wasPressed(DIGITS[i]))
            {
                digit = i + 1;
            }
        }
        return digit;
    }

    /**
     * Returns the characters typed at the step (ADR-0205, ADR-0288).
     *
     * @return The typed text of the input.
     */
    TypedText getTyped()
    {
        return input.getState().getTypedText();
    }

    /**
     * Returns the horizontal position of the pointer.
     *
     * @return The position, in pixels of the logical frame.
     */
    double getPointerX()
    {
        return input.getState().getPointerX(POINTER);
    }

    /**
     * Returns the vertical position of the pointer.
     *
     * @return The position, in pixels of the logical frame, Y down.
     */
    double getPointerY()
    {
        return input.getState().getPointerY(POINTER);
    }

    /**
     * Tells whether the pointer is inside the frame.
     *
     * @return {@code true} if inside.
     */
    boolean isPointerInside()
    {
        return input.getState().isPointerInside(POINTER);
    }

    /**
     * Tells whether any key, pointer button or gamepad button was pressed at this step: the end of a match goes back
     * to the menu (ADR-0272, "End of a match").
     *
     * @return {@code true} if one was pressed.
     */
    boolean wasAnyPressed()
    {
        return input.getState().getPressedCode() != InputState.NO_CODE;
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
