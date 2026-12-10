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
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.render.BlendMode;

/**
 * The parameters of a particle definition file, declared once: names, types, units, ranges and defaults, as the file
 * reads them (REQ-PART-004, REQ-EDIT-002, ADR-0211, ADR-0331).
 *
 * <p>
 * The ranges are the checks of {@link ParticleDefinitionBuilder}, which the file reading keeps (a refusal is located
 * at the group, naming it, and keeps the refusal as its cause), and the defaults those of the builder. The file is read
 * by {@link ParticleDefinitionFile} with its own fields, which report the dotted name of a member of a group
 * ({@code size.start}) and read a number or an array of two numbers as a range: the schema declares each of these
 * values as a real number, its single value form, and says so in its description.
 * </p>
 *
 * @since 11.0.0
 */
final class ParticleSchema
{
    /** Member of a group: the value at birth. */
    private static final String START = "start";
    /** Member of a group: the value at death. */
    private static final String END = "end";

    /** The members of the {@code area} group. */
    static final Schema AREA = new Schema();
    /** The shape of the area. */
    static final Parameter<String> SHAPE = AREA.choice("shape", names(ParticleArea.values()))
                                               .description("Shape of the emission area.")
                                               .defaultValue(ParticleArea.POINT.name());
    /** The width of the area. */
    static final Parameter<Double> WIDTH = AREA.real("width")
                                               .unit(Unit.METERS)
                                               .description("Width of the area.")
                                               .min(0.0)
                                               .defaultValue(0.0);
    /** The height of the area. */
    static final Parameter<Double> HEIGHT = AREA.real("height")
                                                .unit(Unit.METERS)
                                                .description("Height of the area.")
                                                .min(0.0)
                                                .defaultValue(0.0);

    /** The members of the {@code direction} group. */
    static final Schema DIRECTION = new Schema();
    /** The angle of the direction. */
    static final Parameter<Double> ANGLE = DIRECTION.real("angle")
                                                    .unit(Unit.DEGREES)
                                                    .description("Angle of the emission direction.")
                                                    .defaultValue(ParticleDefinition.DEFAULT_DIRECTION);
    /** The spread of the direction. */
    static final Parameter<Double> SPREAD = DIRECTION.real("spread")
                                                     .unit(Unit.DEGREES)
                                                     .description("Spread around the direction.")
                                                     .min(0.0)
                                                     .max(ParticleDefinition.DEFAULT_SPREAD)
                                                     .defaultValue(ParticleDefinition.DEFAULT_SPREAD);

    /** The members of the {@code size} group. */
    static final Schema SIZE = new Schema();
    /** The size at birth. */
    static final Parameter<Double> SIZE_START = SIZE.real(START)
                                                    .unit(Unit.METERS)
                                                    .description("Size at birth, or a range of two sizes.")
                                                    .min(0.0)
                                                    .defaultValue(ParticleDefinition.DEFAULT_SIZE);
    /** The size at death. */
    static final Parameter<Double> SIZE_END = SIZE.real(END)
                                                  .unit(Unit.METERS)
                                                  .description("Size at death, or a range of two sizes.")
                                                  .min(0.0)
                                                  .defaultValue(ParticleDefinition.DEFAULT_SIZE);

    /** The members of the {@code color} group. */
    static final Schema COLOR = new Schema();
    /** The color at birth. */
    static final Parameter<Integer> COLOR_START = COLOR.color(START)
                                                       .description("Color at birth, written #RRGGBB.")
                                                       .defaultValue(opaque(ParticleDefinition.DEFAULT_COLOR));
    /** The color at death. */
    static final Parameter<Integer> COLOR_END = COLOR.color(END)
                                                     .description("Color at death, written #RRGGBB.")
                                                     .defaultValue(opaque(ParticleDefinition.DEFAULT_COLOR));

    /** The members of the {@code opacity} group. */
    static final Schema OPACITY = new Schema();
    /** The opacity at birth. */
    static final Parameter<Double> OPACITY_START = OPACITY.real(START)
                                                          .description("Opacity at birth.")
                                                          .min(0.0)
                                                          .max(1.0)
                                                          .defaultValue(1.0);
    /** The opacity at death. */
    static final Parameter<Double> OPACITY_END = OPACITY.real(END)
                                                        .description("Opacity at death.")
                                                        .min(0.0)
                                                        .max(1.0)
                                                        .defaultValue(1.0);

    /** The members of the {@code rotation} group. */
    static final Schema ROTATION = new Schema();
    /** The rotation at birth. */
    static final Parameter<Double> ROTATION_START = ROTATION.real(START)
                                                            .unit(Unit.DEGREES)
                                                            .description("Rotation at birth, or a range of two"
                                                                         + " angles.")
                                                            .defaultValue(0.0);
    /** The spin. */
    static final Parameter<Double> SPIN = ROTATION.real("spin")
                                                  .unit(Unit.DEGREES)
                                                  .description("Rotation in degrees per second, or a range of two"
                                                               + " speeds.")
                                                  .defaultValue(0.0);

