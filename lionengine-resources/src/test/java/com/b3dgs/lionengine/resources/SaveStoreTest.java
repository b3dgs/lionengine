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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Test {@link SaveStore}: whole writes with a backup, reads falling back to the backup for each corrupt-file case,
 * listing and deleting (REQ-SAVE-005).
 */
final class SaveStoreTest
{
    /** Key of a save. */
    private static final ResourceKey SLOT = new ResourceKey("saves/slot.json");
    /** Backup key of {@link #SLOT}. */
    private static final ResourceKey BACKUP = new ResourceKey("saves/slot.json.bak");
    /** End of a complete save of the test format. */
    private static final String END = "\n";
    /** Start of the error message of a truncated save. */
    private static final String TRUNCATED = "Truncated: ";
    /** Decoder of the test format: a text that ends with {@link #END}, returned without it. */
    private static final SaveDecoder<String> TEXT = (key, data) ->
    {
        final String text = new String(data, StandardCharsets.UTF_8);
        if (!text.endsWith(END))
        {
            throw new IllegalArgumentException(TRUNCATED + key.path());
        }
        return text.substring(0, text.length() - END.length());
    };

    /**
     * Encodes a text.
     *
     * @param text The text.
     * @return The UTF-8 bytes.
     */
    private static byte[] bytes(String text)
    {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Encodes a complete save of the test format.
     *
     * @param value The value.
     * @return The UTF-8 bytes of the value followed by {@link #END}.
     */
    private static byte[] save(String value)
    {
        return bytes(value + END);
    }

    /**
     * Reads a copy of the provider as text.
     *
     * @param provider The provider.
     * @param key The key.
     * @return The text.
     */
    private static String stored(ResourceProvider provider, ResourceKey key)
    {
        return new String(ResourceProviderContract.readAll(provider.open(key)), StandardCharsets.UTF_8);
    }

    /**
     * A first write makes no backup; the save reads back from the key.
     */
    @Test
    void testWriteThenRead()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        final SaveStore store = new SaveStore(provider);

        store.write(SLOT, save("level 1"));

        assertEquals("level 1", store.read(SLOT, TEXT));
        assertFalse(store.isLastReadFromBackup());
        assertFalse(provider.has(BACKUP));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * The next write copies the current content of the key to its backup, then replaces the key.
     */
    @Test
    void testBackupAtNextWrite()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        final SaveStore store = new SaveStore(provider);
        store.write(SLOT, save("level 1"));

        store.write(SLOT, save("level 2"));

        assertEquals("level 2\n", stored(provider, SLOT));
        assertEquals("level 1\n", stored(provider, BACKUP));
        store.write(SLOT, save("level 3"));
        assertEquals("level 2\n", stored(provider, BACKUP));
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A truncated key is read from its backup and reported; the key stays as it is until the next write, and a later
     * read of a sound key is reported as such.
     */
    @Test
    void testTruncatedKeyReadFromBackup()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        provider.put(SLOT, bytes("level 2 trunc"));
        provider.put(BACKUP, save("level 1"));
        final SaveStore store = new SaveStore(provider);

        assertEquals("level 1", store.read(SLOT, TEXT));
        assertTrue(store.isLastReadFromBackup());
        assertEquals("level 2 trunc", stored(provider, SLOT));

        store.write(SLOT, save("level 3"));
        assertEquals("level 3", store.read(SLOT, TEXT));
        assertFalse(store.isLastReadFromBackup());
    }

    /**
     * After a read refused the key, the next write never copies the refused content over the good backup: when the
     * write of the key then fails, the backup still decodes (FOUND-1 of the review, ADR-0457). The write that passes
     * leaves the backup, and the one after it backs up as usual.
     */
    @Test
    void testRefusedKeyKeepsBackup()
    {
        final FakeResourceProvider failing = new FakeResourceProvider(true);
        failing.put(SLOT, bytes("level 2 trunc"));
        failing.put(BACKUP, save("level 1"));
        final SaveStore stopped = new SaveStore(failing);
        assertEquals("level 1", stopped.read(SLOT, TEXT));
        failing.failWriteOn(SLOT);
        final byte[] three = save("level 3");

        assertThrows(ResourceException.class, () -> stopped.write(SLOT, three));
        assertThrows(ResourceException.class, () -> stopped.write(SLOT, three));

        assertEquals("level 1\n", stored(failing, BACKUP));
        assertEquals("level 1", stopped.read(SLOT, TEXT));

        final FakeResourceProvider provider = new FakeResourceProvider(true);
        provider.put(SLOT, bytes("level 2 trunc"));
        provider.put(BACKUP, save("level 1"));
        final SaveStore store = new SaveStore(provider);
        assertEquals("level 1", store.read(SLOT, TEXT));
        store.write(SLOT, three);
        assertEquals("level 3\n", stored(provider, SLOT));
        assertEquals("level 1\n", stored(provider, BACKUP));
        store.write(SLOT, save("level 4"));
        assertEquals("level 3\n", stored(provider, BACKUP));
    }

    /**
     * The refusal of a key is forgotten once a read accepts the key again, and once the key is deleted: the next write
     * then backs up its content.
     */
    @Test
    void testRefusalForgotten()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        provider.put(SLOT, bytes("level 1 trunc"));
        final SaveStore store = new SaveStore(provider);
        assertThrows(IllegalArgumentException.class, () -> store.read(SLOT, TEXT));
        provider.put(SLOT, save("level 1"));
        assertEquals("level 1", store.read(SLOT, TEXT));
        store.write(SLOT, save("level 2"));
        assertEquals("level 1\n", stored(provider, BACKUP));

        provider.put(SLOT, bytes("level 2 trunc"));
        assertEquals("level 1", store.read(SLOT, TEXT));
        assertTrue(store.delete(SLOT));
        provider.put(SLOT, save("level 3"));
        store.write(SLOT, save("level 4"));
        assertEquals("level 3\n", stored(provider, BACKUP));
    }

