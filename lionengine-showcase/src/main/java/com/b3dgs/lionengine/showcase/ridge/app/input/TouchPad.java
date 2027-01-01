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
package com.b3dgs.lionengine.showcase.ridge.app.input;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.PointerFilter;
import com.b3dgs.lionengine.input.TouchAreas;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.TouchButtons;

/**
 * The touch screen: two buttons that drive in the bottom left corner, one that pauses in the top right corner, both
 * held from the border of the screen beside them too (ADR-0640), and the {@link Sling} on what is left of the frame: a
 * pull aims from where the finger lands, so that it never covers the crew. Each finger plays its own part, so that a
 * hand may drive while the other one aims.
 */
final class TouchPad
{
    /** Pointer of the mouse, and of a first finger. */
    private static final int POINTER = 0;
    /** Width of the frame, in pixels. */
    private static final double FRAME_WIDTH = 640.0;
    /** Height of the frame, in pixels. */
    private static final double FRAME_HEIGHT = 360.0;
    /** Margin around the buttons, in pixels. */
    private static final double MARGIN = 8.0;
    /** Space between two buttons, in pixels. */
    private static final double GAP = 4.0;
    /** Width of a button that drives, in pixels. */
    private static final double DRIVE_WIDTH = 56.0;
    /** Height of a button that drives, in pixels. */
    private static final double DRIVE_HEIGHT = 46.0;
    /** Height, from the bottom of the frame, where a finger drives, in pixels: larger than the buttons. */
    private static final double REACH = 78.0;
    /** Width where a finger drives to the right, in pixels. */
    private static final double REACH_WIDTH = 78.0;
    /** Width of the pause, in pixels. */
    private static final double PAUSE_WIDTH = 40.0;
    /** Height of the pause, in pixels. */
    private static final double PAUSE_HEIGHT = 28.0;
    /** Top of the pause, under the second crew, in pixels. */
    private static final double PAUSE_Y = 30.0;
    /** Color behind a button. */
    private static final int PLATE = 0xFF2E1A28;
    /** Opacity behind a button. */
    private static final float PLATE_ALPHA = 0.4F;
    /** Cell of the picture of the first button, the others after it. */
    private static final int ICON = 9;
    /** Number of buttons. */
    private static final int COUNT = 3;
    /** Text of a button that has a picture. */
    private static final String NO_LABEL = "";
    /** Rank of the pause. */
    private static final int PAUSE = COUNT - 1;
    /** Time of a step of the input, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /** The state of the pointers. */
    private final InputState state;
    /** The buttons. */
    private final TouchButtons buttons;
    /** The shot pulled by a finger. */
    private final Sling sling = new Sling();
    /** The fingers that may pull. */
    private final PointerFilter puller = this::isPuller;
    /** Fingers on the frame at the last step. */
    private final boolean[] fingers = new boolean[InputState.POINTERS];
    /** Where a finger may pull. */
    private Field field = (x, y) -> true;
    /** {@code true} at the step a finger lands beside the buttons. */
    private boolean touched;
    /** Horizontal place of the landing, in pixels. */
    private double touchX;
    /** Vertical place of the landing, in pixels. */
    private double touchY;

    /**
     * Creates the touch screen, its buttons hidden.
     *
     * @param state The state of the pointers, whose areas are the buttons.
     */
    TouchPad(InputState state)
    {
        super();

        this.state = state;
        buttons = new TouchButtons(state);
        final double low = FRAME_HEIGHT - MARGIN - DRIVE_HEIGHT;
        final double right = MARGIN + DRIVE_WIDTH + GAP;
        final double pause = FRAME_WIDTH - MARGIN - PAUSE_WIDTH;
        buttons.addNegative(NO_LABEL, Actions.DRIVE, MARGIN, low, DRIVE_WIDTH, DRIVE_HEIGHT);
        buttons.add(NO_LABEL, Actions.DRIVE, right, low, DRIVE_WIDTH, DRIVE_HEIGHT);
        buttons.add(NO_LABEL, Actions.PAUSE, pause, PAUSE_Y, PAUSE_WIDTH, PAUSE_HEIGHT);
        final double split = right - GAP / 2.0;
        buttons.setReach(0, -FRAME_WIDTH, FRAME_HEIGHT - REACH, FRAME_WIDTH + split, FRAME_HEIGHT);
        buttons.setReach(1, split, FRAME_HEIGHT - REACH, REACH_WIDTH, FRAME_HEIGHT);
        buttons.setReach(PAUSE, pause - MARGIN, PAUSE_Y - MARGIN, FRAME_WIDTH, PAUSE_HEIGHT + 2.0 * MARGIN);
        buttons.setEnabled(false);
    }

