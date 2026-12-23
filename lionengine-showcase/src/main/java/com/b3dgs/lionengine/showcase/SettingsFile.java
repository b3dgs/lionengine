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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.composition.SavedDocument;
import com.b3dgs.lionengine.platform.Platform;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveCodec;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * The settings file of a game of the showcase: its options, its keys, its language, its display and its CRT, kept
 * between two runs in the key {@code <game>/settings.json} of a {@link SaveStore} (REQ-SAVE-006, REQ-SAVE-007, ADR-0189
 * decision 8, ADR-0193, ADR-0204).
 *
 * <p>
 * The codec of a {@link SavedDocument}, which reads the file before the first menu, writes it at the checkpoints of the
 * menus and when the application goes to the background, only when it changed, and never stops the game (ADR-0481). The
 * options are objects that the menus change in place: the codec fills them, and gives them back. A file that is of a
 * newer version is refused whole, before any option takes a value; a value the game no longer offers gives the default
 * of that option with a warning ({@link SettingsReader}). The document is the save file convention of ADR-0189 decision
 * 3: {@code format} {@code showcase.<game>.settings}, {@code version} {@value #VERSION}, then the members of the game,
 * then {@code language}, then {@code display}. A file without {@code language}, written before the games had languages,
 * keeps the language of the system. Runtime thread only; nothing is written during play, when no option changes.
 * </p>
 *
 * @since 11.0.0
 */
public final class SettingsFile implements SaveCodec<SettingsContent>
{
    /** Version of the document. */
    public static final int VERSION = 1;

    /** Start of the format of the document. */
    private static final String FORMAT_START = "showcase.";
    /** End of the format of the document. */
    private static final String FORMAT_END = ".settings";
    /** Last part of the key. */
    private static final String FILE = "/settings.json";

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
     * @return The settings file, to save at the checkpoints of the game and to detach at its end.
     */
    public static SavedDocument<SettingsContent> keep(Platform platform,
                                                      SaveStore store,
                                                      String name,
                                                      SettingsContent game,
                                                      GameStrings strings,
                                                      DisplayOptions display,
                                                      Log log)
    {
        final SettingsContent content = new Document(game, strings, display);
        final SettingsFile codec = new SettingsFile(FORMAT_START + name + FORMAT_END, content, log);
        final SavedDocument<SettingsContent> file = new SavedDocument<>(store,
                                                                        new ResourceKey(name + FILE),
                                                                        codec,
                                                                        content,
                                                                        log);
        file.attach(platform);
        return file;
    }

    /** The format of the document. */
    private final String format;
    /** The members of the document. */
    private final SettingsContent content;
    /** The log of the game. */
    private final Log log;
    /** The writer of the documents, reused. */
    private final JsonWriter writer = new JsonWriter();

    /**
     * Creates the codec; {@link #keep(Platform, SaveStore, String, SettingsContent, GameStrings, DisplayOptions, Log)}
     * reads the file through it.
     *
     * @param format The format of the document.
     * @param content The members of the document.
     * @param log The log of the game.
     */
    private SettingsFile(String format, SettingsContent content, Log log)
    {
        this.format = format;
        this.content = content;
        this.log = log;
    }

    /**
     * Decodes a copy of the file into the options.
     *
     * @param key The key read, the file or its backup.
     * @param data The document, in UTF-8.
     * @return The options, having taken the values of the file.
     * @throws DefinitionException If the document is corrupt, of another format or of a newer version; the options are
     *             then untouched.
     */
    @Override
    public SettingsContent decode(ResourceKey key, byte[] data)
    {
        content.read(SettingsReader.parse(key, data, format, VERSION, log));
        return content;
    }

    /**
     * Encodes the options as a whole document.
     *
     * @param value The options.
     * @return The document in UTF-8, a new array.
     */
    @Override
    public byte[] encode(SettingsContent value)
    {
        writer.reset();
        writer.beginObject().name(Configuration.FORMAT).value(format).name(Configuration.VERSION).value(VERSION);
        value.write(writer);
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
