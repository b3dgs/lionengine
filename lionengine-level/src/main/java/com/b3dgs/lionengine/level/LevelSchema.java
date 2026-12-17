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

import java.util.List;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * The parameters of a level file, declared once: names, types, units, ranges and defaults, read through them by the
 * reader and written in their order by the writer (REQ-EDIT-008, REQ-EDIT-002, ADR-0331, ADR-0380).
 *
 * <p>
 * A layer is a tile layer ({@code tileset}, {@code rows}) or an object layer ({@code objects}, {@code shapes}), an
 * object names a file or a registry id, a shape is one of four: alternatives of their schemas (ADR-0338). The members
 * of the layers, the objects, the shapes and the emitters are named with their path in the errors
 * ({@code layers.objects.x}). The rules beyond the schemas (the cells of the rows, the size of a rectangle, the names
 * of the layers unique, the keys valid, the level properties) are checked by the reader.
 * </p>
 */
final class LevelSchema
{
    /** Member of a layer, an object and a shape: its name. */
    private static final String NAME = "name";
    /** Member of an object and an emitter: its file. */
    private static final String FILE = "file";
    /** Member of an object and an emitter: its horizontal position. */
    private static final String X = "x";
    /** Member of an object and an emitter: its vertical position. */
    private static final String Y = "y";
    /** Description of a horizontal position. */
    private static final String X_TEXT = "Horizontal position, in meters from the left of the level.";
    /** Description of a vertical position. */
    private static final String Y_TEXT = "Vertical position, in meters from the bottom of the level, Y up.";
    /** The numbers of a point: its two coordinates. */
    private static final int POINT_COUNT = 2;
    /** The numbers of a rectangle. */
    private static final int RECTANGLE_COUNT = 4;
    /** The fewest points of a polygon. */
    private static final int POLYGON_POINTS = 3;
    /** The fewest points of a polyline. */
    private static final int POLYLINE_POINTS = 2;

    /** The members of a particle emitter. */
    static final Schema EMITTER = new Schema();
    /** The particle file of an emitter. */
    static final Parameter<String> EMITTER_FILE = EMITTER.resourceKey(FILE)
                                                         .description("Resource key of the particle file"
                                                                      + " (lionengine.particles).")
                                                         .required();
    /** The horizontal position of an emitter. */
    static final Parameter<Double> EMITTER_X = EMITTER.real(X).unit(Unit.METERS).description(X_TEXT).required();
    /** The vertical position of an emitter. */
    static final Parameter<Double> EMITTER_Y = EMITTER.real(Y).unit(Unit.METERS).description(Y_TEXT).required();

    /** The members of a shape. */
    static final Schema SHAPE = new Schema();
    /** The name of a shape. */
    static final Parameter<String> SHAPE_NAME = SHAPE.text(NAME)
                                                     .description("Name of the shape, the name a game finds it by.")
                                                     .minLength(1)
                                                     .required();
    /** A point. */
    static final Parameter<List<Double>> POINT = SHAPE.real("point")
                                                      .unit(Unit.METERS)
                                                      .list()
                                                      .minCount(POINT_COUNT)
                                                      .maxCount(POINT_COUNT)
                                                      .description("A point: [x, y], in meters, Y up.")
                                                      .required();
    /** A rectangle. */
    static final Parameter<List<Double>> RECTANGLE = SHAPE.real("rectangle")
                                                          .unit(Unit.METERS)
                                                          .list()
                                                          .minCount(RECTANGLE_COUNT)
                                                          .maxCount(RECTANGLE_COUNT)
                                                          .description("A rectangle: [x, y, width, height], its"
                                                                       + " bottom-left corner and its positive size,"
                                                                       + " in meters, Y up.")
                                                          .required();
    /** A polygon. */
    static final Parameter<List<List<Double>>> POLYGON = SHAPE.real("polygon")
                                                              .unit(Unit.METERS)
                                                              .list()
                                                              .minCount(POINT_COUNT)
                                                              .maxCount(POINT_COUNT)
                                                              .list()
                                                              .minCount(POLYGON_POINTS)
                                                              .description("A closed polygon: three points [x, y]"
                                                                           + " or more, in meters, Y up.")
                                                              .required();
    /** A polyline. */
    static final Parameter<List<List<Double>>> POLYLINE = SHAPE.real("polyline")
                                                               .unit(Unit.METERS)
                                                               .list()
                                                               .minCount(POINT_COUNT)
                                                               .maxCount(POINT_COUNT)
                                                               .list()
                                                               .minCount(POLYLINE_POINTS)
                                                               .description("An open polyline: two points [x, y] or"
                                                                            + " more, in meters, Y up.")
                                                               .required();
    /** The kind of a shape, in the order of {@link LevelShape.Kind}. */
    static final Alternatives SHAPE_KIND = SHAPE.alternatives("shape")
                                                .description("Kind of the shape.")
                                                .alternative(POINT.getName(), POINT)
                                                .alternative(RECTANGLE.getName(), RECTANGLE)
                                                .alternative(POLYGON.getName(), POLYGON)
                                                .alternative(POLYLINE.getName(), POLYLINE)
                                                .required();

