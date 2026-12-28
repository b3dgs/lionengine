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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;

/**
 * Tests {@link SaveStore#openOrOff(File, Log)}: a store on every machine, off with one warning when its folder cannot
 * be created or written (ADR-0481).
 */
final class SaveStoreFolderTest
{
    /** Key of a save. */
    private static final ResourceKey SLOT = new ResourceKey("saves/slot.json");
    /** Decoder that gives the bytes. */
    private static final SaveDecoder<byte[]> BYTES = (key, data) -> data;

    /** Folder of the test. */
    @TempDir
    private Path folder;
    /** The causes of the warnings logged. */
    private final List<Throwable> causes = new ArrayList<>();
    /** The log. */
    private final Log log = new Log((level, message, error) ->
    {
        assertEquals(LogLevel.WARNING, level);
        causes.add(error);
    });

    /**
     * Creates the test.
     */
    SaveStoreFolderTest()
    {
        super();
    }

    /**
     * Checks that a store is off, with one warning and its cause, and keeps its saves in memory.
     *
     * @param store The store.
     */
    private void checkOff(SaveStore store)
    {
        assertTrue(store.isOff());
        assertEquals(1, causes.size());
        assertNotNull(causes.get(0));
        final ResourceException missing = assertThrows(ResourceException.class, () -> store.read(SLOT, BYTES));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());

        final byte[] data =
        {
            1, 2
        };
        store.write(SLOT, data);

        assertArrayEquals(data, store.read(SLOT, BYTES));
        assertEquals(List.of(SLOT), store.list("saves"));
        assertEquals(1, causes.size());
    }

    /**
     * A folder that can be created and written gives a store over it, with nothing logged and nothing left there.
     */
    @Test
    void testFolder()
    {
        final File root = folder.resolve("a/b").toFile();

        final SaveStore store = SaveStore.openOrOff(root, log);

        assertFalse(store.isOff());
        assertTrue(causes.isEmpty());
        assertEquals(0, root.list().length);
        store.write(SLOT, new byte[1]);
        assertTrue(new File(root, SLOT.path()).isFile());
        assertFalse(new SaveStore(new MemoryProvider()).isOff());
    }

    /**
     * A folder that cannot be created, a file being in its place, gives a store that is off.
     *
     * @throws IOException If the file cannot be created.
     */
    @Test
    void testNotAFolder() throws IOException
    {
        final Path file = Files.createFile(folder.resolve("file"));

        checkOff(SaveStore.openOrOff(file.resolve("saves").toFile(), log));
    }

    /**
     * No folder, as Android gives while its storage is not available, gives a store that is off.
     */
    @Test
    void testNoFolder()
    {
        checkOff(SaveStore.openOrOff((File) null, log));
    }

    /**
     * A store created off keeps its saves in memory, with its read limit, which it checks.
     */
    @Test
    void testCreateOff()
    {
        final SaveStore store = SaveStore.createOff(2);

        assertTrue(store.isOff());
        store.write(SLOT, new byte[2]);
        assertArrayEquals(new byte[2], store.read(SLOT, BYTES));
        assertThrows(IllegalArgumentException.class, () -> SaveStore.createOff(0));
    }

    /**
     * A store opened with a read limit writes and reads back a content longer than the default one, and refuses a
     * longer one than its own, off or not.
     */
    @Test
    void testReadLimit()
    {
        final int limit = SaveStore.DEFAULT_READ_LIMIT + 1;
        final byte[] tooLong = new byte[limit + 1];
        final File root = folder.toFile();

        for (final File place : new File[]
        {
            root, null
        })
        {
            final SaveStore store = SaveStore.openOrOff(place, log, limit);
            store.write(SLOT, new byte[limit]);
            assertEquals(limit, store.read(SLOT, BYTES).length);
            assertThrows(IllegalArgumentException.class, () -> store.write(SLOT, tooLong));
        }
        final SaveStore usual = SaveStore.openOrOff(root, log);
        assertThrows(ResourceException.class, () -> usual.read(SLOT, BYTES));
        assertEquals(1, causes.size());
    }

    /**
     * A read limit out of range is refused before anything is created or logged, with a folder as with a game id.
     */
    @Test
    void testReadLimitArguments()
    {
        final File root = folder.resolve("none").toFile();
        final int above = SaveStore.MAX_READ_LIMIT + 1;

        assertThrows(IllegalArgumentException.class, () -> SaveStore.openOrOff(root, log, 0));
        assertThrows(IllegalArgumentException.class, () -> SaveStore.openOrOff(root, log, above));
        assertThrows(IllegalArgumentException.class, () -> SaveStore.openOrOff((File) null, log, 0));
        assertThrows(IllegalArgumentException.class, () -> SaveStore.openOrOff("read-limit-test", log, 0));
        assertThrows(IllegalArgumentException.class, () -> SaveStore.openOrOff("Not An Id", log, 1));
        assertThrows(IllegalArgumentException.class, () -> SaveStore.openOrOff(root, null, 1));
        assertFalse(root.exists());
        assertTrue(causes.isEmpty());
    }

    /**
     * A folder that accepts no file is found by the check of the provider: here it is no longer there.
     *
     * @throws IOException If the folder cannot be deleted.
     */
    @Test
    void testNotWritable() throws IOException
    {
        final Path root = folder.resolve("gone");
        final FileStorageProvider provider = new FileStorageProvider(root.toFile());
        provider.checkWritable();
        Files.delete(root);

        assertThrows(IOException.class, provider::checkWritable);
    }

    /**
     * A misuse is refused: an invalid game id, or no log.
     */
    @Test
    void testArguments()
    {
        final File root = folder.toFile();

        assertThrows(IllegalArgumentException.class, () -> SaveStore.openOrOff("Not An Id", log));
        assertThrows(IllegalArgumentException.class, () -> SaveStore.openOrOff(root, null));
        assertTrue(causes.isEmpty());
    }
}
