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
package com.b3dgs.lionengine.showcase.nebula.app;

import java.util.function.Supplier;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionKind;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.GamepadAxis;
import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.Player;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.PointerFilter;
import com.b3dgs.lionengine.input.touch.TouchDrag;
import com.b3dgs.lionengine.platform.PointerCapture;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.showcase.MenuInput;
import com.b3dgs.lionengine.showcase.TouchButtons;
import com.b3dgs.lionengine.showcase.nebula.Tuning;

/**
 * The input of the game: its actions and their bindings, over the {@link MenuInput} of the showcase.
 *
 * <p>
 * The moth reads two analog actions, from {@code -1} to {@code 1}: the arrows or {@code W A S D} give a full move, the
 * left stick of a gamepad a move as far as it is pushed, and the largest one wins; the space bar or the button
 * {@code A} fires while held. The pointer plays too, mouse or finger (ADR-0145): the moth always
 * follows its moves while it is over the frame, as far, catching up at its fastest, without a button held; only the
 * button fires. The menu keys are fixed: arrows or the pad,
 * {@code ENTER} or {@code A}, {@code ESCAPE}, {@code B} or the back key of Android; {@code P} or {@code START} pauses
 * a flight; the pointer chooses and clicks in the menu, and leaves the end of a flight. Where the platform captures the
 * mouse ({@link PointerCapture}, ADR-0306), a flight captures it and the moth follows its relative motion, which
 * no edge of the window stops.
 * </p>
 *
 * <p>
 * Played by touch ({@link #enableTouch()}, ADR-0640), the moth goes the way of a finger from a distance, a little
 * further than it, and fires while the finger stays: the finger slides anywhere, beside the picture too, and hides
 * neither the moth nor what comes at it. The thumbs take turns. A button at the right pauses.
 * </p>
 */
final class Controls
{
    /** Move right, or left when negative. */
    static final Action MOVE_X = new Action(0, "moveX", ActionKind.ANALOG);
    /** Move up, or down when negative. */
    static final Action MOVE_Y = new Action(1, "moveY", ActionKind.ANALOG);
    /** Fire. */
    static final Action FIRE = new Action(2, "fire", ActionKind.DIGITAL);
    /** Menu: previous option. */
    static final Action UP = new Action(FIRE.id() + 1, "up", ActionKind.DIGITAL);
    /** Menu: next option. */
    static final Action DOWN = new Action(UP.id() + 1, "down", ActionKind.DIGITAL);
    /** Menu: previous value. */
    static final Action LEFT = new Action(DOWN.id() + 1, "left", ActionKind.DIGITAL);
    /** Menu: next value. */
    static final Action RIGHT = new Action(LEFT.id() + 1, "right", ActionKind.DIGITAL);
    /** Menu: activate the option; after a flight: back to the menu. */
    static final Action CONFIRM = new Action(RIGHT.id() + 1, "confirm", ActionKind.DIGITAL);
    /** Back to the menu, or quit from the menu. */
    static final Action BACK = new Action(CONFIRM.id() + 1, "back", ActionKind.DIGITAL);
    /** Pause or resume a flight. */
    static final Action PAUSE = new Action(BACK.id() + 1, "pause", ActionKind.DIGITAL);
    /** Button of the pointer: choice in the menu, fire in a flight. */
    static final Action CLICK = new Action(PAUSE.id() + 1, "click", ActionKind.DIGITAL);

    /** The pointer: the mouse or the first finger. */
    private static final int POINTER = 0;
    /** Fastest the moth catches up with a drag of the pointer, in moth speeds. */
    private static final double DRAG_LIMIT = 2.5;
    /** Way of the moth for one pixel of the finger. */
    private static final double TOUCH_GAIN = 1.3;
    /** Side of the pause button, in pixels. */
    private static final int PAUSE_BUTTON = 32;
    /** Margin of the pause button from the right edge, in pixels. */
    private static final int PAUSE_MARGIN = 8;
    /** Top of the pause button, in pixels: under the display, on either side its texts are. */
    private static final int PAUSE_TOP = 76;
    /** Margin around the pause button that holds it too, in pixels. */
    private static final int PAUSE_REACH = 12;

