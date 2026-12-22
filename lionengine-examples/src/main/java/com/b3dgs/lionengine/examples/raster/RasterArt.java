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
package com.b3dgs.lionengine.examples.raster;

import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The images and the palettes of the raster effects example, and the resources that serve them from the files
 * packaged with the classes (REQ-DOC-001, REQ-RES-002, ADR-0140, ADR-0249).
 *
 * <p>
 * Five PNG files drawn by the script {@code lionengine-examples/src/assets/generate-raster.py}. A palette image holds
 * the source colors of its art on its first row, in any order, and one replacement row per next row
 * ({@link com.b3dgs.lionengine.graphics.RasterPaletteLoader}): an artist edits it as any image. A class-path provider
 * serves each file under its key, from the folder {@link #ROOT}.
 * </p>
 *
 * @since 11.0.0
 */
public final class RasterArt
{
    /** Folder of the class path the keys are relative to. */
    public static final String ROOT = "com/b3dgs/lionengine/examples";
    /** Tileset, 64 by 16 pixels: sky, rock, grass and sand, 16 by 16 pixels each, in 8 colors. */
    public static final ResourceKey TILES_IMAGE = new ResourceKey("raster/tiles.png");
    /** Palette of the tiles, 8 by 17: their source colors, 12 bands of sky, 4 bands of water. */
    public static final ResourceKey TILES_PALETTE = new ResourceKey("raster/tiles-palette.png");
    /** Hero, 16 by 24 pixels, facing right, in 6 colors. */
    public static final ResourceKey HERO_IMAGE = new ResourceKey("raster/hero.png");
    /** Palette of the hero, 6 by 2: his source colors, his colors under water. */
    public static final ResourceKey HERO_PALETTE = new ResourceKey("raster/hero-palette.png");
    /** Heads-up display, 320 by 16 pixels. */
    public static final ResourceKey HUD_IMAGE = new ResourceKey("raster/hud.png");

    /**
     * Creates the resources of a game that shows the example: the files of the class path.
     *
     * @return The resources.
     */
    public static Resources createResources()
    {
        return new Resources(new ClassPathProvider(RasterArt.class.getClassLoader(), ROOT));
    }

    /**
     * Adds the sheet of the tiles of the raster examples to a group, cut into its grid.
     *
     * @param sheets The group.
     * @param id The id of the sheet.
     */
    static void addTiles(SheetGroup sheets, ResourceKey id)
    {
        sheets.add(id, TILES_IMAGE, new SheetGrid(RasterTiles.TILE, RasterTiles.TILE));
    }

    /**
     * Private constructor.
     */
    private RasterArt()
    {
        throw new UnsupportedOperationException();
    }
}
