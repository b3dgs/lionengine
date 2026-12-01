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
package com.b3dgs.lionengine.resources.android;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import android.content.res.AssetManager;

import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.ResourceProvider;

/**
 * Read-only provider of the assets packaged in the application, for Android games (ADR-0007, ADR-0032, ADR-0116,
 * REQ-RES-002).
 *
 * <p>
 * The key {@code sprites/hero.png} is the asset {@code sprites/hero.png} under the root folder given at construction,
 * {@code ""} for the asset root, through the {@link AssetManager} of the application. Keys are case-sensitive, as the
 * entries of the application package. Folders are not resources. The provider never reads outside its root: a key has
 * no {@code .} or {@code ..} segment ({@link ResourceKey}), so every key names an asset under the root.
 * </p>
 *
 * <p>
 * At the asset root, the asset manager also shows the assets of the Android framework itself ({@code images/},
 * {@code webkit/} or {@code sounds/} on many devices), so {@link #has(ResourceKey)} can be {@code true} for a file
 * that the game did not package; a game that wants none of them packages its files under a folder and gives that folder
 * as the root.
 * </p>
 *
 * <p>
 * Each {@link #open(ResourceKey)} returns a new stream, owned and closed by the caller, and {@link #has(ResourceKey)}
 * opens and closes the asset, so both give the same answer. Thread-safe: the asset manager is, and the provider keeps
 * no state but the manager and its root. Desktop games use the file provider of {@code resources-file} instead.
 * </p>
 *
 * @since 11.0.0
 */
public final class AssetProvider implements ResourceProvider
{
    /** Separator of the root and the key. */
    private static final String SEPARATOR = "/";
    /** Error message of a missing asset manager. */
    private static final String ERROR_ASSETS = "Missing asset manager";
    /** Error message of an invalid root. */
    private static final String ERROR_ROOT = "Invalid asset root: ";
    /** Error message of a {@code null} key. */
    private static final String ERROR_KEY = "Key must not be null";

    /**
     * Checks that a key is not {@code null}.
     *
     * @param key The key.
     * @throws IllegalArgumentException If the key is {@code null}.
     */
    private static void checkKey(ResourceKey key)
    {
        if (key == null)
        {
            throw new IllegalArgumentException(ERROR_KEY);
        }
    }

    /**
     * Checks a root folder and returns the prefix of the asset paths.
     *
     * @param root The root folder.
     * @return The prefix: {@code ""} for the asset root, the root followed by {@code /} otherwise.
     * @throws IllegalArgumentException If the root is {@code null} or not a valid path.
     */
    private static String prefix(String root)
    {
        if (root == null)
        {
            throw new IllegalArgumentException(ERROR_ROOT + root);
        }
        if (root.isEmpty())
        {
            return root;
        }
        try
        {
            return new ResourceKey(root).path() + SEPARATOR;
        }
        catch (final IllegalArgumentException exception)
        {
            throw new IllegalArgumentException(ERROR_ROOT + root, exception);
        }
    }

    /** Asset manager of the application. */
    private final AssetManager assets;
    /** Root folder, {@code ""} for the asset root. */
    private final String root;
    /** Prefix of every asset path: the root and a separator, or nothing. */
    private final String prefix;

    /**
     * Creates a provider of the assets under a root folder.
     *
     * @param assets The asset manager of the application, from {@code context.getAssets()} (never {@code null}); the
     *            provider never closes it.
     * @param root The root folder in the assets, with the rules of a {@link ResourceKey} path (for example
     *            {@code game} or {@code game/data}, without a leading or trailing {@code /}), or {@code ""} for the
     *            asset root. A folder that does not exist gives a provider without resources.
     * @throws IllegalArgumentException If {@code assets} is {@code null}, or {@code root} is {@code null} or not a
     *             valid path.
     */
    public AssetProvider(AssetManager assets, String root)
    {
        super();

        if (assets == null)
        {
            throw new IllegalArgumentException(ERROR_ASSETS);
        }
        prefix = prefix(root);
        this.assets = assets;
        this.root = root;
    }

    /**
     * Returns the root folder.
     *
     * @return The root folder in the assets, {@code ""} for the asset root.
     */
    public String getRoot()
    {
        return root;
    }

    /**
     * Returns the asset path of a key.
     *
     * @param key The key.
     * @return The path under the asset root.
     */
    private String path(ResourceKey key)
    {
        return prefix + key.path();
    }

    /**
     * {@inheritDoc}
     *
     * <p>
     * The asset is opened and closed: a missing asset, a folder and a key that differs by case are not resources.
     * </p>
     *
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    @Override
    public boolean has(ResourceKey key)
    {
        checkKey(key);
        try
        {
            assets.open(path(key)).close();
            return true;
        }
        catch (final FileNotFoundException exception)
        {
            return false;
        }
        catch (final IOException exception)
        {
            // Present but unreadable: open reports it as inaccessible, not missing.
            return true;
        }
    }

    /**
     * {@inheritDoc}
     *
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    @Override
    public InputStream open(ResourceKey key)
    {
        checkKey(key);
        try
        {
            return assets.open(path(key));
        }
        catch (final FileNotFoundException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.MISSING, exception);
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
    }

    /**
     * {@inheritDoc}
     *
     * @return {@code false}: the assets are part of the application package.
     */
    @Override
    public boolean isWritable()
    {
        return false;
    }

    /**
     * Refuses writing: the assets are read-only.
     *
     * @param key The resource key.
     * @return Never returns.
     * @throws IllegalStateException Always.
     */
    @Override
    public OutputStream openWrite(ResourceKey key)
    {
        throw new IllegalStateException("Read-only provider of assets: " + root);
    }
}
