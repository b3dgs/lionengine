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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * The parameters of a water file, declared once: names, types, units, ranges, steps and defaults, read through them by
 * {@link WaterDefinition} (REQ-EDIT-002, REQ-DEF-002, ADR-0331, ADR-0357).
 *
 * <p>
 * The defaults are the values of the water of Fox Hop (ADR-0301 decision 4): a surface at rest on the level line
 * {@code 440}, bands of {@code 7} lines, a tide of {@code 2} lines every {@code 6} seconds, a ripple of {@code 2}
 * pixels, {@code 14} lines long, {@code 2} lines per shift, travelling {@code 20} lines per second, a tint
 * {@code #3896E6} at {@code 0.15} and a surface line {@code #ECFAFF} at {@code 0.75}. A line is a row of pixels: the
 * lines are in {@link Unit#PIXELS}; the speed of the ripple, in lines per second, moves the wave by whole lines and
 * has no unit. A member of a group is named with its path in the errors ({@code tide.seconds}). The basic parameters,
 * the ones a person tunes first on a small screen, are the rest line and the groups of the tide, of the ripple, of the
 * tint and of the surface line; the flag is on a group, not on its members, as for a background (ADR-0355).
 * </p>
 *
 * @since 11.0.0
 */
final class WaterSchema
{
    /** Member of a group: its color. */
    private static final String COLOR = "color";
    /** Member of a group: its opacity. */
    private static final String OPACITY = "opacity";
    /** Default rest line, from the top of the level. */
    private static final int LINE_DEFAULT = 440;
    /** Default height of a band. */
    private static final int BAND_DEFAULT = 7;
    /** Default seconds of one tide. */
    private static final double TIDE_SECONDS_DEFAULT = 6.0;
    /** Step of the seconds of a tide. */
    private static final double HALF_STEP = 0.5;
    /** Default wavelength of the ripple, in lines. */
    private static final double LENGTH_DEFAULT = 14.0;
    /** Default speed of the ripple, in lines per second. */
    private static final double SPEED_DEFAULT = 20.0;
    /** Default color of the tint. */
    private static final int TINT_DEFAULT = 0xFF3896E6;
    /** Default opacity of the tint. */
    private static final double TINT_OPACITY_DEFAULT = 0.15;
    /** Default color of the surface line. */
    private static final int SURFACE_DEFAULT = 0xFFECFAFF;
    /** Default opacity of the surface line. */
    private static final double SURFACE_OPACITY_DEFAULT = 0.75;
    /** Step of an opacity. */
    private static final double OPACITY_STEP = 0.01;

    /** The members of the {@code tide} group. */
    static final Schema TIDES = new Schema();
    /** The largest move of the surface. */
    static final Parameter<Integer> TIDE_LINES = TIDES.integer("lines")
                                                      .unit(Unit.PIXELS)
                                                      .description("Largest move of the surface above and under its"
                                                                   + " rest line, in lines.")
                                                      .min(0)
                                                      .step(1)
                                                      .defaultValue(2);
    /** The period of the tide. */
    static final Parameter<Double> TIDE_SECONDS = TIDES.real("seconds")
                                                       .unit(Unit.SECONDS)
                                                       .description("Seconds of one tide, from the rest line back to"
                                                                    + " it after a high and a low.")
                                                       .min(Double.MIN_VALUE)
                                                       .step(HALF_STEP)
                                                       .defaultValue(TIDE_SECONDS_DEFAULT);

    /** The members of the {@code ripple} group. */
    static final Schema RIPPLES = new Schema();
    /** The largest shift of a line. */
    static final Parameter<Double> AMPLITUDE = RIPPLES.real("amplitude")
                                                      .unit(Unit.PIXELS)
                                                      .description("Largest shift of a line under the surface:"
                                                                   + " the height of the wave.")
                                                      .min(0.0)
                                                      .step(HALF_STEP)
                                                      .defaultValue(2.0);
    /** The wavelength. */
    static final Parameter<Double> LENGTH = RIPPLES.real("length")
                                                   .unit(Unit.PIXELS)
                                                   .description("Lines of one wave, from a shift back to the same"
                                                                + " shift.")
                                                   .min(Double.MIN_VALUE)
                                                   .step(1.0)
                                                   .defaultValue(LENGTH_DEFAULT);
    /** The speed of the wave. */
    static final Parameter<Double> SPEED = RIPPLES.real("speed")
                                                  .description("Lines per second the wave travels up the water, by"
                                                               + " whole lines; negative down.")
                                                  .step(1.0)
                                                  .defaultValue(SPEED_DEFAULT);
    /** The lines sharing a shift. */
    static final Parameter<Integer> STRIP = RIPPLES.integer("strip")
                                                   .unit(Unit.PIXELS)
                                                   .description("Lines in a row that share a shift.")
                                                   .min(1)
                                                   .step(1)
                                                   .defaultValue(2);

    /** The members of the {@code tint} group. */
    static final Schema TINTS = new Schema();
    /** The color of the tint. */
    static final Parameter<Integer> TINT_COLOR = TINTS.color(COLOR)
                                                      .opaque()
                                                      .description("Color laid over everything drawn under the"
                                                                   + " surface line.")
                                                      .defaultValue(Integer.valueOf(TINT_DEFAULT));
    /** The opacity of the tint. */
    static final Parameter<Double> TINT_OPACITY = TINTS.real(OPACITY)
                                                       .description("Opacity of the tint: 0 none, 1 opaque.")
                                                       .min(0.0)
                                                       .max(1.0)
                                                       .step(OPACITY_STEP)
                                                       .defaultValue(TINT_OPACITY_DEFAULT);

    /** The members of the {@code surface} group. */
    static final Schema SURFACES = new Schema();
    /** The color of the surface line. */
    static final Parameter<Integer> SURFACE_COLOR = SURFACES.color(COLOR)
                                                            .opaque()
                                                            .description("Color of the line that marks the surface.")
                                                            .defaultValue(Integer.valueOf(SURFACE_DEFAULT));
    /** The opacity of the surface line. */
    static final Parameter<Double> SURFACE_OPACITY = SURFACES.real(OPACITY)
                                                             .description("Opacity of the surface line: 0 none, 1"
                                                                          + " opaque.")
                                                             .min(0.0)
                                                             .max(1.0)
                                                             .step(OPACITY_STEP)
                                                             .defaultValue(SURFACE_OPACITY_DEFAULT);

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The kind of the file. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, WaterLoader.FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version of the file. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(1)
                                                         .max(WaterLoader.VERSION)
                                                         .required();
    /** The rest line. */
    static final Parameter<Integer> LINE = SCHEMA.integer("line")
                                                 .unit(Unit.PIXELS)
                                                 .description("Level line of the surface at rest, from the top of the"
                                                              + " level, Y down.")
                                                 .basic()
                                                 .min(0)
                                                 .step(1)
                                                 .defaultValue(LINE_DEFAULT);
    /** The height of a band. */
    static final Parameter<Integer> BAND = SCHEMA.integer("band")
                                                 .unit(Unit.PIXELS)
                                                 .description("Lines of each band of the water from the surface: the"
                                                              + " game names the rows of the bands.")
                                                 .min(1)
                                                 .step(1)
                                                 .defaultValue(BAND_DEFAULT);
    /** The tide. */
    static final Parameter<Configuration> TIDE = SCHEMA.object("tide", TIDES)
                                                       .dottedNames()
                                                       .description("Slow move of the surface up and down, a sine.")
                                                       .basic()
                                                       .defaultValue(null);
    /** The ripple. */
    static final Parameter<Configuration> RIPPLE = SCHEMA.object("ripple", RIPPLES)
                                                         .dottedNames()
                                                         .description("Wave that shifts the lines under the surface"
                                                                      + " sideways.")
                                                         .basic()
                                                         .defaultValue(null);
    /** The tint. */
    static final Parameter<Configuration> TINT = SCHEMA.object("tint", TINTS)
                                                       .dottedNames()
                                                       .description("Translucent color over what is under the"
                                                                    + " surface.")
                                                       .basic()
                                                       .defaultValue(null);
    /** The surface line. */
    static final Parameter<Configuration> SURFACE = SCHEMA.object("surface", SURFACES)
                                                          .dottedNames()
                                                          .description("Line of one pixel that marks the surface.")
                                                          .basic()
                                                          .defaultValue(null);
    /** The render layer. */
    static final Parameter<Integer> LAYER = SCHEMA.integer("layer")
                                                  .description("Render layer of the tint and of the surface line,"
                                                               + " after which the lines are shifted.")
                                                  .step(1)
                                                  .defaultValue(0);

    static
    {
        SCHEMA.close();
    }

    /**
     * Reads an integer member of a group, the default of its parameter when the group is absent.
     *
     * @param group The configuration of the group, {@code null} if absent.
     * @param parameter The parameter of the member.
     * @return The value.
     */
    static int readInt(Configuration group, Parameter<Integer> parameter)
    {
        final int value;
        if (group == null)
        {
            value = parameter.getDefault().intValue();
        }
        else
        {
            value = parameter.readInt(group);
        }
        return value;
    }

    /**
     * Reads a real member of a group, the default of its parameter when the group is absent.
     *
     * @param group The configuration of the group, {@code null} if absent.
     * @param parameter The parameter of the member.
     * @return The value.
     */
    static double readDouble(Configuration group, Parameter<Double> parameter)
    {
        final double value;
        if (group == null)
        {
            value = parameter.getDefault().doubleValue();
        }
        else
        {
            value = parameter.readDouble(group);
        }
        return value;
    }

    /**
     * Private constructor.
     */
    private WaterSchema()
    {
        throw new UnsupportedOperationException();
    }
}
