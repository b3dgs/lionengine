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
package com.b3dgs.lionengine.editor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.edit.live.LevelEdits;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelMaps;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileAdjacency;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileFill;
import com.b3dgs.lionengine.tilemap.TileFillResult;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The brush of the level tab, headless (REQ-EDIT-015, ADR-0437): the pairs of tiles seen next to each other in the
 * tile layers of levels, learnt per tileset file ({@link TileAdjacency}), and the fill of the cells a brush painted
 * with a class of collision ({@link TileFill}), the other cells of the layer kept.
 *
 * <p>
 * The maps of a level are created headless over the resources given (its tileset files and their images, decoded by
 * the decoders of the engine and {@code ImageIO}), then closed; the brush keeps only the pairs learnt. A paint reads
 * the cells of the layer from the level given, never from a map of a view. Not thread-safe; {@link #close()} releases
 * the images it loaded.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelBrush implements AutoCloseable
{
    /** The class of a cell the brush leaves to the fill: any class. */
    public static final int ANY = TileFill.ANY;
    /** The class of a cell the brush did not paint: kept as it is. */
    public static final int KEEP = TileFill.KEEP;

    /** The resources of the tileset files. */
    private final Resources resources;
    /** The sheets of the tilesets, headless. */
    private final SheetGroup group;
    /** The pairs learnt, by tileset file. */
    private final Map<ResourceKey, TileAdjacency> learnt = new HashMap<>();

    /**
     * Creates a brush that has learnt nothing.
     *
     * @param resources The resources the tileset files of the levels and their images are read from (never
     *            {@code null}).
     * @throws IllegalArgumentException If {@code null}.
     * @since 11.0.0
     */
    public LevelBrush(Resources resources)
    {
        super();

        if (resources == null)
        {
            throw new IllegalArgumentException("Resources must not be null");
        }
        this.resources = resources;
        group = SheetReader.group(resources);
    }

    /**
     * Learns the pairs of tiles seen next to each other in every tile layer of a level, added to those of its tileset
     * file learnt before.
     *
     * @param level The level (never {@code null}).
     * @throws IllegalArgumentException If the level is {@code null}, or its maps cannot be created (see
     *             {@link LevelMaps#create(Level, SheetGroup, Resources)}).
     * @throws com.b3dgs.lionengine.DefinitionException If a tileset file is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a tileset file or its image cannot be read.
     * @since 11.0.0
     */
    public void learn(Level level)
    {
        final LevelMaps maps = create(level);
        try
        {
            final List<LevelLayer> layers = level.layers();
            for (int i = 0; i < layers.size(); i++)
            {
                if (layers.get(i) instanceof final TileLayer tiles)
                {
                    final TileMap map = maps.getMap(tiles.name());
                    getOrCreate(tiles.tileset(), map).learn(map);
                }
            }
        }
        finally
        {
            maps.close();
        }
    }

    /**
     * Forgets every pair learnt.
     *
     * @since 11.0.0
     */
    public void clear()
    {
        learnt.clear();
    }

    /**
     * Returns the pairs learnt for a tileset file.
     *
     * @param tileset The key of the tileset file.
     * @return The pairs, {@code null} if no layer of this tileset was learnt.
     * @since 11.0.0
     */
    public TileAdjacency getAdjacency(ResourceKey tileset)
    {
        return learnt.get(tileset);
    }

    /**
     * Fills the cells a brush painted on a tile layer of a level: the rectangle around the painted cells filled by
     * {@link TileFill} with the pairs learnt for its tileset, the cells of the rectangle not painted kept.
     *
     * @param level The level as edited, whose layer is painted (never {@code null}).
     * @param layer The index of the tile layer.
     * @param classes The class painted on each cell of the layer, rows from the bottom, each from the left: a class of
     *            the {@link TileClasses} of its tileset, {@link #ANY}, or {@link #KEEP} for a cell not painted;
     *            {@code width * height} classes.
     * @param seed The seed of the draws of the fill.
     * @return The cells the fill changed, as cells of {@link LevelEdits#setCells(int, List)}, and the result of the
     *         fill (the cells reported); no cell when nothing is painted.
     * @throws IllegalArgumentException If the level is {@code null}, the index is not that of a tile layer, the
     *             classes are {@code null}, of another number or one is out of range, or the maps of the level cannot
     *             be created.
     * @throws com.b3dgs.lionengine.DefinitionException If a tileset file is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a tileset file or its image cannot be read.
     * @since 11.0.0
     */
    public Painted paint(Level level, int layer, int[] classes, long seed)
    {
        final TileLayer tiles = getTiles(level, layer);
        if (classes == null || classes.length != tiles.width() * tiles.height())
        {
            throw new IllegalArgumentException("Classes of another number than the cells of the layer");
        }
        final Bounds bounds = getBounds(classes, tiles.width());
        Painted painted = new Painted(List.of(), null);
        if (bounds != null)
        {
            final LevelMaps maps = create(level);
            try
            {
                final TileMap map = maps.getMap(tiles.name());
                final TileAdjacency adjacency = getOrCreate(tiles.tileset(), map);
                final int width = bounds.right() - bounds.left() + 1;
                final int height = bounds.top() - bounds.bottom() + 1;
                final int[] cells = new int[width * height];
                for (int y = 0; y < height; y++)
                {
                    System.arraycopy(classes,
                                     (bounds.bottom() + y) * tiles.width() + bounds.left(),
                                     cells,
                                     y * width,
                                     width);
                }
                final TileFillResult result = new TileFill(adjacency).fill(map,
                                                                           bounds.left(),
                                                                           bounds.bottom(),
                                                                           width,
                                                                           height,
                                                                           cells,
                                                                           seed);
                painted = new Painted(getChanged(map, result), result);
            }
            finally
            {
                maps.close();
            }
        }
        return painted;
    }

    /**
     * Releases the images loaded by the brush.
     *
     * @since 11.0.0
     */
    @Override
    public void close()
    {
        group.release();
    }

    /**
     * Creates the maps of a level.
     *
     * @param level The level.
     * @return The maps, owned by the caller.
     */
    private LevelMaps create(Level level)
    {
        if (level == null)
        {
            throw new IllegalArgumentException("Level must not be null");
        }
        return LevelMaps.create(level, group, resources);
    }

    /**
     * Returns the pairs of a tileset file, created for the tileset of a map the first time.
     *
     * @param tileset The key of the tileset file.
     * @param map A map of the tileset.
     * @return The pairs.
     */
    private TileAdjacency getOrCreate(ResourceKey tileset, TileMap map)
    {
        return learnt.computeIfAbsent(tileset, key -> new TileAdjacency(new TileClasses(map.getTileset())));
    }

    /**
     * Returns a tile layer of a level.
     *
     * @param level The level.
     * @param layer The index of the layer.
     * @return The layer.
     * @throws IllegalArgumentException If the level is {@code null} or the index is not that of a tile layer.
     */
    private static TileLayer getTiles(Level level, int layer)
    {
        if (level == null || layer < 0 || layer >= level.layers().size()
            || !(level.layers().get(layer) instanceof TileLayer))
        {
            throw new IllegalArgumentException("Not a tile layer: " + layer);
        }
        return (TileLayer) level.layers().get(layer);
    }

    /**
     * Returns the rectangle around the cells painted.
     *
     * @param classes The classes of the cells of the layer.
     * @param width The width of the layer.
     * @return The rectangle, {@code null} if no cell is painted.
     */
    private static Bounds getBounds(int[] classes, int width)
    {
        Bounds bounds = null;
        for (int i = 0; i < classes.length; i++)
        {
            if (classes[i] != KEEP)
            {
                final int tx = i % width;
                final int ty = i / width;
                if (bounds == null)
                {
                    bounds = new Bounds(tx, ty, tx, ty);
                }
                bounds = new Bounds(Math.min(bounds.left(), tx),
                                    Math.min(bounds.bottom(), ty),
                                    Math.max(bounds.right(), tx),
                                    Math.max(bounds.top(), ty));
            }
        }
        return bounds;
    }

    /**
     * Returns the cells a fill changed, read from its map.
     *
     * @param map The map filled.
     * @param result The result of the fill.
     * @return The cells.
     */
    private static List<LevelEdits.Cell> getChanged(TileMap map, TileFillResult result)
    {
        final List<LevelEdits.Cell> cells = new ArrayList<>(result.getChanged());
        for (int i = 0; i < result.getChanged(); i++)
        {
            final int tx = result.getChangedX(i);
            final int ty = result.getChangedY(i);
            cells.add(new LevelEdits.Cell(tx, ty, map.get(tx, ty), map.getOrientation(tx, ty)));
        }
        return cells;
    }

    /**
     * The cells a brush changed and the result of its fill.
     *
     * @param cells The cells the fill changed, for {@link LevelEdits#setCells(int, List)}; empty when nothing changed.
     * @param result The result of the fill, with the cells reported; {@code null} when nothing is painted.
     * @since 11.0.0
     */
    public record Painted(List<LevelEdits.Cell> cells, TileFillResult result)
    {
        /**
         * Creates the cells of a brush.
         *
         * @param cells The cells (never {@code null}), copied.
         * @param result The result, {@code null} for none.
         * @since 11.0.0
         */
        public Painted
        {
            cells = List.copyOf(cells);
        }
    }

    /**
     * A rectangle of cells, its edges included.
     *
     * @param left The left column.
     * @param bottom The bottom row.
     * @param right The right column.
     * @param top The top row.
     */
    private record Bounds(int left, int bottom, int right, int top)
    {
        // Values only
    }
}
