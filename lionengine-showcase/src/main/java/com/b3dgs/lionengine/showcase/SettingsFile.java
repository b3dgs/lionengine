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
package com.b3dgs.lionengine.showcase;

import java.util.Arrays;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.platform.LifecycleListener;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * The settings file of a game of the showcase: its options, its keys, its language, its display and its CRT, kept
 * between two runs in the key {@code <game>/settings.json} of a {@link SaveStore} (REQ-SAVE-006, REQ-SAVE-007, ADR-0189
 * decision 8, ADR-0193, ADR-0204).
 *
 * <p>
 * The file is read once, when the game keeps it ({@code keep}), before the first menu. A file that is missing,
 * cannot be read, is corrupt or is of a newer version gives the defaults of the game with a logged warning, and a
 * value the game no longer offers gives the default of that option with one ({@link SettingsReader}); the game never
 * stops on it. The file is written by {@link #save()} only when what it would hold differs from what was last read or
 * written, so the menus call it at their checkpoints, when a page is left, and the platform calls it when the
 * application goes to the background (a {@link LifecycleListener}, told on the runtime thread, within the 200 ms of
 * ADR-0147 on Android). A write that fails is logged and tried again at the next checkpoint. The document is the save
 * file convention of ADR-0189 decision 3: {@code format} {@code showcase.<game>.settings}, {@code version}
 * {@value #VERSION}, then the members of the game, then {@code language}, then {@code display}. A file without
 * {@code language}, written before the games had languages, keeps the language of the system. Runtime thread only;
 * nothing is written during play, when no option changes.
 * </p>
 *
 * @since 11.0.0
 */
public final class SettingsFile implements LifecycleListener
{
    /** Version of the document. */
    public static final int VERSION = 1;

    /** Start of the format of the document. */
    private static final String FORMAT_START = "showcase.";
    /** End of the format of the document. */
    private static final String FORMAT_END = ".settings";
    /** Last part of the key. */
    private static final String FILE = "/settings.json";
    /** Message of a file that could not be read. */
    private static final String NOT_READ = "Settings not read, defaults used: ";
    /** Message of a file read from its backup. */
    private static final String FROM_BACKUP = "Settings read from their backup: ";
    /** Message of a file that could not be written. */
    private static final String NOT_SAVED = "Settings not saved: ";

    /**
     * Reads the settings file of a game and keeps it up to date: the game and display options take what the file
     * holds, and the file is saved when the application goes to the background.
     *
     * @param platform The platform of the game, which tells when the application goes to the background.
     * @param store The store of the saves of the showcase, read and written by this file alone.
     * @param name The name of the game, its package: {@code rally}, {@code reef}, {@code meadow}, {@code nebula},
     *            {@code hollow}, {@code bog} or {@code coast}.
     * @param game The options of the game.
     * @param strings The texts of the game, whose language the file keeps.
     * @param display The display options of the game.
     * @param log The log of the game, given the warnings.
     * @return The settings file, to {@link #save()} at the checkpoints of the game and to {@link #detach()} at its end.
     */
    public static SettingsFile keep(Platform platform,
                                    SaveStore store,
                                    String name,
                                    SettingsContent game,
                                    GameStrings strings,
                                    DisplayOptions display,
                                    Log log)
    {
        final SettingsFile file = new SettingsFile(platform,
                                                   store,
                                                   new ResourceKey(name + FILE),
                                                   FORMAT_START + name + FORMAT_END,
                                                   new Document(game, strings, display),
                                                   log);
        file.load();
        platform.addLifecycleListener(file);
        return file;
    }

    /** The platform of the game. */
    private final Platform platform;
    /** The store of the saves. */
    private final SaveStore store;
    /** The key of the file. */
    private final ResourceKey key;
    /** The format of the document. */
    private final String format;
    /** The members of the document. */
    private final SettingsContent content;
    /** The log of the game. */
    private final Log log;
    /** The writer of the documents, reused. */
    private final JsonWriter writer = new JsonWriter();
    /** The document as last read or written, to tell whether something changed. */
    private byte[] saved = new byte[0];

    /**
     * Creates the file; {@link #keep(Platform, SaveStore, String, SettingsContent, GameStrings, DisplayOptions, Log)}
     * reads it and registers it.
     *
     * @param platform The platform of the game.
     * @param store The store of the saves.
     * @param key The key of the file.
     * @param format The format of the document.
     * @param content The members of the document.
     * @param log The log of the game.
     */
    private SettingsFile(Platform platform,
                         SaveStore store,
                         ResourceKey key,
                         String format,
                         SettingsContent content,
                         Log log)
    {
        this.platform = platform;
        this.store = store;
        this.key = key;
        this.format = format;
        this.content = content;
        this.log = log;
    }

    /**
     * Saves the file if the options changed since it was last read or written; nothing otherwise. A failure is logged,
     * and the next call tries again.
     */
    public void save()
    {
        final byte[] document = encode();
        if (!Arrays.equals(document, saved))
        {
            try
            {
                store.write(key, document);
                saved = document;
            }
            catch (final ResourceException exception)
            {
                log.log(LogLevel.WARNING, NOT_SAVED + key.path(), exception);
            }
        }
    }

    /**
     * Stops saving the file when the application goes to the background; the file stays as it is. No effect if already
     * detached.
     */
    public void detach()
    {
        platform.removeLifecycleListener(this);
    }

    /**
     * Saves the file when the application goes to the background.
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
     * Reads the file, once; the defaults stay when it cannot be read.
     */
    private void load()
    {
        try
        {
            store.read(key, this::decode);
            if (store.isLastReadFromBackup())
            {
                log.log(LogLevel.WARNING, FROM_BACKUP + key.path());
            }
        }
        catch (final ResourceException | DefinitionException exception)
        {
            log.log(LogLevel.WARNING, NOT_READ + key.path(), exception);
        }
        saved = encode();
    }

    /**
     * Decodes a copy of the file: the decoder given to the store.
     *
     * @param read The key read, the file or its backup.
     * @param data The document, in UTF-8.
     * @return {@link Boolean#TRUE}, the options having taken the values of the file.
     * @throws DefinitionException If the document is corrupt, of another format or of a newer version; the options are
     *             then untouched.
     */
    private Boolean decode(ResourceKey read, byte[] data)
    {
        content.read(SettingsReader.parse(read, data, format, VERSION, log));
        return Boolean.TRUE;
    }

    /**
     * Encodes the options as a whole document.
     *
     * @return The document in UTF-8, a new array.
     */
    private byte[] encode()
    {
        writer.reset();
        writer.beginObject().name(Configuration.FORMAT).value(format).name(Configuration.VERSION).value(VERSION);
        content.write(writer);
        writer.endObject();
        return writer.toBytes();
    }

    /**
     * The members of a game, then its language, then its display.
     *
     * @since 11.0.0
     */
    private static final class Document implements SettingsContent
    {
        /** The options of the game. */
        private final SettingsContent game;
        /** The texts of the game. */
        private final GameStrings strings;
        /** The display options. */
        private final DisplayOptions display;

        /**
         * Creates the document.
         *
         * @param game The options of the game.
         * @param strings The texts of the game.
         * @param display The display options.
         */
        Document(SettingsContent game, GameStrings strings, DisplayOptions display)
        {
            this.game = game;
            this.strings = strings;
            this.display = display;
        }

        @Override
        public void write(JsonWriter out)
        {
            game.write(out);
            strings.write(out);
            display.write(out);
        }

        @Override
        public void read(SettingsReader reader)
        {
            game.read(reader);
            strings.read(reader);
            display.read(reader);
        }
    }
}
