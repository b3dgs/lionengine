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
public final class DebugFixture implements AutoCloseable
{
    /** Characters of the font. */
    public static final String CHARACTERS = " ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789./-:";
    /** Size of a glyph, in pixels: the line height. */
    public static final int GLYPH = 8;
    /** Advance of a character, in pixels. */
    public static final int ADVANCE = 6;
    /** Id of the tileset sheet: eight tiles of 16 by 16 pixels. */
    public static final ResourceKey TILES = new ResourceKey("sheets/tiles");
    /** Size of a tile, in pixels. */
    public static final int TILE = 16;
    /** Tiles of the tileset. */
    public static final int TILE_COUNT = 8;
    /** Key of the tileset image. */
    private static final ResourceKey TILES_IMAGE = new ResourceKey("tiles/debug.png");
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
    public DebugFixture()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final int width = GLYPH * CHARACTERS.length();
        final int[] pixels = new int[width * GLYPH];
        Arrays.fill(pixels, 0xFFFFFFFF);
        provider.put(FONT_IMAGE, PngWriter.rgba(width, GLYPH, pixels).write());
        provider.put(TILES_IMAGE, PngWriter.rgba(TILE * TILE_COUNT, TILE, new int[TILE * TILE_COUNT * TILE]).write());
        sheets = new SheetGroup(new ImageCache(new Resources(provider), backend));
        font = new BitmapFont(sheets.add(FONT, FONT_IMAGE, new SheetGrid(GLYPH, GLYPH)), CHARACTERS, ADVANCE);
        sheets.add(TILES, TILES_IMAGE, new SheetGrid(TILE, TILE));
    }

    /**
     * Returns the sheets: the font and the tileset {@link #TILES}.
     *
     * @return The sheets.
     */
    public SheetGroup getSheets()
    {
        return sheets;
    }

    /**
     * Returns the recording backend.
     *
     * @return The backend.
     */
    public RecordingBackend getBackend()
    {
        return backend;
    }

    /**
     * Returns the font.
     *
     * @return The font.
     */
    public BitmapFont getFont()
    {
        return font;
    }

    /**
     * Returns the shapes.
     *
     * @return The shapes over the backend.
     */
    public Shapes getShapes()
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
