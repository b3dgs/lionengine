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
package com.b3dgs.lionengine.examples.resources;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.platform.LifecycleListener;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Saves a game when the application goes to the background, as the showcase games do for their settings (REQ-SAVE-006,
 * REQ-SAVE-007, ADR-0147, ADR-0193).
 *
 * <p>
 * The game reads its progress once at the start, through a {@link SaveStore}: a missing, unreadable or newer file
 * gives the defaults with a warning, and the game never stops on it. It registers itself as a {@link
 * LifecycleListener} of the {@link Platform} in a static factory ({@link #attach(Platform, SaveStore, Log)}), so that
 * nothing leaks {@code this} from a constructor. When the platform tells, on the runtime thread, that the application
 * went to the background, the game saves its progress if it changed since the last save: on Android the platform waits
 * at most 200 ms for that delivery before it parks the loop, and a save of a few kilobytes takes a few milliseconds. A
 * save that fails is logged and tried again at the next background. Nothing is saved during play, where the progress
 * is only changed in memory, and nothing when it did not change. Runtime thread only; headless.
 * </p>
 *
 * @since 11.0.0
 */
public final class SaveOnBackgroundExample implements LifecycleListener
{
    /** Key of the progress. */
    public static final ResourceKey PROGRESS_KEY = new ResourceKey("progress.json");
    /** Kind of the progress document. */
    public static final String FORMAT = "example.progress";
    /** Newest version of the document. */
    public static final int VERSION = 1;

    /** Message of a file that could not be read. */
    private static final String NOT_READ = "Progress not read, defaults used:";
    /** Message of a file that could not be written. */
    private static final String NOT_SAVED = "Progress not saved:";

    /**
     * Creates the game, reads its progress and registers it for the lifecycle events of the platform.
     *
     * @param platform The platform of the game.
     * @param store The store of the saves, read and written by the game alone.
     * @param log The log of the game, given the warnings.
     * @return The game, whose progress is the one of the last save or the defaults.
     */
    public static SaveOnBackgroundExample attach(Platform platform, SaveStore store, Log log)
    {
        final SaveOnBackgroundExample game = new SaveOnBackgroundExample(platform, store, log);
        game.load();
        platform.addLifecycleListener(game);
        return game;
    }

    /** The platform of the game. */
    private final Platform platform;
    /** The store of the saves. */
    private final SaveStore store;
    /** The log of the game. */
    private final Log log;
    /** The writer of the document, reused. */
    private final JsonWriter writer = new JsonWriter();
    /** The progress. */
    private Progress progress = Progress.DEFAULTS;
    /** Whether the progress changed since it was read or saved. */
    private boolean changed;

    /**
     * Creates the game; {@link #attach(Platform, SaveStore, Log)} reads and registers it.
     *
     * @param platform The platform of the game.
     * @param store The store of the saves.
     * @param log The log of the game.
     */
    private SaveOnBackgroundExample(Platform platform, SaveStore store, Log log)
    {
        this.platform = platform;
        this.store = store;
        this.log = log;
    }

    /**
     * Records a new progress, as the game does during play: nothing is written.
     *
     * @param level The level reached.
     * @param score The score.
     */
    public void reach(int level, int score)
    {
        progress = new Progress(level, score);
        changed = true;
    }

    /**
     * Returns the progress.
     *
     * @return The progress, the one of the last save or the defaults at the start.
     */
    public Progress getProgress()
    {
        return progress;
    }

    /**
     * Saves the progress if it changed since it was read or saved; nothing otherwise. A failure is logged and the next
     * call tries again.
     */
    public void save()
    {
        if (changed)
        {
            try
            {
                store.write(PROGRESS_KEY, progress.encode(writer));
                changed = false;
            }
            catch (final ResourceException exception)
            {
                log.log(LogLevel.WARNING, NOT_SAVED, exception);
            }
        }
    }

    /**
     * Stops saving when the application goes to the background. No effect if already detached.
     */
    public void detach()
    {
        platform.removeLifecycleListener(this);
    }

    /**
     * Saves the progress when the application goes to the background.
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
     * Reads the progress, once; the defaults stay when it cannot be read.
     */
    private void load()
    {
        try
        {
            progress = store.read(PROGRESS_KEY, Progress::decode);
        }
        catch (final ResourceException | DefinitionException exception)
        {
            log.log(LogLevel.WARNING, NOT_READ, exception);
        }
    }

    /**
     * The progress of the game.
     *
     * @param level The level reached, from 1.
     * @param score The score.
     * @since 11.0.0
     */
    public record Progress(int level, int score)
    {
        /** Progress of a first start. */
        public static final Progress DEFAULTS = new Progress(1, 0);

        /** Member: the level reached. */
        private static final String MEMBER_LEVEL = "level";
        /** Member: the score. */
        private static final String MEMBER_SCORE = "score";

        /**
         * Decodes the progress: the decoder given to the store.
         *
         * @param key The key read, named in an error.
         * @param data The document, in UTF-8.
         * @return The progress.
         * @throws DefinitionException If the document is not a valid progress of a supported version.
         */
        public static Progress decode(ResourceKey key, byte[] data)
        {
            final Configuration document = new Configuration(new JsonReader().read(data, key.path()).asObject());
            document.checkFormat(FORMAT, VERSION);
            final Progress decoded = new Progress(document.getInt(MEMBER_LEVEL), document.getInt(MEMBER_SCORE));
            document.checkAllRead();
            return decoded;
        }

        /**
         * Encodes the progress as a whole document.
         *
         * @param writer The writer of the game, reset before use.
         * @return The document in UTF-8, a new array.
         */
        public byte[] encode(JsonWriter writer)
        {
            writer.reset();
            return writer.beginObject()
                         .name(Configuration.FORMAT)
                         .value(FORMAT)
                         .name(Configuration.VERSION)
                         .value(VERSION)
                         .name(MEMBER_LEVEL)
                         .value(level)
                         .name(MEMBER_SCORE)
                         .value(score)
                         .endObject()
                         .toBytes();
        }
    }
}
