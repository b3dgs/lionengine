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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.PinchGesture;
import com.b3dgs.lionengine.input.PointerFilter;
import com.b3dgs.lionengine.input.TouchStick;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.Draw;
import com.b3dgs.lionengine.showcase.GameStrings;
import com.b3dgs.lionengine.showcase.ShowcaseGame;
import com.b3dgs.lionengine.showcase.TouchButtons;

/**
 * The touch play of the hunt (ADR-0184, ADR-0640): the stick of the left thumb, the virtual buttons and the finger that
 * aims.
 *
 * <p>
 * The left thumb walks with a stick that appears under it, left of the belt and in the border beside the picture, as
 * fast as it is pushed; pushed well past its edge, the soldier runs. The buttons ({@link TouchButtons}) hold the
 * actions of {@link Controls}: a pause button at the top left, under the gauges; and, while the backpack is open, an
 * information button and a split button under it, left of the backpack, which switch the inspect mode and the split of
 * a stack of the inventory screen and are drawn brighter while their mode is on. A finger that touched down on a
 * control stays a finger of it until it is lifted, wherever it slides. The finger that aims is the first other finger:
 * it swings ({@link TouchAim}) and handles the inventory screen ({@link TouchGesture}). The stick leaves its place to
 * the finger that throws a thing held ({@link #setHolding(boolean)}). Nothing works until {@link #enable()}. Runtime
 * thread only.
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
    /** Key of the text of the information button. */
    private static final String KEY_INFO = "touch.info";
    /** Key of the text of the split button. */
    private static final String KEY_SPLIT = "touch.split";
    /** Layer of the buttons, under the display and the inventory screen. */
    static final int LAYER = Assets.TEXT_LAYER - 1;

    /** Margin of the buttons to the edges of the frame, in pixels. */
    private static final int MARGIN = 12;
    /** Right edge of the zone of the stick, in pixels: left of the belt. */
    private static final int STICK_RIGHT = 264;
    /** Way of the thumb that walks at full speed, in pixels. */
    private static final double STICK_RADIUS = 26.0;
    /** Center of the stick at rest, from the left and from the bottom, in pixels. */
    private static final double STICK_REST = 52.0;
    /** Way of the thumb that runs, in radii. */
    private static final double RUN_PULL = 1.7;
    /** Side of the corner that holds the pause button, in pixels. */
    private static final int PAUSE_REACH = 56;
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
    /** Opacity of the mark of the inspect mode, over the information button. */
    private static final float MARK = 0.35F;

    /** The input state of the touches. */
    private final InputState state;
    /** The buttons, those of the information and of the split shown while the backpack is open. */
    private final TouchButtons buttons;
    /** The stick that walks. */
    private final TouchStick stick;
    /** Where the soldier swings. */
    private final TouchAim target = new TouchAim();
    /** Split button. */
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
    private final PointerFilter free = pointer -> !onButton[pointer] && !pinched[pointer];
    /** The pinch of two free fingers. */
    private final PinchGesture pinch = new PinchGesture();
    /** {@code true} while the hunt lets the fingers pinch. */
    private boolean pinchable;
    /** {@code true} while the information and split buttons are shown. */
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
     *
     * @param state The input state of the touches, with the bindings of {@link Controls}.
     */
    TouchPad(InputState state)
    {
        this.state = state;
        buttons = new TouchButtons(state);
        stick = state.getTouchAreas()
                     .addStick(Controls.MOVE_X,
                               Controls.MOVE_Y,
                               -Game.WIDTH,
                               0.0,
                               (double) Game.WIDTH + STICK_RIGHT,
                               2.0 * Game.HEIGHT);
        stick.setRadius(STICK_RADIUS);
        stick.setRest(STICK_REST, Game.HEIGHT - STICK_REST);
        stick.setFloating(true);
        stick.setUpright(true);
        final int pause = buttons.add("II", Controls.PAUSE, PAUSE_LEFT, PAUSE_TOP, PAUSE_SIDE, PAUSE_SIDE);
        buttons.setReach(pause,
                         -Game.WIDTH,
                         PAUSE_TOP - (double) MARGIN,
                         (double) Game.WIDTH + PAUSE_REACH,
                         PAUSE_REACH);
        inspect = buttons.add(KEY_INFO, Controls.INSPECT, INFO_LEFT, INFO_TOP, INFO_WIDTH, INFO_HEIGHT);
        split = buttons.add(KEY_SPLIT, Controls.SPLIT_MODE, SPLIT_LEFT, SPLIT_TOP, SPLIT_WIDTH, SPLIT_HEIGHT);
        setInfoShown(false);
        setPlaying(false);
    }

    /**
     * Turns the stick on for a hunt, and off in the menu.
     *
     * @param playing {@code true} during a hunt.
     */
    void setPlaying(boolean playing)
    {
        buttons.setPlaying(playing);
    }

    /**
     * Leaves the place of the stick to the finger that throws a thing held, unless a thumb walks.
     *
     * @param holding {@code true} while the inventory screen holds a thing.
     */
    void setHolding(boolean holding)
    {
        buttons.setPlaying(stick.isHeld() || !holding);
    }

    /**
     * Tells whether the thumb is pushed far enough to run.
     *
     * @return {@code true} to run.
     */
    boolean isRun()
    {
        return stick.getPull() >= RUN_PULL;
    }

    /**
     * Returns where the soldier swings.
     *
     * @return The aim.
     */
    TouchAim getTarget()
    {
        return target;
    }

    /**
     * Plays by touch: enables the buttons and the finger that aims.
     */
    void enable()
    {
        buttons.setEnabled(true);
    }

    /**
     * Writes the labels of the buttons in the language of the player; the other buttons show symbols.
     *
     * @param strings The texts of the game.
     */
    void translate(GameStrings strings)
    {
        buttons.setLabel(inspect, strings.get(KEY_INFO));
        buttons.setLabel(split, strings.get(KEY_SPLIT));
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
     * Shows or hides the information and split buttons.
     *
     * @param shown {@code true} while the backpack is open.
     */
    void setInfoShown(boolean shown)
    {
        infoShown = shown;
        buttons.setShown(inspect, shown);
        buttons.setShown(split, shown);
    }

    /**
     * Reads the fingers of the step; called once per update step, after the input state advanced.
     */
    void update()
    {
        readFingers();
        updatePinch();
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
     */
    private void readFingers()
    {
        for (int pointer = 0; pointer < InputState.POINTERS; pointer++)
        {
            final boolean now = isEnabled() && state.isPointerTouching(pointer);
            arrived[pointer] = now && !inside[pointer];
            if (arrived[pointer])
            {
                onButton[pointer] = !state.getTouchAreas().isFree(pointer);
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
     */
    private void updatePinch()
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
     * {@link #update()}.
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
     * Tells whether the information button was pressed at this step, while shown.
     *
     * @return {@code true} if pressed.
     */
    boolean wasInfo()
    {
        return infoShown && state.wasPressed(Controls.INSPECT);
    }

    /**
     * Tells whether the split button was pressed at this step, while shown.
     *
     * @return {@code true} if pressed.
     */
    boolean wasSplit()
    {
        return infoShown && state.wasPressed(Controls.SPLIT_MODE);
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
     * Draws the stick and the buttons, when enabled.
     *
     * @param game The game.
     * @param white A white image, scaled to each button.
     * @param inspect {@code true} while the inspect mode of the inventory screen is on.
     * @param splitting {@code true} while the split of a stack is on.
     */
    void render(ShowcaseGame game, Image white, boolean inspect, boolean splitting)
    {
        buttons.render(game, white, LAYER);
        if (infoShown && isEnabled())
        {
            final CommandBuffer commands = game.getCommands();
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
        Draw.bar(commands, white, left, top, INFO_WIDTH, INFO_HEIGHT).alpha(MARK).layer(LAYER);
    }
}
