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
package com.b3dgs.lionengine.graphics;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * The parameters of a background file, declared once: names, types, units, ranges, steps and defaults, read through
 * them by {@link BackgroundDefinitionFile} (REQ-EDIT-002, REQ-DEF-002, ADR-0331, ADR-0355).
 *
 * <p>
 * The defaults are those of the setters of {@link ParallaxLayer} and {@link PerspectiveLayer}; the ranges of the
 * factors ({@code [0, 2]}) and of the scales (above {@code 0}) are those of the file, narrower than what the setters
 * accept, so that a slider is usable. A member of a group is named with its path in the errors
 * ({@code parallax.factor.x}). The basic parameters, the ones a person tunes first on a small screen, are the horizon,
 * the two lists, the factors and the scales of a layer, its vertical offset and the drift of a plane: the depth of the
 * view. The rules between members ({@code follow} without {@code factor.x} and naming a plane, the names unique in the
 * file) are checked by the reader.
 * </p>
 *
 * @since 11.0.0
 */
final class BackgroundSchema
{
    /** Value of an anchor and of an alignment: the top of the frame, or of the image. */
    static final String TOP = "TOP";
    /** Value of an anchor: the horizon. */
    static final String HORIZON = "HORIZON";
    /** Value of an alignment: the bottom of the image. */
    static final String BOTTOM = "BOTTOM";

    /** Member of a group: the horizontal value. */
    private static final String X = "x";
    /** Member of a group: the vertical value. */
    private static final String Y = "y";
    /** Member of a layer: its name. */
    private static final String NAME = "name";
    /** Member of a layer: its image. */
    private static final String IMAGE = "image";
    /** Member of a layer: its factors. */
    private static final String FACTOR = "factor";
    /** Member of a layer: its anchor. */
    private static final String ANCHOR = "anchor";
    /** Member of a layer: its drift. */
    private static final String DRIFT = "drift";
    /** Member of a layer: its render layer. */
    private static final String LAYER = "layer";
    /** Member of a group of a plane: the value of its near edge. */
    private static final String NEAR = "near";
    /** Description of a name. */
    private static final String NAME_TEXT = "Name of the layer, unique in the file: the label of its page and the"
                                            + " name a game finds it by.";
    /** Description of an image. */
    private static final String IMAGE_TEXT = "Resource key of the image of the layer.";
    /** Description of a vertical factor. */
    private static final String FACTOR_Y_TEXT = "Part of the vertical scroll the layer follows.";
    /** Description of a horizontal offset. */
    private static final String X_TEXT = "Horizontal position of the left edge at a scroll of 0.";
    /** Description of a vertical offset. */
    private static final String Y_TEXT = "Vertical position at a scroll of 0, Y down, from the top of the frame or"
                                         + " from the horizon.";
    /** Description of an anchor. */
    private static final String ANCHOR_TEXT = "Where y counts from: the top of the frame or the horizon.";
    /** Description of a render layer. */
    private static final String LAYER_TEXT = "Render layer of the commands.";
    /** Most characters of a name. */
    private static final int NAME_LENGTH = 32;
    /** Largest factor of a file. */
    private static final double FACTOR_MAX = 2.0;
    /** Step of a factor. */
    private static final double FACTOR_STEP = 0.01;
    /** Step of a scale. */
    private static final double SCALE_STEP = 0.05;
    /** Step of a position and of a speed, in pixels or pixels per second. */
    private static final double PIXEL_STEP = 1.0;

    /** The members of the {@code factor} group of a parallax layer. */
    static final Schema PARALLAX_FACTORS = new Schema();
    /** The horizontal factor of a parallax layer. */
    static final Parameter<Double> FACTOR_X = PARALLAX_FACTORS.real(X)
                                                              .description("Part of the horizontal scroll the layer"
                                                                           + " follows: 0 still, 1 with the world;"
                                                                           + " not with follow.")
                                                              .min(0.0)
                                                              .max(FACTOR_MAX)
                                                              .step(FACTOR_STEP)
                                                              .defaultValue(1.0);
    /** The vertical factor of a parallax layer. */
    static final Parameter<Double> FACTOR_Y = PARALLAX_FACTORS.real(Y)
                                                              .description(FACTOR_Y_TEXT)
                                                              .min(0.0)
                                                              .max(FACTOR_MAX)
                                                              .step(FACTOR_STEP)
                                                              .defaultValue(1.0);

