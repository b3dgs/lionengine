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
 * The parameters of a theme file, declared once: names, types, units, ranges, steps and defaults, read through them by
 * {@link ThemeDefinitionFile} (REQ-RASTER-006, REQ-DEF-002, ADR-0331, ADR-0439).
 *
 * <p>
 * The defaults are those of features/themes.md: a color depth of {@code 8} bits, fades of {@code 16} steps, sky bands
 * of {@code 1} line anchored to the top of the frame, gradation bands of {@code 16} level lines, a tint amount of
 * {@code 0.5}; the sky, the gradation, the background and the water are absent by default. A line is a row of pixels:
 * the lines are in {@link Unit#PIXELS}. A member of a group is named with its path in the errors
 * ({@code sky.stops.line}). The rules between members (stops strictly increasing, a source color of the palette, a
 * group named once, a color depth of {@code 4} or {@code 8}) are checked by the reader.
 * </p>
 *
 * @since 11.0.0
 */
final class ThemeSchema
{
    /** Value of an anchor: the top of the frame. */
    static final String TOP = "TOP";
    /** Value of an anchor: the horizon of the background. */
    static final String HORIZON = "HORIZON";
    /** Color depth of 8 bits per component, the default. */
    static final int DEPTH_FULL = 8;
    /** Color depth of 4 bits per component. */
    static final int DEPTH_LOW = 4;

    /** Member of a stop and of a group: its line. */
    private static final String LINE = "line";
    /** Member of a stop and of a tint: its color. */
    private static final String COLOR = "color";
    /** Member of a group: its band. */
    private static final String BAND = "band";
    /** Member of a group: its stops. */
    private static final String STOPS = "stops";
    /** Description of the color of a stop. */
    private static final String STOP_COLOR_TEXT = "Color at the line of the stop.";
    /** Default number of steps of a fade. */
    private static final int STEPS_DEFAULT = 16;
    /** Largest number of steps of a fade. */
    private static final int STEPS_MAX = 64;
    /** Default height of a band of the gradation, in level lines. */
    private static final int GRADATION_BAND_DEFAULT = 16;
    /** Default amount of a tint. */
    private static final double AMOUNT_DEFAULT = 0.5;
    /** Step of an amount. */
    private static final double AMOUNT_STEP = 0.05;
    /** Most characters of a group name. */
    private static final int GROUP_LENGTH = 32;

    /** The members of a stop of the sky. */
    static final Schema SKY_STOP = new Schema();
    /** The line of a stop of the sky. */
    static final Parameter<Integer> SKY_STOP_LINE = SKY_STOP.integer(LINE)
                                                            .unit(Unit.PIXELS)
                                                            .description("Frame line of the stop, Y down, from the"
                                                                         + " top of the frame or from the horizon.")
                                                            .step(1)
                                                            .required();
    /** The color of a stop of the sky. */
    static final Parameter<Integer> SKY_STOP_COLOR = SKY_STOP.color(COLOR)
                                                             .opaque()
                                                             .description(STOP_COLOR_TEXT)
                                                             .required();

    /** The members of the {@code sky} group. */
    static final Schema SKY = new Schema();
    /** The anchor of the sky. */
    static final Parameter<String> SKY_ANCHOR = SKY.choice("anchor", TOP, HORIZON)
                                                   .description("Where the lines of the stops count from: the top of"
                                                                + " the frame or the horizon of the background.")
                                                   .defaultValue(TOP);
    /** The height of a band of the sky. */
    static final Parameter<Integer> SKY_BAND = SKY.integer(BAND)
                                                  .unit(Unit.PIXELS)
                                                  .description("Height of the bands of one color.")
                                                  .min(1)
                                                  .step(1)
                                                  .defaultValue(1);
    /** The stops of the sky. */
    static final Parameter<List<Configuration>> SKY_STOPS = SKY.object(STOPS, SKY_STOP)
                                                               .dottedNames()
                                                               .list()
                                                               .minCount(1)
                                                               .description("Colors of the sky at lines strictly"
                                                                            + " increasing, interpolated between"
                                                                            + " them.")
                                                               .basic()
                                                               .required();

    /** The members of a stop of the gradation. */
    static final Schema LEVEL_STOP = new Schema();
    /** The line of a stop of the gradation. */
    static final Parameter<Integer> LEVEL_STOP_LINE = LEVEL_STOP.integer(LINE)
                                                                .unit(Unit.PIXELS)
                                                                .description("Level line of the stop, Y down, from"
                                                                             + " the top of the level.")
                                                                .min(0)
                                                                .step(1)
                                                                .required();
    /** The color of a stop of the gradation. */
    static final Parameter<Integer> LEVEL_STOP_COLOR = LEVEL_STOP.color(COLOR)
                                                                 .opaque()
                                                                 .description(STOP_COLOR_TEXT)
                                                                 .required();

    /** The members of an element of the {@code colors} list of the gradation. */
    static final Schema GRADATION_COLOR = new Schema();
    /** The source color an element changes. */
    static final Parameter<Integer> SOURCE = GRADATION_COLOR.color("source")
                                                            .opaque()
                                                            .description("Source color of the palette the stops"
                                                                         + " replace.")
                                                            .required();
    /** The stops of a source color. */
    static final Parameter<List<Configuration>> SOURCE_STOPS = GRADATION_COLOR.object(STOPS, LEVEL_STOP)
                                                                              .dottedNames()
                                                                              .list()
                                                                              .minCount(1)
                                                                              .description("Colors of the source"
                                                                                           + " color at level lines"
                                                                                           + " strictly"
                                                                                           + " increasing.")
                                                                              .required();

    /** The members of the {@code gradation} group. */
    static final Schema GRADATION = new Schema();
    /** The palette of the gradation. */
    static final Parameter<String> PALETTE = GRADATION.resourceKey("palette")
                                                      .description("Resource key of the raster palette image whose"
                                                                   + " first row gives the source colors of the"
                                                                   + " tileset.")
                                                      .required();
    /** The height of a band of the gradation. */
    static final Parameter<Integer> GRADATION_BAND = GRADATION.integer(BAND)
                                                              .unit(Unit.PIXELS)
                                                              .description("Height of the bands of one row, in level"
                                                                           + " lines.")
                                                              .min(1)
                                                              .step(1)
                                                              .defaultValue(GRADATION_BAND_DEFAULT);
    /** The source colors the gradation changes. */
    static final Parameter<List<Configuration>> COLORS = GRADATION.object("colors", GRADATION_COLOR)
                                                                  .dottedNames()
                                                                  .list()
                                                                  .description("Source colors changed by the level"
                                                                               + " line; the others keep their"
                                                                               + " color.")
                                                                  .basic()
                                                                  .defaultValue(List.of());

    /** The members of an element of the {@code tints} list. */
    static final Schema TINT = new Schema();
    /** The group of a tint. */
    static final Parameter<String> GROUP = TINT.text("group")
                                               .description("Name of the group of drawn objects the game tints,"
                                                            + " unique in the list.")
                                               .minLength(1)
                                               .maxLength(GROUP_LENGTH)
                                               .required();
    /** The color of a tint. */
    static final Parameter<Integer> TINT_COLOR = TINT.color(COLOR)
                                                     .opaque()
                                                     .description("Color the group is blended toward.")
                                                     .required();
    /** The amount of a tint. */
    static final Parameter<Double> AMOUNT = TINT.real("amount")
                                                .description("Amount of the blend: 0 none, 1 the color alone.")
                                                .min(0.0)
                                                .max(1.0)
                                                .step(AMOUNT_STEP)
                                                .defaultValue(AMOUNT_DEFAULT);

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The kind of the file. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, ThemeLoader.FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version of the file. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(1)
                                                         .max(ThemeLoader.VERSION)
                                                         .required();
    /** The color depth. */
    static final Parameter<Integer> COLOR_DEPTH = SCHEMA.integer("colorDepth")
                                                        .description("Bits per component of every color of the"
                                                                     + " theme: 8, or 4 to round each component to"
                                                                     + " a multiple of 17.")
                                                        .min(DEPTH_LOW)
                                                        .max(DEPTH_FULL)
                                                        .step(DEPTH_LOW)
                                                        .defaultValue(DEPTH_FULL);
    /** The steps of a fade. */
    static final Parameter<Integer> STEPS = SCHEMA.integer("steps")
                                                  .description("Number of steps of a fade from this theme.")
                                                  .min(2)
                                                  .max(STEPS_MAX)
                                                  .step(1)
                                                  .defaultValue(STEPS_DEFAULT);
    /** The sky. */
    static final Parameter<Configuration> SKY_GROUP = SCHEMA.object("sky", SKY)
                                                            .dottedNames()
                                                            .description("Bands of colors drawn under every layer;"
                                                                         + " nothing when absent.")
                                                            .basic()
                                                            .defaultValue(null);
    /** The gradation. */
    static final Parameter<Configuration> GRADATION_GROUP = SCHEMA.object("gradation", GRADATION)
                                                                  .dottedNames()
                                                                  .description("Colors of the tiles by level line,"
                                                                               + " through a raster palette; none"
                                                                               + " when absent.")
                                                                  .basic()
                                                                  .defaultValue(null);
    /** The tints. */
    static final Parameter<List<Configuration>> TINTS = SCHEMA.object("tints", TINT)
                                                              .dottedNames()
                                                              .list()
                                                              .description("Tints of the groups of drawn objects the"
                                                                           + " game names.")
                                                              .defaultValue(List.of());
    /** The background file. */
    static final Parameter<String> BACKGROUND = SCHEMA.resourceKey("background")
                                                      .description("Resource key of the background file of the"
                                                                   + " theme.")
                                                      .optional();
    /** The water file. */
    static final Parameter<String> WATER = SCHEMA.resourceKey("water")
                                                 .description("Resource key of the water file of the theme.")
                                                 .optional();

    static
    {
        SCHEMA.close();
    }

    /**
     * Private constructor.
     */
    private ThemeSchema()
    {
        throw new UnsupportedOperationException();
    }
}
