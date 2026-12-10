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
package com.b3dgs.lionengine.showcase.hollow;

import java.util.function.IntPredicate;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.PinchGesture;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.GameText;
import com.b3dgs.lionengine.showcase.TouchButtons;

/**
 * The touch play of the hunt (ADR-0184): the virtual buttons and the finger that aims.
 *
 * <p>
 * The buttons ({@link TouchButtons}): a pad of four strips at the bottom left whose corners overlap, a finger on a
 * corner walking along a diagonal; a run button at the bottom right, beside the button of the bag; a pause button at
 * the top left, under the gauges; and, while the backpack is open, an information button and a split button under it,
 * left of the backpack, which switch the inspect mode and the split of a stack of the inventory screen and are drawn
 * brighter while their mode is on. A finger that touched down on
 * a button stays a finger of the buttons until it is lifted, wherever it slides. The finger that aims is the first
 * other finger on the frame: it swings toward the world and handles the inventory screen ({@link TouchGesture}).
 * Nothing works until {@link #enable()}. Runtime thread only.
 * </p>
 *
 * <p>
 * While the hunt lets it ({@link #setPinchable(boolean)}), two fingers that did not touch down on a button pinch
 * ({@link PinchGesture}, ADR-0353): the scale of each step is {@link #getPinchScale()}, and these fingers neither aim
 * nor swing; when one is lifted, the other is ignored until it is lifted too. A finger on a button and one other
 * finger do not pinch: the other finger aims as before.
 * </p>
 */
final class TouchPad
{
    /** Key of the text of the run button, its label until {@link #translate(GameStrings)}. */
    private static final String KEY_RUN = "touch.run";
    /** Key of the text of the information button. */
    private static final String KEY_INFO = "touch.info";
    /** Key of the text of the split button. */
    private static final String KEY_SPLIT = "touch.split";
    /** Layer of the buttons, under the display and the inventory screen. */
    static final int LAYER = Assets.TEXT_LAYER - 1;

    /** Margin of the buttons to the edges of the frame, in pixels. */
    private static final int MARGIN = 12;
    /** Side of the pad, in pixels. */
    private static final int PAD = 120;
    /** Width of a strip of the pad, in pixels. */
    private static final int STRIP = 40;
    /** Left edge of the pad, in pixels. */
    private static final int PAD_LEFT = MARGIN;
    /** Top edge of the pad, in pixels. */
    private static final int PAD_TOP = Game.HEIGHT - MARGIN - PAD;
    /** Left edge of the run button, in pixels: left of the button of the bag. */
    private static final int RUN_LEFT = 532;
    /** Top edge of the run button, in pixels: under the backpack. */
    private static final int RUN_TOP = 316;
    /** Width of the run button, in pixels. */
    private static final int RUN_WIDTH = 64;
    /** Height of the run button, in pixels. */
    private static final int RUN_HEIGHT = 40;
    /** Left edge of the pause button, in pixels. */
    private static final int PAUSE_LEFT = MARGIN;
    /** Top edge of the pause button, in pixels: under the gauges. */
    private static final int PAUSE_TOP = 44;
    /** Side of the pause button, in pixels. */
    private static final int PAUSE_SIDE = 32;
    /** Left edge of the information button, in pixels: left of the backpack. */
    private static final int INFO_LEFT = 362;
    /** Top edge of the information button, in pixels. */
    private static final int INFO_TOP = 24;
    /** Width of the information button, in pixels. */
    private static final int INFO_WIDTH = 48;
    /** Height of the information button, in pixels. */
    private static final int INFO_HEIGHT = 24;
    /** Left edge of the split button, in pixels: under the information button. */
    private static final int SPLIT_LEFT = INFO_LEFT;
    /** Top edge of the split button, in pixels. */
    private static final int SPLIT_TOP = INFO_TOP + INFO_HEIGHT + 4;
    /** Width of the split button, in pixels. */
    private static final int SPLIT_WIDTH = INFO_WIDTH;
    /** Height of the split button, in pixels. */
    private static final int SPLIT_HEIGHT = INFO_HEIGHT;
    /** Number of buttons always shown. */
    private static final int FIXED_BUTTONS = 6;
    /** Opacity of the mark of the inspect mode, over the information button. */
    private static final float MARK = 0.35F;

