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
package com.b3dgs.lionengine.editor.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * Test the groups of a click on a cell of the sheet tab (object-editors.md, "The sheet tab", ADR-0374): appended at the
 * end of the frames, the last occurrence removed, the durations per frame kept one per frame, a name escaped in the
 * pointer, nothing for a missing animation or cell.
 */
final class SheetFramesTest
{
    /** A sheet file with an animation named with a slash, one with durations per frame. */
    private static final String SHEET = """
        {
          "format": "lionengine.sheet",
          "version": 1,
          "image": "hero.png",
          "cellWidth": 16,
          "cellHeight": 16,
          "animations": {
            "a/b": {"frames": [1, 2, 1], "frameDuration": 0.1, "loop": "loop"},
            "hit": {"frames": [4, 5], "frameDuration": 0.2, "frameDurations": [0.1, 0.3], "loop": "once"}
          }
        }
        """;

    /**
     * Opens the test sheet beside the image of the hero sheet of a copy of the examples.
     *
     * @param temp The folder of the copy.
     * @return The document.
     * @throws IOException If a file cannot be copied or written.
     */
    private static EditDocument open(Path temp) throws IOException
    {
        Projects.copyExamples(temp);
        Files.writeString(temp.resolve("frames.json"), SHEET, StandardCharsets.UTF_8);
        final Workspace workspace = new Workspace(Projects.engine(), List.of(temp.toFile()));
        final File file = Projects.getFile(temp, "frames.json");
        return workspace.open(file);
    }

    /**
     * Test the group appending a frame: one operation at the end of the frames, a second one for the durations per
     * frame.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied or written.
     */
    @Test
    void testAppend(@TempDir Path temp) throws IOException
    {
        final EditDocument document = open(temp);
        final OperationGroup plain = SheetFrames.append(document, "a/b", 3);
        final OperationGroup durations = SheetFrames.append(document, "hit", 6);

        assertEquals("Add frame 3 to a/b", plain.getLabel());
        assertEquals(1, plain.size());
        assertEquals("/animations/a~1b/frames/-", plain.get(0).getPath().getText());
        assertEquals(3L, plain.get(0).getValue().asLong());
        assertEquals(2, durations.size());
        assertEquals("/animations/hit/frameDurations/-", durations.get(1).getPath().getText());
        assertEquals(JsonValue.Kind.DOUBLE, durations.get(1).getValue().getKind());
        assertEquals(0.2, durations.get(1).getValue().asDouble());
        assertNull(SheetFrames.append(document, "none", 1));
    }

    /**
     * Test the group removing a frame: its last occurrence, with its duration per frame.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied or written.
     */
    @Test
    void testRemove(@TempDir Path temp) throws IOException
    {
        final EditDocument document = open(temp);
        final OperationGroup plain = SheetFrames.remove(document, "a/b", 1);
        final OperationGroup durations = SheetFrames.remove(document, "hit", 4);

        assertEquals("Remove frame 1 from a/b", plain.getLabel());
        assertEquals(1, plain.size());
        assertEquals("/animations/a~1b/frames/2", plain.get(0).getPath().getText());
        assertEquals(2, durations.size());
        assertEquals("/animations/hit/frames/0", durations.get(0).getPath().getText());
        assertEquals("/animations/hit/frameDurations/0", durations.get(1).getPath().getText());
        assertNull(SheetFrames.remove(document, "a/b", 7));
        assertNull(SheetFrames.remove(document, "none", 1));
    }
}
