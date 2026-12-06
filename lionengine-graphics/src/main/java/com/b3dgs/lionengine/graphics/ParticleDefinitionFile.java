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
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Easing;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.render.BlendMode;

/**
 * Reading of a particle definition file: each member is optional and read in the words of the
 * {@link ParticleDefinitionBuilder} method of the same name, a member missing keeping the default of the builder
 * (REQ-PART-004, ADR-0211, ADR-0032).
 *
 * <p>
 * A value the builder refuses is reported at the member that holds it, naming the field, and the refusal is kept as
 * the cause of the {@link DefinitionException}.
 * </p>
 *
 * @since 11.0.0
 */
final class ParticleDefinitionFile
{
    /** Member name: {@code rate}. */
    private static final String RATE = "rate";
    /** Member name: {@code area}. */
    private static final String AREA = "area";
    /** Member name: {@code direction}. */
    private static final String DIRECTION = "direction";
    /** Member name: {@code speed}. */
    private static final String SPEED = "speed";
    /** Member name: {@code life}. */
    private static final String LIFE = "life";
    /** Member name: {@code gravity}. */
    private static final String GRAVITY = "gravity";
    /** Member name: {@code drag}. */
    private static final String DRAG = "drag";
    /** Member name: {@code size}. */
    private static final String SIZE = "size";
    /** Member name: {@code color}. */
    private static final String COLOR = "color";
    /** Member name: {@code opacity}. */
    private static final String OPACITY = "opacity";
    /** Member name: {@code rotation}. */
    private static final String ROTATION = "rotation";
    /** Member name: {@code frames}. */
    private static final String FRAMES = "frames";
    /** Member of a group: the start value. */
    private static final String START = "start";
    /** Member of a group: the end value. */
    private static final String END = "end";

    /**
     * Reads the definition of a document.
     *
     * @param root The root object of the document (never {@code null}).
     * @return The definition.
     * @throws DefinitionException If the format or the version is not the expected one, or a member is unknown, of
     *             the wrong kind, or refused by the builder.
     */
    static ParticleDefinition read(JsonObject root)
    {
        new Configuration(root).checkFormat(ParticleLoader.FORMAT, ParticleLoader.VERSION);
        final ParticleFields fields = new ParticleFields(root, "");
        fields.find(Configuration.FORMAT);
        fields.find(Configuration.VERSION);
        final ParticleDefinitionBuilder builder = new ParticleDefinitionBuilder();
        readEmission(fields, builder);
        readMotion(fields, builder);
        readAppearance(fields, builder);
        readImage(fields, builder);
        fields.checkAllRead();
        return builder.build();
    }

    /**
     * Applies a value to the builder, reporting its refusal at the member.
     *
     * @param fields The fields holding the member.
     * @param value The value of the member.
     * @param name The member name.
     * @param action The call of the builder.
     * @throws DefinitionException If the builder refuses the value.
     */
    private static void apply(ParticleFields fields, JsonValue value, String name, Runnable action)
    {
        try
        {
            action.run();
        }
        catch (final IllegalArgumentException exception)
        {
            throw fields.error(value, exception, name);
        }
    }

    /**
     * Reads the rate, the area and the direction.
     *
     * @param fields The members of the document.
     * @param builder The builder.
     */
    private static void readEmission(ParticleFields fields, ParticleDefinitionBuilder builder)
    {
        final JsonValue rate = fields.find(RATE);
        if (rate != null)
        {
            apply(fields, rate, RATE, () -> builder.rate(fields.toNumber(rate, RATE)));
        }
        final JsonValue area = fields.find(AREA);
        if (area != null)
        {
            final ParticleFields group = fields.group(area, AREA);
            final ParticleArea shape = group.choice("shape", builder.area, ParticleArea.class);
            final double width = group.number("width", builder.areaWidth);
            final double height = group.number("height", builder.areaHeight);
            group.checkAllRead();
            apply(fields, area, AREA, () -> builder.area(shape, width, height));
        }
        final JsonValue direction = fields.find(DIRECTION);
        if (direction != null)
        {
            final ParticleFields group = fields.group(direction, DIRECTION);
            final double angle = group.number("angle", builder.direction);
            final double spread = group.number("spread", builder.spread);
            group.checkAllRead();
            apply(fields, direction, DIRECTION, () -> builder.direction(angle, spread));
        }
    }

