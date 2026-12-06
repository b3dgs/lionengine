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
package com.b3dgs.lionengine.resources.archive;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.ResourceProviderContract;

/**
 * Test {@link ArchiveProvider} against the {@link ResourceProvider} contract of the {@code resources} test JAR, and its
 * own rules: root, refused archives, damaged entries, close, read-only (ADR-0211, REQ-RES-002, REQ-RES-003,
 * REQ-RES-006).
 */
final class ArchiveProviderTest extends ResourceProviderContract
{
    /** Root folder of the bound provider in the archive. */
    private static final String ROOT_FOLDER = "data";
    /** Offset of the general purpose flags in a central directory header. */
    private static final int CEN_FLAGS = 8;
    /** Offset of the first data byte of the first entry: local header of 30 bytes and the name {@code a.bin}. */
    private static final int FIRST_DATA = 35;
    /** Entry name with letters outside ASCII, {@code dir/ete.bin} with acute accents on the two {@code e}. */
    private static final String UTF8_NAME = "dir/" + (char) 0xE9 + "t" + (char) 0xE9 + ".bin";

    /**
     * Writes the bytes of a ZIP archive. A name ending with {@code /} is a directory entry, its content ignored.
     *
     * @param entries The content by entry name, in archive order.
     * @return The archive bytes.
     */
    private static byte[] zip(Map<String, byte[]> entries)
    {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream output = new ZipOutputStream(bytes))
        {
            for (final Map.Entry<String, byte[]> entry : entries.entrySet())
            {
                output.putNextEntry(new ZipEntry(entry.getKey()));
                if (!entry.getKey().endsWith("/"))
                {
                    output.write(entry.getValue());
                }
                output.closeEntry();
            }
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        return bytes.toByteArray();
    }

    /**
     * Returns the position of the first central directory header of an archive.
     *
     * @param data The archive bytes.
     * @return The position of its signature.
     */
    private static int centralDirectory(byte[] data)
    {
        for (int i = data.length - 4; i >= 0; i--)
        {
            if (data[i] == 'P' && data[i + 1] == 'K' && data[i + 2] == 1 && data[i + 3] == 2)
            {
                return i;
            }
        }
        throw new AssertionError("No central directory");
    }

    /**
     * Returns an archive holding one deflated entry {@code a.bin}.
     *
     * @return The archive bytes.
     */
    private static byte[] single()
    {
        final Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("a.bin", "Compressed by deflate, compressed by deflate".getBytes(StandardCharsets.US_ASCII));
        return zip(entries);
    }

    /** Folder of each test. */
    @TempDir
    File folder;
    /** Providers opened by the test, closed after it so that the folder can be deleted on every system. */
    private final List<ArchiveProvider> providers = new ArrayList<>();
    /** Number of archives written by the test. */
    private int archives;

    /**
     * Closes the providers, which hold their archive open.
     */
    @AfterEach
    void closeProviders()
    {
        providers.forEach(ArchiveProvider::close);
    }

