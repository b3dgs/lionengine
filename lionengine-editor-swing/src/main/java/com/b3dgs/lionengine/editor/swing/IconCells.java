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
package com.b3dgs.lionengine.editor.swing;

import java.util.List;

import com.b3dgs.lionengine.editor.FileIcon;
import com.b3dgs.lionengine.graphics.SpriteSheet;

/**
 * Chooses the cell of a sheet that stands for it (ADR-0630): the cell or the animation asked, else the animation of
 * something at rest, else the first animation.
 */
final class IconCells
{
    /** The names of the animations of something at rest, the best first. */
    private static final List<String> REST = List.of("idle", "stand", "rest", "wait");

    /**
     * Returns the cell of an icon.
     *
     * @param sheet The sheet.
     * @param icon The icon.
     * @return The cell, {@code -1} when the sheet has not what the icon asks.
     */
    static int find(SpriteSheet sheet, FileIcon icon)
    {
        final int cell;
        if (icon.animation() != null)
        {
            cell = sheet.hasAnimation(icon.animation()) ? sheet.getAnimation(icon.animation()).getFrame(0) : -1;
        }
        else if (icon.cell() == FileIcon.CHOSEN)
        {
            cell = choose(sheet);
        }
        else
        {
            cell = icon.cell() < sheet.getCellCount() ? icon.cell() : -1;
        }
        return cell;
    }

    /**
     * Chooses the cell that stands for a sheet.
     *
     * @param sheet The sheet.
     * @return The first frame of an animation at rest, else of the first animation, else the first cell.
     */
    private static int choose(SpriteSheet sheet)
    {
        String chosen = null;
        for (int i = 0; i < REST.size() && chosen == null; i++)
        {
            chosen = findRest(sheet, REST.get(i));
        }
        if (chosen == null && !sheet.getAnimationNames().isEmpty())
        {
            chosen = sheet.getAnimationNames().get(0);
        }
        return chosen == null ? 0 : sheet.getAnimation(chosen).getFrame(0);
    }

    /**
     * Finds an animation by a part of its name.
     *
     * @param sheet The sheet.
     * @param rest The part of the name.
     * @return The name of the animation, {@code null} if none.
     */
    private static String findRest(SpriteSheet sheet, String rest)
    {
        final List<String> names = sheet.getAnimationNames();
        String found = null;
        for (int i = 0; i < names.size() && found == null; i++)
        {
            if (names.get(i).contains(rest))
            {
                found = names.get(i);
            }
        }
        return found;
    }

    /**
     * Private constructor.
     */
    private IconCells()
    {
        throw new UnsupportedOperationException();
    }
}