    /**
     * Builds the bindings of the game.
     *
     * @return The bindings.
     */
    static Bindings bindings()
    {
        final BindingsBuilder builder = new BindingsBuilder();
        builder.bindNegative(MOVE_X, Key.LEFT)
               .bind(MOVE_X, Key.RIGHT)
               .bindNegative(MOVE_X, Key.A)
               .bind(MOVE_X, Key.D)
               .bindNegative(MOVE_X, GamepadButton.DPAD_LEFT)
               .bind(MOVE_X, GamepadButton.DPAD_RIGHT, GamepadAxis.LEFT_X)
               .bind(MOVE_Y, Key.UP)
               .bindNegative(MOVE_Y, Key.DOWN)
               .bind(MOVE_Y, Key.W)
               .bindNegative(MOVE_Y, Key.S)
               .bind(MOVE_Y, GamepadButton.DPAD_UP)
               .bindNegative(MOVE_Y, GamepadButton.DPAD_DOWN, GamepadAxis.LEFT_Y);
        builder.bind(FIRE, Key.SPACE, GamepadButton.A)
               .bind(UP, Key.UP, GamepadButton.DPAD_UP)
               .bind(DOWN, Key.DOWN, GamepadButton.DPAD_DOWN)
               .bind(LEFT, Key.LEFT, GamepadButton.DPAD_LEFT)
               .bind(RIGHT, Key.RIGHT, GamepadButton.DPAD_RIGHT);
        return builder.bind(CONFIRM, Key.ENTER, GamepadButton.A)
                      .bind(BACK, Key.ESCAPE, Key.BACK, GamepadButton.B)
                      .bind(PAUSE, Key.P, GamepadButton.START)
                      .bind(CLICK, PointerButton.LEFT)
                      .build();
    }

    /** Input of the keyboard, the pointer and the gamepad. */
    private final MenuInput input = new MenuInput(bindings());
    /** The pause button, enabled when played by touch. */
    private final TouchButtons touch = new TouchButtons(input.getState());
    /** The finger that moves the moth. */
    private final TouchDrag drag = new TouchDrag(TOUCH_GAIN);
    /** The fingers that move the moth: those that are not on the button. */
    private final PointerFilter free = input.getState().getTouchAreas()::isFree;
    /** The capture of the mouse, {@code null} where the platform has none. */
    private final PointerCapture capture;
    /** The presented frame of the platform, which converts the motion of the mouse to pixels of the frame. */
    private final Supplier<PresentationGeometry> presentation;
    /** Position of the pointer at the previous step, in logical-frame pixels. */
    private double lastX;
    /** Position of the pointer at the previous step, in logical-frame pixels. */
    private double lastY;
    /** {@code true} if the pointer was inside the frame at the previous step. */
    private boolean wasInside;
    /** Horizontal move of the pointer the moth has still to follow, in meters. */
    private double dragX;
    /** Vertical move of the pointer the moth has still to follow, in meters, positive up. */
    private double dragY;

    /**
     * Creates the input of the game.
     *
     * @param capture The capture of the mouse, {@code null} where the platform has none.
     * @param presentation The presented frame of the platform.
     */
    Controls(PointerCapture capture, Supplier<PresentationGeometry> presentation)
    {
        this.capture = capture;
        this.presentation = presentation;
        final double left = (double) Game.WIDTH - PAUSE_MARGIN - PAUSE_BUTTON;
        final int pause = touch.add("II", PAUSE, left, PAUSE_TOP, PAUSE_BUTTON, PAUSE_BUTTON);
        touch.setReach(pause,
                       left - PAUSE_REACH,
                       (double) PAUSE_TOP - PAUSE_REACH,
                       Game.WIDTH,
                       PAUSE_BUTTON + 2.0 * PAUSE_REACH);
    }

    /**
     * Plays by touch: the moth goes the way of a finger.
     */
    void enableTouch()
    {
        touch.setEnabled(true);
    }

    /**
     * Returns the pause button.
     *
     * @return The button, enabled when the game is played by touch.
     */
    TouchButtons getTouch()
    {
        return touch;
    }

    /**
     * Captures or releases the mouse, where the platform captures it (ADR-0306): captured during a flight, which it
     * steers without the window edges stopping it, released on the pause, in the menu and at the end, so that
     * {@code ESCAPE} always gives the pointer back. A platform without the capture (a touch screen) changes nothing.
     *
     * @param captured {@code true} to capture the mouse.
     */
    void setCaptured(boolean captured)
    {
        if (capture != null)
        {
            capture.setCaptured(captured && !touch.isEnabled());
        }
    }

