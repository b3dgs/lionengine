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
package com.b3dgs.lionengine.editor.inspector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.page.PageEdits;
import com.b3dgs.lionengine.editor.view.page.PagesFile;

/**
 * Tests of {@link InspectorModel#ofElement}, the inspector of one page or one widget of a file (REQ-EDIT-012,
 * ADR-0594).
 */
final class InspectorElementTest
{
    /** The second widget of the first page. */
    private static final JsonPointer QUIT = JsonPointer.parse("/pages/0/widgets/1");

    /** The workspace. */
    private Workspace workspace;
    /** The file. */
    private File file;

    /**
     * Creates the test.
     */
    InspectorElementTest()
    {
        super();
    }

    /**
     * Opens the file of the pages.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    private void open(Path temp) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        file = temp.resolve("menu.json").toFile();
        Files.write(file.toPath(), PagesFile.TEXT.getBytes(StandardCharsets.UTF_8));
        workspace = new Workspace(registry, List.of(temp.toFile()));
        workspace.open(file);
    }

    /**
     * Tests the rows of a widget: its members, their value, and a change written at the widget only.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testWidget(@TempDir Path temp) throws IOException
    {
        open(temp);
        final InspectorModel model = InspectorModel.ofElement(workspace, file, QUIT);
        final InspectorRow first = model.getRows().get(0);
        final InspectorRow label = model.getRows().get(1);

        assertEquals("id", first.getName());
        assertEquals("quit", first.getValue().asString());

        model.change(label, JsonValue.of("LEAVE"));

        assertEquals("LEAVE", QUIT.child("label").find(workspace.getDocument(file).getRoot()).asString());
        assertEquals("PLAY",
                     JsonPointer.parse("/pages/0/widgets/0/label").find(workspace.getDocument(file).getRoot()).asString());
    }

    /**
     * Tests a widget removed: the inspector has no row, and has them again once undone.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testRemoved(@TempDir Path temp) throws IOException
    {
        open(temp);
        final InspectorModel model = InspectorModel.ofElement(workspace, file, QUIT);
        workspace.apply(file, PageEdits.of(workspace.getDocument(file), 0).remove(1));
        model.refresh();

        assertTrue(model.getRows().isEmpty());

        workspace.undo(file);
        model.refresh();

        assertEquals("id", model.getRows().get(0).getName());
    }

    /**
     * Tests the pointers refused: none, one that names no list of objects, a member the format has not.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testRefused(@TempDir Path temp) throws IOException
    {
        open(temp);
        final JsonPointer pages = JsonPointer.parse("/pages");

        assertThrows(IllegalArgumentException.class, () -> InspectorModel.ofElement(workspace, file, null));
        assertThrows(IllegalArgumentException.class, () -> InspectorModel.ofElement(workspace, file, pages));
    }
}
