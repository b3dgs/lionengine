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
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Content of an Aseprite data file, read and checked by {@link AsepriteLoader}, and the check of the image of the
 * sheet once loaded: it must have the size of {@code meta.size} (ADR-0228 decision 5, ADR-0240, REQ-ATLAS-004).
 * Unknown fields are ignored.
 */
final class AsepriteDefinition implements SheetContent
{
    /** Field of the metadata. */
    static final String META = "meta";
    /** Field of the image file name. */
    static final String IMAGE = "image";
    /** Field of the image size. */
    static final String SIZE = "size";
    /** Field of the slices. */
    static final String SLICES = "slices";
    /** Field of the keys of a slice. */
    static final String KEYS = "keys";
    /** Field of the bounds of a slice key. */
    static final String BOUNDS = "bounds";
    /** Field of the pivot of a slice key. */
    static final String PIVOT = "pivot";
    /** Field of a horizontal position. */
    static final String X = "x";
    /** Field of a vertical position. */
    static final String Y = "y";
    /** Field of a width. */
    static final String W = "w";
    /** Field of a height. */
    static final String H = "h";

    /** Half of a frame, for the default pivot. */
    private static final double HALF = 2.0;
    /** Separator of the folder of a resource key. */
    private static final char SLASH = '/';
    /** Error message of a value that is not positive. */
    private static final String ERROR_POSITIVE = "Not positive: ";
    /** Error message of a negative value. */
    private static final String ERROR_NEGATIVE = "Negative: ";
    /** Error message of an empty image file name. */
    private static final String ERROR_IMAGE = "Empty image file name";
    /** Error message of an image of another size than the file. */
    private static final String ERROR_SIZE = "Image of another size than meta.size: ";

    /**
     * Reads a required positive integer.
     *
     * @param configuration The configuration of the object.
     * @param name The field.
     * @return The value.
     * @throws DefinitionException If the field is missing, not an {@code int}, or not positive.
     */
    static int readPositive(Configuration configuration, String name)
    {
        final int value = configuration.getInt(name);
        if (value <= 0)
        {
            throw configuration.createError(name, ERROR_POSITIVE + value);
        }
        return value;
    }

    /**
     * Reads a required integer, zero or positive.
     *
     * @param configuration The configuration of the object.
     * @param name The field.
     * @return The value.
     * @throws DefinitionException If the field is missing, not an {@code int}, or negative.
     */
    static int readNotNegative(Configuration configuration, String name)
    {
        final int value = configuration.getInt(name);
        if (value < 0)
        {
            throw configuration.createError(name, ERROR_NEGATIVE + value);
        }
        return value;
    }

