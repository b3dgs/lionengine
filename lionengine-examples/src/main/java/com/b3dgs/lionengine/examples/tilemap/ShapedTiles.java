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
package com.b3dgs.lionengine.examples.tilemap;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ClassPathProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * The images of the tiles of {@link IsometricMapExample} and {@link HexagonalMapExample} (REQ-MAP-026). A tile image is
 * as wide as its cell; its bottom is the bottom of the cell, or lower with an image offset, and it may be taller.
 *
 * @since 11.0.0
 */
public final class ShapedTiles
{
    /** Folder of the class path the keys are relative to. */
    public static final String ROOT = "com/b3dgs/lionengine/examples/tilemap/shapes";
    /** The ground of the isometric map: a grass, then the 16 roads by the sides they go to, blocks of earth. */
    public static final ResourceKey GROUND = new ResourceKey("ground.png");
    /** The buildings of the isometric map: a house, then a tower that hides what is behind. */
    public static final ResourceKey BUILDINGS = new ResourceKey("buildings.png");
    /** The walker of the isometric map. */
    public static final ResourceKey WALKER = new ResourceKey("walker.png");
    /** The tiles of the hexagonal map: a grass, a forest, a water, the mark of a way, then a deep water. */
    public static final ResourceKey HEXAGONS = new ResourceKey("hexagons.png");
    /** Width of a diamond, in pixels. */
    public static final int DIAMOND_WIDTH = 32;
    /** Height of a diamond, in pixels: half its width, the usual isometric view. */
    public static final int DIAMOND_HEIGHT = 16;
    /** Height of the earth under a tile of the isometric ground, in pixels: the image offset is its opposite. */
    public static final int EARTH = 8;
    /** Height of the images of the isometric buildings, in pixels. */
    public static final int BUILDING_HEIGHT = 40;
    /** Width of the walker, in pixels. */
    public static final int WALKER_WIDTH = 8;
    /** Height of the walker, in pixels. */
    public static final int WALKER_HEIGHT = 14;
    /** Width of a hexagon, in pixels. */
    public static final int HEXAGON_WIDTH = 28;
    /** Height of a hexagon, in pixels. */
    public static final int HEXAGON_HEIGHT = 32;
    /** Length of the vertical sides of a hexagon, in pixels. */
    public static final int HEXAGON_SIDE = 16;

    /**
     * Creates a group over the images of the examples, read from the class path.
     *
     * @param textures The texture store of the render backend.
     * @return The group, released by the caller.
     */
    public static SheetGroup createGroup(TextureStore textures)
    {
        final Resources files = new Resources(new ClassPathProvider(ShapedTiles.class.getClassLoader(), ROOT));
        return new SheetGroup(new ImageCache(files, textures));
    }

    /**
     * Adds the sheet of one of the images to a group.
     *
     * @param group The group that takes the sheet.
     * @param key The key of the image, which is the one of its sheet.
     * @param width The width of its cells, in pixels.
     * @param height The height of its cells, in pixels.
     * @return The sheet.
     */
    static SpriteSheet add(SheetGroup group, ResourceKey key, int width, int height)
    {
        return group.add(key, key, new SheetGrid(width, height));
    }

    /**
     * Private constructor.
     */
    private ShapedTiles()
    {
        throw new UnsupportedOperationException();
    }
}