    /** The members of a placed object. */
    static final Schema OBJECT = new Schema();
    /** The object definition file of an object. */
    static final Parameter<String> OBJECT_FILE = OBJECT.resourceKey(FILE)
                                                       .description("Resource key of the object definition file"
                                                                    + " (lionengine.object).")
                                                       .required();
    /** The registry id of an object. */
    static final Parameter<String> OBJECT_ID = OBJECT.registryId("id")
                                                     .description("Registry id of the object kind of the game,"
                                                                  + " namespace:name.")
                                                     .required();
    /** The definition of an object: a file or a registry id. */
    static final Alternatives DEFINITION = OBJECT.alternatives("definition")
                                                 .description("Definition of the object: an object definition file"
                                                              + " or a registry id.")
                                                 .alternative(FILE, OBJECT_FILE)
                                                 .alternative(OBJECT_ID.getName(), OBJECT_ID)
                                                 .required();
    /** The name of an object. */
    static final Parameter<String> OBJECT_NAME = OBJECT.text(NAME)
                                                       .description("Name of the object, not unique: a game finds the"
                                                                    + " objects of a name.")
                                                       .minLength(1)
                                                       .optional();
    /** The horizontal position of an object. */
    static final Parameter<Double> OBJECT_X = OBJECT.real(X).unit(Unit.METERS).description(X_TEXT).required();
    /** The vertical position of an object. */
    static final Parameter<Double> OBJECT_Y = OBJECT.real(Y).unit(Unit.METERS).description(Y_TEXT).required();
    /** The values of an object over its definition. */
    static final Parameter<JsonValue> VALUES = OBJECT.value("values")
                                                     .description("Values over the definition, an object: for a file,"
                                                                  + " by trait id the parameters that differ; for a"
                                                                  + " registry id, the parameters of its factory.")
                                                     .optional();

