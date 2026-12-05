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
package com.b3dgs.lionengine.platform;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/**
 * The icon of a window: a width, a height and straight-alpha packed {@code 0xAARRGGBB} pixels, row by row from the top
 * left, copied when created (REQ-PLATFORM-003, ADR-0139).
 *
 * <p>
 * The platform API carries pixels only, so that it depends on no image decoder: the game decodes its image with the
 * decoders of {@code graphics} and gives the pixels. Immutable and thread-safe.
 * </p>
 *
 * <p>
 * {@link #getEngineIcon()} is the LionEngine icon, which a window of the engine shows until the game gives its own
 * (ADR-0186).
 * </p>
 *
 * @since 11.0.0
 */
public final class WindowIcon
{
    /** Side of the engine icon, in pixels. */
    private static final int ENGINE_SIDE = 64;
    /** Resource of the engine icon: 64 by 64 big-endian ARGB values, row by row, no header. */
    private static final String ENGINE_RESOURCE = "lionengine-icon.argb";

    /**
     * Returns the LionEngine icon: the default icon of a window of the engine, shown until the game sets its own
     * (ADR-0186).
     *
     * <p>
     * A 64 by 64 picture of the lion head of {@code docs/logo/lionengine-icon.svg}, read once from the resources of
     * {@code platform-api}; the same instance is returned on every call.
     * </p>
     *
     * @return The engine icon (never {@code null}).
     * @since 11.0.0
     */
    public static WindowIcon getEngineIcon()
    {
        return EngineIcon.INSTANCE;
    }

    /** Width in pixels. */
    private final int width;
    /** Height in pixels. */
    private final int height;
    /** Pixels, {@code width * height} values. */
    private final int[] pixels;

    /**
     * Creates an icon.
     *
     * @param width The width in pixels (positive).
     * @param height The height in pixels (positive).
     * @param argb The pixels, at least {@code width * height} values, row by row from the top left; the first
     *            {@code width * height} are copied (never {@code null}).
     * @throws IllegalArgumentException If a size is not positive, or {@code argb} is {@code null} or too short.
     */
    public WindowIcon(int width, int height, int[] argb)
    {
        super();

        if (width <= 0 || height <= 0)
        {
            throw new IllegalArgumentException("Icon size not positive: " + width + " by " + height);
        }
        final long size = (long) width * height;
        if (argb == null || argb.length < size)
        {
            throw new IllegalArgumentException("Icon pixels missing or shorter than " + size);
        }
        this.width = width;
        this.height = height;
        pixels = Arrays.copyOf(argb, (int) size);
    }

    /**
     * Returns the width.
     *
     * @return The width in pixels.
     */
    public int getWidth()
    {
        return width;
    }

    /**
     * Returns the height.
     *
     * @return The height in pixels.
     */
    public int getHeight()
    {
        return height;
    }

    /**
     * Returns a copy of the pixels.
     *
     * @return {@code width * height} values {@code 0xAARRGGBB}, row by row from the top left.
     */
    public int[] getPixels()
    {
        return pixels.clone();
    }

    /**
     * Holder of the engine icon, read at its first use.
     */
    private static final class EngineIcon
    {
        /** The engine icon. */
        private static final WindowIcon INSTANCE = readEngineIcon();

        /**
         * Reads the engine icon from the resources.
         *
         * @return The engine icon.
         * @throws IllegalStateException If the resource is missing or truncated.
         */
        private static WindowIcon readEngineIcon()
        {
            final int[] argb = new int[ENGINE_SIDE * ENGINE_SIDE];
            try (InputStream input = WindowIcon.class.getResourceAsStream(ENGINE_RESOURCE))
            {
                if (input == null)
                {
                    throw new IllegalStateException("Engine icon missing: " + ENGINE_RESOURCE);
                }
                final DataInputStream data = new DataInputStream(input);
                for (int i = 0; i < argb.length; i++)
                {
                    argb[i] = data.readInt();
                }
            }
            catch (final IOException exception)
            {
                throw new IllegalStateException("Engine icon unreadable: " + ENGINE_RESOURCE, exception);
            }
            return new WindowIcon(ENGINE_SIDE, ENGINE_SIDE, argb);
        }

        /**
         * Private constructor.
         */
        private EngineIcon()
        {
            throw new UnsupportedOperationException();
        }
    }
}
