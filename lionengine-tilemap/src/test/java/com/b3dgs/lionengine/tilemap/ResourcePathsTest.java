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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Tests of {@link ResourcePaths}: the resolution of relative paths and the bounded read (REQ-RES-005, ADR-0088).
 */
final class ResourcePathsTest
{
    /**
     * Creates the test.
     */
    ResourcePathsTest()
    {
        super();
    }

    /**
     * Paths are resolved from the folder of the base, with {@code .} and {@code ..} applied.
     *
     * @param base The base key.
     * @param path The relative path.
     * @param expected The resolved key.
     */
    @ParameterizedTest
    @CsvSource(
    {
        "maps/level.tmj, tiles.png, maps/tiles.png", "level.tmj, tiles.png, tiles.png",
        "maps/level.tmj, ../tiles.png, tiles.png", "a/b/c/level.tmj, ../../x/./y.png, a/x/y.png",
        "maps/level.tmj, ./sub/tiles.png, maps/sub/tiles.png", "maps/level.tmj, sub/../tiles.png, maps/tiles.png"
    })
    void testResolve(String base, String path, String expected)
    {
        assertEquals(new ResourceKey(expected), ResourcePaths.resolve(new ResourceKey(base), path));
    }

    /**
     * Empty, absolute, empty-segment, above-root and invalid paths are refused.
     *
     * @param path The relative path.
     */
    @ParameterizedTest
    @ValueSource(strings =
    {
        "", "/tiles.png", "a//b.png", "../../tiles.png", "..", ".", "sub/", "a\\b.png"
    })
    void testInvalid(String path)
    {
        final ResourceKey base = new ResourceKey("maps/level.tmj");

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> ResourcePaths.resolve(base, path));

        assertEquals("Invalid path: " + path, exception.getMessage());
    }

    /**
     * A read stops at its limit and closes the stream.
     */
    @Test
    void testReadLimit()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final ResourceKey key = new ResourceKey("data.bin");
        final byte[] data = new byte[10_000];
        data[4_999] = 7;
        provider.put(key, data);
        final Resources resources = new Resources(provider);

        assertEquals(5_000, ResourcePaths.read(resources, key, 5_000L).length);
        assertArrayEquals(data, ResourcePaths.read(resources, key, 20_000L));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A missing resource is its resource exception.
     */
    @Test
    void testReadMissing()
    {
        final Resources resources = new Resources(new FakeResourceProvider(false));
        final ResourceKey key = new ResourceKey("missing.bin");

        final ResourceException exception = assertThrows(ResourceException.class,
                                                         () -> ResourcePaths.read(resources, key, 1L));

        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
    }
}
