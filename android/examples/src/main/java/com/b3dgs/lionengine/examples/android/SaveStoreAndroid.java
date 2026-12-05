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
package com.b3dgs.lionengine.examples.android;

import java.util.List;
import java.util.Locale;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.examples.resources.SaveStoreExample;
import com.b3dgs.lionengine.platform.android.AndroidLogSink;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.resources.android.ApplicationStorage;

/**
 * Keeps the settings and the save slots of {@link SaveStoreExample} between two runs on an Android device, in the
 * private files folder of the application (REQ-SAVE-004, REQ-SAVE-005, REQ-DOC-001, ADR-0189, ADR-0192).
 *
 * <p>
 * The documents, their encoding and their loading are the ones of the desktop example, unchanged: the task
 * {@code sharedExamples} of the build copies its source into this application. Only the storage differs: the store is
 * built over {@link ApplicationStorage#forFilesFolder(android.content.Context)}, where the desktop example takes a
 * folder (a desktop game takes {@code FileStorageProvider.forUserData(gameId)}). At its start the activity loads the
 * settings and the slots, as a game does, shows what it read, then saves new settings and two slots, as at a
 * checkpoint: the first run reads the default settings and no slot, the next runs read back what the previous one
 * saved. The example has no game loop, so the main thread, its only thread, plays the part of the runtime thread on
 * which a game reads and writes its saves.
 * </p>
 *
 * @since 11.0.0
 */
public final class SaveStoreAndroid extends Activity
{
    /** Music volume saved at each run, from 0 to 1. */
    private static final double SAVED_VOLUME = 0.5;
    /** Score of the first saved slot. */
    private static final int FIRST_SCORE = 340;
    /** Padding of the text, in pixels. */
    private static final int PADDING = 32;

    /**
     * Creates the activity.
     */
    public SaveStoreAndroid()
    {
        super();
    }

    /**
     * Loads the settings and the slots from the application storage, shows them, then saves new ones.
     *
     * @param state The saved state, unused: the saves are read from the storage.
     */
    @Override
    protected void onCreate(Bundle state)
    {
        super.onCreate(state);
        final Log log = new Log(new AndroidLogSink());
        final SaveStore store = new SaveStore(ApplicationStorage.forFilesFolder(this));

        final SaveStoreExample.Settings settings = SaveStoreExample.loadSettings(store, log);
        final List<SaveStoreExample.Slot> slots = SaveStoreExample.loadSlots(store, log);
        final List<SaveStoreExample.Slot> saved = List.of(new SaveStoreExample.Slot("caves", FIRST_SCORE),
                                                          new SaveStoreExample.Slot("lake", 0));
        SaveStoreExample.save(store, new JsonWriter(), new SaveStoreExample.Settings(SAVED_VOLUME), saved);

        final TextView text = new TextView(this);
        text.setPadding(PADDING, PADDING, PADDING, PADDING);
        text.setText(String.format(Locale.ROOT,
                                   "Read at this start: music volume %.2f, %d slots.%nSaved: music volume %.2f, %d"
                                                + " slots. Start the example again to read them back.",
                                   Double.valueOf(settings.musicVolume()),
                                   Integer.valueOf(slots.size()),
                                   Double.valueOf(SAVED_VOLUME),
                                   Integer.valueOf(saved.size())));
        setContentView(text);
    }
}
