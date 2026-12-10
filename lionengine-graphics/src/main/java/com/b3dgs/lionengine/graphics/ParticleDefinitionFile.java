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
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.render.BlendMode;

/**
 * Reading of a particle definition file through the parameters of {@link ParticleSchema}: each member is optional and
 * read in the words of the {@link ParticleDefinitionBuilder} method of the same name, a member missing keeping the
 * default of the builder (REQ-PART-004, REQ-EDIT-002, ADR-0211, ADR-0032, ADR-0331, ADR-0339).
 *
 * <p>
 * A value the builder refuses is reported at the member that holds it, naming the field, and the refusal is kept as
 * the cause of the {@link DefinitionException}. The members whose check the builder makes across a group (the area,
 * the direction, the opacity, the frames), and the drag, are read by the name of their parameter, so that the builder
 * refuses them at the group or at the drag with its cause, as before the schema (see {@link ParticleSchema}).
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
        ParticleSchema.KIND.read(file);
        ParticleSchema.FILE_VERSION.readInt(file);
        final ParticleDefinitionBuilder builder = new ParticleDefinitionBuilder();
        readEmission(file, builder);
        readMotion(file, builder);
        readAppearance(file, builder);
        readImage(file, builder);
        file.checkAllRead();
        return builder.build();
    }

    /**
     * Applies values to the builder, reporting its refusal at the member that holds them.
     *
     * @param file The configuration holding the member.
     * @param member The parameter of the member.
     * @param action The call of the builder.
     * @throws DefinitionException If the builder refuses the values.
     */
    private static void apply(Configuration file, Parameter<?> member, Runnable action)
    {
        try
        {
            action.run();
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = file.createError(member.getName(), exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Reads a number whose range the builder checks, by the name and the default of its parameter: its type is
     * checked here, its range by the builder.
     *
     * @param group The configuration of the object holding the member.
     * @param number The parameter of the number.
     * @return The number, or its default.
     * @throws DefinitionException If the member is not a number.
     */
    private static double readChecked(Configuration group, Parameter<Double> number)
    {
        return group.getDouble(number.getName(), number.getDefault().doubleValue());
    }

    /**
     * Reads a whole number whose range the builder checks, by the name and the default of its parameter.
     *
     * @param group The configuration of the object holding the member.
     * @param number The parameter of the number.
     * @return The number, or its default.
     * @throws DefinitionException If the member is not an {@code int}.
     */
    private static int readCheckedInt(Configuration group, Parameter<Integer> number)
    {
        return group.getInt(number.getName(), number.getDefault().intValue());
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
            final double width = readChecked(area, ParticleSchema.WIDTH);
            final double height = readChecked(area, ParticleSchema.HEIGHT);
            apply(file, ParticleSchema.AREA_GROUP, () -> builder.area(shape, width, height));
        }
        final Configuration direction = ParticleSchema.DIRECTION_GROUP.read(file);
        if (direction != null)
        {
            final double angle = ParticleSchema.ANGLE.readDouble(direction);
            final double spread = readChecked(direction, ParticleSchema.SPREAD);
            apply(file, ParticleSchema.DIRECTION_GROUP, () -> builder.direction(angle, spread));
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
        final double drag = readChecked(file, ParticleSchema.DRAG);
        apply(file, ParticleSchema.DRAG, () -> builder.drag(drag));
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
            apply(file, ParticleSchema.SIZE_GROUP, () -> builder.size(start, end));
        }
        final Configuration color = ParticleSchema.COLOR_GROUP.read(file);
        if (color != null)
        {
            builder.color(ParticleSchema.COLOR_START.readInt(color), ParticleSchema.COLOR_END.readInt(color));
        }
        final Configuration opacity = ParticleSchema.OPACITY_GROUP.read(file);
        if (opacity != null)
        {
            final double start = readChecked(opacity, ParticleSchema.OPACITY_START);
            final double end = readChecked(opacity, ParticleSchema.OPACITY_END);
            apply(file, ParticleSchema.OPACITY_GROUP, () -> builder.opacity(start, end));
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
        }
        final Configuration frames = ParticleSchema.FRAMES_GROUP.read(file);
        if (frames != null)
        {
            final int first = readCheckedInt(frames, ParticleSchema.FIRST);
            final int last = readCheckedInt(frames, ParticleSchema.LAST);
            final ParticleFrames choice = ParticleFrames.valueOf(ParticleSchema.CHOICE.read(frames));
            apply(file, ParticleSchema.FRAMES_GROUP, () -> builder.frames(first, last, choice));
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
