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
package com.b3dgs.lionengine.edit.live;

import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.level.ValuesCheck;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The live reloader of a level file ({@value LevelReader#FORMAT}): the game follows each change of the level it
 * loaded, its cells set in the maps of the game and its objects built again (ADR-0335 decision 2, ADR-0385, decision
 * 26 of the level format, REQ-EDIT-004).
 *
 * <p>
 * The game creates it with the key of its level file, the level it read, the IDs of the objects it built from it in
 * the order of the level, the schema of its level properties, its world and its {@link LevelGame}, and registers it
 * for {@value LevelReader#FORMAT} on its {@link LiveEditor}. When the document of that file changed (a group, an undo
 * or a redo, delivered at the start of a turn), {@link #reload(EditDocument)} reads the new level from the root of the
 * document with the schema of the properties ({@link LevelReader#read(JsonValue, Schema, ValuesCheck)}, the values
 * not checked again: the check of the document did), then:
 * </p>
 * <ol>
 * <li>refuses a level whose size ({@code width}, {@code height} or {@code tileSize}), layers (their number, order,
 * names and kinds) or tileset of a tile layer differ from the level the game shows, or whose tile layer gains or loses
 * its marks (ADR-0436): its maps cannot follow it, the
 * game loads its scene again to show it; nothing changes and the editor reports the refusal;</li>
 * <li>sets in the map of its layer each cell that differs from what the maps hold
 * ({@link LevelGame#setCell(String, int, int, int, int)}), layer by layer from the bottom, row by row from the bottom;
 * the reloader keeps the cells it set, so that a cell a map refused (reported) is set again by the next change; then
 * the own marks of each cell that differ from what the maps hold ({@link LevelGame#setMarks(String, int, int, int)},
 * ADR-0436), in the same order;</li>
 * <li>when the objects of the level differ from those of the last build (their definitions, names, positions or
 * values, in the order of the level), builds them with {@link LevelGame#build(Level)}, then removes from the world the
 * objects of the last build still alive or pending and flushes the world: the objects of the level are built again and
 * no other object is touched; a refused build leaves the objects of the last build as they were;</li>
 * <li>gives the new level and the IDs of its objects to the game ({@link LevelGame#setLevel(Level, long[])}): its
 * shapes, entries, checkpoints, exits, properties and references are the game's to follow.</li>
 * </ol>
 *
 * <p>
 * A document of another file is left alone. Runtime thread only, with the world and the editor; a reload allocates (the
 * level read again, the IDs of a new build) at the rate of the changes.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelReloader implements LiveReloader
{
    /** Start of the message of a change the maps of the game cannot follow, followed by the key of the level. */
    static final String RELOAD_SCENE = "Level size, layers or tilesets changed, load the scene again: ";

    /** The key of the level file. */
    private final ResourceKey key;
    /** The schema of the level properties, {@code null} for none. */
    private final Schema properties;
    /** The world of the objects. */
    private final World world;
    /** The game. */
    private final LevelGame game;
    /** The tiles the maps hold, by layer, row after row from the bottom; {@code null} for an object layer. */
    private final int[][] tiles;
    /** The orientations the maps hold, as {@link #tiles}. */
    private final int[][] orientations;
    /** The own marks the maps hold, as {@link #tiles}; {@code null} for a layer without marks. */
    private final int[][] marks;
    /** The level shown: the last applied, whose objects were built. */
    private Level level;
    /** The IDs of the objects of the last build, in the order of the level. */
    private long[] objects;

    /**
     * Creates the reloader of a level the game loaded, its maps created and its objects built.
     *
     * @param key The key of the level file in the resources of the game (never {@code null}).
     * @param level The level the game read, whose cells its maps hold (never {@code null}).
     * @param objects The IDs of the objects the game built from the level, in its order (never {@code null}); copied.
     * @param properties The schema of the level properties the game reads its levels with, {@code null} for none.
     * @param world The world of the objects (never {@code null}).
     * @param game The game (never {@code null}).
     * @throws IllegalArgumentException If an argument but {@code properties} is {@code null}.
     */
    public LevelReloader(ResourceKey key, Level level, long[] objects, Schema properties, World world, LevelGame game)
    {
        if (key == null || level == null || objects == null)
        {
            throw new IllegalArgumentException("Key, level and objects must not be null");
        }
        if (world == null || game == null)
        {
            throw new IllegalArgumentException("World and game must not be null");
        }
        this.key = key;
        this.properties = properties;
        this.world = world;
        this.game = game;
        this.level = level;
        this.objects = objects.clone();
        final List<LevelLayer> layers = level.layers();
        tiles = new int[layers.size()][];
        orientations = new int[layers.size()][];
        marks = new int[layers.size()][];
        for (int i = 0; i < layers.size(); i++)
        {
            if (layers.get(i) instanceof final TileLayer layer)
            {
                tiles[i] = new int[layer.width() * layer.height()];
                orientations[i] = new int[tiles[i].length];
                copy(layer, tiles[i], orientations[i]);
                marks[i] = copyMarks(layer);
            }
        }
    }

    /**
     * Returns the level the game shows.
     *
     * @return The level given at the creation, then the last one applied.
     */
    public Level getLevel()
    {
        return level;
    }

    /**
     * Returns the objects of the level.
     *
     * @return The IDs of the objects of the last build, in the order of the level; a copy.
     */
    public long[] getObjects()
    {
        return objects.clone();
    }

    /**
     * Follows the change of the document of the level, as described in the class documentation; a document of another
     * file is left alone.
     *
     * @param document The document, just changed (never {@code null}).
     * @throws DefinitionException If the level reader refuses the new content.
     * @throws IllegalArgumentException If the size, the layers or a tileset of the level changed, nothing changed then;
     *             a map refused a cell; or the game could not build the objects, the objects of the last build kept.
     */
    @Override
    public void reload(EditDocument document)
    {
        if (key.equals(document.getKey()))
        {
            final Level next = LevelReader.read(document.getRoot(), properties, null);
            if (!isFollowed(next))
            {
                throw new IllegalArgumentException(RELOAD_SCENE + key.path());
            }
            setCells(next);
            if (!sameObjects(next))
            {
                rebuild(next);
            }
            level = next;
            game.setLevel(next, objects.clone());
        }
    }

    /**
     * Tells whether the maps of the game can follow a level: the same size and layers, each tile layer of the same
     * tileset.
     *
     * @param next The new level.
     * @return {@code true} if they can.
     */
    private boolean isFollowed(Level next)
    {
        final List<LevelLayer> before = level.layers();
        final List<LevelLayer> after = next.layers();
        boolean followed = next.width() == level.width()
                           && next.height() == level.height()
                           && Double.compare(next.tileSize(), level.tileSize()) == 0;
        followed = followed && before.size() == after.size();
        for (int i = 0; followed && i < after.size(); i++)
        {
            followed = isSameLayer(before.get(i), after.get(i));
        }
        return followed;
    }

    /**
     * Tells whether two layers have the same name, kind, tileset and presence of marks.
     *
     * @param before The layer shown.
     * @param after The new layer.
     * @return {@code true} if the same.
     */
    private static boolean isSameLayer(LevelLayer before, LevelLayer after)
    {
        final boolean same;
        if (before instanceof final TileLayer tilesBefore)
        {
            same = after instanceof final TileLayer tilesAfter
                   && tilesBefore.tileset().equals(tilesAfter.tileset())
                   && tilesBefore.hasMarks() == tilesAfter.hasMarks();
        }
        else
        {
            same = after instanceof ObjectLayer;
        }
        return same && before.name().equals(after.name());
    }

    /**
     * Sets the cells that differ from the maps, layer by layer.
     *
     * @param next The new level, followed.
     * @throws IllegalArgumentException If a map refused a cell; the cells set before it are kept.
     */
    private void setCells(Level next)
    {
        final List<LevelLayer> layers = next.layers();
        for (int i = 0; i < layers.size(); i++)
        {
            if (tiles[i] != null)
            {
                setCells((TileLayer) layers.get(i), tiles[i], orientations[i]);
                setMarks((TileLayer) layers.get(i), marks[i]);
            }
        }
    }

    /**
     * Sets the cells of a tile layer that differ from its map, row by row from the bottom.
     *
     * @param layer The new tile layer.
     * @param shownTiles The tiles its map holds, updated.
     * @param shownOrientations The orientations its map holds, updated.
     * @throws IllegalArgumentException If the map refused a cell; the cells set before it are kept.
     */
    private void setCells(TileLayer layer, int[] shownTiles, int[] shownOrientations)
    {
        final int width = layer.width();
        for (int ty = 0; ty < layer.height(); ty++)
        {
            for (int tx = 0; tx < width; tx++)
            {
                final int index = ty * width + tx;
                final int tile = layer.getTile(tx, ty);
                final int orientation = layer.getOrientation(tx, ty);
                if (tile != shownTiles[index] || orientation != shownOrientations[index])
                {
                    game.setCell(layer.name(), tx, ty, tile, orientation);
                    shownTiles[index] = tile;
                    shownOrientations[index] = orientation;
                }
            }
        }
    }

    /**
     * Sets the own marks of the cells of a tile layer that differ from its map, row by row from the bottom.
     *
     * @param layer The new tile layer, of marks as the map.
     * @param shown The marks its map holds, updated; {@code null} for a layer without marks.
     * @throws IllegalArgumentException If the marks of the map refused a cell; the marks set before it are kept.
     */
    private void setMarks(TileLayer layer, int[] shown)
    {
        if (shown != null)
        {
            for (int ty = 0; ty < layer.height(); ty++)
            {
                setMarksRow(layer, shown, ty);
            }
        }
    }

    /**
     * Sets the own marks of the cells of a row of a tile layer that differ from its map.
     *
     * @param layer The new tile layer, of marks as the map.
     * @param shown The marks its map holds, updated.
     * @param ty The row.
     * @throws IllegalArgumentException If the marks of the map refused a cell; the marks set before it are kept.
     */
    private void setMarksRow(TileLayer layer, int[] shown, int ty)
    {
        final int width = layer.width();
        for (int tx = 0; tx < width; tx++)
        {
            final int index = ty * width + tx;
            final int mask = layer.getMarks(tx, ty);
            if (mask != shown[index])
            {
                game.setMarks(layer.name(), tx, ty, mask);
                shown[index] = mask;
            }
        }
    }

    /**
     * Tells whether the objects of a level are those of the last build.
     *
     * @param next The new level, followed: its object layers are those of the level shown.
     * @return {@code true} if every object layer holds the same objects, in the same order.
     */
    private boolean sameObjects(Level next)
    {
        final List<LevelLayer> before = level.layers();
        final List<LevelLayer> after = next.layers();
        boolean same = true;
        for (int i = 0; same && i < after.size(); i++)
        {
            if (after.get(i) instanceof final ObjectLayer layer)
            {
                same = layer.objects().equals(((ObjectLayer) before.get(i)).objects());
            }
        }
        return same;
    }

    /**
     * Builds the objects of a level, then removes those of the last build still alive or pending.
     *
     * @param next The new level.
     * @throws IllegalArgumentException If the game could not build them, or returned no IDs; the objects of the last
     *             build are kept.
     */
    private void rebuild(Level next)
    {
        final long[] built = game.build(next);
        if (built == null)
        {
            throw new IllegalArgumentException("No objects returned by the builder of the game: " + key.path());
        }
        for (final long id : objects)
        {
            if (world.isAlive(id) || world.isPending(id))
            {
                world.remove(id);
            }
        }
        world.flush();
        objects = built.clone();
    }

    /**
     * Copies the cells of a tile layer.
     *
     * @param layer The layer.
     * @param tiles The tiles, row after row from the bottom.
     * @param orientations The orientations, row after row from the bottom.
     */
    private static void copy(TileLayer layer, int[] tiles, int[] orientations)
    {
        final int width = layer.width();
        for (int ty = 0; ty < layer.height(); ty++)
        {
            for (int tx = 0; tx < width; tx++)
            {
                tiles[ty * width + tx] = layer.getTile(tx, ty);
                orientations[ty * width + tx] = layer.getOrientation(tx, ty);
            }
        }
    }

    /**
     * Copies the own marks of the cells of a tile layer.
     *
     * @param layer The layer.
     * @return The marks, row after row from the bottom; {@code null} for a layer without marks.
     */
    private static int[] copyMarks(TileLayer layer)
    {
        int[] copy = null;
        if (layer.hasMarks())
        {
            final int width = layer.width();
            copy = new int[width * layer.height()];
            for (int ty = 0; ty < layer.height(); ty++)
            {
                for (int tx = 0; tx < width; tx++)
                {
                    copy[ty * width + tx] = layer.getMarks(tx, ty);
                }
            }
        }
        return copy;
    }
}
