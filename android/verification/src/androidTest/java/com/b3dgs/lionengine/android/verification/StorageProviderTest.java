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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import android.content.Context;
import android.util.Log;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.android.ApplicationStorage;
import com.b3dgs.lionengine.resources.file.FileStorageProvider;

/**
 * Runs the application storage of {@code resources-android} on Android API 26 (ADR-0189, ADR-0192, REQ-SAVE-004): the
 * {@link FileStorageProvider} of {@code resources-file} in the private files folder of the application, given by
 * {@link ApplicationStorage#forFilesFolder(Context)}.
 *
 * <p>
 * The cases of the JVM contracts {@code ResourceProviderContract} and {@code WritableProviderContract} of the
 * {@code resources} test JAR, replicated in JUnit 4 with the same content and values (as {@code AssetProviderTest}
 * replicates the first one), run on a new empty provider of a folder under the files folder for each case; then the
 * temporary file of the atomic replace, the factory, and the time of a 64 KiB save with its sync, bounded by the 200 ms
 * the platform waits for the background event before it parks the loop (ADR-0147). The cases run the calls of the
 * provider not yet run on the device before this test: {@code Files.createDirectories}, {@code Files.move} with
 * {@code ATOMIC_MOVE} replacing a file, {@code Files.deleteIfExists} and {@code FileDescriptor.sync()}.
 * </p>
 */
@RunWith(AndroidJUnit4.class)
public final class StorageProviderTest
{
    /** Resource at the root, holding every byte value. */
    private static final ResourceKey ROOT = new ResourceKey("root.bin");
    /** Resource two directories deep. */
    private static final ResourceKey NESTED = new ResourceKey("dir/sub/nested.txt");
    /** Empty resource. */
    private static final ResourceKey EMPTY = new ResourceKey("dir/empty.bin");
    /** Resource whose name has an upper case letter. */
    private static final ResourceKey UPPER = new ResourceKey("dir/Case.bin");
    /** Key that the provider does not have. */
    private static final ResourceKey ABSENT = new ResourceKey("dir/absent.bin");
    /** Folder of the listed keys. */
    private static final String FOLDER = "saves";
    /** Key of the folder, first in order: an upper case letter sorts before the lower case ones. */
    private static final ResourceKey UPPER_FIRST = new ResourceKey("saves/Zeta.json");
    /** Key of the folder, whose name continues {@link #ALPHA} with a character sorted before its dot. */
    private static final ResourceKey ALPHA_TWO = new ResourceKey("saves/alpha-2.json");
    /** Key of the folder. */
    private static final ResourceKey ALPHA = new ResourceKey("saves/alpha.json");
    /** Key of the folder, last in order. */
    private static final ResourceKey BETA = new ResourceKey("saves/beta.json");
    /** Key in a sub-folder of the folder, never listed with the folder. */
    private static final ResourceKey DEEP = new ResourceKey("saves/old/deep.json");
    /** Folder of the test under the files folder, holding one folder per provider. */
    private static final String TEST_FOLDER = "storage-provider-test";
    /** Number of reads per thread in the concurrency test. */
    private static final int READS = 200;
    /** Time limit of the concurrency test, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;
    /** Size of the measured save, in bytes: 64 KiB. */
    private static final int SAVE_SIZE = 64 * 1024;
    /** Number of measured writes. */
    private static final int WRITES = 10;
    /** Highest median time of a save, in milliseconds: the background wait of the platform (ADR-0147). */
    private static final long LIMIT_MILLIS = 200L;
    /** Nanoseconds per millisecond. */
    private static final double NANOS_PER_MILLI = 1_000_000.0;
    /** Log tag of the report. */
    private static final String TAG = "lionengine";

    /**
     * Returns the context of the application under test, whose files folder holds the test folders.
     *
     * @return The context.
     */
    private static Context context()
    {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }

