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
package com.b3dgs.lionengine.render.libretro;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test {@link LibretroText} and {@link LibretroException} (REQ-FILTER-008, ADR-0135).
 */
final class LibretroTextTest
{
    /**
     * Lines lose their carriage return and a leading byte order mark; a final line feed ends the last line.
     */
    @Test
    void testSplit()
    {
        assertEquals(List.of("a", "b", ""), LibretroText.split((char) 0xFEFF + "a\r\nb\n\n"));
        assertEquals(List.of("a", "b"), LibretroText.split("a\nb"));
        assertEquals(List.of(""), LibretroText.split(""));
        assertEquals(List.of(""), LibretroText.split("\n"));
        assertEquals(List.of(""), LibretroText.split("\r"));
    }

    /**
     * Line comments are removed, block comments become a space and may span lines; the lines are kept.
     */
    @Test
    void testWithoutComments()
    {
        assertEquals(List.of("a   c ", "x ", " ", "", " code", "e   f"),
                     LibretroText.withoutComments(List.of("a /* b */ c // d",
                                                          "x // y /* z",
                                                          "/* start",
                                                          "middle",
                                                          "end */ code",
                                                          "e /**/ f")));
    }

    /**
     * A file is read as UTF-8 lines; a missing one is a resource failure.
     */
    @Test
    void testRead()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final ResourceKey file = new ResourceKey("text.glsl");
        provider.put(file, "caf\u00e9\nend\n".getBytes(StandardCharsets.UTF_8));
        final Resources resources = new Resources(provider);
        final ResourceKey missing = new ResourceKey("missing.glsl");

        assertEquals(List.of("caf\u00e9", "end"), LibretroText.read(resources, file));
        assertThrows(ResourceException.class, () -> LibretroText.read(resources, missing));
    }

    /**
     * A file of at most 1 MiB is read; a larger one is refused on line 1 (ADR-0163).
     */
    @Test
    void testSize()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        final ResourceKey largest = new ResourceKey("largest.glsl");
        final ResourceKey large = new ResourceKey("large.glsl");
        final byte[] data = new byte[LibretroText.MAX_SIZE];
        Arrays.fill(data, (byte) 'a');
        provider.put(largest, data);
        provider.put(large, Arrays.copyOf(data, LibretroText.MAX_SIZE + 1));
        final Resources resources = new Resources(provider);

        assertEquals(LibretroText.MAX_SIZE, LibretroText.read(resources, largest).get(0).length());
        final LibretroException exception = assertThrows(LibretroException.class,
                                                          () -> LibretroText.read(resources, large));
        assertEquals("File larger than 1048576 bytes (large.glsl:1)", exception.getMessage());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * The exception names its file and line.
     */
    @Test
    void testException()
    {
        final ResourceKey file = new ResourceKey("presets/test.glslp");
        final IllegalArgumentException cause = new IllegalArgumentException("cause");
        final LibretroException exception = new LibretroException("Refused", file, 3, cause);

        assertEquals("Refused (presets/test.glslp:3)", exception.getMessage());
        assertEquals(file, exception.getFile());
        assertEquals(3, exception.getLine());
        assertEquals(cause, exception.getCause());
        assertNull(new LibretroException("Refused", file, 1).getCause());
    }
}
