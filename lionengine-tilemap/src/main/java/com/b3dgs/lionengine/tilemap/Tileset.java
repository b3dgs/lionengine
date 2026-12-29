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
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The tileset of a {@link TileMap}: the sprite sheet whose cells are its tiles, and the map's own handle on the sheet
 * group that holds it, the auto-tiling rules, the collision property, the slope heights, the solid sides, the marks
 * and the animation of its tiles (REQ-MAP-001, REQ-MAP-006, REQ-MAP-008, REQ-MAP-013, REQ-MAP-014, REQ-MAP-021,
 * REQ-MAP-022, REQ-MAP-023, REQ-SHEET-001, REQ-RES-003, ADR-0028, ADR-0032, ADR-0086, ADR-0089, ADR-0090, ADR-0229,
 * ADR-0236, ADR-0240, ADR-0424).
 *
 * <p>
 * A tileset is created by its map and owned by it: the map acquires a handle on the {@link SheetGroup} of the sheet
 * when it is created and releases it when it is closed ({@link TileMap#close()}), so the images of the group stay
 * cached while the map is open, even once the scene released its own handle (ADR-0028, decision 5). The tileset never
 * owns image data: the cache and the group do.
 * </p>
 *
 * <p>
 * Tiles are the cells of the sheet, numbered row by row from the top-left cell of the image, starting at {@code 0}
 * ({@link SpriteSheet}); a tile of the map is one of these indices or {@link TileMap#EMPTY}. The sheet and its grid
 * never change.
 * </p>
 *
 * <p>
 * Auto-tiling: the tileset holds the {@link AutoTileRules} that {@link TileMap#destroy(int, int)} applies to the
 * neighbors of a destroyed cell, and {@link TileMap#autoTile()}, {@link TileMap#autoTile(int, int, int, int)} and
 * {@link TileMap#place(int, int, int)} to the cells they visit, {@link AutoTileRules#NONE} by default (no cell
 * changes); the rules may shape the cells by terrain (REQ-MAP-018, ADR-0318). The Tiled loader sets the rules named by
 * the tileset property {@code autotile}, a tileset file of the engine those named by its member {@code autoTileRules}
 * ({@link TilesetDefinition#apply(Tileset)}), and the tileset keeps the key of that rules file
 * ({@link #getAutoTileRulesKey()}), so that a writer names it again (REQ-MAP-020, ADR-0388); a map built in code
 * receives them with {@link #setAutoTileRules(AutoTileRules)} (ADR-0032), with no key.
 * </p>
 *
 * <p>
 * Collision: each tile has a {@link TileCollision}, {@link TileCollision#EMPTY} by default. The shape query of the map
 * ({@link TileMap#query(com.b3dgs.lionengine.physics.Box, com.b3dgs.lionengine.physics.Box[])}) finds the cells whose
 * tile is {@link TileCollision#SOLID}, its platform query
 * ({@link TileMap#queryPlatforms(com.b3dgs.lionengine.physics.Box, com.b3dgs.lionengine.physics.Box[])}) the cells
 * whose tile is {@link TileCollision#ONE_WAY}, so a change of a cell changes its collision at once, and a change of the
 * property of a tile ({@link #setCollision(int, TileCollision)}) changes every cell holding that tile from the next
 * query on, with no notification (the tile-changed listeners report cells). The Tiled loader sets the property from
 * the tile property {@code collision} (ADR-0032, ADR-0090, ADR-0132).
 * </p>
 *
 * <p>
 * Slopes (REQ-MAP-014, ADR-0229, ADR-0240): a tile becomes a floor slope with {@link #setSlope(int, double, double)},
 * which gives it the property {@link TileCollision#SLOPE} and the heights of its surface at its left and right edges,
 * fractions of the side of a cell in {@code [-1, 2]} ({@link Slope#isHeight(double)}, REQ-MAP-022): {@code 0} to
 * {@code 1} rises 45 degrees to the right, {@code 0} to {@code 0.5} then {@code 0.5} to {@code 1} rises 22.5 degrees
 * over two tiles, equal heights are a flat floor, {@code 0} to {@code 2} under {@code -1} to {@code 1} rises 2 for 1
 * over two cells of one column, the line clipped to each cell ({@link Slope}). The slope query of the map
 * ({@link TileMap#querySlopes(com.b3dgs.lionengine.physics.Box, com.b3dgs.lionengine.physics.Slope[])}) finds the cells
 * holding a slope tile, each with these heights, swapped in a cell with the horizontal flip. A slope always has its
 * heights: {@link #setCollision(int, TileCollision)} refuses {@link TileCollision#SLOPE} and sets both heights of the
 * tile back to {@code 0}. The Tiled loader sets them from the tile properties {@code slope-left} and
 * {@code slope-right}.
 * </p>
 *
 * <p>
 * Sides (REQ-MAP-021, ADR-0424): a tile {@link TileCollision#EMPTY} or {@link TileCollision#SLOPE} may have solid
 * sides ({@link #setSides(int, int)}), a mask of {@link TileSides}: the side query of the map
 * ({@link TileMap#querySides(com.b3dgs.lionengine.physics.Box, com.b3dgs.lionengine.physics.SidedBox[])}) finds the
 * cells holding a tile with sides, the horizontal flip of a cell swapping its left and right sides, and the collision
 * of the standard traits blocks a mover crossing one of them from outside. A solid tile has its four sides and a
 * one-way tile its top, fixed by their collision: they take no sides, and a slope takes no top (its surface is its
 * floor). {@link #setCollision(int, TileCollision)} and {@link #setSlope(int, double, double)} clear the sides of the
 * tile, set after them.
 * </p>
 *
 * <p>
 * Marks (REQ-MAP-023, ADR-0424): each tile has a mask of 32 marks, {@code 0} by default ({@link #setMarks(int, int)}),
 * which the engine gives no meaning; the marks of a cell of a map are the own marks of the cell in its
 * {@link TileMarks} and the marks of the tile it holds. The collision property does not change them.
 * </p>
 *
 * <p>
 * Animation (REQ-MAP-013, ADR-0229, ADR-0236): a tile has at most one {@link Animation}
 * ({@link #setAnimation(int, Animation)}), whose frames are tiles of this tileset. Every cell of the map holding the
 * tile draws the current frame of the animation, a tile drawn as its cell of the sheet (its own animation, if any, is
 * not applied), with the orientation of the cell and its normal cell when the map has a normal map. An animation starts
 * at its first frame when it is set, and only {@link TileMap#update(double)} advances it, by the step of game time the
 * game gives: {@link com.b3dgs.lionengine.graphics.AnimationLoop#ONCE} stays on its last frame, the other loop modes go
 * on, as an {@link com.b3dgs.lionengine.graphics.Animator} plays them. The animation changes the drawing only:
 * {@link TileMap#get(int, int)}, the collision, the auto-tiling and the tile-changed listeners see the tile placed in
 * the cell, and a frame change is not a change of the map. The Tiled loader sets the animations of the
 * {@code animation} arrays of the tileset.
 * </p>
 *
 * <p>
 * Once the map is closed, every call throws an {@link IllegalStateException}. Runtime thread only, like its map
 * (ADR-0018); the rule is documented, not checked (ADR-0055).
 * </p>
 *
 * @since 11.0.0
 */
public final class Tileset
{
    /** Detail of the number of tiles in a message. */
    private static final String TILES = " (tiles: ";
    /** Separator of two values in a message. */
    private static final String SEPARATOR = ", ";

    /** The id of the sheet in its group. */
    private final ResourceKey id;
    /** The sheet whose cells are the tiles. */
    private final SpriteSheet sheet;
    /** The map's handle on the group of the sheet, released when the map closes. */
    private final SheetGroup group;
    /** The auto-tiling rules, checked against the tiles. */
    private AutoTileRules autoTileRules = AutoTileRules.NONE;
    /** The key of the file the auto-tiling rules were read from, {@code null} for none. */
    private ResourceKey autoTileRulesKey;
    /** The shifted rows or columns of a hexagonal grid, {@code null} for none. */
    private TileStagger stagger;
    /** The collision property of each tile, indexed by tile. */
    private final TileCollision[] collisions;
    /** The height of the surface at the left edge of each slope tile, indexed by tile, {@code 0} for other tiles. */
    private final double[] slopeLefts;
    /** The height of the surface at the right edge of each slope tile, indexed by tile, {@code 0} for other tiles. */
    private final double[] slopeRights;
    /** The solid sides of each tile, a mask of {@link TileSides}, indexed by tile, none by default. */
    private final int[] sides;
    /** The marks of each tile, a mask of 32 marks, indexed by tile, {@code 0} by default. */
    private final int[] marks;
    /** The animations of the tiles and their clock. */
    private final TileAnimations animations;
    /** The pixels every image is moved to the right by, in a layout. */
    private int offsetX;
    /** The pixels every image is moved up by, in a layout. */
    private int offsetY;

    /**
     * Creates the tileset of a map.
     *
     * @param id The id of the sheet in its group.
     * @param sheet The sheet whose cells are the tiles.
     * @param group The map's own handle on the group of the sheet, released by {@link #release()}.
     */
    Tileset(ResourceKey id, SpriteSheet sheet, SheetGroup group)
    {
        super();

        this.id = id;
        this.sheet = sheet;
        this.group = group;
        collisions = new TileCollision[sheet.getCellCount()];
        Arrays.fill(collisions, TileCollision.EMPTY);
        slopeLefts = new double[collisions.length];
        slopeRights = new double[collisions.length];
        sides = new int[collisions.length];
        marks = new int[collisions.length];
        animations = new TileAnimations(collisions.length);
    }

    /**
     * Returns the id of the sheet in its group, the resource key the map refers to its tileset with (ADR-0007,
     * ADR-0028).
     *
     * @return The id of the sheet.
     * @throws IllegalStateException If the map is closed.
     */
    public ResourceKey getId()
    {
        checkOpen();
        return id;
    }

    /**
     * Returns the sprite sheet whose cells are the tiles.
     *
     * @return The sheet; its image stays cached while the map is open.
     * @throws IllegalStateException If the map is closed.
     */
    public SpriteSheet getSheet()
    {
        checkOpen();
        return sheet;
    }

    /**
     * Returns the number of tiles: the cells of the sheet, the tiles of the map being {@code 0} to this number minus
     * {@code 1}.
     *
     * @return The number of tiles, at least {@code 1}.
     * @throws IllegalStateException If the map is closed.
     */
    public int getTileCount()
    {
        checkOpen();
        return sheet.getCellCount();
    }

    /**
     * Returns the auto-tiling rules applied to the neighbors of a destroyed cell.
     *
     * @return The rules, {@link AutoTileRules#NONE} by default.
     * @throws IllegalStateException If the map is closed.
     */
    public AutoTileRules getAutoTileRules()
    {
        checkOpen();
        return autoTileRules;
    }

    /**
     * Returns the key of the {@code lionengine.autotile} file the auto-tiling rules were read from, given by the loader
     * that set them: the Tiled loader for the property {@code autotile} of a tileset, a tileset file of the engine for
     * its member {@code autoTileRules} (REQ-MAP-020, ADR-0388).
     *
     * @return The key, {@code null} if the rules were not read from a file: none, set in code
     *         ({@link #setAutoTileRules(AutoTileRules)}), or the terrain rules of a Tiled wang set.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public ResourceKey getAutoTileRulesKey()
    {
        checkOpen();
        return autoTileRulesKey;
    }

    /**
     * Sets the auto-tiling rules applied to the neighbors of a destroyed cell, in the update phase; the next
     * {@link TileMap#destroy(int, int)} uses them. They come from no file: the key of the rules file is cleared
     * ({@link #getAutoTileRulesKey()}).
     *
     * @param rules The rules (never {@code null}; {@link AutoTileRules#NONE} for none), each tile below
     *            {@link #getTileCount()}: the tiles of the rules, of the terrains and of the variants.
     * @throws IllegalArgumentException If {@code rules} is {@code null} or names a tile outside the tileset; nothing
     *             is changed.
     * @throws IllegalStateException If the map is closed.
     */
    public void setAutoTileRules(AutoTileRules rules)
    {
        setAutoTileRules(rules, null);
    }

    /**
     * Sets the auto-tiling rules with the key of the file they were read from, for the loaders.
     *
     * @param rules The rules (never {@code null}; {@link AutoTileRules#NONE} for none), each tile below
     *            {@link #getTileCount()}.
     * @param key The key of the rules file, {@code null} for rules that come from no file.
     * @throws IllegalArgumentException If {@code rules} is {@code null} or names a tile outside the tileset; nothing
     *             is changed.
     * @throws IllegalStateException If the map is closed.
     */
    void setAutoTileRules(AutoTileRules rules, ResourceKey key)
    {
        checkOpen();
        Checks.notNull(rules, "Auto-tiling rules");
        final int count = sheet.getCellCount();
        if (rules.getMaxTile() >= count)
        {
            throw new IllegalArgumentException("Auto-tiling tile outside the tileset: "
                                               + rules.getMaxTile()
                                               + TILES
                                               + count
                                               + ')');
        }
        autoTileRules = rules;
        autoTileRulesKey = key;
    }

    /**
     * Returns the collision property of a tile. Allocates nothing.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The collision property, {@link TileCollision#EMPTY} unless set.
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included).
     * @throws IllegalStateException If the map is closed.
     */
    public TileCollision getCollision(int tile)
    {
        checkOpen();
        return collisions[checkTile(tile)];
    }

    /**
     * Sets the collision property of a tile, in the update phase: every cell of the map holding the tile is found by
     * the next shape query as the property says. The slope heights of the tile go back to {@code 0} and its sides to
     * none; a slope is set by {@link #setSlope(int, double, double)}, sides by {@link #setSides(int, int)}. Nothing is
     * notified. Allocates nothing.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @param collision The collision property (never {@code null}, never {@link TileCollision#SLOPE}).
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included), the
     *             property is {@code null} or is {@link TileCollision#SLOPE}; nothing is changed.
     * @throws IllegalStateException If the map is closed.
     */
    public void setCollision(int tile, TileCollision collision)
    {
        checkOpen();
        checkTile(tile);
        Checks.notNull(collision, "Tile collision");
        if (collision == TileCollision.SLOPE)
        {
            throw new IllegalArgumentException("Slope tile set without its heights: " + tile);
        }
        collisions[tile] = collision;
        slopeLefts[tile] = 0.0;
        slopeRights[tile] = 0.0;
        sides[tile] = TileSides.NONE;
    }

    /**
     * Makes a tile a floor slope, in the update phase: sets its property {@link TileCollision#SLOPE} and the heights of
     * its surface, so that the next slope query of the map finds every cell holding it with these heights (REQ-MAP-014,
     * REQ-MAP-022, ADR-0240, ADR-0424). The sides of the tile go back to none. Nothing is notified. Allocates nothing.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @param left The height of the surface at the left edge of the tile, a fraction of the side of a cell in
     *            {@code [-1, 2]}.
     * @param right The height of the surface at the right edge of the tile, a fraction of the side of a cell in
     *            {@code [-1, 2]}.
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included) or a
     *             height is outside {@code [-1, 2]} or not a number; nothing is changed.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void setSlope(int tile, double left, double right)
    {
        checkOpen();
        checkTile(tile);
        if (!Slope.isHeight(left) || !Slope.isHeight(right))
        {
            throw new IllegalArgumentException("Slope height not in [-1, 2]: " + left + SEPARATOR + right);
        }
        collisions[tile] = TileCollision.SLOPE;
        slopeLefts[tile] = left;
        slopeRights[tile] = right;
        sides[tile] = TileSides.NONE;
    }

    /**
     * Returns the height of the surface of a slope tile at its left edge. Allocates nothing.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The height, a fraction of the side of a cell in {@code [-1, 2]}; {@code 0} for a tile that is not a
     *         slope.
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included).
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public double getSlopeLeft(int tile)
    {
        checkOpen();
        return slopeLefts[checkTile(tile)];
    }

    /**
     * Returns the height of the surface of a slope tile at its right edge. Allocates nothing.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The height, a fraction of the side of a cell in {@code [-1, 2]}; {@code 0} for a tile that is not a
     *         slope.
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included).
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public double getSlopeRight(int tile)
    {
        checkOpen();
        return slopeRights[checkTile(tile)];
    }

    /**
     * Returns the solid sides of a tile, those of a sided tile set by {@link #setSides(int, int)}. Allocates nothing.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The mask of {@link TileSides}, {@link TileSides#NONE} unless set; always {@link TileSides#NONE} for a
     *         solid or one-way tile, whose sides are fixed by its collision.
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included).
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public int getSides(int tile)
    {
        checkOpen();
        return sides[checkTile(tile)];
    }

    /**
     * Sets the solid sides of a tile {@link TileCollision#EMPTY} or {@link TileCollision#SLOPE}, in the update phase:
     * the next side query of the map finds every cell holding it with these sides, {@link TileSides#NONE} removing it
     * from the query (REQ-MAP-021, ADR-0424). Set after the collision: {@link #setCollision(int, TileCollision)} and
     * {@link #setSlope(int, double, double)} clear them. Nothing is notified. Allocates nothing.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @param sides The solid sides, a mask of {@link TileSides}.
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included), the
     *             sides are not a mask of {@link TileSides}, the tile is solid or one-way and the sides are not
     *             {@link TileSides#NONE}, or the tile is a slope and the sides hold {@link TileSides#TOP}; nothing is
     *             changed.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void setSides(int tile, int sides)
    {
        checkOpen();
        checkTile(tile);
        checkSides(collisions[tile], sides, tile);
        this.sides[tile] = sides;
    }

    /**
     * Returns the marks of a tile. Allocates nothing.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The mask of 32 marks, the mark {@code n} the bit {@code 1 << n}; {@code 0} unless set.
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included).
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public int getMarks(int tile)
    {
        checkOpen();
        return marks[checkTile(tile)];
    }

    /**
     * Sets the marks of a tile, in the update phase: every cell of the map holding the tile has them, beside its own
     * marks, from the next query of its {@link TileMarks} on (REQ-MAP-023, ADR-0424). Nothing is notified. Allocates
     * nothing.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @param marks The mask of 32 marks, the mark {@code n} the bit {@code 1 << n}, {@code 0} for none.
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included);
     *             nothing is changed.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void setMarks(int tile, int marks)
    {
        checkOpen();
        this.marks[checkTile(tile)] = marks;
    }

    /**
     * Returns the animation of a tile. Allocates nothing.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The animation, {@code null} if the tile has none.
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included).
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public Animation getAnimation(int tile)
    {
        checkOpen();
        return animations.get(checkTile(tile));
    }

    /**
     * Sets or removes the animation of a tile, in the update phase. A set animation starts at its first frame, shown by
     * every cell of the map holding the tile from the next rendering on; setting the animation of a tile again restarts
     * it. A removed animation shows the tile itself again. The {@link TileMapChunks} of the map bake their chunks again
     * at their next rendering after an animation is set or removed. Nothing is notified.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @param animation The animation, each frame a tile of this tileset, or {@code null} to remove the animation of the
     *            tile (nothing happens if it has none).
     * @throws IllegalArgumentException If the tile is not a tile of the tileset ({@link TileMap#EMPTY} included) or a
     *             frame of the animation is outside the tileset; nothing is changed.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void setAnimation(int tile, Animation animation)
    {
        checkOpen();
        checkTile(tile);
        if (animation != null)
        {
            final int frames = animation.getFrameCount();
            for (int i = 0; i < frames; i++)
            {
                final int frame = animation.getFrame(i);
                if (frame >= collisions.length)
                {
                    throw new IllegalArgumentException("Animation frame outside the tileset: "
                                                       + frame
                                                       + TILES
                                                       + collisions.length
                                                       + ')');
                }
            }
        }
        animations.set(tile, animation);
    }

    /**
     * Moves the image of every tile drawn by a {@link TileLayoutView} from the bottom-left corner of its cell, in the
     * update phase: for tiles drawn with a border under their ground, the drawing offset of a Tiled tileset. A map
     * drawn as squares ignores it.
     *
     * @param x The pixels to the right (any value).
     * @param y The pixels up (any value).
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void setImageOffset(int x, int y)
    {
        checkOpen();
        offsetX = x;
        offsetY = y;
    }

    /**
     * Returns the horizontal offset of the images in a layout.
     *
     * @return The pixels to the right, {@code 0} by default.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public int getImageOffsetX()
    {
        checkOpen();
        return offsetX;
    }

    /**
     * Returns the vertical offset of the images in a layout.
     *
     * @return The pixels up, {@code 0} by default.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public int getImageOffsetY()
    {
        checkOpen();
        return offsetY;
    }

    /**
     * Gives the auto-tiling the six neighbors of a hexagonal grid, in the update phase (REQ-MAP-029, ADR-0616): the
     * stagger is the one of the {@link HexagonalLayout} that draws the map. The bits of {@link AutoTileRules} keep
     * their directions. With shifted rows a cell has the neighbors {@link AutoTileRules#NORTH_EAST},
     * {@link AutoTileRules#EAST}, {@link AutoTileRules#SOUTH_EAST}, {@link AutoTileRules#SOUTH_WEST},
     * {@link AutoTileRules#WEST} and {@link AutoTileRules#NORTH_WEST}; with shifted columns
     * {@link AutoTileRules#NORTH} and {@link AutoTileRules#SOUTH} replace the east and the west. The bits of the
     * two other directions are never set. An isometric map has the neighbors of a square one and needs no stagger.
     *
     * @param stagger The shifted rows or columns, {@code null} for the eight neighbors of rows and columns, the
     *            default.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void setStagger(TileStagger stagger)
    {
        checkOpen();
        this.stagger = stagger;
    }

    /**
     * Returns the stagger the auto-tiling follows.
     *
     * @return The shifted rows or columns, {@code null} for the eight neighbors of rows and columns.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public TileStagger getStagger()
    {
        checkOpen();
        return stagger;
    }

    /**
     * Returns the stagger without the check of an open map, for the auto-tiling.
     *
     * @return The shifted rows or columns, {@code null} for none.
     */
    TileStagger getShift()
    {
        return stagger;
    }

    /**
     * Advances the animations of the tiles by a step of game time, for {@link TileMap#update(double)}.
     *
     * @param stepSeconds The step, in seconds.
     * @throws IllegalArgumentException If the step is negative, infinite or not a number; nothing is changed.
     */
    void update(double stepSeconds)
    {
        animations.update(stepSeconds);
    }

    /**
     * Returns the tile shown by each tile, for the rendering: its current frame, or the tile itself without animation.
     *
     * @return The frames, indexed by tile, shared and never changed by the caller.
     */
    int[] getFrames()
    {
        return animations.getFrames();
    }

    /**
     * Tells whether a tile has an animation, without the checks, for the chunks of the map.
     *
     * @param tile The tile, a tile of the tileset.
     * @return {@code true} if the tile has an animation.
     */
    boolean isAnimated(int tile)
    {
        return animations.isAnimated(tile);
    }

    /**
     * Returns the number of animations set or removed so far, for the chunks of the map.
     *
     * @return The number of changes.
     */
    int getAnimationChanges()
    {
        return animations.getChanges();
    }

    /**
     * Returns the collision property of a tile without the checks, for the shape queries of the map.
     *
     * @param tile The tile, a tile of the tileset.
     * @return The collision property.
     */
    TileCollision getCollisionUnchecked(int tile)
    {
        return collisions[tile];
    }

    /**
     * Returns the left height of a slope tile without the checks, for the slope query of the map.
     *
     * @param tile The tile, a tile of the tileset.
     * @return The height, a fraction of the side of a cell.
     */
    double getSlopeLeftUnchecked(int tile)
    {
        return slopeLefts[tile];
    }

    /**
     * Returns the right height of a slope tile without the checks, for the slope query of the map.
     *
     * @param tile The tile, a tile of the tileset.
     * @return The height, a fraction of the side of a cell.
     */
    double getSlopeRightUnchecked(int tile)
    {
        return slopeRights[tile];
    }

    /**
     * Returns the sides of a tile without the checks, for the side query of the map.
     *
     * @param tile The tile, a tile of the tileset.
     * @return The mask of {@link TileSides}.
     */
    int getSidesUnchecked(int tile)
    {
        return sides[tile];
    }

    /**
     * Returns the marks of a tile without the checks, for the marks of the map.
     *
     * @param tile The tile, a tile of the tileset.
     * @return The mask of the marks.
     */
    int getMarksUnchecked(int tile)
    {
        return marks[tile];
    }

    /**
     * Returns the auto-tiling rules without the check of an open map, for {@link TileMap#destroy(int, int)}.
     *
     * @return The rules.
     */
    AutoTileRules getRules()
    {
        return autoTileRules;
    }

    /**
     * Checks that the handle on the group can be released on this thread, before anything of the map is closed.
     *
     * @throws IllegalStateException If called on another thread than the owner of the image cache.
     */
    void checkReleasable()
    {
        // The size is not needed: the call checks the handle and the thread.
        group.size();
    }

    /**
     * Releases the map's handle on the group; idempotent. The last release of the group releases its images.
     *
     * @throws IllegalStateException If called on another thread than the owner of the image cache; the handle stays
     *             acquired then.
     */
    void release()
    {
        group.release();
    }

    /**
     * Checks that a value is a tile of the tileset.
     *
     * @param tile The value.
     * @return The tile.
     * @throws IllegalArgumentException If the value is not a tile of the tileset.
     */
    private int checkTile(int tile)
    {
        if (tile < 0 || tile >= collisions.length)
        {
            throw new IllegalArgumentException("Tile outside the tileset: "
                                               + tile
                                               + TILES
                                               + collisions.length
                                               + ')');
        }
        return tile;
    }

    /**
     * Checks the sides of a tile against its collision.
     *
     * @param collision The collision of the tile.
     * @param sides The sides.
     * @param tile The tile, for the message.
     * @throws IllegalArgumentException If the sides are not a mask of {@link TileSides}, the tile is solid or one-way
     *             and the sides are not none, or the tile is a slope and the sides hold the top.
     */
    static void checkSides(TileCollision collision, int sides, int tile)
    {
        if (!TileSides.isValid(sides))
        {
            throw new IllegalArgumentException("Sides are not a mask of TileSides: " + sides);
        }
        final boolean fixed = collision == TileCollision.SOLID || collision == TileCollision.ONE_WAY;
        if (fixed && sides != TileSides.NONE)
        {
            throw new IllegalArgumentException("Sides of a solid or one-way tile are fixed: " + tile);
        }
        if (collision == TileCollision.SLOPE && (sides & TileSides.TOP) != 0)
        {
            throw new IllegalArgumentException("Top side on a slope tile: " + tile);
        }
    }

    /**
     * Checks that the map is open.
     *
     * @throws IllegalStateException If the map is closed.
     */
    private void checkOpen()
    {
        if (group.isReleased())
        {
            throw new IllegalStateException(TileMap.ERROR_CLOSED);
        }
    }
}
