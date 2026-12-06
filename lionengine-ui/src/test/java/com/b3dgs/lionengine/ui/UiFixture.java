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
package com.b3dgs.lionengine.ui;

import com.b3dgs.lionengine.graphics.BitmapFont;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * The recording backend, an image cache and a monospaced font of 8 by 8 glyphs advancing 6 pixels, built in memory for
 * the tests of the module; {@link #close()} releases the font.
 */
final class UiFixture implements AutoCloseable
{
    /** Characters of the font: the capital letters, the digits and the value markers. */
    static final String CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789<>";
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
    /** The image cache. */
    private final ImageCache cache;
    /** The sheets of the font. */
    private final SheetGroup sheets;
    /** The font. */
    private final BitmapFont font;

    /**
     * Creates the backend, the cache and the font.
     */
    UiFixture()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final int width = GLYPH * CHARACTERS.length();
        provider.put(FONT_IMAGE, PngWriter.rgba(width, GLYPH, new int[width * GLYPH]).write());
        cache = new ImageCache(new Resources(provider), backend);
        sheets = new SheetGroup(cache);
        font = new BitmapFont(sheets.add(FONT, FONT_IMAGE, new SheetGrid(GLYPH, GLYPH)), CHARACTERS, ADVANCE);
    }

    /**
     * Returns the recording backend.
     *
     * @return The backend of the cache.
     */
    RecordingBackend getBackend()
    {
        return backend;
    }

    /**
     * Returns the image cache.
     *
     * @return The cache holding the font image.
     */
    ImageCache getCache()
    {
        return cache;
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
     * Creates a screen with the default theme over the font.
     *
     * @return The screen, to close.
     */
    UiScreen createScreen()
    {
        return new UiScreen(new UiTheme(font), cache, backend);
    }

    /**
     * Releases the font.
     */
    @Override
    public void close()
    {
        sheets.release();
    }
}
