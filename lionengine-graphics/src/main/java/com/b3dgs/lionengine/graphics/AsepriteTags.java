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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;

/**
 * Tags of an Aseprite data file, read and checked as the animations of the sheet for {@link AsepriteDefinition}: the
 * frames Aseprite plays for each direction and repeat count (ADR-0058, ADR-0240, REQ-ATLAS-004).
 */
final class AsepriteTags
{
    /** Field of the tags in the metadata. */
    static final String FRAME_TAGS = "frameTags";
    /** Field of the name of a tag. */
    static final String NAME = "name";
    /** Field of the first frame of a tag. */
    static final String FROM = "from";
    /** Field of the last frame of a tag. */
    static final String TO = "to";
    /** Field of the direction of a tag. */
    static final String DIRECTION = "direction";
    /** Field of the repeat count of a tag. */
    static final String REPEAT = "repeat";
    /** Direction from the first frame to the last. */
    static final String FORWARD = "forward";
    /** Direction from the last frame to the first. */
    static final String REVERSE = "reverse";
    /** Direction back and forth, from the first frame. */
    static final String PING_PONG = "pingpong";
    /** Direction back and forth, from the last frame. */
    static final String PING_PONG_REVERSE = "pingpong_reverse";
    /** Most frames of an animation once its repeat count is unrolled. */
    static final int MAX_UNROLLED = 65_535;

    /** Error message of an empty tag name. */
    private static final String ERROR_NAME = "Empty tag name";
    /** Error message of a tag name given twice. */
    private static final String ERROR_DUPLICATE = "Tag name already used: ";
    /** Error message of a frame index outside the frames. */
    private static final String ERROR_INDEX = "Frame index outside the frames 0 to ";
    /** Error message of a last frame before the first one. */
    private static final String ERROR_ORDER = "Last frame before the first one ";
    /** Error message of an unknown direction. */
    private static final String ERROR_DIRECTION = "Unknown direction, expected forward, reverse, pingpong or "
                                                  + "pingpong_reverse: ";
    /** Error message of a repeat count that is not a number of passes. */
    private static final String ERROR_REPEAT = "Repeat count not an integer, zero or positive: ";
    /** Error message of a repeat count unrolled into too many frames. */
    private static final String ERROR_UNROLLED = "Repeat count of more than " + MAX_UNROLLED + " frames: ";
    /** Separator of the messages. */
    private static final String COLON = ": ";

    /**
     * Reads the tags as animations.
     *
     * @param meta The configuration of the metadata.
     * @param frames The frames of the file.
     * @return The animations by name, in the order of the file, unmodifiable; empty without tag.
     * @throws DefinitionException If a tag is not valid.
     */
    static Map<String, Animation> read(Configuration meta, AsepriteFrames frames)
    {
        final Map<String, Animation> animations = new LinkedHashMap<>();
        final JsonArray tags = meta.getArray(FRAME_TAGS, null);
        if (tags != null)
        {
            final int count = tags.size();
            for (int i = 0; i < count; i++)
            {
                final JsonObject object = tags.get(i).asObject();
                final Configuration tag = new Configuration(object);
                final String name = tag.getString(NAME);
                if (name.isEmpty())
                {
                    throw tag.createError(NAME, ERROR_NAME);
                }
                if (animations.putIfAbsent(name, readTag(tag, object, frames)) != null)
                {
                    throw tag.createError(NAME, ERROR_DUPLICATE + name);
                }
            }
        }
        return Collections.unmodifiableMap(animations);
    }

    /**
     * Reads a tag as an animation.
     *
     * @param tag The configuration of the tag.
     * @param object The object of the tag.
     * @param frames The frames of the file.
     * @return The animation.
     * @throws DefinitionException If the tag is not valid.
     */
    private static Animation readTag(Configuration tag, JsonObject object, AsepriteFrames frames)
    {
        final int from = readIndex(tag, FROM, frames.size());
        final int to = readIndex(tag, TO, frames.size());
        if (to < from)
        {
            throw tag.createError(TO, ERROR_ORDER + from + COLON + to);
        }
        final String direction = tag.getString(DIRECTION);
        final boolean reverse = REVERSE.equals(direction) || PING_PONG_REVERSE.equals(direction);
        final boolean pingPong = PING_PONG.equals(direction) || PING_PONG_REVERSE.equals(direction);
        if (!reverse && !pingPong && !FORWARD.equals(direction))
        {
            throw tag.createError(DIRECTION, ERROR_DIRECTION + direction);
        }
        final int repeat = readRepeat(tag, object, to - from + 1, pingPong);
        final int[] indices;
        final AnimationLoop loop;
        if (repeat == 0)
        {
            indices = unroll(from, to, reverse, false, 1);
            if (pingPong)
            {
                loop = AnimationLoop.PING_PONG;
            }
            else
            {
                loop = AnimationLoop.LOOP;
            }
        }
        else
        {
            indices = unroll(from, to, reverse, pingPong, repeat);
            loop = AnimationLoop.ONCE;
        }
        final double[] durations = new double[indices.length];
        for (int i = 0; i < indices.length; i++)
        {
            durations[i] = frames.getDuration(indices[i]);
        }
        return new Animation(indices, durations, loop);
    }

