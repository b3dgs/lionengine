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

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;

/**
 * Frames of an Aseprite data file, in the hash or the array form, read and checked for {@link AsepriteDefinition}:
 * their rectangles in the image, their offsets in the full frame and their durations (ADR-0241, REQ-ATLAS-004).
 */
final class AsepriteFrames
{
    /** Field of the frames. */
    static final String FRAMES = "frames";
    /** Field of the rectangle of a frame in the image. */
    static final String FRAME = "frame";
    /** Field of the rectangle of a frame in its full frame. */
    static final String SPRITE_SOURCE_SIZE = "spriteSourceSize";
    /** Field of the size of the full frame. */
    static final String SOURCE_SIZE = "sourceSize";
    /** Field of the duration of a frame, in milliseconds. */
    static final String DURATION = "duration";
    /** Field of the rotation of a frame in the image. */
    static final String ROTATED = "rotated";

    /** Milliseconds in a second. */
    private static final double MILLISECONDS = 1000.0;
    /** Error message of a file without frame. */
    private static final String ERROR_EMPTY = "No frame";
    /** Error message of a rotated frame. */
    private static final String ERROR_ROTATED = "Rotated frame not supported, export without rotation";
    /** Error message of a frame outside the image. */
    private static final String ERROR_OUTSIDE = "Frame outside meta.size ";
    /** Error message of a full frame of another size than the first one. */
    private static final String ERROR_SOURCE = "Source size differs from the one of the first frame, ";
    /** Error message of a trimmed rectangle of another size than the frame. */
    private static final String ERROR_TRIM = "Size differs from the one of the frame, ";
    /** Error message of a trimmed rectangle outside the full frame. */
    private static final String ERROR_TRIM_OUTSIDE = "Outside the source size ";
    /** Error message of a duration that is not positive. */
    private static final String ERROR_DURATION = "Duration not positive, in milliseconds: ";
    /** Separator of a size in the messages. */
    private static final String TIMES = "x";
    /** Separator of the messages. */
    private static final String COLON = ": ";

    /**
     * Returns the configurations of the frames, in the order of the file.
     *
     * @param configuration The configuration of the root object.
     * @param root The root object.
     * @return The configurations, at least one.
     * @throws DefinitionException If the frames are missing, neither an object nor an array, empty, or a frame is not
     *             an object.
     */
    private static List<Configuration> list(Configuration configuration, JsonObject root)
    {
        final List<Configuration> list = new ArrayList<>();
        final JsonValue member = root.get(FRAMES);
        if (member != null && member.getKind() == JsonValue.Kind.OBJECT)
        {
            final Configuration hash = configuration.getObject(FRAMES);
            final JsonObject names = member.asObject();
            final int count = names.size();
            for (int i = 0; i < count; i++)
            {
                list.add(hash.getObject(names.getKey(i)));
            }
        }
        else
        {
            final JsonArray array = configuration.getArray(FRAMES);
            final int count = array.size();
            for (int i = 0; i < count; i++)
            {
                list.add(new Configuration(array.get(i).asObject()));
            }
        }
        if (list.isEmpty())
        {
            throw configuration.createError(FRAMES, ERROR_EMPTY);
        }
        return list;
    }

    /**
     * Returns a size for the messages.
     *
     * @param width The width.
     * @param height The height.
     * @return The size, such as {@code 16x24}.
     */
    static String size(int width, int height)
    {
        return width + TIMES + height;
    }

    /** The frames. */
    private final SheetFrames sheetFrames;
    /** The duration of each frame, in seconds. */
    private final double[] durations;

    /**
     * Reads and checks the frames.
     *
     * @param configuration The configuration of the root object.
     * @param root The root object.
     * @param width The width of the image, from {@code meta.size}.
     * @param height The height of the image, from {@code meta.size}.
     * @throws DefinitionException If a frame is not valid.
     */
    AsepriteFrames(Configuration configuration, JsonObject root, int width, int height)
    {
        super();

        final List<Configuration> list = list(configuration, root);
        final int count = list.size();
        final Configuration source = list.get(0).getObject(SOURCE_SIZE);
        final int frameWidth = AsepriteDefinition.readPositive(source, AsepriteDefinition.W);
        final int frameHeight = AsepriteDefinition.readPositive(source, AsepriteDefinition.H);
        final List<SheetFrame> sheet = new ArrayList<>(count);
        durations = new double[count];
        for (int i = 0; i < count; i++)
        {
            final Configuration frame = list.get(i);
            checkSource(frame, frameWidth, frameHeight);
            if (frame.getBoolean(ROTATED, false))
            {
                throw frame.createError(ROTATED, ERROR_ROTATED);
            }
            sheet.add(readFrame(frame, width, height, frameWidth, frameHeight));
            final int duration = frame.getInt(DURATION);
            if (duration <= 0)
            {
                throw frame.createError(DURATION, ERROR_DURATION + duration);
            }
            durations[i] = duration / MILLISECONDS;
        }
        sheetFrames = new SheetFrames(frameWidth, frameHeight, sheet);
    }