    /** The members of the {@code frames} group. */
    static final Schema FRAMES = new Schema();
    /** The first frame. */
    static final Parameter<Integer> FIRST = FRAMES.integer("first")
                                                  .description("First frame of the image sheet.")
                                                  .min(0)
                                                  .defaultValue(0);
    /** The last frame. */
    static final Parameter<Integer> LAST = FRAMES.integer("last")
                                                 .description("Last frame of the image sheet, not before the first.")
                                                 .min(0)
                                                 .defaultValue(0);
    /** The frame choice. */
    static final Parameter<String> CHOICE = FRAMES.choice("choice", names(ParticleFrames.values()))
                                                  .description("How a particle gets its frame.")
                                                  .defaultValue(ParticleFrames.RANDOM.name());

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The kind of the file. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, ParticleLoader.FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version of the file. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(1)
                                                         .max(ParticleLoader.VERSION)
                                                         .required();
    /** The emission rate. */
    static final Parameter<Double> RATE = SCHEMA.real("rate")
                                                .description("Particles per second, zero for a burst.")
                                                .min(0.0)
                                                .defaultValue(ParticleDefinition.DEFAULT_RATE);
    /** The emission area. */
    static final Parameter<Configuration> AREA_GROUP = SCHEMA.object("area", AREA)
                                                             .description("Emission area.")
                                                             .defaultValue(null);
    /** The emission direction. */
    static final Parameter<Configuration> DIRECTION_GROUP = SCHEMA.object("direction", DIRECTION)
                                                                  .description("Emission direction.")
                                                                  .defaultValue(null);
    /** The speed. */
    static final Parameter<Double> SPEED = SCHEMA.real("speed")
                                                 .unit(Unit.METERS_PER_SECOND)
                                                 .description("Initial speed, or a range of two speeds.")
                                                 .min(0.0)
                                                 .defaultValue(ParticleDefinition.DEFAULT_SPEED);
    /** The life. */
    static final Parameter<Double> LIFE = SCHEMA.real("life")
                                                .unit(Unit.SECONDS)
                                                .description("Life, or a range of two lives, positive.")
                                                .min(Double.MIN_VALUE)
                                                .defaultValue(ParticleDefinition.DEFAULT_LIFE);
    /** The gravity. */
    static final Parameter<List<Double>> GRAVITY = SCHEMA.real("gravity")
                                                         .unit(Unit.METERS_PER_SECOND_SQUARED)
                                                         .list()
                                                         .description("Acceleration, two numbers x and y, Y up.")
                                                         .defaultValue(List.of(0.0, 0.0));
    /** The drag. */
    static final Parameter<Double> DRAG = SCHEMA.real("drag")
                                                .description("Speed lost per second, as a rate.")
                                                .min(0.0)
                                                .defaultValue(0.0);
    /** The size. */
    static final Parameter<Configuration> SIZE_GROUP = SCHEMA.object("size", SIZE)
                                                             .description("Size at birth and at death.")
                                                             .defaultValue(null);
    /** The color. */
    static final Parameter<Configuration> COLOR_GROUP = SCHEMA.object("color", COLOR)
                                                              .description("Color at birth and at death.")
                                                              .defaultValue(null);
    /** The opacity. */
    static final Parameter<Configuration> OPACITY_GROUP = SCHEMA.object("opacity", OPACITY)
                                                                .description("Opacity at birth and at death.")
                                                                .defaultValue(null);
    /** The easing. */
    static final Parameter<String> EASING = SCHEMA.choice("easing", names(Easing.values()))
                                                  .description("Curve of the change from birth to death.")
                                                  .defaultValue(Easing.LINEAR.name());
    /** The rotation. */
    static final Parameter<Configuration> ROTATION_GROUP = SCHEMA.object("rotation", ROTATION)
                                                                 .description("Rotation at birth and spin.")
                                                                 .defaultValue(null);
    /** The frames. */
    static final Parameter<Configuration> FRAMES_GROUP = SCHEMA.object("frames", FRAMES)
                                                               .description("Frames of the image sheet.")
                                                               .defaultValue(null);
    /** The blend mode. */
    static final Parameter<String> BLEND = SCHEMA.choice("blend", names(BlendMode.values()))
                                                 .description("How a particle is blended with the picture.")
                                                 .defaultValue(BlendMode.NORMAL.name());

    /** Alpha of an opaque color. */
    private static final int OPAQUE = 0xFF000000;

    /**
     * Gives a color with its alpha, as a color parameter reads it.
     *
     * @param rgb The color, {@code 0xRRGGBB}.
     * @return The opaque color, {@code 0xAARRGGBB}.
     */
    private static int opaque(int rgb)
    {
        return OPAQUE | rgb;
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
    private ParticleSchema()
    {
        throw new UnsupportedOperationException();
    }
}
