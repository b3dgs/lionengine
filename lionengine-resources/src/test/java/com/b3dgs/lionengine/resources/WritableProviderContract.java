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
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * Contract suite of a writable {@link ResourceProvider}: whole replace at the first close, listing and deleting
 * (ADR-0045, ADR-0189, REQ-SAVE-002).
 *
 * <p>
 * Published in the {@code resources} test JAR: every writable provider binds it by extending this class and creating
 * an empty provider; the provider then also runs the {@link ResourceProviderContract}, its content written through
 * {@link ResourceProvider#openWrite(ResourceKey)}. The keys never differ by case only, so that the suite runs on a
 * case-insensitive file system too.
 * </p>
 *
 * @since 11.0.0
 */
public abstract class WritableProviderContract extends ResourceProviderContract
{
    /** Folder of the listed keys. */
    protected static final String FOLDER = "saves";
    /** Key of the folder, first in order: an upper case letter sorts before the lower case ones. */
    protected static final ResourceKey UPPER_FIRST = new ResourceKey("saves/Zeta.json");
    /** Key of the folder, whose name continues {@link #ALPHA} with a character sorted before its dot. */
    protected static final ResourceKey ALPHA_TWO = new ResourceKey("saves/alpha-2.json");
    /** Key of the folder. */
    protected static final ResourceKey ALPHA = new ResourceKey("saves/alpha.json");
    /** Key of the folder, last in order. */
    protected static final ResourceKey BETA = new ResourceKey("saves/beta.json");
    /** Key in a sub-folder of the folder, never listed with the folder. */
    protected static final ResourceKey DEEP = new ResourceKey("saves/old/deep.json");

    /**
     * Encodes a text.
     *
     * @param text The text.
     * @return The UTF-8 bytes.
     */
    protected static byte[] bytes(String text)
    {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Writes a whole content and closes the stream.
     *
     * @param provider The writable provider.
     * @param key The key.
     * @param data The content.
     */
    protected static void write(ResourceProvider provider, ResourceKey key, byte[] data)
    {
        try (OutputStream output = provider.openWrite(key))
        {
            output.write(data);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Creates an empty writable provider.
     *
     * @return The provider, holding nothing.
     */
    protected abstract ResourceProvider createWritableProvider();

    /**
     * Creates an empty writable provider, then writes the content through it.
     *
     * @param content The content by key.
     * @return The provider.
     */
    @Override
    protected ResourceProvider createProvider(Map<ResourceKey, byte[]> content)
    {
        final ResourceProvider provider = createWritableProvider();
        content.forEach((key, data) -> write(provider, key, data));
        return provider;
    }

    /**
     * Creates an empty writable provider holding the keys of {@link #FOLDER}, in an order that is not theirs.
     *
     * @return The provider.
     */
    private ResourceProvider createFolder()
    {
        final ResourceProvider provider = createWritableProvider();
        for (final ResourceKey key : List.of(BETA, DEEP, ALPHA, UPPER_FIRST, ALPHA_TWO, ROOT))
        {
            write(provider, key, bytes(key.path()));
        }
        return provider;
    }

    /**
     * The provider is writable and starts empty; the written keys, in new folders too, read back their content.
     */
    @Test
    void testWriteThenRead()
    {
        final ResourceProvider provider = createWritableProvider();

        assertTrue(provider.isWritable());
        assertFalse(provider.has(NESTED));
        assertEquals(List.of(), provider.list(""));

        write(provider, NESTED, bytes("nested"));
        write(provider, EMPTY, new byte[0]);

        assertTrue(provider.has(NESTED));
        assertArrayEquals(bytes("nested"), readAll(provider.open(NESTED)));
        assertArrayEquals(new byte[0], readAll(provider.open(EMPTY)));
    }

    /**
     * A new content replaces the previous one whole, a shorter one included.
     */
    @Test
    void testReplaceWhole()
    {
        final ResourceProvider provider = createWritableProvider();
        write(provider, ROOT, bytes("a long first content"));

        write(provider, ROOT, bytes("short"));

        assertArrayEquals(bytes("short"), readAll(provider.open(ROOT)));
        write(provider, ROOT, new byte[0]);
        assertArrayEquals(new byte[0], readAll(provider.open(ROOT)));
    }

    /**
     * Before its first close, a stream changes nothing, flushed or not: an existing key keeps its content, a new key is
     * neither present nor listed; so a stream never closed changes nothing. The close makes both readable.
     *
     * @throws IOException If a stream fails.
     */
    @Test
    void testNothingVisibleBeforeClose() throws IOException
    {
        final ResourceProvider provider = createWritableProvider();
        write(provider, ALPHA, bytes("previous"));

        final OutputStream replaced = provider.openWrite(ALPHA);
        final OutputStream created = provider.openWrite(BETA);
        replaced.write(bytes("next"));
        created.write(bytes("created"));
        replaced.flush();
        created.flush();

        assertArrayEquals(bytes("previous"), readAll(provider.open(ALPHA)));
        assertFalse(provider.has(BETA));
        assertEquals(List.of(ALPHA), provider.list(FOLDER));

        replaced.close();
        created.close();

        assertArrayEquals(bytes("next"), readAll(provider.open(ALPHA)));
        assertArrayEquals(bytes("created"), readAll(provider.open(BETA)));
        assertEquals(List.of(ALPHA, BETA), provider.list(FOLDER));
    }

    /**
     * A second close has no effect: it neither fails nor writes the content again over a later one.
     *
     * @throws IOException If a stream fails.
     */
    @Test
    void testSecondClose() throws IOException
    {
        final ResourceProvider provider = createWritableProvider();
        final OutputStream first = provider.openWrite(ALPHA);
        first.write(bytes("first"));
        first.close();
        write(provider, ALPHA, bytes("second"));

        assertDoesNotThrow(first::close);

        assertArrayEquals(bytes("second"), readAll(provider.open(ALPHA)));
        assertEquals(List.of(ALPHA), provider.list(FOLDER));
    }

    /**
     * A folder lists the keys stored directly in it, sorted by path in {@link String#compareTo} order, without its
     * sub-folders and their keys.
     */
    @Test
    void testList()
    {
        final ResourceProvider provider = createFolder();

        assertEquals(List.of(UPPER_FIRST, ALPHA_TWO, ALPHA, BETA), provider.list(FOLDER));
        assertEquals(List.of(DEEP), provider.list("saves/old"));
    }

    /**
     * {@code ""} lists the root; a folder that does not exist, and a resource that is not a folder, list nothing.
     */
    @Test
    void testListRootAndAbsent()
    {
        final ResourceProvider provider = createFolder();

        assertEquals(List.of(ROOT), provider.list(""));
        assertEquals(List.of(), provider.list("absent"));
        assertEquals(List.of(), provider.list("saves/absent/deeper"));
        assertEquals(List.of(), provider.list(ROOT.path()));
    }

    /**
     * The list belongs to the caller: changing it changes neither the provider nor the next list.
     */
    @Test
    void testListOwnedByCaller()
    {
        final ResourceProvider provider = createFolder();

        final List<ResourceKey> keys = provider.list(FOLDER);
        keys.clear();

        assertEquals(4, provider.list(FOLDER).size());
        assertTrue(provider.has(ALPHA));
    }

    /**
     * A folder follows the key rules: {@code null}, a leading or trailing separator, an empty, {@code .} or
     * {@code ..} segment and a backslash are refused.
     */
    @Test
    void testListArguments()
    {
        final ResourceProvider provider = createFolder();

        assertThrows(IllegalArgumentException.class, () -> provider.list(null));
        for (final String folder : List.of("/saves", "saves/", "saves//old", ".", "saves/..", "saves\\old"))
        {
            assertThrows(IllegalArgumentException.class, () -> provider.list(folder), folder);
        }
    }

    /**
     * Deleting removes the key only: {@code true} once, then {@code false}; the key is then missing, unlisted, and
     * can be written again.
     */
    @Test
    void testDelete()
    {
        final ResourceProvider provider = createFolder();

        assertTrue(provider.delete(ALPHA));
        assertFalse(provider.delete(ALPHA));

        assertFalse(provider.has(ALPHA));
        final ResourceException exception = assertThrows(ResourceException.class, () -> provider.open(ALPHA));
        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
        assertEquals(ALPHA, exception.getKey());
        assertEquals(List.of(UPPER_FIRST, ALPHA_TWO, BETA), provider.list(FOLDER));
        assertArrayEquals(bytes(ALPHA_TWO.path()), readAll(provider.open(ALPHA_TWO)));

        write(provider, ALPHA, bytes("again"));
        assertArrayEquals(bytes("again"), readAll(provider.open(ALPHA)));
    }

    /**
     * Deleting the last key of a folder empties its list; a folder, an absent key and a {@code null} key are not
     * deleted.
     */
    @Test
    void testDeleteFolderAndArguments()
    {
        final ResourceProvider provider = createFolder();

        assertTrue(provider.delete(DEEP));
        assertEquals(List.of(), provider.list("saves/old"));
        assertFalse(provider.delete(new ResourceKey(FOLDER)));
        assertFalse(provider.delete(ABSENT));
        assertEquals(4, provider.list(FOLDER).size());
        assertThrows(IllegalArgumentException.class, () -> provider.delete(null));
        assertThrows(IllegalArgumentException.class, () -> provider.openWrite(null));
    }
}
