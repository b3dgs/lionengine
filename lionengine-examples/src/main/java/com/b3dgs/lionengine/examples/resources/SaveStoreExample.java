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

import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.resources.FileStorageProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveStore;

/**
 * Keeps settings and save slots between two runs, in a folder, through a {@link SaveStore} over a
 * {@link FileStorageProvider} (REQ-SAVE-002, REQ-SAVE-003, REQ-SAVE-005).
 *
 * <p>
 * The game owns one store over the storage of its files: on the desktop the per-user data folder of its game id, {@code
 * SaveStore.openOrOff("my-game", log)}, or a folder it chooses, as here; where it cannot be written, saving is off and
 * the game goes on. It encodes each save whole with {@link JsonWriter} (the save file convention: {@code format},
 * {@code version}, then its members), gives the bytes to {@link SaveStore#write(ResourceKey, byte[])}, which keeps the
 * previous content as a backup, and decodes them with {@link JsonReader} and {@link Configuration} in the decoder it
 * gives to {@code SaveStore.read}. A damaged save is read from its backup and reported; a save that cannot be read at
 * all gives the defaults (the settings) or is left out (a slot), with a warning: the game never stops on it. Every call
 * runs on the runtime thread, at the game's checkpoints. Headless; {@link #main(String[])} saves and loads in the
 * folder it is given. The Android example {@code SaveStoreAndroid} runs the same documents over the application
 * storage.
 * </p>
 *
 * @since 11.0.0
 */
public final class SaveStoreExample
{
    /** Key of the settings. */
    public static final ResourceKey SETTINGS = new ResourceKey("settings.json");
    /** Folder of the save slots. */
    public static final String SLOTS = "slots";
    /** Kind of the settings document. */
    public static final String SETTINGS_FORMAT = "example.settings";
    /** Kind of a slot document. */
    public static final String SLOT_FORMAT = "example.slot";
    /** Newest version of both documents. */
    public static final int VERSION = 1;

    /** Start of the path of a slot key. */
    private static final String SLOT_PATH = SLOTS + "/slot";
    /** End of the path of a slot key. */
    private static final String SLOT_EXTENSION = ".json";
    /** Music volume saved by {@link #main(String[])}, from 0 to 1. */
    private static final double SAVED_VOLUME = 0.5;
    /** Score of the first level saved by {@link #main(String[])}. */
    private static final int FIRST_SCORE = 120;
    /** Score of the second level saved by {@link #main(String[])}. */
    private static final int SECOND_SCORE = 340;

    /**
     * Private constructor.
     */
    private SaveStoreExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the key of a save slot.
     *
     * @param number The number of the slot, from 1.
     * @return The key, {@code slots/slot<number>.json}.
     */
    public static ResourceKey getSlotKey(int number)
    {
        return new ResourceKey(SLOT_PATH + number + SLOT_EXTENSION);
    }

    /**
     * Saves the settings and the slots, as a game does at a checkpoint: each save replaces the previous one, kept as
     * its backup.
     *
     * @param store The store of the game.
     * @param writer The writer of the game, reused for each document.
     * @param settings The settings.
     * @param slots The slots, saved from slot 1.
     * @throws ResourceException If a save cannot be written.
     */
    public static void save(SaveStore store, JsonWriter writer, Settings settings, List<Slot> slots)
    {
        store.write(SETTINGS, settings.encode(writer));
        for (int i = 0; i < slots.size(); i++)
        {
            store.write(getSlotKey(i + 1), slots.get(i).encode(writer));
        }
    }

    /**
     * Loads the settings, or their defaults when they are missing or cannot be read (a warning is logged).
     *
     * @param store The store of the game.
     * @param log The log of the game.
     * @return The settings.
     */
    public static Settings loadSettings(SaveStore store, Log log)
    {
        Settings settings = Settings.DEFAULTS;
        try
        {
            settings = store.read(SETTINGS, Settings::decode);
            if (store.isLastReadFromBackup())
            {
                log.log(LogLevel.WARNING, "Settings read from their backup");
            }
        }
        catch (final ResourceException | DefinitionException exception)
        {
            log.log(LogLevel.WARNING, "Settings not read, defaults used:", exception);
        }
        return settings;
    }

