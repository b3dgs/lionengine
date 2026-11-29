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
package com.b3dgs.lionengine.tilemap;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Resource helpers of the map loaders: the resolution of a path written relative to the file that names it, as Tiled
 * writes the tileset and image paths, and the bounded reading of a file (REQ-RES-005, ADR-0007, ADR-0088).
 */
final class ResourcePaths
{
    /** Path separator. */
    private static final char SEPARATOR = '/';
    /** Current folder segment. */
    private static final String CURRENT = ".";
    /** Parent folder segment. */
    private static final String PARENT = "..";
    /** Error message of an invalid path. */
    private static final String ERROR_PATH = "Invalid path: ";
    /** Size of the read buffer in bytes. */
    private static final int BUFFER_SIZE = 4096;

    /**
     * Private constructor.
     */
    private ResourcePaths()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Resolves a path relative to the folder of a resource: {@code .} segments are dropped and each {@code ..} removes
     * the folder before it, as long as the result stays inside the root of the resources.
     *
     * @param base The resource that names the path (never {@code null}); its folder is its key up to its last
     *            {@code /}, the root if it has none.
     * @param path The relative path, {@code /} separated (never {@code null}).
     * @return The key of the resolved resource.
     * @throws IllegalArgumentException If the path is empty, starts with {@code /}, ends with a {@code .} or
     *             {@code ..} segment (a folder), has an empty segment, goes above the root, or does not give a valid
     *             resource key.
     */
    static ResourceKey resolve(ResourceKey base, String path)
    {
        if (path.isEmpty() || path.charAt(0) == SEPARATOR || isFolder(path))
        {
            throw new IllegalArgumentException(ERROR_PATH + path);
        }
        final List<String> segments = new ArrayList<>();
        final String folder = base.path();
        final int last = folder.lastIndexOf(SEPARATOR);
        if (last > 0)
        {
            append(segments, folder.substring(0, last), path);
        }
        append(segments, path, path);
        if (segments.isEmpty())
        {
            throw new IllegalArgumentException(ERROR_PATH + path);
        }
        final StringBuilder key = new StringBuilder(segments.get(0));
        for (int i = 1; i < segments.size(); i++)
        {
            key.append(SEPARATOR).append(segments.get(i));
        }
        try
        {
            return new ResourceKey(key.toString());
        }
        catch (final IllegalArgumentException exception)
        {
            throw new IllegalArgumentException(ERROR_PATH + path, exception);
        }
    }

    /**
     * Tells whether a path ends with a {@code .} or {@code ..} segment, so names a folder.
     *
     * @param path The path.
     * @return {@code true} if its last segment is {@code .} or {@code ..}.
     */
    private static boolean isFolder(String path)
    {
        final String last = path.substring(path.lastIndexOf(SEPARATOR) + 1);
        return CURRENT.equals(last) || PARENT.equals(last);
    }

    /**
     * Appends the segments of a path to a list, applying {@code .} and {@code ..}.
     *
     * @param segments The segments so far.
     * @param path The path to append.
     * @param original The path being resolved, for the message.
     * @throws IllegalArgumentException If a segment is empty or a {@code ..} goes above the root.
     */
    private static void append(List<String> segments, String path, String original)
    {
        int start = 0;
        while (start <= path.length())
        {
            int end = path.indexOf(SEPARATOR, start);
            if (end < 0)
            {
                end = path.length();
            }
            final String segment = path.substring(start, end);
            if (segment.isEmpty() || PARENT.equals(segment) && segments.isEmpty())
            {
                throw new IllegalArgumentException(ERROR_PATH + original);
            }
            if (PARENT.equals(segment))
            {
                segments.remove(segments.size() - 1);
            }
            else if (!CURRENT.equals(segment))
            {
                segments.add(segment);
            }
            start = end + 1;
        }
    }

    /**
     * Reads the bytes of a resource, at most {@code limit} bytes, and closes its stream.
     *
     * @param resources The resources.
     * @param key The resource key.
     * @param limit The largest number of bytes read; a longer resource is cut at it, so that the caller refuses it.
     * @return The bytes read.
     * @throws ResourceException If the resource is missing or cannot be read.
     */
    static byte[] read(Resources resources, ResourceKey key, long limit)
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final byte[] buffer = new byte[BUFFER_SIZE];
        try (InputStream input = resources.open(key))
        {
            long remaining = limit;
            while (remaining > 0L)
            {
                final int count = input.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                if (count < 0)
                {
                    break;
                }
                output.write(buffer, 0, count);
                remaining -= count;
            }
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
        return output.toByteArray();
    }
}