    /** The members of the {@code drift} group of a parallax layer. */
    static final Schema DRIFTS = new Schema();
    /** The horizontal drift speed. */
    static final Parameter<Double> DRIFT_X = DRIFTS.real(X)
                                                   .unit(Unit.PIXELS_PER_SECOND)
                                                   .description("Horizontal speed of the layer by itself, positive to"
                                                                + " the right.")
                                                   .step(PIXEL_STEP)
                                                   .defaultValue(0.0);
    /** The vertical drift speed. */
    static final Parameter<Double> DRIFT_Y = DRIFTS.real(Y)
                                                   .unit(Unit.PIXELS_PER_SECOND)
                                                   .description("Vertical speed of the layer by itself, positive up.")
                                                   .step(PIXEL_STEP)
                                                   .defaultValue(0.0);

    /** The members of the {@code repeat} group of a parallax layer. */
    static final Schema REPEATS = new Schema();
    /** The horizontal repetition. */
    static final Parameter<Boolean> REPEAT_X = REPEATS.bool(X)
                                                      .description("Whether the image repeats side by side.")
                                                      .defaultValue(Boolean.TRUE);
    /** The vertical repetition. */
    static final Parameter<Boolean> REPEAT_Y = REPEATS.bool(Y)
                                                      .description("Whether the image repeats one above the other.")
                                                      .defaultValue(Boolean.FALSE);

    /** The members of an element of the {@code bands} list of a parallax layer. */
    static final Schema BAND = new Schema();
    /** The rows of a band. */
    static final Parameter<Integer> BAND_LINES = BAND.integer("lines")
                                                     .unit(Unit.PIXELS)
                                                     .description("Rows of the image in the band, under the band"
                                                                  + " before, or from the top of the image.")
                                                     .min(1)
                                                     .step(1)
                                                     .required();
    /** The horizontal factor of a band. */
    static final Parameter<Double> BAND_FACTOR = BAND.real(FACTOR)
                                                     .description("Part of the horizontal scroll the rows of the"
                                                                  + " band follow: 0 still, 1 with the world.")
                                                     .min(0.0)
                                                     .max(FACTOR_MAX)
                                                     .step(FACTOR_STEP)
                                                     .required();

    /** The members of a parallax layer. */
    static final Schema PARALLAX_LAYER = new Schema();
    /** The name of a parallax layer. */
    static final Parameter<String> PARALLAX_NAME = PARALLAX_LAYER.text(NAME)
                                                                 .description(NAME_TEXT)
                                                                 .minLength(1)
                                                                 .maxLength(NAME_LENGTH)
                                                                 .required();
    /** The image of a parallax layer. */
    static final Parameter<String> PARALLAX_IMAGE = PARALLAX_LAYER.resourceKey(IMAGE)
                                                                  .description(IMAGE_TEXT)
                                                                  .required();
    /** The factors of a parallax layer. */
    static final Parameter<Configuration> PARALLAX_FACTOR = PARALLAX_LAYER.object(FACTOR, PARALLAX_FACTORS)
                                                                          .dottedNames()
                                                                          .description("Parts of the scroll the layer"
                                                                                       + " follows.")
                                                                          .basic()
                                                                          .defaultValue(null);
    /** The bands of a parallax layer. */
    static final Parameter<List<Configuration>> BANDS = PARALLAX_LAYER.object("bands", BAND)
                                                                      .dottedNames()
                                                                      .list()
                                                                      .description("Horizontal bands of the image"
                                                                                   + " from its top, each following"
                                                                                   + " its own part of the"
                                                                                   + " horizontal scroll; the rows"
                                                                                   + " under the last band follow the"
                                                                                   + " factor of the layer.")
                                                                      .defaultValue(List.of());
    /** The plane a parallax layer follows. */
    static final Parameter<String> FOLLOW = PARALLAX_LAYER.text("follow")
                                                          .description("Name of a plane whose far edge the layer"
                                                                       + " follows horizontally, in place of"
                                                                       + " factor.x.")
                                                          .optional();
    /** The horizontal offset of a parallax layer. */
    static final Parameter<Double> PARALLAX_X = PARALLAX_LAYER.real(X)
                                                              .unit(Unit.PIXELS)
                                                              .description(X_TEXT)
                                                              .step(PIXEL_STEP)
                                                              .defaultValue(0.0);
    /** The vertical offset of a parallax layer. */
    static final Parameter<Double> PARALLAX_Y = PARALLAX_LAYER.real(Y)
                                                              .unit(Unit.PIXELS)
                                                              .description(Y_TEXT)
                                                              .basic()
                                                              .step(PIXEL_STEP)
                                                              .defaultValue(0.0);
    /** The anchor of a parallax layer. */
    static final Parameter<String> PARALLAX_ANCHOR = PARALLAX_LAYER.choice(ANCHOR, TOP, HORIZON)
                                                                   .description(ANCHOR_TEXT)
                                                                   .defaultValue(TOP);
    /** The alignment of a parallax layer. */
    static final Parameter<String> ALIGN = PARALLAX_LAYER.choice("align", TOP, BOTTOM)
                                                         .description("The edge of the image y places: its top or its"
                                                                      + " bottom.")
                                                         .defaultValue(TOP);
    /** The drift of a parallax layer. */
    static final Parameter<Configuration> PARALLAX_DRIFT = PARALLAX_LAYER.object(DRIFT, DRIFTS)
                                                                         .dottedNames()
                                                                         .description("Speed of the layer by itself.")
                                                                         .defaultValue(null);
    /** The repetition of a parallax layer. */
    static final Parameter<Configuration> REPEAT = PARALLAX_LAYER.object("repeat", REPEATS)
                                                                 .dottedNames()
                                                                 .description("Axes on which the image repeats.")
                                                                 .defaultValue(null);
    /** The render layer of a parallax layer. */
    static final Parameter<Integer> PARALLAX_LAYER_INDEX = PARALLAX_LAYER.integer(LAYER)
                                                                         .description(LAYER_TEXT)
                                                                         .step(1)
                                                                         .defaultValue(0);

