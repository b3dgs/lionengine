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

import java.util.Arrays;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.platform.LifecycleListener;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveCodec;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * A file that a game keeps between two runs, its settings or its progress: read once at the start, held as a value,
 * written when it changed (ADR-0481, REQ-SAVE-005, REQ-SAVE-006).
 *
 * <p>
 * Read: the constructor reads the key of the {@link SaveStore}. A file that is missing, unreadable, or refused by the
 * codec (corrupt, of a newer version) in both its copies gives the defaults with one warning, and a file read from its
 * backup is logged: the game never stops on it. A codec that reads each member with
 * {@code Parameter.readOr} loses only the bad member.
 * </p>
 *
 * <p>
 * Write: {@link #save()} encodes the value and writes it only when its bytes differ from those last read or written.
 * The game calls it at its checkpoints, when a page of options is left or a level ended, never per frame; the value may
 * be replaced ({@link #set(Object)}) or, when it is an object that the game changes in place, only saved. Once
 * attached to the platform ({@link #attach(Platform)}), the document also saves itself when the application goes to the
 * background, the last moment that Android gives a game for sure; the platform waits at most 200 ms for it there
 * (ADR-0147), which a file of some kilobytes does not take.
 * </p>
 *
 * <pre>
 * final SavedDocument&lt;Options&gt; options = new SavedDocument&lt;&gt;(store, KEY, codec, Options.DEFAULTS, log);
 * options.attach(platform);
 * ...
 * options.set(new Options(volume, language));
 * options.save();
 * </pre>
 *
 * <p>
 * A write that fails is logged once, not at each checkpoint, and tried again by the next save; {@link #save()} tells
 * it. A store that is off ({@link SaveStore#isOff()}) already told why: its missing file is not logged again.
 * </p>
 *
 * <p>
 * The document keeps references to the store, which it does not close, and to the platform while attached. Threads:
 * created on the thread that creates the platform, before the loop starts, or on the runtime thread; every other call
 * on the runtime thread.
 * </p>
 *
 * @param <T> The type of the value.
 * @since 11.0.0
 */
public final class SavedDocument<T> implements LifecycleListener
{
    /** Warning start: neither copy could be read. */
    static final String NOT_READ = "File not read, defaults used: ";
    /** Warning start: the file was read from its backup. */
    static final String FROM_BACKUP = "File read from its backup: ";
    /** Warning start: the file could not be written. */
    static final String NOT_SAVED = "File not saved: ";

    /**
     * Reads a file, or gives the defaults with a warning.
     *
     * @param <T> The type of the value.
     * @param store The store.
     * @param key The key of the file.
     * @param codec The codec of the file.
     * @param defaults The value of a file that cannot be read.
     * @param log The log.
     * @return The value.
     */
    private static <T> T load(SaveStore store, ResourceKey key, SaveCodec<T> codec, T defaults, Log log)
    {
        T value = defaults;
        try
        {
            value = store.read(key, (copy, data) -> decode(codec, copy, data));
            if (store.isLastReadFromBackup())
            {
                log.log(LogLevel.WARNING, FROM_BACKUP + key.path());
            }
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            if (!store.isOff() || !isMissing(exception))
            {
                log.log(LogLevel.WARNING, NOT_READ + key.path(), exception);
            }
        }
        return value;
    }

    /**
     * Decodes a copy of a file.
     *
     * @param <T> The type of the value.
     * @param codec The codec of the file.
     * @param copy The key of the copy.
     * @param data The content of the copy.
     * @return The value (never {@code null}).
     * @throws IllegalStateException If the codec gave no value: the copy is then refused.
     */
    private static <T> T decode(SaveCodec<T> codec, ResourceKey copy, byte[] data)
    {
        final T value = codec.decode(copy, data);
        if (value == null)
        {
            throw new IllegalStateException("No value decoded: " + copy.path());
        }
        return value;
    }

    /**
     * Tells whether a read failed because there is no file.
     *
     * @param exception The failure of the read.
     * @return {@code true} if the file is missing.
     */
    private static boolean isMissing(RuntimeException exception)
    {
        return exception instanceof final ResourceException error
               && error.getReason() == ResourceException.Reason.MISSING;
    }

    /** The store of the file. */
    private final SaveStore store;
    /** The key of the file. */
    private final ResourceKey key;
    /** The codec of the file. */
    private final SaveCodec<T> codec;
    /** The log of the game. */
    private final Log log;
    /** The value. */
    private T value;
    /** The content as last read or written, to tell whether the value changed. */
    private byte[] saved;
    /** Whether the last write failed. */
    private boolean failed;
    /** The platform the document is attached to, {@code null} if none. */
    private Platform platform;

    /**
     * Reads the file of a store, or takes the defaults when it is missing or refused, with a warning.
     *
     * @param store The store of the game (never {@code null}).
     * @param key The key of the file, that nothing else writes, for example {@code settings.json} (never
     *            {@code null}).
     * @param codec The codec of the file (never {@code null}).
     * @param defaults The value of a first start (never {@code null}); a codec that fills an object of the game may
     *            give that object back, and must then change nothing before it knows that it can read the file.
     * @param log The log, receiving the warnings (never {@code null}).
     * @throws IllegalArgumentException If an argument is {@code null}, or the key is the one of a backup
     *             ({@link SaveStore#BACKUP_SUFFIX}).
     */
    public SavedDocument(SaveStore store, ResourceKey key, SaveCodec<T> codec, T defaults, Log log)
    {
        if (store == null || key == null || codec == null || log == null)
        {
            throw new IllegalArgumentException("Store, key, codec and log must not be null");
        }
        if (key.path().endsWith(SaveStore.BACKUP_SUFFIX))
        {
            throw new IllegalArgumentException("Key of a backup: " + key.path());
        }
        checkValue(defaults);
        this.store = store;
        this.key = key;
        this.codec = codec;
        this.log = log;
        value = load(store, key, codec, defaults, log);
        saved = codec.encode(value);
    }

    /**
     * Returns the value: the one read, the defaults, or the last one set.
     *
     * @return The value (never {@code null}).
     */
    public T get()
    {
        return value;
    }

    /**
     * Replaces the value. Nothing is written: call {@link #save()} at the next checkpoint.
     *
     * @param newValue The value (never {@code null}).
     * @throws IllegalArgumentException If the value is {@code null}.
     */
    public void set(T newValue)
    {
        checkValue(newValue);
        value = newValue;
    }

    /**
     * Writes the file if the bytes of the value differ from those last read or written; nothing otherwise. A write
     * that fails is logged, once until a write succeeds, and the next call tries again.
     *
     * @return {@code true} if the store holds the value, written now or before; {@code false} if the write failed, for
     *         a game that tells its player. With a store that is off the value is held until the game ends.
     * @throws IllegalArgumentException If the content is longer than the read limit of the store.
     */
    public boolean save()
    {
        final byte[] content = codec.encode(value);
        if (!Arrays.equals(content, saved))
        {
            try
            {
                store.write(key, content);
                saved = content;
                failed = false;
            }
            catch (final ResourceException exception)
            {
                if (!failed)
                {
                    log.log(LogLevel.WARNING, NOT_SAVED + key.path(), exception);
                }
                failed = true;
            }
        }
        else
        {
            failed = false;
        }
        return !failed;
    }

    /**
     * Saves the document from now on when the application goes to the background, until {@link #detach()}.
     *
     * @param target The platform of the game (never {@code null}).
     * @throws IllegalArgumentException If the platform is {@code null}.
     * @throws IllegalStateException If the document is already attached.
     */
    public void attach(Platform target)
    {
        if (target == null)
        {
            throw new IllegalArgumentException("Platform must not be null");
        }
        if (platform != null)
        {
            throw new IllegalStateException("Document already attached: " + key.path());
        }
        target.addLifecycleListener(this);
        platform = target;
    }

    /**
     * Stops saving the document when the application goes to the background; nothing is written now. No effect if not
     * attached.
     */
    public void detach()
    {
        if (platform != null)
        {
            platform.removeLifecycleListener(this);
            platform = null;
        }
    }

    /**
     * Saves the document when the application goes to the background; nothing when it comes back.
     *
     * @param foreground {@code false} when the application went to the background, {@code true} when it came back.
     */
    @Override
    public void onForegroundChanged(boolean foreground)
    {
        if (!foreground)
        {
            save();
        }
    }

    /**
     * Checks a value.
     *
     * @param checked The value.
     * @throws IllegalArgumentException If the value is {@code null}.
     */
    private static void checkValue(Object checked)
    {
        if (checked == null)
        {
            throw new IllegalArgumentException("Value must not be null");
        }
    }
}