    /**
     * Returns the content of the provider contract: {@link #ROOT}, {@link #NESTED}, {@link #EMPTY} and {@link #UPPER}.
     *
     * @return The content by key, in a new map.
     */
    private static Map<ResourceKey, byte[]> content()
    {
        final byte[] all = new byte[256];
        for (int i = 0; i < all.length; i++)
        {
            all[i] = (byte) i;
        }
        final Map<ResourceKey, byte[]> content = new LinkedHashMap<>();
        content.put(ROOT, all);
        content.put(NESTED, "Nested text, UTF-8: é".getBytes(StandardCharsets.UTF_8));
        content.put(EMPTY, new byte[0]);
        content.put(UPPER, new byte[]
        {
            1, 2, 3
        });
        return content;
    }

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
     * Reads a stream to its end with a read loop ({@code readAllBytes} is API 33), then closes it.
     *
     * @param stream The stream.
     * @return The bytes read.
     */
    private static byte[] readAll(InputStream stream)
    {
        try (InputStream input = stream)
        {
            final ByteArrayOutputStream output = new ByteArrayOutputStream();
            final byte[] buffer = new byte[64];
            int read = input.read(buffer);
            while (read >= 0)
            {
                output.write(buffer, 0, read);
                read = input.read(buffer);
            }
            return output.toByteArray();
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Writes a whole content and closes the stream.
     *
     * @param provider The writable provider.
     * @param key The key.
     * @param data The content.
     */
    private static void write(ResourceProvider provider, ResourceKey key, byte[] data)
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
     * Deletes a file or a folder with its content.
     *
     * @param file The file or folder.
     */
    private static void delete(File file)
    {
        final File[] children = file.listFiles();
        if (children != null)
        {
            for (final File child : children)
            {
                delete(child);
            }
        }
        assertTrue(file.getPath(), !file.exists() || file.delete());
    }

    /**
     * Sorts times in ascending order, then returns their median.
     *
     * @param nanos The times, in nanoseconds, an even number of them; sorted by the call.
     * @return The median, the mean of the two middle times, in milliseconds.
     */
    private static double median(long[] nanos)
    {
        Arrays.sort(nanos);
        final int middle = nanos.length / 2;
        return (nanos[middle - 1] + nanos[middle]) / 2.0 / NANOS_PER_MILLI;
    }

    /** Folder of the test, under the files folder. */
    private File folder;
    /** Number of the next provider folder. */
    private int next;

    /**
     * Creates the test.
     */
    public StorageProviderTest()
    {
        super();
    }

    /**
     * Starts from an empty test folder.
     */
    @Before
    public void setUp()
    {
        folder = new File(context().getFilesDir(), TEST_FOLDER);
        delete(folder);
    }

    /**
     * Deletes the test folder.
     */
    @After
    public void tearDown()
    {
        delete(folder);
    }

    /**
     * Creates an empty writable provider of a new folder under the test folder, the folder created by the provider.
     *
     * @return The provider, holding nothing.
     */
    private FileStorageProvider createWritableProvider()
    {
        final File root = new File(folder, String.valueOf(next));
        next++;
        assertFalse(root.exists());
        return new FileStorageProvider(root);
    }

    /**
     * Creates an empty writable provider, then writes the content of the provider contract through it.
     *
     * @return The provider.
     */
    private FileStorageProvider createProvider()
    {
        final FileStorageProvider provider = createWritableProvider();
        for (final Map.Entry<ResourceKey, byte[]> entry : content().entrySet())
        {
            write(provider, entry.getKey(), entry.getValue());
        }
        return provider;
    }

    /**
     * Creates an empty writable provider holding the keys of {@link #FOLDER}, in an order that is not theirs.
     *
     * @return The provider.
     */
    private FileStorageProvider createFolder()
    {
        final FileStorageProvider provider = createWritableProvider();
        for (final ResourceKey key : List.of(BETA, DEEP, ALPHA, UPPER_FIRST, ALPHA_TWO, ROOT))
        {
            write(provider, key, bytes(key.path()));
        }
        return provider;
    }

    /**
     * The provider has its keys only: not a missing key, not a folder, not a key that differs by case.
     */
    @Test
    public void testHas()
    {
        final FileStorageProvider provider = createProvider();

        for (final ResourceKey key : content().keySet())
        {
            assertTrue(key.path(), provider.has(key));
        }
        assertFalse(provider.has(ABSENT));
        assertFalse(provider.has(new ResourceKey("dir")));
        assertFalse(provider.has(new ResourceKey("dir/sub")));
        assertFalse(provider.has(new ResourceKey("dir/case.bin")));
        assertFalse(provider.has(new ResourceKey("ROOT.BIN")));
    }

    /**
     * Each key opens on its exact content.
     */
    @Test
    public void testOpen()
    {
        final FileStorageProvider provider = createProvider();

        for (final Map.Entry<ResourceKey, byte[]> entry : content().entrySet())
        {
            assertArrayEquals(entry.getKey().path(), entry.getValue(), readAll(provider.open(entry.getKey())));
        }
    }

    /**
     * Each open returns a new stream, independent from the others.
     *
     * @throws IOException If a read fails.
     */
    @Test
    public void testOpenNewStream() throws IOException
    {
        final FileStorageProvider provider = createProvider();

        try (InputStream first = provider.open(ROOT))
        {
            assertEquals(0, first.read());
            assertEquals(1, first.read());
            assertArrayEquals(content().get(ROOT), readAll(provider.open(ROOT)));
            assertEquals(2, first.read());
        }
    }

    /**
     * A missing key, a folder and a key that differs by case are missing, with the key in the exception.
     */
    @Test
    public void testOpenMissing()
    {
        final FileStorageProvider provider = createProvider();

        for (final String path : List.of("dir/absent.bin", "dir", "dir/case.bin"))
        {
            final ResourceKey key = new ResourceKey(path);
            final ResourceException exception = assertThrows(ResourceException.class, () -> provider.open(key));

            assertEquals(path, ResourceException.Reason.MISSING, exception.getReason());
            assertEquals(key, exception.getKey());
        }
    }

    /**
     * Closing a stream twice is harmless (REQ-RES-003).
     *
     * @throws IOException If a close fails.
     */
    @Test
    public void testCloseTwice() throws IOException
    {
        final InputStream stream = createProvider().open(NESTED);

        stream.close();
        stream.close();
    }

    /**
     * The provider creates and replaces content, readable once the stream is closed.
     *
     * @throws IOException If a write fails.
     */
    @Test
    public void testWrite() throws IOException
    {
        final FileStorageProvider provider = createProvider();
        final byte[] created = bytes("created");
        try (OutputStream output = provider.openWrite(ABSENT))
        {
            output.write(created);
        }
        final byte[] replaced = bytes("replaced");
        try (OutputStream output = provider.openWrite(ROOT))
        {
            output.write(replaced);
        }

        assertTrue(provider.isWritable());
        assertTrue(provider.has(ABSENT));
        assertArrayEquals(created, readAll(provider.open(ABSENT)));
        assertArrayEquals(replaced, readAll(provider.open(ROOT)));
        assertTrue(provider.list("").contains(ROOT));
    }

    /**
     * Two threads read in parallel and always get the exact content (REQ-RES-006).
     *
     * @throws InterruptedException If interrupted while waiting for the threads.
     * @throws ExecutionException If a read fails or gives other content.
     * @throws TimeoutException If the reads take too long.
     */
    @Test
    public void testConcurrentReads() throws InterruptedException, ExecutionException, TimeoutException
    {
        final FileStorageProvider provider = createProvider();
        final Map<ResourceKey, byte[]> expected = content();
        final CountDownLatch start = new CountDownLatch(1);
        final Callable<Integer> reader = () ->
        {
            start.await();
            int reads = 0;
            for (int i = 0; i < READS; i++)
            {
                for (final Map.Entry<ResourceKey, byte[]> entry : expected.entrySet())
                {
                    assertTrue(provider.has(entry.getKey()));
                    assertArrayEquals(entry.getValue(), readAll(provider.open(entry.getKey())));
                    reads++;
                }
            }
            return Integer.valueOf(reads);
        };
        final ExecutorService executor = Executors.newFixedThreadPool(2);
        try
        {
            final Future<Integer> first = executor.submit(reader);
            final Future<Integer> second = executor.submit(reader);
            start.countDown();

            assertEquals(READS * expected.size(), first.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).intValue());
            assertEquals(READS * expected.size(), second.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).intValue());
        }
        finally
        {
            executor.shutdownNow();
        }
    }

