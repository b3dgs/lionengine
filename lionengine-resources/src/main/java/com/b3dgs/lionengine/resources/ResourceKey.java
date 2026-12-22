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
package com.b3dgs.lionengine.resources;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Parameter;

/**
 * Identifier of a resource: a logical path, the same for every origin (ADR-0005, ADR-0007, REQ-RES-005).
 *
 * <p>
 * A valid path uses {@code /} as separator, is case-sensitive, does not start with {@code /}, and has no empty,
 * {@code .} or {@code ..} segment; a {@code \} is rejected, never converted. Nothing is converted, so the path given is
 * the path kept, and two keys are equal when their paths are equal. A resource is never assumed to be a file.
 * </p>
 *
 * <p>
 * Keys are ordered by path, in ascending {@link String#compareTo} order, the order of the lists of a provider
 * (ADR-0457); the order agrees with equality. Immutable and thread-safe.
 * </p>
 *
 * @param path The logical path, for example {@code sprites/hero.png}.
 * @since 11.0.0
 */
public record ResourceKey(String path) implements Comparable<ResourceKey>
{
    /** Path separator. */
    private static final char SEPARATOR = '/';
    /** Rejected separator. */
    private static final char BACKSLASH = '\\';
    /** Character of the current and parent segments. */
    private static final char DOT = '.';
    /** Error message of an invalid path. */
    private static final String ERROR_PATH = "Invalid resource key: ";

    /**
     * Checks a path.
     *
     * @param path The path to check.
     * @throws IllegalArgumentException If the path is not valid.
     */
    private static void validate(String path)
    {
        if (path == null || path.isEmpty() || path.indexOf(BACKSLASH) >= 0)
        {
            throw new IllegalArgumentException(ERROR_PATH + path);
        }
        final int length = path.length();
        int start = 0;
        while (start <= length)
        {
            final int separator = path.indexOf(SEPARATOR, start);
            final int end = separator < 0 ? length : separator;
            if (!isValidSegment(path, start, end))
            {
                throw new IllegalArgumentException(ERROR_PATH + path);
            }
            start = end + 1;
        }
    }

    /**
     * Tells whether a segment is valid: not empty, not {@code .} and not {@code ..}.
     *
     * @param path The path.
     * @param start The first index of the segment (included).
     * @param end The last index of the segment (excluded).
     * @return {@code true} if the segment is valid.
     */
    private static boolean isValidSegment(String path, int start, int end)
    {
        final int size = end - start;
        if (size == 0)
        {
            return false;
        }
        final boolean dots = size <= 2 && path.charAt(start) == DOT && path.charAt(end - 1) == DOT;
        return !dots;
    }

    /**
     * Reads the key a member of a definition file gives.
     *
     * @param configuration The configuration of the object that holds the member (never {@code null}).
     * @param parameter The parameter of the member (never {@code null}).
     * @return The key; {@code null} if the member is absent and its parameter optional.
     * @throws DefinitionException If the member is missing and required, or not a valid resource key, located at it.
     * @throws IllegalArgumentException If an argument is {@code null}.
     */
    public static ResourceKey read(Configuration configuration, Parameter<String> parameter)
    {
        if (configuration == null || parameter == null)
        {
            throw new IllegalArgumentException("Configuration and parameter must not be null");
        }
        final String path = parameter.read(configuration);
        try
        {
            return path == null ? null : new ResourceKey(path);
        }
        catch (final IllegalArgumentException exception)
        {
            final DefinitionException error = configuration.createError(parameter.getName(), exception.getMessage());
            error.initCause(exception);
            throw error;
        }
    }

    /**
     * Creates a key.
     *
     * @param path The logical path (never {@code null}).
     * @throws IllegalArgumentException If the path is {@code null}, empty or not valid.
     */
    public ResourceKey
    {
        validate(path);
    }

    /**
     * Returns the extension of the key: the end of its last segment after the last dot of that segment (ADR-0163).
     *
     * <p>
     * The case is kept, as in the path: {@code sprites/hero.png} gives {@code png}, {@code music/theme.OGG} gives
     * {@code OGG}, {@code shaders/crt.glsl.txt} gives {@code txt}; {@code data/readme} and {@code data.v2/readme} give
     * an empty extension, as does {@code data/name.} (nothing after its dot).
     * </p>
     *
     * @return The extension without its dot, empty if the last segment has no dot.
     * @since 11.0.0
     */
    public String getExtension()
    {
        final int dot = path.lastIndexOf(DOT);
        final String extension;
        if (dot > path.lastIndexOf(SEPARATOR))
        {
            extension = path.substring(dot + 1);
        }
        else
        {
            extension = "";
        }
        return extension;
    }

    /**
     * Compares two keys by their path, in ascending {@link String#compareTo} order.
     *
     * @param other The other key (never {@code null}).
     * @return A negative value, zero or a positive value when this path is before, equal to or after the other one.
     * @throws NullPointerException If {@code other} is {@code null}, as {@link Comparable} requires.
     * @since 11.0.0
     */
    @Override
    public int compareTo(ResourceKey other)
    {
        return path.compareTo(other.path);
    }

    /**
     * Returns the logical path.
     *
     * @return The logical path.
     */
    @Override
    public String toString()
    {
        return path;
    }
}
