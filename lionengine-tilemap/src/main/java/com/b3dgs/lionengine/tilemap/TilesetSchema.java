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

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.graphics.AnimationLoop;
import com.b3dgs.lionengine.physics.Slope;

/**
 * The parameters of a tileset file, declared once: names, types, units, ranges and requirements, read by
 * {@link TilesetLoader} (REQ-MAP-020, REQ-MAP-021, REQ-MAP-022, REQ-MAP-023, REQ-EDIT-002, ADR-0331, ADR-0388,
 * ADR-0424).
 *
 * <p>
 * The image and its grid have the members of a sheet file, but {@code columns} and {@code rows} are required: the
 * number of tiles is known without the image. The upper bound of a tile and of a frame is that number, which no schema
 * knows: it is checked by the reader, as the heights of a slope tile, required on a slope tile only and refused on
 * another, the sides of a tile, refused on a solid or one-way tile, the top refused on a slope tile, each side given
 * once, and the tile of an entry given once.
 * </p>
 */
final class TilesetSchema
{
    /** Name of the tile of an entry. */
    private static final String TILE_NAME = "tile";
    /** End of the description of a tile below the tile count. */
    private static final String BELOW_COUNT = " below the number of tiles, columns times rows.";
    /** End of the description of a slope height. */
    private static final String HEIGHT = " of a slope tile, a fraction of the side of a cell in [-1, 2], required on a"
                                         + " slope tile only.";
    /** End of the description of an offset of the images. */
    private static final String CELL_CORNER = " cell, in an isometric or hexagonal level; ignored in a square one.";
    /** The highest mark. */
    private static final int MAX_MARK = Integer.SIZE - 1;

    /** The parameters of the animation of a tile. */
    static final Schema ANIMATION = new Schema();
    /** The frames of an animation, tiles in play order. */
    static final Parameter<List<Integer>> FRAMES = ANIMATION.integer("frames")
                                                             .min(0)
                                                             .list()
                                                             .minCount(1)
                                                             .description("Tiles of the frames, in play order, at"
                                                                          + " least one, each" + BELOW_COUNT)
                                                             .required();
    /** The duration of every frame. */
    static final Parameter<Double> FRAME_DURATION = ANIMATION.real("frameDuration")
                                                             .unit(Unit.SECONDS)
                                                             .description("Duration of every frame, positive.")
                                                             .min(Double.MIN_VALUE)
                                                             .max(Double.MAX_VALUE)
                                                             .required();
    /** The duration of each frame. */
    static final Parameter<List<Double>> FRAME_DURATIONS = ANIMATION.real("frameDurations")
                                                                    .unit(Unit.SECONDS)
                                                                    .min(Double.MIN_VALUE)
                                                                    .max(Double.MAX_VALUE)
                                                                    .list()
                                                                    .sameCount(FRAMES)
                                                                    .description("Duration of each frame, one per"
                                                                                 + " frame, positive, over"
                                                                                 + " frameDuration.")
                                                                    .optional();
    /** The loop mode of an animation. */
    static final Parameter<String> LOOP = ANIMATION.choice("loop", loops())
                                                   .description("What follows the last frame.")
                                                   .required();

