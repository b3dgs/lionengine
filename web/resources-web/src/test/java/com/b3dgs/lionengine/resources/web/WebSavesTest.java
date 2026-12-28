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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.WritableProviderContract;

/**
 * Binds the {@link WritableProviderContract} to the saves of the browser, over a storage in memory, and tests what they
 * keep in it (REQ-RES-010, ADR-0545).
 */
final class WebSavesTest extends WritableProviderContract
{
    @Override
    protected ResourceProvider createWritableProvider()
    {
        return new WebSaves(new FakeStorage(Integer.MAX_VALUE), "test");
    }

    /**
     * Two games of the same site do not see the saves of each other, nor the other texts of the site.
     *
     * @throws IOException Never.
     */
    @Test
    void testGamesApart() throws IOException
    {
        final FakeStorage storage = new FakeStorage(Integer.MAX_VALUE);
        storage.set("theme", "dark");
        final WebSaves first = new WebSaves(storage, "first");
        final WebSaves second = new WebSaves(storage, "second");
        write(first, ROOT, bytes("first"));
        write(second, ROOT, bytes("second"));
        assertArrayEquals(bytes("first"), readAll(first.open(ROOT)));
        assertEquals(List.of(ROOT), first.list(""));
        first.delete(ROOT);
        assertArrayEquals(bytes("second"), readAll(second.open(ROOT)));
        assertEquals("dark", storage.get("theme"));
    }

    /**
     * A write the browser refuses fails at its end, and leaves the previous content.
     *
     * @throws IOException Never.
     */
    @Test
    void testNoSpace() throws IOException
    {
        final WebSaves saves = new WebSaves(new FakeStorage(8), "test");
        write(saves, ROOT, bytes("short"));
        final OutputStream output = saves.openWrite(ROOT);
        output.write(bytes("a content too long"));
        assertThrows(IOException.class, output::close);
        assertArrayEquals(bytes("short"), readAll(saves.open(ROOT)));
    }

    /**
     * A text that is not a save is refused, and an invalid game too.
     *
     * @throws IOException Never.
     */
    @Test
    void testInvalid() throws IOException
    {
        final FakeStorage storage = new FakeStorage(Integer.MAX_VALUE);
        storage.set("lionengine/test/" + ROOT.path(), "not base 64!");
        final WebSaves saves = new WebSaves(storage, "test");
        final ResourceException exception = assertThrows(ResourceException.class, () -> saves.open(ROOT));
        assertEquals(ResourceException.Reason.INACCESSIBLE, exception.getReason());
        assertThrows(IllegalArgumentException.class, () -> new WebSaves(storage, "Not a game id"));
        assertThrows(IllegalArgumentException.class, () -> new WebSaves(storage, "a".repeat(1000)));
        assertFalse(saves.has(EMPTY));
    }
}
