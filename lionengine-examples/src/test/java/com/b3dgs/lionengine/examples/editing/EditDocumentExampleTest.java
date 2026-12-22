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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Journal;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.edit.ReplayResult;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.ParticleRange;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;

/**
 * Runs {@link EditDocumentExample}: the saved file is the canonical form with the new drag, and the engine reads it;
 * the particle reader refuses a drag below zero; undo gives the file opened back (REQ-DOC-001, REQ-EDIT-007,
 * REQ-EDIT-001).
 */
final class EditDocumentExampleTest
{
    /** The saved file: the layout of the writer, the new drag, every other value unchanged. */
    private static final String SAVED = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "comment": "Dust raised by the feet",
          "rate": 8,
          "speed": [
            0.5,
            1.5
          ],
          "life": [
            0.4,
            0.8
          ],
          "gravity": [
            0,
            2
          ],
          "drag": 6,
          "opacity": {
            "start": 0.6,
            "end": 0
          }
        }
        """;

    /**
     * Creates the test.
     */
    EditDocumentExampleTest()
    {
        super();
    }

    /**
     * Returns the bytes of the file written by hand.
     *
     * @return The bytes.
     */
    private static byte[] file()
    {
        return EditDocumentExample.DUST_FILE.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * The gesture gives the canonical file with the new drag, at revision 1, with a new hash; the saved file opened
     * again has the same hash.
     */
    @Test
    void testEdit()
    {
        final EditDocument document = EditDocumentExample.edit(file());
        final String opened = EditDocumentExample.open(file()).getHash();

        assertEquals(SAVED, new String(document.toBytes(), StandardCharsets.UTF_8));
        assertEquals(1, document.getRevision());
        assertEquals(1, document.getVersion());
        assertEquals(ParticleLoader.FORMAT, document.getFormat());
        assertNotEquals(opened, document.getHash());
        assertEquals(document.getHash(), EditDocumentExample.open(document.toBytes()).getHash());
        assertSame(ParticleLoader.getSchema(), document.getSchema());
    }

    /**
     * A drag below zero is refused by the particle reader, which names the field and the parameter, located in the
     * new canonical bytes; the document, its revision and its hash do not change.
     */
    @Test
    void testRefusedByParticleReader()
    {
        final EditDocument document = EditDocumentExample.edit(file());
        final String hash = document.getHash();
        final OperationGroup group = EditDocumentExample.negativeDrag();

        final DefinitionException error = assertThrows(DefinitionException.class, () -> document.apply(group));

        assertEquals("Below the minimum 0.0: -1.0 (particles/dust.json:18:11, $.drag, drag)", error.getMessage());
        assertEquals("drag", error.getParameter());
        assertEquals("$.drag", error.getPath());
        assertEquals(SAVED, new String(document.toBytes(), StandardCharsets.UTF_8));
        assertEquals(hash, document.getHash());
        assertEquals(1, document.getRevision());
    }

    /**
     * Undoing the gesture gives back the content opened, checked by the particle reader, at revision 2; redo gives
     * the gesture again.
     */
    @Test
    void testUndo()
    {
        final EditDocument document = EditDocumentExample.edit(file());
        final EditDocument opened = EditDocumentExample.open(file());

        document.undo();

        assertArrayEquals(opened.toBytes(), document.toBytes());
        assertEquals(opened.getHash(), document.getHash());
        assertEquals(2, document.getRevision());
        assertFalse(document.canUndo());
        document.redo();
        assertEquals(SAVED, new String(document.toBytes(), StandardCharsets.UTF_8));
    }

    /**
     * The engine reads the saved file with the new drag and the other values of the file written by hand.
     *
     * @throws IOException If the file cannot be written in memory.
     */
    @Test
    void testEngineReadsSaved() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(EditDocumentExample.DUST))
        {
            output.write(EditDocumentExample.edit(file()).toBytes());
        }

        final ParticleDefinition dust = ParticleLoader.load(new Resources(memory), EditDocumentExample.DUST);

        assertEquals(EditDocumentExample.NEW_DRAG, (long) dust.getDrag());
        assertEquals(new ParticleRange(0.5, 1.5), dust.getSpeed());
        assertEquals(8.0, dust.getRate());
    }

    /**
     * A file whose drag is no longer the old value refuses the gesture by its test.
     */
    @Test
    void testChangedBase()
    {
        final byte[] changed = EditDocumentExample.DUST_FILE.replace("\"drag\": 4", "\"drag\": 5")
                                                            .getBytes(StandardCharsets.UTF_8);

        final DefinitionException error = assertThrows(DefinitionException.class,
                                                       () -> EditDocumentExample.edit(changed));

        assertEquals("Operation 0 (test): the value differs (particles/dust.json:0:0, $.drag)", error.getMessage());
    }

    /**
     * The journal keeps the gesture with the key and the hash of the file it applied to; written and read again, it
     * replays on another copy of the file with the same hash: the copy ends as the file edited.
     */
    @Test
    void testJournalSameBase()
    {
        final Journal journal = EditDocumentExample.recordGesture(file());
        final Journal read = Journal.read(journal.toBytes(), "journal.json");

        final ReplayResult result = EditDocumentExample.replay(read, file());

        assertEquals(1, journal.size());
        assertEquals("particles/dust.json", journal.get(0).getDocument());
        assertEquals(0, journal.get(0).getRevision());
        assertEquals(EditDocumentExample.open(file()).getHash(), journal.get(0).getBase());
        assertEquals(1, result.getApplied());
        assertEquals("", result.getEntries().get(0).reason());
    }

    /**
     * A copy whose drag changed has another hash: the test of the recorded gesture fails and the group is skipped,
     * with its reason; a copy with another value elsewhere applies it, its test passing.
     */
    @Test
    void testJournalChangedBase()
    {
        final Journal journal = EditDocumentExample.recordGesture(file());
        final byte[] drag = EditDocumentExample.DUST_FILE.replace("\"drag\": 4", "\"drag\": 5")
                                                         .getBytes(StandardCharsets.UTF_8);
        final byte[] rate = EditDocumentExample.DUST_FILE.replace("\"rate\": 8", "\"rate\": 9")
                                                         .getBytes(StandardCharsets.UTF_8);

        final ReplayResult skipped = EditDocumentExample.replay(journal, drag);
        final ReplayResult applied = EditDocumentExample.replay(journal, rate);

        assertEquals(1, skipped.getSkipped());
        assertEquals("the base differs and a test failed at /drag", skipped.getEntries().get(0).reason());
        assertEquals(1, applied.getApplied());
    }

    /**
     * The example runs headless.
     */
    @Test
    void testMain()
    {
        assertDoesNotThrow(() -> EditDocumentExample.main(new String[0]));
    }
}
