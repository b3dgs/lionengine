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
package com.b3dgs.lionengine.showcase.ridge.app.hud;

import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.showcase.GameText;

/**
 * The crops of the crew that plays, at the bottom of the frame: each in its slot with what is left of it, the chosen
 * one in gold with its name over the bar.
 */
final class CropBar
{
    /** Count of a crop without end. */
    static final int ENDLESS = -1;
    /** Rank of no crop. */
    static final int NONE = -1;

    /** Center of the frame. */
    private static final int CENTER = 320;
    /** Distance between two slots. */
    private static final int PITCH = 26;
    /** Top of the slots. */
    private static final int TOP = 332;
    /** Pixels over the bar that still belong to it, for a finger. */
    private static final int FINGER = 10;
    /** Top of the name. */
    private static final int NAME_Y = 320;
    /** Right edge of a count in its slot. */
    private static final int COUNT_X = 23;
    /** Top of a count in its slot. */
    private static final int COUNT_Y = 15;
    /** Left edge of the sign of a crop without end in its slot. */
    private static final int ENDLESS_X = 3;
    /** Top of the sign of a crop without end in its slot. */
    private static final int ENDLESS_Y = 10;
    /** Half the width of a digit. */
    private static final int DIGIT = 3;
    /** Smallest number of two digits. */
    private static final int TWO_DIGITS = 10;
    /** Opacity of a crop there is none of. */
    private static final float GONE = 0.3F;
    /** Opacity of the bar while nobody chooses. */
    private static final float IDLE = 0.55F;
    /** Color of the name. */
    private static final int GOLD = 0xFFFFE27A;
    /** Color of a count. */
    private static final int LIGHT = 0xFFFFF6E0;

    /** What is left of each crop. */
    private final int[] counts;
    /** The rank of the crop chosen. */
    private int chosen;
    /** The name of the crop chosen. */
    private String name = "";
    /** {@code true} while a person chooses. */
    private boolean active;

    /**
     * Creates the bar.
     *
     * @param crops The number of crops.
     */
    CropBar(int crops)
    {
        super();

        counts = new int[crops];
    }

    /**
     * Sets what is left of a crop.
     *
     * @param crop The rank of the crop.
     * @param count The count, {@link #ENDLESS} without end.
     */
    void setCount(int crop, int count)
    {
        counts[crop] = count;
    }

    /**
     * Sets the crop chosen.
     *
     * @param crop The rank of the crop.
     * @param newName Its name.
     */
    void setChosen(int crop, String newName)
    {
        chosen = crop;
        name = newName;
    }

    /**
     * Tells whether a person chooses.
     *
     * @param choosing {@code true} while one does.
     */
    void setActive(boolean choosing)
    {
        active = choosing;
    }

    /**
     * Finds the crop at a place of the frame, its place a little higher than its picture for a finger.
     *
     * @param x The horizontal place, in pixels.
     * @param y The vertical place, in pixels.
     * @return Its rank, {@link #NONE} for none.
     */
    int find(double x, double y)
    {
        final double left = CENTER - counts.length * PITCH / 2.0;
        final int rank = (int) Math.floor((x - left) / PITCH);
        return y >= TOP - FINGER && rank >= 0 && rank < counts.length ? rank : NONE;
    }

    /**
     * Draws the bar.
     *
     * @param commands The render commands.
     * @param text The text drawer.
     * @param pictures The pictures.
     * @param layer The layer.
     */
    void render(CommandBuffer commands, GameText text, HudPictures pictures, int layer)
    {
        final int left = CENTER - counts.length * PITCH / 2;
        final float opacity = active ? 1.0F : IDLE;
        for (int crop = 0; crop < counts.length; crop++)
        {
            final int x = left + crop * PITCH;
            final int slot = crop == chosen && active ? HudPictures.SLOT_CHOSEN : HudPictures.SLOT;
            pictures.drawIcon(commands, slot, x, TOP).alpha(opacity).layer(layer);
            pictures.drawCrop(commands, crop, x, TOP).alpha(counts[crop] == 0 ? GONE : opacity).layer(layer);
            if (counts[crop] == ENDLESS)
            {
                pictures.drawIcon(commands, HudPictures.ENDLESS, x + ENDLESS_X, TOP + ENDLESS_Y)
                        .alpha(opacity)
                        .layer(layer);
            }
            else if (active)
            {
                final int digits = counts[crop] < TWO_DIGITS ? 1 : 2;
                text.drawNumber(counts[crop], (double) x + COUNT_X - digits * DIGIT, (double) TOP + COUNT_Y, 1, LIGHT);
            }
        }
        if (active)
        {
            text.drawCentered(name, CENTER, NAME_Y, 1, GOLD);
        }
    }
}
