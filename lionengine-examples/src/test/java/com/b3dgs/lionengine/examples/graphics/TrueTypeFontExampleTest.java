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
package com.b3dgs.lionengine.examples.graphics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeLoader;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeSettings;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link TrueTypeFontExample} on the packaged font file (REQ-DOC-001, REQ-TEXT-005).
 */
final class TrueTypeFontExampleTest
{
    /** The resources: the files packaged with the example. */
    private final Resources resources = new Resources(new ClassPathProvider(TrueTypeFontExample.class.getClassLoader(),
                                                                            TrueTypeFontExample.ROOT));
    /** The image cache. */
    private final ImageCache images = new ImageCache(resources, new RecordingBackend());

    /**
     * The title then the paragraph, wrapped: one command per character but the spaces.
     */
    @Test
    void testRun()
    {
        final CommandBuffer commands = new CommandBuffer(TrueTypeFontExample.WIDTH, TrueTypeFontExample.HEIGHT, 4);

        final int lines = TrueTypeFontExample.run(resources, images, commands);

        final int drawn = (TrueTypeFontExample.TITLE + TrueTypeFontExample.TEXT).replace(" ", "").length();
        assertEquals(drawn, commands.size());
        assertEquals(2, lines);
        assertEquals(0, images.size());
    }

    /**
     * The font has every Latin character and its kerning: the pair {@code AV} is closer than its letters.
     */
    @Test
    void testFont()
    {
        final SheetGroup sheets = new SheetGroup(images);
        final BitmapFont font = new TrueTypeLoader(resources).load(sheets,
                                                                   TrueTypeFontExample.TITLE_ID,
                                                                   TrueTypeFontExample.FONT,
                                                                   new TrueTypeSettings(32, TrueTypeSettings.LATIN));

        for (int i = 0; i < TrueTypeSettings.LATIN.length(); i++)
        {
            assertTrue(font.has(TrueTypeSettings.LATIN.charAt(i)));
        }
        assertTrue(font.getWidth("AV", 1) < font.getAdvance('A') + font.getAdvance('V'));
        sheets.release();
    }

    /**
     * The pixels and the measures are the same on every system: the page of {@code web/verification} compares the same
     * values in a browser.
     */
    @Test
    void testSamePixels()
    {
        final SheetGroup sheets = new SheetGroup(images);
        final BitmapFont font = new TrueTypeLoader(resources).load(sheets,
                                                                   TrueTypeFontExample.TITLE_ID,
                                                                   TrueTypeFontExample.FONT,
                                                                   new TrueTypeSettings(22, TrueTypeSettings.LATIN));

        final Image image = font.getSheet().getImage();
        final int[] pixels = new int[image.getWidth() * image.getHeight()];
        for (int i = 0; i < pixels.length; i++)
        {
            pixels[i] = image.getPixel(i % image.getWidth(), i / image.getWidth());
        }
        assertEquals(-572_162_047, Arrays.hashCode(pixels));
        assertEquals(117, font.getWidth("AVATAR To", 1));
        sheets.release();
    }
}
