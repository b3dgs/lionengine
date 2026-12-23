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
package com.b3dgs.lionengine.inventory.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.ui.UiTheme;

/**
 * Tests of {@link InventoryStyle}: its theme, its default colors and its variants (REQ-INV-012, ADR-0171 decision 7,
 * ADR-0477).
 */
final class InventoryStyleTest
{
    /**
     * Creates the font of the reference panel.
     *
     * @param sheets The sheets of the font.
     * @return The font.
     */
    private static BitmapFont font(SheetGroup sheets)
    {
        return new BitmapFont(sheets.add(ReferencePanel.FONT,
                                         ReferencePanel.FONT_IMAGE,
                                         new SheetGrid(ReferencePanel.GLYPH, ReferencePanel.GLYPH)),
                              ReferencePanel.DIGITS,
                              ReferencePanel.ADVANCE);
    }

    /**
     * A new style has the default highlight colors; each {@code with} method returns another style with its color and
     * the rest as it was; a {@code null} theme is refused.
     */
    @Test
    void testValues()
    {
        final SheetGroup sheets = new SheetGroup(new ImageCache(new Resources(ReferencePanel.images()),
                                                                new RecordingBackend()));
        final UiTheme theme = new UiTheme(font(sheets));
        final InventoryStyle style = new InventoryStyle(theme);

        assertSame(theme, style.getTheme());
        assertEquals(0x6000FF00, style.getAcceptColor());
        assertEquals(0x60FF0000, style.getRefuseColor());

        final InventoryStyle accept = style.withAcceptColor(0xFF00FF00);
        final InventoryStyle both = accept.withRefuseColor(0xFFFF0000);

        assertSame(theme, both.getTheme());
        assertEquals(0xFF00FF00, both.getAcceptColor());
        assertEquals(0xFFFF0000, both.getRefuseColor());
        assertEquals(0x60FF0000, accept.getRefuseColor());
        assertEquals(0x6000FF00, style.getAcceptColor());
        assertThrows(IllegalArgumentException.class, () -> new InventoryStyle(null));
        sheets.release();
    }
}
