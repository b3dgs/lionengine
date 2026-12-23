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
package com.b3dgs.lionengine.examples.core;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;

/**
 * Writes a settings document with {@link JsonWriter} and reads it back with {@link JsonReader} (REQ-SAVE-001).
 *
 * <p>
 * The document follows the save file convention (ADR-0189): one object whose first members are {@code format} (the
 * game's own text) and {@code version} (from 1), field names in lower camel case, an enum written by its name, never
 * by its ordinal. The game encodes the whole document, then gives the bytes to its storage; it reads them back with
 * {@link Configuration}, which refuses another format, a newer version and a member it did not read. Headless;
 * {@link #main(String[])} logs the document size and the number of levels read back.
 * </p>
 *
 * @since 11.0.0
 */
public final class JsonWriterExample
{
    /** Kind of the settings document. */
    public static final String FORMAT = "example.settings";
    /** Newest version of the settings document this example writes and reads. */
    public static final int VERSION = 1;
    /** First level, unlocked at the first start. */
    public static final String FIRST_LEVEL = "forest";
    /** Settings of a first start. */
    public static final Settings DEFAULTS = new Settings("Player", Difficulty.NORMAL, 0.8, false, List.of(FIRST_LEVEL));

    /** Member: the player name. */
    private static final String PLAYER = "player";
    /** Member: the difficulty, by name. */
    private static final String DIFFICULTY = "difficulty";
    /** Member: the music volume, from 0 to 1. */
    private static final String MUSIC_VOLUME = "musicVolume";
    /** Member: the full screen choice. */
    private static final String FULL_SCREEN = "fullScreen";
    /** Member: the unlocked levels, in unlocking order. */
    private static final String UNLOCKED_LEVELS = "unlockedLevels";
    /** Error start: a difficulty this example does not offer. */
    private static final String ERROR_DIFFICULTY = "Unknown difficulty: ";
    /** Difficulties, cached. */
    private static final Difficulty[] DIFFICULTIES = Difficulty.values();

    /**
     * Private constructor.
     */
    private JsonWriterExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Encodes settings as a whole document, as a game does before it opens its storage.
     *
     * @param writer The writer of the game, reset before use, so that its buffer is reused.
     * @param settings The settings.
     * @return The document in UTF-8, a new array.
     */
    public static byte[] save(JsonWriter writer, Settings settings)
    {
        writer.reset();
        writer.beginObject()
              .name(Configuration.FORMAT)
              .value(FORMAT)
              .name(Configuration.VERSION)
              .value(VERSION)
              .name(PLAYER)
              .value(settings.player())
              .name(DIFFICULTY)
              .value(settings.difficulty().name())
              .name(MUSIC_VOLUME)
              .value(settings.musicVolume())
              .name(FULL_SCREEN)
              .value(settings.fullScreen())
              .name(UNLOCKED_LEVELS)
              .beginArray();
        final List<String> levels = settings.unlockedLevels();
        for (int i = 0; i < levels.size(); i++)
        {
            writer.value(levels.get(i));
        }
        return writer.endArray().endObject().toBytes();
    }

    /**
     * Reads settings back.
     *
     * @param utf8 The document, in UTF-8.
     * @param source The resource key of the document, reported in errors.
     * @return The settings.
     * @throws DefinitionException If the document is not valid settings of a supported version.
     */
    public static Settings load(byte[] utf8, String source)
    {
        final Configuration settings = new Configuration(new JsonReader().read(utf8, source).asObject());
        settings.checkFormat(FORMAT, VERSION);
        final JsonArray array = settings.getArray(UNLOCKED_LEVELS);
        final List<String> levels = new ArrayList<>(array.size());
        for (int i = 0; i < array.size(); i++)
        {
            levels.add(array.get(i).asString());
        }
        final Settings loaded = new Settings(settings.getString(PLAYER),
                                             readDifficulty(settings),
                                             settings.getDouble(MUSIC_VOLUME),
                                             settings.getBoolean(FULL_SCREEN),
                                             levels);
        settings.checkAllRead();
        return loaded;
    }

    /**
     * Changes the music volume of a document already read, its other members kept as they are, comments included: a
     * tool that edits one member of a file made by hand need not read it whole into {@link Settings}.
     *
     * @param settings The settings document.
     * @param volume The music volume, from 0 to 1.
     * @return The changed document, in UTF-8.
     */
    public static byte[] withMusicVolume(JsonObject settings, double volume)
    {
        return new JsonWriter().value(settings.with(MUSIC_VOLUME, JsonValue.of(volume))).toBytes();
    }

    /**
     * Puts settings on one line, without any space or line end, as a message of a protocol that carries one message per
     * line.
     *
     * @param settings The settings document.
     * @return The message, without its line end.
     */
    public static byte[] toMessage(JsonObject settings)
    {
        return JsonWriter.compact().value(settings).toBytes();
    }

    /**
     * Runs the example: changes the default settings, saves them and reads them back.
     *
     * @param args Unused.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        final Settings changed = new Settings(DEFAULTS.player(),
                                              Difficulty.HARD,
                                              DEFAULTS.musicVolume(),
                                              true,
                                              List.of(FIRST_LEVEL, "caves"));
        final byte[] document = save(new JsonWriter(), changed);
        log.log(LogLevel.INFO, "Settings document bytes:", document.length);

        final Settings loaded = load(document, "settings.json");
        log.log(LogLevel.INFO, "Unlocked levels read back:", loaded.unlockedLevels().size());
    }

    /**
     * Reads the difficulty by its name.
     *
     * @param settings The settings document.
     * @return The difficulty.
     * @throws DefinitionException If the name is missing or not a difficulty of this example.
     */
    private static Difficulty readDifficulty(Configuration settings)
    {
        final String name = settings.getString(DIFFICULTY);
        for (int i = 0; i < DIFFICULTIES.length; i++)
        {
            if (DIFFICULTIES[i].name().equals(name))
            {
                return DIFFICULTIES[i];
            }
        }
        throw settings.createError(DIFFICULTY, ERROR_DIFFICULTY + name);
    }

    /**
     * Difficulty of the game, written by its name.
     *
     * @since 11.0.0
     */
    public enum Difficulty
    {
        /** Fewer enemies. */
        EASY,
        /** The default. */
        NORMAL,
        /** More enemies. */
        HARD
    }

    /**
     * Settings kept between two runs.
     *
     * @param player The player name.
     * @param difficulty The difficulty.
     * @param musicVolume The music volume, from 0 to 1.
     * @param fullScreen {@code true} for full screen.
     * @param unlockedLevels The unlocked levels, in unlocking order; copied.
     * @since 11.0.0
     */
    public record Settings(String player,
                           Difficulty difficulty,
                           double musicVolume,
                           boolean fullScreen,
                           List<String> unlockedLevels)
    {
        /**
         * Creates the settings.
         *
         * @param player The player name.
         * @param difficulty The difficulty.
         * @param musicVolume The music volume, from 0 to 1.
         * @param fullScreen {@code true} for full screen.
         * @param unlockedLevels The unlocked levels, in unlocking order; copied.
         */
        public Settings
        {
            unlockedLevels = List.copyOf(unlockedLevels);
        }
    }
}