    /**
     * Checks that the full frame of a frame has the size of the first one.
     *
     * @param frame The configuration of the frame.
     * @param frameWidth The width of the full frame of the first frame.
     * @param frameHeight The height of the full frame of the first frame.
     * @throws DefinitionException If the source size is missing, not valid, or of another size.
     */
    private static void checkSource(Configuration frame, int frameWidth, int frameHeight)
    {
        final Configuration source = frame.getObject(SOURCE_SIZE);
        final int sourceWidth = AsepriteDefinition.readPositive(source, AsepriteDefinition.W);
        final int sourceHeight = AsepriteDefinition.readPositive(source, AsepriteDefinition.H);
        if (sourceWidth != frameWidth || sourceHeight != frameHeight)
        {
            throw frame.createError(SOURCE_SIZE,
                                    ERROR_SOURCE + size(frameWidth, frameHeight) + COLON
                                                 + size(sourceWidth, sourceHeight));
        }
    }

    /**
     * Reads the rectangle of a frame in the image and its offset in the full frame.
     *
     * @param frame The configuration of the frame.
     * @param width The width of the image.
     * @param height The height of the image.
     * @param frameWidth The width of the full frame.
     * @param frameHeight The height of the full frame.
     * @return The frame.
     * @throws DefinitionException If a rectangle is missing, not valid, outside the image or outside the full frame.
     */
    private static SheetFrame readFrame(Configuration frame, int width, int height, int frameWidth, int frameHeight)
    {
        final Configuration rectangle = frame.getObject(FRAME);
        final int x = AsepriteDefinition.readNotNegative(rectangle, AsepriteDefinition.X);
        final int y = AsepriteDefinition.readNotNegative(rectangle, AsepriteDefinition.Y);
        final int w = AsepriteDefinition.readNotNegative(rectangle, AsepriteDefinition.W);
        final int h = AsepriteDefinition.readNotNegative(rectangle, AsepriteDefinition.H);
        if (outside(x, y, w, h, width, height))
        {
            throw frame.createError(FRAME, ERROR_OUTSIDE + size(width, height));
        }
        final Configuration trim = frame.getObject(SPRITE_SOURCE_SIZE);
        final int trimWidth = trim.getInt(AsepriteDefinition.W);
        final int trimHeight = trim.getInt(AsepriteDefinition.H);
        if (trimWidth != w || trimHeight != h)
        {
            throw frame.createError(SPRITE_SOURCE_SIZE, ERROR_TRIM + size(w, h) + COLON + size(trimWidth, trimHeight));
        }
        final int offsetX = AsepriteDefinition.readNotNegative(trim, AsepriteDefinition.X);
        final int offsetY = AsepriteDefinition.readNotNegative(trim, AsepriteDefinition.Y);
        if (outside(offsetX, offsetY, w, h, frameWidth, frameHeight))
        {
            throw frame.createError(SPRITE_SOURCE_SIZE, ERROR_TRIM_OUTSIDE + size(frameWidth, frameHeight));
        }
        return new SheetFrame(x, y, w, h, offsetX, offsetY);
    }

    /**
     * Tells whether a rectangle passes the right or bottom edge of an area.
     *
     * @param x The left edge, not negative.
     * @param y The top edge, not negative.
     * @param w The width, not negative.
     * @param h The height, not negative.
     * @param width The width of the area.
     * @param height The height of the area.
     * @return {@code true} if a part of the rectangle is outside the area.
     */
    private static boolean outside(int x, int y, int w, int h, int width, int height)
    {
        final boolean wide = (long) x + w > width;
        final boolean high = (long) y + h > height;
        return wide || high;
    }

    /**
     * Returns the frames.
     *
     * @return The frames, in the order of the file.
     */
    SheetFrames getFrames()
    {
        return sheetFrames;
    }

    /**
     * Returns the number of frames.
     *
     * @return The number of frames, at least one.
     */
    int size()
    {
        return durations.length;
    }

    /**
     * Returns the duration of a frame.
     *
     * @param index The index of the frame, in {@code [0, size()[}.
     * @return The duration in seconds, positive.
     */
    double getDuration(int index)
    {
        return durations[index];
    }
}
