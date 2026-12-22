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
package com.b3dgs.lionengine.examples.inventory;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.inventory.ui.InventoryStyle;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * The style of the headless inventory examples: the default theme over the font of the counts, the ten digits, and the
 * default highlight colors (REQ-INV-012, ADR-0477).
 */
final class DigitsStyle
{
    /** Size of a glyph cell, in pixels. */
    private static final int GLYPH = 8;
    /** Horizontal advance of a character, in pixels. */
    private static final int ADVANCE = 6;

    /**
     * Creates the style over the font of {@link InventoryPanelExample#FONT_IMAGE}, 8 by 8 pixels a digit, advancing 6
     * pixels.
     *
     * @param sheets The sheets of the example, released by the caller.
     * @return The style.
     */
    static InventoryStyle create(SheetGroup sheets)
    {
        final BitmapFont font = new BitmapFont(sheets.add(InventoryPanelExample.FONT,
                                                          InventoryPanelExample.FONT_IMAGE,
                                                          new SheetGrid(GLYPH, GLYPH)),
                                               InventoryPanelExample.DIGITS,
                                               ADVANCE);
        return new InventoryStyle(new UiTheme(font));
    }

    /**
     * Private constructor.
     */
    private DigitsStyle()
    {
        throw new UnsupportedOperationException();
    }
}
