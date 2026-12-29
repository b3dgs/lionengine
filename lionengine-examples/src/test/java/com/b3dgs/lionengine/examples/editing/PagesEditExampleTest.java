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
package com.b3dgs.lionengine.examples.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.live.LiveEditor;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.ui.file.PagesDefinition;

/**
 * Runs {@link PagesEditExample}: a button dragged in the running game is at its new place, is not activated by the
 * press, and the journal saved gives the file of the project the same place (REQ-DOC-001, REQ-EDIT-018).
 */
final class PagesEditExampleTest
{
    /** Left edge of the button in the file. */
    private static final int LEFT = 270;

    /**
     * Creates the test.
     */
    PagesEditExampleTest()
    {
        super();
    }

    /**
     * Tests the drag and its journal.
     */
    @Test
    void testRun()
    {
        final MemoryProvider files = new MemoryProvider();
        final int width = LiveEditExample.GLYPH * LiveEditExample.FONT_CHARACTERS.length();
        final int[] pixels = new int[width * LiveEditExample.GLYPH];
        new SaveStore(files).write(LiveEditExample.FONT_IMAGE,
                                   PngWriter.rgba(width, LiveEditExample.GLYPH, pixels).write());
        final RecordingBackend backend = new RecordingBackend();
        final MemoryProvider storage = new MemoryProvider();
        final ImageCache cache = new ImageCache(new Resources(files), backend);

        final PagesEditExample.Result result = PagesEditExample.run(cache, backend, storage, new Log());

        assertEquals(PagesEditExample.MENU, result.shown());
        assertEquals(LEFT + PagesEditExample.MOVE, result.x());
        assertEquals(1, result.changes());
        assertFalse(result.activated());

        final Journal journal = new SaveStore(storage).read(LiveEditor.JOURNAL,
                                                            (key, data) -> Journal.read(data, key.path()));
        final EditFormat format = new EditFormat(PagesDefinition.FORMAT,
                                                 PagesDefinition.getSchema(),
                                                 (root, resources, key) -> PagesDefinition.read(root));
        final EditDocument file = EditDocument.open(PagesEditExample.MENU_FILE.getBytes(StandardCharsets.UTF_8),
                                                    PagesEditExample.MENU,
                                                    format,
                                                    new Resources(files));
        journal.replay(List.of(file));
        final String expected = PagesEditExample.MENU_FILE.replace("\"x\": 270, \"y\": 180", "\"x\": 294, \"y\": 180");
        assertEquals(expected.replaceAll("\\s", ""),
                     new String(file.toBytes(), StandardCharsets.UTF_8).replaceAll("\\s", ""));
    }
}