    /** The buttons always shown. */
    private final TouchButtons buttons = new TouchButtons(FIXED_BUTTONS);
    /** The information and split buttons, shown while the backpack is open. */
    private final TouchButtons info = new TouchButtons(2);
    /** Strip walking left. */
    private final int left;
    /** Strip walking right. */
    private final int right;
    /** Strip walking up. */
    private final int up;
    /** Strip walking down. */
    private final int down;
    /** Run button. */
    private final int run;
    /** Pause button. */
    private final int pause;
    /** Split button, in the group of the information button. */
    private final int split;
    /** Information button. */
    private final int inspect;
    /** {@code true} for each pointer inside the frame at the previous step. */
    private final boolean[] inside = new boolean[InputState.POINTERS];
    /** {@code true} for each pointer that touched down on a button. */
    private final boolean[] onButton = new boolean[InputState.POINTERS];
    /** {@code true} for each pointer that touched down at this step. */
    private final boolean[] arrived = new boolean[InputState.POINTERS];
    /** {@code true} for each pointer that took part in a pinch, until it is lifted. */
    private final boolean[] pinched = new boolean[InputState.POINTERS];
    /** The fingers that may start a pinch: neither on a button nor left from a pinch. */
    private final IntPredicate free = pointer -> !onButton[pointer] && !pinched[pointer];
    /** The pinch of two free fingers. */
    private final PinchGesture pinch = new PinchGesture();
    /** {@code true} while the hunt lets the fingers pinch. */
    private boolean pinchable;
    /** {@code true} while the information button is shown. */
    private boolean infoShown;
    /** The pointer of the finger that aims, {@code -1} for none. */
    private int aim = -1;
    /** {@code true} if the finger that aims touched down at this step. */
    private boolean aimPressed;
    /** Last position of the finger that aims, in pixels. */
    private double aimX;
    /** Last position of the finger that aims, in pixels. */
    private double aimY;

    /**
     * Creates the buttons, disabled.
     */
    TouchPad()
    {
        left = buttons.add("<", PAD_LEFT, PAD_TOP, STRIP, PAD);
        right = buttons.add(">", (double) PAD_LEFT + PAD - STRIP, PAD_TOP, STRIP, PAD);
        up = buttons.add("^", PAD_LEFT, PAD_TOP, PAD, STRIP);
        down = buttons.add("V", PAD_LEFT, (double) PAD_TOP + PAD - STRIP, PAD, STRIP);
        run = buttons.add(KEY_RUN, RUN_LEFT, RUN_TOP, RUN_WIDTH, RUN_HEIGHT);
        pause = buttons.add("II", PAUSE_LEFT, PAUSE_TOP, PAUSE_SIDE, PAUSE_SIDE);
        inspect = info.add(KEY_INFO, INFO_LEFT, INFO_TOP, INFO_WIDTH, INFO_HEIGHT);
        split = info.add(KEY_SPLIT, SPLIT_LEFT, SPLIT_TOP, SPLIT_WIDTH, SPLIT_HEIGHT);
    }

    /**
     * Plays by touch: enables the buttons and the finger that aims.
     */
    void enable()
    {
        buttons.enable();
        info.enable();
    }

    /**
     * Writes the labels of the buttons in the language of the player; the other buttons show symbols.
     *
     * @param strings The texts of the game.
     */
    void translate(GameStrings strings)
    {
        buttons.setLabel(run, strings.get(KEY_RUN));
        info.setLabel(inspect, strings.get(KEY_INFO));
        info.setLabel(split, strings.get(KEY_SPLIT));
    }

    /**
     * Tells whether the hunt is played by touch.
     *
     * @return {@code true} once enabled.
     */
    boolean isEnabled()
    {
        return buttons.isEnabled();
    }

    /**
     * Shows or hides the information button.
     *
     * @param shown {@code true} while the backpack is open.
     */
    void setInfoShown(boolean shown)
    {
        infoShown = shown;
    }

