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
package com.b3dgs.lionengine.tilemap;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Loads the tile maps of the Tiled map editor, in its JSON format ({@code .tmj} map, {@code .tsj} tileset), within the
 * subset of the engine (REQ-MAP-004, REQ-MAP-008, REQ-MAP-012, REQ-MAP-013, REQ-MAP-014, REQ-MAP-019, REQ-MAP-027,
 * REQ-DEF-001, ADR-0028, ADR-0032, ADR-0088, ADR-0090, ADR-0229, ADR-0236, ADR-0240, ADR-0291, ADR-0295, ADR-0319,
 * ADR-0610).
 *
 * <p>
 * Accepted: an {@code orthogonal}, finite map with one tile layer and one or more tilesets; several tile layers through
 * {@link #loadLayers(SheetGroup, ResourceKey)} only (REQ-MAP-011, ADR-0182). Each tileset is embedded in the map or in
 * a {@code .tsj} file named by its {@code source}, with its {@code firstgid}, and has one image cut into a grid
 * ({@code tilewidth}, {@code tileheight}, {@code columns}, {@code tilecount}, {@code margin}, {@code spacing}), with
 * the tile size of the map. The layer data is a JSON array of global tile ids ({@code csv} encoding, the default) or
 * {@code base64} of unsigned 32-bit little-endian ids, uncompressed, {@code zlib} or {@code gzip}.
 * </p>
 *
 * <p>
 * Refused with a {@link DefinitionException}: another orientation (but isometric, staggered and hexagonal through
 * {@link #loadLayers(SheetGroup, ResourceKey)}), an infinite map, several tile layers (but through {@link
 * #loadLayers(SheetGroup, ResourceKey)}) or none, no tileset, a {@code firstgid} not above the one of the tileset
 * before it, a tile layer whose cells use two tilesets, two embedded tilesets used by the layers, a tileset without an
 * image (an image collection), the hexagonal rotation flag of a tile (bit {@code 28}), its diagonal flip flag on a map
 * whose tiles are not square, a flip flag on an empty cell, {@code zstd} and any other compression or encoding, a
 * global tile id outside the tileset whose range holds it or below every range, more than {@link TileMap#MAX_CELLS}
 * cells or {@link TileMap#MAX_FILE_TILES} tiles, a number of cells other than {@code width * height}, checked before
 * the cells are allocated, invalid base64 or compressed data. Ignored: object, image and group layers, with the layers
 * inside a group, the properties of the map, the properties of the tileset but {@code autotile} and {@code
 * autotile.wangset}, the properties of the tiles but {@code collision} and the slope heights of a slope tile, the wang
 * sets that are not read, and every field this list does not name, so that files of newer Tiled versions still load.
 * </p>
 *
 * <p>
 * Collision (ADR-0032, ADR-0090): the entries of the tileset array {@code tiles} give the tile property
 * {@code collision}, of type {@code string}, {@code "empty"}, {@code "solid"}, {@code "one-way"} (ADR-0132) or
 * {@code "slope"}, set on the tileset of the map ({@link Tileset#setCollision(int, TileCollision)}); a tile without it
 * is {@link TileCollision#EMPTY}. A slope tile (REQ-MAP-014, ADR-0229, ADR-0240) also has the properties
 * {@code slope-left} and {@code slope-right}, of type {@code float} or {@code int}, the heights of its surface at its
 * left and right edges in {@code [-1, 2]}, set with it ({@link Tileset#setSlope(int, double, double)}); on a tile that
 * is not a slope they are ignored. Refused with a {@link DefinitionException}, before the sheet enters the group: an
 * entry that is not an object, an {@code id} missing, outside {@code tilecount} or given twice, another type or value
 * of the property {@code collision}, a slope height missing, of another type, not a number or outside {@code [-1, 2]}.
 * </p>
 *
 * <p>
 * Animated tiles (REQ-MAP-013, ADR-0229, ADR-0236): the array {@code animation} of an entry of {@code tiles} gives the
 * frames of the tile, each an object of a {@code tileid}, a tile of the tileset, and a {@code duration}, a positive
 * whole number of milliseconds read as {@code duration / 1000} seconds. The animation loops
 * ({@link com.b3dgs.lionengine.graphics.AnimationLoop#LOOP}, Tiled's only mode) and is set on the tileset of the map
 * ({@link Tileset#setAnimation(int, com.b3dgs.lionengine.graphics.Animation)}), starting at its first frame; an empty
 * array is no animation. Refused with a {@link DefinitionException}, before the sheet enters the group: a field that is
 * not an array of objects, a frame whose {@code tileid} or {@code duration} is missing or not an integer, a
 * {@code tileid} outside {@code tilecount}, a {@code duration} that is not positive.
 * </p>
 *
 * <p>
 * Auto-tiling (ADR-0032, ADR-0089): the custom property {@code autotile} of the tileset, of type {@code string} or
 * {@code file}, names a {@code lionengine.autotile} file, resolved relative to the file that holds the tileset like the
 * image; it is read by an {@link AutoTileRulesLoader} with the same JSON reader, its tiles checked against the
 * {@code tilecount} of the tileset, and set on the tileset of the map
 * ({@link Tileset#setAutoTileRules(AutoTileRules)}), which keeps the key of the file
 * ({@link Tileset#getAutoTileRulesKey()}, ADR-0388). A missing rules file raises its
 * {@link com.b3dgs.lionengine.resources.ResourceException}, an invalid one its {@link DefinitionException}; both before
 * the sheet enters the group.
 * </p>
 *
 * <p>
 * Wang sets (REQ-MAP-019, ADR-0319): without the property {@code autotile}, the terrain rules of the tileset
 * ({@link AutoTileRules#hasTerrains()}, ADR-0318) come from the first wang set of the tileset array {@code wangsets}
 * (Tiled 1.5 and later), or from the set whose {@code name} is the value of the tileset property
 * {@code autotile.wangset}, of type {@code string}; the other sets are not read. Each color of the set is a terrain,
 * the color {@code c} the terrain {@code c - 1}: a tile of one color, with or without positions of no color
 * ({@code 0}), is of that terrain; a tile of two colors shows their border and is of the terrain whose cells draw it,
 * the later color of the set, unless the tiles of the pair can only be shown by the cells of the earlier one (a mixed
 * set drawn that way), the other color joining it one way. A cell of a terrain shows its color at an edge whose
 * neighbor it joins, and at a corner whose two sides and diagonal neighbor it joins; elsewhere, the one color its
 * terrain draws its borders over, or no color. The rules of a terrain are one per shape (the 47 shapes of the 8
 * neighbors for a corner or a mixed set, the 16 sets of sides for an edge set) for which a tile of the terrain has the
 * colors of the shape, with the care mask of the shape; tiles of one wang id are a tile, the first one, and its
 * variants. Refused with a {@link DefinitionException}, before the sheet enters the group: the property
 * {@code autotile.wangset} of another type, given with {@code autotile}, or naming no set; a set of another
 * {@code type} than {@code "corner"}, {@code "edge"} and {@code "mixed"}, of more than
 * {@link AutoTileRules#MAX_TERRAINS} colors, a {@code tileid} outside the tileset or given twice, a {@code wangid} of
 * another length than 8, a color outside the set or on a position its type does not use; a tile of more than two
 * colors, no color counted as one, and a terrain drawing its borders over two colors, which the auto-tiling cannot
 * tell apart. Without the property {@code autotile} and without a wang set, the tileset has
 * {@link AutoTileRules#NONE}. The transformations of a tileset (Tiled's flipped and rotated wang tiles) are not
 * used: the rules give upright tiles.
 * </p>
 *
 * <p>
 * Several tilesets (REQ-MAP-004, ADR-0291, ADR-0295): the range of global tile ids of a tileset goes from its
 * {@code firstgid} up to the next {@code firstgid}, or without end for the last one; the {@code firstgid} values
 * increase strictly in the order of the file, as Tiled writes them. Each tile layer takes its tiles from the one
 * tileset whose range holds its non-empty cells, with the collision, the animations, the slopes and the auto-tiling
 * rules of that tileset; an empty layer takes the first tileset of the file. Every tileset is read and checked, its
 * rules file included, used or not. The sheet of each tileset used by a layer enters the group once, however many
 * layers use it; a tileset no layer uses does not enter the group. An embedded tileset has the key of the map as sheet
 * id, so layers that use two embedded tilesets are refused, the message naming them; the same {@code .tsj} file named
 * by two entries is one sheet.
 * </p>
 *
 * <p>
 * Conversions: Tiled writes the rows from the top; the rows are flipped, so the first row of the data is the top row
 * of the map ({@code ty = height - 1}) and the cells start from the bottom-left one (ADR-0028, decision 2). A global
 * tile id of {@code 0} is {@link TileMap#EMPTY}; any other is the tile {@code gid - firstgid} of the tileset of its
 * layer, a cell index of its sheet, once its flags are taken out. The flip flags give the orientation of the cell
 * ({@link TileMap#getOrientation(int, int)}, ADR-0229): bit {@code 31} {@link TileOrientation#FLIP_HORIZONTAL}, bit
 * {@code 30} {@link TileOrientation#FLIP_VERTICAL}, bit {@code 29} {@link TileOrientation#FLIP_DIAGONAL}. The flags of
 * a tile object ({@code gid} of an object) are ignored.
 * </p>
 *
 * <p>
 * Keys: the {@code source} of a tileset is resolved relative to the folder of the map, and the {@code image} of a
 * tileset relative to the folder of the file that holds the tileset ({@code .tsj} or map); {@code ..} is allowed while
 * the path stays inside the root of the resources. The sheet id of a tileset is the key of its {@code .tsj} file, or
 * the key of the map for an embedded tileset (ADR-0032). When the group already holds a sheet under that id, it is
 * used as is, after a check that it is a grid of its cell size and of enough cells, so that several maps share one
 * tileset.
 * </p>
 *
 * <p>
 * Errors: a missing or unreadable map, {@code .tsj} file or image raises the
 * {@link com.b3dgs.lionengine.resources.ResourceException} of its key; invalid content raises a
 * {@link DefinitionException} giving the key of the file, the line, the column and the JSON path of the faulty value.
 * The map, its tilesets and its objects are read and checked, the cells decoded, a sheet already in the group
 * compared, then every new image read, decoded and cut into its grid, before a sheet enters the group: a load that
 * throws one of its exceptions leaves the group as it was before the call, holds no handle and leaves in the cache no
 * image it read (tile-map-extensions.md, "Files and formats"). Each file is read whole, up to the document limit of the
 * JSON reader. Threads: runtime thread only, like the group; the loader keeps no state between loads.
 * </p>
 *
 * @since 11.0.0
 */
public final class TiledMapLoader
{
    /** Field of the external tileset file. */
    private static final String SOURCE = "source";

    /** The resources of the maps. */
    private final Resources resources;
    /** The JSON reader, with its limits. */
    private final JsonReader reader;
    /** The reader of the auto-tiling rules files. */
    private final AutoTileRulesLoader rulesLoader;

    /**
     * Creates a loader with the default limits of the JSON reader (ADR-0032).
     *
     * @param resources The resources the maps are read from (never {@code null}).
     * @throws IllegalArgumentException If the resources are {@code null}.
     */
    public TiledMapLoader(Resources resources)
    {
        this(resources, new JsonReader());
    }

    /**
     * Creates a loader with a JSON reader of chosen limits.
     *
     * @param resources The resources the maps are read from (never {@code null}).
     * @param reader The JSON reader (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public TiledMapLoader(Resources resources, JsonReader reader)
    {
        super();

        Checks.notNull(resources, "Resources");
        Checks.notNull(reader, "Reader");
        this.resources = resources;
        this.reader = reader;
        rulesLoader = new AutoTileRulesLoader(resources, reader);
    }

    /**
     * Checks that a group can be used on this thread, before any resource is read.
     *
     * @param group The group.
     * @throws IllegalStateException If the handle is released or the thread is not the owner of the cache.
     */
    static void checkUsable(SheetGroup group)
    {
        // The size is not needed: the call checks the handle and the thread.
        group.size();
    }

    /**
     * Loads the tile map of a map of one tile layer, without its objects.
     *
     * @param group The sheet group receiving the tileset sheet (never {@code null}); the caller keeps its own handle.
     * @param key The resource key of the map, a {@code .tmj} file (never {@code null}).
     * @return The new map, open, holding its own handle on the group; the caller closes it.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the group is released or used on another thread than its owner, or the image
     *             would exceed the limit of the cache; the group is unchanged then.
     * @throws DefinitionException If the map, its tileset or its rules file is not valid, or the grid of the tileset
     *             does not fit in its image; the group is unchanged then.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the map, its tileset or its image is missing or
     *             cannot be read; the group is unchanged then.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If the tileset image cannot be decoded; the group
     *             is unchanged then.
     */
    public TileMap load(SheetGroup group, ResourceKey key)
    {
        checkArguments(group, key);
        final TiledMap map = new TiledMap(read(key));
        return build(group, prepare(group, key, map), map).get(0);
    }

    /**
     * Loads a map of one or several tile layers, with the objects of its object layers (REQ-MAP-010, REQ-MAP-011,
     * ADR-0136, ADR-0182): one {@link TileMap} per {@code tilelayer} at the top level, in the order of the file, the
     * first one being the layer Tiled draws at the bottom, and the objects of every {@code objectgroup} layer at the
     * top level, read by the rules of {@link TiledObject}; a map without object layer gives no object.
     *
     * <p>
     * Every layer has the size of the map and the rules of {@link #load(SheetGroup, ResourceKey)} for its data, its
     * tiles taken from the one tileset whose range holds its non-empty cells (ADR-0291). The tile maps of one tileset
     * share its sheet, entered once in the group, and each has its own cells and its own {@link Tileset}, with the
     * collision and the animation of each tile and the auto-tiling rules of its Tiled tileset: a change of one layer
     * changes no other, and the game chooses which layers collide by the maps it gives to its collision. The name of a
     * layer is its field {@code name}, empty when absent; names may repeat. The fields {@code visible},
     * {@code opacity}, {@code tintcolor}, the offsets, the parallax factors and the properties of a layer are
     * ignored: the game draws each map on the layer and with the scroll it chooses. Every layer, object and tileset is
     * read and checked, and every new image decoded, before a sheet enters the group, so a failed load leaves the group
     * unchanged (see the class).
     * </p>
     *
     * <p>
     * An {@code isometric}, {@code staggered} or {@code hexagonal} map (REQ-MAP-027, ADR-0610) also gives the view that
     * draws each tile map as Tiled does ({@link TiledLayers#views()}), all over one {@link TileLayout} whose cells have
     * the tile size of the map. Its tilesets may have tiles of any size, drawn from the bottom-left corner of their
     * cell and moved by the drawing offset of the tileset ({@code tileoffset}, {@link Tileset#setImageOffset(int,
     * int)}). Refused there: an odd tile size on an isometric map, the rotation flags of the tiles of a hexagonal map
     * (bits {@code 28} and {@code 29}), a {@code staggeraxis}, {@code staggerindex} or {@code hexsidelength} that is
     * not valid. The auto-tiling of a map of shifted rows or columns follows its six neighbors ({@link
     * Tileset#setStagger(TileStagger)}). One tile layer of such a map may give the heights of its ground (REQ-MAP-030,
     * ADR-0617): the one with the custom property {@code heightStep}, of type {@code int}, the pixels of a step. The
     * number of the tile of a cell in its tileset, from {@code 0}, is the number of steps of the cell, {@code 0} for an
     * empty one. That layer gives no tile map, its image is not read, and every view is raised by it.
     * </p>
     *
     * @param group The sheet group of the caller, receiving the tileset sheet.
     * @param key The key of the map, a {@code .tmj} file.
     * @return The tile maps of the tile layers, at least one, with their names, and the objects; the caller closes the
     *         maps ({@link MapLayers#close()}).
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the group is released or used on another thread than its owner, or an image
     *             would exceed the limit of the cache; the group is unchanged then.
     * @throws DefinitionException If the map, a layer, its tileset or an object is not valid (polygons, polylines,
     *             texts and rotated objects are refused), or the grid of a tileset does not fit in its image; the group
     *             is unchanged then.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the map, a tileset or an image is missing or cannot
     *             be read; the group is unchanged then.
     * @throws com.b3dgs.lionengine.graphics.ImageDecodingException If an image cannot be decoded; the group is
     *             unchanged then.
     * @since 11.0.0
     */
    public TiledLayers loadLayers(SheetGroup group, ResourceKey key)
    {
        checkArguments(group, key);
        final TiledMap map = new TiledMap(read(key), true);
        final List<TiledObject> objects = TiledObjects.read(map.getObjectLayers(), map);
        final Prepared prepared = prepare(group, key, map);
        // Read before the sheets enter the group and the maps are open: a name that is not a text is refused.
        final List<String> names = TiledObjects.readNames(map.getTileLayers());
        return TiledObjects.layers(names,
                                   build(group, prepared, map),
                                   objects,
                                   map.getGrid(),
                                   prepared.heights());
    }

    /**
     * Checks the arguments of a load.
     *
     * @param group The sheet group.
     * @param key The key of the map.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the group is released or used on another thread than its owner.
     */
    private static void checkArguments(SheetGroup group, ResourceKey key)
    {
        Checks.notNull(group, "Group");
        Checks.notNull(key, "Key");
        checkUsable(group);
    }

    /**
     * Reads and checks the tilesets, their auto-tiling rules and the cells of every tile layer of a read map, then the
     * tilesets used by the layers against the group; nothing enters the group (ADR-0291).
     *
     * @param group The sheet group.
     * @param key The key of the map.
     * @param map The read map.
     * @return The sheets of the tilesets, the tile layers and the sheets they use.
     * @throws DefinitionException If a tileset or a layer is not valid, the layers use two embedded tilesets, or a
     *             sheet of the group differs from its tileset.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a tileset, its rules file or the image of a used
     *             tileset is missing.
     */
    private Prepared prepare(SheetGroup group, ResourceKey key, TiledMap map)
    {
        final List<TiledTileset> tilesets = readTilesets(key, map);
        final TiledRanges ranges = TiledRanges.of(map.getTilesets(), tilesets);
        final boolean square = tilesets.stream().allMatch(TiledTileset::isSquare);
        final List<TiledLayer> layers = TiledLayer.read(map, ranges, square);
        final List<TilesetSheet> sheets = new ArrayList<>();
        for (final TiledTileset tileset : tilesets)
        {
            sheets.add(tileset.createSheet(rulesLoader));
        }
        final List<TilesetSheet> used = used(key, map, sheets, layers, ranges);
        for (final TilesetSheet sheet : used)
        {
            sheet.check(group, resources);
        }
        return new Prepared(sheets, layers, used, TiledLayer.readHeights(map, ranges));
    }

    /**
     * Reads every tileset of a map, embedded or from its {@code .tsj} file, and checks its tile size and that the
     * first global tile ids increase.
     *
     * @param key The key of the map.
     * @param map The read map.
     * @return The tilesets, in the order of the file.
     * @throws DefinitionException If a tileset is not valid, has another tile size than the map, or its first global
     *             tile id is not above the one of the tileset before it.
     * @throws com.b3dgs.lionengine.resources.ResourceException If a {@code .tsj} file is missing or cannot be read.
     */
    private List<TiledTileset> readTilesets(ResourceKey key, TiledMap map)
    {
        final List<TiledTileset> tilesets = new ArrayList<>();
        int previous = 0;
        for (final Configuration entry : map.getTilesets())
        {
            final int firstGid = TiledTileset.readPositive(entry, TiledTileset.FIRST_GID);
            if (firstGid <= previous)
            {
                throw entry.createError(TiledTileset.FIRST_GID,
                                        "Tileset firstgid not above the one before it: " + firstGid + ", before "
                                                                + previous);
            }
            previous = firstGid;
            final TiledTileset tileset = readTileset(key, entry);
            if (map.getGrid().getLayout() == null)
            {
                tileset.checkTileSize(map.getTileWidth(), map.getTileHeight());
            }
            tilesets.add(tileset);
        }
        return tilesets;
    }

    /**
     * Returns the tilesets used by the tile layers, each once, and checks that two of them are not embedded: an
     * embedded tileset has the key of the map as sheet id (ADR-0032), so two would have one id (ADR-0291).
     *
     * @param key The key of the map.
     * @param map The read map, for the location of the error.
     * @param sheets The sheets of the tilesets, in the order of the file.
     * @param layers The tile layers.
     * @param ranges The ranges of the tilesets, for the message.
     * @return The sheets used, in the order of their first layer.
     * @throws DefinitionException If the layers use two embedded tilesets.
     */
    private static List<TilesetSheet> used(ResourceKey key,
                                           TiledMap map,
                                           List<TilesetSheet> sheets,
                                           List<TiledLayer> layers,
                                           TiledRanges ranges)
    {
        final boolean[] seen = new boolean[sheets.size()];
        final List<TilesetSheet> used = new ArrayList<>();
        int embedded = -1;
        for (final TiledLayer layer : layers)
        {
            final int index = layer.getTileset();
            final TilesetSheet sheet = sheets.get(index);
            if (!seen[index] && key.equals(sheet.id()))
            {
                if (embedded >= 0)
                {
                    throw map.getTilesets()
                             .get(index)
                             .createError(TiledTileset.FIRST_GID,
                                          "Two embedded tilesets used by the layers: "
                                                                  + ranges.describe(embedded)
                                                                  + " and "
                                                                  + ranges.describe(index));
                }
                embedded = index;
            }
            if (!seen[index])
            {
                seen[index] = true;
                used.add(sheet);
            }
        }
        return used;
    }

    /**
     * Puts the sheets of the used tilesets in the group, all or none, and creates the tile map of each tile layer over
     * the sheet of its tileset.
     *
     * @param group The sheet group.
     * @param prepared The sheets of the tilesets, the tile layers and the sheets they use.
     * @param map The read map.
     * @return The tile maps, in the order of the layers, at least one.
     * @throws DefinitionException If the grid of a tileset does not fit in its image; the group is unchanged then.
     */
    private static List<TileMap> build(SheetGroup group, Prepared prepared, TiledMap map)
    {
        TilesetSheet.addAll(prepared.used(), group);
        final List<TileMap> maps = new ArrayList<>();
        for (final TiledLayer layer : prepared.layers())
        {
            final TilesetSheet sheet = prepared.sheets().get(layer.getTileset());
            final int[] cells = layer.getCells();
            final TileMap result = new TileMap(group, sheet.id(), map.getWidth(), map.getHeight());
            System.arraycopy(cells, 0, result.getCells(), 0, cells.length);
            sheet.definition().applyTiles(result.getTileset());
            maps.add(result);
        }
        return maps;
    }

    /**
     * Reads the tileset of a map, embedded or from its {@code .tsj} file.
     *
     * @param key The key of the map.
     * @param entry The tileset entry of the map.
     * @return The tileset.
     * @throws DefinitionException If the tileset is not valid.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the {@code .tsj} file is missing or cannot be read.
     */
    private TiledTileset readTileset(ResourceKey key, Configuration entry)
    {
        final String source = entry.getString(SOURCE, null);
        if (source == null)
        {
            return new TiledTileset(key, entry);
        }
        final ResourceKey file = TiledTileset.resolve(entry, SOURCE, key, source);
        return new TiledTileset(file, read(file));
    }

    /**
     * Reads a JSON file whose root is an object.
     *
     * @param key The key of the file.
     * @return The root object.
     * @throws DefinitionException If the file is not valid JSON or its root is not an object.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file is missing or cannot be read.
     */
    private Configuration read(ResourceKey key)
    {
        return new Configuration(resources.readJson(key, reader).asObject());
    }

    /**
     * A map read and checked, before anything enters a group.
     *
     * @param sheets The sheets of the tilesets, with the properties of their tiles, in the order of the file.
     * @param layers The tile layers, their cells decoded, in the order of the file.
     * @param used The sheets used by the layers, each once, in the order of their first layer.
     * @param heights The heights of the ground, {@code null} for none.
     */
    private record Prepared(List<TilesetSheet> sheets,
                            List<TiledLayer> layers,
                            List<TilesetSheet> used,
                            TileHeights heights)
    {
        // Value type of the loader.
    }
}
