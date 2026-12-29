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
package com.b3dgs.lionengine.graphics.truetype;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test {@link TrueTypeLoader} and {@link TrueTypeSettings}: the font drawn at a size, its measures, its edges, the
 * characters chosen, the image shared and released, and the refusals (REQ-TEXT-005, REQ-TEXT-006).
 */
final class TrueTypeLoaderTest
{
    /** Key of the font file. */
    private static final ResourceKey FILE = new ResourceKey("fonts/test.ttf");
    /** Id of the font. */
    private static final ResourceKey ID = new ResourceKey("fonts/test-10");

    /** The provider of the files. */
    private final FakeResourceProvider provider = new FakeResourceProvider(true);
    /** The resources. */
    private final Resources resources = new Resources(provider);
    /** The cache. */
    private final ImageCache cache = new ImageCache(resources, new RecordingBackend());
    /** The loader. */
    private final TrueTypeLoader loader = new TrueTypeLoader(resources);
    /** The group. */
    private SheetGroup group;

    /**
     * Creates the group and the font file.
     */
    @BeforeEach
    void beforeTest()
    {
        group = new SheetGroup(cache);
        provider.put(FILE, new FontWriter().toBytes());
    }

    /**
     * Releases the group: nothing stays in the cache.
     */
    @AfterEach
    void afterTest()
    {
        group.release();
        assertEquals(0, cache.size());
    }

    /**
     * Returns the alpha of the pixels of the glyph of an entry.
     *
     * @param commands The commands.
     * @param entry The entry.
     * @param font The font.
     * @return The alphas, row by row.
     */
    private static int[] readAlphas(CommandBuffer commands, int entry, BitmapFont font)
    {
        final RenderCommand command = new RenderCommand();
        commands.readEntry(entry, command);
        final Image image = font.getSheet().getImage();
        final int width = command.getSourceWidth();
        final int[] alphas = new int[width * command.getSourceHeight()];
        for (int i = 0; i < alphas.length; i++)
        {
            alphas[i] = image.getPixel(command.getSourceX() + i % width, command.getSourceY() + i / width) >>> 24;
        }
        return alphas;
    }

    /**
     * Draws a text and returns its commands.
     *
     * @param font The font.
     * @param text The text.
     * @return The commands.
     */
    private static CommandBuffer draw(BitmapFont font, String text)
    {
        final CommandBuffer commands = new CommandBuffer(100, 100, 4);
        font.draw(commands, text, 0.0, 0.0, new TextStyle());
        return commands;
    }

    /**
     * At 10 pixels per em, a tenth of a pixel per unit: the square of 4 pixels, one pixel from the pen, on the base
     * line 8 pixels under the top of the line.
     */
    @Test
    void testLoad()
    {
        final BitmapFont font = loader.load(group, ID, FILE, new TrueTypeSettings(10, "AABC!\n"));

        assertSame(group.get(ID), font.getSheet());
        assertEquals(11, font.getLineHeight());
        assertEquals(3, font.getAdvance(' '));
        assertEquals(6, font.getAdvance('A'));
        assertEquals(6 + 3 + 8 + 4, font.getWidth("A BC", 1));
        assertTrue(font.has('B'));
        assertTrue(font.has(' '));
        assertFalse(font.has('!'));
        assertFalse(font.has('b'));

        final CommandBuffer commands = draw(font, "A");
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(1.0F, command.getX());
        assertEquals(4.0F, command.getY());
        assertEquals(4, command.getSourceWidth());
        assertEquals(4, command.getSourceHeight());
        for (final int alpha : readAlphas(commands, 0, font))
        {
            assertEquals(255, alpha);
        }
        assertEquals(0x00FFFFFF, font.getSheet().getImage().getPixel(31, 0));
    }

    /**
     * At 5 pixels per em the square covers half of its first and last columns: half transparent with smooth edges,
     * drawn with hard edges.
     */
    @Test
    void testEdges()
    {
        final BitmapFont smooth = loader.load(group, ID, FILE, new TrueTypeSettings(5, "A"));
        final BitmapFont hard = loader.load(group,
                                            new ResourceKey("fonts/test-hard"),
                                            FILE,
                                            new TrueTypeSettings(5, "A", false));

        assertArrayEquals(new int[]
        {
            128, 255, 128, 128, 255, 128
        }, readAlphas(draw(smooth, "A"), 0, smooth));
        assertArrayEquals(new int[]
        {
            255, 255, 255, 255, 255, 255
        }, readAlphas(draw(hard, "A"), 0, hard));
    }

