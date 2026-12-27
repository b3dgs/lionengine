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
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.composition.SavedDocument;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveCodec;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Saves a game when the application goes to the background, as the showcase games do for their settings, through a
 * {@link SavedDocument} (REQ-SAVE-006, REQ-SAVE-007, ADR-0147, ADR-0193, ADR-0481).
 *
 * <p>
 * The document reads the progress once at the start, through a {@link SaveStore}: a missing file gives the defaults,
 * an unreadable or newer one too with a warning, and the game never stops on it; the content of a refused file is
 * kept aside at once, and {@link #isProgressAtRisk()} tells when a save would replace the only copy. The game changes
 * the progress in memory during play; the document writes it when the platform tells that the application went to the
 * background, or when the game asks at a checkpoint, only if it changed. Each member of the file is declared once, as
 * a {@link Parameter}, which reads it ({@link Parameter#readOr}: a bad member gives its default with a warning and
 * does not lose the others) and writes it. Runtime thread only; headless.
 * </p>
 *
 * <p>
 * The store comes from {@link SaveStore#openOrOff(String, Log)} on the desktop, or from
 * {@code SaveStore.openOrOff(context.getFilesDir(), log)} on Android: on a machine without a folder to write, the game
 * runs the same way and shows {@link #isSavingOff()} to its player.
 * </p>
 *
 * @since 11.0.0
 */
public final class SaveOnBackgroundExample
{
    /** Key of the progress. */
    public static final ResourceKey PROGRESS_KEY = new ResourceKey("progress.json");
    /** Key of the content of a refused progress, that a player or a newer version of the game may still read. */
    public static final ResourceKey REFUSED_KEY = new ResourceKey("progress-refused.json");
    /** Kind of the progress document. */
    public static final String FORMAT = "example.progress";
    /** Newest version of the document. */
    public static final int VERSION = 1;

    /**
     * Creates the game, reads its progress and saves it from now on when the application goes to the background.
     *
     * @param platform The platform of the game.
     * @param store The store of the saves, read and written by the game alone.
     * @param log The log of the game, given the warnings.
     * @return The game, whose progress is the one of the last save or the defaults.
     */
    public static SaveOnBackgroundExample attach(Platform platform, SaveStore store, Log log)
    {
        final SaveOnBackgroundExample game = new SaveOnBackgroundExample(store, log);
        game.progress.attach(platform);
        return game;
    }

    /** The store of the saves. */
    private final SaveStore store;
    /** The progress, kept in its file. */
    private final SavedDocument<Progress> progress;

    /**
     * Creates the game and reads its progress.
     *
     * @param store The store of the saves.
     * @param log The log of the game.
     */
    private SaveOnBackgroundExample(SaveStore store, Log log)
    {
        this.store = store;
        progress = new SavedDocument<>(store,
                                       PROGRESS_KEY,
                                       new ProgressCodec(log),
                                       Progress.DEFAULTS,
                                       log,
                                       REFUSED_KEY);
    }

    /**
     * Records a new progress, as the game does during play: nothing is written.
     *
     * @param level The level reached, from 1.
     * @param score The score.
     */
    public void reach(int level, int score)
    {
        progress.set(new Progress(level, score));
    }

    /**
     * Returns the progress.
     *
     * @return The progress, the one of the last save or the defaults at the start.
     */
    public Progress getProgress()
    {
        return progress.get();
    }

    /**
     * Saves the progress at a checkpoint if it changed since it was read or saved; nothing otherwise.
     *
     * @return {@code false} if it could not be written: the next save tries again.
     */
    public boolean save()
    {
        return progress.save();
    }

    /**
     * Tells whether the progress is lost when the game ends, for the menu of the game.
     *
     * @return {@code true} if there is no folder to save in.
     */
    public boolean isSavingOff()
    {
        return store.isOff();
    }

    /**
     * Tells whether a save would replace a progress that was not read and has no copy, for a game that asks its player
     * to confirm before a new game.
     *
     * @return {@code true} if the file of the progress is there, was not read, and is nowhere else.
     */
    public boolean isProgressAtRisk()
    {
        return switch (progress.getLoad())
        {
            case READ, MISSING -> false;
            case REFUSED -> !progress.isRefusedKept();
            case UNREADABLE -> true;
        };
    }

    /**
     * Stops saving when the application goes to the background. No effect if already detached.
     */
    public void detach()
    {
        progress.detach();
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
    }

    /**
     * Reads and writes the progress, each member through its parameter.
     *
     * @since 11.0.0
     */
    private static final class ProgressCodec implements SaveCodec<Progress>
    {
        /** The members of the file. */
        private static final Schema SCHEMA = new Schema();
        /** The kind and the version of the file. */
        private static final FormatHeader HEADER = SCHEMA.header(FORMAT, VERSION);
        /** The level reached. */
        private static final Parameter<Integer> LEVEL = SCHEMA.integer("level")
                                                              .description("Level reached.")
                                                              .min(1)
                                                              .required();
        /** The score. */
        private static final Parameter<Integer> SCORE = SCHEMA.integer("score")
                                                              .description("Score.")
                                                              .min(0)
                                                              .required();

        /** The log of the game. */
        private final Log log;
        /** The writer of the document, reused. */
        private final JsonWriter writer = new JsonWriter();

        /**
         * Creates the codec.
         *
         * @param log The log of the game.
         */
        ProgressCodec(Log log)
        {
            this.log = log;
        }

        /**
         * Decodes the progress.
         *
         * @param key The key read, named in an error.
         * @param data The document, in UTF-8.
         * @return The progress, a bad member replaced by its default.
         * @throws DefinitionException If the document is corrupt, of another kind or of a newer version.
         */
        @Override
        public Progress decode(ResourceKey key, byte[] data)
        {
            final Configuration file = new Configuration(new JsonReader().read(data, key.path()).asObject());
            HEADER.read(file);
            return new Progress(LEVEL.readOr(file, Progress.DEFAULTS.level(), log),
                                SCORE.readOr(file, Progress.DEFAULTS.score(), log));
        }

        @Override
        public byte[] encode(Progress value)
        {
            writer.reset();
            writer.beginObject().name(Configuration.FORMAT).value(FORMAT).name(Configuration.VERSION).value(VERSION);
            LEVEL.write(writer, value.level());
            SCORE.write(writer, value.score());
            return writer.endObject().toBytes();
        }
    }
}
