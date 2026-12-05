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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test {@link FakeResourceProvider} against the writable provider contract, so that the tests that use it rely on a
 * provider that behaves like the real ones, and its failures on demand.
 */
final class FakeResourceProviderTest extends WritableProviderContract
{
    @Override
    protected ResourceProvider createWritableProvider()
    {
        return new FakeResourceProvider(true);
    }

    /**
     * An unreadable key is present and listed until deleted; an unwritable key refuses writing and keeps its content.
     */
    @Test
    void testFailures()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        provider.put(ALPHA, bytes("alpha"));
        provider.failOn(BETA);
        provider.failWriteOn(ALPHA);

        assertTrue(provider.has(BETA));
        assertEquals(List.of(ALPHA, BETA), provider.list(FOLDER));
        assertEquals(ResourceException.Reason.INACCESSIBLE,
                     assertThrows(ResourceException.class, () -> provider.open(BETA)).getReason());
        assertEquals(ResourceException.Reason.INACCESSIBLE,
                     assertThrows(ResourceException.class, () -> provider.openWrite(ALPHA)).getReason());
        assertArrayEquals(bytes("alpha"), readAll(provider.open(ALPHA)));

        assertTrue(provider.delete(BETA));
        assertFalse(provider.has(BETA));
    }

    /**
     * A read-only fake refuses writing, listing and deleting, as the default methods do.
     */
    @Test
    void testReadOnly()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);

        assertFalse(provider.isWritable());
        assertThrows(IllegalStateException.class, () -> provider.openWrite(ALPHA));
        assertThrows(IllegalStateException.class, () -> provider.list(FOLDER));
        assertThrows(IllegalStateException.class, () -> provider.delete(ALPHA));
    }
}
