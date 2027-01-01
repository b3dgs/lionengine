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
package com.b3dgs.lionengine.showcase.meadow.app;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.Player;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.SwipeDirection;
import com.b3dgs.lionengine.input.touch.Thumbs;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.TouchButtons;

/**
 * The input of the game: its actions and their bindings, over the {@link MenuInput} of the showcase.
 *
 * <p>
 * The fox reads three actions, bound to the keys of the settings: run left, run right and jump, held or pressed;
 * the up arrow jumps too, in addition to the jump key. {@link #apply(Settings)} builds the bindings again when a key
 * changes. The menu keys are fixed: arrows,
 * {@code ENTER}, {@code ESCAPE} and the back key of Android; {@code P} pauses a game; the mouse chooses and clicks in
 * the menu.
 * </p>
 *
 * <p>
 * Gamepad (ADR-0202): the first gamepad slot plays too, with fixed buttons: the left stick or the D-pad runs and moves
 * in the menu, {@code A} jumps and activates, {@code B} goes back, {@code START} pauses; the virtual buttons hide while
 * it is connected.
 * </p>
 *
 * <p>
 * Touch (ADR-0145, ADR-0640): a tap chooses and activates a menu option, as a click. Once {@link #enableTouch()} is
 * called, the fox is played with two thumbs ({@link Thumbs}): the left one runs with a stick that appears under it, the
 * right one jumps, each anywhere on its half of the screen and beside the picture. A button at the top right pauses
 * ({@link TouchButtons}); a tap goes back to the menu after a game, as {@code ENTER}.
 * </p>
 */
final class Controls
{
    /** Run left. */
    static final Action RUN_LEFT = new Action(Settings.LEFT, "runLeft", ActionKind.DIGITAL);
    /** Run right. */
    static final Action RUN_RIGHT = new Action(Settings.RIGHT, "runRight", ActionKind.DIGITAL);
    /** Jump. */
    static final Action JUMP = new Action(Settings.JUMP, "jump", ActionKind.DIGITAL);
    /** Menu: previous option. */
    static final Action UP = new Action(Settings.KEY_COUNT, "up", ActionKind.DIGITAL);
    /** Menu: next option. */
    static final Action DOWN = new Action(Settings.KEY_COUNT + 1, "down", ActionKind.DIGITAL);
    /** Menu: previous value. */
    static final Action LEFT = new Action(Settings.KEY_COUNT + 2, "left", ActionKind.DIGITAL);
    /** Menu: next value. */
    static final Action RIGHT = new Action(Settings.KEY_COUNT + 3, "right", ActionKind.DIGITAL);
    /** Menu: activate the option; after a game: back to the menu. */
    static final Action CONFIRM = new Action(Settings.KEY_COUNT + 4, "confirm", ActionKind.DIGITAL);
    /** Back to the menu, or quit from the main menu. */
    static final Action BACK = new Action(Settings.KEY_COUNT + 5, "back", ActionKind.DIGITAL);
    /** Pause or resume a game. */
    static final Action PAUSE = new Action(Settings.KEY_COUNT + 6, "pause", ActionKind.DIGITAL);
    /** Left mouse button: choice in the menu. */
    static final Action CLICK = new Action(Settings.KEY_COUNT + 7, "click", ActionKind.DIGITAL);
    /** Shows and hides the debug overlay of a development build (ADR-0215); bound whatever the build. */
    static final Action DEBUG = new Action(Settings.KEY_COUNT + 8, "debug", ActionKind.DIGITAL);
    /** Opens and closes the in-game editor of a development build (in-game-editor.md); bound whatever the build. */
    static final Action EDIT = new Action(Settings.KEY_COUNT + 9, "edit", ActionKind.DIGITAL);

    /** Stick of the left thumb: {@code -1} left, {@code 1} right. */
    static final Action THUMB = new Action(Settings.KEY_COUNT + 10, "thumb", ActionKind.ANALOG);

    /** Way of the left thumb at the end of the stick, in pixels. */
    private static final double STICK_RADIUS = 20.0;
    /** Share of the way of the left thumb from which the fox runs. */
    private static final double THUMB_THRESHOLD = 0.4;
    /** Radius of the jump button, in pixels. */
    private static final double JUMP_RADIUS = 32.0;
    /** Side of the pause button, in pixels. */
    private static final int PAUSE_BUTTON = 32;
    /** Margin of the buttons to the edges of the frame, in pixels. */
    private static final int MARGIN = 12;
    /** Side of the corner that holds the pause button, in pixels. */
    private static final int PAUSE_REACH = 72;
    /** Top of the pause button, under the band of the display, in pixels. */
    private static final int PAUSE_TOP = 32;
    /** Share of the range of the left stick from which the fox runs. */
    private static final double STICK_THRESHOLD = 0.15;
    /** Key of the text of the button jumping. */
    private static final String KEY_JUMP = "touch.jump";

