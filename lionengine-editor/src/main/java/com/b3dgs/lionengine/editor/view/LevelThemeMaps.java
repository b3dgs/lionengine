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
package com.b3dgs.lionengine.editor.view;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The tile maps of a {@link LevelThemePreview} (REQ-RASTER-007, ADR-0441): one {@link TileMap} per tile layer of the
 * level chosen, created by {@link LevelMaps#create(Level, SheetGroup, Resources)} in a {@link SheetGroup} of their own
 * over the image cache of the view, drawn with the line palette of the theme or of its fade as a game draws them
 * ({@link TileMap#setRaster(IndexMap, LinePalette)}, ADR-0249): the index map of each tileset image is baked from the
 * source colors of the palette.
 *
 * <p>
 * Closed with the view, or when the maps of another level replace them: the maps closed, then the index maps and the
 * group released.
 * </p>
 */
final class LevelThemeMaps
{
    /** Render layer of the first map, above the layers of the backgrounds. */
    static final int LAYER = 100;

    /**
     * Creates the maps of a level in a group of their own.
     *
     * @param level The level.
     * @param cache The image cache of the view.
     * @param resources The resources of the level file, which serve its tileset files.
     * @return The maps, drawn without raster until {@link #bind(ImageCache, LinePalette)}.
     * @throws IllegalArgumentException If {@link LevelMaps} refuses the level.
     * @throws com.b3dgs.lionengine.DefinitionException If a tileset file is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a tileset file or its image is missing or cannot be
     *             read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image of a tileset cannot be decoded.
     */
    static LevelThemeMaps load(Level level, ImageCache cache, Resources resources)
    {
        final SheetGroup group = new SheetGroup(cache);
        LevelMaps maps = null;
        try
        {
            maps = LevelMaps.create(level, group, resources);
        }
        finally
        {
            if (maps == null)
            {
                group.release();
            }
        }
        final List<TileMap> all = maps.getLayers().getMaps();
        for (int i = 0; i < all.size(); i++)
        {
            all.get(i).setLayer(LAYER + i);
        }
        return new LevelThemeMaps(group, maps);
    }

    /** The group of the tilesets. */
    private final SheetGroup group;
    /** The maps, one per tile layer, from the bottom. */
    private final LevelMaps maps;
    /** The index maps of the tileset images, one per map, empty without raster. */
    private final List<IndexMap> indexMaps = new ArrayList<>();

    /**
     * Creates the maps of a level.
     *
     * @param group The group of the tilesets.
     * @param maps The maps created from the level in the group.
     */
    private LevelThemeMaps(SheetGroup group, LevelMaps maps)
    {
        super();

        this.group = group;
        this.maps = maps;
    }

    /**
     * Draws the maps with a line palette, or without raster: the index maps of the tileset images are baked from its
     * source colors, and those of the palette drawn before released.
     *
     * @param cache The image cache of the view.
     * @param palette The line palette of the theme or of its fade, {@code null} for none.
     * @throws IllegalStateException If the palette is closed.
     */
    void bind(ImageCache cache, LinePalette palette)
    {
        final List<IndexMap> before = new ArrayList<>(indexMaps);
        indexMaps.clear();
        final List<TileMap> all = maps.getLayers().getMaps();
        for (int i = 0; i < all.size(); i++)
        {
            final TileMap map = all.get(i);
            if (palette == null)
            {
                map.setRaster(null, null);
            }
            else
            {
                final IndexMap index = cache.bakeIndexMap(map.getTileset().getSheet().getImage(), palette.getPalette());
                indexMaps.add(index);
                map.setRaster(index, palette);
            }
        }
        for (int i = 0; i < before.size(); i++)
        {
            before.get(i).release();
        }
    }

    /**
     * Returns the width of the widest map.
     *
     * @return The width, in pixels.
     */
    int getWidth()
    {
        int width = 0;
        final List<TileMap> all = maps.getLayers().getMaps();
        for (int i = 0; i < all.size(); i++)
        {
            width = Math.max(width, all.get(i).getWidth() * all.get(i).getTileWidth());
        }
        return width;
    }

    /**
     * Returns the height of the highest map.
     *
     * @return The height, in pixels.
     */
    int getHeight()
    {
        int height = 0;
        final List<TileMap> all = maps.getLayers().getMaps();
        for (int i = 0; i < all.size(); i++)
        {
            height = Math.max(height, all.get(i).getHeight() * all.get(i).getTileHeight());
        }
        return height;
    }

    /**
     * Advances the animations of the tiles of every map.
     *
     * @param stepSeconds The step, in seconds of game time.
     */
    void update(double stepSeconds)
    {
        final List<TileMap> all = maps.getLayers().getMaps();
        for (int i = 0; i < all.size(); i++)
        {
            all.get(i).update(stepSeconds);
        }
    }

    /**
     * Draws every map for the rectangle of a frame, the top of which is a level line.
     *
     * @param buffer The buffer of the frame.
     * @param left The left edge of the frame in the level, in pixels.
     * @param line The level line shown by the line {@code 0} of the frame, Y down.
     * @param width The width of the frame, in pixels.
     * @param height The height of the frame, in pixels.
     */
    void render(CommandBuffer buffer, int left, int line, int width, int height)
    {
        final List<TileMap> all = maps.getLayers().getMaps();
        for (int i = 0; i < all.size(); i++)
        {
            final TileMap map = all.get(i);
            map.render(buffer, left, map.getHeight() * map.getTileHeight() - line - height, width, height);
        }
    }

    /**
     * Closes the maps, releases the index maps, then the group.
     */
    void close()
    {
        maps.getLayers().close();
        for (int i = 0; i < indexMaps.size(); i++)
        {
            indexMaps.get(i).release();
        }
        indexMaps.clear();
        group.release();
    }
}
