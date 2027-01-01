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
package com.b3dgs.lionengine.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.editor.view.ViewPictures;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Tests {@link FormatData}, {@link FormatKind} and {@link FileIcon}, and the description of the formats of the engine.
 */
final class FormatDataTest
{
    /** A format of a game. */
    private static final String FORMAT = "game.boss-phases_v2";
    /** A sheet. */
    private static final ResourceKey SHEET = new ResourceKey("boss.json");

    /** What the editor shows the formats as. */
    private final FormatData formats = new EditorRegistry().getFormatData();

    /**
     * Test a format nobody described, and a file without a format.
     */
    @Test
    void testUnknown()
    {
        assertEquals(FormatKind.DATA, formats.getKind(FORMAT));
        assertEquals("Boss phases v2", formats.getLabel(FORMAT));
        assertNull(formats.getIcon(FORMAT));
        assertEquals("game.", formats.getLabel("game."));
        assertEquals(FormatKind.TECHNICAL, formats.getKind(null));
        assertEquals(FormatKind.TECHNICAL, formats.getKind("game.provenance"));
        assertEquals(FormatData.NO_FORMAT, formats.getLabel(null));
        assertNull(formats.getIcon(null));
    }

    /**
     * Test a format described and drawn by a game, then described again.
     */
    @Test
    void testDescribe()
    {
        final FileIconFinder finder = root -> FileIcon.of(SHEET);
        formats.describe(FORMAT, FormatKind.OBJECT, "Boss");
        formats.setIcon(FORMAT, finder);

        assertEquals(FormatKind.OBJECT, formats.getKind(FORMAT));
        assertEquals("Boss", formats.getLabel(FORMAT));
        assertSame(finder, formats.getIcon(FORMAT));

        formats.describe(FORMAT, FormatKind.LEVEL, "Arena");
        assertEquals(FormatKind.LEVEL, formats.getKind(FORMAT));
        assertEquals("Arena", formats.getLabel(FORMAT));
    }

    /**
     * Test the arguments refused.
     */
    @Test
    void testRefused()
    {
        final FileIconFinder finder = root -> null;
        assertThrows(IllegalArgumentException.class, () -> formats.describe(null, FormatKind.DATA, "Data"));
        assertThrows(IllegalArgumentException.class, () -> formats.describe(FORMAT, null, "Data"));
        assertThrows(IllegalArgumentException.class, () -> formats.describe(FORMAT, FormatKind.DATA, null));
        assertThrows(IllegalArgumentException.class, () -> formats.describe(FORMAT, FormatKind.DATA, " "));
        assertThrows(IllegalArgumentException.class, () -> formats.setIcon(null, finder));
        assertThrows(IllegalArgumentException.class, () -> formats.setIcon(FORMAT, null));
    }

    /**
     * Test the formats of the engine: each has a kind of its own and a name, no one is left with the data of the games.
     */
    @Test
    void testEngine()
    {
        final EditorRegistry registry = EditorLauncher.createRegistry(new ViewPictures());
        final FormatData engine = registry.getFormatData();

        for (final String format : registry.getFormats())
        {
            assertNotNull(engine.getLabel(format), format);
            assertNotSame(FormatKind.DATA, engine.getKind(format), format + " must have a kind");
        }
        assertEquals("Sprite sheet", engine.getLabel("lionengine.sheet"));
        assertEquals(FormatKind.TECHNICAL, engine.getKind("lionengine.provenance"));
    }

    /**
     * Test the kinds: each has a name.
     */
    @Test
    void testKinds()
    {
        for (final FormatKind kind : FormatKind.values())
        {
            assertFalse(kind.getLabel().isBlank(), kind.name());
        }
    }

    /**
     * Test the pictures of a sheet, of an animation and of a cell, and what they refuse.
     */
    @Test
    void testIcon()
    {
        assertEquals(new FileIcon(SHEET, null, FileIcon.CHOSEN), FileIcon.of(SHEET));
        assertEquals("walk", FileIcon.of(new ObjectSprite(SHEET, "walk")).animation());
        assertThrows(IllegalArgumentException.class, () -> new FileIcon(null, null, 0));
        assertThrows(IllegalArgumentException.class, () -> new FileIcon(SHEET, null, FileIcon.CHOSEN - 1));
    }
}
