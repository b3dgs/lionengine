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
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.render.BlendMode;

/**
 * Reading of a particle definition file through the parameters of {@link ParticleSchema}: each member is optional and
 * read in the words of the {@link ParticleDefinitionBuilder} method of the same name, a member missing keeping the
 * default of the builder (REQ-PART-004, REQ-EDIT-002, ADR-0211, ADR-0032, ADR-0331, ADR-0339,
 * ADR-0508, ADR-0509).
 *
 * <p>
 * Every range and the "not below" rule of the frames are enforced by the parameters (see {@link ParticleSchema}): a
 * value out of range is refused at its member, with its path and parameter. The builder keeps its own checks for the
 * callers that do not read a file.
 * </p>
 *
 * @since 11.0.0
 */
final class ParticleDefinitionFile
{
    /**
     * Reads the definition of a document.
     *
     * @param root The root object of the document (never {@code null}).
     * @return The definition.
     * @throws DefinitionException If the format or the version is not the expected one, or a member is unknown, of
     *             the wrong kind, or refused by its parameter or the builder.
     */
    static ParticleDefinition read(JsonObject root)
    {
        return read(new Configuration(root));
    }

    /**
     * Reads the definition of a document, then checks that every member was read.
     *
     * @param file The configuration of the root object of the document (never {@code null}).
     * @return The definition.
     * @throws DefinitionException If the format or the version is not the expected one, or a member is unknown, of
     *             the wrong kind, or refused by its parameter or the builder.
     */
    static ParticleDefinition read(Configuration file)
    {
        ParticleSchema.HEADER.read(file);
        final ParticleDefinitionBuilder builder = new ParticleDefinitionBuilder();
        readEmission(file, builder);
        readMotion(file, builder);
        readGround(file, builder);
        readAppearance(file, builder);
        readImage(file, builder);
        file.checkAllRead();
        return builder.build();
    }

    /**
     * Converts a number or a range read through its parameter.
     *
     * @param range The minimum and the maximum.
     * @return The range.
     */
    private static ParticleRange toRange(List<Double> range)
    {
        return new ParticleRange(range.get(0).doubleValue(), range.get(1).doubleValue());
    }

    /**
     * Reads the rate, the area and the direction.
     *
     * @param file The configuration of the document.
     * @param builder The builder.
     */
    private static void readEmission(Configuration file, ParticleDefinitionBuilder builder)
    {
        builder.rate(ParticleSchema.RATE.readDouble(file));
        final Configuration area = ParticleSchema.AREA_GROUP.read(file);
        if (area != null)
        {
            final ParticleArea shape = ParticleArea.valueOf(ParticleSchema.SHAPE.read(area));
            final double width = ParticleSchema.WIDTH.readDouble(area);
            final double height = ParticleSchema.HEIGHT.readDouble(area);
            builder.area(shape, width, height);
        }
        final Configuration direction = ParticleSchema.DIRECTION_GROUP.read(file);
        if (direction != null)
        {
            final double angle = ParticleSchema.ANGLE.readDouble(direction);
            final double spread = ParticleSchema.SPREAD.readDouble(direction);
            builder.direction(angle, spread);
        }
    }

    /**
     * Reads the speed, the life, the gravity and the drag.
     *
     * @param file The configuration of the document.
     * @param builder The builder.
     */
    private static void readMotion(Configuration file, ParticleDefinitionBuilder builder)
    {
        builder.speed(toRange(ParticleSchema.SPEED.read(file)));
        builder.life(toRange(ParticleSchema.LIFE.read(file)));
        final List<Double> gravity = ParticleSchema.GRAVITY.read(file);
        builder.gravity(gravity.get(0).doubleValue(), gravity.get(1).doubleValue());
        builder.drag(ParticleSchema.DRAG.readDouble(file));
    }

    /**
     * Reads what happens on the ground.
     *
     * @param file The configuration of the document.
     * @param builder The builder.
     */
    private static void readGround(Configuration file, ParticleDefinitionBuilder builder)
    {
        final Configuration ground = ParticleSchema.GROUND_GROUP.read(file);
        if (ground != null)
        {
            final ParticleContact contact = ParticleContact.valueOf(ParticleSchema.CONTACT.read(ground));
            final int bounces = ParticleSchema.BOUNCES.readInt(ground);
            final double restitution = ParticleSchema.RESTITUTION.readDouble(ground);
            final double friction = ParticleSchema.FRICTION.readDouble(ground);
            builder.ground(contact, bounces, restitution, friction);
        }
    }

    /**
     * Reads the size, the color, the opacity and the easing.
     *
     * @param file The configuration of the document.
     * @param builder The builder.
     */
    private static void readAppearance(Configuration file, ParticleDefinitionBuilder builder)
    {
        final Configuration size = ParticleSchema.SIZE_GROUP.read(file);
        if (size != null)
        {
            final ParticleRange start = toRange(ParticleSchema.SIZE_START.read(size));
            final ParticleRange end = toRange(ParticleSchema.SIZE_END.read(size));
            builder.size(start, end);
        }
        final Configuration color = ParticleSchema.COLOR_GROUP.read(file);
        if (color != null)
        {
            builder.color(ParticleSchema.COLOR_START.readInt(color), ParticleSchema.COLOR_END.readInt(color));
        }
        final Configuration opacity = ParticleSchema.OPACITY_GROUP.read(file);
        if (opacity != null)
        {
            final double start = ParticleSchema.OPACITY_START.readDouble(opacity);
            final double end = ParticleSchema.OPACITY_END.readDouble(opacity);
            builder.opacity(start, end);
        }
        builder.easing(Easing.valueOf(ParticleSchema.EASING.read(file)));
    }

    /**
     * Reads the rotation, the frames and the blend mode.
     *
     * @param file The configuration of the document.
     * @param builder The builder.
     */
    private static void readImage(Configuration file, ParticleDefinitionBuilder builder)
    {
        final Configuration rotation = ParticleSchema.ROTATION_GROUP.read(file);
        if (rotation != null)
        {
            builder.rotation(toRange(ParticleSchema.ROTATION_START.read(rotation)),
                             toRange(ParticleSchema.SPIN.read(rotation)));
            builder.aligned(ParticleSchema.ALIGNED.readBoolean(rotation));
        }
        final Configuration frames = ParticleSchema.FRAMES_GROUP.read(file);
        if (frames != null)
        {
            final int first = ParticleSchema.FIRST.readInt(frames);
            final int last = ParticleSchema.LAST.readInt(frames);
            final ParticleFrames choice = ParticleFrames.valueOf(ParticleSchema.CHOICE.read(frames));
            builder.frames(first, last, choice);
        }
        builder.blend(BlendMode.valueOf(ParticleSchema.BLEND.read(file)));
    }

    /**
     * Private constructor.
     */
    private ParticleDefinitionFile()
    {
        throw new UnsupportedOperationException();
    }
}
