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
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;

/**
 * The saves of a game, kept in one writable provider: whole writes with a backup copy, reads with a fallback to the
 * backup, slots listed and deleted (ADR-0007, ADR-0032, ADR-0189, REQ-SAVE-005).
 *
 * <p>
 * The store alone reads and writes its provider, so that a packaged file of the same key in another provider never
 * shadows a save; the same provider may also be one of the providers of the game's {@link Resources}. It deals in
 * bytes: the game encodes a save before {@link #write(ResourceKey, byte[])} (with the JSON writer of {@code core}) and
 * decodes it in the {@link SaveDecoder} of {@link #read(ResourceKey, SaveDecoder)} (with its JSON reader).
 * </p>
 *
 * <p>
 * Folder: {@link #openOrOff(String, Log)} and {@link #openOrOff(File, Log)} give a store on every machine. When the
 * folder of the saves cannot be created or written, one warning tells why and saving is off: the store keeps its saves
 * in memory until the game ends, so the game runs the same code, finds no save at its start and takes its defaults, and
 * {@link #isOff()} lets it tell the player (ADR-0481).
 * </p>
 *
 * <p>
 * Backup: each key has a backup key, its path followed by {@link #BACKUP_SUFFIX}. A write first copies the current
 * content of the key, when there is one, to its backup, then writes the new content to the key, each a whole write,
 * so that after a stop at any point the key or its backup holds a complete earlier content. A read falls back to the
 * backup when the key is missing, unreadable, longer than the read limit or refused by the decoder, and
 * {@link #isLastReadFromBackup()} then tells it; the key itself is replaced by the next write only, which leaves the
 * backup as it is, since the content it would copy is the one the read refused (ADR-0457). A key ending with
 * {@link #BACKUP_SUFFIX} is refused by every method.
 * </p>
 *
 * <p>
 * Read limit: each copy is read whole, at most {@link #DEFAULT_READ_LIMIT} bytes unless set otherwise at construction
 * or by {@link #openOrOff(File, Log, int)};
 * a longer copy is unreadable, and a longer content is refused by {@link #write(ResourceKey, byte[])}, so that every
 * content written can be read back.
 * </p>
 *
 * <p>
 * Threads: every call runs on the runtime thread, synchronously (ADR-0032). A game saves at its checkpoints (an options
 * menu closed, a level ended, a slot chosen) and when the application goes to the background; on Android the platform
 * waits at most 200 ms for that delivery (ADR-0147), which bounds the time a save may take there. A store keeps no
 * resource open between two calls; it allocates per call (streams, arrays, lists) and is never called per frame.
 * </p>
 *
 * @since 11.0.0
 */
public final class SaveStore
{
    /** Suffix of the backup key of a save; a key ending with it is refused. */
    public static final String BACKUP_SUFFIX = ".bak";
    /** Default read limit of a copy, in bytes (1 MiB). */
    public static final int DEFAULT_READ_LIMIT = 1024 * 1024;
    /** Largest read limit of a copy, in bytes (16 MiB). */
    public static final int MAX_READ_LIMIT = 16 * 1024 * 1024;

    /** Current segment, never the name of a save. */
    private static final String CURRENT = ".";
    /** Parent segment, never the name of a save. */
    private static final String PARENT = "..";
    /** Warning of a store whose folder cannot be used. */
    private static final String SAVE_OFF = "No folder to save in: saving is off, the saves are lost when the game ends";

    /**
     * Opens the store of the per-user data folder of a game id on the desktop, created when missing
     * ({@link FileStorageProvider#forUserData(String)}), or gives a store that is off ({@link #isOff()}) when the
     * folder cannot be created or written, so that a game runs the same code without a place to save (ADR-0481).
     *
     * @param gameId The game id, such as {@code my-game}.
     * @param log The log, receiving one warning with the cause when saving is off (never {@code null}).
     * @return The store, with the default read limit ({@link #DEFAULT_READ_LIMIT}).
     * @throws IllegalArgumentException If {@code gameId} is {@code null} or not a valid game id, or {@code log} is
     *             {@code null}.
     */
    public static SaveStore openOrOff(String gameId, Log log)
    {
        return openOrOff(gameId, log, DEFAULT_READ_LIMIT);
    }

