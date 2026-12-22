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

import java.io.File;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;

/**
 * Provider of the files packaged with the classes of the application, read through a {@link ClassLoader} under a root
 * folder of the class path (ADR-0140, REQ-RES-002).
 *
 * <p>
 * A key {@code sprites/hero.png} of a provider rooted at {@code assets} reads the class-path resource
 * {@code assets/sprites/hero.png}. A root is a folder name written like a key, without leading or trailing
 * {@code /}; the empty string means the root of the class path. The key syntax of {@link ResourceKey} forbids
 * {@code .} and {@code ..} segments, so a key never leaves the root. Keys name files: a key naming a folder is not a
 * resource.
 * </p>
 *
 * <p>
 * The case of a key is exact when the files are in a JAR; on a class path made of folders it is the case rule of the
 * file system, which a class loader cannot refine, so a game is written, and tested from its JAR, with exact names.
 * </p>
 *
 * <p>
 * Read-only. Thread-safe: the provider holds only final fields. On Android the files packaged as assets are read by
 * the asset provider of {@code resources-android} instead (ADR-0116); this class uses {@link ClassLoader} methods
 * available since API 1 only.
 * </p>
 *
 * @since 11.0.0
 */
public final class ClassPathProvider implements ResourceProvider
{
    /** Protocol of the URL of a resource in a folder of the class path. */
    private static final String FILE_PROTOCOL = "file";

    /**
     * Tells whether a file URL is a directory.
     *
     * @param url The URL of a resource in a folder of the class path.
     * @return {@code true} if it is a directory.
     * @throws IllegalStateException If the URL given by the class loader is not a valid URI.
     */
    private static boolean isDirectory(URL url)
    {
        try
        {
            return new File(url.toURI()).isDirectory();
        }
        catch (final URISyntaxException | IllegalArgumentException exception)
        {
            throw new IllegalStateException("Class path URL is not a valid file URI: " + url, exception);
        }
    }

    /**
     * Returns the class loader of an anchor class.
     *
     * @param anchor The anchor class.
     * @return The class loader, {@code null} for a class of the Java runtime.
     * @throws IllegalArgumentException If the anchor is {@code null}.
     */
    private static ClassLoader getLoader(Class<?> anchor)
    {
        if (anchor == null)
        {
            throw new IllegalArgumentException("Anchor must not be null");
        }
        return anchor.getClassLoader();
    }

    /**
     * Returns the folder of the package of a class in the class path. The package is cut from the class name:
     * {@code Class.getPackageName()} is missing on the minimum Android version of the shared modules.
     *
     * @param className The name of the class, as {@link Class#getName()} gives it.
     * @return The folder with {@code /} separators, empty for a class without package.
     */
    static String getFolder(String className)
    {
        return className.substring(0, Math.max(0, className.lastIndexOf('.'))).replace(".", KeySpace.SEPARATOR);
    }

    /** Class loader reading the resources. */
    private final ClassLoader loader;
    /** Prefix of every resource name: the root and a separator, or nothing. */
    private final String prefix;

    /**
     * Creates a provider reading the files packaged beside a class: its class loader, rooted at the folder of its
     * package (ADR-0457).
     *
     * <p>
     * The files of a game whose class is {@code com.example.game.Game} are then in the resource folder
     * {@code com/example/game}, and the key {@code sprites/hero.png} reads {@code com/example/game/sprites/hero.png}.
     * </p>
     *
     * @param anchor A class of the application, in the package that holds the files (never {@code null}).
     * @throws IllegalArgumentException If {@code anchor} is {@code null} or has no class loader (a class of the Java
     *             runtime).
     * @since 11.0.0
     */
    public ClassPathProvider(Class<?> anchor)
    {
        this(getLoader(anchor), getFolder(anchor.getName()));
    }

    /**
     * Creates a provider reading the class path of a loader under a root folder.
     *
     * @param loader The class loader reading the resources (never {@code null}).
     * @param root The root folder in the class path, written like a {@link ResourceKey} (for example
     *            {@code assets}), or the empty string for the root of the class path (never {@code null}).
     * @throws IllegalArgumentException If {@code loader} or {@code root} is {@code null}, or if {@code root} is not a
     *             valid path (leading or trailing {@code /}, empty, {@code .} or {@code ..} segment).
     */
    public ClassPathProvider(ClassLoader loader, String root)
    {
        super();

        if (loader == null)
        {
            throw new IllegalArgumentException("Loader must not be null");
        }
        this.loader = loader;
        prefix = KeySpace.toPrefix(root);
    }

    /**
     * Returns the URL of a key when it names a file.
     *
     * @param key The key.
     * @return The URL, {@code null} if there is no resource or if it is a folder.
     */
    private URL find(ResourceKey key)
    {
        final String name = prefix + key.path();
        final URL url = loader.getResource(name);
        if (url == null || isFolder(url, name))
        {
            return null;
        }
        return url;
    }

    /**
     * Tells whether a class-path resource is a folder: a directory of a folder class path, or a directory entry of a
     * JAR, which a class loader also finds under the name with a trailing separator.
     *
     * @param url The URL of the resource.
     * @param name The name of the resource.
     * @return {@code true} if the resource is a folder.
     */
    private boolean isFolder(URL url, String name)
    {
        final boolean folder;
        if (FILE_PROTOCOL.equals(url.getProtocol()))
        {
            folder = isDirectory(url);
        }
        else
        {
            folder = loader.getResource(name + KeySpace.SEPARATOR) != null;
        }
        return folder;
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * Asks the class loader for the resource and opens no stream.
     * </p>
     *
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     * @throws IllegalStateException If the class loader gives a file URL that is not a valid URI.
     */
    @Override
    public boolean has(ResourceKey key)
    {
        KeySpace.checkKey(key);
        return find(key) != null;
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     * @throws IllegalStateException If the class loader gives a file URL that is not a valid URI.
     */
    @Override
    public InputStream open(ResourceKey key)
    {
        KeySpace.checkKey(key);
        final InputStream stream;
        if (find(key) == null)
        {
            stream = null;
        }
        else
        {
            stream = loader.getResourceAsStream(prefix + key.path());
        }
        if (stream == null)
        {
            throw new ResourceException(key, ResourceException.Reason.MISSING, null);
        }
        return stream;
    }
}
