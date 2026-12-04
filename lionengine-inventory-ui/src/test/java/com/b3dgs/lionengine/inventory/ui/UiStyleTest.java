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

/**
 * Tests of {@link UiStyle}: the default values of the page and the setters (REQ-INV-012, ADR-0171 decision 7).
 */
final class UiStyleTest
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
     * A new style has the default values of the page; each setter changes its value; a scale below 1, a negative
     * padding and a {@code null} font are refused.
     */
    @Test
    void testValues()
    {
        final SheetGroup sheets = new SheetGroup(new ImageCache(new Resources(ReferencePanel.images()),
                                                                new RecordingBackend()));
        final BitmapFont font = font(sheets);
        final UiStyle style = new UiStyle(font);

        assertSame(font, style.getFont());
        assertEquals(1, style.getScale());
        assertEquals(0x6000FF00, style.getAcceptColor());
        assertEquals(0x60FF0000, style.getRefuseColor());
        assertEquals(0xC0000000, style.getTooltipBackground());
        assertEquals(2, style.getTooltipPadding());

        style.setScale(3);
        style.setAcceptColor(0xFF00FF00);
        style.setRefuseColor(0xFFFF0000);
        style.setTooltipBackground(0x80202020);
        style.setTooltipPadding(0);

        assertEquals(3, style.getScale());
        assertEquals(0xFF00FF00, style.getAcceptColor());
        assertEquals(0xFFFF0000, style.getRefuseColor());
        assertEquals(0x80202020, style.getTooltipBackground());
        assertEquals(0, style.getTooltipPadding());
        assertThrows(IllegalArgumentException.class, () -> style.setScale(0));
        assertThrows(IllegalArgumentException.class, () -> style.setTooltipPadding(-1));
        assertEquals(3, style.getScale());
        assertEquals(0, style.getTooltipPadding());
        assertThrows(IllegalArgumentException.class, () -> new UiStyle(null));
        sheets.release();
    }
}
