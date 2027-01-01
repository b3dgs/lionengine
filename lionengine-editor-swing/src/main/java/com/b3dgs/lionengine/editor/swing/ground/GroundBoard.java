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
package com.b3dgs.lionengine.editor.swing.ground;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.swing.GameToolContext;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The ground of the level of a tab, shared by the tools that change it: the first layer of tiles, and what the maps of
 * its tileset teach, learnt away from the window the first time.
 */
final class GroundBoard
{
    /** Color over the cells changed. */
    private static final int GONE = 0x90202838;

    /** The tab. */
    private final GameToolContext context;
    /** The grounds of each tileset. */
    private final GroundLibrary library;
    /** Called once the grounds are learnt. */
    private final Runnable learnt;
    /** Told why the grounds cannot be learnt. */
    private final Consumer<String> failed;
    /** The index of the layer of the ground, -1 without one. */
    private int layer = -1;
    /** The key of its tileset, {@code null} without one. */
    private ResourceKey tileset;
    /** The grounds, {@code null} until they are learnt. */
    private GroundSet set;
    /** The map, {@code null} without the grounds. */
    private GroundMap map;
    /** What stands on the map, {@code null} until it is asked. */
    private GroundStand stand;
    /** The tileset being learnt, {@code null} for none. */
    private ResourceKey learning;

    /**
     * Create the board.
     * 
     * @param context The tab.
     * @param library The grounds of each tileset.
     * @param learnt Called once the grounds are learnt.
     * @param failed Told why the grounds cannot be learnt.
     */
    GroundBoard(GameToolContext context, GroundLibrary library, Runnable learnt, Consumer<String> failed)
    {
        super();
        this.context = context;
        this.library = library;
        this.learnt = learnt;
        this.failed = failed;
    }

    /**
     * Read the level again.
     */
    void update()
    {
        final TileLayer ground = findGround();
        tileset = ground == null ? null : ground.tileset();
        set = tileset == null ? null : library.get(tileset);
        map = set == null ? null : new GroundMap(ground, set.pairs().getTiles().getNone());
        stand = null;
        if (set == null && tileset != null && !tileset.equals(learning))
        {
            learning = tileset;
            final ResourceKey key = tileset;
            new GroundLearning(library,
                               GroundLibrary.getSources(context.getWorkspace()),
                               key,
                               failure -> show(key, failure)).execute();
        }
    }

    /**
     * Find the layer of the ground: the first one of tiles.
     * 
     * @return The layer, {@code null} if the level has none.
     */
    private TileLayer findGround()
    {
        layer = -1;
        TileLayer ground = null;
        final List<LevelLayer> layers = context.getLevel() == null ? List.of() : context.getLevel().layers();
        for (int i = layers.size() - 1; i >= 0; i--)
        {
            if (layers.get(i) instanceof final TileLayer tiles)
            {
                layer = i;
                ground = tiles;
            }
        }
        return ground;
    }

    /**
     * Get the grounds learnt.
     * 
     * @return The grounds, {@code null} until they are learnt.
     */
    GroundSet getSet()
    {
        return set;
    }

    /**
     * Get the map.
     * 
     * @return The map, {@code null} until the grounds are learnt.
     */
    GroundMap getMap()
    {
        return map;
    }

    /**
     * Get the key of the tileset.
     * 
     * @return The key, {@code null} for a level without tiles.
     */
    ResourceKey getTileset()
    {
        return tileset;
    }

    /**
     * Get what stands on the map, and its parts.
     * 
     * @return The stand, {@code null} until the grounds are learnt.
     */
    GroundStand getStand()
    {
        if (stand == null && map != null)
        {
            stand = new GroundStand(set, map);
        }
        return stand;
    }

    /**
     * Get what would change.
     * 
     * @param after The map wanted.
     * @return The change.
     */
    GroundChange getChange(GroundMap after)
    {
        return GroundChange.of(set.pairs(), map, after);
    }

    /**
     * Change the level, one step of the undo.
     * 
     * @param after The map wanted.
     * @return {@code true} if it changed.
     */
    boolean apply(GroundMap after)
    {
        final GroundChange change = getChange(after);
        return context.apply(edits -> change.apply(edits, layer));
    }

    /**
     * Draw the cells that a change gives.
     * 
     * @param pen The pen.
     * @param change The change.
     */
    void drawChange(LevelPen pen, GroundChange change)
    {
        for (final LevelEdits.Cell cell : change.cells())
        {
            drawCell(pen, cell.tx(), cell.ty(), cell.tile());
        }
    }

    /**
     * Draw cells where they are.
     * 
     * @param pen The pen.
     * @param cells The cells.
     */
    void drawCells(LevelPen pen, Collection<GroundThing.Cell> cells)
    {
        for (final GroundThing.Cell cell : cells)
        {
            drawCell(pen, cell.x(), cell.y(), cell.value() == set.pairs().getTiles().getNone() ? -1 : cell.value());
        }
    }

    /**
     * Draw a cell.
     * 
     * @param pen The pen.
     * @param x The column.
     * @param y The row.
     * @param tile The tile, negative for none.
     */
    private void drawCell(LevelPen pen, int x, int y, int tile)
    {
        pen.setColor(GONE);
        pen.fillRectangle(x, y, 1.0, 1.0);
        if (tile >= 0 && tile != set.pairs().getOutside())
        {
            pen.tile(tileset, tile, x, y);
        }
    }

    /**
     * Draw the border of cells: the sides that no other of them shares.
     * 
     * @param pen The pen, its color set.
     * @param cells The cells.
     */
    static void drawBorder(LevelPen pen, Collection<GroundThing.Cell> cells)
    {
        final Set<List<Integer>> places = cells.stream()
                                               .map(cell -> place(cell.x(), cell.y()))
                                               .collect(Collectors.toSet());
        for (final GroundThing.Cell cell : cells)
        {
            final int x = cell.x();
            final int y = cell.y();
            if (!places.contains(place(x - 1, y)))
            {
                pen.line(x, y, x, y + 1.0);
            }
            if (!places.contains(place(x + 1, y)))
            {
                pen.line(x + 1.0, y, x + 1.0, y + 1.0);
            }
            if (!places.contains(place(x, y - 1)))
            {
                pen.line(x, y, x + 1.0, y);
            }
            if (!places.contains(place(x, y + 1)))
            {
                pen.line(x, y + 1.0, x + 1.0, y + 1.0);
            }
        }
    }

    /**
     * Get the key of a place.
     * 
     * @param x The column.
     * @param y The row.
     * @return The key.
     */
    private static List<Integer> place(int x, int y)
    {
        return List.of(Integer.valueOf(x), Integer.valueOf(y));
    }

    /**
     * Show the grounds learnt.
     * 
     * @param key Their tileset.
     * @param failure What went wrong, {@code null} for nothing.
     */
    private void show(ResourceKey key, String failure)
    {
        learning = null;
        if (failure != null)
        {
            failed.accept(failure);
        }
        else if (key.equals(tileset))
        {
            learnt.run();
            context.repaint();
        }
    }
}