    /**
     * Loads every slot of the slot folder, in key order: a slot read from its backup is logged, a slot that cannot be
     * read is left out with a warning.
     *
     * @param store The store of the game.
     * @param log The log of the game.
     * @return The slots read, in a new list.
     */
    public static List<Slot> loadSlots(SaveStore store, Log log)
    {
        final List<ResourceKey> keys = store.list(SLOTS);
        final List<Slot> slots = new ArrayList<>(keys.size());
        for (int i = 0; i < keys.size(); i++)
        {
            try
            {
                slots.add(store.read(keys.get(i), Slot::decode));
                if (store.isLastReadFromBackup())
                {
                    log.log(LogLevel.WARNING, "Slot read from its backup, number:", i + 1L);
                }
            }
            catch (final ResourceException | DefinitionException exception)
            {
                log.log(LogLevel.WARNING, "Slot left out:", exception);
            }
        }
        return slots;
    }

    /**
     * Saves settings and two slots in a folder twice, as two checkpoints of a game, then loads them back as at the
     * next start, and logs what was read.
     *
     * @param args The path of the folder of the saves, created when missing.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main(String[] args)
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);
        if (args.length == 1)
        {
            final SaveStore store = SaveStore.openOrOff(Paths.get(args[0]).toFile(), log);
            if (store.isOff())
            {
                log.log(LogLevel.INFO, "Saving is off");
            }
            final JsonWriter writer = new JsonWriter();
            save(store, writer, Settings.DEFAULTS, List.of(new Slot("forest", FIRST_SCORE)));
            final List<Slot> slots = List.of(new Slot("caves", SECOND_SCORE), new Slot("lake", 0));
            save(store, writer, new Settings(SAVED_VOLUME), slots);

            log.log(LogLevel.INFO, "Music volume read back:", loadSettings(store, log).musicVolume());
            log.log(LogLevel.INFO, "Slots read back:", loadSlots(store, log).size());
        }
        else
        {
            log.log(LogLevel.WARNING, "Usage: SaveStoreExample <folder of the saves>");
        }
    }

    /**
     * The settings of the game.
     *
     * @param musicVolume The music volume, from 0 to 1.
     * @since 11.0.0
     */
    public record Settings(double musicVolume)
    {
        /** Settings of a first start. */
        public static final Settings DEFAULTS = new Settings(0.8);

        /** Member: the music volume, from 0 to 1. */
        private static final String MUSIC_VOLUME = "musicVolume";

        /**
         * Decodes the settings: the decoder given to the store.
         *
         * @param key The key read, the settings or their backup, named in an error.
         * @param data The document, in UTF-8.
         * @return The settings.
         * @throws DefinitionException If the document is not valid settings of a supported version.
         */
        public static Settings decode(ResourceKey key, byte[] data)
        {
            final Configuration settings = new Configuration(new JsonReader().read(data, key.path()).asObject());
            settings.checkFormat(SETTINGS_FORMAT, VERSION);
            final Settings decoded = new Settings(settings.getDouble(MUSIC_VOLUME));
            settings.checkAllRead();
            return decoded;
        }

        /**
         * Encodes the settings as a whole document.
         *
         * @param writer The writer of the game, reset before use.
         * @return The document in UTF-8, a new array.
         */
        public byte[] encode(JsonWriter writer)
        {
            writer.reset();
            return writer.beginObject()
                         .name(Configuration.FORMAT)
                         .value(SETTINGS_FORMAT)
                         .name(Configuration.VERSION)
                         .value(VERSION)
                         .name(MUSIC_VOLUME)
                         .value(musicVolume)
                         .endObject()
                         .toBytes();
        }
    }

    /**
     * A save slot: where the player is and the score.
     *
     * @param level The level reached.
     * @param score The score.
     * @since 11.0.0
     */
    public record Slot(String level, int score)
    {
        /** Member: the level reached. */
        private static final String MEMBER_LEVEL = "level";
        /** Member: the score. */
        private static final String MEMBER_SCORE = "score";

        /**
         * Decodes a slot: the decoder given to the store.
         *
         * @param key The key read, the slot or its backup, named in an error.
         * @param data The document, in UTF-8.
         * @return The slot.
         * @throws DefinitionException If the document is not a valid slot of a supported version.
         */
        public static Slot decode(ResourceKey key, byte[] data)
        {
            final Configuration slot = new Configuration(new JsonReader().read(data, key.path()).asObject());
            slot.checkFormat(SLOT_FORMAT, VERSION);
            final Slot decoded = new Slot(slot.getString(MEMBER_LEVEL), slot.getInt(MEMBER_SCORE));
            slot.checkAllRead();
            return decoded;
        }

        /**
         * Encodes the slot as a whole document.
         *
         * @param writer The writer of the game, reset before use.
         * @return The document in UTF-8, a new array.
         */
        public byte[] encode(JsonWriter writer)
        {
            writer.reset();
            return writer.beginObject()
                         .name(Configuration.FORMAT)
                         .value(SLOT_FORMAT)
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