    /** The members of the {@code factor} group of a plane. */
    static final Schema PLANE_FACTORS = new Schema();
    /** The speed of the near edge of a plane. */
    static final Parameter<Double> FACTOR_NEAR = PLANE_FACTORS.real(NEAR)
                                                              .description("Speed of the near edge relative to the"
                                                                           + " horizontal scroll: 0 still, 1 with the"
                                                                           + " world.")
                                                              .min(0.0)
                                                              .max(FACTOR_MAX)
                                                              .step(FACTOR_STEP)
                                                              .defaultValue(1.0);
    /** The vertical factor of a plane. */
    static final Parameter<Double> PLANE_FACTOR_Y = PLANE_FACTORS.real(Y)
                                                                 .description(FACTOR_Y_TEXT)
                                                                 .min(0.0)
                                                                 .max(FACTOR_MAX)
                                                                 .step(FACTOR_STEP)
                                                                 .defaultValue(1.0);

    /** The members of the {@code scale} group of a plane. */
    static final Schema SCALES = new Schema();
    /** The scale of the far edge. */
    static final Parameter<Double> SCALE_FAR = SCALES.real("far")
                                                     .description("Frame pixels per texel of the far edge.")
                                                     .min(Double.MIN_VALUE)
                                                     .step(SCALE_STEP)
                                                     .defaultValue(1.0);
    /** The scale of the near edge. */
    static final Parameter<Double> SCALE_NEAR = SCALES.real(NEAR)
                                                      .description("Frame pixels per texel of the near edge.")
                                                      .min(Double.MIN_VALUE)
                                                      .step(SCALE_STEP)
                                                      .defaultValue(1.0);