    /**
     * Sets where a finger may pull a shot.
     *
     * @param newField The field.
     */
    void setField(Field newField)
    {
        field = newField;
    }

    /**
     * Shows the buttons a match needs.
     *
     * @param driving {@code true} for the ones that drive.
     * @param playing {@code true} for the pause.
     */
    void show(boolean driving, boolean playing)
    {
        buttons.setEnabled(driving || playing);
        for (int button = 0; button < PAUSE; button++)
        {
            buttons.setShown(button, driving);
        }
        buttons.setShown(PAUSE, playing);
    }

    /**
     * Forgets the fingers and the whole map.
     */
    void reset()
    {
        sling.reset();
    }

    /**
     * Tells whether a finger that lands may pull a shot.
     *
     * @param pointer The finger.
     * @return {@code true} if it is neither on a button nor on the display.
     */
    private boolean isPuller(int pointer)
    {
        return isBeside(pointer) && field.isFree(state.getPointerX(pointer), state.getPointerY(pointer));
    }

    /**
     * Tells whether a finger is beside the buttons.
     *
     * @param pointer The finger.
     * @return {@code true} if no button shown is under it.
     */
    private boolean isBeside(int pointer)
    {
        return !buttons.isOnButton(state.getPointerX(pointer), state.getPointerY(pointer));
    }

    /**
     * Reads the fingers of a step.
     *
     * @param clicked {@code true} if the first finger pressed at this step.
     */
    void update(boolean clicked)
    {
        touched = false;
        for (int pointer = 0; pointer < fingers.length; pointer++)
        {
            final boolean inside = state.isPointerInside(pointer);
            if (inside && !fingers[pointer])
            {
                land(pointer);
            }
            fingers[pointer] = inside;
        }
        if (clicked && !touched)
        {
            // A tap shorter than a step has already left the frame, at the place it touched
            land(POINTER);
        }
        sling.update(state, puller, STEP);
    }

    /**
     * Keeps the place of a finger that lands beside the buttons.
     *
     * @param pointer The finger.
     */
    private void land(int pointer)
    {
        if (isBeside(pointer))
        {
            touched = true;
            touchX = state.getPointerX(pointer);
            touchY = state.getPointerY(pointer);
        }
    }

    /**
     * Tells whether a finger landed beside the buttons at this step.
     *
     * @return {@code true} if it landed.
     */
    boolean wasTouched()
    {
        return touched;
    }

    /**
     * Returns the horizontal place of the last landing.
     *
     * @return The place, in pixels of the frame.
     */
    double getTouchX()
    {
        return touchX;
    }

    /**
     * Returns the vertical place of the last landing.
     *
     * @return The place, in pixels of the frame.
     */
    double getTouchY()
    {
        return touchY;
    }

    /**
     * Returns the shot pulled by a finger.
     *
     * @return The sling.
     */
    Sling getSling()
    {
        return sling;
    }

    /**
     * Draws the buttons.
     *
     * @param commands The render commands.
     * @param white A white pixel.
     * @param icons The sheet of the pictures of the buttons.
     * @param text The text drawer.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, Image white, SpriteSheet icons, GameText text, int layer)
    {
        final TouchAreas areas = state.getTouchAreas();
        final int shown = buttons.isEnabled() ? Math.min(COUNT, areas.getCount()) : 0;
        for (int button = 0; button < shown; button++)
        {
            if (areas.isEnabled(button))
            {
                final double x = areas.getX(button);
                final double y = areas.getY(button);
                final double width = areas.getWidth(button);
                final double height = areas.getHeight(button);
                Draw.bar(commands, white, x, y, width, height).tint(PLATE).alpha(PLATE_ALPHA).layer(layer);
                icons.draw(commands, ICON + button)
                     .position((float) (x + (width - icons.getCellWidth()) / 2.0),
                               (float) (y + (height - icons.getCellHeight()) / 2.0))
                     .layer(layer);
            }
        }
        if (buttons.isEnabled())
        {
            buttons.render(commands, white, text, layer);
        }
    }
}
