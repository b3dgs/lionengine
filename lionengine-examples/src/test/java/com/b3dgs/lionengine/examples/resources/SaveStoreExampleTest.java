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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.examples.resources.SaveStoreExample.Settings;
import com.b3dgs.lionengine.examples.resources.SaveStoreExample.Slot;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.file.FileStorageProvider;

/**
 * Runs {@link SaveStoreExample}: settings and two slots kept in a folder between two runs, a damaged slot read from its
 * backup, a lost one listed from it, and saves that cannot be read giving the defaults (REQ-DOC-001, REQ-SAVE-002,
 * REQ-SAVE-003, REQ-SAVE-005).
 */
final class SaveStoreExampleTest
{
    /** First save of slot 1. */
    private static final Slot FOREST = new Slot("forest", 120);
    /** Second save of slot 1. */
    private static final Slot CAVES = new Slot("caves", 340);
    /** Save of slot 2. */
    private static final Slot LAKE = new Slot("lake", 75);
    /** Settings of the first save. */
    private static final Settings EARLIER = new Settings(0.3);
    /** Settings of the second save. */
    private static final Settings CHANGED = new Settings(0.5);

    /** Folder of the saves of each test. */
    @TempDir
    File folder;
    /** Levels of the messages logged. */
    private final List<LogLevel> logged = new ArrayList<>();
    /** Log of the game, recording the levels. */
    private final Log log = new Log((level, message, error) -> logged.add(level));

    /**
     * Creates the store of a run over the folder of the test, as the game does at its start.
     *
     * @return The store.
     */
    private SaveStore start()
    {
        return new SaveStore(new FileStorageProvider(folder));
    }

    /**
     * Saves twice, as two checkpoints: the settings first hold {@link #EARLIER}, then {@link #CHANGED}; slot 1 first
     * holds {@link #FOREST}, then {@link #CAVES}; slot 2 holds {@link #LAKE}, written once.
     */
    private void saveTwice()
    {
        final SaveStore store = start();
        final JsonWriter writer = new JsonWriter();
        SaveStoreExample.save(store, writer, EARLIER, List.of(FOREST));
        SaveStoreExample.save(store, writer, CHANGED, List.of(CAVES, LAKE));
    }

    /**
     * Cuts a file of the folder in half, as a damaged disk would.
     *
     * @param path The path of the file under the folder.
     * @throws IOException If the file cannot be cut.
     */
    private void truncate(String path) throws IOException
    {
        final File file = new File(folder, path);
        final byte[] data = Files.readAllBytes(file.toPath());
        Files.write(file.toPath(), Arrays.copyOf(data, data.length / 2));
    }

    /**
     * Counts the warnings logged.
     *
     * @return The number of warnings.
     */
    private long warnings()
    {
        return logged.stream().filter(LogLevel.WARNING::equals).count();
    }

    /**
     * At the first start nothing is saved: the defaults, no slot, one warning for the settings.
     */
    @Test
    void testFirstStart()
    {
        final SaveStore store = start();

        assertEquals(Settings.DEFAULTS, SaveStoreExample.loadSettings(store, log));
        assertEquals(List.of(), SaveStoreExample.loadSlots(store, log));
        assertEquals(1L, warnings());
    }

    /**
     * The next start reads the last saves; each save written again kept its previous content as a backup file.
     */
    @Test
    void testSaveThenLoad()
    {
        saveTwice();
        final SaveStore store = start();

        assertEquals(CHANGED, SaveStoreExample.loadSettings(store, log));
        assertEquals(List.of(CAVES, LAKE), SaveStoreExample.loadSlots(store, log));
        assertEquals(List.of(SaveStoreExample.getSlotKey(1), SaveStoreExample.getSlotKey(2)),
                     store.list(SaveStoreExample.SLOTS));
        assertEquals(0L, warnings());
        assertTrue(new File(folder, "settings.json.bak").isFile());
        assertTrue(new File(folder, "slots/slot1.json.bak").isFile());
        assertFalse(new File(folder, "slots/slot2.json.bak").exists());
    }

    /**
     * A damaged slot is read from its backup and reported; a slot whose file is lost is still listed from its backup.
     *
     * @throws IOException If a file cannot be changed.
     */
    @Test
    void testDamagedAndLostSlot() throws IOException
    {
        saveTwice();
        truncate("slots/slot1.json");
        final SaveStore store = start();

        assertEquals(List.of(FOREST, LAKE), SaveStoreExample.loadSlots(store, log));
        assertEquals(1L, warnings());
        assertEquals(FOREST, store.read(SaveStoreExample.getSlotKey(1), Slot::decode));
        assertTrue(store.isLastReadFromBackup());

        Files.delete(new File(folder, "slots/slot1.json").toPath());
        assertEquals(List.of(FOREST, LAKE), SaveStoreExample.loadSlots(store, log));
    }

    /**
     * A slot without a valid copy is left out, its error naming its key; settings without a valid copy give the
     * default; each with a warning.
     *
     * @throws IOException If a file cannot be changed.
     */
    @Test
    void testUnreadableSaves() throws IOException
    {
        saveTwice();
        truncate("slots/slot2.json");
        truncate("settings.json");
        truncate("settings.json.bak");
        final SaveStore store = start();

        assertEquals(List.of(CAVES), SaveStoreExample.loadSlots(store, log));
        assertEquals(Settings.DEFAULTS, SaveStoreExample.loadSettings(store, log));
        assertEquals(2L, warnings());
        final ResourceKey second = SaveStoreExample.getSlotKey(2);
        final DefinitionException exception = assertThrows(DefinitionException.class,
                                                           () -> store.read(second, Slot::decode));
        assertEquals(second.path(), exception.getSource());
    }

    /**
     * Settings read from their backup are reported; a slot of a newer version is refused by its decoder.
     *
     * @throws IOException If a file cannot be changed.
     */
    @Test
    void testBackupSettingsAndNewerSlot() throws IOException
    {
        saveTwice();
        truncate("settings.json");
        final SaveStore store = start();

        assertEquals(EARLIER, SaveStoreExample.loadSettings(store, log));
        assertEquals(1L, warnings());
        assertTrue(store.isLastReadFromBackup());

        final byte[] newer = new JsonWriter().beginObject()
                                             .name(Configuration.FORMAT)
                                             .value(SaveStoreExample.SLOT_FORMAT)
                                             .name(Configuration.VERSION)
                                             .value(SaveStoreExample.VERSION + 1)
                                             .endObject()
                                             .toBytes();
        final ResourceKey key = SaveStoreExample.getSlotKey(3);
        assertThrows(DefinitionException.class, () -> Slot.decode(key, newer));
        assertEquals(CHANGED, Settings.decode(SaveStoreExample.SETTINGS, CHANGED.encode(new JsonWriter())));
    }

    /**
     * The example runs on a folder, and prints its usage without one.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> SaveStoreExample.main(new String[]
        {
            folder.getPath()
        }));
        assertEquals(2, start().list(SaveStoreExample.SLOTS).size());
        assertDoesNotThrow(() -> SaveStoreExample.main(new String[0]));
    }
}
