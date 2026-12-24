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
package com.b3dgs.lionengine.showcase.fell.app.input;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.TouchAreas;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.TouchButtons;

/**
 * The virtual buttons of the one player of a touch screen (ADR-0145): a cross that walks and aims at the bottom left,
 * attack, block and hop at the bottom right, and the pause in the middle of the top.
 *
 * <p>
 * They hold the actions of the first seat while they are shown. A finger that touches down beside them is a tap, even
 * while other fingers hold them.
 * </p>
 */
final class TouchPad
{
    /** The first pointer: the mouse, or the first finger. */
    private static final int POINTER = 0;
    /** Width of the frame, in pixels. */
    private static final double FRAME_WIDTH = 640.0;
    /** Height of the frame, in pixels. */
    private static final double FRAME_HEIGHT = 360.0;
    /** Margin to the edges of the frame, in pixels. */
    private static final double MARGIN = 8.0;
    /** Space between two buttons, in pixels. */
    private static final double GAP = 4.0;
    /** Width of an arm of the cross, in pixels. */
    private static final double ARM_WIDTH = 56.0;
    /** Height of an arm of the cross, in pixels. */
    private static final double ARM_HEIGHT = 46.0;
    /** Side of the buttons that attack, block and hop, in pixels. */
    private static final double BUTTON = 72.0;
    /** Width of the pause button, in pixels. */
    private static final double PAUSE_WIDTH = 40.0;
    /** Height of the pause button, in pixels. */
    private static final double PAUSE_HEIGHT = 28.0;
    /** Top of the pause button, under the clock of the display, in pixels. */
    private static final double PAUSE_Y = 56.0;
    /** Color of the plate under a button. */
    private static final int PLATE = 0xFF120E16;
    /** Opacity of a plate. */
    private static final float PLATE_ALPHA = 0.4F;
    /** Label of a button until it is first drawn, in the language of the player. */
    private static final String NO_LABEL = "";
    /** Keys of the labels, in the order the buttons are added. */
    private static final String[] LABELS =
    {
        "touch.left",
        "touch.right",
        "touch.high",
        "touch.low",
        "touch.attack",
        "touch.block",
        "touch.jump",
        "touch.pause"
    };

    /** The state the buttons hold the actions of. */
    private final InputState state;
    /** The buttons. */
    private final TouchButtons buttons;
    /** {@code true} for each finger on the frame at the last step. */
    private final boolean[] fingers = new boolean[InputState.POINTERS];
    /** {@code true} if a finger touched down beside the buttons at this step. */
    private boolean tapped;
    /** Revision of the texts the labels were written from. */
    private int revision = -1;

    /**
     * Creates the buttons, hidden.
     *
     * @param state The state whose actions they hold.
     */
    TouchPad(InputState state)
    {
        super();

        this.state = state;
        buttons = new TouchButtons(state);
        final Actions.Seat seat = Actions.FIRST;
        final double middle = MARGIN + ARM_WIDTH + GAP;
        final double low = FRAME_HEIGHT - MARGIN - ARM_HEIGHT;
        final double level = low - GAP - ARM_HEIGHT;
        buttons.addNegative(NO_LABEL, seat.walk(), MARGIN, level, ARM_WIDTH, ARM_HEIGHT);
        buttons.add(NO_LABEL, seat.walk(), middle + ARM_WIDTH + GAP, level, ARM_WIDTH, ARM_HEIGHT);
        buttons.addNegative(NO_LABEL, seat.aim(), middle, level - GAP - ARM_HEIGHT, ARM_WIDTH, ARM_HEIGHT);
        buttons.add(NO_LABEL, seat.aim(), middle, low, ARM_WIDTH, ARM_HEIGHT);
        final double right = FRAME_WIDTH - MARGIN - BUTTON;
        final double bottom = FRAME_HEIGHT - MARGIN - BUTTON;
        buttons.add(NO_LABEL, seat.attack(), right, bottom, BUTTON, BUTTON);
        buttons.add(NO_LABEL, seat.block(), right - GAP - BUTTON, bottom, BUTTON, BUTTON);
        buttons.add(NO_LABEL, seat.jump(), right, bottom - GAP - BUTTON, BUTTON, BUTTON);
        buttons.add(NO_LABEL,
                    Actions.PAUSE,
                    (FRAME_WIDTH - PAUSE_WIDTH) / 2.0,
                    PAUSE_Y,
                    PAUSE_WIDTH,
                    PAUSE_HEIGHT);
    }

    /**
     * Shows or hides the buttons.
     *
     * @param shown {@code true} to show them: they hold nothing while hidden.
     */
    void show(boolean shown)
    {
        buttons.setEnabled(shown);
    }

    /**
     * Tells whether the buttons are shown.
     *
     * @return {@code true} if shown.
     */
    boolean isShown()
    {
        return buttons.isEnabled();
    }

    /**
     * Reads the taps of a step, after the advance of the state.
     *
     * @param touch {@code true} on a touch screen, whose fingers other than the first one tap too.
     * @param clicked {@code true} if the first pointer was pressed at this step.
     */
    void update(boolean touch, boolean clicked)
    {
        tapped = false;
        for (int pointer = 0; pointer < fingers.length; pointer++)
        {
            final boolean inside = touch && state.isPointerInside(pointer);
            if (inside && !fingers[pointer])
            {
                tapped |= isBeside(pointer);
            }
            fingers[pointer] = inside;
        }
        // A tap shorter than a step has already left the frame, at the place it touched
        tapped |= clicked && isBeside(POINTER);
    }

    /**
     * Tells whether a pointer is beside the buttons.
     *
     * @param pointer The index of the pointer.
     * @return {@code true} if on no button, or if they are hidden.
     */
    private boolean isBeside(int pointer)
    {
        return !buttons.isOnButton(state.getPointerX(pointer), state.getPointerY(pointer));
    }

    /**
     * Tells whether the frame was tapped or clicked beside the buttons at this step.
     *
     * @return {@code true} if tapped.
     */
    boolean wasTapped()
    {
        return tapped;
    }

    /**
     * Draws the buttons while they are shown. A dark plate under each keeps its white label readable over
     * what is pale: the sky and the ground of a day, a snow, a lightning.
     *
     * @param commands The render commands.
     * @param white A white image.
     * @param text The text drawer of the game.
     * @param strings The texts of the game.
     * @param layer The layer to draw the buttons on, under the text; the plates are on the layer under it.
     */
    void render(CommandBuffer commands, Image white, GameText text, GameStrings strings, int layer)
    {
        if (isShown())
        {
            if (revision != strings.getRevision())
            {
                revision = strings.getRevision();
                for (int button = 0; button < LABELS.length; button++)
                {
                    buttons.setLabel(button, strings.get(LABELS[button]));
                }
            }
            final TouchAreas areas = state.getTouchAreas();
            for (int button = 0; button < LABELS.length; button++)
            {
                Draw.bar(commands,
                         white,
                         areas.getX(button),
                         areas.getY(button),
                         areas.getWidth(button),
                         areas.getHeight(button))
                    .tint(PLATE)
                    .alpha(PLATE_ALPHA)
                    .layer(layer - 1);
            }
            buttons.render(commands, white, text, layer);
        }
    }
}