    /**
     * Writes an archive file.
     *
     * @param data The archive bytes.
     * @return The file.
     */
    private File write(byte[] data)
    {
        archives++;
        final File file = new File(folder, "archive" + archives + ".zip");
        try (OutputStream output = new FileOutputStream(file))
        {
            output.write(data);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        return file;
    }

    /**
     * Creates a provider, closed after the test.
     *
     * @param data The archive bytes.
     * @param root The root folder in the archive.
     * @return The provider.
     */
    private ArchiveProvider create(byte[] data, String root)
    {
        final ArchiveProvider provider = new ArchiveProvider(write(data), root);
        providers.add(provider);
        return provider;
    }

    /**
     * Binds the contract to an archive holding the content under {@link #ROOT_FOLDER}, with the entries of its
     * directories as most archivers write them, and other entries outside the root under the same names.
     *
     * @param content The content by key.
     * @return The provider.
     */
    @Override
    protected ResourceProvider createProvider(Map<ResourceKey, byte[]> content)
    {
        final Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put(ROOT_FOLDER + "/", null);
        entries.put(ROOT_FOLDER + "/dir/", null);
        entries.put(ROOT_FOLDER + "/dir/sub/", null);
        for (final Map.Entry<ResourceKey, byte[]> entry : content.entrySet())
        {
            entries.put(ROOT_FOLDER + "/" + entry.getKey().path(), entry.getValue());
            entries.put(entry.getKey().path(), new byte[]
            {
                (byte) 0xFF
            });
        }
        entries.put(ABSENT.path(), new byte[1]);
        return create(zip(entries), ROOT_FOLDER);
    }

    /**
     * The empty root is the root of the archive; a root may have several segments; a root no entry starts with gives
     * no resource; a malformed root is refused.
     */
    @Test
    void testRoot()
    {
        final Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("top.bin", new byte[]
        {
            1
        });
        entries.put("a/b/deep.bin", new byte[]
        {
            2
        });
        final byte[] data = zip(entries);

        final ArchiveProvider top = create(data, "");
        assertArrayEquals(new byte[]
        {
            1
        }, readAll(top.open(new ResourceKey("top.bin"))));
        assertTrue(top.has(new ResourceKey("a/b/deep.bin")));
        assertFalse(top.has(new ResourceKey("a/b")));
        final ArchiveProvider deep = create(data, "a/b");
        assertArrayEquals(new byte[]
        {
            2
        }, readAll(deep.open(new ResourceKey("deep.bin"))));
        assertFalse(deep.has(new ResourceKey("top.bin")));
        assertFalse(create(data, "absent").has(new ResourceKey("top.bin")));

        final File file = write(data);
        for (final String root : List.of("/a", "a/", "a//b", ".", "a/../b", "a\\b"))
        {
            assertThrows(IllegalArgumentException.class, () -> new ArchiveProvider(file, root), root);
        }
        assertThrows(IllegalArgumentException.class, () -> new ArchiveProvider(file, null));
    }

    /**
     * A name that is also a directory entry is a folder, even beside a file entry of that name; a file whose name is
     * only implied as a folder by other entries stays a resource. Regression of the {@code android} job: the
     * {@code ZipFile} of Android 8 names the directory entry it finds without its trailing {@code /}.
     */
    @Test
    void testFileAndFolderOfOneName()
    {
        final Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("both", new byte[]
        {
            5
        });
        entries.put("both/", null);
        entries.put("file", new byte[]
        {
            6
        });
        entries.put("file/inner.bin", new byte[1]);
        final ArchiveProvider provider = create(zip(entries), "");
        final ResourceKey both = new ResourceKey("both");

        assertFalse(provider.has(both));
        assertEquals(ResourceException.Reason.MISSING,
                     assertThrows(ResourceException.class, () -> provider.open(both)).getReason());
        assertArrayEquals(new byte[]
        {
            6
        }, readAll(provider.open(new ResourceKey("file"))));
    }

    /**
     * Entry names are read as UTF-8, and names that no key can write are never reached.
     */
    @Test
    void testNames()
    {
        final Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put(UTF8_NAME, new byte[]
        {
            3
        });
        entries.put("../escape.bin", new byte[1]);
        entries.put("/absolute.bin", new byte[1]);
        entries.put("dir\\back.bin", new byte[1]);
        final ArchiveProvider provider = create(zip(entries), "");

        assertArrayEquals(new byte[]
        {
            3
        }, readAll(provider.open(new ResourceKey(UTF8_NAME))));
        assertFalse(provider.has(new ResourceKey("escape.bin")));
        assertFalse(provider.has(new ResourceKey("absolute.bin")));
        assertFalse(provider.has(new ResourceKey("back.bin")));
    }

    /**
     * The archive must be an existing file that {@link java.util.zip.ZipFile} reads.
     */
    @Test
    void testArchiveRefused()
    {
        final File absent = new File(folder, "absent.zip");
        assertThrows(IllegalArgumentException.class, () -> new ArchiveProvider(null, ""));
        assertThrows(IllegalArgumentException.class, () -> new ArchiveProvider(absent, ""));
        assertThrows(IllegalArgumentException.class, () -> new ArchiveProvider(folder, ""));

        final byte[] encrypted = single();
        encrypted[centralDirectory(encrypted) + CEN_FLAGS] |= 1;
        for (final byte[] data : List.of(new byte[0], "Not an archive".getBytes(StandardCharsets.US_ASCII), encrypted))
        {
            final File file = write(data);
            final UncheckedIOException exception = assertThrows(UncheckedIOException.class,
                                                                () -> new ArchiveProvider(file, ""));
            assertInstanceOf(ZipException.class, exception.getCause());
        }
    }

    /**
     * An entry whose data is damaged opens, and fails when it is read.
     *
     * @throws IOException If the stream fails to close.
     */
    @Test
    void testDamagedEntry() throws IOException
    {
        final byte[] data = single();
        data[FIRST_DATA] ^= (byte) 0xFF;
        data[FIRST_DATA + 1] ^= (byte) 0xFF;
        final ArchiveProvider provider = create(data, "");
        final ResourceKey key = new ResourceKey("a.bin");

        assertTrue(provider.has(key));
        try (InputStream stream = provider.open(key))
        {
            assertThrows(IOException.class, stream::readAllBytes);
        }
    }

    /**
     * The close closes the streams still open, refuses every later read, and has no effect a second time.
     *
     * @throws IOException If a stream fails to close.
     */
    @Test
    void testClose() throws IOException
    {
        final ArchiveProvider provider = create(single(), "");
        final ResourceKey key = new ResourceKey("a.bin");

        try (InputStream stream = provider.open(key))
        {
            provider.close();

            assertThrows(IOException.class, stream::read);
        }
        assertThrows(IllegalStateException.class, () -> provider.has(key));
        assertThrows(IllegalStateException.class, () -> provider.open(key));
        assertThrows(IllegalStateException.class, () -> provider.openWrite(key));
        assertDoesNotThrow(provider::close);
    }

    /**
     * The provider is read-only and rejects {@code null} keys.
     */
    @Test
    void testReadOnlyAndArguments()
    {
        final ResourceProvider provider = createProvider(content());

        assertFalse(provider.isWritable());
        assertThrows(IllegalStateException.class, () -> provider.openWrite(ROOT));
        assertThrows(IllegalArgumentException.class, () -> provider.has(null));
        assertThrows(IllegalArgumentException.class, () -> provider.open(null));
        final ResourceException exception = assertThrows(ResourceException.class, () -> provider.open(ABSENT));
        assertEquals(ResourceException.Reason.MISSING, exception.getReason());
    }
}
