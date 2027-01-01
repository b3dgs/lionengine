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
import com.b3dgs.lionengine.input.SwipeDirection;
import com.b3dgs.lionengine.input.TouchSlide;
import com.b3dgs.lionengine.input.touch.Thumbs;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.ShowcaseGame;
import com.b3dgs.lionengine.showcase.TouchButtons;

/**
 * The controls of the one player of a touch screen (ADR-0145, ADR-0640): the left thumb walks and aims with a stick
 * that starts where it lands, the right thumb attacks with a tap, hops with a slide up and blocks for as long as it
 * stays slid down, and the pause is in the middle of the top.
 *
 * <p>
 * They hold the actions of the first seat while they are shown. A finger that touches down while they are hidden is a
 * tap.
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
    /** Way of the thumb that walks or aims fully, in pixels. */
    private static final double STICK_RADIUS = 32.0;
    /** Radius of the slide that attacks, in pixels. */
    private static final double SLIDE_RADIUS = 36.0;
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
    /** Center of the slide at rest, from the right edge of the frame, in pixels. */
    private static final double SLIDE_REST_X = 48.0;
    /** Center of the slide at rest, from the bottom of the frame, in pixels: a label fits under it. */
    private static final double SLIDE_REST_Y = 54.0;
    /** Steps an attack waits for a slide, so that a hop or a block never attacks first. */
    private static final int PRESS_DELAY = 5;
    /** Side of the place around the pause button that holds it, in pixels. */
    private static final double PAUSE_REACH = 56.0;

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
        final Thumbs thumbs = buttons.createThumbs((int) FRAME_WIDTH, (int) FRAME_HEIGHT);
        thumbs.addStick(seat.walk(), seat.aim(), STICK_RADIUS);
        final TouchSlide slide = thumbs.addSlide(seat.attack(), SLIDE_RADIUS);
        slide.setAction(SwipeDirection.UP, seat.jump());
        slide.setAction(SwipeDirection.DOWN, seat.block());
        slide.setPressDelay(PRESS_DELAY);
        slide.setRest(FRAME_WIDTH - SLIDE_REST_X, FRAME_HEIGHT - SLIDE_REST_Y);
        final int pause = buttons.add("II",
                                      Actions.PAUSE,
                                      (FRAME_WIDTH - PAUSE_WIDTH) / 2.0,
                                      PAUSE_Y,
                                      PAUSE_WIDTH,
                                      PAUSE_HEIGHT);
        buttons.setReach(pause,
                         (FRAME_WIDTH - PAUSE_REACH) / 2.0,
                         PAUSE_Y + (PAUSE_HEIGHT - PAUSE_REACH) / 2.0,
                         PAUSE_REACH,
                         PAUSE_REACH);
    }

    /**
     * Turns the controls of the thumbs on or off, off during a pause: the finger that resumes does not attack.
     *
     * @param playing {@code true} while the match goes on.
     */
    void setPlaying(boolean playing)
    {
        buttons.setPlaying(playing);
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
     * Draws the controls while they are shown. A dark plate under the pause keeps its white label readable over what
     * is pale: the sky of a day, a snow, a lightning.
     *
     * @param game The game.
     * @param white A white image.
     * @param strings The texts of the game.
     * @param layer The layer to draw the controls on, under the text; the plate is on the layer under it.
     */
    void render(ShowcaseGame game, Image white, GameStrings strings, int layer)
    {
        if (isShown())
        {
            if (revision != strings.getRevision())
            {
                revision = strings.getRevision();
                buttons.setSlideLabel(SwipeDirection.NONE, strings.get("touch.attack"));
                buttons.setSlideLabel(SwipeDirection.UP, strings.get("touch.jump"));
                buttons.setSlideLabel(SwipeDirection.DOWN, strings.get("touch.block"));
            }
            Draw.bar(game.getCommands(),
                     white,
                     (FRAME_WIDTH - PAUSE_WIDTH) / 2.0,
                     PAUSE_Y,
                     PAUSE_WIDTH,
                     PAUSE_HEIGHT)
                .tint(PLATE)
                .alpha(PLATE_ALPHA)
                .layer(layer - 1);
            buttons.render(game, white, layer);
        }
    }
}