    /** The members of a plane. */
    static final Schema PLANE = new Schema();
    /** The name of a plane. */
    static final Parameter<String> PLANE_NAME = PLANE.text(NAME)
                                                     .description(NAME_TEXT)
                                                     .minLength(1)
                                                     .maxLength(NAME_LENGTH)
                                                     .required();
    /** The image of a plane. */
    static final Parameter<String> PLANE_IMAGE = PLANE.resourceKey(IMAGE).description(IMAGE_TEXT).required();
    /** The orientation of a plane. */
    static final Parameter<String> ORIENTATION = PLANE.choice("orientation",
                                                             names(PerspectiveLayer.Orientation.values()))
                                                      .description("Side of the view: a floor or a ceiling.")
                                                      .defaultValue(PerspectiveLayer.Orientation.FLOOR.name());
    /** The factors of a plane. */
    static final Parameter<Configuration> PLANE_FACTOR = PLANE.object(FACTOR, PLANE_FACTORS)
                                                              .dottedNames()
                                                              .description("Parts of the scroll the plane follows.")
                                                              .basic()
                                                              .defaultValue(null);
    /** The scales of a plane. */
    static final Parameter<Configuration> SCALE = PLANE.object("scale", SCALES)
                                                       .dottedNames()
                                                       .description("Scales of the far and of the near edge: their"
                                                                    + " ratio is the depth of the view.")
                                                       .basic()
                                                       .defaultValue(null);
    /** The horizontal offset of a plane. */
    static final Parameter<Double> PLANE_X = PLANE.real(X)
                                                  .unit(Unit.PIXELS)
                                                  .description(X_TEXT)
                                                  .step(PIXEL_STEP)
                                                  .defaultValue(0.0);
    /** The vertical offset of a plane. */
    static final Parameter<Double> PLANE_Y = PLANE.real(Y)
                                                  .unit(Unit.PIXELS)
                                                  .description(Y_TEXT)
                                                  .basic()
                                                  .step(PIXEL_STEP)
                                                  .defaultValue(0.0);
    /** The anchor of a plane. */
    static final Parameter<String> PLANE_ANCHOR = PLANE.choice(ANCHOR, TOP, HORIZON)
                                                       .description(ANCHOR_TEXT)
                                                       .defaultValue(TOP);
    /** The drift of a plane. */
    static final Parameter<Double> PLANE_DRIFT = PLANE.real(DRIFT)
                                                      .unit(Unit.PIXELS_PER_SECOND)
                                                      .description("Speed of the near edge of the plane by itself,"
                                                                   + " positive to the right.")
                                                      .basic()
                                                      .step(PIXEL_STEP)
                                                      .defaultValue(0.0);
    /** The vanishing point of a plane. */
    static final Parameter<Double> VANISHING = PLANE.real("vanishing")
                                                    .unit(Unit.PIXELS)
                                                    .description("Vanishing point, from the left edge of the plane;"
                                                                 + " the center of its width when absent.")
                                                    .step(PIXEL_STEP)
                                                    .optional();
    /** The width of a plane. */
    static final Parameter<Integer> WIDTH = PLANE.integer("width")
                                                 .unit(Unit.PIXELS)
                                                 .description("Width of the plane; the width of the frame when"
                                                              + " absent.")
                                                 .min(1)
                                                 .step(1)
                                                 .optional();
    /** The render layer of a plane. */
    static final Parameter<Integer> PLANE_LAYER = PLANE.integer(LAYER).description(LAYER_TEXT).step(1).defaultValue(0);

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The kind of the file. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, BackgroundLoader.FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version of the file. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(1)
                                                         .max(BackgroundLoader.VERSION)
                                                         .required();
    /** The horizon. */
    static final Parameter<Integer> HORIZON_LINE = SCHEMA.integer("horizon")
                                                         .unit(Unit.PIXELS)
                                                         .description("Screen row the layers anchored to the horizon"
                                                                      + " are placed from, Y down.")
                                                         .basic()
                                                         .min(0)
                                                         .step(1)
                                                         .defaultValue(0);
    /** The parallax layers. */
    static final Parameter<List<Configuration>> PARALLAX = SCHEMA.object("parallax", PARALLAX_LAYER)
                                                                 .dottedNames()
                                                                 .list()
                                                                 .description("Parallax layers, drawn in order.")
                                                                 .basic()
                                                                 .defaultValue(List.of());
    /** The planes. */
    static final Parameter<List<Configuration>> PERSPECTIVE = SCHEMA.object("perspective", PLANE)
                                                                    .dottedNames()
                                                                    .list()
                                                                    .description("Planes in perspective, drawn after"
                                                                                 + " the parallax layers, in order.")
                                                                    .basic()
                                                                    .defaultValue(List.of());

    static
    {
        SCHEMA.close();
    }

    /**
     * Gives the names of the values of an enumeration.
     *
     * @param values The values.
     * @return The names, in order.
     */
    private static String[] names(Enum<?>[] values)
    {
        final String[] names = new String[values.length];
        for (int i = 0; i < values.length; i++)
        {
            names[i] = values[i].name();
        }
        return names;
    }

    /**
     * Private constructor.
     */
    private BackgroundSchema()
    {
        throw new UnsupportedOperationException();
    }
}