    /**
     * Reads the speed, the life, the gravity and the drag.
     *
     * @param fields The members of the document.
     * @param builder The builder.
     */
    private static void readMotion(ParticleFields fields, ParticleDefinitionBuilder builder)
    {
        final JsonValue speed = fields.find(SPEED);
        if (speed != null)
        {
            apply(fields, speed, SPEED, () -> builder.speed(fields.toRange(speed, SPEED)));
        }
        final JsonValue life = fields.find(LIFE);
        if (life != null)
        {
            apply(fields, life, LIFE, () -> builder.life(fields.toRange(life, LIFE)));
        }
        final JsonValue gravity = fields.find(GRAVITY);
        if (gravity != null)
        {
            final double[] pair = fields.pair(gravity, GRAVITY);
            apply(fields, gravity, GRAVITY, () -> builder.gravity(pair[0], pair[1]));
        }
        final JsonValue drag = fields.find(DRAG);
        if (drag != null)
        {
            apply(fields, drag, DRAG, () -> builder.drag(fields.toNumber(drag, DRAG)));
        }
    }

    /**
     * Reads the size, the color, the opacity and the easing.
     *
     * @param fields The members of the document.
     * @param builder The builder.
     */
    private static void readAppearance(ParticleFields fields, ParticleDefinitionBuilder builder)
    {
        final JsonValue size = fields.find(SIZE);
        if (size != null)
        {
            final ParticleFields group = fields.group(size, SIZE);
            final ParticleRange start = group.range(START, builder.sizeStart);
            final ParticleRange end = group.range(END, builder.sizeEnd);
            group.checkAllRead();
            apply(fields, size, SIZE, () -> builder.size(start, end));
        }
        final JsonValue color = fields.find(COLOR);
        if (color != null)
        {
            final ParticleFields group = fields.group(color, COLOR);
            final int start = group.color(START, builder.colorStart);
            final int end = group.color(END, builder.colorEnd);
            group.checkAllRead();
            builder.color(start, end);
        }
        final JsonValue opacity = fields.find(OPACITY);
        if (opacity != null)
        {
            final ParticleFields group = fields.group(opacity, OPACITY);
            final double start = group.number(START, builder.opacityStart);
            final double end = group.number(END, builder.opacityEnd);
            group.checkAllRead();
            apply(fields, opacity, OPACITY, () -> builder.opacity(start, end));
        }
        builder.easing(fields.choice("easing", builder.easing, Easing.class));
    }

    /**
     * Reads the rotation, the frames and the blend mode.
     *
     * @param fields The members of the document.
     * @param builder The builder.
     */
    private static void readImage(ParticleFields fields, ParticleDefinitionBuilder builder)
    {
        final JsonValue rotation = fields.find(ROTATION);
        if (rotation != null)
        {
            final ParticleFields group = fields.group(rotation, ROTATION);
            final ParticleRange start = group.range(START, builder.rotation);
            final ParticleRange spin = group.range("spin", builder.spin);
            group.checkAllRead();
            builder.rotation(start, spin);
        }
        final JsonValue frames = fields.find(FRAMES);
        if (frames != null)
        {
            final ParticleFields group = fields.group(frames, FRAMES);
            final int first = group.integer("first", builder.firstFrame);
            final int last = group.integer("last", builder.lastFrame);
            final ParticleFrames choice = group.choice("choice", builder.frames, ParticleFrames.class);
            group.checkAllRead();
            apply(fields, frames, FRAMES, () -> builder.frames(first, last, choice));
        }
        builder.blend(fields.choice("blend", builder.blend, BlendMode.class));
    }

    /**
     * Private constructor.
     */
    private ParticleDefinitionFile()
    {
        throw new UnsupportedOperationException();
    }
}