    /**
     * Advances the input state and adds the move of the pointer to the drag the moth follows, once per update step:
     * the relative motion of the mouse while captured, the way of a finger when played by touch, else the move of the
     * pointer, which adds nothing outside the frame or just come back in.
     */
    void advance()
    {
        input.advance();
        if (touch.isEnabled())
        {
            drag.update(input.getState(), free);
            dragX = drag.isHeld() ? dragX + drag.getMoveX() / Game.PIXELS_PER_METER : 0.0;
            dragY = drag.isHeld() ? dragY - drag.getMoveY() / Game.PIXELS_PER_METER : 0.0;
        }
        else if (capture != null && capture.isCaptured())
        {
            final PresentationGeometry geometry = presentation.get();
            wasInside = false;
            dragX += capture.takeMotionX() / geometry.scaleX() / Game.PIXELS_PER_METER;
            dragY -= capture.takeMotionY() / geometry.scaleY() / Game.PIXELS_PER_METER;
        }
        else
        {
            follow();
        }
    }

    /**
     * Adds the move of the pointer to the drag the moth follows; a pointer outside the frame, or just come back in,
     * adds nothing.
     */
    private void follow()
    {
        final InputState state = input.getState();
        final double x = state.getPointerX(POINTER);
        final double y = state.getPointerY(POINTER);
        final boolean inside = state.isPointerInside(POINTER);
        final boolean dragging = inside && wasInside && !state.wasPressed(CLICK);
        wasInside = inside;
        dragX = dragging ? dragX + (x - lastX) / Game.PIXELS_PER_METER : 0.0;
        dragY = dragging ? dragY + (lastY - y) / Game.PIXELS_PER_METER : 0.0;
        lastX = x;
        lastY = y;
    }

    /**
     * Forgets the drag still to follow: a flight paused does not follow the pointer, and does not catch up later.
     */
    void forgetDrag()
    {
        dragX = 0.0;
        dragY = 0.0;
    }

    /**
     * Returns the horizontal move asked for a step, and counts the part of the drag it covers as followed: the keys
     * or the stick, and the drag of the pointer.
     *
     * @param seconds The time of the step, in seconds.
     * @return The move, in moth speeds, positive to the right.
     */
    double takeMoveX(double seconds)
    {
        final double follow = follow(dragX, seconds);
        dragX -= follow * Tuning.MOTH_SPEED * seconds;
        return input.getState().getValue(MOVE_X) + follow;
    }

    /**
     * Returns the vertical move asked for a step, and counts the part of the drag it covers as followed: the keys or
     * the stick, and the drag of the pointer.
     *
     * @param seconds The time of the step, in seconds.
     * @return The move, in moth speeds, positive up.
     */
    double takeMoveY(double seconds)
    {
        final double follow = follow(dragY, seconds);
        dragY -= follow * Tuning.MOTH_SPEED * seconds;
        return input.getState().getValue(MOVE_Y) + follow;
    }

    /**
     * Returns the move that follows a drag in one step: the whole drag if the moth is fast enough, else its fastest.
     *
     * @param drag The move of the pointer still to follow, in meters.
     * @param seconds The time of the step, in seconds.
     * @return The move, in moth speeds.
     */
    private static double follow(double drag, double seconds)
    {
        return Math.clamp(drag / (Tuning.MOTH_SPEED * seconds), -DRAG_LIMIT, DRAG_LIMIT);
    }

    /**
     * Tells whether the fire is held: its key or button, the button of the pointer, or the finger that moves the moth.
     *
     * @return {@code true} while held.
     */
    boolean isFire()
    {
        return input.getState().isDown(FIRE) || input.getState().isDown(CLICK) || drag.isHeld();
    }

    /**
     * Tells whether the end of a flight is left at this step: {@code ENTER}, the button {@code A}, a click or a tap.
     *
     * @return {@code true} if pressed.
     */
    boolean wasConfirm()
    {
        return input.wasPressed(CONFIRM) || input.wasPressed(CLICK);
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
     * Returns the input of the keyboard, the pointer and the gamepad.
     *
     * @return The input.
     */
    MenuInput getInput()
    {
        return input;
    }
}
