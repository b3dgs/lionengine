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
package com.b3dgs.lionengine.showcase;

import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.ActionFrame;
import com.b3dgs.lionengine.input.Bindings;
import com.b3dgs.lionengine.input.InputCodes;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.Player;

/**
 * The input of a game: one {@link InputState} for the keyboard and the mouse, the motion of the mouse pointer for a
 * game that follows it, and the capture of a key to bind (ADR-0111, ADR-0112). The menus of the games read their
 * actions on {@code ui} screens ({@link MenuUi}, ADR-0225); this input keeps the state they read and the capture.
 *
 * <p>
 * The game reads actions only. To bind a key, the menu starts a capture and reads the next key pressed
 * ({@link InputState#getPressedCode()}); the key that started the capture was pressed at an earlier step, so it is not
 * captured, and a mouse button is ignored. While capturing, every action reads as not pressed. Shared by the games of
 * the showcase; runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class MenuInput
{
    /** Code returned by {@link #pollCapture()} while no key was pressed. */
    public static final int NONE = InputState.NO_CODE;

    /** The mouse pointer. */
    private static final int MOUSE = 0;

    /** The player: its devices, their rumble and their action state. */
    private final Player player;
    /** Action state of the player. */
    private final InputState state;
    /** {@code true} while a key is captured. */
    private boolean capturing;
    /** Pointer position at the previous step, in logical-frame pixels. */
    private double pointerX;
    /** Pointer position at the previous step, in logical-frame pixels. */
    private double pointerY;
    /** {@code true} if the pointer moved at the last step. */
    private boolean pointerMoved;

    /**
     * Creates the input.
     *
     * @param bindings The bindings of the game.
     */
    public MenuInput(Bindings bindings)
    {
        player = new Player(bindings);
        state = player.getState();
    }

    /**
     * Advances the action state to the next step from a recorded frame instead of the devices, as a playtest script
     * drives the game ({@link InputState#advance(ActionFrame)}).
     *
     * @param frame A frame of the actions of the bindings (never {@code null}).
     * @throws IllegalArgumentException If the frame declares other actions than the bindings.
     */
    public void advance(ActionFrame frame)
    {
        state.advance(frame);
        pointerMoved = false;
    }

    /**
     * Advances the action state to the next step; called once per update step, before the scene.
     */
    public void advance()
    {
        state.advance();
        final double x = state.getPointerX(MOUSE);
        final double y = state.getPointerY(MOUSE);
        pointerMoved = Double.compare(x, pointerX) != 0 || Double.compare(y, pointerY) != 0;
        pointerX = x;
        pointerY = y;
    }

    /**
     * Replaces the bindings, after a change of key.
     *
     * @param bindings The bindings.
     */
    public void setBindings(Bindings bindings)
    {
        state.setBindings(bindings);
    }

    /**
     * Starts capturing the next key pressed.
     */
    public void startCapture()
    {
        capturing = true;
    }

    /**
     * Returns the key pressed at this step while capturing.
     *
     * @return The key code, {@link #NONE} if none.
     */
    public int pollCapture()
    {
        final int code = state.getPressedCode();
        return capturing && InputCodes.isKey(code) ? code : NONE;
    }

    /**
     * Binds the key pressed at this step, while capturing, to a slot: {@code ESCAPE} and the back key of Android
     * cancel; either ends the capture.
     *
     * @param keys The keys of the game.
     * @param slot The slot of the key captured.
     * @return {@code true} if the capture ended at this step, the game then builds its bindings again.
     */
    public boolean capture(KeySlots keys, int slot)
    {
        final int code = pollCapture();
        if (code != NONE)
        {
            if (code != Key.ESCAPE && code != Key.BACK)
            {
                keys.set(slot, code);
            }
            stopCapture();
        }
        return code != NONE;
    }

    /**
     * Stops capturing.
     */
    public void stopCapture()
    {
        capturing = false;
    }

    /**
     * Tells whether a key is being captured.
     *
     * @return {@code true} between {@link #startCapture()} and {@link #stopCapture()}.
     */
    public boolean isCapturing()
    {
        return capturing;
    }

    /**
     * Tells whether an action was pressed at this step.
     *
     * @param action A digital action of the bindings.
     * @return {@code true} if pressed at this step, never while capturing.
     */
    public boolean wasPressed(Action action)
    {
        return !capturing && state.wasPressed(action);
    }

    /**
     * Tells whether the mouse pointer moved at the last step, inside the presented frame.
     *
     * @return {@code true} if it moved inside.
     */
    public boolean hasPointerMoved()
    {
        return pointerMoved && state.isPointerInside(MOUSE);
    }

    /**
     * Returns the horizontal position of the mouse pointer.
     *
     * @return The position in logical-frame pixels.
     */
    public double getPointerX()
    {
        return pointerX;
    }

    /**
     * Returns the vertical position of the mouse pointer.
     *
     * @return The position in logical-frame pixels.
     */
    public double getPointerY()
    {
        return pointerY;
    }

    /**
     * Returns the player: the devices assigned to it play and rumble (ADR-0472).
     *
     * @return The player, its state being {@link #getState()}.
     */
    public Player getPlayer()
    {
        return player;
    }

    /**
     * Returns the action state, to attach the input devices to and to read the other actions.
     *
     * @return The state.
     */
    public InputState getState()
    {
        return state;
    }
}
