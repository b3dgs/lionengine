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

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.platform.LifecycleListener;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveCodec;
import com.b3dgs.lionengine.resources.SaveDecoder;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * A file that a game keeps between two runs, its settings or its progress: read once at the start, held as a value,
 * written when it changed (ADR-0481, REQ-SAVE-005, REQ-SAVE-006).
 *
 * <p>
 * Read: the constructor reads the key of the {@link SaveStore}. A missing file, the first start of a game, gives the
 * defaults, logged as an information. A file that is unreadable, or refused by the codec (corrupt, of a newer version)
 * in both its copies gives the defaults with one warning, and a file read from its backup is logged: the game never
 * stops on it, and {@link #getLoad()} tells it what happened. A codec that reads each member with
 * {@code Parameter.readOr} loses only the bad member. The next save replaces a refused file; a document given a key for
 * it keeps its content there at the read
 * ({@link #SavedDocument(SaveStore, ResourceKey, SaveCodec, Object, Log, ResourceKey)}), and {@link #isRefusedKept()}
 * lets a game ask its player before it replaces the only copy.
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
    /** Information start: there is no file, as at the first start of a game. */
    static final String NO_FILE = "No file, defaults used: ";
    /** Warning start: a refused content is lost, another one being kept. */
    static final String NOT_KEPT = "Refused file not kept, an earlier one is there: ";
    /** Warning start: a refused content could not be written aside, the save that replaces the file tries again. */
    static final String NOT_COPIED = "Refused file not copied: ";
    /** Information start: the content kept aside by an earlier run cannot be read, it is taken as another one. */
    static final String KEPT_NOT_READ = "Kept file not read: ";
    /** Warning start: neither copy could be read. */
    static final String NOT_READ = "File not read, defaults used: ";
    /** Warning start: the file was read from its backup. */
    static final String FROM_BACKUP = "File read from its backup: ";
    /** Warning start: the file could not be written. */
    static final String NOT_SAVED = "File not saved: ";
    /** Name of the argument in the message of a check. */
    private static final String VALUE_NAME = "Value";

    /**
     * Checks the key of a file.
     *
     * @param key The key (never {@code null}).
     * @throws IllegalArgumentException If the key is the one of a backup.
     */
    private static void checkKey(ResourceKey key)
    {
        if (key.path().endsWith(SaveStore.BACKUP_SUFFIX))
        {
            throw new IllegalArgumentException("Key of a backup: " + key.path());
        }
    }

    /** The store of the file. */
    private final SaveStore store;
    /** The key of the file. */
    private final ResourceKey key;
    /** The codec of the file. */
    private final SaveCodec<T> codec;
    /** The log of the game. */
    private final Log log;
    /** The key that receives a refused content, {@code null} for none. */
    private final ResourceKey refusedKey;
    /** Which refused content stays when another one is already kept. */
    private final Keep keep;
    /** The content refused at the start and still to keep aside, {@code null} if none. */
    private byte[] refused;
    /** Whether the content refused at the start is kept aside. */
    private boolean refusedKept;
    /** What happened to the file at the read. */
    private Load load;
    /** The value. */
    private T value;
    /** The content as last read or written, to tell whether the value changed. */
    private byte[] saved;
    /** Whether the last write failed. */
    private boolean failed;
    /** The platform the document is attached to, {@code null} if none. */
    private Platform platform;

    /**
     * Reads the file of a store, or takes the defaults when it is missing, or refused, with a warning.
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
        this(store, key, codec, defaults, log, null);
    }

    /**
     * Reads the file of a store, as {@link #SavedDocument(SaveStore, ResourceKey, SaveCodec, Object, Log)}, and keeps
     * aside a content that the codec refuses, such as the one of a newer version of the game or one a player can
     * repair, so that the next save does not lose it.
     *
     * <p>
     * The refused content is written to its own key at once, by this constructor; the file itself is not written while
     * the value does not change. The first content kept stays ({@link Keep#FIRST}): when the key already holds another
     * one, by an earlier run, a warning tells it and the next save replaces the file. A content that cannot be written
     * aside is a warning too, and the save that replaces the file tries again before it does: while the content cannot
     * be written, the save fails and the file is not replaced. When the file and its backup are both refused, the
     * content of the file is the one kept. A file that cannot be read whole, or is longer than the read limit of the
     * store, has no content to keep.
     * </p>
     *
     * @param store The store of the game (never {@code null}).
     * @param key The key of the file, that nothing else writes (never {@code null}).
     * @param codec The codec of the file (never {@code null}).
     * @param defaults The value of a first start (never {@code null}).
     * @param log The log, receiving the warnings (never {@code null}).
     * @param refusedKey The key that receives a refused content, that nothing else writes, for example
     *            {@code settings-refused.json}; {@code null} to keep none.
     * @throws IllegalArgumentException If an argument other than {@code refusedKey} is {@code null}, a key is the one
     *             of a backup ({@link SaveStore#BACKUP_SUFFIX}), or both keys are the same.
     */
    public SavedDocument(SaveStore store,
                         ResourceKey key,
                         SaveCodec<T> codec,
                         T defaults,
                         Log log,
                         ResourceKey refusedKey)
    {
        this(store, key, codec, defaults, log, refusedKey, Keep.FIRST);
    }

    /**
     * Reads the file of a store and keeps aside a content that the codec refuses, as
     * {@link #SavedDocument(SaveStore, ResourceKey, SaveCodec, Object, Log, ResourceKey)}, with the choice of the
     * content that stays when an earlier run already kept another one.
     *
     * @param store The store of the game (never {@code null}).
     * @param key The key of the file, that nothing else writes (never {@code null}).
     * @param codec The codec of the file (never {@code null}).
     * @param defaults The value of a first start (never {@code null}).
     * @param log The log, receiving the warnings (never {@code null}).
     * @param refusedKey The key that receives a refused content, that nothing else writes; {@code null} to keep none.
     * @param keep The content that stays (never {@code null}).
     * @throws IllegalArgumentException If an argument other than {@code refusedKey} is {@code null}, a key is the one
     *             of a backup ({@link SaveStore#BACKUP_SUFFIX}), or both keys are the same.
     */
    public SavedDocument(SaveStore store,
                         ResourceKey key,
                         SaveCodec<T> codec,
                         T defaults,
                         Log log,
                         ResourceKey refusedKey,
                         Keep keep)
    {
        Checks.notNull(store, "Store");
        Checks.notNull(key, "Key");
        Checks.notNull(codec, "Codec");
        Checks.notNull(log, "Log");
        checkKey(key);
        Checks.notNull(defaults, VALUE_NAME);
        Checks.notNull(keep, "Keep");
        if (refusedKey != null)
        {
            checkKey(refusedKey);
            if (refusedKey.equals(key))
            {
                throw new IllegalArgumentException("Refused content kept in the file itself: " + key.path());
            }
        }
        this.store = store;
        this.key = key;
        this.codec = codec;
        this.log = log;
        this.refusedKey = refusedKey;
        this.keep = keep;
        value = read(defaults);
        copyRefused();
        saved = codec.encode(value);
    }

    /**
     * Reads the file, or gives the defaults, and remembers what happened and the content to keep aside.
     *
     * @param defaults The value of a file that is missing or cannot be read.
     * @return The value.
     */
    private T read(T defaults)
    {
        final Reader<T> reader = new Reader<>(codec);
        T read = defaults;
        try
        {
            read = store.read(key, reader);
            load = Load.READ;
            if (store.isLastReadFromBackup())
            {
                log.log(LogLevel.WARNING, FROM_BACKUP + key.path());
            }
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            load = toLoad(exception, reader.refusal);
            if (load != Load.MISSING)
            {
                log.log(LogLevel.WARNING, NOT_READ + key.path(), exception);
            }
            else if (!store.isOff())
            {
                log.log(LogLevel.INFO, NO_FILE + key.path());
            }
        }
        if (refusedKey != null)
        {
            refused = reader.refused;
        }
        return read;
    }

    /**
     * Tells what a failed read says of the file.
     *
     * @param failure The failure of the read: the one of the file, or of its backup when only the backup exists.
     * @param refusal The first failure of the codec, {@code null} if it was given no copy.
     * @return The state of the file.
     */
    private Load toLoad(RuntimeException failure, RuntimeException refusal)
    {
        final Load state;
        if (failure == refusal)
        {
            state = Load.REFUSED;
        }
        else if (failure instanceof final ResourceException error
                 && error.getReason() == ResourceException.Reason.MISSING
                 && error.getKey().equals(key))
        {
            state = Load.MISSING;
        }
        else
        {
            state = Load.UNREADABLE;
        }
        return state;
    }

    /**
     * Keeps aside the content refused at the start, if any, at once. A failure is logged and does not stop the game:
     * the save that replaces the file tries again.
     */
    private void copyRefused()
    {
        try
        {
            keepRefused();
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            log.log(LogLevel.WARNING, NOT_COPIED + refusedKey.path(), exception);
        }
    }

    /**
     * Keeps aside the content refused at the start, if it is still to keep. An earlier content kept there stays, or is
     * replaced, as the game chose.
     *
     * @throws ResourceException If it cannot be written: it is still to keep.
     */
    private void keepRefused()
    {
        if (refused != null)
        {
            final byte[] kept = readKept();
            final boolean same = Arrays.equals(kept, refused);
            final boolean replace = kept == null || keep == Keep.LATEST;
            if (!same && replace)
            {
                store.write(refusedKey, refused);
            }
            else if (!same)
            {
                log.log(LogLevel.WARNING, NOT_KEPT + refusedKey.path());
            }
            refusedKept = same || replace;
            refused = null;
        }
    }

    /**
     * Reads the content kept aside by an earlier run.
     *
     * @return The content, empty if it is there but cannot be read, {@code null} if there is none.
     */
    private byte[] readKept()
    {
        byte[] content;
        try
        {
            content = store.read(refusedKey, (copy, data) -> data);
        }
        catch (final ResourceException exception)
        {
            if (exception.getReason() == ResourceException.Reason.MISSING)
            {
                content = null;
            }
            else
            {
                log.log(LogLevel.INFO, KEPT_NOT_READ + refusedKey.path(), exception);
                content = new byte[0];
            }
        }
        return content;
    }

    /**
     * Tells what happened to the file when this document read it, once and for all: a save does not change it.
     *
     * @return The state of the file at the read (never {@code null}).
     */
    public Load getLoad()
    {
        return load;
    }

    /**
     * Tells whether the content of the file, refused at the read, has a copy under the key given for it, so that a
     * save that replaces the file loses nothing. Known from the construction; {@code false} may become {@code true} at
     * a save, which tries again a copy that failed.
     *
     * @return {@code true} if the refused content is there, copied now or by an earlier run; {@code false} if nothing
     *         was refused, no key was given, another content stays there ({@link Keep#FIRST}), the copy failed, or the
     *         file is {@link Load#UNREADABLE}, whose content is unknown.
     */
    public boolean isRefusedKept()
    {
        return refusedKept && load != Load.UNREADABLE;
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
        Checks.notNull(newValue, VALUE_NAME);
        value = newValue;
    }

    /**
     * Writes the file if the bytes of the value differ from those last read or written; nothing otherwise. A write
     * that fails is logged, once until a write succeeds, and the next call tries again. A save never stops the game,
     * whatever fails: the storage, a content longer than the read limit of the store, or the codec, which is code of
     * the game.
     *
     * @return {@code true} if the store holds the value, written now or before; {@code false} if the write failed, for
     *         a game that tells its player. With a store that is off the value is held until the game ends.
     */
    public boolean save()
    {
        try
        {
            final byte[] content = codec.encode(value);
            if (!Arrays.equals(content, saved))
            {
                keepRefused();
                store.write(key, content);
                saved = content;
            }
            failed = false;
        }
        // CHECKSTYLE IGNORE LINE: IllegalCatch
        catch (final RuntimeException exception)
        {
            if (!failed)
            {
                log.log(LogLevel.WARNING, NOT_SAVED + key.path(), exception);
            }
            failed = true;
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
        Checks.notNull(target, "Platform");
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
     * What happened to the file of a document when it was read.
     *
     * @since 11.0.0
     */
    public enum Load
    {
        /** The value is the one of the file, or of its backup. */
        READ,
        /** There is no file, as at the first start of a game or with a store that is off: the value is the defaults. */
        MISSING,
        /**
         * The codec refused the content, corrupt or of a newer version, and the backup gave no value either: the value
         * is the defaults.
         */
        REFUSED,
        /**
         * The file could not be read, for a failure of the storage or a content longer than the read limit of the
         * store, and the backup gave no value either: the value is the defaults, and the file may be whole.
         */
        UNREADABLE
    }

    /**
     * Which refused content stays under its key when an earlier run already kept another one.
     *
     * @since 11.0.0
     */
    public enum Keep
    {
        /** The first content kept stays, a later one is lost with a warning. */
        FIRST,
        /** The latest content replaces the one kept before. */
        LATEST
    }

    /**
     * Decodes the copies of the file, and remembers the first one refused.
     *
     * @param <T> The type of the value.
     */
    private static final class Reader<T> implements SaveDecoder<T>
    {
        /** The codec of the file. */
        private final SaveCodec<T> codec;
        /** The content of the first copy refused, {@code null} if none. */
        private byte[] refused;
        /** The failure of the first copy refused, {@code null} if none. */
        private RuntimeException refusal;

        /**
         * Creates the reader.
         *
         * @param codec The codec of the file.
         */
        Reader(SaveCodec<T> codec)
        {
            this.codec = codec;
        }

        /**
         * Decodes a copy of the file.
         *
         * @param copy The key of the copy.
         * @param data The content of the copy, that the codec may change.
         * @return The value (never {@code null}).
         * @throws IllegalStateException If the codec gave no value: the copy is then refused.
         */
        @Override
        public T decode(ResourceKey copy, byte[] data)
        {
            final byte[] content = data.clone();
            try
            {
                final T decoded = codec.decode(copy, data);
                if (decoded == null)
                {
                    throw new IllegalStateException("No value decoded: " + copy.path());
                }
                return decoded;
            }
            // CHECKSTYLE IGNORE LINE: IllegalCatch
            catch (final RuntimeException exception)
            {
                if (refusal == null)
                {
                    refused = content;
                    refusal = exception;
                }
                throw exception;
            }
        }
    }
}
