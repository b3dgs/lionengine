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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.TouchAreas;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * The virtual buttons of a game played by touch (ADR-0145, ADR-0472): the labels and the drawing of the areas of its
 * input state ({@link TouchAreas}), each holding an action while a finger is on it.
 *
 * <p>
 * The game reads its actions, whatever holds them. The buttons do nothing until they are enabled
 * ({@link #setEnabled(boolean)}): the desktop mouse is a pointer too, and a game played with a mouse has no virtual
 * buttons. Drawn as translucent white rectangles with their label. One per input state, which takes no other area.
 * Shared by the games of the showcase; runtime thread only.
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

    /** The areas of the buttons, by index of button. */
    private final TouchAreas areas;
    /** Labels, by index of button. */
    private final List<String> labels = new ArrayList<>();

    /**
     * Creates the buttons, none added and disabled.
     *
     * @param state The input state of the touches, whose actions the buttons hold.
     */
    public TouchButtons(InputState state)
    {
        areas = state.getTouchAreas();
    }

    /**
     * Adds a button that holds a digital action, or gives {@code 1} to an analog one.
     *
     * @param label The label drawn at its center.
     * @param action The action, declared in the bindings.
     * @param x The left edge, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels.
     * @param width The width, in logical-frame pixels.
     * @param height The height, in logical-frame pixels.
     * @return The index of the button, from {@code 0} in the order of addition.
     */
    public int add(String label, Action action, double x, double y, double width, double height)
    {
        labels.add(label);
        return areas.add(action, x, y, width, height);
    }

    /**
     * Adds a button that gives {@code -1} to an analog action.
     *
     * @param label The label drawn at its center.
     * @param action The analog action, declared in the bindings.
     * @param x The left edge, in logical-frame pixels.
     * @param y The top edge, in logical-frame pixels.
     * @param width The width, in logical-frame pixels.
     * @param height The height, in logical-frame pixels.
     * @return The index of the button, from {@code 0} in the order of addition.
     */
    public int addNegative(String label, Action action, double x, double y, double width, double height)
    {
        labels.add(label);
        return areas.addNegative(action, x, y, width, height);
    }

    /**
     * Changes the label of a button, such as after a change of the language of the player.
     *
     * @param button The index of the button.
     * @param label The label drawn at its center.
     */
    public void setLabel(int button, String label)
    {
        labels.set(button, label);
    }

    /**
     * Enables or disables the buttons.
     *
     * @param enabled {@code true} while the game is played with them.
     */
    public void setEnabled(boolean enabled)
    {
        areas.setEnabled(enabled);
    }

    /**
     * Shows or hides one button, which holds nothing while hidden.
     *
     * @param button The index of the button.
     * @param shown {@code true} to show it.
     */
    public void setShown(int button, boolean shown)
    {
        areas.setEnabled(button, shown);
    }

    /**
     * Tells whether the buttons are enabled.
     *
     * @return {@code true} if enabled.
     */
    public boolean isEnabled()
    {
        return areas.isEnabled();
    }

    /**
     * Tells whether a position is on a button shown, such as the place of a finger.
     *
     * @param x The horizontal position, in logical-frame pixels.
     * @param y The vertical position, in logical-frame pixels.
     * @return {@code true} if a button contains it, {@code false} while the buttons are disabled.
     */
    public boolean isOnButton(double x, double y)
    {
        return areas.find(x, y) != TouchAreas.NONE;
    }

    /**
     * Draws the buttons shown, when enabled: a translucent rectangle each, more opaque while held, and its label.
     *
     * @param commands The render commands.
     * @param white A white image, scaled to each button and read at its place in its texture (packed or not).
     * @param text The text of the labels, on its own layer.
     * @param layer The layer of the rectangles.
     */
    public void render(CommandBuffer commands, Image white, GameText text, int layer)
    {
        for (int button = 0; button < labels.size(); button++)
        {
            if (areas.isEnabled(button))
            {
                final double x = areas.getX(button);
                final double y = areas.getY(button);
                final double width = areas.getWidth(button);
                final double height = areas.getHeight(button);
                white.draw(commands)
                     .position((float) x, (float) y)
                     .scale((float) (width / white.getWidth()), (float) (height / white.getHeight()))
                     .alpha(areas.isHeld(button) ? HELD : RELEASED)
                     .layer(layer);
                text.drawCentered(labels.get(button),
                                  x + width / 2.0,
                                  y + (height - LABEL_HEIGHT) / 2.0,
                                  1,
                                  LABEL);
            }
        }
    }
}
