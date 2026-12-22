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

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Test {@link ClassPathProvider} against the {@link ResourceProvider} contract, over a folder and over a JAR, and its
 * own rules: root, refused arguments, read-only (ADR-0140, REQ-RES-002).
 */
final class ClassPathProviderTest extends ResourceProviderContract
{
    /** Root folder of the provider in the class path. */
    private static final String ROOT_FOLDER = "assets";

    /**
     * Opens a class loader over a location of the class path, without the class path of the test as parent.
     *
     * @param location The folder or JAR.
     * @return The class loader.
     */
    private static URLClassLoader open(File location)
    {
        try
        {
            return new URLClassLoader(new URL[]
            {
                location.toURI().toURL()
            }, ClassLoader.getPlatformClassLoader());
        }
        catch (final MalformedURLException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /**
     * Writes a file under a folder, creating its directories.
     *
     * @param file The file.
     * @param data The content.
     */
    private static void write(File file, byte[] data)
    {
        assertTrue(file.getParentFile().isDirectory() || file.getParentFile().mkdirs());
        try (OutputStream output = new FileOutputStream(file))
        {
            output.write(data);
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    /** Folder of each test. */
    @TempDir
    File folder;
    /** Class loaders opened by the test, closed after it. */
    private final List<URLClassLoader> loaders = new ArrayList<>();

    /**
     * Closes the class loaders, which hold the JAR open.
     *
     * @throws IOException If a loader fails to close.
     */
    @AfterEach
    void closeLoaders() throws IOException
    {
        for (final URLClassLoader loader : loaders)
        {
            loader.close();
        }
    }

    @Override
    protected ResourceProvider createProvider(Map<ResourceKey, byte[]> content)
    {
        final URLClassLoader loader = open(writeJar(content));
        loaders.add(loader);
        return new ClassPathProvider(loader, ROOT_FOLDER);
    }

    /**
     * Writes a JAR holding the content under the root folder, with the entries of its folders as most archivers do.
     *
     * @param content The content by key.
     * @return The JAR.
     */
    private File writeJar(Map<ResourceKey, byte[]> content)
    {
        final File jar = new File(folder, "content.jar");
        final Set<String> folders = new LinkedHashSet<>();
        folders.add(ROOT_FOLDER + "/");
        try (JarOutputStream output = new JarOutputStream(new FileOutputStream(jar)))
        {
            for (final Map.Entry<ResourceKey, byte[]> entry : content.entrySet())
            {
                final String path = ROOT_FOLDER + "/" + entry.getKey().path();
                for (int slash = path.indexOf('/'); slash >= 0; slash = path.indexOf('/', slash + 1))
                {
                    if (folders.add(path.substring(0, slash + 1)))
                    {
                        output.putNextEntry(new JarEntry(path.substring(0, slash + 1)));
                        output.closeEntry();
                    }
                }
                output.putNextEntry(new JarEntry(path));
                output.write(entry.getValue());
                output.closeEntry();
            }
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
        return jar;
    }

    /**
     * The same content is read from a folder of the class path, where the case rule is the one of the file system.
     */
    @Test
    void testFolder()
    {
        content().forEach((key, data) -> write(new File(new File(folder, ROOT_FOLDER), key.path()), data));
        final URLClassLoader loader = open(folder);
        loaders.add(loader);
        final ClassPathProvider provider = new ClassPathProvider(loader, ROOT_FOLDER);

        for (final Map.Entry<ResourceKey, byte[]> entry : content().entrySet())
        {
            assertTrue(provider.has(entry.getKey()), entry.getKey()::path);
            assertArrayEquals(entry.getValue(), readAll(provider.open(entry.getKey())), entry.getKey()::path);
        }
        assertFalse(provider.has(ABSENT));
        assertFalse(provider.has(new ResourceKey("dir")));
        assertFalse(provider.has(new ResourceKey("dir/sub")));
        final ResourceKey folderKey = new ResourceKey("dir");
        assertThrows(ResourceException.class, () -> provider.open(folderKey));
    }

    /**
     * The root is the root of the class path when empty, and may have several segments.
     */
    @Test
    void testRoot()
    {
        write(new File(folder, "top.bin"), new byte[]
        {
            1
        });
        write(new File(folder, "a/b/deep.bin"), new byte[]
        {
            2
        });
        final URLClassLoader loader = open(folder);
        loaders.add(loader);

        final ClassPathProvider top = new ClassPathProvider(loader, "");
        assertTrue(top.has(new ResourceKey("top.bin")));
        assertTrue(top.has(new ResourceKey("a/b/deep.bin")));
        final ClassPathProvider nested = new ClassPathProvider(loader, "a/b");
        assertTrue(nested.has(new ResourceKey("deep.bin")));
        assertFalse(nested.has(new ResourceKey("top.bin")));
        assertEquals(2, readAll(nested.open(new ResourceKey("deep.bin")))[0]);
    }

    /**
     * A missing root gives no resource.
     */
    @Test
    void testMissingRoot()
    {
        final URLClassLoader loader = open(folder);
        loaders.add(loader);
        final ClassPathProvider provider = new ClassPathProvider(loader, "absent");

        assertFalse(provider.has(ROOT));
        assertEquals(ResourceException.Reason.MISSING,
                     assertThrows(ResourceException.class, () -> provider.open(ROOT)).getReason());
    }

    /**
     * The arguments are refused when null or malformed.
     */
    @Test
    void testRefusals()
    {
        final ClassLoader loader = getClass().getClassLoader();
        assertThrows(IllegalArgumentException.class, () -> new ClassPathProvider(null, ROOT_FOLDER));
        assertThrows(IllegalArgumentException.class, () -> new ClassPathProvider(loader, null));
        assertThrows(IllegalArgumentException.class, () -> new ClassPathProvider(loader, "/assets"));
        assertThrows(IllegalArgumentException.class, () -> new ClassPathProvider(loader, "assets/"));
        assertThrows(IllegalArgumentException.class, () -> new ClassPathProvider(loader, "../assets"));
        final ClassPathProvider provider = new ClassPathProvider(loader, ROOT_FOLDER);
        assertThrows(IllegalArgumentException.class, () -> provider.has(null));
        assertThrows(IllegalArgumentException.class, () -> provider.open(null));
    }

    /**
     * The provider is read-only.
     */
    @Test
    void testReadOnly()
    {
        final ClassPathProvider provider = new ClassPathProvider(getClass().getClassLoader(), ROOT_FOLDER);

        assertFalse(provider.isWritable());
        assertThrows(IllegalStateException.class, () -> provider.openWrite(ABSENT));
    }

    /**
     * An anchor class gives its class loader and the folder of its package as root, for a nested class too; the class
     * must be there and have a class loader (ADR-0457).
     */
    @Test
    void testAnchor()
    {
        final ResourceKey file = new ResourceKey("ClassPathProviderTest.class");

        assertTrue(new ClassPathProvider(ClassPathProviderTest.class).has(file));
        assertTrue(new ClassPathProvider(Nested.class).has(file));
        assertFalse(new ClassPathProvider(Test.class).has(file));
        assertThrows(IllegalArgumentException.class, () -> new ClassPathProvider(null));
        assertThrows(IllegalArgumentException.class, () -> new ClassPathProvider(String.class));
    }

    /**
     * The folder of a class is the one of its package, the root of the class path for a class without package.
     */
    @Test
    void testFolderOfClass()
    {
        assertEquals("com/example/game", ClassPathProvider.getFolder("com.example.game.Game$Inner"));
        assertEquals("", ClassPathProvider.getFolder("Game"));
    }

    /** Nested anchor. */
    private static final class Nested
    {
        /**
         * Private constructor.
         */
        private Nested()
        {
            super();
        }
    }
}