    /**
     * Opens the store of the per-user data folder of a game id on the desktop, as {@link #openOrOff(String, Log)}, for
     * saves that may be longer than the default read limit.
     *
     * @param gameId The game id, such as {@code my-game}.
     * @param log The log, receiving one warning with the cause when saving is off (never {@code null}).
     * @param readLimit The largest size of a copy, in bytes, from 1 to {@link #MAX_READ_LIMIT}.
     * @return The store, off or not, with this read limit.
     * @throws IllegalArgumentException If {@code gameId} is {@code null} or not a valid game id, {@code log} is
     *             {@code null}, or {@code readLimit} is out of range.
     */
    public static SaveStore openOrOff(String gameId, Log log, int readLimit)
    {
        return openOrOff(FileStorageProvider.getUserDataFolder(gameId), log, readLimit);
    }

    /**
     * Opens the store of a folder, created with its parents when missing, or gives a store that is off
     * ({@link #isOff()}) when it cannot be created or written (ADR-0481). On Android the folder is
     * {@code context.getFilesDir()}.
     *
     * <p>
     * A temporary file is written in the folder and deleted, to know at the start of the game rather than at its first
     * save.
     * </p>
     *
     * @param folder The folder of the saves; {@code null}, as Android gives while its storage is not available, is a
     *            folder that cannot be used.
     * @param log The log, receiving one warning with the cause when saving is off (never {@code null}).
     * @return The store, with the default read limit ({@link #DEFAULT_READ_LIMIT}).
     * @throws IllegalArgumentException If {@code log} is {@code null}.
     */
    public static SaveStore openOrOff(File folder, Log log)
    {
        return openOrOff(folder, log, DEFAULT_READ_LIMIT);
    }

    /**
     * Opens the store of a folder, as {@link #openOrOff(File, Log)}, for saves that may be longer than the default read
     * limit.
     *
     * @param folder The folder of the saves; {@code null} is a folder that cannot be used.
     * @param log The log, receiving one warning with the cause when saving is off (never {@code null}).
     * @param readLimit The largest size of a copy, in bytes, from 1 to {@link #MAX_READ_LIMIT}.
     * @return The store, off or not, with this read limit.
     * @throws IllegalArgumentException If {@code log} is {@code null} or {@code readLimit} is out of range; the folder
     *             is then not created.
     */
    public static SaveStore openOrOff(File folder, Log log, int readLimit)
    {
        Checks.notNull(log, "Log");
        checkReadLimit(readLimit);
        SaveStore store;
        try
        {
            final FileStorageProvider provider = new FileStorageProvider(folder);
            provider.checkWritable();
            store = new SaveStore(provider, readLimit);
        }
        catch (final IllegalArgumentException | IOException exception)
        {
            log.log(LogLevel.WARNING, SAVE_OFF, exception);
            store = createOff(readLimit);
        }
        return store;
    }

    /**
     * Creates a store that is off ({@link #isOff()}): the saves stay in memory and are lost when the game ends. For the
     * storage of a platform that is no folder and cannot be used, such as the one of a browser (ADR-0545); a folder has
     * {@link #openOrOff(File, Log, int)}, which writes the warning too.
     *
     * @param readLimit The largest size of a copy, in bytes, from 1 to {@link #MAX_READ_LIMIT}.
     * @return The store, off, with this read limit.
     * @throws IllegalArgumentException If {@code readLimit} is out of range.
     */
    public static SaveStore createOff(int readLimit)
    {
        return new SaveStore(new MemoryProvider(), readLimit, true);
    }

    /**
     * Checks the key of a save: not {@code null}, not a backup key.
     *
     * @param key The key.
     * @throws IllegalArgumentException If the key is {@code null} or ends with {@link #BACKUP_SUFFIX}.
     */
    private static void checkKey(ResourceKey key)
    {
        Checks.notNull(key, "Key");
        if (key.path().endsWith(BACKUP_SUFFIX))
        {
            throw new IllegalArgumentException("Key of a backup: " + key.path());
        }
    }

