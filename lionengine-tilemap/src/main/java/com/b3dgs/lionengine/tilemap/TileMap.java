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

import java.util.Arrays;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.graphics.IndexMap;
import com.b3dgs.lionengine.graphics.LinePalette;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.SidedBox;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.TileShapes;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * A single-layer grid of tiles over a tileset, edited by tile coordinates (REQ-MAP-001, REQ-MAP-003, REQ-SHEET-001,
 * REQ-RES-003, REQ-MAP-005, REQ-MAP-002, REQ-MAP-006, REQ-MAP-007, REQ-MAP-008, REQ-MAP-012, REQ-MAP-013,
 * REQ-MAP-014, REQ-MAP-016, REQ-MAP-017, REQ-MAP-021, ADR-0009, ADR-0028, ADR-0086, ADR-0087, ADR-0089, ADR-0090,
 * ADR-0229, ADR-0231, ADR-0236, ADR-0240, ADR-0275, ADR-0282, ADR-0424).
 *
 * <p>
 * The map has {@link #getWidth()} &times; {@link #getHeight()} cells. Tile coordinates are {@code int} indices with
 * the origin at the bottom-left cell and Y up, like the world (ADR-0013, ADR-0028): {@code (0, 0)} is the bottom-left
 * cell and {@code (width - 1, height - 1)} the top-right one. Each cell is {@link #EMPTY} or a tile of the
 * {@link Tileset}, the index of a cell of its sprite sheet, from {@code 0} to {@link Tileset#getTileCount()} minus
 * {@code 1}; a new map is empty. The tile size is the cell size of the sheet, in pixels of the logical frame
 * (ADR-0002, ADR-0003).
 * </p>
 *
 * <p>
 * The cells are stored in one flat {@code int[]}, row by row from the bottom row: the cell {@code (tx, ty)} is at
 * index {@code ty * width + tx}, 4 bytes per cell holding its tile and its orientation (about 4 MB for 1000 &times;
 * 1000 cells, ADR-0028, ADR-0231). {@link #get(int, int)}, {@link #getOrientation(int, int)},
 * {@link #set(int, int, int)}, {@link #set(int, int, int, int)} and {@link #clear(int, int)} check the coordinates,
 * throw an {@link IndexOutOfBoundsException} outside the map and allocate nothing otherwise.
 * </p>
 *
 * <p>
 * Orientation (REQ-MAP-012, ADR-0229, ADR-0231): each non-empty cell draws its tile in one of the eight orientations of
 * {@link TileOrientation}, upright ({@link TileOrientation#NONE}) by default; an empty cell has none.
 * {@link #set(int, int, int, int)} places a tile with an orientation, {@link #set(int, int, int)} places it upright.
 * The orientation changes the drawing of the cell: {@link #get(int, int)} returns the tile, the auto-tiling rules see
 * the tile as placed, and the collision ignores the orientation, except the horizontal flip, which mirrors the heights
 * of a slope and the left and right sides of a sided tile. An orientation with {@link TileOrientation#FLIP_DIAGONAL}
 * needs square tiles. A tileset has at most {@link #MAX_TILES} tiles, the orientation being stored above the tile in
 * its cell.
 * </p>
 *
 * <p>
 * Animated tiles (REQ-MAP-013, ADR-0229, ADR-0236): a tile with an animation in the tileset
 * ({@link Tileset#setAnimation(int, com.b3dgs.lionengine.graphics.Animation)}) is drawn as the current frame of its
 * animation in every cell that holds it, with the orientation of the cell. {@link #update(double)}, called by the game
 * in the update phase with the step of its loop, advances the animations; rendering never does. The frame changes the
 * drawing only: {@link #get(int, int)}, the collision, the auto-tiling and the listeners see the tile placed in the
 * cell, and a frame change is not reported.
 * </p>
 *
 * <p>
 * Static and dynamic content (REQ-MAP-002): the cells as built or loaded are the static content of the map; the
 * changes made at runtime by {@link #set(int, int, int)}, {@link #set(int, int, int, int)}, {@link #clear(int, int)},
 * {@link #destroy(int, int)}, {@link #autoTile(int, int, int, int)}, {@link #autoTile()} and
 * {@link #place(int, int, int)} are its dynamic content, written into the same cells. Every change is seen by the next
 * rendering and reported at once to each {@link TileChangedListener} of the map
 * ({@link #addTileChangedListener(TileChangedListener)}), with the cell, the old and the new tile; a change of the
 * orientation alone is reported with the same old and new tile, and a call that leaves the tile and the orientation as
 * they were reports nothing.
 * </p>
 *
 * <p>
 * Destruction (REQ-MAP-006, ADR-0089): {@link #destroy(int, int)} empties a cell, then re-evaluates its non-empty
 * neighbors among the 8 with the {@link AutoTileRules} of the tileset ({@link Tileset#getAutoTileRules()}), in a fixed
 * order: north, then clockwise. The neighbors of a cell are a mask, bit {@code 0} north then clockwise, a bit set for
 * each neighbor that is not empty or is outside the map; the first rule that matches gives the new tile of the cell,
 * otherwise it is unchanged. A neighbor takes the tile of its rule upright, since the rules describe upright tiles. The
 * re-evaluation stops at the 8 neighbors: a neighbor update never empties a cell, so it changes no other mask.
 * </p>
 *
 * <p>
 * Auto-tiling (REQ-MAP-016, ADR-0272, ADR-0275): {@link #autoTile(int, int, int, int)} applies the same rules to every
 * non-empty cell of an area, and {@link #autoTile()} to the whole map, for a map drawn by a program (a random map, a
 * fog layer); a map whose cells already follow the rules is unchanged. {@link #place(int, int, int)}, the reverse of
 * {@link #destroy(int, int)}, places a tile and re-evaluates the cell and its non-empty neighbors.
 * </p>
 *
 * <p>
 * Terrains (REQ-MAP-018, ADR-0318): when the rules of the tileset declare terrains
 * ({@link AutoTileRules#hasTerrains()}), the same four operations shape a layer where every cell is filled, such as a
 * ground of grass, mud and water: a cell of a terrain takes the tile of the first rule of its terrain that matches its
 * 8 neighbors, a bit set for each neighbor of a terrain it joins or outside the map; a cell of no terrain is left as
 * it is. A cell that holds the tile of its rule or a variant of it ({@link AutoTileRules#getBaseTile(int)}) keeps its
 * tile, with either kind of rules.
 * </p>
 *
 * <p>
 * Rendering ({@link #render(CommandBuffer, int, int, int, int)}, ADR-0087) adds one command per non-empty tile that
 * intersects a visible rectangle of the map, plus {@link #getRenderMargin()} tiles on each side (one by default), at
 * the layer {@link #getLayer()} ({@code 0} by default). The rectangle is given in map pixels: pixels of the logical
 * frame from the bottom-left corner of the map, Y up, {@code (0, 0)} the bottom-left corner of the cell {@code (0, 0)}.
 * Its bottom-left corner is drawn at the bottom-left of the current viewport of the command buffer, so the cell
 * {@code (tx, ty)} is drawn with its top-left corner at
 * {@code (tx * tileWidth - x, y + height - (ty + 1) * tileHeight)} relative to the viewport, Y down (ADR-0029: the Y
 * flip); an oriented cell is drawn turned about the center of that rectangle, at the same place. Rendering reads the
 * cells and never changes the map; it visits only the cells of the range, so its cost depends on the rectangle and the
 * margin, never on the size of the map, and it allocates nothing once the command buffer fits the frame (ADR-0019). A
 * map whose views show many tiles can be drawn by cached chunks instead, one command per chunk: {@link TileMapChunks}
 * (ADR-0158). The whole map, with the other layers of its level, can be shown one pixel per cell, kept up to date
 * through its changes, by a {@link TileMapOverview} (REQ-MAP-017, ADR-0282).
 * </p>
 *
 * <p>
 * Normal map (REQ-SPRITE-017, ADR-0209, ADR-0223): {@link #setNormalMap(Image)} gives the map the normals of its
 * tileset, an image of the size of the tileset image, so that a lighting stage lights the tiles by their direction;
 * every tile entry then carries it, turned with the entry of an oriented cell, and {@link TileMapChunks} bakes a normal
 * chunk beside each chunk, its normals turned with the cells. The map never releases it: it stays owned by its
 * acquirer, which keeps it alive while the map is drawn.
 * </p>
 *
 * <p>
 * Raster (REQ-RASTER-004, ADR-0245, ADR-0249): {@link #setRaster(IndexMap, LinePalette)} draws the map with a palette
 * per line of the logical frame, a color gradient by bands of lines for example: every tile entry then carries the
 * index map of the tileset image and the line palette, and {@link TileMapChunks} bakes an index-map chunk beside each
 * chunk. The map releases neither: they stay owned by the code that baked and created them.
 * </p>
 *
 * <p>
 * Collision (REQ-MAP-008, ADR-0028, ADR-0090): the map is the {@link TileShapes} of its solid, one-way, slope and
 * sided cells, given whole to the collision system of the standard traits, which never sees the map otherwise ({@code
 * tilemap} does not depend on {@code ecs}). A cell is solid when its tile has the property {@link TileCollision#SOLID}
 * in the tileset ({@link Tileset#setCollision(int, TileCollision)}, or the Tiled tile property {@code collision}). The
 * world placement of the map, used only by collision, puts the bottom-left corner of the cell {@code (0, 0)} at an
 * origin in meters and gives each cell a square of a tile size in meters, {@code (0, 0)} and {@link #DEFAULT_TILE_SIZE}
 * (1 m) by default ({@link #setPlacement(double, double, double)}); rendering stays in pixels. The cell {@code (tx,
 * ty)} is the box centered on {@code (originX + (tx + 0.5) * tileSize, originY + (ty + 0.5) * tileSize)} of side {@code
 * tileSize}. {@link #query(Box, Box[])} writes one box per solid cell overlapping the area, rows from the bottom up and
 * each row from the left, with no merging; the area is clipped to the map, nothing outside it is solid. Since the query
 * reads the cells, every change by {@link #set(int, int, int)}, {@link #set(int, int, int, int)}, {@link #clear(int,
 * int)}, {@link #destroy(int, int)} and the auto-tiling changes the collision at once, for the next query. The
 * one-way platforms (REQ-MAP-009, ADR-0132), the cells whose
 * tile has the property {@link TileCollision#ONE_WAY}, are found apart, by {@link #queryPlatforms(Box, Box[])}, with
 * the same rules. The floor slopes (REQ-MAP-014, ADR-0240), the cells whose tile has the property {@link
 * TileCollision#SLOPE}, are found apart too, by {@link #querySlopes(Box, Slope[])}, each as its box with the surface
 * heights of its tile, swapped by the horizontal flip of the cell. The solid and the platform queries never find a
 * slope cell.
 * </p>
 *
 * <p>
 * Ownership (ADR-0028, decision 5): the map refers to its tileset by the id of a sprite sheet in a
 * {@link SheetGroup}, acquires its own handle on the group when it is created and releases it when it is closed, so
 * the images of the group stay cached while the map is open. The scene that creates or loads the map owns it and
 * closes it on exit (ADR-0021). {@link #close()} is idempotent; once closed, every call but {@link #close()} and
 * {@link #isClosed()} throws an {@link IllegalStateException}, on the map and its tileset.
 * </p>
 *
 * <p>
 * Threads: runtime thread only (ADR-0018). The map changes in the update phase only (REQ-LOOP-003) and is read, never
 * changed, by rendering (REQ-LOOP-006). The rule is documented, not checked by the map (ADR-0055 checks the caches
 * only); the constructor and {@link #close()} go through the group, which throws an {@link IllegalStateException} on
 * another thread than the owner of the image cache.
 * </p>
 *
 * @since 11.0.0
 */
public final class TileMap implements TileShapes
{
    /** Value of an empty cell, below every tile of the tileset. */
    public static final int EMPTY = -1;

    /** Default render margin: one tile on each side of the visible ones (ADR-0087). */
    public static final int DEFAULT_RENDER_MARGIN = 1;
    /** Default size of a tile in the world, in meters: 1 m per tile (ADR-0014, ADR-0028). */
    public static final double DEFAULT_TILE_SIZE = 1.0;
    /**
     * Largest number of tiles of a tileset: {@code 2^28}, the tiles fitting the low bits of a cell under its
     * orientation (ADR-0231).
     */
    public static final int MAX_TILES = 0x1000_0000;
    /**
     * Largest number of tiles a tileset file may ask for: {@code 2^20}, an image of 8192 &times; 8192 pixels in tiles
     * of 8, about 32 MB of properties. The readers of the Tiled, LDtk and engine tilesets refuse a file that gives a
     * larger number before they allocate the properties of its tiles (REQ-MAP-004).
     *
     * @since 11.0.0
     */
    public static final int MAX_FILE_TILES = 0x10_0000;
    /**
     * Largest number of cells of a map: {@code 2^26}, a map of 8192 &times; 8192 cells, 256 MB of cells (ADR-0462). A
     * loader refuses a file that gives a larger size before it allocates the cells.
     */
    public static final int MAX_CELLS = 0x400_0000;

    /** Error message of a closed map, shared with its tileset. */
    static final String ERROR_CLOSED = "Tile map closed";
    /** Name of a margin of the rendering, in the message of a check. */
    private static final String RENDER_MARGIN = "Render margin";
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";
    /** Separator of a width and a height in a message. */
    private static final String TIMES = "x";
    /** End of the detail of a message. */
    private static final String END = ")";

    /** Width in tiles. */
    private final int width;
    /** Height in tiles. */
    private final int height;
    /** Width of a tile, in pixels of the logical frame. */
    private final int tileWidth;
    /** Height of a tile, in pixels of the logical frame. */
    private final int tileHeight;
    /** Number of tiles of the tileset. */
    private final int tileCount;
    /**
     * Cells, row by row from the bottom row: {@link #EMPTY}, or a tile in bits {@code 0} to {@code 27} with its
     * orientation in bits {@code 28} to {@code 30}, so a non-empty cell is never negative.
     */
    private final int[] cells;
    /** The tileset, holding the map's handle on the sheet group. */
    private final Tileset tileset;
    /** The world placement of the map and its shape queries. */
    private final TileQueries queries;
    /** The neighbor masks and the auto-tiling visits of the map. */
    private final TileAutoTiling autoTiling;
    /** Tiles drawn around the visible ones on each side, at least {@code 0}. */
    private int renderMargin = DEFAULT_RENDER_MARGIN;
    /** Layer of the render commands. */
    private int layer;
    /** {@code true} once closed. */
    private boolean closed;
    /** Cached chunks of the map, {@code null} without them. */
    private TileMapChunks chunks;
    /** The normal map of the tileset, {@code null} for none. */
    private Image normalMap;
    /** The index map of the raster of the tileset image, {@code null} for none. */
    private IndexMap indexMap;
    /** The line palette of the raster, {@code null} for none. */
    private LinePalette linePalette;
    /** The tile-changed listeners: the chunks and the overviews of the map, then those of the game. */
    private final TileListeners listeners = new TileListeners();

    /**
     * Creates an empty map over a sheet of a group, and acquires a handle on the group for the map.
     *
     * @param group The sheet group holding the tileset (never {@code null}); the caller keeps its own handle and
     *            releases it on its own.
     * @param tileset The id of the tileset sheet in the group (never {@code null}), a grid sheet
     *            ({@link SpriteSheet#isGrid()}).
     * @param width The width in tiles (positive).
     * @param height The height in tiles (positive).
     * @throws IllegalArgumentException If an argument is {@code null}, a size is not positive,
     *             {@code width * height} exceeds {@link #MAX_CELLS}, the largest number of cells of one map, the
     *             tileset is a frame sheet (ADR-0237), or it has more than {@link #MAX_TILES} tiles; no handle is
     *             acquired then.
     * @throws IllegalStateException If the tileset is not in the group, if the group handle is released, or if called
     *             on another thread than the owner of the image cache; no handle is acquired then.
     */
    public TileMap(SheetGroup group, ResourceKey tileset, int width, int height)
    {
        super();

        Checks.notNull(group, "Sheet group");
        Checks.notNull(tileset, "Tileset");
        TileCells.checkMapSize(width, height);
        if (!group.has(tileset))
        {
            throw new IllegalStateException("Tileset not in the sheet group: " + tileset);
        }
        final SpriteSheet source = group.get(tileset);
        if (!source.isGrid())
        {
            throw new IllegalArgumentException("Frame sheet not a tileset: " + tileset);
        }
        TileCells.checkTileCount(source.getCellCount());
        this.width = width;
        this.height = height;
        cells = new int[width * height];
        Arrays.fill(cells, EMPTY);

        final SheetGroup handle = group.acquire();
        final SpriteSheet sheet = handle.get(tileset);
        tileWidth = sheet.getCellWidth();
        tileHeight = sheet.getCellHeight();
        tileCount = sheet.getCellCount();
        this.tileset = new Tileset(tileset, sheet, handle);
        queries = new TileQueries(cells, width, height, this.tileset);
        autoTiling = new TileAutoTiling(cells, width, height);
    }

    /**
     * Returns the width.
     *
     * @return The width in tiles, at least {@code 1}.
     * @throws IllegalStateException If the map is closed.
     */
    public int getWidth()
    {
        checkOpen();
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height in tiles, at least {@code 1}.
     * @throws IllegalStateException If the map is closed.
     */
    public int getHeight()
    {
        checkOpen();
        return height;
    }

    /**
     * Returns the width of a tile: the cell width of the tileset sheet.
     *
     * @return The tile width, in pixels of the logical frame, positive.
     * @throws IllegalStateException If the map is closed.
     */
    public int getTileWidth()
    {
        checkOpen();
        return tileWidth;
    }

    /**
     * Returns the height of a tile: the cell height of the tileset sheet.
     *
     * @return The tile height, in pixels of the logical frame, positive.
     * @throws IllegalStateException If the map is closed.
     */
    public int getTileHeight()
    {
        checkOpen();
        return tileHeight;
    }

    /**
     * Returns the tileset of the map.
     *
     * @return The tileset, owned by the map.
     * @throws IllegalStateException If the map is closed.
     */
    public Tileset getTileset()
    {
        checkOpen();
        return tileset;
    }

    /**
     * Returns the tile of a cell, whatever its orientation. Allocates nothing.
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @return The tile, or {@link #EMPTY}.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     * @throws IllegalStateException If the map is closed.
     */
    public int get(int tx, int ty)
    {
        checkOpen();
        return TileCells.tileOf(cells[index(tx, ty)]);
    }

    /**
     * Returns the orientation of the tile of a cell (REQ-MAP-012). Allocates nothing.
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @return The orientation, one of {@link TileOrientation}, {@link TileOrientation#NONE} for an empty cell.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public int getOrientation(int tx, int ty)
    {
        checkOpen();
        return TileCells.orientationOf(cells[index(tx, ty)]);
    }

    /**
     * Tells whether a cell is empty. Allocates nothing.
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @return {@code true} if the cell is {@link #EMPTY}.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     * @throws IllegalStateException If the map is closed.
     */
    public boolean isEmpty(int tx, int ty)
    {
        checkOpen();
        return cells[index(tx, ty)] == EMPTY;
    }

    /**
     * Sets the tile of a cell upright, in the update phase: like {@link #set(int, int, int, int)} with
     * {@link TileOrientation#NONE}, so a cell holding the same tile turned is changed. Allocates nothing.
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @param tile The tile, from {@code 0} to {@link Tileset#getTileCount()} minus {@code 1}, or {@link #EMPTY}, which
     *            empties the cell like {@link #clear(int, int)}.
     * @throws IndexOutOfBoundsException If the cell is outside the map; nothing is changed.
     * @throws IllegalArgumentException If the tile is neither {@link #EMPTY} nor a tile of the tileset; nothing is
     *             changed.
     * @throws IllegalStateException If the map is closed, or if called from a tile-changed listener; nothing is
     *             changed.
     */
    public void set(int tx, int ty, int tile)
    {
        set(tx, ty, tile, TileOrientation.NONE);
    }

    /**
     * Sets the tile of a cell and its orientation, in the update phase (REQ-MAP-012, ADR-0229). A change of the
     * orientation alone is a change of the cell: its chunk is baked again and the tile-changed listeners receive the
     * same old and new tile; a call that leaves the tile and the orientation as they were reports nothing. The
     * arguments are checked in order: the cell, the tile, the orientation. Allocates nothing.
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @param tile The tile, from {@code 0} to {@link Tileset#getTileCount()} minus {@code 1}, or {@link #EMPTY}, which
     *            empties the cell like {@link #clear(int, int)}.
     * @param orientation The orientation of the tile, one of {@link TileOrientation} ({@code 0} to {@code 7});
     *            {@link TileOrientation#NONE} with {@link #EMPTY}.
     * @throws IndexOutOfBoundsException If the cell is outside the map; nothing is changed.
     * @throws IllegalArgumentException If the tile is neither {@link #EMPTY} nor a tile of the tileset, the orientation
     *             is outside {@code [0, 7]}, an orientation other than {@link TileOrientation#NONE} is given with
     *             {@link #EMPTY}, or an orientation with {@link TileOrientation#FLIP_DIAGONAL} is given on a map whose
     *             tiles are not square; nothing is changed.
     * @throws IllegalStateException If the map is closed, or if called from a tile-changed listener; nothing is
     *             changed.
     * @since 11.0.0
     */
    public void set(int tx, int ty, int tile, int orientation)
    {
        checkChange();
        final int index = index(tx, ty);
        TileCells.checkTile(tile, tileCount);
        TileCells.checkOrientation(tile, orientation, tileWidth, tileHeight);
        change(listeners.get(), tx, ty, index, TileCells.cellOf(tile, orientation));
    }

    /**
     * Empties a cell, in the update phase. Allocates nothing.
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @throws IndexOutOfBoundsException If the cell is outside the map; nothing is changed.
     * @throws IllegalStateException If the map is closed, or if called from a tile-changed listener; nothing is
     *             changed.
     */
    public void clear(int tx, int ty)
    {
        checkChange();
        change(listeners.get(), tx, ty, index(tx, ty), EMPTY);
    }

    /**
     * Destroys the tile of a cell, in the update phase: empties the cell, then re-evaluates its non-empty neighbors
     * among the 8 with the auto-tiling rules of the tileset (REQ-MAP-006, ADR-0089). An empty cell is left as it is,
     * and its neighbors too.
     *
     * <p>
     * The neighbors inside the map are visited in a fixed order: north ({@code ty + 1}), north-east, east, south-east,
     * south, south-west, west, north-west. For each non-empty one, its neighbor mask is computed (bit {@code 0} north
     * then clockwise, a bit set for a neighbor that is not empty or is outside the map) and the first rule that
     * matches ({@link AutoTileRules#match(int)}) gives its new tile; without a match it is unchanged. With rules of
     * terrains, the mask and the rule are those of the terrain of the neighbor, the destroyed cell, empty, joining no
     * terrain, and a neighbor of no terrain is unchanged (REQ-MAP-018, ADR-0318). A neighbor that holds a variant of
     * the tile of its rule keeps its tile, set upright. The listeners receive the destroyed cell first, then each
     * neighbor that changed, in the order of the visit. The re-evaluation does not cascade beyond the 8 neighbors.
     * Allocates nothing.
     * </p>
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @throws IndexOutOfBoundsException If the cell is outside the map; nothing is changed.
     * @throws IllegalStateException If the map is closed, or if called from a tile-changed listener; nothing is
     *             changed.
     */
    public void destroy(int tx, int ty)
    {
        checkChange();
        final int index = index(tx, ty);
        if (cells[index] != EMPTY)
        {
            final TileChangedListener[] current = listeners.get();
            final AutoTileRules rules = tileset.getRules();
            change(current, tx, ty, index, EMPTY);
            autoTiling.destroyed(this, current, rules, tx, ty);
        }
    }

    /**
     * Auto-tiles the whole map, in the update phase: like {@link #autoTile(int, int, int, int)} over every cell
     * (REQ-MAP-016, ADR-0272, ADR-0275). Allocates nothing.
     *
     * @throws IllegalStateException If the map is closed, or if called from a tile-changed listener; nothing is
     *             changed.
     * @since 11.0.0
     */
    public void autoTile()
    {
        checkChange();
        autoTiling.autoTile(this, listeners.get(), tileset.getRules(), 0, 0, width, height);
    }

    /**
     * Auto-tiles an area of the map, in the update phase (REQ-MAP-016, ADR-0272, ADR-0275): every non-empty cell of
     * the area takes the tile of the first auto-tiling rule of the tileset ({@link Tileset#getAutoTileRules()}) that
     * matches its neighbors, upright; a cell without a match keeps its tile, and empty cells stay empty. With rules of
     * terrains, every cell of a terrain takes the tile of the first rule of its terrain that matches its neighbors of
     * the terrains it joins, and a cell of no terrain is left as it is (REQ-MAP-018, ADR-0318).
     *
     * <p>
     * The area is its bottom-left cell and its size, clipped to the map. The neighbors of a cell are the mask of
     * {@link #destroy(int, int)}: bit {@code 0} north then clockwise, a bit set for a neighbor that is not empty or is
     * outside the map, the neighbors outside the area read as they are. A rule never empties a cell, so the masks do
     * not change during the call and the result does not depend on the order of the cells (a rule of a terrain never
     * changes the terrain of a cell either); the cells are visited by rows from the bottom one, each from the left, and
     * the listeners receive each real change in that order. A cell whose tile is the one of its rule, or a variant of
     * it, is left as it is, its orientation included, and reports nothing; so a map whose cells already follow the
     * rules is unchanged. Every change goes through the path of {@link #set(int, int, int)}:
     * the collision at once, the chunks baked again, the listeners told. A tileset without rules
     * ({@link AutoTileRules#NONE}) changes nothing. The rules and the listeners are read once at the start of the call;
     * an exception of the listener propagates, the map left as changed so far. Allocates nothing.
     * </p>
     *
     * @param tx The horizontal tile coordinate of the bottom-left cell of the area (any value, clipped to the map).
     * @param ty The vertical tile coordinate of the bottom-left cell of the area (any value, clipped to the map).
     * @param width The width of the area in tiles (positive).
     * @param height The height of the area in tiles (positive).
     * @throws IllegalArgumentException If a size is not positive; nothing is changed.
     * @throws IndexOutOfBoundsException If the area does not overlap the map; nothing is changed.
     * @throws IllegalStateException If the map is closed, or if called from a tile-changed listener; nothing is
     *             changed.
     * @since 11.0.0
     */
    public void autoTile(int tx, int ty, int width, int height)
    {
        checkChange();
        autoTiling.checkArea(tx, ty, width, height);
        autoTiling.autoTile(this, listeners.get(), tileset.getRules(), tx, ty, width, height);
    }

    /**
     * Places a tile in a cell with its neighbors, in the update phase: the reverse of {@link #destroy(int, int)}
     * (REQ-MAP-016, ADR-0272, ADR-0275).
     *
     * <p>
     * The cell takes, upright as {@link #set(int, int, int)} sets it, the tile of the first auto-tiling rule of the
     * tileset that matches its neighbors, or the given tile without a match or when the given tile is a variant of the
     * tile of the rule, in one change reported once; with rules of terrains, the rule of the terrain of the given tile,
     * a tile of no terrain placed as given (REQ-MAP-018, ADR-0318). Then its non-empty neighbors among the 8 are
     * re-evaluated in the order of {@link #destroy(int, int)}, north ({@code ty + 1}) then clockwise: each takes the
     * tile of its rule upright, and one without a match, or whose tile is the one of its rule or a variant of it, is
     * left as it is, its orientation included. The listeners receive the cell first, then
     * each neighbor that changed, in the order of the visit. Every change goes through the path of
     * {@link #set(int, int, int)}. Without rules ({@link AutoTileRules#NONE}) it is {@link #set(int, int, int)}. The
     * rules and the listeners are read once at the start of the call; an exception of the listener propagates, the
     * place stopping before its remaining neighbors. Allocates nothing.
     * </p>
     *
     * @param tx The horizontal tile coordinate, from {@code 0} on the left.
     * @param ty The vertical tile coordinate, from {@code 0} at the bottom.
     * @param tile The tile, from {@code 0} to {@link Tileset#getTileCount()} minus {@code 1}; {@link #EMPTY} is
     *            refused ({@link #destroy(int, int)} empties a cell).
     * @throws IndexOutOfBoundsException If the cell is outside the map; nothing is changed.
     * @throws IllegalArgumentException If the tile is not a tile of the tileset; nothing is changed.
     * @throws IllegalStateException If the map is closed, or if called from a tile-changed listener; nothing is
     *             changed.
     * @since 11.0.0
     */
    public void place(int tx, int ty, int tile)
    {
        checkChange();
        index(tx, ty);
        if (tile == EMPTY)
        {
            throw new IllegalArgumentException("Empty tile placed, destroy the cell instead");
        }
        TileCells.checkTile(tile, tileCount);
        autoTiling.place(this, listeners.get(), tileset.getRules(), tx, ty, tile);
    }

    /**
     * Adds a listener of the changes of the cells, called synchronously on each real change, after the listeners added
     * before it, by {@link #set(int, int, int)}, {@link #set(int, int, int, int)}, {@link #clear(int, int)},
     * {@link #destroy(int, int)}, {@link #autoTile(int, int, int, int)}, {@link #autoTile()} and
     * {@link #place(int, int, int)} (REQ-MAP-007, ADR-0018, ADR-0155, ADR-0462), a change of the orientation alone
     * included. A map has any number of listeners: the rules of a game, its passability, its network replication, an
     * editor. Added during a notification, it receives the changes of the next call that changes the map.
     *
     * @param listener The listener (never {@code null}), not added to this map yet.
     * @throws IllegalArgumentException If the listener is {@code null} or already added to this map.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void addTileChangedListener(TileChangedListener listener)
    {
        checkOpen();
        listeners.addLast(listener);
    }

    /**
     * Removes a listener of the changes of the cells. Removed during a notification, it still receives the other
     * changes of the call that changes the map, and none after it. Closing the map removes its listeners.
     *
     * @param listener The listener, the instance added to this map.
     * @throws IllegalArgumentException If the listener was not added to this map, {@code null} included.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void removeTileChangedListener(TileChangedListener listener)
    {
        checkOpen();
        listeners.remove(listener);
    }

    /**
     * Returns the render margin.
     *
     * @return The number of tiles drawn around the visible ones on each side, {@link #DEFAULT_RENDER_MARGIN} by
     *         default.
     * @throws IllegalStateException If the map is closed.
     */
    public int getRenderMargin()
    {
        checkOpen();
        return renderMargin;
    }

    /**
     * Sets the render margin, in the update phase: the number of tiles drawn around the visible ones on each side,
     * clamped to the map, for example to cover a camera shake or a scroll by a fraction of a tile between two frames.
     *
     * @param tiles The margin in tiles (at least {@code 0}; {@code 0} draws only the tiles that intersect the
     *            rectangle).
     * @throws IllegalArgumentException If {@code tiles} is negative; nothing is changed.
     * @throws IllegalStateException If the map is closed.
     */
    public void setRenderMargin(int tiles)
    {
        checkOpen();
        Checks.notNegative(tiles, RENDER_MARGIN);
        renderMargin = tiles;
    }

    /**
     * Returns the layer of the render commands.
     *
     * @return The layer, {@code 0} by default.
     * @throws IllegalStateException If the map is closed.
     */
    public int getLayer()
    {
        checkOpen();
        return layer;
    }

    /**
     * Sets the layer of the render commands, in the update phase: entries are presented by ascending layer, then
     * submission order (see {@link CommandBuffer#layer(int)}).
     *
     * @param layer The layer (any value).
     * @throws IllegalStateException If the map is closed.
     */
    public void setLayer(int layer)
    {
        checkOpen();
        this.layer = layer;
    }

    /**
     * Returns the normal map of the tileset.
     *
     * @return The image of the normals, owned by its acquirer, or {@code null} for none, the default.
     * @throws IllegalStateException If the map is closed.
     */
    public Image getNormalMap()
    {
        checkOpen();
        return normalMap;
    }

    /**
     * Sets the normal map of the tileset, written on every tile entry: tangent-space normals as the file convention
     * of the lights (red to the right, green up, blue toward the viewer), of the size of the tileset image, so that a
     * tile is read at the cell of its colors. The map releases nothing. The chunks of the map, if any, are baked again
     * at the next frame that shows them.
     *
     * @param normalMap The image of the normals, or {@code null} for none.
     * @throws IllegalArgumentException If the image is not of the size of the tileset image, or not at its place in its
     *             texture (a packed tileset takes a normal map packed at the same place, ADR-0228); nothing is changed.
     * @throws IllegalStateException If the map is closed or the image is released; nothing is changed.
     */
    public void setNormalMap(Image normalMap)
    {
        checkOpen();
        if (normalMap != null)
        {
            final Image own = tileset.getSheet().getImage();
            final int normalWidth = normalMap.getWidth();
            final int normalHeight = normalMap.getHeight();
            if (normalWidth != own.getWidth() || normalHeight != own.getHeight())
            {
                throw new IllegalArgumentException("Normal map not of the size of the tileset "
                                                   + tileset.getId()
                                                   + ": "
                                                   + normalWidth
                                                   + TIMES
                                                   + normalHeight);
            }
            if (normalMap.getTextureX() != own.getTextureX() || normalMap.getTextureY() != own.getTextureY())
            {
                throw new IllegalArgumentException("Normal map not at the place of the tileset in its texture "
                                                   + tileset.getId());
            }
        }
        this.normalMap = normalMap;
        if (chunks != null)
        {
            chunks.invalidateAll();
        }
    }

    /**
     * Returns the index map of the raster.
     *
     * @return The index map of the tileset image, owned by the code that baked it, or {@code null} for none, the
     *         default.
     * @throws IllegalStateException If the map is closed.
     */
    public IndexMap getIndexMap()
    {
        checkOpen();
        return indexMap;
    }

    /**
     * Returns the line palette of the raster.
     *
     * @return The line palette, owned by the code that created it, or {@code null} for none, the default.
     * @throws IllegalStateException If the map is closed.
     */
    public LinePalette getLinePalette()
    {
        checkOpen();
        return linePalette;
    }

    /**
     * Sets the raster written on every tile entry (ADR-0245, ADR-0249, REQ-RASTER-004): the map is then drawn with a
     * palette per line of the logical frame, each pixel whose color is a source color of the palette taking the color
     * the line palette holds for the frame line it is drawn on. The index map is the one of the tileset image
     * ({@link com.b3dgs.lionengine.graphics.ImageCache#bakeIndexMap(Image,
     * com.b3dgs.lionengine.graphics.RasterPalette)}); the line palette is resolved from a
     * {@link com.b3dgs.lionengine.graphics.LineProgram} by its owner, once per frame. The map releases nothing. The
     * chunks of the map, if any, are baked again at the next frame that shows them when the index map changes; a
     * change of the line palette alone bakes nothing.
     *
     * @param indexMap The index map, or {@code null} with a {@code null} line palette for no raster.
     * @param linePalette The line palette, or {@code null} with a {@code null} index map for no raster.
     * @throws IllegalArgumentException If only one of the two is {@code null}, if the index map is not of the size of
     *             the tileset image or not at its place in its texture, or if it does not have as many colors as the
     *             line palette; nothing is changed.
     * @throws IllegalStateException If the map is closed, the index map is released or the line palette is closed;
     *             nothing is changed.
     */
    public void setRaster(IndexMap indexMap, LinePalette linePalette)
    {
        checkOpen();
        if (indexMap != null || linePalette != null)
        {
            RasterCheck.check(tileset, indexMap, linePalette);
        }
        final boolean changed = this.indexMap != indexMap;
        this.indexMap = indexMap;
        this.linePalette = linePalette;
        if (changed && chunks != null)
        {
            chunks.invalidateAll();
        }
    }

    /**
     * Adds the render commands of the tiles that intersect a visible rectangle of the map, plus the render margin, in
     * the render phase. Each non-empty cell of the range adds one entry: the texture of the tileset image, the source
     * rectangle of its sheet cell, its normal map if any, the position of its top-left corner relative to the current
     * viewport of the buffer, Y down, and the layer {@link #getLayer()}; empty cells and cells outside the map add
     * nothing. The source rectangle of an animated tile is the cell of its current frame (ADR-0236). The entries are
     * added from the top row of the range down, each row from the left. Reads the map and never changes it; the cost
     * depends on the rectangle and the margin only; allocates nothing unless the buffer grows (ADR-0019).
     *
     * <p>
     * An upright cell keeps the default pivot, scale and rotation of the buffer. An oriented cell (REQ-MAP-012,
     * ADR-0231) is turned about the center of its tile: its pivot is the center of the source rectangle, its position
     * the center of the cell on screen, and its scale and rotation, scaled first, then rotated counter-clockwise on
     * screen, are by orientation: {@link TileOrientation#FLIP_HORIZONTAL} {@code (-1, 1)}, {@code 0} degrees;
     * {@link TileOrientation#FLIP_VERTICAL} {@code (1, -1)}, {@code 0}; {@link TileOrientation#ROTATE_180}
     * {@code (-1, -1)}, {@code 0}; {@link TileOrientation#FLIP_DIAGONAL} {@code (-1, 1)}, {@code 90};
     * {@link TileOrientation#ROTATE_270} {@code (1, 1)}, {@code 270}; {@link TileOrientation#ROTATE_90}
     * {@code (1, 1)}, {@code 90}; all three flips {@code (-1, 1)}, {@code 270}. The backend turns the normals of the
     * entry with it (ADR-0223).
     * </p>
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param x The left edge of the visible rectangle, in map pixels from the left edge of the map (any value).
     * @param y The bottom edge of the visible rectangle, in map pixels from the bottom edge of the map, Y up (any
     *            value).
     * @param width The width of the visible rectangle in pixels, usually the viewport width (positive).
     * @param height The height of the visible rectangle in pixels, usually the viewport height (positive).
     * @throws IllegalArgumentException If {@code commands} is {@code null} or a size is not positive; nothing is
     *             added.
     * @throws IllegalStateException If the map is closed, or if its normal map or the index map of its raster is
     *             released or its line palette closed; nothing is added.
     */
    public void render(CommandBuffer commands, int x, int y, int width, int height)
    {
        render(commands, x, y, width, height, 0, 0);
    }

    /**
     * Adds the render commands of the tiles of a visible rectangle of the map and of a margin of pixels around it, for
     * a view that is turned: its corners show places outside the rectangle (ADR-0557, REQ-CAM-012). Every tile is
     * placed as {@link #render(CommandBuffer, int, int, int, int)} places it, those of the margin outside the
     * rectangle; the margins are those of the view of the camera ({@code CameraView.getMarginX()} and {@code
     * getMarginY()}), {@code 0} when it is not turned.
     *
     * @param commands The command buffer of the frame (never {@code null}).
     * @param x The left edge of the visible rectangle, in map pixels from the left edge of the map (any value).
     * @param y The bottom edge of the visible rectangle, in map pixels from the bottom edge of the map, Y up (any
     *            value).
     * @param width The width of the visible rectangle in pixels, usually the viewport width (positive).
     * @param height The height of the visible rectangle in pixels, usually the viewport height (positive).
     * @param marginX The pixels also covered on the left and on the right of the rectangle, zero or positive.
     * @param marginY The pixels also covered under and over the rectangle, zero or positive.
     * @throws IllegalArgumentException If {@code commands} is {@code null}, a size is not positive or a margin is
     *             negative; nothing is added.
     * @throws IllegalStateException If the map is closed, or if its normal map or the index map of its raster is
     *             released or its line palette closed; nothing is added.
     */
    public void render(CommandBuffer commands, int x, int y, int width, int height, int marginX, int marginY)
    {
        checkOpen();
        Checks.notNull(commands, "Commands");
        Checks.positive(width, "Render width");
        Checks.positive(height, "Render height");
        Checks.notNegative(marginX, RENDER_MARGIN);
        Checks.notNegative(marginY, RENDER_MARGIN);
        final long left = (long) x - marginX;
        final long bottom = (long) y - marginY;
        final int firstColumn = (int) TileCells.firstTile(left, tileWidth, renderMargin);
        final long lastColumn = TileCells.lastTile(left, width + 2L * marginX, tileWidth, renderMargin, this.width);
        final int firstRow = (int) TileCells.firstTile(bottom, tileHeight, renderMargin);
        final long lastRow = TileCells.lastTile(bottom, height + 2L * marginY, tileHeight, renderMargin, this.height);
        if (firstColumn <= lastColumn && firstRow <= lastRow)
        {
            final long top = (long) y + height;
            for (int ty = (int) lastRow; ty >= firstRow; ty--)
            {
                final long rowTop = top - (ty + 1L) * tileHeight;
                renderRow(commands, ty, firstColumn, (int) lastColumn, x, rowTop);
            }
        }
    }

    /**
     * Advances the animations of the tiles of the tileset by a step of game time, in the update phase (REQ-MAP-013,
     * REQ-ANIM-003, ADR-0236): the step of the loop, scaled by its time scale, zero while the game is paused. Every
     * cell of an animated tile shows the frame reached from the next rendering on; the cells, the collision and the
     * listener are unchanged. Allocates nothing.
     *
     * @param stepSeconds The step, in seconds of game time (zero or positive and finite; zero changes nothing).
     * @throws IllegalArgumentException If the step is negative, infinite or not a number; nothing is changed.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void update(double stepSeconds)
    {
        checkOpen();
        tileset.update(stepSeconds);
    }

    /**
     * Sets the world placement of the map, used only by collision (ADR-0028, decision 1): the bottom-left corner of the
     * cell {@code (0, 0)} at {@code (originX, originY)} and each cell a square of side {@code tileSize}, all in meters.
     * The next query uses it. Allocates nothing.
     *
     * @param originX The horizontal world coordinate of the left edge of the map, in meters (finite).
     * @param originY The vertical world coordinate of the bottom edge of the map, in meters (finite).
     * @param tileSize The side of a cell in the world, in meters (positive and finite).
     * @throws IllegalArgumentException If a value is not finite, the tile size is not positive, or the right or top
     *             edge of the map ({@code originX + width * tileSize}, {@code originY + height * tileSize}) is not
     *             finite; nothing is changed.
     * @throws IllegalStateException If the map is closed.
     */
    public void setPlacement(double originX, double originY, double tileSize)
    {
        checkOpen();
        queries.setPlacement(originX, originY, tileSize);
    }

    /**
     * Returns the horizontal world coordinate of the left edge of the map.
     *
     * @return The coordinate, in meters, {@code 0} by default.
     * @throws IllegalStateException If the map is closed.
     */
    public double getOriginX()
    {
        checkOpen();
        return queries.getOriginX();
    }

    /**
     * Returns the vertical world coordinate of the bottom edge of the map.
     *
     * @return The coordinate, in meters, {@code 0} by default.
     * @throws IllegalStateException If the map is closed.
     */
    public double getOriginY()
    {
        checkOpen();
        return queries.getOriginY();
    }

    /**
     * Returns the side of a cell in the world, used only by collision; {@link #getTileWidth()} and
     * {@link #getTileHeight()} give the size in pixels for rendering.
     *
     * @return The tile size, in meters, positive, {@link #DEFAULT_TILE_SIZE} by default.
     * @throws IllegalStateException If the map is closed.
     */
    public double getTileSize()
    {
        checkOpen();
        return queries.getTileSize();
    }

    /**
     * Finds the solid cells overlapping an area (REQ-MAP-008, ADR-0090): the cells whose tile has the property
     * {@link TileCollision#SOLID}, each as its full box in the world placement of the map.
     *
     * <p>
     * A cell is found when its box overlaps the area by the strict test of {@link Box#overlaps(Box)}, the box being
     * computed as {@link Box} computes it: a cell that only touches the area by an edge or a corner is not found. The
     * found cells are written row by row from the bottom row up, each row from the left, one box per cell (adjacent
     * solid cells are not merged), into the first {@code min(count, results.length)} boxes of {@code results}; the
     * others are left unchanged. The area is clipped to the map: the part outside the map finds nothing. The cost
     * depends on the number of cells of the clipped area, never on the size of the map; nothing is allocated, and
     * neither the area nor the results are kept. The map is not changed; the query may run from the tile-changed
     * listener.
     * </p>
     *
     * @param area The queried area, in world meters, read only and not kept.
     * @param results The boxes receiving the found cells, none {@code null} up to the written count, not kept.
     * @return The number of solid cells overlapping the area, possibly greater than {@code results.length}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the map is closed (checked first).
     */
    @Override
    public int query(Box area, Box[] results)
    {
        checkOpen();
        return queries.query(area, results, TileCollision.SOLID);
    }

    /**
     * Finds the one-way platform cells overlapping an area (REQ-MAP-009, ADR-0132): the cells whose tile has the
     * property {@link TileCollision#ONE_WAY}, each as its full box in the world placement of the map, by the rules of
     * {@link #query(Box, Box[])}: the strict overlap test, rows from the bottom up and each row from the left, one box
     * per cell, the area clipped to the map, nothing allocated. The collision system of the standard traits decides
     * that an object lands on a platform only when falling onto its top.
     *
     * @param area The queried area, in world meters, read only and not kept.
     * @param results The boxes receiving the found cells, none {@code null} up to the written count, not kept.
     * @return The number of platform cells overlapping the area, possibly greater than {@code results.length}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the map is closed (checked first).
     * @since 11.0.0
     */
    @Override
    public int queryPlatforms(Box area, Box[] results)
    {
        checkOpen();
        return queries.query(area, results, TileCollision.ONE_WAY);
    }

    /**
     * Finds the slope cells overlapping an area (REQ-MAP-014, ADR-0229, ADR-0240): the cells whose tile has the
     * property {@link TileCollision#SLOPE}, each as a {@link Slope}: the full box of the cell in the world placement of
     * the map, with the heights of its tile ({@link Tileset#setSlope(int, double, double)}), swapped when the cell has
     * the horizontal flip ({@link TileOrientation#FLIP_HORIZONTAL}); the vertical and the diagonal bits do not change a
     * slope, which stays a floor. The rules are those of {@link #query(Box, Box[])}: a cell is found when its box
     * overlaps the area by the strict test, wherever its surface is; rows from the bottom up and each row from the
     * left, one slope per cell, into the first {@code min(count, results.length)} slopes of {@code results}, the others
     * left unchanged; the area clipped to the map; nothing allocated. A slope tile drawn by an animation keeps the
     * slope of the tile placed in the cell. The collision system of the standard traits decides how a mover meets the
     * surface.
     *
     * @param area The queried area, in world meters, read only and not kept.
     * @param results The slopes receiving the found cells, none {@code null} up to the written count, not kept.
     * @return The number of slope cells overlapping the area, possibly greater than {@code results.length}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the map is closed (checked first).
     * @since 11.0.0
     */
    @Override
    public int querySlopes(Box area, Slope[] results)
    {
        checkOpen();
        return queries.querySlopes(area, results);
    }

    /**
     * Finds the sided cells overlapping an area (REQ-MAP-021, ADR-0424): the cells whose tile has solid sides
     * ({@link Tileset#setSides(int, int)}), each as a {@link SidedBox}: the full box of the cell in the world placement
     * of the map, with the sides of its tile, the left and the right swapped when the cell has the horizontal flip
     * ({@link TileOrientation#FLIP_HORIZONTAL}); the vertical and the diagonal bits do not change them. The rules are
     * those of {@link #query(Box, Box[])}: the strict overlap test, rows from the bottom up and each row from the left,
     * one box per cell, into the first {@code min(count, results.length)} boxes of {@code results}, the others left
     * unchanged; the area clipped to the map; nothing allocated. The solid and one-way cells are not found here: their
     * sides are fixed, found by {@link #query(Box, Box[])} and {@link #queryPlatforms(Box, Box[])}. The collision
     * system of the standard traits blocks a mover crossing a solid side from outside.
     *
     * @param area The queried area, in world meters, read only and not kept.
     * @param results The sided boxes receiving the found cells, none {@code null} up to the written count, not kept.
     * @return The number of sided cells overlapping the area, possibly greater than {@code results.length}.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws IllegalStateException If the map is closed (checked first).
     * @since 11.0.0
     */
    @Override
    public int querySides(Box area, SidedBox[] results)
    {
        checkOpen();
        return queries.querySides(area, results);
    }

    /**
     * Tells whether the map is closed.
     *
     * @return {@code true} once {@link #close()} succeeded.
     */
    public boolean isClosed()
    {
        return closed;
    }

    /**
     * Closes the map: releases its handle on the sheet group of its tileset, whose last release releases the images of
     * the group. Idempotent: a second call has no effect. Called by the scene that owns the map, on exit.
     *
     * @throws IllegalStateException If called on another thread than the owner of the image cache, or from the
     *             tile-changed listener; the map stays open then, with its chunks.
     */
    public void close()
    {
        if (!closed)
        {
            listeners.checkNotDispatching();
            tileset.checkReleasable();
            if (chunks != null)
            {
                chunks.close();
            }
            tileset.release();
            listeners.clear();
            closed = true;
        }
    }

    /**
     * Attaches or detaches the cached chunks of the map, told of each changed cell as a listener, of a change of the
     * normal map or the index map, and closed with the map (ADR-0158).
     *
     * @param chunks The chunks, {@code null} to detach them.
     * @throws IllegalStateException If the map is closed, or chunks are given while the map already has some.
     */
    void setChunks(TileMapChunks chunks)
    {
        if (chunks != null)
        {
            checkOpen();
            if (this.chunks != null)
            {
                throw new IllegalStateException("Tile map already has chunks");
            }
            listeners.addFirst(chunks.getListener());
        }
        else if (this.chunks != null)
        {
            listeners.remove(this.chunks.getListener());
        }
        this.chunks = chunks;
    }

    /**
     * Returns the listeners of the map, for its overviews, called before those of the game (REQ-MAP-017, ADR-0282).
     *
     * @return The listeners, empty once the map is closed.
     */
    TileListeners getListeners()
    {
        return listeners;
    }

    /**
     * Returns the queries of the map, for its marks.
     *
     * @return The queries, over the placement of the map.
     */
    TileQueries getQueries()
    {
        return queries;
    }

    /**
     * Returns the cells, shared and not copied, for the renderer, the loaders and the tests of the module: row by row
     * from the bottom row, the cell {@code (tx, ty)} at {@code ty * width + tx}.
     *
     * @return The cells of the map.
     */
    int[] getCells()
    {
        return cells;
    }

    /**
     * Returns the neighbor mask of a cell: bit {@code 0} north then clockwise, a bit set for each neighbor that is not
     * empty or is outside the map (ADR-0032).
     *
     * @param tx The horizontal tile coordinate, inside the map.
     * @param ty The vertical tile coordinate, inside the map.
     * @return The mask, in {@code [0, 255]}.
     */
    int getNeighbors(int tx, int ty)
    {
        return autoTiling.getNeighbors(tx, ty);
    }

    /**
     * Changes a cell and notifies the listeners if the tile or the orientation differs.
     *
     * @param current The listeners to notify, taken once at the start of the call that changes the map.
     * @param tx The horizontal tile coordinate.
     * @param ty The vertical tile coordinate.
     * @param index The index of the cell.
     * @param cell The new value of the cell, checked: an upright tile is its own value.
     */
    void change(TileChangedListener[] current, int tx, int ty, int index, int cell)
    {
        final int old = cells[index];
        if (old != cell)
        {
            cells[index] = cell;
            if (current.length > 0)
            {
                listeners.dispatch(current, tx, ty, TileCells.tileOf(old), TileCells.tileOf(cell));
            }
        }
    }

    /**
     * Adds the render commands of the non-empty cells of a part of a row, an animated tile drawn as its current frame.
     *
     * @param commands The command buffer of the frame.
     * @param ty The row.
     * @param firstColumn The first column, in the map.
     * @param lastColumn The last column, in the map.
     * @param x The left edge of the visible rectangle, in map pixels.
     * @param screenY The vertical position of the top edge of the row, relative to the viewport, Y down.
     */
    void renderRow(CommandBuffer commands, int ty, int firstColumn, int lastColumn, int x, long screenY)
    {
        final SpriteSheet sheet = tileset.getSheet();
        final int texture = sheet.getImage().getTexture();
        final int normal = normalMap == null ? CommandBuffer.NO_NORMAL_MAP : normalMap.getTexture();
        final int slots = indexMap == null ? CommandBuffer.NO_RASTER : indexMap.getHandle();
        final int colors = linePalette == null ? CommandBuffer.NO_RASTER : linePalette.getHandle();
        final int[] frames = tileset.getFrames();
        final int base = ty * width;
        for (int tx = firstColumn; tx <= lastColumn; tx++)
        {
            final int cell = cells[base + tx];
            if (cell != EMPTY)
            {
                final int tile = frames[cell & TileCells.TILE_MASK];
                final long screenX = (long) tx * tileWidth - x;
                commands.add(texture, sheet.getCellX(tile), sheet.getCellY(tile), tileWidth, tileHeight)
                        .position((float) screenX, (float) screenY)
                        .layer(layer)
                        .normalMap(normal)
                        .raster(slots, colors);
                if (cell > TileCells.TILE_MASK)
                {
                    final int orientation = cell >>> TileCells.ORIENTATION_SHIFT;
                    TileCells.orient(commands, orientation, screenX, screenY, tileWidth, tileHeight);
                }
            }
        }
    }

    /**
     * Adds the render command of a non-empty cell at a place, for a {@link TileLayoutView}: the entry
     * {@link #renderRow} adds, in a given layer.
     *
     * @param commands The command buffer of the frame.
     * @param index The index of the cell, not empty.
     * @param screenX The horizontal position of the left edge of the tile, relative to the viewport.
     * @param screenY The vertical position of the top edge of the tile, relative to the viewport, Y down.
     * @param entryLayer The layer of the entry.
     */
    void renderCell(CommandBuffer commands, int index, long screenX, long screenY, int entryLayer)
    {
        final SpriteSheet sheet = tileset.getSheet();
        final int cell = cells[index];
        final int tile = tileset.getFrames()[cell & TileCells.TILE_MASK];
        final int normal = normalMap == null ? CommandBuffer.NO_NORMAL_MAP : normalMap.getTexture();
        final int slots = indexMap == null ? CommandBuffer.NO_RASTER : indexMap.getHandle();
        final int colors = linePalette == null ? CommandBuffer.NO_RASTER : linePalette.getHandle();
        commands.add(sheet.getImage().getTexture(), sheet.getCellX(tile), sheet.getCellY(tile), tileWidth, tileHeight)
                .position((float) screenX, (float) screenY)
                .layer(entryLayer)
                .normalMap(normal)
                .raster(slots, colors);
        if (cell > TileCells.TILE_MASK)
        {
            TileCells.orient(commands, cell >>> TileCells.ORIENTATION_SHIFT, screenX, screenY, tileWidth, tileHeight);
        }
    }

    /**
     * Returns the index of a cell in the cell array.
     *
     * @param tx The horizontal tile coordinate.
     * @param ty The vertical tile coordinate.
     * @return The index of the cell, {@code ty * width + tx}.
     * @throws IndexOutOfBoundsException If the cell is outside the map.
     */
    private int index(int tx, int ty)
    {
        if (tx < 0 || tx >= width || ty < 0 || ty >= height)
        {
            throw new IndexOutOfBoundsException("Cell outside the map: "
                                                + tx
                                                + SEPARATOR
                                                + ty
                                                + " (size "
                                                + width
                                                + TIMES
                                                + height
                                                + END);
        }
        return ty * width + tx;
    }

    /**
     * Checks that the map can change: open, and not inside a listener.
     *
     * @throws IllegalStateException If the map is closed or a listener is being called.
     */
    private void checkChange()
    {
        checkOpen();
        listeners.checkNotDispatching();
    }

    /**
     * Checks that the map is open.
     *
     * @throws IllegalStateException If the map is closed.
     */
    private void checkOpen()
    {
        if (closed)
        {
            throw new IllegalStateException(ERROR_CLOSED);
        }
    }
}