    /**
     * A key longer than the read limit is written again once a read refused it, without deleting its backup.
     */
    @Test
    void testTooLongKeyWritableAfterRead()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        final SaveStore store = new SaveStore(provider, 8);
        provider.put(SLOT, save("too long for the limit"));
        provider.put(BACKUP, save("1234567"));
        assertEquals("1234567", store.read(SLOT, TEXT));

        store.write(SLOT, save("new"));

        assertEquals("new", store.read(SLOT, TEXT));
        assertEquals("1234567\n", stored(provider, BACKUP));
    }

    /**
     * Both copies corrupt: the decoder's exception of the key is thrown, the backup's one added as suppressed.
     */
    @Test
    void testBothCorrupt()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        provider.put(SLOT, bytes("level 2"));
        provider.put(BACKUP, bytes("level 1"));
        final SaveStore store = new SaveStore(provider);

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> store.read(SLOT, TEXT));

        assertEquals(TRUNCATED + SLOT.path(), exception.getMessage());
        assertEquals(1, exception.getSuppressed().length);
        assertEquals(TRUNCATED + BACKUP.path(), exception.getSuppressed()[0].getMessage());
        assertFalse(store.isLastReadFromBackup());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A missing key is read from its backup; with neither copy, the save is missing, named by its key.
     */
    @Test
    void testMissing()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        final SaveStore store = new SaveStore(provider);

        final ResourceException missing = assertThrows(ResourceException.class, () -> store.read(SLOT, TEXT));
        assertEquals(ResourceException.Reason.MISSING, missing.getReason());
        assertEquals(SLOT, missing.getKey());

        provider.put(BACKUP, save("level 1"));
        assertEquals("level 1", store.read(SLOT, TEXT));
        assertTrue(store.isLastReadFromBackup());
    }

    /**
     * Only the backup exists and fails: its own failure is thrown.
     */
    @Test
    void testOnlyBackupFails()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        provider.put(BACKUP, bytes("level 1"));
        final SaveStore store = new SaveStore(provider);

        final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                () -> store.read(SLOT, TEXT));

        assertEquals(TRUNCATED + BACKUP.path(), exception.getMessage());
        assertEquals(0, exception.getSuppressed().length);
    }

    /**
     * An unreadable key is read from its backup; alone, or with a corrupt backup, it is inaccessible.
     */
    @Test
    void testUnreadableKey()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        provider.failOn(SLOT);
        final SaveStore store = new SaveStore(provider);

        final ResourceException alone = assertThrows(ResourceException.class, () -> store.read(SLOT, TEXT));
        assertEquals(ResourceException.Reason.INACCESSIBLE, alone.getReason());
        assertEquals(SLOT, alone.getKey());

        provider.put(BACKUP, bytes("level 1"));
        final ResourceException corrupt = assertThrows(ResourceException.class, () -> store.read(SLOT, TEXT));
        assertEquals(SLOT, corrupt.getKey());
        assertEquals(IllegalArgumentException.class, corrupt.getSuppressed()[0].getClass());

        provider.put(BACKUP, save("level 1"));
        assertEquals("level 1", store.read(SLOT, TEXT));
        assertTrue(store.isLastReadFromBackup());
    }

    /**
     * A copy over the read limit is unreadable: the backup is read instead, or the key is inaccessible; a copy of
     * exactly the limit is read.
     */
    @Test
    void testReadLimit()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        final SaveStore store = new SaveStore(provider, 8);
        provider.put(SLOT, save("12345678"));

        final ResourceException exception = assertThrows(ResourceException.class, () -> store.read(SLOT, TEXT));
        assertEquals(ResourceException.Reason.INACCESSIBLE, exception.getReason());
        assertEquals(SLOT, exception.getKey());

        provider.put(BACKUP, save("1234567"));
        assertEquals("1234567", store.read(SLOT, TEXT));
        assertTrue(store.isLastReadFromBackup());
        assertEquals(0, provider.getUnclosed());
    }

    /**
     * A write longer than the read limit is refused, and a current content longer than the limit cannot be backed up:
     * nothing is written in both cases.
     */
    @Test
    void testWriteLimit()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        final SaveStore store = new SaveStore(provider, 8);

        final byte[] tooLong = save("12345678");
        assertThrows(IllegalArgumentException.class, () -> store.write(SLOT, tooLong));
        assertFalse(provider.has(SLOT));

        store.write(SLOT, save("1234567"));
        assertEquals("1234567", store.read(SLOT, TEXT));

        provider.put(SLOT, save("too long for the limit"));
        final byte[] next = save("new");
        final ResourceException exception = assertThrows(ResourceException.class, () -> store.write(SLOT, next));
        assertEquals(ResourceException.Reason.INACCESSIBLE, exception.getReason());
        assertEquals(SLOT, exception.getKey());
        assertEquals("too long for the limit\n", stored(provider, SLOT));
        assertFalse(provider.has(BACKUP));
    }

    /**
     * A write whose backup or key cannot be written, or whose current content cannot be read, fails with the key that
     * failed; the key keeps its content.
     */
    @Test
    void testWriteFailures()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        final SaveStore store = new SaveStore(provider);
        store.write(SLOT, save("level 1"));

        final byte[] two = save("two");
        provider.failWriteOn(BACKUP);
        final ResourceException backup = assertThrows(ResourceException.class, () -> store.write(SLOT, two));
        assertEquals(BACKUP, backup.getKey());
        assertEquals("level 1\n", stored(provider, SLOT));

        final FakeResourceProvider other = new FakeResourceProvider(true);
        final SaveStore second = new SaveStore(other);
        second.write(SLOT, save("level 1"));
        other.failWriteOn(SLOT);
        final ResourceException key = assertThrows(ResourceException.class, () -> second.write(SLOT, two));
        assertEquals(SLOT, key.getKey());
        assertEquals("level 1", second.read(SLOT, TEXT));
        assertEquals("level 1\n", stored(other, BACKUP));

        final FakeResourceProvider unreadable = new FakeResourceProvider(true);
        unreadable.failOn(SLOT);
        final SaveStore third = new SaveStore(unreadable);
        final ResourceException read = assertThrows(ResourceException.class, () -> third.write(SLOT, two));
        assertEquals(ResourceException.Reason.INACCESSIBLE, read.getReason());
        assertFalse(unreadable.has(BACKUP));
    }

    /**
     * Deleting removes the key and its backup; {@code true} when one of them existed.
     */
    @Test
    void testDelete()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        final SaveStore store = new SaveStore(provider);
        store.write(SLOT, save("level 1"));
        store.write(SLOT, save("level 2"));

        assertTrue(store.delete(SLOT));
        assertFalse(provider.has(SLOT));
        assertFalse(provider.has(BACKUP));
        assertFalse(store.delete(SLOT));

        provider.put(BACKUP, save("level 1"));
        assertTrue(store.delete(SLOT));
        assertFalse(provider.has(BACKUP));
        store.write(SLOT, save("level 3"));
        assertTrue(store.delete(SLOT));
    }

    /**
     * Listing hides the backups and shows a save whose key is missing but whose backup is there, sorted by path; a
     * backup that cannot name a save is hidden; the sub-folders are not listed.
     */
    @Test
    void testList()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        for (final String path : List.of("saves/c.json",
                                         "saves/a.json.bak",
                                         "saves/a.json",
                                         "saves/b.json.bak",
                                         "saves/a-1.json.bak",
                                         "saves/.bak",
                                         "saves/..bak",
                                         "saves/...bak",
                                         "saves/x.bak.bak",
                                         "saves/old/d.json"))
        {
            provider.put(new ResourceKey(path), save(path));
        }
        final SaveStore store = new SaveStore(provider);

        assertEquals(List.of(new ResourceKey("saves/a-1.json"),
                             new ResourceKey("saves/a.json"),
                             new ResourceKey("saves/b.json"),
                             new ResourceKey("saves/c.json")),
                     store.list("saves"));
        assertEquals("saves/b.json.bak", store.read(new ResourceKey("saves/b.json"), TEXT));
        assertEquals(List.of(), store.list(""));
        assertEquals(List.of(), store.list("absent"));
    }

    /**
     * The provider must be writable and the read limit in range; {@code null} arguments and backup keys are refused.
     */
    @Test
    void testArguments()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        final FakeResourceProvider readOnly = new FakeResourceProvider(false);
        final SaveStore store = new SaveStore(provider, SaveStore.MAX_READ_LIMIT);
        final byte[] data = save("level 1");

        assertThrows(IllegalArgumentException.class, () -> new SaveStore(null));
        assertThrows(IllegalArgumentException.class, () -> new SaveStore(readOnly));
        assertThrows(IllegalArgumentException.class, () -> new SaveStore(provider, 0));
        assertThrows(IllegalArgumentException.class, () -> new SaveStore(provider, SaveStore.MAX_READ_LIMIT + 1));
        assertThrows(IllegalArgumentException.class, () -> store.write(null, data));
        assertThrows(IllegalArgumentException.class, () -> store.write(BACKUP, data));
        assertThrows(IllegalArgumentException.class, () -> store.write(SLOT, null));
        assertThrows(IllegalArgumentException.class, () -> store.read(null, TEXT));
        assertThrows(IllegalArgumentException.class, () -> store.read(BACKUP, TEXT));
        assertThrows(IllegalArgumentException.class, () -> store.read(SLOT, null));
        assertThrows(IllegalArgumentException.class, () -> store.delete(null));
        assertThrows(IllegalArgumentException.class, () -> store.delete(BACKUP));
        assertThrows(IllegalArgumentException.class, () -> store.list(null));
        assertThrows(IllegalArgumentException.class, () -> store.list("/saves"));
        assertEquals(List.of(), provider.list(""));
        assertEquals(1, SaveStore.DEFAULT_READ_LIMIT / (1024 * 1024));
    }

    /**
     * A decoder that throws the same exception for both copies gets it back once, without suppressing itself.
     */
    @Test
    void testSameFailure()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(true);
        provider.put(SLOT, new byte[1]);
        provider.put(BACKUP, new byte[1]);
        final SaveStore store = new SaveStore(provider, 1);
        final IllegalStateException failure = new IllegalStateException("Always");
        final SaveDecoder<String> failing = (key, data) ->
        {
            throw failure;
        };

        assertSame(failure, assertThrows(IllegalStateException.class, () -> store.read(SLOT, failing)));
        assertEquals(0, failure.getSuppressed().length);
        assertArrayEquals(new byte[1], ResourceProviderContract.readAll(provider.open(SLOT)));
    }
}
