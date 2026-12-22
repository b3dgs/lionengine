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

import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.showcase.TouchButtons;

/**
 * The gesture that opens the in-game editor on a touch screen (in-game-editor.md, "The showcase game"): two fingers
 * held on the frame for {@value #HOLD} second, neither on a virtual button. A finger on a button plays the fox (running
 * and jumping use two fingers), so it never takes part; a third finger cancels the gesture. The gesture fires once,
 * and again only after the fingers were lifted. Runtime thread only.
 *
 * @since 11.0.0
 */
final class EditGesture
{
    /** Time the two fingers are held, in seconds. */
    static final double HOLD = 1.0;
    /** Number of fingers of the gesture. */
    private static final int FINGERS = 2;

    /** Time the two fingers have been held, in seconds. */
    private double held;
    /** {@code true} once the gesture fired, until the fingers are lifted. */
    private boolean fired;

    /**
     * Creates the gesture, not started.
     */
    EditGesture()
    {
        super();
    }

    /**
     * Reads the fingers of a step.
     *
     * @param state The input state of the touches.
     * @param buttons The virtual buttons of the game.
     * @param seconds The time of the step, in seconds.
     * @return {@code true} in the step the fingers have been held for {@link #HOLD}.
     */
    boolean update(InputState state, TouchButtons buttons, double seconds)
    {
        boolean fires = false;
        if (isHeld(state, buttons))
        {
            held += seconds;
            if (held >= HOLD && !fired)
            {
                fired = true;
                fires = true;
            }
        }
        else
        {
            held = 0.0;
            fired = false;
        }
        return fires;
    }

    /**
     * Tells whether exactly two fingers are on the frame, neither on a virtual button.
     *
     * @param state The input state of the touches.
     * @param buttons The virtual buttons of the game.
     * @return {@code true} if so.
     */
    private static boolean isHeld(InputState state, TouchButtons buttons)
    {
        int fingers = 0;
        boolean free = true;
        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            if (state.isPointerInside(pointer))
            {
                fingers++;
                free &= !buttons.isOnButton(state.getPointerX(pointer), state.getPointerY(pointer));
            }
        }
        return fingers == FINGERS && free;
    }
}