    /**
     * Reads a frame index.
     *
     * @param tag The configuration of the tag.
     * @param name The field.
     * @param count The number of frames.
     * @return The index, in {@code [0, count[}.
     * @throws DefinitionException If the field is missing, not an {@code int}, or outside the frames.
     */
    private static int readIndex(Configuration tag, String name, int count)
    {
        final int index = tag.getInt(name);
        if (index < 0 || index >= count)
        {
            throw tag.createError(name, ERROR_INDEX + (count - 1) + COLON + index);
        }
        return index;
    }

    /**
     * Reads the optional repeat count: a string of an integer, as Aseprite writes it, or an integer.
     *
     * @param tag The configuration of the tag.
     * @param object The object of the tag.
     * @param length The number of frames of the tag.
     * @param pingPong {@code true} for a ping-pong direction.
     * @return The number of passes, {@code 0} to play endlessly.
     * @throws DefinitionException If the field is neither a string nor an integer, not an integer zero or positive,
     *             or unrolled into more than {@link #MAX_UNROLLED} frames.
     */
    private static int readRepeat(Configuration tag, JsonObject object, int length, boolean pingPong)
    {
        final JsonValue value = object.get(REPEAT);
        int repeat = 0;
        if (value != null)
        {
            if (value.getKind() == JsonValue.Kind.STRING)
            {
                repeat = parse(tag, tag.getString(REPEAT));
            }
            else
            {
                repeat = tag.getInt(REPEAT);
            }
            if (repeat < 0)
            {
                throw tag.createError(REPEAT, ERROR_REPEAT + repeat);
            }
            if (count(length, pingPong, repeat) > MAX_UNROLLED)
            {
                throw tag.createError(REPEAT, ERROR_UNROLLED + repeat);
            }
        }
        return repeat;
    }

    /**
     * Parses a repeat count written as a string.
     *
     * @param tag The configuration of the tag.
     * @param text The text.
     * @return The count.
     * @throws DefinitionException If the text is not an {@code int}.
     */
    private static int parse(Configuration tag, String text)
    {
        try
        {
            return Integer.parseInt(text);
        }
        catch (final NumberFormatException exception)
        {
            final DefinitionException error = tag.createError(REPEAT, ERROR_REPEAT + text);
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Returns the number of frames of a tag once its passes are unrolled.
     *
     * @param length The number of frames of the tag, at least one.
     * @param pingPong {@code true} for a ping-pong direction, whose passes after the first skip the frame where the
     *            previous pass turned.
     * @param repeat The number of passes, zero or positive.
     * @return The number of frames.
     */
    private static long count(int length, boolean pingPong, int repeat)
    {
        final long passes = Math.max(0, repeat - 1);
        return length + passes * next(length, pingPong);
    }

    /**
     * Returns the number of frames of the passes after the first.
     *
     * @param length The number of frames of the tag, at least one.
     * @param pingPong {@code true} for a ping-pong direction.
     * @return The number of frames of a pass after the first.
     */
    private static int next(int length, boolean pingPong)
    {
        int next = length;
        if (pingPong && length > 1)
        {
            next = length - 1;
        }
        return next;
    }

    /**
     * Returns the frames of a tag played a number of passes, as Aseprite plays them: each pass in the direction of
     * the tag, a ping-pong tag turning at each end without playing the end frame twice.
     *
     * @param from The first frame of the tag.
     * @param to The last frame of the tag, not before the first.
     * @param reverse {@code true} to start from the last frame.
     * @param pingPong {@code true} to turn at each pass.
     * @param repeat The number of passes, at least one.
     * @return The frames.
     */
    private static int[] unroll(int from, int to, boolean reverse, boolean pingPong, int repeat)
    {
        final int length = to - from + 1;
        final int skip = length - next(length, pingPong);
        final int[] indices = new int[(int) count(length, pingPong, repeat)];
        int index = 0;
        boolean backward = reverse;
        for (int pass = 0; pass < repeat; pass++)
        {
            int first = 0;
            if (pass > 0)
            {
                first = skip;
            }
            for (int i = first; i < length; i++)
            {
                if (backward)
                {
                    indices[index] = to - i;
                }
                else
                {
                    indices[index] = from + i;
                }
                index++;
            }
            backward ^= pingPong;
        }
        return indices;
    }

    /**
     * Private constructor.
     */
    private AsepriteTags()
    {
        throw new UnsupportedOperationException();
    }
}
