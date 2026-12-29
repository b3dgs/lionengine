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
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.TextStyle;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeLoader;
import com.b3dgs.lionengine.graphics.truetype.TrueTypeSettings;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Runs {@link ScriptTextExample} on the packaged fonts and pictures (REQ-DOC-001, REQ-TEXT-007, REQ-TEXT-008).
 */
final class ScriptTextExampleTest
{
    /** Pictures of the line of help. */
    private static final int PICTURES = 4;

    /** Hash of the places of the glyphs of a text in Arabic and one in Hindi, as in {@code web/verification}. */
    private static final int SHAPES = -100_257_113;

    /**
     * The glyphs and their places are the same on every system: the page of {@code web/verification} compares the same
     * value in a browser.
     */
    @Test
    void testSamePlaces()
    {
        final Resources resources = new Resources(new ClassPathProvider(ScriptTextExample.class.getClassLoader(),
                                                                        ScriptTextExample.ROOT));
        final SheetGroup sheets = new SheetGroup(new ImageCache(resources, new RecordingBackend()));
        final CommandBuffer commands = new CommandBuffer(256, 256, 16);
        final String[] files =
        {
            "fonts/noto-sans-arabic.ttf", "fonts/noto-sans-devanagari.ttf"
        };
        final String[] texts =
        {
            ScriptTextExample.ARABIC.lines().findFirst().orElseThrow(),
            ScriptTextExample.HINDI.lines().findFirst().orElseThrow()
        };
        for (int i = 0; i < files.length; i++)
        {
            final ResourceKey file = new ResourceKey(files[i]);
            final TrueTypeSettings settings = new TrueTypeSettings(22, texts[i]);
            final BitmapFont font = new TrueTypeLoader(resources).load(sheets, file, file, settings);
            font.draw(commands, texts[i], 0.0, 0.0, new TextStyle());
        }

        final RenderCommand command = new RenderCommand();
        final int[] places = new int[commands.size() * 4];
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            places[i * 4] = command.getSourceX();
            places[i * 4 + 1] = command.getSourceY();
            places[i * 4 + 2] = (int) command.getX();
            places[i * 4 + 3] = (int) command.getY();
        }
        assertEquals(SHAPES, Arrays.hashCode(places));
        sheets.release();
    }

    /**
     * Every glyph is in the frame, the first line of the Arabic menu ends at the right margin, the pictures are drawn
     * whole, and the images are released.
     */
    @Test
    void testRun()
    {
        final Resources resources = new Resources(new ClassPathProvider(ScriptTextExample.class.getClassLoader(),
                                                                        ScriptTextExample.ROOT));
        final ImageCache images = new ImageCache(resources, new RecordingBackend());
        final CommandBuffer commands = new CommandBuffer(ScriptTextExample.WIDTH, ScriptTextExample.HEIGHT, 16);

        ScriptTextExample.run(resources, images, commands);

        final RenderCommand command = new RenderCommand();
        double right = 0.0;
        int pictures = 0;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            final double end = command.getX() + command.getSourceWidth();
            assertTrue(command.getX() >= 0.0 && end <= ScriptTextExample.WIDTH);
            assertTrue(command.getY() >= 0.0);
            assertTrue(command.getY() + command.getSourceHeight() <= ScriptTextExample.HEIGHT);
            right = Math.max(right, end);
            final boolean square = command.getSourceWidth() == command.getSourceHeight();
            if (square && command.getSourceHeight() == ScriptTextExample.PICTURE && command.getY() > 140.0)
            {
                pictures++;
            }
        }
        assertEquals((double) ScriptTextExample.WIDTH - ScriptTextExample.MARGIN, right, 1.0);
        assertEquals(PICTURES, pictures);
        assertEquals(0, images.size());
    }
}
