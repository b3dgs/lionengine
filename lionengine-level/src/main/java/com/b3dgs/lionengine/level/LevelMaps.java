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
package com.b3dgs.lionengine.level;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The tile maps of a level (ADR-0381, decision 11 of the level format, REQ-EDIT-008): one {@link TileMap} per tile
 * layer of a {@link Level}, created over the tileset files of its layers in the {@link SheetGroup} of the caller.
 *
 * <p>
 * {@link #create(Level, SheetGroup, Resources)} reads the tileset file of each tile layer once, without its image, and
 * checks the whole level against them before any sheet enters the group: the cell sizes of the tilesets are one, each
 * tile is a tile of its tileset, a tile flipped on its diagonal has square tiles, the image of each tileset exists, the
 * extent of the level is finite. It then puts the sheet of each tileset once into the group, under the key of its file
 * ({@link TilesetLoader#load(SheetGroup, ResourceKey, TilesetDefinition)}): the layers of one tileset share its sheet,
 * and a sheet the group already holds under that key is used as is, so that several levels share it. Each map is
 * created over the sheet of its layer with the size of the level, given the properties of its tileset file
 * ({@link TilesetDefinition#apply(com.b3dgs.lionengine.tilemap.Tileset)}), placed at the origin with the tile size of
 * the level ({@link TileMap#setPlacement(double, double, double)}, {@code (0, 0)} the bottom-left corner of the level),
 * and filled with the cells and orientations of its layer; the {@link TileMarks} of each map hold the own marks of the
 * cells of its layer and see the marks of its tiles, which come from the tileset file ({@link #getMarks(String)},
 * REQ-MAP-023, ADR-0424). A failed creation adds no sheet to the group and creates no
 * map, but for an image that cannot be decoded or whose grid does not fit: the sheets of the tilesets loaded before it
 * stay in the group, where a new creation uses them, and are released with the group.
 * </p>
 *
 * <p>
 * The maps are in the order of the layers, from the bottom; each has the name of its layer. The caller owns them: it
 * draws them on the render layers it chooses ({@link TileMap#setLayer(int)}), gives its collision the maps that stop
 * its objects, and closes them, one by one or all with {@link #close()}. Created, used and closed on the runtime
 * thread, the owner of the image cache of the group, like the group (ADR-0028 decision 5).
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelMaps
{
    /** Error start: a tile refused by the tileset of its layer. */
    static final String ERROR_LAYER = "Tile layer ";
    /** Error start: a level whose extent in meters is not finite. */
    static final String ERROR_EXTENT = "Extent of the level not finite: ";
    /** Separator before the message of the cause of an error. */
    private static final String SEPARATOR = ": ";

    /**
     * Creates the tile maps of a level over the tileset files of its tile layers.
     *
     * @param level The level (never {@code null}).
     * @param group The sheet group of the caller, receiving the sheet of each tileset not in it yet (never
     *            {@code null}); each map acquires its own handle on it.
     * @param resources The resources of the tileset files and their images (never {@code null}).
     * @return The tile maps, one per tile layer, owned by the caller; none for a level without tile layer.
     * @throws IllegalArgumentException If an argument is {@code null}; or a tileset has another cell size than the
     *             tileset of a layer before it, a tile is outside its tileset, a tile is flipped on its diagonal while
     *             its tiles are not square, or {@code width * tileSize} or {@code height * tileSize} is not finite:
     *             the message names the layer, the row and the column; nothing is added to the group then.
     * @throws IllegalStateException If the group is released, or used on another thread than the owner of its image
     *             cache; or an image would exceed the limit of the cache.
     * @throws DefinitionException If a tileset file or its rules file is not valid, located in that file, the sheet of
     *             the group under its key differs from the file, or the grid does not fit in the image.
     * @throws ResourceException If a tileset file, its rules file or its image is missing or cannot be read.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded.
     * @since 11.0.0
     */
    public static LevelMaps create(Level level, SheetGroup group, Resources resources)
    {
        LevelChecks.checkNotNull(level, "Level");
        LevelChecks.checkNotNull(group, "Group");
        LevelChecks.checkNotNull(resources, "Resources");
        final List<TileLayer> layers = level.getTileLayers();
        final TilesetLoader loader = new TilesetLoader(resources);
        final LevelTilesets tilesets = new LevelTilesets(loader);
        final List<ResourceKey> keys = new ArrayList<>();
        final Set<ResourceKey> distinct = new HashSet<>();
        final int count = layers.size();
        for (int i = 0; i < count; i++)
        {
            final TileLayer layer = layers.get(i);
            checkLayer(layer, tilesets);
            if (distinct.add(layer.tileset()))
            {
                keys.add(layer.tileset());
            }
        }
        checkExtent(level);
        checkImages(keys, tilesets, group, resources);
        addSheets(keys, tilesets, group, loader);
        final List<TileMap> maps = new ArrayList<>(count);
        final List<String> names = new ArrayList<>(count);
        final List<TileMarks> marks = new ArrayList<>(count);
        for (int i = 0; i < count; i++)
        {
            final TileLayer layer = layers.get(i);
            final TileMap map = createMap(level, layer, group, tilesets.get(layer.tileset()));
            maps.add(map);
            names.add(layer.name());
            marks.add(createMarks(layer, map));
        }
        return new LevelMaps(names, maps, marks);
    }

    /**
     * Checks a tile layer against its tileset, read once.
     *
     * @param layer The layer.
     * @param tilesets The tilesets of the level.
     * @throws IllegalArgumentException If the tileset has another cell size than those read before, or a cell is
     *             refused by the tileset; the message names the layer, and the row of a cell.
     */
    private static void checkLayer(TileLayer layer, LevelTilesets tilesets)
    {
        final TilesetDefinition tileset;
        try
        {
            tileset = tilesets.get(layer.tileset());
        }
        catch (final IllegalArgumentException exception)
        {
            throw new IllegalArgumentException(ERROR_LAYER + layer.name() + SEPARATOR + exception.getMessage(),
                                               exception);
        }
        final int width = layer.width();
        final int height = layer.height();
        for (int ty = 0; ty < height; ty++)
        {
            try
            {
                checkRow(layer, ty, width, tileset);
            }
            catch (final IllegalArgumentException exception)
            {
                throw new IllegalArgumentException(ERROR_LAYER + layer.name() + " at ty " + ty + SEPARATOR
                                                   + exception.getMessage(),
                                                   exception);
            }
        }
    }

    /**
     * Checks the cells of a row of a tile layer against its tileset.
     *
     * @param layer The layer.
     * @param ty The row.
     * @param width The width of the layer.
     * @param tileset The tileset of the layer.
     * @throws IllegalArgumentException At the first cell refused by the tileset.
     */
    private static void checkRow(TileLayer layer, int ty, int width, TilesetDefinition tileset)
    {
        for (int tx = 0; tx < width; tx++)
        {
            LevelTilesets.checkCell(layer.getTile(tx, ty), layer.getOrientation(tx, ty), tx, layer.tileset(), tileset);
        }
    }

    /**
     * Checks that the extent of a level in meters is finite, as {@link TileMap#setPlacement(double, double, double)}
     * requires.
     *
     * @param level The level.
     * @throws IllegalArgumentException If its width or its height in meters is not finite.
     */
    static void checkExtent(Level level)
    {
        final double tileSize = level.tileSize();
        if (!Double.isFinite(level.width() * tileSize) || !Double.isFinite(level.height() * tileSize))
        {
            throw new IllegalArgumentException(ERROR_EXTENT + level.width() + " x " + level.height() + " tiles of "
                                               + tileSize + " m");
        }
    }

    /**
     * Checks that the image of each tileset not in the group yet exists.
     *
     * @param keys The keys of the tilesets of the level.
     * @param tilesets The tilesets, read.
     * @param group The group.
     * @param resources The resources of the images.
     * @throws ResourceException If an image is missing.
     */
    private static void checkImages(List<ResourceKey> keys,
                                    LevelTilesets tilesets,
                                    SheetGroup group,
                                    Resources resources)
    {
        final int count = keys.size();
        for (int i = 0; i < count; i++)
        {
            final ResourceKey key = keys.get(i);
            final ResourceKey image = tilesets.get(key).getImage();
            if (!group.has(key) && !resources.exists(image))
            {
                throw new ResourceException(image, ResourceException.Reason.MISSING, null);
            }
        }
    }

    /**
     * Puts the sheet of each tileset once into the group: those the group holds are checked first, so that a sheet
     * that differs from its file is refused before any sheet enters the group.
     *
     * @param keys The keys of the tilesets of the level.
     * @param tilesets The tilesets, read.
     * @param group The group.
     * @param loader The loader of the tileset files.
     */
    private static void addSheets(List<ResourceKey> keys,
                                  LevelTilesets tilesets,
                                  SheetGroup group,
                                  TilesetLoader loader)
    {
        final int count = keys.size();
        final List<ResourceKey> missing = new ArrayList<>();
        for (int i = 0; i < count; i++)
        {
            final ResourceKey key = keys.get(i);
            if (group.has(key))
            {
                loader.load(group, key, tilesets.get(key));
            }
            else
            {
                missing.add(key);
            }
        }
        for (int i = 0; i < missing.size(); i++)
        {
            loader.load(group, missing.get(i), tilesets.get(missing.get(i)));
        }
    }

    /**
     * Creates the map of a tile layer.
     *
     * @param level The level.
     * @param layer The layer.
     * @param group The group, holding the sheet of the tileset of the layer.
     * @param tileset The tileset of the layer.
     * @return The map, placed and filled.
     */
    static TileMap createMap(Level level, TileLayer layer, SheetGroup group, TilesetDefinition tileset)
    {
        final int width = layer.width();
        final int height = layer.height();
        final TileMap map = new TileMap(group, layer.tileset(), width, height);
        tileset.apply(map.getTileset());
        map.setPlacement(0.0, 0.0, level.tileSize());
        for (int ty = 0; ty < height; ty++)
        {
            for (int tx = 0; tx < width; tx++)
            {
                final int tile = layer.getTile(tx, ty);
                if (tile != TileMap.EMPTY)
                {
                    map.set(tx, ty, tile, layer.getOrientation(tx, ty));
                }
            }
        }
        return map;
    }

    /**
     * Creates the marks of the map of a layer.
     *
     * @param layer The layer.
     * @param map The map of the layer.
     * @return The marks holding the own marks of the cells of the layer, {@code null} for a layer without marks.
     */
    static TileMarks createMarks(TileLayer layer, TileMap map)
    {
        TileMarks marks = null;
        if (layer.hasMarks())
        {
            marks = new TileMarks(map);
            final int width = layer.width();
            final int height = layer.height();
            for (int ty = 0; ty < height; ty++)
            {
                for (int tx = 0; tx < width; tx++)
                {
                    marks.set(tx, ty, layer.getMarks(tx, ty));
                }
            }
        }
        return marks;
    }

    /**
     * Gathers maps already created, one at a time, as {@link LevelPreload} makes them.
     *
     * @param names The names of the tile layers.
     * @param maps The maps, in the order of the layers.
     * @param marks The marks of the maps, {@code null} for a layer without marks.
     * @return The maps of the level, owned by the caller.
     */
    static LevelMaps of(List<String> names, List<TileMap> maps, List<TileMarks> marks)
    {
        return new LevelMaps(names, maps, marks);
    }

    /** The names of the tile layers, in their order. */
    private final List<String> names;
    /** The maps, in the order of the layers. */
    private final List<TileMap> maps;
    /** The marks of the maps, in the order of the layers, {@code null} for a layer without own marks until asked. */
    private final List<TileMarks> marks;

    /**
     * Creates the maps of a level.
     *
     * @param names The names of the tile layers.
     * @param maps The maps.
     * @param marks The marks of the maps, {@code null} for a layer without marks.
     */
    private LevelMaps(List<String> names, List<TileMap> maps, List<TileMarks> marks)
    {
        super();

        this.names = Collections.unmodifiableList(names);
        this.maps = Collections.unmodifiableList(maps);
        this.marks = marks;
    }

    /**
     * Returns the names of the tile layers, in the order of the maps.
     *
     * @return The names, unique; unmodifiable.
     * @since 11.0.0
     */
    public List<String> getNames()
    {
        return names;
    }

    /**
     * Returns the maps, in the order of the tile layers of the level, from the bottom.
     *
     * @return The maps, owned by the caller; unmodifiable.
     * @since 11.0.0
     */
    public List<TileMap> getMaps()
    {
        return maps;
    }

    /**
     * Tells whether a tile layer has a name.
     *
     * @param name The name.
     * @return {@code true} if a tile layer has that name.
     * @since 11.0.0
     */
    public boolean hasMap(String name)
    {
        return names.contains(name);
    }

    /**
     * Returns the map of a tile layer.
     *
     * @param name The name of the layer.
     * @return The map.
     * @throws IllegalArgumentException If no tile layer has that name.
     * @since 11.0.0
     */
    public TileMap getMap(String name)
    {
        return maps.get(indexOf(name));
    }

    /**
     * Returns the marks of the map of a tile layer (REQ-MAP-023, ADR-0424, ADR-0462): the own marks of its cells read
     * from the layer, none for a layer without marks ({@link TileLayer#hasMarks()}), and the marks of its tiles from
     * its tileset. The game gives them to its collision system for the ground probe ({@code
     * CollisionSystem.setMarkQuery} of {@code traits}) and changes them as it wants (a broken cell). The marks of a
     * layer without own marks are created at the first call, so that a layer whose marks nobody reads pays nothing.
     *
     * @param name The name of the layer.
     * @return The marks, never {@code null}, the same at each call, living as long as the map.
     * @throws IllegalArgumentException If no tile layer has that name.
     * @throws IllegalStateException If the marks are created by this call and the map is closed.
     * @since 11.0.0
     */
    public TileMarks getMarks(String name)
    {
        final int index = indexOf(name);
        TileMarks found = marks.get(index);
        if (found == null)
        {
            found = new TileMarks(maps.get(index));
            marks.set(index, found);
        }
        return found;
    }

    /**
     * Returns the index of a tile layer.
     *
     * @param name The name of the layer.
     * @return The index, in the order of the maps.
     * @throws IllegalArgumentException If no tile layer has that name.
     */
    private int indexOf(String name)
    {
        final int count = names.size();
        for (int i = 0; i < count; i++)
        {
            if (names.get(i).equals(name))
            {
                return i;
            }
        }
        throw new IllegalArgumentException("No tile layer: " + name);
    }

    /**
     * Advances the animated tiles of every map by a step of game time, in the update phase
     * ({@link TileMap#update(double)}, REQ-MAP-013, ADR-0236): each map has its own tileset and its own clock, so a
     * game that draws all the layers updates them all with the same step, by this call. Allocates nothing.
     *
     * @param stepSeconds The step, in seconds of game time (zero or positive and finite; zero changes nothing).
     * @throws IllegalArgumentException If the step is negative, infinite or not a number; nothing is changed.
     * @throws IllegalStateException If a map is closed; the maps before it are advanced.
     * @since 11.0.0
     */
    public void update(double stepSeconds)
    {
        final int count = maps.size();
        for (int i = 0; i < count; i++)
        {
            maps.get(i).update(stepSeconds);
        }
    }

    /**
     * Closes every map, in order ({@link TileMap#close()}), each releasing its handle on the sheet group. Idempotent,
     * like the close of a map.
     *
     * @throws IllegalStateException If called on another thread than the owner of the image cache, or from a
     *             tile-changed listener; the maps not closed yet stay open then.
     * @since 11.0.0
     */
    public void close()
    {
        final int count = maps.size();
        for (int i = 0; i < count; i++)
        {
            maps.get(i).close();
        }
    }
}