    /**
     * Checks a read limit.
     *
     * @param readLimit The largest size of a copy, in bytes.
     * @throws IllegalArgumentException If the limit is not from 1 to {@link #MAX_READ_LIMIT}.
     */
    private static void checkReadLimit(int readLimit)
    {
        if (readLimit < 1 || readLimit > MAX_READ_LIMIT)
        {
            throw new IllegalArgumentException("Read limit out of range: " + readLimit);
        }
    }

    /**
     * Returns the backup key of a save.
     *
     * @param key The key of the save.
     * @return The backup key.
     */
    private static ResourceKey toBackup(ResourceKey key)
    {
        return new ResourceKey(key.path() + BACKUP_SUFFIX);
    }

    /**
     * Returns the path of the save of a backup path, when it can be the key of a save.
     *
     * @param backup The path of a backup key.
     * @return The path of its save, {@code null} if it cannot be the key of a save: an empty, {@code .} or {@code ..}
     *         last segment, or itself a backup key.
     */
    private static String toSave(String backup)
    {
        final String save = backup.substring(0, backup.length() - BACKUP_SUFFIX.length());
        final String name = save.substring(save.lastIndexOf(KeySpace.SEPARATOR) + 1);
        final boolean dots = CURRENT.equals(name) || PARENT.equals(name);
        if (name.isEmpty() || dots || save.endsWith(BACKUP_SUFFIX))
        {
            return null;
        }
        return save;
    }

    /** Provider of the saves, writable. */
    private final ResourceProvider provider;
    /** Access to the provider alone, for the whole reads. */
    private final Resources resources;
    /** Read limit of a copy, in bytes. */
    private final int readLimit;
    /** {@code true} if the saves are lost when the game ends, their folder being unusable. */
    private final boolean off;
    /** Keys whose content was refused by their last read: the next write never copies it over their backup. */
    private final Set<ResourceKey> refused = new HashSet<>();
    /** {@code true} if the last read returned the content of the backup. */
    private boolean lastReadFromBackup;

    /**
     * Creates a store over a writable provider, with the default read limit ({@link #DEFAULT_READ_LIMIT}).
     *
     * @param provider The provider of the saves, read and written by this store alone.
     * @throws IllegalArgumentException If {@code provider} is {@code null} or not writable.
     */
    public SaveStore(ResourceProvider provider)
    {
        this(provider, DEFAULT_READ_LIMIT);
    }

    /**
     * Creates a store over a writable provider.
     *
     * @param provider The provider of the saves, read and written by this store alone.
     * @param readLimit The largest size of a copy, in bytes, from 1 to {@link #MAX_READ_LIMIT}.
     * @throws IllegalArgumentException If {@code provider} is {@code null} or not writable, or if {@code readLimit} is
     *             out of range.
     */
    public SaveStore(ResourceProvider provider, int readLimit)
    {
        this(provider, readLimit, false);
    }

    /**
     * Creates a store over a writable provider.
     *
     * @param provider The provider of the saves.
     * @param readLimit The largest size of a copy, in bytes.
     * @param off {@code true} if the provider stands for a folder that cannot be used.
     * @throws IllegalArgumentException If {@code provider} is {@code null} or not writable, or if {@code readLimit} is
     *             out of range.
     */
    private SaveStore(ResourceProvider provider, int readLimit, boolean off)
    {
        if (provider == null || !provider.isWritable())
        {
            throw new IllegalArgumentException("Provider must be writable: " + provider);
        }
        checkReadLimit(readLimit);
        this.provider = provider;
        resources = new Resources(provider);
        this.readLimit = readLimit;
        this.off = off;
    }