    /** The members of a layer. */
    static final Schema LAYER = new Schema();
    /** The name of a layer. */
    static final Parameter<String> LAYER_NAME = LAYER.text(NAME)
                                                     .description("Name of the layer, unique in the level: the name a"
                                                                  + " game finds it by.")
                                                     .minLength(1)
                                                     .required();
    /** The tileset of a tile layer. */
    static final Parameter<String> TILESET = LAYER.resourceKey("tileset")
                                                  .description("Resource key of the tileset file of the layer"
                                                               + " (lionengine.tileset).")
                                                  .required();
    /** The rows of a tile layer. */
    static final Parameter<List<String>> ROWS = LAYER.text("rows")
                                                     .list()
                                                     .description("Rows of cells from the bottom row, one text a row"
                                                                  + " of the width of the level, the cells separated"
                                                                  + " by a space: . for an empty cell, else the tile"
                                                                  + " index followed by d, h and v for its flips.")
                                                     .required();
    /** The own marks of the cells of a tile layer (REQ-MAP-023, ADR-0424). */
    static final Parameter<List<String>> MARKS = LAYER.text("marks")
                                                      .list()
                                                      .description("Own marks of the cells from the bottom row, one"
                                                                   + " text a row of the width of the level, the cells"
                                                                   + " separated by a space: . for a cell without mark,"
                                                                   + " else the mask of its marks in lower-case"
                                                                   + " hexadecimal, 1 the mark 0, 80000000 the mark"
                                                                   + " 31.")
                                                      .optional();
    /** The objects of an object layer. */
    static final Parameter<List<Configuration>> OBJECTS = LAYER.object("objects", OBJECT)
                                                               .dottedNames()
                                                               .list()
                                                               .description("Objects placed in the layer.")
                                                               .required();
    /** The shapes of an object layer. */
    static final Parameter<List<Configuration>> SHAPES = LAYER.object("shapes", SHAPE)
                                                              .dottedNames()
                                                              .list()
                                                              .description("Named points, rectangles, polygons and"
                                                                           + " polylines of the layer.")
                                                              .defaultValue(List.of());
    /** The kind of a layer: tiles or objects. */
    static final Alternatives LAYER_KIND = LAYER.alternatives("layer")
                                                .description("Kind of the layer: a tile layer or an object layer.")
                                                .alternative("tiles", TILESET, ROWS, MARKS)
                                                .alternative(OBJECTS.getName(), OBJECTS, SHAPES)
                                                .required();

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The kind of the file. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, LevelReader.FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version of the file. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(1)
                                                         .max(LevelReader.VERSION)
                                                         .required();
    /** The width of the level. */
    static final Parameter<Integer> WIDTH = SCHEMA.integer("width")
                                                  .description("Width of the level, in tiles: the cells of a row.")
                                                  .basic()
                                                  .min(1)
                                                  .step(1)
                                                  .required();
    /** The height of the level. */
    static final Parameter<Integer> HEIGHT = SCHEMA.integer("height")
                                                   .description("Height of the level, in tiles: the rows of a tile"
                                                                + " layer.")
                                                   .basic()
                                                   .min(1)
                                                   .step(1)
                                                   .required();
    /** The tile size of the level. */
    static final Parameter<Double> TILE_SIZE = SCHEMA.real("tileSize")
                                                     .unit(Unit.METERS)
                                                     .description("Side of a tile, in meters.")
                                                     .min(Double.MIN_VALUE)
                                                     .defaultValue(TileMap.DEFAULT_TILE_SIZE);
    /** The layers of the level. */
    static final Parameter<List<Configuration>> LAYERS = SCHEMA.object("layers", LAYER)
                                                               .dottedNames()
                                                               .list()
                                                               .description("Layers, in drawing order from the"
                                                                            + " bottom.")
                                                               .basic()
                                                               .defaultValue(List.of());
    /** The level properties. */
    static final Parameter<JsonValue> PROPERTIES = SCHEMA.value("properties")
                                                         .description("Values of the level properties, an object read"
                                                                      + " through the schema the game gives for its"
                                                                      + " levels.")
                                                         .optional();
    /** The particle emitters of the level. */
    static final Parameter<List<Configuration>> PARTICLES = SCHEMA.object("particles", EMITTER)
                                                                  .dottedNames()
                                                                  .list()
                                                                  .description("Particle emitters of the level.")
                                                                  .defaultValue(List.of());
    /** The backgrounds of the level. */
    static final Parameter<List<String>> BACKGROUNDS = SCHEMA.resourceKey("backgrounds")
                                                             .list()
                                                             .description("Resource keys of the background files"
                                                                          + " (lionengine.background), drawn from the"
                                                                          + " first.")
                                                             .defaultValue(List.of());
    /** The music of the level. */
    static final Parameter<String> MUSIC = SCHEMA.resourceKey("music")
                                                 .description("Resource key of the music of the level, a long"
                                                              + " sound.")
                                                 .optional();

    static
    {
        SCHEMA.close();
    }

    /**
     * Private constructor.
     */
    private LevelSchema()
    {
        throw new UnsupportedOperationException();
    }
}