    /**
     * Builds the bindings of the game for the current keys.
     *
     * @param settings The settings.
     * @return The bindings.
     */
    static Bindings bindings(Settings settings)
    {
        final BindingsBuilder builder = new BindingsBuilder();
        builder.bind(RUN_LEFT, settings.getKeys().get(Settings.LEFT), GamepadButton.DPAD_LEFT)
               .bind(RUN_RIGHT, settings.getKeys().get(Settings.RIGHT), GamepadButton.DPAD_RIGHT)
               .bindThreshold(RUN_LEFT, GamepadAxis.LEFT_X, -1, STICK_THRESHOLD)
               .bindThreshold(RUN_RIGHT, GamepadAxis.LEFT_X, 1, STICK_THRESHOLD)
               .bind(JUMP, settings.getKeys().get(Settings.JUMP), Key.UP, GamepadButton.A);
        builder.bind(UP, Key.UP, GamepadButton.DPAD_UP)
               .bindNegative(UP, GamepadAxis.LEFT_Y)
               .bind(DOWN, Key.DOWN, GamepadButton.DPAD_DOWN, GamepadAxis.LEFT_Y)
               .bind(LEFT, Key.LEFT, GamepadButton.DPAD_LEFT)
               .bindNegative(LEFT, GamepadAxis.LEFT_X)
               .bind(RIGHT, Key.RIGHT, GamepadButton.DPAD_RIGHT, GamepadAxis.LEFT_X);
        return builder.bind(CONFIRM, Key.ENTER, GamepadButton.A)
                      .bind(BACK, Key.ESCAPE, Key.BACK, GamepadButton.B)
                      .bind(PAUSE, Key.P, GamepadButton.START)
                      .bind(DEBUG, Key.F3)
                      .bind(EDIT, Key.F4)
                      .bind(CLICK, PointerButton.LEFT)
                      .declare(THUMB)
                      .build();
    }

    /** Input of the keyboard and the mouse. */
    private final MenuInput input;
    /** Virtual buttons, enabled when played by touch. */
    private final TouchButtons touch;

    /**
     * Creates the input of the game.
     *
     * @param settings The settings giving the keys.
     */
    Controls(Settings settings)
    {
        input = new MenuInput(bindings(settings));
        touch = new TouchButtons(input.getState());
        final Thumbs thumbs = touch.createThumbs(Game.WIDTH, Game.HEIGHT);
        thumbs.addStick(THUMB, null, STICK_RADIUS);
        thumbs.addSlide(JUMP, JUMP_RADIUS);
        touch.setPlaying(false);
        final double pauseLeft = (double) Game.WIDTH - MARGIN - PAUSE_BUTTON;
        touch.add("II", PAUSE, pauseLeft, PAUSE_TOP, PAUSE_BUTTON, PAUSE_BUTTON);
        touch.setReach(0, (double) Game.WIDTH - PAUSE_REACH, 0.0, Game.WIDTH, PAUSE_REACH);
    }

    /**
     * Tells whether the gamepad that plays is connected.
     *
     * @return {@code true} if a gamepad slot is assigned to the player and its gamepad connected.
     */
    boolean isGamepadConnected()
    {
        return input.getPlayer().isGamepadConnected();
    }

    /**
     * Plays by touch: enables the virtual buttons.
     */
    void enableTouch()
    {
        touch.setEnabled(true);
    }

    /**
     * Writes the label of the jump in the language of the player; the button that pauses shows a symbol.
     *
     * @param strings The texts of the game.
     */
    void translate(GameStrings strings)
    {
        touch.setSlideLabel(SwipeDirection.NONE, strings.get(KEY_JUMP));
    }

    /**
     * Advances the input state from a recorded frame, the virtual buttons left up: the input of a playtest script.
     *
     * @param frame A frame of the actions of the bindings.
     */
    void advance(ActionFrame frame)
    {
        input.advance(frame);
    }

    /**
     * Advances the input state, the virtual buttons included, once per update step.
     */
    void advance()
    {
        input.advance();
    }

    /**
     * Builds the bindings again after a change of key.
     *
     * @param settings The settings.
     */
    void apply(Settings settings)
    {
        input.setBindings(bindings(settings));
    }

    /**
     * Returns the direction the player runs to.
     *
     * @return {@code -1} left, {@code 1} right, {@code 0} none or both.
     */
    int getMove()
    {
        final double thumb = input.getState().getValue(THUMB);
        final boolean left = input.getState().isDown(RUN_LEFT) || thumb <= -THUMB_THRESHOLD;
        final boolean right = input.getState().isDown(RUN_RIGHT) || thumb >= THUMB_THRESHOLD;
        if (left == right)
        {
            return 0;
        }
        return left ? -1 : 1;
    }

    /**
     * Tells whether the jump key or button is held.
     *
     * @return {@code true} while held.
     */
    boolean isJump()
    {
        return input.getState().isDown(JUMP);
    }

    /**
     * Tells whether the pause key or button was pressed at this step.
     *
     * @return {@code true} if pressed.
     */
    boolean wasPause()
    {
        return input.wasPressed(PAUSE);
    }

    /**
     * Tells whether the debug key was pressed at this step: {@code F3}.
     *
     * @return {@code true} if pressed.
     */
    boolean wasDebug()
    {
        return input.wasPressed(DEBUG);
    }

    /**
     * Tells whether the editor key was pressed at this step: {@code F4}.
     *
     * @return {@code true} if pressed.
     */
    boolean wasEdit()
    {
        return input.wasPressed(EDIT);
    }

    /**
     * Tells whether the confirmation was pressed at this step: {@code ENTER}, or a tap when played by touch.
     *
     * @return {@code true} if pressed.
     */
    boolean wasConfirm()
    {
        return input.wasPressed(CONFIRM) || touch.isEnabled() && input.wasPressed(CLICK);
    }

    /**
     * Returns the virtual buttons.
     *
     * @return The buttons, drawn by the play scene.
     */
    TouchButtons getTouch()
    {
        return touch;
    }

    /**
     * Returns the player, for its rumble and its devices.
     *
     * @return The player.
     */
    Player getPlayer()
    {
        return input.getPlayer();
    }

    /**
     * Returns the input of the keyboard and the mouse.
     *
     * @return The input.
     */
    MenuInput getInput()
    {
        return input;
    }
}
