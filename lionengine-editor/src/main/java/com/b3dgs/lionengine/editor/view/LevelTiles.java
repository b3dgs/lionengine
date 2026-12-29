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
import java.util.Objects;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The tile maps of a {@link LevelPreview} (level-format.md, "Level view", ADR-0387): one {@link TileMap} per tile
 * layer of the level, created by {@link LevelMaps#create(Level, SheetGroup, Resources)} in a {@link SheetGroup} of
 * their own over the image cache of the view, and drawn by the engine's culled rendering, through the views of the maps
 * when the grid of the level is not square (REQ-MAP-028).
 *
 * <p>
 * The maps follow a level of the same size, tile size, grid, and names and tilesets of the tile layers in the same
 * order, whatever its object layers: the cells that changed are set in their maps and the heights of the ground in
 * their views ({@link #follow(Level)}), which reload nothing. Any other level needs maps of its own ({@link
 * #fits(Level)}). Closed with the view, or when maps of another level replace them: the maps closed, then the group
 * released, the images of the tilesets staying cached while another group holds them.
 * </p>
 */
final class LevelTiles
{
    /**
     * Creates the maps of a level in a group of their own.
     *
     * @param level The level.
     * @param cache The image cache of the view.
     * @param resources The resources of the level file.
     * @return The maps.
     * @throws IllegalArgumentException If {@link LevelMaps} refuses the level.
     * @throws com.b3dgs.lionengine.DefinitionException If a tileset file is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a tileset file or its image is missing or cannot be
     *             read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the image of a tileset cannot be decoded.
     */
    static LevelTiles load(Level level, ImageCache cache, Resources resources)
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
        return new LevelTiles(level, group, maps);
    }

    /**
     * Lists the names and the tilesets of the tile layers of a level, which name and fill its maps.
     *
     * @param level The level.
     * @return The name then the tileset path of each of its tile layers, from the bottom.
     */
    private static List<String> layout(Level level)
    {
        final List<TileLayer> tiles = level.getTileLayers();
        final int count = tiles.size();
        final List<String> layout = new ArrayList<>(count * 2);
        for (int i = 0; i < count; i++)
        {
            final TileLayer layer = tiles.get(i);
            layout.add(layer.name());
            layout.add(layer.tileset().path());
        }
        return layout;
    }

    /**
     * Sets in a map the cells of a tile layer that differ from the previous one.
     *
     * @param map The map of the layer.
     * @param before The layer shown.
     * @param after The layer to show, of the same size.
     */
    private static void setCells(TileMap map, TileLayer before, TileLayer after)
    {
        final int width = after.width();
        final int height = after.height();
        for (int ty = 0; ty < height; ty++)
        {
            for (int tx = 0; tx < width; tx++)
            {
                final int tile = after.getTile(tx, ty);
                final int orientation = after.getOrientation(tx, ty);
                if (tile != before.getTile(tx, ty) || orientation != before.getOrientation(tx, ty))
                {
                    map.set(tx, ty, tile, orientation);
                }
            }
        }
    }

    /** The group of the tilesets. */
    private final SheetGroup group;
    /** The maps, one per tile layer, from the bottom. */
    private final LevelMaps maps;
    /** The names and the tilesets of the tile layers, from the bottom. */
    private final List<String> layout;
    /** The level the maps show. */
    private Level level;
    /** The maps by index of the layers of the level, {@code null} for an object layer. */
    private TileMap[] byLayer;

    /**
     * Creates the maps of a level.
     *
     * @param level The level.
     * @param group The group of the tilesets.
     * @param maps The maps created from the level in the group.
     */
    private LevelTiles(Level level, SheetGroup group, LevelMaps maps)
    {
        super();

        this.group = group;
        this.maps = maps;
        layout = layout(level);
        index(level);
    }

    /**
     * Tells whether the maps can show a level by setting their cells.
     *
     * @param next The level.
     * @return {@code true} if it has the size, the tile size, the grid, and the names and the tilesets of the tile
     *         layers of the level shown, in the same order.
     */
    boolean fits(Level next)
    {
        final boolean sized = next.width() == level.width() && next.height() == level.height();
        return sized
               && Double.compare(next.tileSize(), level.tileSize()) == 0
               && next.grid().equals(level.grid())
               && layout.equals(layout(next));
    }

    /**
     * Shows a level that {@link #fits(Level)}: each cell that changed set in its map, the ground raised as it says, the
     * maps given to the layers of the level by their new indexes.
     *
     * @param next The level, whose tiles its tilesets hold.
     */
    void follow(Level next)
    {
        final List<TileMap> all = maps.getLayers().getMaps();
        final List<TileLayer> before = level.getTileLayers();
        final List<TileLayer> after = next.getTileLayers();
        final int count = after.size();
        for (int k = 0; k < count; k++)
        {
            setCells(all.get(k), before.get(k), after.get(k));
        }
        if (!Objects.equals(level.heights(), next.heights()))
        {
            maps.setHeights(next.heights());
        }
        index(next);
    }

    /**
     * Returns the map of a layer of the level shown.
     *
     * @param layer The index of the layer.
     * @return The map of the tile layer, {@code null} for an object layer or an index outside the layers.
     */
    TileMap getMap(int layer)
    {
        TileMap map = null;
        if (layer >= 0 && layer < byLayer.length)
        {
            map = byLayer[layer];
        }
        return map;
    }

    /**
     * Advances the animations of the tiles of every map.
     *
     * @param stepSeconds The step, in seconds of game time.
     */
    void update(double stepSeconds)
    {
        final List<TileMap> all = maps.getLayers().getMaps();
        final int count = all.size();
        for (int i = 0; i < count; i++)
        {
            all.get(i).update(stepSeconds);
        }
    }

    /**
     * Draws the map of a tile layer for the rectangle of a frame.
     *
     * @param buffer The buffer of the frame, under the viewport of the frame.
     * @param layer The index of the tile layer.
     * @param frame The frame.
     */
    void render(CommandBuffer buffer, int layer, LevelFrame frame)
    {
        final int left = frame.getLeft();
        final int bottom = frame.getBottom();
        final int width = frame.getWidth();
        final int height = frame.getHeight();
        if (maps.getViews().isEmpty())
        {
            byLayer[layer].render(buffer, left, bottom, width, height);
        }
        else
        {
            final int map = maps.getLayers().getMaps().indexOf(byLayer[layer]);
            maps.getViews().get(map).render(buffer, left, bottom, width, height);
        }
    }

    /**
     * Closes the maps and releases the group.
     */
    void close()
    {
        maps.getLayers().close();
        group.release();
    }

    /**
     * Gives the maps to the layers of a level.
     *
     * @param next The level shown.
     */
    private void index(Level next)
    {
        final List<TileMap> all = maps.getLayers().getMaps();
        final List<LevelLayer> layers = next.layers();
        final TileMap[] indexed = new TileMap[layers.size()];
        int k = 0;
        for (int i = 0; i < indexed.length; i++)
        {
            if (layers.get(i) instanceof TileLayer)
            {
                indexed[i] = all.get(k);
                k++;
            }
        }
        byLayer = indexed;
        level = next;
    }
}
