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
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;
import com.b3dgs.lionengine.render.BlendMode;

/**
 * The parameters of a particle definition file, declared once: names, types, units, ranges and defaults, read through
 * them by {@link ParticleDefinitionFile} (REQ-PART-004, REQ-EDIT-002, ADR-0211, ADR-0331, ADR-0339, ADR-0508,
 * ADR-0509).
 *
 * <p>
 * The defaults are those of {@link ParticleDefinitionBuilder} and the ranges its checks. A speed, a life, a size, a
 * rotation and a spin are a number or a range; the members of a group are named with their path in the errors
 * ({@code size.start}); a color is opaque ({@code #RRGGBB}); the gravity holds two numbers; the last frame is not
 * before the first. The basic parameters, the ones a person tunes first on a small screen, are the top-level numbers
 * of the feel of an emission: {@code rate}, {@code speed}, {@code life}, {@code gravity} and {@code drag}. Every
 * range, the minimum of a size and the not-below rule of the frames are enforced by the parameters, and a refusal is
 * located at the member that holds the value.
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
    static final Parameter<String> SHAPE = AREA.choice("shape", DefinitionValues.names(ParticleArea.values()))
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

    /** The members of the {@code ground} group. */
    static final Schema GROUND = new Schema();
    /** What becomes of a particle that lands. */
    static final Parameter<String> CONTACT = GROUND.choice("contact", DefinitionValues.names(ParticleContact.values()))
                                                   .description("What becomes of a particle that lands, once its"
                                                                + " bounces are used.")
                                                   .defaultValue(ParticleContact.DIE.name());
    /** The bounces before a particle lands. */
    static final Parameter<Integer> BOUNCES = GROUND.integer("bounces")
                                                    .description("Bounces on the ground before a particle lands.")
                                                    .min(0)
                                                    .defaultValue(0);
    /** The restitution of a bounce. */
    static final Parameter<Double> RESTITUTION = GROUND.real("restitution")
                                                       .description("Share of the speed towards the ground that a"
                                                                    + " bounce gives back.")
                                                       .min(0.0)
                                                       .max(1.0)
                                                       .defaultValue(ParticleDefinition.DEFAULT_RESTITUTION);
    /** The friction of a bounce. */
    static final Parameter<Double> FRICTION = GROUND.real("friction")
                                                    .description("Share of the speed along the ground, and of the spin,"
                                                                 + " that a bounce takes.")
                                                    .min(0.0)
                                                    .max(1.0)
                                                    .defaultValue(ParticleDefinition.DEFAULT_FRICTION);

    /** The members of the {@code size} group. */
    static final Schema SIZE = new Schema();
    /** The size at birth. */
    static final Parameter<List<Double>> SIZE_START = SIZE.real(START)
                                                          .unit(Unit.METERS)
                                                          .min(0.0)
                                                          .orRange()
                                                          .description("Size at birth, or a range of two sizes, zero"
                                                                       + " or positive.")
                                                          .defaultValue(twice(ParticleDefinition.DEFAULT_SIZE));
    /** The size at death. */
    static final Parameter<List<Double>> SIZE_END = SIZE.real(END)
                                                        .unit(Unit.METERS)
                                                        .min(0.0)
                                                        .orRange()
                                                        .description("Size at death, or a range of two sizes, zero or"
                                                                     + " positive.")
                                                        .defaultValue(twice(ParticleDefinition.DEFAULT_SIZE));

    /** The members of the {@code color} group. */
    static final Schema COLOR = new Schema();
    /** The color at birth. */
    static final Parameter<Integer> COLOR_START = COLOR.color(START)
                                                       .opaque()
                                                       .description("Color at birth, written #RRGGBB.")
                                                       .defaultValue(opaque(ParticleDefinition.DEFAULT_COLOR));
    /** The color at death. */
    static final Parameter<Integer> COLOR_END = COLOR.color(END)
                                                     .opaque()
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
    static final Parameter<List<Double>> ROTATION_START = ROTATION.real(START)
                                                                  .unit(Unit.DEGREES)
                                                                  .orRange()
                                                                  .description("Rotation at birth, or a range of two"
                                                                               + " angles.")
                                                                  .defaultValue(twice(0.0));
    /** The spin. */
    static final Parameter<List<Double>> SPIN = ROTATION.real("spin")
                                                        .unit(Unit.DEGREES)
                                                        .orRange()
                                                        .description("Rotation in degrees per second, or a range of"
                                                                     + " two speeds.")
                                                        .defaultValue(twice(0.0));
    /** The image turned to the velocity. */
    static final Parameter<Boolean> ALIGNED = ROTATION.bool("aligned")
                                                      .description("Turn the image, drawn pointing to the right, where"
                                                                   + " the particle goes.")
                                                      .defaultValue(Boolean.FALSE);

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
                                                 .notBelow(FIRST)
                                                 .defaultValue(0);
    /** The frame choice. */
    static final Parameter<String> CHOICE = FRAMES.choice("choice", DefinitionValues.names(ParticleFrames.values()))
                                                  .description("How a particle gets its frame.")
                                                  .defaultValue(ParticleFrames.RANDOM.name());

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The header of the file. */
    static final FormatHeader HEADER = SCHEMA.header(ParticleLoader.FORMAT, ParticleLoader.VERSION);
    /** The emission rate. */
    static final Parameter<Double> RATE = SCHEMA.real("rate")
                                                .description("Particles per second, zero for a burst.")
                                                .basic()
                                                .min(0.0)
                                                .defaultValue(ParticleDefinition.DEFAULT_RATE);
    /** The emission area. */
    static final Parameter<Configuration> AREA_GROUP = SCHEMA.object("area", AREA)
                                                             .dottedNames()
                                                             .description("Emission area.")
                                                             .optional();
    /** The emission direction. */
    static final Parameter<Configuration> DIRECTION_GROUP = SCHEMA.object("direction", DIRECTION)
                                                                  .dottedNames()
                                                                  .description("Emission direction.")
                                                                  .optional();
    /** The speed. */
    static final Parameter<List<Double>> SPEED = SCHEMA.real("speed")
                                                       .unit(Unit.METERS_PER_SECOND)
                                                       .min(0.0)
                                                       .orRange()
                                                       .description("Initial speed, or a range of two speeds.")
                                                       .basic()
                                                       .defaultValue(twice(ParticleDefinition.DEFAULT_SPEED));
    /** The life. */
    static final Parameter<List<Double>> LIFE = SCHEMA.real("life")
                                                      .unit(Unit.SECONDS)
                                                      .min(Double.MIN_VALUE)
                                                      .orRange()
                                                      .description("Life, or a range of two lives, positive.")
                                                      .basic()
                                                      .defaultValue(twice(ParticleDefinition.DEFAULT_LIFE));
    /** The gravity. */
    static final Parameter<List<Double>> GRAVITY = SCHEMA.real("gravity")
                                                         .unit(Unit.METERS_PER_SECOND_SQUARED)
                                                         .list()
                                                         .minCount(2)
                                                         .maxCount(2)
                                                         .description("Acceleration, two numbers x and y, Y up.")
                                                         .basic()
                                                         .defaultValue(List.of(0.0, 0.0));
    /** The drag. */
    static final Parameter<Double> DRAG = SCHEMA.real("drag")
                                                .description("Rate at which a particle takes the speed of the air.")
                                                .basic()
                                                .min(0.0)
                                                .defaultValue(0.0);
    /** The ground. */
    static final Parameter<Configuration> GROUND_GROUP = SCHEMA.object("ground", GROUND)
                                                               .dottedNames()
                                                               .description("What happens on the ground, for an"
                                                                            + " emitter that has one.")
                                                               .optional();
    /** The size. */
    static final Parameter<Configuration> SIZE_GROUP = SCHEMA.object("size", SIZE)
                                                             .dottedNames()
                                                             .description("Size at birth and at death.")
                                                             .optional();
    /** The color. */
    static final Parameter<Configuration> COLOR_GROUP = SCHEMA.object("color", COLOR)
                                                              .dottedNames()
                                                              .description("Color at birth and at death.")
                                                              .optional();
    /** The opacity. */
    static final Parameter<Configuration> OPACITY_GROUP = SCHEMA.object("opacity", OPACITY)
                                                                .dottedNames()
                                                                .description("Opacity at birth and at death.")
                                                                .optional();
    /** The easing. */
    static final Parameter<String> EASING = SCHEMA.choice("easing", DefinitionValues.names(Easing.values()))
                                                  .description("Curve of the change from birth to death.")
                                                  .defaultValue(Easing.LINEAR.name());
    /** The rotation. */
    static final Parameter<Configuration> ROTATION_GROUP = SCHEMA.object("rotation", ROTATION)
                                                                 .dottedNames()
                                                                 .description("Rotation at birth, spin and alignment.")
                                                                 .optional();
    /** The frames. */
    static final Parameter<Configuration> FRAMES_GROUP = SCHEMA.object("frames", FRAMES)
                                                               .dottedNames()
                                                               .description("Frames of the image sheet.")
                                                               .optional();
    /** The blend mode. */
    static final Parameter<String> BLEND = SCHEMA.choice("blend", DefinitionValues.names(BlendMode.values()))
                                                 .description("How a particle is blended with the picture.")
                                                 .defaultValue(BlendMode.NORMAL.name());

    static
    {
        SCHEMA.close();
    }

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
     * Gives the range of one value, as a number or a range reads a number.
     *
     * @param value The value.
     * @return The range from the value to the value.
     */
    private static List<Double> twice(double value)
    {
        return List.of(Double.valueOf(value), Double.valueOf(value));
    }

    /**
     * Private constructor.
     */
    private ParticleSchema()
    {
        throw new UnsupportedOperationException();
    }
}
