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
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.junit.Test;
import org.junit.runner.RunWith;

import android.content.res.AssetManager;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.android.AssetProvider;

/**
 * Runs the asset provider of {@code resources-android} on Android API 21 (ADR-0116): the cases of the JVM contract
 * {@code ResourceProviderContract} of the {@code resources} test JAR, replicated in JUnit 4 with the same content and
 * values (its keys, missing keys, folders and keys differing by case, new streams, closing twice, read-only, two
 * threads reading at once), then the rules of the provider: the root folder, keys never escaping it, invalid roots and
 * arguments. The content is packaged in the assets of the test application ({@code src/androidTest/assets}, written by
 * {@code generate-test-assets.py}): the files of the contract under the folder {@code provider}, and
 * {@code outside.bin} at the asset root.
 */
@RunWith(AndroidJUnit4.class)
public final class AssetProviderTest
{
    /** Root folder of the contract content. */
    private static final String ROOT_FOLDER = "provider";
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
    /** Asset at the asset root, outside the root folder of the contract. */
    private static final ResourceKey OUTSIDE = new ResourceKey("outside.bin");
    /** Number of reads per thread in the concurrency test. */
    private static final int READS = 200;
    /** Time limit of the concurrency test, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;

    /**
     * Returns the asset manager of the test application, which holds the test assets.
     *
     * @return The asset manager.
     */
    private static AssetManager assets()
    {
        return InstrumentationRegistry.getInstrumentation().getContext().getAssets();
    }

    /**
     * Creates the provider of the contract content.
     *
     * @return The provider rooted at {@link #ROOT_FOLDER}.
     */
    private static AssetProvider provider()
    {
        return new AssetProvider(assets(), ROOT_FOLDER);
    }

    /**
     * Returns the content of the contract: {@link #ROOT}, {@link #NESTED}, {@link #EMPTY} and {@link #UPPER}.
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
     * Reads a stream to its end, then closes it.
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
     * The provider has its keys only: not a missing key, not a folder, not a key that differs by case.
     */
    @Test
    public void testHas()
    {
        final AssetProvider provider = provider();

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
        final AssetProvider provider = provider();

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
        final AssetProvider provider = provider();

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
        final AssetProvider provider = provider();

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
        final InputStream stream = provider().open(NESTED);

        stream.close();
        stream.close();
    }

    /**
     * The provider is read-only: writing is refused and creates nothing.
     */
    @Test
    public void testWrite()
    {
        final AssetProvider provider = provider();

        assertFalse(provider.isWritable());
        assertThrows(IllegalStateException.class, () -> provider.openWrite(ABSENT));
        assertThrows(IllegalStateException.class, () -> provider.openWrite(ROOT));
        assertFalse(provider.has(ABSENT));
        assertArrayEquals(content().get(ROOT), readAll(provider.open(ROOT)));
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
        final AssetProvider provider = provider();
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
     * Keys map under the root folder: an asset outside it is not reachable, a key cannot climb out of it, and the
     * asset root reaches both.
     */
    @Test
    public void testRoot()
    {
        final AssetProvider rooted = provider();
        final AssetProvider top = new AssetProvider(assets(), "");

        assertEquals(ROOT_FOLDER, rooted.getRoot());
        assertEquals("", top.getRoot());
        assertFalse(rooted.has(OUTSIDE));
        assertEquals(ResourceException.Reason.MISSING,
                     assertThrows(ResourceException.class, () -> rooted.open(OUTSIDE)).getReason());
        assertThrows(IllegalArgumentException.class, () -> new ResourceKey("../outside.bin"));
        assertTrue(top.has(OUTSIDE));
        assertArrayEquals("outside".getBytes(StandardCharsets.UTF_8), readAll(top.open(OUTSIDE)));
        assertTrue(top.has(new ResourceKey(ROOT_FOLDER + "/" + ROOT.path())));
        assertFalse(top.has(new ResourceKey(ROOT_FOLDER)));
        final AssetProvider deeper = new AssetProvider(assets(), ROOT_FOLDER + "/dir");
        assertArrayEquals(content().get(NESTED), readAll(deeper.open(new ResourceKey("sub/nested.txt"))));
    }

    /**
     * A root folder that does not exist gives a provider without resources.
     */
    @Test
    public void testMissingRoot()
    {
        final AssetProvider provider = new AssetProvider(assets(), "absent");

        assertFalse(provider.has(ROOT));
        assertEquals(ResourceException.Reason.MISSING,
                     assertThrows(ResourceException.class, () -> provider.open(ROOT)).getReason());
    }

    /**
     * The provider reads through {@link Resources}, as a game does, the first provider having a key winning.
     */
    @Test
    public void testResources()
    {
        final Resources resources = new Resources(provider(), new AssetProvider(assets(), ""));

        assertArrayEquals(content().get(ROOT), readAll(resources.open(ROOT)));
        assertArrayEquals("outside".getBytes(StandardCharsets.UTF_8), readAll(resources.open(OUTSIDE)));
    }

    /**
     * Invalid arguments are refused: a missing asset manager, an invalid root, a missing key.
     */
    @Test
    public void testInvalidArguments()
    {
        final AssetManager assets = assets();
        final AssetProvider provider = provider();

        assertThrows(IllegalArgumentException.class, () -> new AssetProvider(null, ROOT_FOLDER));
        for (final String root : Arrays.asList(null, "/provider", "provider/", "a//b", "a/../b", ".", "..", "a\\b"))
        {
            final IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                                                                    () -> new AssetProvider(assets, root));
            assertTrue(String.valueOf(root), exception.getMessage().contains("Invalid asset root"));
        }
        assertThrows(IllegalArgumentException.class, () -> provider.has(null));
        assertThrows(IllegalArgumentException.class, () -> provider.open(null));
        assertSame(ResourceException.Reason.MISSING,
                   assertThrows(ResourceException.class, () -> provider.open(ABSENT)).getReason());
    }
}
