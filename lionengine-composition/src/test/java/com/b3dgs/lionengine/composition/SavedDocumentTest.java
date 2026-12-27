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
package com.b3dgs.lionengine.composition;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.PlatformEvent;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.render.ScalingPolicy;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.SaveCodec;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.GameLoop;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.HeadlessPlatform;

/**
 * Tests {@link SavedDocument}: the file read once or its defaults, written only when its bytes changed, saved when the
 * application goes to the background, and its failures logged without stopping the game (ADR-0481, REQ-SAVE-005,
 * REQ-SAVE-006).
 */
final class SavedDocumentTest
{
    /** Logical frame size of the test. */
    private static final int SIZE = 64;
    /** Key of the file. */
    private static final ResourceKey KEY = new ResourceKey("options.txt");
    /** Key of its backup. */
    private static final ResourceKey BACKUP = new ResourceKey(KEY.path() + SaveStore.BACKUP_SUFFIX);
    /** Key of the refused content. */
    private static final ResourceKey REFUSED_KEY = new ResourceKey("options-refused.txt");
    /** Value of a first start. */
    private static final String DEFAULTS = "none";

    /** The provider of the saves. */
    private final CountingProvider provider = new CountingProvider();
    /** The store of the saves. */
    private final SaveStore store = new SaveStore(provider);
    /** The warnings logged. */
    private final List<String> warnings = new ArrayList<>();
    /** The messages that are no warning, without exception. */
    private final List<String> infos = new ArrayList<>();
    /** The log. */
    private final Log log = new Log((level, message, error) ->
    {
        if (level == LogLevel.WARNING)
        {
            warnings.add(message.toString());
        }
        else
        {
            assertEquals(LogLevel.INFO, level);
            assertNull(error);
            infos.add(message.toString());
        }
    });
    /** Game loop of the platform. */
    private final GameLoop loop = new GameLoop(LoopConfig.DEFAULT, new Log(), step ->
    {
        // Nothing updates.
    }, (alpha, delta) ->
    {
        // Nothing renders.
    });
    /** Platform of the game, started. */
    private final HeadlessPlatform platform = new HeadlessPlatform(SIZE,
                                                                   SIZE,
                                                                   new DisplayRequest(ScreenMode.WINDOWED,
                                                                                      null,
                                                                                      null,
                                                                                      ScalingPolicy.FIT,
                                                                                      Collections.emptyList()),
                                                                   new Log().getSink());

    /**
     * Creates the test.
     */
    SavedDocumentTest()
    {
        log.setLevel(LogLevel.INFO);
        platform.start(loop, loop.getInbox());
    }

    /**
     * Opens the document of the tests.
     *
     * @param from The store.
     * @return The document.
     */
    private SavedDocument<String> open(SaveStore from)
    {
        return new SavedDocument<>(from, KEY, new TextCodec(), DEFAULTS, log);
    }

    /**
     * Opens the document of the tests, its refused content kept aside.
     *
     * @return The document.
     */
    private SavedDocument<String> openKept()
    {
        return new SavedDocument<>(store, KEY, new TextCodec(), DEFAULTS, log, REFUSED_KEY);
    }

    /**
     * Opens the document of the tests, its latest refused content kept aside.
     *
     * @return The document.
     */
    private SavedDocument<String> openLatest()
    {
        return new SavedDocument<>(store,
                                   KEY,
                                   new TextCodec(),
                                   DEFAULTS,
                                   log,
                                   REFUSED_KEY,
                                   SavedDocument.Keep.LATEST);
    }

