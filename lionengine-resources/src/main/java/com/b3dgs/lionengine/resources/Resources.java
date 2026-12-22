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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;

/**
 * Access to the game data by resource key, through an ordered list of providers (ADR-0005, ADR-0007, ADR-0032,
 * ADR-0189, REQ-RES-001, REQ-RES-003, REQ-RES-006, REQ-SAVE-002).
 *
 * <p>
 * The application builds it once with its providers, in lookup order: a key is looked up in each provider in turn and
 * the first one that has it wins, so a provider placed first (a mod folder, downloaded content) overrides the ones
 * after it (the base data). Content is never merged. When the provider that has a key cannot read it, the error is
 * reported: the lookup does not fall back to the next provider.
 * </p>
 *
 * <p>
 * Writing, listing and deleting go to the first writable provider. Every opened stream belongs to the caller, who
 * closes it. Threads: {@link #exists(ResourceKey)}, {@link #open(ResourceKey)} and {@link #list(String)} are
 * thread-safe, because loading workers read through them; {@link #openWrite(ResourceKey)} and
 * {@link #delete(ResourceKey)} run on the runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public final class Resources
{
    /** Size of the read buffer of {@link #readBytes(ResourceKey, int)}, in bytes. */
    private static final int BUFFER_SIZE = 4096;

    /** Providers, in lookup order. */
    private final ResourceProvider[] providers;

    /**
     * Creates the access to the game data.
     *
     * @param providers The providers, in lookup order: the first one that has a key wins. The array is copied.
     * @throws IllegalArgumentException If {@code providers} or one of them is {@code null}.
     */
    public Resources(ResourceProvider... providers)
    {
        if (providers == null)
        {
            throw new IllegalArgumentException("Providers must not be null");
        }
        this.providers = providers.clone();
        for (final ResourceProvider provider : this.providers)
        {
            if (provider == null)
            {
                throw new IllegalArgumentException("Provider must not be null");
            }
        }
    }

    /**
     * Tells whether a provider has the resource. Never throws for a missing key.
     *
     * @param key The resource key.
     * @return {@code true} if {@link #open(ResourceKey)} would find the resource.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     */
    public boolean exists(ResourceKey key)
    {
        KeySpace.checkKey(key);
        for (final ResourceProvider provider : providers)
        {
            if (provider.has(key))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Opens a resource for reading from the first provider that has it.
     *
     * @param key The resource key.
     * @return A new stream, owned and closed by the caller.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     * @throws ResourceException With reason {@link ResourceException.Reason#MISSING} if no provider has the key, or
     *             {@link ResourceException.Reason#INACCESSIBLE} if the provider that has it cannot read it.
     */
    public InputStream open(ResourceKey key)
    {
        KeySpace.checkKey(key);
        for (final ResourceProvider provider : providers)
        {
            if (provider.has(key))
            {
                return provider.open(key);
            }
        }
        throw new ResourceException(key, ResourceException.Reason.MISSING, null);
    }

    /**
     * Reads a whole resource from the first provider that has it, at most one byte more than a limit, and closes its
     * stream (ADR-0163).
     *
     * <p>
     * A resource of at most {@code limit} bytes is returned whole. A longer resource is cut after {@code limit + 1}
     * bytes, so that the returned array is longer than the limit and the caller refuses it with the error of its own
     * format (a content error is not a resource error); nothing beyond that byte is read. Thread-safe, like
     * {@link #open(ResourceKey)}.
     * </p>
     *
     * @param key The resource key (never {@code null}).
     * @param limit The largest accepted size of the resource, in bytes (zero or positive).
     * @return The bytes read, a new array owned by the caller: the whole resource, or its first {@code limit + 1}
     *         bytes when it is longer than the limit.
     * @throws IllegalArgumentException If {@code key} is {@code null} or {@code limit} is negative.
     * @throws ResourceException With reason {@link ResourceException.Reason#MISSING} if no provider has the key, or
     *             {@link ResourceException.Reason#INACCESSIBLE} if the provider that has it cannot read it.
     * @since 11.0.0
     */
    public byte[] readBytes(ResourceKey key, int limit)
    {
        KeySpace.checkKey(key);
        if (limit < 0)
        {
            throw new IllegalArgumentException("Limit must not be negative: " + limit);
        }
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        final byte[] buffer = new byte[BUFFER_SIZE];
        try (InputStream input = open(key))
        {
            long remaining = limit + 1L;
            while (remaining > 0L)
            {
                final int count = input.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                if (count < 0)
                {
                    break;
                }
                output.write(buffer, 0, count);
                remaining -= count;
            }
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
        return output.toByteArray();
    }

    /**
     * Reads a whole JSON file from the first provider that has it, up to the document limit of the reader, and closes
     * its stream (REQ-DEF-001, ADR-0163, ADR-0457).
     *
     * <p>
     * A file larger than {@link JsonReader#getMaxDocumentSize()} is refused by the reader as any other content error.
     * The path of the key names the file in the messages of every {@link DefinitionException}. Thread-safe, like
     * {@link #open(ResourceKey)}.
     * </p>
     *
     * @param key The resource key of the file (never {@code null}).
     * @param reader The JSON reader, with its limits (never {@code null}).
     * @return The JSON value of the file.
     * @throws IllegalArgumentException If an argument is {@code null}.
     * @throws ResourceException With reason {@link ResourceException.Reason#MISSING} if no provider has the key, or
     *             {@link ResourceException.Reason#INACCESSIBLE} if the provider that has it cannot read it.
     * @throws DefinitionException If the file is larger than the document limit of the reader or is not valid JSON.
     * @since 11.0.0
     */
    public JsonValue readJson(ResourceKey key, JsonReader reader)
    {
        KeySpace.checkKey(key);
        if (reader == null)
        {
            throw new IllegalArgumentException("Reader must not be null");
        }
        return reader.read(readBytes(key, reader.getMaxDocumentSize()), key.path());
    }

    /**
     * Tells whether a provider accepts writing.
     *
     * @return {@code true} if at least one provider is writable.
     */
    public boolean isWritable()
    {
        for (final ResourceProvider provider : providers)
        {
            if (provider.isWritable())
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Opens a resource for writing in the first writable provider, creating or replacing it. Runtime thread only.
     *
     * <p>
     * The written content is visible to readers of that provider once the stream is closed. A provider placed before
     * the writable one and having the same key still wins for reading.
     * </p>
     *
     * @param key The resource key.
     * @return A new stream, owned and closed by the caller.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     * @throws IllegalStateException If no provider is writable.
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} if the writable provider
     *             cannot write the resource.
     */
    public OutputStream openWrite(ResourceKey key)
    {
        KeySpace.checkKey(key);
        return getWritable(key.path()).openWrite(key);
    }

    /**
     * Lists the keys of the resources stored directly in a folder of the first writable provider, sorted by path
     * (ADR-0189). Thread-safe.
     *
     * <p>
     * Only that provider is listed: the other providers, before or after it, are not. See
     * {@link ResourceProvider#list(String)}.
     * </p>
     *
     * @param folder The folder: {@code ""} for the root, otherwise a path following the rules of {@link ResourceKey}.
     * @return The keys, in a new list owned by the caller; empty if the folder does not exist.
     * @throws IllegalArgumentException If {@code folder} is {@code null} or not a valid path.
     * @throws IllegalStateException If no provider is writable.
     * @since 11.0.0
     */
    public List<ResourceKey> list(String folder)
    {
        if (folder == null)
        {
            throw new IllegalArgumentException("Folder must not be null");
        }
        return getWritable(folder).list(folder);
    }

    /**
     * Deletes a resource from the first writable provider (ADR-0189). Runtime thread only.
     *
     * <p>
     * A provider placed before the writable one and having the same key keeps it: only the writable provider changes.
     * </p>
     *
     * @param key The resource key.
     * @return {@code true} if the writable provider had the resource and deleted it, {@code false} otherwise.
     * @throws IllegalArgumentException If {@code key} is {@code null}.
     * @throws IllegalStateException If no provider is writable.
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} if the writable provider
     *             cannot delete the resource.
     * @since 11.0.0
     */
    public boolean delete(ResourceKey key)
    {
        KeySpace.checkKey(key);
        return getWritable(key.path()).delete(key);
    }

    /**
     * Returns the first writable provider.
     *
     * @param path The path written, listed or deleted, for the error message.
     * @return The first writable provider.
     * @throws IllegalStateException If no provider is writable.
     */
    private ResourceProvider getWritable(String path)
    {
        for (final ResourceProvider provider : providers)
        {
            if (provider.isWritable())
            {
                return provider;
            }
        }
        throw new IllegalStateException("No writable provider for: " + path);
    }
}
