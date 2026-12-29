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

import java.util.Objects;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The content of a tileset file ({@value TilesetLoader#FORMAT}): its image and grid, and the properties of its tiles,
 * read by {@link TilesetLoader}, written by {@link TilesetWriter}, set on the {@link Tileset} of each map created over
 * its sheet by {@link #apply(Tileset)} (REQ-MAP-020, REQ-MAP-021, REQ-MAP-022, REQ-MAP-023, ADR-0028, ADR-0388,
 * ADR-0424).
 *
 * <p>
 * The tiles are the {@code columns * rows} cells of the grid, numbered row by row from the top-left cell of the image,
 * from {@code 0}, as {@link Tileset} numbers them. Each tile has a {@link TileCollision}, {@link TileCollision#EMPTY}
 * by default, a slope tile with the heights of its surface at its left and right edges in {@code [-1, 2]}
 * ({@link Tileset#setSlope(int, double, double)}), the solid sides of an empty or slope tile
 * ({@link Tileset#setSides(int, int)}), the marks of the tile ({@link Tileset#setMarks(int, int)}), and at most one
 * {@link Animation} of tiles of the tileset
 * ({@link Tileset#setAnimation(int, Animation)}). The tileset may name its {@code lionengine.autotile} rules file,
 * whose rules it holds once read ({@link #getAutoTileRules()}), and the offset of the images of its tiles in a
 * {@link TileLayout} (REQ-MAP-026, ADR-0610).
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
    /** Name of the side {@link com.b3dgs.lionengine.physics.TileSides#LEFT} in a file. */
    static final String LEFT = "left";
    /** Name of the side {@link com.b3dgs.lionengine.physics.TileSides#RIGHT} in a file. */
    static final String RIGHT = "right";
    /** Name of the side {@link com.b3dgs.lionengine.physics.TileSides#TOP} in a file. */
    static final String TOP = "top";
    /** Name of the side {@link com.b3dgs.lionengine.physics.TileSides#BOTTOM} in a file. */
    static final String BOTTOM = "bottom";
    /** Multiplier of the hash of a field. */
    static final int HASH = 31;
    /** Name of the tileset argument, for the messages. */
    private static final String NAME_TILESET = "Tileset";

    /**
     * Creates the definition of the tileset of a map, for a writer: the image and the grid of its sheet, the
     * collision, the slope heights, the sides, the marks and the animation of each tile, the auto-tiling rules and the
     * key of their file, as the map has them now.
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
        Checks.notNull(tileset, NAME_TILESET);
        final SpriteSheet sheet = tileset.getSheet();
        final SheetGrid grid = new SheetGrid(sheet.getCellWidth(),
                                             sheet.getCellHeight(),
                                             sheet.getColumns(),
                                             sheet.getRows(),
                                             sheet.getMargin(),
                                             sheet.getSpacing());
        final int count = tileset.getTileCount();
        final TileProperties tiles = new TileProperties(count);
        for (int tile = 0; tile < count; tile++)
        {
            final TileCollision collision = tileset.getCollision(tile);
            if (collision == TileCollision.SLOPE)
            {
                tiles.setSlope(tile, tileset.getSlopeLeft(tile), tileset.getSlopeRight(tile));
            }
            else
            {
                tiles.setCollision(tile, collision);
            }
            tiles.setSides(tile, tileset.getSides(tile));
            tiles.setMarks(tile, tileset.getMarks(tile));
            tiles.setAnimation(tile, tileset.getAnimation(tile));
        }
        tiles.setImageOffset(tileset.getImageOffsetX(), tileset.getImageOffsetY());
        return new TilesetDefinition(sheet.getImage().getKey(),
                                     grid,
                                     tiles,
                                     tileset.getAutoTileRulesKey(),
                                     tileset.getAutoTileRules(),
                                     null);
    }

    /** The key of the image. */
    private final ResourceKey image;
    /** The grid of the sheet, its columns and rows given. */
    private final SheetGrid grid;
    /** The properties of the tiles. */
    private final TileProperties tiles;
    /** The key of the auto-tiling rules file, {@code null} for none. */
    private final ResourceKey rulesKey;
    /** The auto-tiling rules, {@link AutoTileRules#NONE} for none. */
    private final AutoTileRules rules;
    /** The object the definition was read from, for the location of the errors, {@code null} for none. */
    private final Configuration source;

    /**
     * Creates a definition.
     *
     * @param image The key of the image.
     * @param grid The grid of the sheet, its columns and rows given.
     * @param tiles The properties of the tiles, owned by the definition: one per cell of the grid, or fewer for a
     *            Tiled tileset whose last row is not full.
     * @param rulesKey The key of the auto-tiling rules file, {@code null} for none.
     * @param rules The auto-tiling rules, {@link AutoTileRules#NONE} for none.
     * @param source The object the definition was read from, for the location of the errors of its sheet, {@code null}
     *            for a definition that comes from no file; plays no part in the equality.
     */
    TilesetDefinition(ResourceKey image,
                      SheetGrid grid,
                      TileProperties tiles,
                      ResourceKey rulesKey,
                      AutoTileRules rules,
                      Configuration source)
    {
        super();

        this.image = image;
        this.grid = grid;
        this.tiles = tiles;
        this.rulesKey = rulesKey;
        this.rules = rules;
        this.source = source;
    }

    /**
     * Returns the object the definition was read from.
     *
     * @return The object, for the location of the errors, {@code null} for a definition that comes from no file.
     */
    Configuration getSource()
    {
        return source;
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
        return tiles.getCount();
    }

    /**
     * Returns the horizontal offset of the images of the tiles in a layout ({@link Tileset#setImageOffset(int, int)}).
     *
     * @return The pixels to the right, {@code 0} by default.
     * @since 11.0.0
     */
    public int getImageOffsetX()
    {
        return tiles.getImageOffsetX();
    }

    /**
     * Returns the vertical offset of the images of the tiles in a layout ({@link Tileset#setImageOffset(int, int)}).
     *
     * @return The pixels up, {@code 0} by default.
     * @since 11.0.0
     */
    public int getImageOffsetY()
    {
        return tiles.getImageOffsetY();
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
        return tiles.getCollision(checkTile(tile));
    }

    /**
     * Returns the height of the surface of a slope tile at its left edge.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The height, a fraction of the side of a cell in {@code [-1, 2]}; {@code 0} for a tile that is not a
     *         slope.
     * @throws IllegalArgumentException If the tile is outside the tileset.
     * @since 11.0.0
     */
    public double getSlopeLeft(int tile)
    {
        return tiles.getSlopeLeft(checkTile(tile));
    }

    /**
     * Returns the height of the surface of a slope tile at its right edge.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The height, a fraction of the side of a cell in {@code [-1, 2]}; {@code 0} for a tile that is not a
     *         slope.
     * @throws IllegalArgumentException If the tile is outside the tileset.
     * @since 11.0.0
     */
    public double getSlopeRight(int tile)
    {
        return tiles.getSlopeRight(checkTile(tile));
    }

    /**
     * Returns the solid sides of a tile.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The mask of {@link com.b3dgs.lionengine.physics.TileSides}, none for a tile without sides, a solid tile
     *         and a one-way tile.
     * @throws IllegalArgumentException If the tile is outside the tileset.
     * @since 11.0.0
     */
    public int getSides(int tile)
    {
        return tiles.getSides(checkTile(tile));
    }

    /**
     * Returns the marks of a tile.
     *
     * @param tile The tile, from {@code 0} to {@link #getTileCount()} minus {@code 1}.
     * @return The mask of 32 marks, {@code 0} for none.
     * @throws IllegalArgumentException If the tile is outside the tileset.
     * @since 11.0.0
     */
    public int getMarks(int tile)
    {
        return tiles.getMarks(checkTile(tile));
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
        return tiles.getAnimation(checkTile(tile));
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
     * phase: the collision of every tile, a slope with its heights, the sides and the marks of every tile, the
     * animation of every tile (a tile without one loses its animation; an animation set starts at its first frame),
     * the offset of the images in a layout,
     * and the auto-tiling rules with the key of their file ({@link Tileset#getAutoTileRulesKey()}). Each map has its
     * own tileset: a change of one map's tileset changes no other map. Nothing is notified.
     *
     * @param target The tileset of an open map, of {@link #getTileCount()} tiles (never {@code null}).
     * @throws IllegalArgumentException If the target is {@code null} or has another number of tiles; nothing is
     *             changed.
     * @throws IllegalStateException If the map is closed.
     * @since 11.0.0
     */
    public void apply(Tileset target)
    {
        Checks.notNull(target, NAME_TILESET);
        final int count = getTileCount();
        if (target.getTileCount() != count)
        {
            throw new IllegalArgumentException("Tileset of another number of tiles: "
                                               + target.getTileCount()
                                               + ", definition "
                                               + count);
        }
        applyTiles(target);
    }

    /**
     * Sets the properties of the tiles, as {@link #apply(Tileset)}, on a tileset that may have more tiles: those above
     * the tiles of the definition are left as they are.
     *
     * @param target The tileset of an open map, of at least {@link #getTileCount()} tiles.
     */
    void applyTiles(Tileset target)
    {
        final int count = getTileCount();
        target.setAutoTileRules(rules, rulesKey);
        target.setImageOffset(tiles.getImageOffsetX(), tiles.getImageOffsetY());
        for (int tile = 0; tile < count; tile++)
        {
            if (tiles.getCollision(tile) == TileCollision.SLOPE)
            {
                target.setSlope(tile, tiles.getSlopeLeft(tile), tiles.getSlopeRight(tile));
            }
            else
            {
                target.setCollision(tile, tiles.getCollision(tile));
            }
            target.setSides(tile, tiles.getSides(tile));
            target.setMarks(tile, tiles.getMarks(tile));
            target.setAnimation(tile, tiles.getAnimation(tile));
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
               && tiles.equals(other.tiles);
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(image, grid, rulesKey, tiles);
    }
}