    /**
     * Reads the fingers of the step; called once per update step, after the input state advanced.
     *
     * @param state The input state of the touches.
     */
    void update(InputState state)
    {
        buttons.update(state);
        info.update(state);
        readFingers(state);
        updatePinch(state);
        final int found = findAim();
        aim = found;
        aimPressed = found >= 0 && arrived[found];
        if (found >= 0)
        {
            aimX = state.getPointerX(found);
            aimY = state.getPointerY(found);
        }
    }

    /**
     * Reads which fingers are on the frame, which touched down at this step and where, and forgets the pinch of the
     * fingers lifted.
     *
     * @param state The input state of the touches.
     */
    private void readFingers(InputState state)
    {
        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            final boolean now = isEnabled() && state.isPointerInside(pointer);
            arrived[pointer] = now && !inside[pointer];
            if (arrived[pointer])
            {
                onButton[pointer] = isOnButton(state.getPointerX(pointer), state.getPointerY(pointer));
            }
            if (!now)
            {
                pinched[pointer] = false;
            }
            inside[pointer] = now;
        }
    }

    /**
     * Finds the finger that aims: the first one on the frame that neither touched down on a button nor pinched.
     *
     * @return The pointer, {@code -1} for none.
     */
    private int findAim()
    {
        int found = -1;
        for (int pointer = 0; pointer < InputState.POINTERS && found < 0; pointer++)
        {
            if (inside[pointer] && !onButton[pointer] && !pinched[pointer])
            {
                found = pointer;
            }
        }
        return found;
    }

    /**
     * Follows the pinch while the hunt lets it, and marks its fingers; forgets it otherwise.
     *
     * @param state The input state of the touches.
     */
    private void updatePinch(InputState state)
    {
        if (pinchable && isEnabled())
        {
            pinch.update(state, free);
            if (pinch.isActive())
            {
                pinched[pinch.getFirst()] = true;
                pinched[pinch.getSecond()] = true;
            }
        }
        else
        {
            pinch.reset();
        }
    }

    /**
     * Lets the fingers pinch or not: only while the hunt runs, not paused, the backpack closed. Read at the next
     * {@link #update(InputState)}.
     *
     * @param allowed {@code true} to let two free fingers pinch.
     */
    void setPinchable(boolean allowed)
    {
        pinchable = allowed;
    }

    /**
     * Returns the scale of the pinch of this step.
     *
     * @return The distance between the two fingers over the distance of the last scale, {@code 1} with no pinch.
     */
    double getPinchScale()
    {
        return pinch.getScale();
    }

    /**
     * Tells whether two fingers pinch at this step.
     *
     * @return {@code true} while a pinch runs.
     */
    boolean isPinching()
    {
        return pinch.isActive();
    }

    /**
     * Tells whether a place is on a button shown.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     * @return {@code true} if on the pad, the run, the pause, or the information or split button shown.
     */
    private boolean isOnButton(double x, double y)
    {
        final boolean fixed = contains(x, y, PAD_LEFT, PAD_TOP, PAD, PAD)
                              || contains(x, y, RUN_LEFT, RUN_TOP, RUN_WIDTH, RUN_HEIGHT)
                              || contains(x, y, PAUSE_LEFT, PAUSE_TOP, PAUSE_SIDE, PAUSE_SIDE);
        final boolean shown = contains(x, y, INFO_LEFT, INFO_TOP, INFO_WIDTH, INFO_HEIGHT)
                              || contains(x, y, SPLIT_LEFT, SPLIT_TOP, SPLIT_WIDTH, SPLIT_HEIGHT);
        return fixed || infoShown && shown;
    }

    /**
     * Tells whether a rectangle contains a place.
     *
     * @param x The horizontal position, in pixels.
     * @param y The vertical position, in pixels.
     * @param rectX The left edge, in pixels.
     * @param rectY The top edge, in pixels.
     * @param width The width, in pixels.
     * @param height The height, in pixels.
     * @return {@code true} if inside, edges included.
     */
    private static boolean contains(double x, double y, int rectX, int rectY, int width, int height)
    {
        final boolean horizontal = x >= rectX && x <= rectX + width;
        return horizontal && y >= rectY && y <= rectY + height;
    }

    /**
     * Returns the horizontal walk of the pad.
     *
     * @return {@code -1} (left), {@code 0} or {@code 1} (right).
     */
    double getMoveX()
    {
        return axis(right, left);
    }

    /**
     * Returns the vertical walk of the pad.
     *
     * @return {@code -1} (down), {@code 0} or {@code 1} (up).
     */
    double getMoveY()
    {
        return axis(up, down);
    }

    /**
     * Returns the walk along an axis.
     *
     * @param positive The strip of the positive direction.
     * @param negative The strip of the negative direction.
     * @return The walk, from {@code -1} to {@code 1}.
     */
    private double axis(int positive, int negative)
    {
        double value = 0.0;
        if (buttons.isDown(positive))
        {
            value += 1.0;
        }
        if (buttons.isDown(negative))
        {
            value -= 1.0;
        }
        return value;
    }

    /**
     * Tells whether the run button is held.
     *
     * @return {@code true} while held.
     */
    boolean isRun()
    {
        return buttons.isDown(run);
    }

    /**
     * Tells whether the pause button was pressed at this step.
     *
     * @return {@code true} if pressed.
     */
    boolean wasPause()
    {
        return buttons.wasPressed(pause);
    }

    /**
     * Tells whether the information button was pressed at this step, while shown.
     *
     * @return {@code true} if pressed.
     */
    boolean wasInfo()
    {
        return infoShown && info.wasPressed(inspect);
    }

    /**
     * Tells whether the split button was pressed at this step, while shown.
     *
     * @return {@code true} if pressed.
     */
    boolean wasSplit()
    {
        return infoShown && info.wasPressed(split);
    }

    /**
     * Tells whether a finger aims.
     *
     * @return {@code true} while a finger that did not touch down on a button is on the frame.
     */
    boolean isAimDown()
    {
        return aim >= 0;
    }

    /**
     * Tells whether the finger that aims touched down at this step.
     *
     * @return {@code true} if it arrived at this step.
     */
    boolean wasAimPressed()
    {
        return aimPressed;
    }

    /**
     * Returns the horizontal position of the finger that aims, or where the last one was lifted.
     *
     * @return The position, in pixels of the logical frame.
     */
    double getAimX()
    {
        return aimX;
    }

    /**
     * Returns the vertical position of the finger that aims, or where the last one was lifted.
     *
     * @return The position, in pixels of the logical frame, Y down.
     */
    double getAimY()
    {
        return aimY;
    }

    /**
     * Draws the buttons, when enabled.
     *
     * @param commands The render commands.
     * @param white A white image, scaled to each button.
     * @param text The text of the labels.
     * @param inspect {@code true} while the inspect mode of the inventory screen is on.
     * @param splitting {@code true} while the split of a stack is on.
     */
    void render(CommandBuffer commands, Image white, GameText text, boolean inspect, boolean splitting)
    {
        buttons.render(commands, white, text, LAYER);
        if (infoShown)
        {
            info.render(commands, white, text, LAYER);
        }
        if (infoShown && isEnabled())
        {
            if (inspect)
            {
                mark(commands, white, INFO_LEFT, INFO_TOP);
            }
            if (splitting)
            {
                mark(commands, white, SPLIT_LEFT, SPLIT_TOP);
            }
        }
    }

    /**
     * Draws the mark of a mode switched on, over its button.
     *
     * @param commands The render commands.
     * @param white A white image, scaled to the button.
     * @param left The left edge of the button, in pixels.
     * @param top The top edge of the button, in pixels.
     */
    private static void mark(CommandBuffer commands, Image white, int left, int top)
    {
        final float scaleX = (float) ((double) INFO_WIDTH / white.getWidth());
        final float scaleY = (float) ((double) INFO_HEIGHT / white.getHeight());
        commands.add(white.getTexture(),
                     white.getTextureX(),
                     white.getTextureY(),
                     white.getWidth(),
                     white.getHeight())
                .position((float) left, (float) top)
                .scale(scaleX, scaleY)
                .alpha(MARK)
                .layer(LAYER);
    }
}
