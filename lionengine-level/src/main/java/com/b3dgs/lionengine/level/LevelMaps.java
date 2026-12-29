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
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.tilemap.MapLayers;
import com.b3dgs.lionengine.tilemap.TileHeights;
import com.b3dgs.lionengine.tilemap.TileLayout;
import com.b3dgs.lionengine.tilemap.TileLayoutView;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileMarks;
import com.b3dgs.lionengine.tilemap.TileStagger;
import com.b3dgs.lionengine.tilemap.TilesetDefinition;
import com.b3dgs.lionengine.tilemap.TilesetLoader;

/**
 * The tile maps of a level (ADR-0381, level-format.md, "Tile maps of a level", REQ-EDIT-008): the {@link MapLayers} of
 * one {@link TileMap} per tile layer of a {@link Level}, created over the tileset files of its layers in the
 * {@link SheetGroup} of the caller, and the {@link TileMarks} of each map (ADR-0475).
 *
 * <p>
 * {@link #create(Level, SheetGroup, Resources)} reads the tileset file of each tile layer once, without its image, and
 * checks the whole level against them before any sheet enters the group: the cell sizes of the tilesets are one, on a
 * square grid, each tile is a tile of its tileset, a tile flipped on its diagonal has square tiles, the image of each
 * tileset exists, the extent of the level is finite. It then puts the sheet of each tileset once into the group, under
 * the key of its file ({@link TilesetLoader#load(SheetGroup, ResourceKey, TilesetDefinition)}): the layers of one
 * tileset share its sheet, and a sheet the group already holds under that key is used as is, so that several levels
 * share it. Each map is created over the sheet of its layer with the size of the level, given the properties of its
 * tileset file ({@link TilesetDefinition#apply(com.b3dgs.lionengine.tilemap.Tileset)}), placed at the origin with the
 * tile size of the level ({@link TileMap#setPlacement(double, double, double)}, {@code (0, 0)} the bottom-left corner
 * of the level), and filled with the cells and orientations of its layer; the {@link TileMarks} of each map hold the
 * own marks of the cells of its layer and see the marks of its tiles, which come from the tileset file ({@link
 * #getMarks(String)}, REQ-MAP-023, ADR-0424). A failed creation leaves the group unchanged and creates no map
 * (ADR-0499): the sheets the group does not hold are made in another group over the same image cache first ({@link
 * SheetGroup#createEmpty()}), where an image that cannot be read or decoded, does not hold its grid or exceeds the
 * limit of the cache fails.
 * </p>
 *
 * <p>
 * The maps are in the order of the layers, from the bottom; each has the name of its layer. The caller owns them: it
 * draws them, through their views when the grid of the level is not square ({@link #getViews()}, REQ-MAP-028), on the
 * render layers it chooses ({@link TileMap#setLayer(int)}), gives its collision the maps that stop
 * its objects, and closes them, one by one or all with {@link MapLayers#close()}. Created, used and closed on the
 * runtime thread, the owner of the image cache of the group, like the group (ADR-0028 decision 5).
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
     * Creates the tile maps of a level over the tileset files of its tile layers. When it throws one of the exceptions
     * below, the group is as it was before the call: no sheet is added, and those it held stay, usable (ADR-0499,
     * level-format.md, "Tile maps of a level").
     *
     * @param level The level (never {@code null}).
     * @param group The sheet group of the caller, receiving the sheet of each tileset not in it yet (never
     *            {@code null}); each map acquires its own handle on it.
     * @param resources The resources of the tileset files and their images (never {@code null}).
     * @return The tile maps, one per tile layer, owned by the caller; none for a level without tile layer.
     * @throws IllegalArgumentException If an argument is {@code null}; or a tileset has another cell size than the
     *             tileset of a layer before it on a square grid, a tile is outside its tileset, a tile is flipped
     *             on its diagonal while its tiles are not square, or {@code width * tileSize} or
     *             {@code height * tileSize} is not finite: the message names the layer, the row and the column;
     *             the group is unchanged.
     * @throws IllegalStateException If the group is released, or used on another thread than the owner of its image
     *             cache; or an image would exceed the limit of the cache: the group is unchanged.
     * @throws DefinitionException If a tileset file or its rules file is not valid, located in that file, the sheet of
     *             the group under its key differs from the file, or the grid does not fit in the image: the group is
     *             unchanged.
     * @throws ResourceException If a tileset file, its rules file or its image is missing or cannot be read: the group
     *             is unchanged.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded: the group is
     *             unchanged.
     * @since 11.0.0
     */
    public static LevelMaps create(Level level, SheetGroup group, Resources resources)
    {
        Checks.notNull(level, "Level");
        Checks.notNull(group, "Group");
        Checks.notNull(resources, "Resources");
        final List<TileLayer> layers = level.getTileLayers();
        final LevelTilesets tilesets = new LevelTilesets(new TilesetLoader(resources));
        if (!level.grid().isSquare())
        {
            tilesets.allowSizes();
        }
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
        addSheets(keys, tilesets, group);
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
        return of(level, names, maps, marks);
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
     * Puts the sheet of each tileset once into the group, all or none: those the group holds are checked first, so that
     * a sheet that differs from its file is refused before any image is read; the others are made in another group over
     * the same image cache, where an image that fails leaves the group unchanged, then in the group, which finds their
     * images in the cache.
     *
     * @param keys The keys of the tilesets of the level.
     * @param tilesets The tilesets, read.
     * @param group The group, unchanged if the call throws.
     */
    private static void addSheets(List<ResourceKey> keys, LevelTilesets tilesets, SheetGroup group)
    {
        final int count = keys.size();
        final List<ResourceKey> missing = new ArrayList<>();
        for (int i = 0; i < count; i++)
        {
            final ResourceKey key = keys.get(i);
            if (group.has(key))
            {
                TilesetLoader.load(group, key, tilesets.get(key));
            }
            else
            {
                missing.add(key);
            }
        }
        if (!missing.isEmpty())
        {
            final SheetGroup trial = group.createEmpty();
            try
            {
                loadSheets(missing, tilesets, trial);
                loadSheets(missing, tilesets, group);
            }
            finally
            {
                trial.release();
            }
        }
    }

    /**
     * Puts the sheets of tilesets into a group, one after the other.
     *
     * @param keys The keys of the tilesets, not in the group.
     * @param tilesets The tilesets, read.
     * @param group The group.
     */
    private static void loadSheets(List<ResourceKey> keys, LevelTilesets tilesets, SheetGroup group)
    {
        final int count = keys.size();
        for (int i = 0; i < count; i++)
        {
            final ResourceKey key = keys.get(i);
            TilesetLoader.load(group, key, tilesets.get(key));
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
     * @param level The level.
     * @param names The names of the tile layers.
     * @param maps The maps, in the order of the layers.
     * @param marks The marks of the maps, {@code null} for a layer without marks.
     * @return The maps of the level, owned by the caller.
     */
    static LevelMaps of(Level level, List<String> names, List<TileMap> maps, List<TileMarks> marks)
    {
        final TileLayout layout = level.grid().createLayout(level.width(), level.height());
        final List<TileLayoutView> views = new ArrayList<>();
        if (layout != null)
        {
            for (final TileMap map : maps)
            {
                final TileLayoutView view = new TileLayoutView(map, layout);
                view.setHeights(level.heights());
                views.add(view);
                map.getTileset().setStagger(TileStagger.of(layout));
            }
        }
        return new LevelMaps(names, maps, marks, List.copyOf(views));
    }

    /** The maps, in the order of the tile layers, with their names. */
    private final MapLayers layers;
    /** The marks of the maps, in the order of the layers, {@code null} for a layer without own marks until asked. */
    private final List<TileMarks> marks;
    /** The views of the maps, in the order of the layers, none for square cells; unmodifiable. */
    private final List<TileLayoutView> views;

    /**
     * Creates the maps of a level.
     *
     * @param names The names of the tile layers.
     * @param maps The maps.
     * @param marks The marks of the maps, {@code null} for a layer without marks.
     * @param views The views of the maps, none for square cells.
     */
    private LevelMaps(List<String> names, List<TileMap> maps, List<TileMarks> marks, List<TileLayoutView> views)
    {
        super();

        layers = new MapLayers(names, maps);
        this.marks = marks;
        this.views = views;
    }

    /**
     * Returns the maps with the names of their tile layers, in the order of the tile layers of the level, from the
     * bottom. The caller updates and closes the maps with it.
     *
     * @return The maps, owned by the caller; the names are unique.
     * @since 11.0.0
     */
    public MapLayers getLayers()
    {
        return layers;
    }

    /**
     * Returns the views that draw the maps of a level whose grid is not square (REQ-MAP-028, ADR-0612), in the order of
     * the tile layers, from the bottom. They share one layout.
     *
     * @return The views; empty for square cells, whose maps draw themselves; unmodifiable.
     * @since 11.0.0
     */
    public List<TileLayoutView> getViews()
    {
        return views;
    }

    /**
     * Returns the view that draws the map of a tile layer, on a level whose grid is not square.
     *
     * @param name The name of the layer.
     * @return The view of the map {@link MapLayers#getMap(String)} gives.
     * @throws IllegalArgumentException If no tile layer has that name.
     * @throws IllegalStateException If the cells of the level are square: its maps draw themselves.
     * @since 11.0.0
     */
    public TileLayoutView getView(String name)
    {
        layers.getMap(name);
        if (views.isEmpty())
        {
            throw new IllegalStateException("No view on a level of square cells: " + name);
        }
        return views.get(layers.getNames().indexOf(name));
    }

    /**
     * Raises the ground of a level whose grid is not square, over the heights it had, in the update phase (REQ-MAP-030,
     * ADR-0617): every view takes them, as {@link TileLayoutView#setHeights(TileHeights)}. The maps of a level with
     * heights are created raised.
     *
     * @param heights The heights, {@code null} for a flat ground.
     * @throws IllegalArgumentException If the heights are not of the size of the level; nothing is changed.
     * @throws IllegalStateException If the cells of the level are square and heights are given.
     * @since 11.0.0
     */
    public void setHeights(TileHeights heights)
    {
        if (heights != null && views.isEmpty() && !layers.getMaps().isEmpty())
        {
            throw new IllegalStateException(Level.ERROR_HEIGHTS);
        }
        for (final TileLayoutView view : views)
        {
            view.setHeights(heights);
        }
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
        final TileMap map = layers.getMap(name);
        final int index = layers.getNames().indexOf(name);
        TileMarks found = marks.get(index);
        if (found == null)
        {
            found = new TileMarks(map);
            marks.set(index, found);
        }
        return found;
    }
}
