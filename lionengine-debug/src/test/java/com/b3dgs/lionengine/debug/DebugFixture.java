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
package com.b3dgs.lionengine.debug;

import java.util.Arrays;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The recording backend, its shapes and a monospaced font of 8 by 8 glyphs advancing 6 pixels, built in memory for the
 * tests of the module; {@link #close()} releases the font and the shapes.
 */
final class DebugFixture implements AutoCloseable
{
    /** Characters of the font. */
    static final String CHARACTERS = " ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789./-:";
    /** Size of a glyph, in pixels: the line height. */
    static final int GLYPH = 8;
    /** Advance of a character, in pixels. */
    static final int ADVANCE = 6;
    /** Key of the font image. */
    private static final ResourceKey FONT_IMAGE = new ResourceKey("fonts/text.png");
    /** Id of the font sheet. */
    private static final ResourceKey FONT = new ResourceKey("sheets/text");

    /** The recording backend. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The sheets of the font. */
    private final SheetGroup sheets;
    /** The font. */
    private final BitmapFont font;
    /** The shapes. */
    private final Shapes shapes = new Shapes(backend);

    /**
     * Creates the backend, the font and the shapes.
     */
    DebugFixture()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final int width = GLYPH * CHARACTERS.length();
        final int[] pixels = new int[width * GLYPH];
        Arrays.fill(pixels, 0xFFFFFFFF);
        provider.put(FONT_IMAGE, PngWriter.rgba(width, GLYPH, pixels).write());
        sheets = new SheetGroup(new ImageCache(new Resources(provider), backend));
        font = new BitmapFont(sheets.add(FONT, FONT_IMAGE, new SheetGrid(GLYPH, GLYPH)), CHARACTERS, ADVANCE);
    }

    /**
     * Returns the recording backend.
     *
     * @return The backend.
     */
    RecordingBackend getBackend()
    {
        return backend;
    }

    /**
     * Returns the font.
     *
     * @return The font.
     */
    BitmapFont getFont()
    {
        return font;
    }

    /**
     * Returns the shapes.
     *
     * @return The shapes over the backend.
     */
    Shapes getShapes()
    {
        return shapes;
    }

    /**
     * Releases the font and the shapes.
     */
    @Override
    public void close()
    {
        shapes.close();
        sheets.release();
    }
}
