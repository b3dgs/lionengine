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

import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

/**
 * One origin of resources: filesystem, archive, memory, Android assets or an application stream (ADR-0005, ADR-0007,
 * ADR-0032, ADR-0189, REQ-RES-001, REQ-RES-002, REQ-SAVE-002).
 *
 * <p>
 * The application builds an ordered list of providers; the first provider that has a key wins. A provider is
 * read-only unless {@link #isWritable()} says otherwise: a read-only provider refuses {@link #openWrite(ResourceKey)},
 * {@link #list(String)} and {@link #delete(ResourceKey)} with {@link IllegalStateException}. The four default methods
 * are those of a read-only provider, which implements {@link #has(ResourceKey)} and {@link #open(ResourceKey)} alone; a
 * writable provider overrides the four together (ADR-0457).
 * </p>
 *
 * <p>
 * A writable provider replaces the content of a key whole when the stream of {@link #openWrite(ResourceKey)} is first
 * closed: a reader sees the previous content or the new one, never a mix, and a stream never closed changes nothing,
 * nor does a stream whose write or flush failed. It lists the keys stored directly in a folder and deletes a key.
 * Folders are not resources: they are named by the keys under them, and an emptied folder may stay.
 * </p>
 *
 * <p>
 * Threads: reading ({@link #has(ResourceKey)}, {@link #open(ResourceKey)}) and listing ({@link #list(String)}) are
 * thread-safe, because loading workers read through providers; writing ({@link #openWrite(ResourceKey)}) and deleting
 * ({@link #delete(ResourceKey)}) run on the runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public interface ResourceProvider
{
    /**
     * Tells whether this provider has the resource. Never throws for a missing key.
     *
     * @param key The resource key (never {@code null}).
     * @return {@code true} if {@link #open(ResourceKey)} would find the resource.
     */
    boolean has(ResourceKey key);

    /**
     * Opens the resource for reading.
     *
     * @param key The resource key (never {@code null}).
     * @return A new stream, owned and closed by the caller.
     * @throws ResourceException With reason {@link ResourceException.Reason#MISSING} if this provider does not have the
     *             key, or {@link ResourceException.Reason#INACCESSIBLE} if it cannot read it.
     */
    InputStream open(ResourceKey key);

    /**
     * Tells whether this provider accepts {@link #openWrite(ResourceKey)}, {@link #list(String)} and
     * {@link #delete(ResourceKey)}.
     *
     * @return {@code true} if the provider is writable; the default is {@code false}.
     */
    default boolean isWritable()
    {
        return false;
    }

    /**
     * Opens the resource for writing, creating or replacing it. Runtime thread only.
     *
     * <p>
     * The written content becomes readable through {@link #open(ResourceKey)} when the stream is first closed, and
     * replaces the previous content whole: a reader sees the previous content or the new one, never a mix, and a
     * stream never closed changes nothing. A second close has no effect. The stream commits what was written when it
     * is closed, so the caller encodes the whole content before it opens the stream. A failed write or flush commits
     * nothing: the close that follows it, as in a {@code try}-with-resources statement, has no effect. The default
     * refuses: only a writable provider writes.
     * </p>
     *
     * @param key The resource key (never {@code null}).
     * @return A new stream, owned and closed by the caller.
     * @throws IllegalArgumentException If the provider is writable and {@code key} is {@code null}.
     * @throws IllegalStateException If the provider is not writable (the default).
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} if it cannot be written.
     */
    default OutputStream openWrite(ResourceKey key)
    {
        throw new IllegalStateException("Read-only provider, nothing to write: " + key);
    }

    /**
     * Lists the keys of the resources stored directly in a folder of the key space. Thread-safe.
     *
     * <p>
     * The folder {@code saves} gives {@code saves/slot1.json}, never {@code saves/old/a.json} nor the folder
     * {@code saves/old}; {@code ""} is the root. The keys are sorted by path, in ascending {@link String#compareTo}
     * order. A folder that does not exist gives an empty list. The default refuses: only a writable provider lists.
     * </p>
     *
     * @param folder The folder: {@code ""} for the root, otherwise a path following the rules of {@link ResourceKey}
     *            (never {@code null}).
     * @return The keys, in a new list owned by the caller.
     * @throws IllegalArgumentException If the provider is writable and {@code folder} is {@code null} or not a valid
     *             path.
     * @throws IllegalStateException If the provider is not writable (the default).
     * @since 11.0.0
     */
    default List<ResourceKey> list(String folder)
    {
        throw new IllegalStateException("Read-only provider, nothing to list: " + folder);
    }

    /**
     * Deletes a resource. Runtime thread only.
     *
     * <p>
     * A folder emptied by the deletion may stay: folders are not resources. The default refuses: only a writable
     * provider deletes.
     * </p>
     *
     * @param key The resource key (never {@code null}).
     * @return {@code true} if the resource existed and was deleted, {@code false} if the provider did not have it.
     * @throws IllegalArgumentException If the provider is writable and {@code key} is {@code null}.
     * @throws IllegalStateException If the provider is not writable (the default).
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} if the resource cannot be
     *             deleted.
     * @since 11.0.0
     */
    default boolean delete(ResourceKey key)
    {
        throw new IllegalStateException("Read-only provider, nothing to delete: " + key);
    }
}
