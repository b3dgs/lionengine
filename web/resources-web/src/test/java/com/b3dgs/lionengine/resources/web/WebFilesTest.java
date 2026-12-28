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
package com.b3dgs.lionengine.resources.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test the loading of the files of the page before the game (REQ-RES-001, ADR-0545).
 */
@Timeout(30)
final class WebFilesTest
{
    /** Number of files read. */
    private final AtomicInteger reads = new AtomicInteger();

    /**
     * Gives an index of twenty files, each with a content of one byte.
     *
     * @param path The path.
     * @return The content.
     * @throws IOException For the path {@code absent}.
     */
    private byte[] read(String path) throws IOException
    {
        if (WebFiles.INDEX.equals(path))
        {
            final StringBuilder index = new StringBuilder();
            for (int i = 0; i < 20; i++)
            {
                index.append("file").append(i).append(".bin\r\n");
            }
            return index.append('\n').toString().getBytes(StandardCharsets.UTF_8);
        }
        reads.incrementAndGet();
        return new byte[1];
    }

    /**
     * Each file is read once, told once, and not read again when it is opened.
     *
     * @throws IOException Never.
     */
    @Test
    void testPreload() throws IOException
    {
        final WebFiles files = new WebFiles(this::read);
        final List<Integer> progress = new ArrayList<>();
        files.preload((loaded, count) ->
        {
            assertEquals(20, count);
            progress.add(Integer.valueOf(loaded));
        });
        assertEquals(20, progress.size());
        assertEquals(20, progress.get(19).intValue());
        assertEquals(1, files.open(new ResourceKey("file7.bin")).available());
        assertEquals(20, reads.get());
        assertThrows(IllegalArgumentException.class, () -> files.preload(null));
    }

    /**
     * A file the server does not give stops the loading, and tells its key.
     *
     * @throws IOException Never.
     */
    @Test
    void testRefused() throws IOException
    {
        final WebFiles files = new WebFiles(path ->
        {
            if (WebFiles.INDEX.equals(path))
            {
                return "absent".getBytes(StandardCharsets.UTF_8);
            }
            throw new IOException(path);
        });
        final ResourceException exception = assertThrows(ResourceException.class, () -> files.preload((loaded, count) ->
        {
            // Never called.
        }));
        assertEquals(new ResourceKey("absent"), exception.getKey());
        assertEquals(ResourceException.Reason.INACCESSIBLE, exception.getReason());
        assertThrows(IOException.class, () -> new WebFiles(path ->
        {
            throw new IOException(path);
        }));
    }
}