    /**
     * Writes a content as it is, in place of the file and of its backup.
     *
     * @param content The content.
     */
    private void damage(String content)
    {
        store.delete(KEY);
        store.write(KEY, content.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Reads a file as it is.
     *
     * @param key The key.
     * @return Its content.
     */
    private String readRaw(ResourceKey key)
    {
        return store.read(key, (copy, data) -> new String(data, StandardCharsets.UTF_8));
    }

    /**
     * Posts a lifecycle event and runs the frame that delivers it.
     *
     * @param kind The background or the foreground.
     */
    private void deliver(PlatformEvent.Kind kind)
    {
        platform.post(kind);
        platform.iterate();
    }

    /**
     * Without a file, as at the first start of a game, the defaults are given without warning, and they are not written
     * as long as nothing changes.
     */
    @Test
    void testMissing()
    {
        final SavedDocument<String> document = open(store);

        assertEquals(DEFAULTS, document.get());
        assertEquals(List.of(), warnings);
        assertEquals(List.of(SavedDocument.NO_FILE + KEY.path()), infos);
        assertEquals(SavedDocument.Load.MISSING, document.getLoad());
        assertFalse(document.isRefusedKept());
        assertTrue(document.save());
        assertEquals(0, provider.writes);
    }

    /**
     * A value set is written by the next save, once, and read by the next start.
     */
    @Test
    void testSetThenRead()
    {
        final SavedDocument<String> document = open(store);
        document.set("loud");
        assertEquals("loud", document.get());
        assertEquals(0, provider.writes);

        assertTrue(document.save());
        assertTrue(document.save());
        document.set("loud");
        assertTrue(document.save());

        assertEquals(1, provider.writes);
        assertEquals("loud", open(store).get());
        assertEquals(List.of(), warnings);
        assertEquals(1, infos.size());
    }

    /**
     * A refused file is read from its backup, which is logged; with both copies refused, or decoded to nothing, the
     * defaults are given.
     */
    @Test
    void testRefused()
    {
        store.write(KEY, new TextCodec().encode("old"));
        store.write(KEY, "damaged".getBytes(StandardCharsets.UTF_8));

        final SavedDocument<String> document = open(store);
        assertEquals("old", document.get());
        assertEquals(SavedDocument.Load.READ, document.getLoad());
        assertEquals(List.of(SavedDocument.FROM_BACKUP + KEY.path()), warnings);

        final SaveStore broken = new SaveStore(new MemoryProvider());
        broken.write(KEY, new byte[0]);
        final SavedDocument<String> defaults = open(broken);
        assertEquals(DEFAULTS, defaults.get());
        assertEquals(SavedDocument.Load.REFUSED, defaults.getLoad());
        assertFalse(defaults.isRefusedKept());
        assertEquals(SavedDocument.NOT_READ + KEY.path(), warnings.get(1));
    }

    /**
     * A file whose codec misses another file is not a missing file: it is a warning.
     */
    @Test
    void testRefusedForMissing()
    {
        store.write(KEY, new TextCodec().encode("a"));
        final SaveCodec<String> codec = new SaveCodec<>()
        {
            @Override
            public String decode(ResourceKey key, byte[] data)
            {
                throw new ResourceException(BACKUP, ResourceException.Reason.MISSING, null);
            }

            @Override
            public byte[] encode(String value)
            {
                return new byte[0];
            }
        };

        final SavedDocument<String> document = new SavedDocument<>(store, KEY, codec, DEFAULTS, log);
        assertEquals(DEFAULTS, document.get());
        assertEquals(SavedDocument.Load.REFUSED, document.getLoad());

        assertEquals(List.of(SavedDocument.NOT_READ + KEY.path()), warnings);
        assertEquals(List.of(), infos);
    }

    /**
     * A refused content is kept aside at the read, before any save, and only once; the file stays until it is replaced.
     */
    @Test
    void testKeepRefused()
    {
        damage("newer");
        final SavedDocument<String> document = openKept();
        assertEquals("newer", readRaw(REFUSED_KEY));
        assertEquals(SavedDocument.Load.REFUSED, document.getLoad());
        assertTrue(document.isRefusedKept());
        assertEquals(DEFAULTS, document.get());
        assertTrue(document.save());
        assertEquals("newer", readRaw(KEY));

        document.set("a");
        assertTrue(document.save());
        assertEquals("newer", readRaw(REFUSED_KEY));
        assertEquals("a", open(store).get());

        store.delete(REFUSED_KEY);
        document.set("b");
        assertTrue(document.save());
        assertFalse(provider.has(REFUSED_KEY));
        assertEquals(1, warnings.size());
    }

    /**
     * The first content kept stays: the same one refused again changes nothing, another one is told and not kept.
     */
    @Test
    void testKeepFirstRefused()
    {
        store.write(REFUSED_KEY, "newer".getBytes(StandardCharsets.UTF_8));
        damage("newer");
        SavedDocument<String> document = openKept();
        assertTrue(document.isRefusedKept());
        document.set("a");
        assertTrue(document.save());
        assertEquals(List.of(SavedDocument.NOT_READ + KEY.path()), warnings);

        damage("other");
        document = openKept();
        assertFalse(document.isRefusedKept());
        document.set("b");
        assertTrue(document.save());

        assertEquals("newer", readRaw(REFUSED_KEY));
        assertEquals("b", open(store).get());
        assertEquals(SavedDocument.NOT_KEPT + REFUSED_KEY.path(), warnings.get(2));
        assertEquals(3, warnings.size());
    }

    /**
     * The latest content kept replaces an earlier one, without a warning of its own, and stays when it is refused
     * again.
     */
    @Test
    void testKeepLatestRefused()
    {
        damage("newer");
        assertTrue(openLatest().isRefusedKept());
        damage("other");

        assertTrue(openLatest().isRefusedKept());
        assertEquals("other", readRaw(REFUSED_KEY));
        assertTrue(openLatest().isRefusedKept());
        assertEquals("other", readRaw(REFUSED_KEY));
        assertEquals(Collections.nCopies(3, SavedDocument.NOT_READ + KEY.path()), warnings);
    }

    /**
     * A file that cannot be read, for its storage or its length, is not a refused one: it has no content to keep, and
     * nothing says that it is safe, even when its backup is refused and kept.
     */
    @Test
    void testUnreadable()
    {
        damage("newer");
        store.write(KEY, new TextCodec().encode("whole"));
        provider.unreadable = true;
        final SavedDocument<String> document = openKept();

        assertEquals(DEFAULTS, document.get());
        assertEquals(SavedDocument.Load.UNREADABLE, document.getLoad());
        assertFalse(document.isRefusedKept());
        assertEquals("newer", readRaw(REFUSED_KEY));
        assertEquals(List.of(SavedDocument.NOT_READ + KEY.path()), warnings);

        provider.unreadable = false;
        assertEquals(SavedDocument.Load.READ, openKept().getLoad());
        store.delete(KEY);
        store.write(KEY, new TextCodec().encode("longer than the limit"));
        assertEquals(SavedDocument.Load.UNREADABLE, open(new SaveStore(provider, 8)).getLoad());
    }

    /**
     * When only the backup is there and it is refused, the content is refused, not missing.
     */
    @Test
    void testRefusedBackupAlone()
    {
        damage("newer");
        store.write(KEY, new TextCodec().encode("a"));
        provider.delete(KEY);

        final SavedDocument<String> document = openKept();

        assertEquals(SavedDocument.Load.REFUSED, document.getLoad());
        assertTrue(document.isRefusedKept());
        assertEquals("newer", readRaw(REFUSED_KEY));
    }

    /**
     * A file read from its backup is replaced too, so its refused content is kept; without a refused one, missing or
     * read, nothing is.
     */
    @Test
    void testKeepWithBackup()
    {
        final SavedDocument<String> document = openKept();
        document.set("a");
        assertTrue(document.save());
        assertFalse(provider.has(REFUSED_KEY));
        store.write(KEY, "newer".getBytes(StandardCharsets.UTF_8));

        final SavedDocument<String> next = openKept();
        assertEquals("a", next.get());
        assertEquals(SavedDocument.Load.READ, next.getLoad());
        assertTrue(next.isRefusedKept());
        next.set("b");
        assertTrue(next.save());

        assertEquals("newer", readRaw(REFUSED_KEY));
        assertEquals("b", openKept().get());
    }

    /**
     * A refused content that cannot be kept at the read is told and does not stop the game; while it cannot, the file
     * is not replaced, and the next save tries again.
     */
    @Test
    void testKeepFailing()
    {
        damage("newer");
        provider.failing = true;
        final SavedDocument<String> document = openKept();
        assertEquals(DEFAULTS, document.get());
        assertEquals(SavedDocument.Load.REFUSED, document.getLoad());
        assertFalse(document.isRefusedKept());
        assertEquals(SavedDocument.NOT_COPIED + REFUSED_KEY.path(), warnings.get(1));
        document.set("a");
        assertFalse(document.save());
        assertFalse(document.isRefusedKept());
        assertEquals("newer", readRaw(KEY));

        provider.failing = false;
        assertTrue(document.save());
        assertTrue(document.isRefusedKept());
        assertEquals(SavedDocument.Load.REFUSED, document.getLoad());
        assertEquals("newer", readRaw(REFUSED_KEY));
        assertEquals("a", open(store).get());
    }

    /**
     * An attached document is saved when the application goes to the background, when it changed; not when it comes
     * back, nor once detached.
     */
    @Test
    void testBackground()
    {
        final SavedDocument<String> document = open(store);
        document.detach();
        document.attach(platform);
        assertThrows(IllegalStateException.class, () -> document.attach(platform));

        deliver(PlatformEvent.Kind.BACKGROUND);
        assertEquals(0, provider.writes);
        document.set("a");
        deliver(PlatformEvent.Kind.FOREGROUND);
        assertEquals(0, provider.writes);
        deliver(PlatformEvent.Kind.BACKGROUND);
        assertEquals(1, provider.writes);

        document.detach();
        document.set("b");
        deliver(PlatformEvent.Kind.FOREGROUND);
        deliver(PlatformEvent.Kind.BACKGROUND);
        assertEquals(1, provider.writes);
        document.attach(platform);
        deliver(PlatformEvent.Kind.BACKGROUND);
        assertEquals(2, provider.writes);
    }

    /**
     * A write that fails is told by the save, logged once until a save succeeds, and tried again.
     */
    @Test
    void testFailingWrite()
    {
        final SavedDocument<String> document = open(store);
        provider.failing = true;
        document.set("a");

        assertFalse(document.save());
        assertFalse(document.save());
        assertEquals(List.of(SavedDocument.NOT_SAVED + KEY.path()), warnings);

        provider.failing = false;
        assertTrue(document.save());
        assertEquals("a", open(store).get());
        provider.failing = true;
        document.set("b");
        assertFalse(document.save());
        assertEquals(2, warnings.size());
        document.set("a");
        assertTrue(document.save());
    }

    /**
     * Whatever stops a write, the storage, a content longer than the read limit or the encoder of the game, the save
     * tells it and does not stop the game.
     */
    @Test
    void testFailingSave()
    {
        final SavedDocument<String> document = open(new SaveStore(provider, 8));
        document.set("longer than the limit");
        assertFalse(document.save());

        document.set("a");
        for (final RuntimeException failure : List.of(new UncheckedIOException(new IOException()),
                                                      new IllegalStateException(),
                                                      new IllegalArgumentException()))
        {
            provider.failure = failure;
            assertFalse(document.save());
        }
        provider.failure = null;
        assertTrue(document.save());

        document.set(TextCodec.REFUSED);
        assertFalse(document.save());
        document.onForegroundChanged(false);
        assertEquals(2, warnings.size());
        assertEquals("a", open(store).get());
    }

    /**
     * Without a folder to save in, the game gets its defaults with the one warning of the store, and what it saves is
     * kept until it ends.
     *
     * @param folder The folder of the test.
     * @throws IOException If the file in place of the folder cannot be created.
     */
    @Test
    void testOff(@TempDir Path folder) throws IOException
    {
        final Path file = Files.createFile(folder.resolve("file"));
        final SaveStore off = SaveStore.openOrOff(file.toFile(), log);
        assertTrue(off.isOff());

        final SavedDocument<String> document = open(off);

        assertEquals(DEFAULTS, document.get());
        assertEquals(SavedDocument.Load.MISSING, document.getLoad());
        assertEquals(1, warnings.size());
        document.set("a");
        assertTrue(document.save());
        assertEquals("a", open(off).get());
        assertEquals(1, warnings.size());
    }

    /**
     * Missing arguments, a missing value and the key of a backup are refused.
     */
    @Test
    void testArguments()
    {
        final TextCodec codec = new TextCodec();
        final SavedDocument<String> document = open(store);

        assertThrows(IllegalArgumentException.class, () -> new SavedDocument<>(null, KEY, codec, DEFAULTS, log));
        assertThrows(IllegalArgumentException.class, () -> new SavedDocument<>(store, null, codec, DEFAULTS, log));
        assertThrows(IllegalArgumentException.class, () -> new SavedDocument<>(store, KEY, null, DEFAULTS, log));
        assertThrows(IllegalArgumentException.class, () -> new SavedDocument<>(store, KEY, codec, null, log));
        assertThrows(IllegalArgumentException.class, () -> new SavedDocument<>(store, KEY, codec, DEFAULTS, null));
        assertThrows(IllegalArgumentException.class, () -> new SavedDocument<>(store, BACKUP, codec, DEFAULTS, log));
        assertThrows(IllegalArgumentException.class,
                     () -> new SavedDocument<>(store, KEY, codec, DEFAULTS, log, BACKUP));
        assertThrows(IllegalArgumentException.class, () -> new SavedDocument<>(store, KEY, codec, DEFAULTS, log, KEY));
        assertThrows(IllegalArgumentException.class,
                     () -> new SavedDocument<>(store, KEY, codec, DEFAULTS, log, REFUSED_KEY, null));
        assertThrows(IllegalArgumentException.class, () -> document.set(null));
        assertThrows(IllegalArgumentException.class, () -> document.attach(null));
    }

    /**
     * The codec of the tests: {@code =} then the text; an empty content decodes to nothing.
     */
    private static final class TextCodec implements SaveCodec<String>
    {
        /** A value that cannot be encoded. */
        static final String REFUSED = "refused";

        /**
         * Creates the codec.
         */
        TextCodec()
        {
            super();
        }

        @Override
        public String decode(ResourceKey key, byte[] data)
        {
            final String text = new String(data, StandardCharsets.UTF_8);
            if (text.isEmpty())
            {
                return null;
            }
            if (text.charAt(0) != '=')
            {
                throw new IllegalArgumentException("Damaged: " + key.path());
            }
            return text.substring(1);
        }

        @Override
        public byte[] encode(String value)
        {
            if (REFUSED.equals(value))
            {
                throw new IllegalStateException(value);
            }
            return ('=' + value).getBytes(StandardCharsets.UTF_8);
        }
    }

    /**
     * A provider in memory that counts the writes of the file and fails on demand.
     */
    private static final class CountingProvider implements ResourceProvider
    {
        /** The memory behind. */
        private final MemoryProvider memory = new MemoryProvider();
        /** The writes of the file. */
        private int writes;
        /** Whether a write fails. */
        private boolean failing;
        /** Whether a read of the file fails, not one of its backup. */
        private boolean unreadable;
        /** What a write throws, {@code null} for none. */
        private RuntimeException failure;

        /**
         * Creates the provider.
         */
        CountingProvider()
        {
            super();
        }

        @Override
        public boolean has(ResourceKey key)
        {
            return memory.has(key);
        }

        @Override
        public InputStream open(ResourceKey key)
        {
            if (unreadable && KEY.equals(key))
            {
                throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, null);
            }
            return memory.open(key);
        }

        @Override
        public boolean delete(ResourceKey key)
        {
            return memory.delete(key);
        }

        @Override
        public boolean isWritable()
        {
            return true;
        }

        @Override
        public OutputStream openWrite(ResourceKey key)
        {
            if (failure != null)
            {
                throw failure;
            }
            if (failing)
            {
                throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, null);
            }
            if (KEY.equals(key))
            {
                writes++;
            }
            return memory.openWrite(key);
        }
    }
}