    /**
     * Reads the image file name and resolves it beside the data file.
     *
     * @param meta The configuration of the metadata.
     * @param key The key of the data file.
     * @return The resource key of the image.
     * @throws DefinitionException If the field is missing, not a string, empty, or not a valid resource key once
     *             resolved.
     */
    private static ResourceKey readImage(Configuration meta, ResourceKey key)
    {
        final String file = meta.getString(IMAGE);
        if (file.isEmpty())
        {
            throw meta.createError(IMAGE, ERROR_IMAGE);
        }
        final int folder = key.path().lastIndexOf(SLASH);
        final String path;
        if (folder < 0)
        {
            path = file;
        }
        else
        {
            path = key.path().substring(0, folder + 1) + file;
        }
        try
        {
            return new ResourceKey(path);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = meta.createError(IMAGE, exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Reads the pivot: the first slice key with a pivot, else the center of the frame.
     *
     * @param meta The configuration of the metadata.
     * @param frameWidth The width of a full frame.
     * @param frameHeight The height of a full frame.
     * @return The horizontal then vertical pivot, in pixels from the top-left corner of a full frame.
     * @throws DefinitionException If a slice read is not valid.
     */
    private static double[] readPivot(Configuration meta, int frameWidth, int frameHeight)
    {
        double[] pivot = null;
        final JsonArray slices = meta.getArray(SLICES, null);
        if (slices != null)
        {
            final int count = slices.size();
            for (int i = 0; i < count && pivot == null; i++)
            {
                pivot = readSlicePivot(new Configuration(slices.get(i).asObject()));
            }
        }
        if (pivot == null)
        {
            pivot = new double[]
            {
                frameWidth / HALF, frameHeight / HALF
            };
        }
        return pivot;
    }

    /**
     * Reads the pivot of the first key of a slice that has one.
     *
     * @param slice The configuration of the slice.
     * @return The horizontal then vertical pivot, in pixels from the top-left corner of a full frame, {@code null} if
     *         no key of the slice has a pivot.
     * @throws DefinitionException If the keys are missing or not valid, or the key with a pivot has no valid bounds.
     */
    private static double[] readSlicePivot(Configuration slice)
    {
        double[] pivot = null;
        final JsonArray keys = slice.getArray(KEYS);
        final int count = keys.size();
        for (int i = 0; i < count && pivot == null; i++)
        {
            final JsonObject object = keys.get(i).asObject();
            if (object.has(PIVOT))
            {
                final Configuration key = new Configuration(object);
                final Configuration bounds = key.getObject(BOUNDS);
                final Configuration point = key.getObject(PIVOT);
                pivot = new double[]
                {
                    (double) bounds.getInt(X) + point.getInt(X), (double) bounds.getInt(Y) + point.getInt(Y)
                };
            }
        }
        return pivot;
    }

    /** The configuration of the metadata, for the errors. */
    private final Configuration metadata;
    /** The image key. */
    private final ResourceKey imageKey;
    /** The width of the image, from {@code meta.size}. */
    private final int imageWidth;
    /** The height of the image, from {@code meta.size}. */
    private final int imageHeight;
    /** The frames. */
    private final AsepriteFrames frames;
    /** The horizontal pivot in pixels. */
    private final double pivotX;
    /** The vertical pivot in pixels. */
    private final double pivotY;
    /** The animations by name, in the order of the file. */
    private final Map<String, Animation> animations;

    /**
     * Reads and checks a data file, except what needs the image.
     *
     * @param key The key of the data file, beside which the image is resolved.
     * @param root The root object of the file.
     * @throws DefinitionException If the file is not valid.
     */
    AsepriteDefinition(ResourceKey key, JsonObject root)
    {
        super();

        final Configuration configuration = new Configuration(root);
        metadata = configuration.getObject(META);
        imageKey = readImage(metadata, key);
        final Configuration size = metadata.getObject(SIZE);
        imageWidth = readPositive(size, W);
        imageHeight = readPositive(size, H);
        frames = new AsepriteFrames(configuration, root, imageWidth, imageHeight);
        animations = AsepriteTags.read(metadata, frames);
        final SheetFrames sheet = frames.getFrames();
        final double[] pivot = readPivot(metadata, sheet.frameWidth(), sheet.frameHeight());
        pivotX = pivot[0];
        pivotY = pivot[1];
    }

    /**
     * Returns the image key.
     *
     * @return The resource key of the image, beside the data file.
     */
    ResourceKey getImage()
    {
        return imageKey;
    }

    /**
     * Returns the frames.
     *
     * @return The frames, in the order of the file.
     */
    SheetFrames getFrames()
    {
        return frames.getFrames();
    }

    /**
     * Returns the horizontal pivot.
     *
     * @return The pivot in pixels from the left edge of a full frame.
     */
    double getPivotX()
    {
        return pivotX;
    }

    /**
     * Returns the vertical pivot.
     *
     * @return The pivot in pixels from the top edge of a full frame.
     */
    double getPivotY()
    {
        return pivotY;
    }

    @Override
    public Map<String, Animation> getAnimations()
    {
        return animations;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * An Aseprite export has no template.
     * </p>
     */
    @Override
    public Map<String, ColorMapping> getTemplates()
    {
        return Collections.emptyMap();
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The image must have the size of {@code meta.size}, inside which every frame was checked.
     * </p>
     */
    @Override
    public void check(int width, int height)
    {
        if (width != imageWidth || height != imageHeight)
        {
            final String actual = AsepriteFrames.size(width, height);
            final String expected = AsepriteFrames.size(imageWidth, imageHeight);
            throw metadata.createError(SIZE, ERROR_SIZE + actual + ", expected " + expected);
        }
    }
}