    /**
     * The provider is writable and starts empty; the written keys, in new folders too, read back their content.
     */
    @Test
    public void testWriteThenRead()
    {
        final FileStorageProvider provider = createWritableProvider();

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
    public void testReplaceWhole()
    {
        final FileStorageProvider provider = createWritableProvider();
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
    public void testNothingVisibleBeforeClose() throws IOException
    {
        final FileStorageProvider provider = createWritableProvider();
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
    public void testSecondClose() throws IOException
    {
        final FileStorageProvider provider = createWritableProvider();
        final OutputStream first = provider.openWrite(ALPHA);
        first.write(bytes("first"));
        first.close();
        write(provider, ALPHA, bytes("second"));

        first.close();

        assertArrayEquals(bytes("second"), readAll(provider.open(ALPHA)));
        assertEquals(List.of(ALPHA), provider.list(FOLDER));
    }

    /**
     * A folder lists the keys stored directly in it, sorted by path in {@link String#compareTo} order, without its
     * sub-folders and their keys.
     */
    @Test
    public void testList()
    {
        final FileStorageProvider provider = createFolder();

        assertEquals(List.of(UPPER_FIRST, ALPHA_TWO, ALPHA, BETA), provider.list(FOLDER));
        assertEquals(List.of(DEEP), provider.list("saves/old"));
    }

    /**
     * {@code ""} lists the root; a folder that does not exist, and a resource that is not a folder, list nothing.
     */
    @Test
    public void testListRootAndAbsent()
    {
        final FileStorageProvider provider = createFolder();

        assertEquals(List.of(ROOT), provider.list(""));
        assertEquals(List.of(), provider.list("absent"));
        assertEquals(List.of(), provider.list("saves/absent/deeper"));
        assertEquals(List.of(), provider.list(ROOT.path()));
    }

    /**
     * The list belongs to the caller: changing it changes neither the provider nor the next list.
     */
    @Test
    public void testListOwnedByCaller()
    {
        final FileStorageProvider provider = createFolder();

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
    public void testListArguments()
    {
        final FileStorageProvider provider = createFolder();

        assertThrows(IllegalArgumentException.class, () -> provider.list(null));
        for (final String path : List.of("/saves", "saves/", "saves//old", ".", "saves/..", "saves\\old"))
        {
            assertThrows(path, IllegalArgumentException.class, () -> provider.list(path));
        }
    }

    /**
     * Deleting removes the key only: {@code true} once, then {@code false}; the key is then missing, unlisted, and
     * can be written again.
     */
    @Test
    public void testDelete()
    {
        final FileStorageProvider provider = createFolder();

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
    public void testDeleteFolderAndArguments()
    {
        final FileStorageProvider provider = createFolder();

        assertTrue(provider.delete(DEEP));
        assertEquals(List.of(), provider.list("saves/old"));
        assertFalse(provider.delete(new ResourceKey(FOLDER)));
        assertFalse(provider.delete(ABSENT));
        assertEquals(4, provider.list(FOLDER).size());
        assertThrows(IllegalArgumentException.class, () -> provider.delete(null));
        assertThrows(IllegalArgumentException.class, () -> provider.openWrite(null));
    }

    /**
     * The stream writes to the temporary file beside the target, which the close renames onto the target; a leftover
     * temporary file is neither listed nor read, and the next write of its key replaces it; a temporary key is refused.
     *
     * @throws IOException If a stream fails.
     */
    @Test
    public void testTemporaryFile() throws IOException
    {
        final FileStorageProvider provider = createWritableProvider();
        write(provider, ALPHA, bytes("previous"));
        final File target = new File(provider.getRoot(), ALPHA.path());
        final File temporary = new File(target.getPath() + FileStorageProvider.TEMPORARY_SUFFIX);

        final OutputStream output = provider.openWrite(ALPHA);
        output.write(bytes("next"));
        output.flush();
        assertTrue(temporary.isFile());
        output.close();

        assertFalse(temporary.exists());
        assertArrayEquals(bytes("next"), readAll(provider.open(ALPHA)));

        write(provider, BETA, bytes("beta"));
        final File leftover = new File(new File(provider.getRoot(), BETA.path()).getPath()
                                       + FileStorageProvider.TEMPORARY_SUFFIX);
        try (OutputStream stopped = new FileOutputStream(leftover))
        {
            stopped.write(bytes("stopped"));
        }
        assertEquals(List.of(ALPHA, BETA), provider.list(FOLDER));
        assertArrayEquals(bytes("beta"), readAll(provider.open(BETA)));
        write(provider, BETA, bytes("replaced"));
        assertFalse(leftover.exists());
        assertArrayEquals(bytes("replaced"), readAll(provider.open(BETA)));
        final ResourceKey part = new ResourceKey(BETA.path() + FileStorageProvider.TEMPORARY_SUFFIX);
        assertThrows(IllegalArgumentException.class, () -> provider.has(part));
        assertThrows(IllegalArgumentException.class, () -> provider.openWrite(part));
    }

    /**
     * The factory gives the provider of the files folder of the application, writable, through which a key is
     * written, listed, read and deleted; a missing context is refused.
     *
     * @throws IOException If the canonical path of the files folder cannot be read.
     */
    @Test
    public void testFactory() throws IOException
    {
        final Context context = context();
        final FileStorageProvider provider = ApplicationStorage.forFilesFolder(context);
        final ResourceKey key = new ResourceKey(TEST_FOLDER + "/factory.json");

        assertEquals(context.getFilesDir().getCanonicalFile(), provider.getRoot());
        assertTrue(provider.isWritable());
        write(provider, key, bytes("factory"));
        assertTrue(new File(folder, "factory.json").isFile());
        assertEquals(List.of(key), provider.list(TEST_FOLDER));
        assertArrayEquals(bytes("factory"), readAll(provider.open(key)));
        assertTrue(provider.delete(key));
        assertFalse(provider.has(key));
        assertThrows(IllegalArgumentException.class, () -> ApplicationStorage.forFilesFolder(null));
    }

    /**
     * A 64 KiB save, written with its sync and atomic replace, takes a median time within the 200 ms the platform
     * waits for the background event (ADR-0147), over 10 writes replacing the key; the time of the same save through a
     * {@link SaveStore}, which copies the previous content to its backup first, is reported too.
     */
    @Test
    public void testSaveTime()
    {
        final FileStorageProvider provider = createWritableProvider();
        final ResourceKey key = new ResourceKey("settings/save.json");
        final byte[] save = new byte[SAVE_SIZE];
        for (int i = 0; i < save.length; i++)
        {
            save[i] = (byte) ('a' + i % 26);
        }
        write(provider, key, save);
        final long[] writes = new long[WRITES];
        for (int i = 0; i < WRITES; i++)
        {
            save[0] = (byte) ('0' + i);
            final long start = System.nanoTime();
            write(provider, key, save);
            writes[i] = System.nanoTime() - start;
            assertArrayEquals(save, readAll(provider.open(key)));
        }
        final SaveStore store = new SaveStore(provider);
        final long[] stored = new long[WRITES];
        for (int i = 0; i < WRITES; i++)
        {
            save[0] = (byte) ('A' + i);
            final long start = System.nanoTime();
            store.write(key, save);
            stored[i] = System.nanoTime() - start;
        }
        assertArrayEquals(save, store.read(key, (read, data) -> data));

        final double writeMedian = median(writes);
        final double storeMedian = median(stored);
        final String report = String.format(Locale.ROOT,
                                            "Android storage, 64 KiB save with its sync, %d writes: median %.1f ms"
                                                         + " (%.1f to %.1f ms) per provider write, median %.1f ms"
                                                         + " (%.1f to %.1f ms) per SaveStore write",
                                            Integer.valueOf(WRITES),
                                            Double.valueOf(writeMedian),
                                            Double.valueOf(writes[0] / NANOS_PER_MILLI),
                                            Double.valueOf(writes[WRITES - 1] / NANOS_PER_MILLI),
                                            Double.valueOf(storeMedian),
                                            Double.valueOf(stored[0] / NANOS_PER_MILLI),
                                            Double.valueOf(stored[WRITES - 1] / NANOS_PER_MILLI));
        Log.i(TAG, report);
        assertTrue(report, writeMedian <= LIMIT_MILLIS);
    }
}