    /** The parameters of the entry of a tile. */
    static final Schema TILE = new Schema();
    /** The tile of an entry. */
    static final Parameter<Integer> TILE_INDEX = TILE.integer(TILE_NAME)
                                                     .description("Tile of the entry, a cell of the grid from the"
                                                                  + " top-left one, given once," + BELOW_COUNT)
                                                     .min(0)
                                                     .required();
    /** The collision of a tile. */
    static final Parameter<String> COLLISION = TILE.choice("collision",
                                                           TilesetDefinition.EMPTY,
                                                           TilesetDefinition.SOLID,
                                                           TilesetDefinition.ONE_WAY,
                                                           TilesetDefinition.SLOPE)
                                                   .description("Collision of the tile.")
                                                   .defaultValue(TilesetDefinition.EMPTY);
    /** The height of a slope at the left edge of its tile. */
    static final Parameter<Double> SLOPE_LEFT = TILE.real("slopeLeft")
                                                    .description("Height of the surface at the left edge" + HEIGHT)
                                                    .min(Double.valueOf(Slope.MIN_HEIGHT))
                                                    .max(Double.valueOf(Slope.MAX_HEIGHT))
                                                    .optional();
    /** The height of a slope at the right edge of its tile. */
    static final Parameter<Double> SLOPE_RIGHT = TILE.real("slopeRight")
                                                     .description("Height of the surface at the right edge" + HEIGHT)
                                                     .min(Double.valueOf(Slope.MIN_HEIGHT))
                                                     .max(Double.valueOf(Slope.MAX_HEIGHT))
                                                     .optional();
    /** The solid sides of a tile. */
    static final Parameter<List<String>> SIDES = TILE.choice("sides",
                                                             TilesetDefinition.LEFT,
                                                             TilesetDefinition.RIGHT,
                                                             TilesetDefinition.TOP,
                                                             TilesetDefinition.BOTTOM)
                                                     .list()
                                                     .description("Solid sides of an empty or slope tile, each at most"
                                                                  + " once, blocking a mover crossing it from"
                                                                  + " outside; the top refused on a slope tile, none"
                                                                  + " on a solid or one-way tile.")
                                                     .defaultValue(List.of());
    /** The marks of a tile. */
    static final Parameter<List<Integer>> MARKS = TILE.integer("marks")
                                                      .min(0)
                                                      .max(MAX_MARK)
                                                      .list()
                                                      .description("Marks of the tile, numbers in [0, 31] the game"
                                                                   + " names, beside the own marks of a cell.")
                                                      .defaultValue(List.of());
    /** The animation of a tile. */
    static final Parameter<Configuration> ANIMATION_OF = TILE.object("animation", ANIMATION)
                                                             .description("Animation of the tile, none when absent.")
                                                             .optional();

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The header of the file. */
    static final FormatHeader HEADER = SCHEMA.header(TilesetLoader.FORMAT, TilesetLoader.VERSION);
    /** The image key. */
    static final Parameter<String> IMAGE = SCHEMA.resourceKey("image")
                                                 .description("Resource key of the image of the tiles.")
                                                 .required();
    /** The cell width. */
    static final Parameter<Integer> CELL_WIDTH = SCHEMA.integer("cellWidth")
                                                       .unit(Unit.PIXELS)
                                                       .description("Width of a tile.")
                                                       .min(1)
                                                       .required();
    /** The cell height. */
    static final Parameter<Integer> CELL_HEIGHT = SCHEMA.integer("cellHeight")
                                                        .unit(Unit.PIXELS)
                                                        .description("Height of a tile.")
                                                        .min(1)
                                                        .required();
    /** The number of columns. */
    static final Parameter<Integer> COLUMNS = SCHEMA.integer("columns")
                                                    .description("Number of columns of tiles in the image.")
                                                    .min(1)
                                                    .required();
    /** The number of rows. */
    static final Parameter<Integer> ROWS = SCHEMA.integer("rows")
                                                 .description("Number of rows of tiles in the image.")
                                                 .min(1)
                                                 .required();
    /** The margin. */
    static final Parameter<Integer> MARGIN = SCHEMA.integer("margin")
                                                   .unit(Unit.PIXELS)
                                                   .description("Border around the tiles.")
                                                   .min(0)
                                                   .defaultValue(Integer.valueOf(0));
    /** The spacing. */
    static final Parameter<Integer> SPACING = SCHEMA.integer("spacing")
                                                    .unit(Unit.PIXELS)
                                                    .description("Gap between two tiles.")
                                                    .min(0)
                                                    .defaultValue(Integer.valueOf(0));
    /** The horizontal offset of the images in a layout. */
    static final Parameter<Integer> IMAGE_OFFSET_X = SCHEMA.integer("imageOffsetX")
                                                           .unit(Unit.PIXELS)
                                                           .description("Offset of the images to the right of their"
                                                                        + CELL_CORNER)
                                                           .defaultValue(Integer.valueOf(0));
    /** The vertical offset of the images in a layout. */
    static final Parameter<Integer> IMAGE_OFFSET_Y = SCHEMA.integer("imageOffsetY")
                                                           .unit(Unit.PIXELS)
                                                           .description("Offset of the images over their"
                                                                        + CELL_CORNER)
                                                           .defaultValue(Integer.valueOf(0));
    /** The key of the auto-tiling rules file. */
    static final Parameter<String> RULES = SCHEMA.resourceKey("autoTileRules")
                                                 .description("Resource key of the auto-tiling rules file of the"
                                                              + " tiles (lionengine.autotile), none when absent.")
                                                 .optional();
    /** The entries of the tiles. */
    static final Parameter<List<Configuration>> TILES = SCHEMA.object("tiles", TILE)
                                                              .list()
                                                              .description("Collision, sides, marks and animation"
                                                                           + " of the tiles, a tile not listed empty"
                                                                           + " and still.")
                                                              .defaultValue(List.of());

    static
    {
        SCHEMA.close();
    }

    /**
     * Private constructor.
     */
    private TilesetSchema()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Gives the names of the loop modes, as written in a file.
     *
     * @return The names, in the order of {@link AnimationLoop}.
     */
    private static String[] loops()
    {
        final AnimationLoop[] values = AnimationLoop.values();
        final String[] names = new String[values.length];
        for (int i = 0; i < values.length; i++)
        {
            names[i] = values[i].getName();
        }
        return names;
    }
}