    /**
     * Writes a save whole: the current content of the key, when there is one, is first copied to its backup, then the
     * new content replaces the key. Runtime thread only.
     *
     * <p>
     * After a stop at any point, the key or its backup holds a complete earlier content. When the last
     * {@link #read(ResourceKey, SaveDecoder)} of the key by this store refused its content (unreadable, longer than the
     * read limit or refused by the decoder), that content is not copied: the backup stays as it is and the new content
     * replaces the key (ADR-0457). Without such a read, a current content that cannot be read whole within the read
     * limit stops the write before anything is written; reading or deleting the key lets it be written again.
     * </p>
     *
     * @param key The key of the save, for example {@code saves/slot1.json}.
     * @param data The whole content, at most the read limit; read during the call only, not kept.
     * @throws IllegalArgumentException If {@code key} is {@code null} or ends with {@link #BACKUP_SUFFIX}, or if
     *             {@code data} is {@code null} or longer than the read limit; nothing is written.
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} and the key that failed, if
     *             the current content must be copied and cannot be read whole within the read limit, or a copy cannot
     *             be written: the key then keeps its content.
     */
    public void write(ResourceKey key, byte[] data)
    {
        checkKey(key);
        Checks.notNull(data, "Data");
        if (data.length > readLimit)
        {
            throw new IllegalArgumentException("Data longer than the read limit of " + readLimit + " bytes: "
                                               + data.length);
        }
        if (!refused.contains(key) && provider.has(key))
        {
            writeWhole(toBackup(key), readWhole(key));
        }
        writeWhole(key, data);
        refused.remove(key);
    }

    /**
     * Reads a save: the key, or its backup when the key is missing, unreadable, longer than the read limit or refused
     * by the decoder. Runtime thread only.
     *
     * <p>
     * Each copy is read whole and handed to the decoder; the value of the first copy decoded is returned, and
     * {@link #isLastReadFromBackup()} tells whether it is the backup. A read from the backup does not write the key:
     * the next {@link #write(ResourceKey, byte[])} does, without copying the refused content over the backup.
     * </p>
     *
     * @param <T> The type of the decoded value.
     * @param key The key of the save.
     * @param decoder The decoder of the game, given the key read and its whole content.
     * @return The value decoded from the key, or from its backup.
     * @throws IllegalArgumentException If {@code key} is {@code null} or ends with {@link #BACKUP_SUFFIX}, or if
     *             {@code decoder} is {@code null}.
     * @throws ResourceException With reason {@link ResourceException.Reason#MISSING} and the key if neither the key nor
     *             its backup exists; when a copy exists and none is decoded, the failure of the key is thrown again
     *             (or of the backup when only the backup exists), the failure of the other copy added as suppressed:
     *             {@link ResourceException.Reason#INACCESSIBLE} for a copy unreadable or longer than the read limit,
     *             otherwise the exception of the decoder itself, such as the definition exception of a corrupt JSON
     *             save (corrupt content is a decoding error of the game, ADR-0007).
     */
    public <T> T read(ResourceKey key, SaveDecoder<T> decoder)
    {
        checkKey(key);
        Checks.notNull(decoder, "Decoder");
        lastReadFromBackup = false;
        refused.remove(key);
        RuntimeException failure = null;
        if (provider.has(key))
        {
            try
            {
                return decoder.decode(key, readWhole(key));
            }
            // CHECKSTYLE IGNORE LINE: IllegalCatch
            catch (final RuntimeException exception)
            {
                failure = exception;
                refused.add(key);
            }
        }
        final ResourceKey backup = toBackup(key);
        if (provider.has(backup))
        {
            try
            {
                final T value = decoder.decode(backup, readWhole(backup));
                lastReadFromBackup = true;
                return value;
            }
            // CHECKSTYLE IGNORE LINE: IllegalCatch
            catch (final RuntimeException exception)
            {
                failure = combine(failure, exception);
            }
        }
        if (failure == null)
        {
            throw new ResourceException(key, ResourceException.Reason.MISSING, null);
        }
        throw failure;
    }

    /**
     * Tells whether the last {@link #read(ResourceKey, SaveDecoder)} returned the content of the backup, the key being
     * missing, unreadable, too long or refused by the decoder. A game may tell the player, or write the save again.
     *
     * @return {@code true} if the last read returned the backup; {@code false} if it returned the key, failed, or if
     *         nothing was read yet.
     */
    public boolean isLastReadFromBackup()
    {
        return lastReadFromBackup;
    }

    /**
     * Tells whether saving is off: {@link #openOrOff(File, Log)} found no folder it could use, and what this store
     * keeps is lost when the game ends. A game may show it, "saving is off", in its menu. A folder that stops
     * accepting files later does not turn it on: {@link #write(ResourceKey, byte[])} throws.
     *
     * @return {@code true} if saving is off, {@code false} for a store over a provider of the game.
     */
    public boolean isOff()
    {
        return off;
    }