    /**
     * The kerning is rounded to whole pixels.
     */
    @Test
    void testKerning()
    {
        final FontBytes table = new FontBytes().shorts(0, 1)
                                               .shorts(0, 26, 1, 2, 0, 0, 0)
                                               .shorts(FontWriter.GLYPH_A, FontWriter.GLYPH_B, -4)
                                               .shorts(FontWriter.GLYPH_A, FontWriter.GLYPH_C, -16);
        provider.put(FILE, new FontWriter().table("kern", table).toBytes());

        final BitmapFont font = loader.load(group, ID, FILE, new TrueTypeSettings(10, "ABC"));

        assertEquals(6 + 8, font.getWidth("AB", 1));
        assertEquals(6 + 4 - 2, font.getWidth("AC", 1));
        assertEquals(4 + 6, font.getWidth("CA", 1));
    }

    /**
     * Two groups with the same font share its image.
     */
    @Test
    void testShared()
    {
        final SheetGroup other = new SheetGroup(cache);
        final TrueTypeSettings settings = new TrueTypeSettings(10, "ABC");

        final BitmapFont first = loader.load(group, ID, FILE, settings);
        final BitmapFont second = loader.load(other, ID, FILE, settings);

        assertEquals(1, cache.size());
        assertEquals(first.getSheet().getImage().getTexture(), second.getSheet().getImage().getTexture());
        other.release();
        assertFalse(first.getSheet().getImage().isReleased());
    }

    /**
     * Glyphs that need a larger image get one, without one over another.
     */
    @Test
    void testLargerImage()
    {
        final BitmapFont font = loader.load(group, ID, FILE, new TrueTypeSettings(100, "ABC"));

        final CommandBuffer commands = draw(font, "ABC");
        assertEquals(128, font.getSheet().getImage().getWidth());
        double area = 0.0;
        for (int i = 0; i < commands.size(); i++)
        {
            for (final int alpha : readAlphas(commands, i, font))
            {
                area += alpha / 255.0;
            }
        }
        assertEquals(1600.0 + 2000.0 + 1333.0, area, 3.0);
    }

    /**
     * A failed load adds nothing.
     */
    @Test
    void testRefusals()
    {
        final TrueTypeSettings settings = new TrueTypeSettings(10, "A");
        final ResourceKey missing = new ResourceKey("fonts/missing.ttf");
        assertThrows(ResourceException.class, () -> loader.load(group, ID, missing, settings));

        final FontBytes map = new FontBytes().shorts(0, 1, 3, 10)
                                             .ints(12)
                                             .shorts(12, 0)
                                             .ints(28, 0, 1)
                                             .ints('A', 'A', FontWriter.GLYPH_A);
        provider.put(FILE, new FontWriter().table("cmap", map).toBytes());
        final DefinitionException space = assertThrows(DefinitionException.class,
                                                       () -> loader.load(group, ID, FILE, settings));
        assertTrue(space.getMessage().contains("No space character"));

        final FontBytes large = new FontBytes().shorts(0, 1, 3, 10)
                                               .ints(12)
                                               .shorts(12, 0)
                                               .ints(52, 0, 1)
                                               .ints(' ', ' ', 1);
        for (int i = 0; i < 200; i++)
        {
            large.ints('A' + i, 'A' + i, FontWriter.GLYPH_A);
        }
        final byte[] bytes = large.toBytes();
        bytes[27] = (byte) 201;
        provider.put(FILE, new FontWriter().table("cmap", new FontBytes().add(bytes)).toBytes());
        final TrueTypeSettings all = new TrueTypeSettings(512, TrueTypeSettings.range('A', (char) ('A' + 199)));
        final DefinitionException page = assertThrows(DefinitionException.class,
                                                      () -> loader.load(group, ID, FILE, all));
        assertTrue(page.getMessage().contains("do not fit"), page.getMessage());
        assertEquals(0, group.size());

        provider.put(FILE, new byte[TrueTypeLoader.MAX_FILE_SIZE + 1]);
        final DefinitionException size = assertThrows(DefinitionException.class,
                                                      () -> loader.load(group, ID, FILE, settings));
        assertTrue(size.getMessage().contains("File larger than"));
    }

    /**
     * The settings check their values; their sets of characters hold what they say.
     */
    @Test
    void testSettings()
    {
        assertThrows(IllegalArgumentException.class, () -> new TrueTypeSettings(0, "A"));
        assertThrows(IllegalArgumentException.class, () -> new TrueTypeSettings(TrueTypeSettings.MAX_SIZE + 1, "A"));
        assertThrows(IllegalArgumentException.class, () -> new TrueTypeSettings(1, null));
        final String surrogates = new String(Character.toChars(0x1F600));
        assertThrows(IllegalArgumentException.class, () -> new TrueTypeSettings(1, surrogates));
        assertThrows(IllegalArgumentException.class, () -> TrueTypeSettings.range('b', 'a'));
        assertTrue(new TrueTypeSettings(1, "").smooth());
        assertEquals(95, TrueTypeSettings.ASCII.length());
        assertTrue(TrueTypeSettings.LATIN.indexOf(0x0153) > 0);
        assertTrue(TrueTypeSettings.LATIN.indexOf(0x20AC) > 0);
    }
}
