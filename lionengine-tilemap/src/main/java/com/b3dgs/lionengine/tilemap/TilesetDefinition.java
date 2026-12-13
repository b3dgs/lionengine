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
import java.util.Objects;

import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The content of a tileset file ({@value TilesetLoader#FORMAT}): its image and grid, and the properties of its tiles,
 * read by {@link TilesetLoader}, written by {@link TilesetWriter}, set on the {@link Tileset} of each map created over
 * its sheet by {@link #apply(Tileset)} (REQ-MAP-020, ADR-0028, ADR-0388).
 *
 * <p>
 * The tiles are the {@code columns * rows} cells of the grid, numbered row by row from the top-left cell of the image,
 * from {@code 0}, as {@link Tileset} numbers them. Each tile has a {@link TileCollision}, {@link TileCollision#EMPTY}
 * by default, a slope tile with the heights of its surface at its left and right edges in {@code [0, 1]}
 * ({@link Tileset#setSlope(int, double, double)}), and at most one {@link Animation} of tiles of the tileset
 * ({@link Tileset#setAnimation(int, Animation)}). The tileset may name its {@code lionengine.autotile} rules file,
 * whose rules it holds once read ({@link #getAutoTileRules()}).
 * </p>
 *
 * <p>
 * Immutable: any thread may read it. Two definitions are equal when a file written from each is the same: the same
 * image, grid, properties of every tile and key of the rules file; the rules themselves are not compared, being read
 * from that key (or, for {@link #of(Tileset)}, given by the map without a file).
 * </p>
 *
 * @since 11.0.0
 */
public final class TilesetDefinition
{
    /** Name of the collision {@link TileCollision#EMPTY} in a file. */
    static final String EMPTY = "empty";
    /** Name of the collision {@link TileCollision#SOLID} in a file. */
    static final String SOLID = "solid";
    /** Name of the collision {@link TileCollision#ONE_WAY} in a file. */
    static final String ONE_WAY = "one-way";
    /** Name of the collision {@link TileCollision#SLOPE} in a file. */
    static final String SLOPE = "slope";
    /** Name of the tileset argument, for the messages. */
    private static final String NAME_TILESET = "Tileset";

    /**
     * Creates the definition of the tileset of a map, for a writer: the image and the grid of its sheet, the
     * collision, the slope heights and the animation of each tile, the auto-tiling rules and the key of their file, as
     * the map has them now.
     *
     * <p>
     * The rules of a tileset set without a file ({@link Tileset#setAutoTileRules(AutoTileRules)}, the terrain rules of
     * a Tiled wang set) are kept by the definition but have no key: a file written from it names no rules file.
     * </p>
     *
     * @param tileset The tileset of an open map, a grid sheet (never {@code null}).
     * @return The definition.
     * @throws IllegalArgumentException If the tileset is {@code null}.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public static TilesetDefinition of(Tileset tileset)
    {
        TiledMapLoader.checkNotNull(tileset, NAME_TILESET);
        final SpriteSheet sheet = tileset.getSheet();
        final SheetGrid grid = new SheetGrid(sheet.getCellWidth(),
                                             sheet.getCellHeight(),
                                             sheet.getColumns(),
                                             sheet.getRows(),
                                             sheet.getMargin(),
                                             sheet.getSpacing());
        final int count = tileset.getTileCount();
        final TileCollision[] collisions = new TileCollision[count];
        final double[] slopes = new double[2 * count];
        final Animation[] animations = new Animation[count];
        for (int tile = 0; tile < count; tile++)
        {
            collisions[tile] = tileset.getCollision(tile);
            slopes[2 * tile] = tileset.getSlopeLeft(tile);
            slopes[2 * tile + 1] = tileset.getSlopeRight(tile);
            animations[tile] = tileset.getAnimation(tile);
        }
        return new TilesetDefinition(sheet.getImage().getKey(),
                                     grid,
                                     collisions,
                                     slopes,
                                     animations,
                                     tileset.getAutoTileRulesKey(),
                                     tileset.getAutoTileRules());
    }

    /** The key of the image. */
    private final ResourceKey image;
    /** The grid of the sheet, its columns and rows given. */
    private final SheetGrid grid;
    /** The collision of each tile, indexed by tile. */
    private final TileCollision[] collisions;
    /** The left then the right height of each slope tile, at {@code 2 * tile} and {@code 2 * tile + 1}. */
    private final double[] slopes;
    /** The animation of each tile, indexed by tile, {@code null} for a tile without one. */
    private final Animation[] animations;
    /** The key of the auto-tiling rules file, {@code null} for none. */
    private final ResourceKey rulesKey;
    /** The auto-tiling rules, {@link AutoTileRules#NONE} for none. */
    private final AutoTileRules rules;

    /**
     * Creates a definition.
     *
     * @param image The key of the image.
     * @param grid The grid of the sheet, its columns and rows given.
     * @param collisions The collision of each tile, one per cell of the grid, owned by the definition.
     * @param slopes The left then the right height of each slope tile, at {@code 2 * tile} and {@code 2 * tile + 1},
     *            {@code 0} for the other tiles, owned by the definition.
     * @param animations The animation of each tile, {@code null} for a tile without one, owned by the definition.
     * @param rulesKey The key of the auto-tiling rules file, {@code null} for none.
     * @param rules The auto-tiling rules, {@link AutoTileRules#NONE} for none.
     */
    TilesetDefinition(ResourceKey image,
                      SheetGrid grid,
                      TileCollision[] collisions,
                      double[] slopes,
                      Animation[] animations,
                      ResourceKey rulesKey,
                      AutoTileRules rules)
    {
        super();

        this.image = image;
        this.grid = grid;
        this.collisions = collisions;
        this.slopes = slopes;
        this.animations = animations;
        this.rulesKey = rulesKey;
        this.rules = rules;
    }

    /**
     * Returns the key of the image of the tiles.
     *
     * @return The key.
     * @since 11.0.0
     */
    public ResourceKey getImage()
    {
        return image;
    }

    /**
     * Returns the grid of the sheet: the size of a tile in pixels, the columns and rows of tiles (never
     * {@link SheetGrid#DERIVED}), the margin and the spacing in pixels.
     *
     * @return The grid.
     * @since 11.0.0
     */
    public SheetGrid getGrid()
    {
        return grid;
    }

    /**
     * Returns the number of tiles: the columns times the rows of the grid.
     *
     * @return The number of tiles, positive.
     * @since 11.0.0
     */
    public int getTileCount()
    {
        return collisions.length;
    }

    /**
     * Returns the collision of a tile.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The collision, {@link TileCollision#EMPTY} for a tile the file does not list.
     * @throws IllegalArgumentException If the tile is outside the tileset.
     * @since 11.0.0
     */
    public TileCollision getCollision(int tile)
    {
        return collisions[checkTile(tile)];
    }

    /**
     * Returns the height of the surface of a slope tile at its left edge.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The height, a fraction of the side of a cell in {@code [0, 1]}; {@code 0} for a tile that is not a slope.
     * @throws IllegalArgumentException If the tile is outside the tileset.
     * @since 11.0.0
     */
    public double getSlopeLeft(int tile)
    {
        return slopes[2 * checkTile(tile)];
    }

    /**
     * Returns the height of the surface of a slope tile at its right edge.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The height, a fraction of the side of a cell in {@code [0, 1]}; {@code 0} for a tile that is not a slope.
     * @throws IllegalArgumentException If the tile is outside the tileset.
     * @since 11.0.0
     */
    public double getSlopeRight(int tile)
    {
        return slopes[2 * checkTile(tile) + 1];
    }

    /**
     * Returns the animation of a tile.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The animation, its frames tiles of the tileset; {@code null} for a tile without one.
     * @throws IllegalArgumentException If the tile is outside the tileset.
     * @since 11.0.0
     */
    public Animation getAnimation(int tile)
    {
        return animations[checkTile(tile)];
    }

    /**
     * Returns the key of the auto-tiling rules file the tileset names.
     *
     * @return The key, {@code null} if the tileset names none.
     * @since 11.0.0
     */
    public ResourceKey getAutoTileRulesKey()
    {
        return rulesKey;
    }

    /**
     * Returns the auto-tiling rules of the tiles: those of the file of {@link #getAutoTileRulesKey()} for a definition
     * read by {@link TilesetLoader}, those of the map for {@link #of(Tileset)}.
     *
     * @return The rules, {@link AutoTileRules#NONE} for none.
     * @since 11.0.0
     */
    public AutoTileRules getAutoTileRules()
    {
        return rules;
    }

    /**
     * Sets the properties of the tiles on the tileset of a map created over the sheet of this tileset, in the update
     * phase: the collision of every tile, a slope with its heights, the animation of every tile (a tile without one
     * loses its animation; an animation set starts at its first frame), and the auto-tiling rules with the key of
     * their file ({@link Tileset#getAutoTileRulesKey()}). Each map has its own tileset: a change of one map's tileset
     * changes no other map. Nothing is notified.
     *
     * @param target The tileset of an open map, of {@link #getTileCount()} tiles (never {@code null}).
     * @throws IllegalArgumentException If the target is {@code null} or has another number of tiles; nothing is
     *             changed.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void apply(Tileset target)
    {
        TiledMapLoader.checkNotNull(target, NAME_TILESET);
        final int count = getTileCount();
        if (target.getTileCount() != count)
        {
            throw new IllegalArgumentException("Tileset of another number of tiles: "
                                               + target.getTileCount()
                                               + ", definition "
                                               + count);
        }
        target.setAutoTileRules(rules, rulesKey);
        for (int tile = 0; tile < count; tile++)
        {
            if (collisions[tile] == TileCollision.SLOPE)
            {
                target.setSlope(tile, slopes[2 * tile], slopes[2 * tile + 1]);
            }
            else
            {
                target.setCollision(tile, collisions[tile]);
            }
            target.setAnimation(tile, animations[tile]);
        }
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
        final int count = getTileCount();
        if (tile < 0 || tile >= count)
        {
            throw new IllegalArgumentException("Tile outside the tileset: " + tile + " (tiles: " + count + ')');
        }
        return tile;
    }

    @Override
    public boolean equals(Object object)
    {
        return object instanceof final TilesetDefinition other
               && image.equals(other.image)
               && grid.equals(other.grid)
               && Objects.equals(rulesKey, other.rulesKey)
               && isSameTiles(other);
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(image,
                            grid,
                            rulesKey,
                            Integer.valueOf(Arrays.hashCode(collisions)),
                            Integer.valueOf(Arrays.hashCode(slopes)),
                            Integer.valueOf(Arrays.hashCode(animations)));
    }

    /**
     * Tells whether the tiles have the properties of the tiles of another definition, tile by tile.
     *
     * @param other The other definition.
     * @return {@code true} if every tile has the same collision, slope heights and animation.
     */
    private boolean isSameTiles(TilesetDefinition other)
    {
        return Arrays.equals(collisions, other.collisions)
               && Arrays.equals(slopes, other.slopes)
               && Arrays.equals(animations, other.animations);
    }
}