    /**
     * Lists the saves stored directly in a folder: the keys of the provider without the backup keys, plus the key of
     * a backup whose key is missing (it can be read), sorted by path in ascending {@link String#compareTo} order.
     * Runtime thread only.
     *
     * @param folder The folder: {@code ""} for the root, otherwise a path following the rules of {@link ResourceKey}.
     * @return The keys of the saves, in a new list owned by the caller; empty if the folder does not exist.
     * @throws IllegalArgumentException If {@code folder} is {@code null} or not a valid path.
     */
    public List<ResourceKey> list(String folder)
    {
        Checks.notNull(folder, "Folder");
        final List<ResourceKey> stored = provider.list(folder);
        final Set<String> paths = new HashSet<>();
        for (int i = 0; i < stored.size(); i++)
        {
            paths.add(stored.get(i).path());
        }
        final List<ResourceKey> saves = new ArrayList<>(stored.size());
        for (int i = 0; i < stored.size(); i++)
        {
            final ResourceKey key = stored.get(i);
            final String path = key.path();
            if (!path.endsWith(BACKUP_SUFFIX))
            {
                saves.add(key);
            }
            else
            {
                addLostSave(saves, paths, path);
            }
        }
        saves.sort(null);
        return saves;
    }

    /**
     * Deletes a save and its backup: the backup first, so that a stop between the two leaves the newest copy.
     * Runtime thread only.
     *
     * @param key The key of the save.
     * @return {@code true} if the key or its backup existed and was deleted.
     * @throws IllegalArgumentException If {@code key} is {@code null} or ends with {@link #BACKUP_SUFFIX}.
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} and the key that failed, if a
     *             copy cannot be deleted.
     */
    public boolean delete(ResourceKey key)
    {
        checkKey(key);
        final boolean backup = provider.delete(toBackup(key));
        final boolean save = provider.delete(key);
        refused.remove(key);
        return save || backup;
    }

    /**
     * Reads a copy whole, within the read limit.
     *
     * @param key The key of the copy.
     * @return The content, a new array.
     * @throws ResourceException With reason {@link ResourceException.Reason#MISSING} if the copy does not exist, or
     *             {@link ResourceException.Reason#INACCESSIBLE} if it cannot be read or is longer than the read limit.
     */
    private byte[] readWhole(ResourceKey key)
    {
        final byte[] data = resources.readBytes(key, readLimit);
        if (data.length > readLimit)
        {
            throw new ResourceException(key,
                                        ResourceException.Reason.INACCESSIBLE,
                                        new IOException("Longer than the read limit of " + readLimit + " bytes"));
        }
        return data;
    }

    /**
     * Writes a copy whole, through one stream closed at once.
     *
     * @param key The key of the copy.
     * @param data The content.
     * @throws ResourceException With reason {@link ResourceException.Reason#INACCESSIBLE} if it cannot be written.
     */
    private void writeWhole(ResourceKey key, byte[] data)
    {
        try (OutputStream output = provider.openWrite(key))
        {
            output.write(data);
        }
        catch (final IOException exception)
        {
            throw new ResourceException(key, ResourceException.Reason.INACCESSIBLE, exception);
        }
    }

    /**
     * Adds the save of a backup to a list when its key is missing and the backup can be read through it.
     *
     * @param saves The listed saves.
     * @param paths The paths stored in the folder.
     * @param backup The path of the backup.
     */
    private static void addLostSave(List<ResourceKey> saves, Set<String> paths, String backup)
    {
        final String save = toSave(backup);
        if (save != null && !paths.contains(save))
        {
            saves.add(new ResourceKey(save));
        }
    }

    /**
     * Combines the failure of a copy with the failure of the key, if any.
     *
     * @param key The failure of the key, {@code null} if it was missing.
     * @param backup The failure of the backup.
     * @return The failure of the key with the failure of the backup added as suppressed, or the failure of the backup
     *         when the key was missing.
     */
    private static RuntimeException combine(RuntimeException key, RuntimeException backup)
    {
        if (key == null)
        {
            return backup;
        }
        if (key != backup)
        {
            key.addSuppressed(backup);
        }
        return key;
    }
}
