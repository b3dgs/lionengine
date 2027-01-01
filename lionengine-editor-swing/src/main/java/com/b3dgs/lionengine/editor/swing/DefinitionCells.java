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

import java.awt.Component;
import java.util.function.IntFunction;

import javax.swing.DefaultListCellRenderer;
import javax.swing.Icon;
import javax.swing.JList;
import javax.swing.SwingConstants;

/**
 * Draws a definition of the palette of the level tab (ADR-0630): its picture over its short name, its whole key or id
 * in the tool tip.
 */
@SuppressWarnings("serial")
final class DefinitionCells extends DefaultListCellRenderer
{
    /**
     * Returns the short name of a definition.
     *
     * @param key The key of an object file, or a registry id.
     * @return The name of the file without its folder and its extension, or the id without what comes before a colon.
     */
    static String getName(String key)
    {
        final String name = key.substring(Math.max(key.lastIndexOf('/'), key.lastIndexOf(':')) + 1);
        return name.endsWith(FileNames.EXTENSION) ? name.substring(0, name.length() - FileNames.EXTENSION.length())
                                                  : name;
    }

    /** Gives the picture of the definition of a cell. */
    private final transient IntFunction<Icon> pictures;

    /**
     * Creates the renderer.
     *
     * @param pictures Gives the picture of the definition of a cell.
     */
    DefinitionCells(IntFunction<Icon> pictures)
    {
        super();
        this.pictures = pictures;
    }

    @Override
    public Component getListCellRendererComponent(JList<?> list,
                                                  Object value,
                                                  int index,
                                                  boolean selected,
                                                  boolean focused)
    {
        super.getListCellRendererComponent(list, value, index, selected, focused);
        final String key = String.valueOf(value);
        setText(getName(key));
        setToolTipText(key);
        setIcon(index < 0 ? null : pictures.apply(index));
        setHorizontalAlignment(SwingConstants.CENTER);
        setHorizontalTextPosition(SwingConstants.CENTER);
        setVerticalTextPosition(SwingConstants.BOTTOM);
        return this;
    }
}
