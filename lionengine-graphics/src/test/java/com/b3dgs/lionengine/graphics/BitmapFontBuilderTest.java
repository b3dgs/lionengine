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
package com.b3dgs.lionengine.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link BitmapFontBuilder}, {@link FontGlyph} and a sheet added on pixels of the caller (REQ-TEXT-004).
 */
final class BitmapFontBuilderTest
{
    /** Id of the sheet. */
    private static final ResourceKey ID = new ResourceKey("fonts/code");
    /** Discriminator of the image. */
    private static final String NAME = "drawn";

    /** The cache. */
    private final ImageCache cache = new ImageCache(new Resources(new FakeResourceProvider(true)), new RecordingBackend());
    /** The group. */
    private final SheetGroup group = new SheetGroup(cache);

    /**
     * Adds the sheet of the tests.
     *
     * @return The sheet.
     */
    private SpriteSheet addSheet()
    {
        return group.add(ID, NAME, new PixelBuffer(16, 8), new SheetGrid(16, 8));
    }

    /**
     * A font of many glyphs and pairs has the measures given.
     */
    @Test
    void testBuild()
    {
        final BitmapFontBuilder builder = new BitmapFontBuilder(9).glyph(' ', new FontGlyph(0, 0, 0, 0, 0, 0, 3));
        for (char character = 'a'; character < 'a' + 200; character++)
        {
            builder.glyph(character, new FontGlyph(1, 2, 3, 4, 0, -1, 5)).kerning('a', character, -1);
        }
        final BitmapFont font = builder.build(addSheet());

        assertEquals(9, font.getLineHeight());
        assertEquals(5 + 5 - 1 + 3, font.getWidth("ab ", 1));
        assertTrue(font.has('b'));
        assertFalse(font.has('B'));
        group.release();
    }

    /**
     * Invalid values, and a font without space.
     */
    @Test
    void testRefusals()
    {
        final SpriteSheet sheet = addSheet();
        final BitmapFontBuilder builder = new BitmapFontBuilder(9);
        assertThrows(IllegalArgumentException.class, () -> new BitmapFontBuilder(0));
        assertThrows(IllegalArgumentException.class, () -> new FontGlyph(0, 0, 1, 1, 0, 0, -1));
        assertThrows(IllegalArgumentException.class, () -> builder.glyph('a', null));
        builder.glyph('a', new FontGlyph(0, 0, 1, 1, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> builder.build(sheet));
        group.release();
    }

    /**
     * The pixels given are shared by two groups; a refused sheet leaves nothing in the cache.
     */
    @Test
    void testPixels()
    {
        final SpriteSheet sheet = addSheet();
        final SheetGroup other = new SheetGroup(cache);
        final PixelBuffer pixels = new PixelBuffer(16, 8);
        final SheetGrid grid = new SheetGrid(16, 8);
        final SheetGrid larger = new SheetGrid(17, 8);
        final ResourceKey id = new ResourceKey("fonts/other");

        assertEquals(sheet.getImage().getTexture(), other.add(ID, NAME, pixels, grid).getImage().getTexture());
        assertEquals(1, cache.size());
        assertThrows(IllegalStateException.class, () -> other.add(ID, NAME, pixels, grid));
        assertThrows(IllegalArgumentException.class, () -> other.add(id, "", pixels, grid));
        assertThrows(IllegalArgumentException.class, () -> other.add(id, NAME, pixels, larger));
        assertEquals(1, cache.size());
        other.release();
        group.release();
        assertEquals(0, cache.size());
    }
}
