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

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The virtual buttons of a game played by touch (ADR-0145): rectangles of the logical frame, each held while a finger
 * touches it.
 *
 * <p>
 * The buttons read every pointer of the input state ({@link InputState#POINTERS}): on Android each touch is a pointer
 * inside the presented frame while it lasts (ADR-0122), so a button is held while any finger is on it, and several
 * buttons are held at once by several fingers. A button is pressed in the step its first finger arrives, as a key.
 * They do nothing until {@link #enable()}: the desktop mouse is pointer {@code 0} too, and a game played with a mouse
 * has no virtual buttons. Drawn as translucent white rectangles with their label; the game hides them while a gamepad
 * plays. Shared by the games of the showcase; runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class TouchButtons
{
    /** Opacity of a released button. */
    private static final float RELEASED = 0.2F;
    /** Opacity of a held button. */
    private static final float HELD = 0.45F;
    /** Color of the labels. */
    private static final int LABEL = 0xFFFFFFFF;
    /** Height of a label line, in pixels, to center it vertically. */
    private static final int LABEL_HEIGHT = 10;
    /** Error: no room for another button. */
    private static final String ERROR_FULL = "No room for another button, capacity: ";

    /** Left edges, in logical-frame pixels. */
    private final double[] left;
    /** Top edges, in logical-frame pixels. */
    private final double[] top;
    /** Widths, in logical-frame pixels. */
    private final double[] width;
    /** Heights, in logical-frame pixels. */
    private final double[] height;
    /** Labels. */
    private final String[] labels;
    /** {@code true} while a finger is on the button. */
    private final boolean[] down;
    /** {@code true} in the step the button was pressed. */
    private final boolean[] pressed;
    /** Number of buttons. */
    private int count;
    /** {@code true} once enabled. */
    private boolean enabled;

    /**
     * Creates the buttons, none added and disabled.
     *
     * @param capacity The largest number of buttons.
     */
    public TouchButtons(int capacity)
    {
        left = new double[capacity];
        top = new double[capacity];
        width = new double[capacity];
        height = new double[capacity];
        labels = new String[capacity];
        down = new boolean[capacity];
        pressed = new boolean[capacity];
    }

    /**
     * Adds a button.
     *
     * @param label The label drawn at its center.
     * @param x The left edge, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels.
     * @param w The width, in logical-frame pixels.
     * @param h The height, in logical-frame pixels.
     * @return The index of the button, from {@code 0} in the order of addition.
     * @throws IllegalStateException If the capacity is reached.
     */
    public int add(String label, double x, double y, double w, double h)
    {
        if (count == labels.length)
        {
            throw new IllegalStateException(ERROR_FULL + labels.length);
        }
        left[count] = x;
        top[count] = y;
        width[count] = w;
        height[count] = h;
        labels[count] = label;
        count++;
        return count - 1;
    }

    /**
     * Changes the label of a button, such as after a change of the language of the player.
     *
     * @param button The index of the button, from {@link #add(String, double, double, double, double)}.
     * @param label The label drawn at its center.
     */
    public void setLabel(int button, String label)
    {
        labels[button] = label;
    }

    /**
     * Enables the buttons: the game is played by touch.
     */
    public void enable()
    {
        enabled = true;
    }

    /**
     * Tells whether the buttons are enabled.
     *
     * @return {@code true} once enabled.
     */
    public boolean isEnabled()
    {
        return enabled;
    }

    /**
     * Reads the pointers of the step; called once per update step, after the input state advanced.
     *
     * @param state The input state of the touches.
     */
    public void update(InputState state)
    {
        for (int button = 0; button < count; button++)
        {
            final boolean held = enabled && isTouched(state, button);
            pressed[button] = held && !down[button];
            down[button] = held;
        }
    }

    /**
     * Tells whether a finger touches a button.
     *
     * @param state The input state.
     * @param button The button.
     * @return {@code true} if a pointer inside the frame is on it.
     */
    private boolean isTouched(InputState state, int button)
    {
        boolean touched = false;
        for (int pointer = 0; pointer < InputState.POINTERS && !touched; pointer++)
        {
            touched = state.isPointerInside(pointer)
                      && contains(button, state.getPointerX(pointer), state.getPointerY(pointer));
        }
        return touched;
    }

    /**
     * Tells whether a button contains a position.
     *
     * @param button The button.
     * @param x The horizontal position, in logical-frame pixels.
     * @param y The vertical position, in logical-frame pixels.
     * @return {@code true} if inside, edges included.
     */
    private boolean contains(int button, double x, double y)
    {
        final boolean horizontal = x >= left[button] && x <= left[button] + width[button];
        return horizontal && y >= top[button] && y <= top[button] + height[button];
    }

    /**
     * Tells whether a position is on a button, such as the place of a finger.
     *
     * @param x The horizontal position, in logical-frame pixels.
     * @param y The vertical position, in logical-frame pixels.
     * @return {@code true} if a button contains it, edges included.
     */
    public boolean isOnButton(double x, double y)
    {
        boolean on = false;
        for (int button = 0; button < count && !on; button++)
        {
            on = contains(button, x, y);
        }
        return on;
    }

    /**
     * Tells whether a button is held.
     *
     * @param button The button.
     * @return {@code true} while a finger is on it.
     */
    public boolean isDown(int button)
    {
        return down[button];
    }

    /**
     * Tells whether a button was pressed at this step.
     *
     * @param button The button.
     * @return {@code true} in the step its first finger arrived.
     */
    public boolean wasPressed(int button)
    {
        return pressed[button];
    }

    /**
     * Draws the buttons, when enabled: a translucent rectangle each, more opaque while held, and its label.
     *
     * @param commands The render commands.
     * @param white A white image, scaled to each button and read at its place in its texture (packed or not).
     * @param text The text of the labels, on its own layer.
     * @param layer The layer of the rectangles.
     */
    public void render(CommandBuffer commands, Image white, GameText text, int layer)
    {
        if (enabled)
        {
            for (int button = 0; button < count; button++)
            {
                final float x = (float) left[button];
                final float y = (float) top[button];
                final float scaleX = (float) (width[button] / white.getWidth());
                final float scaleY = (float) (height[button] / white.getHeight());
                commands.add(white.getTexture(),
                             white.getTextureX(),
                             white.getTextureY(),
                             white.getWidth(),
                             white.getHeight())
                        .position(x, y)
                        .scale(scaleX, scaleY)
                        .alpha(down[button] ? HELD : RELEASED)
                        .layer(layer);
                final double centerX = left[button] + width[button] / 2.0;
                final double centerY = top[button] + (height[button] - LABEL_HEIGHT) / 2.0;
                text.drawCentered(labels[button], centerX, centerY, 1, LABEL);
            }
        }
    }
}
