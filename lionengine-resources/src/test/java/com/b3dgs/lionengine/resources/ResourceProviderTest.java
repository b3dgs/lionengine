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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Checks;

/**
 * Test the default methods of {@link ResourceProvider}: a provider of two methods is a complete read-only provider
 * (REQ-RES-006, ADR-0457).
 */
final class ResourceProviderTest extends ResourceProviderContract
{
    @Override
    protected ResourceProvider createProvider(Map<ResourceKey, byte[]> content)
    {
        return new MinimalProvider(Map.copyOf(content));
    }

    /**
     * The defaults are those of a read-only provider, whose refusal names the key.
     */
    @Test
    void testReadOnlyByDefault()
    {
        final ResourceProvider provider = new MinimalProvider(Map.of());

        assertFalse(provider.isWritable());
        final String message = assertThrows(IllegalStateException.class, () -> provider.openWrite(ROOT)).getMessage();
        assertEquals("Read-only provider, nothing to write: " + ROOT.path(), message);
    }

    /**
     * Provider that implements the two methods without default only.
     *
     * @param content The content by key.
     */
    private record MinimalProvider(Map<ResourceKey, byte[]> content) implements ResourceProvider
    {
        @Override
        public boolean has(ResourceKey key)
        {
            Checks.notNull(key, "Key");
            return content.containsKey(key);
        }

        @Override
        public InputStream open(ResourceKey key)
        {
            Checks.notNull(key, "Key");
            final byte[] data = content.get(key);
            if (data == null)
            {
                throw new ResourceException(key, ResourceException.Reason.MISSING, null);
            }
            return new ByteArrayInputStream(data);
        }
    }
}
