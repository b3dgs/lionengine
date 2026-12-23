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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JComponent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.editor.view.GamePreview;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Test the tab of a format of the game that registered its view (ADR-0480), without display: the inspector beside the
 * view, the view created again after a change of its document, or of another file it reads, as edited.
 */
final class GameTabTest
{
    /** The format of the game. */
    private static final String FORMAT = "test.note";
    /** A note that names another. */
    private static final String FIRST = """
        {"format": "test.note", "version": 1, "text": "a", "next": "b.json"}""";
    /** The note named. */
    private static final String SECOND = """
        {"format": "test.note", "version": 1, "text": "b", "next": "a.json"}""";

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The registry. */
    private final EditorRegistry registry = Projects.engine();
    /** The shell. */
    private final EditorShell shell = new EditorShell(registry, new EditorState(), dialogs);

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Opens a note; the view reads the note it names.
     *
     * @param temp The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testTab(@TempDir Path temp) throws IOException
    {
        final File first = Files.writeString(temp.resolve("a.json"), FIRST, StandardCharsets.UTF_8).toFile();
        final File second = Files.writeString(temp.resolve("b.json"), SECOND, StandardCharsets.UTF_8).toFile();
        registry.addFormat(FORMAT, file -> file.root().asObject());
        registry.addPreview(FORMAT,
                            (document, editor, resources, textures, width, height) -> new Note(document, resources));
        shell.setClock(() -> 0L);
        shell.setInspectorDialogs(component -> new FakeInspectorDialogs());
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(first);

        final JComponent content = shell.getTabs().getContent(first);
        final GameTab tab = assertInstanceOf(GameTab.class, TabContents.getTab(content), dialogs.getCalls()::toString);
        assertEquals(GameTab.NAME_GAME, content.getName());
        assertNotNull(KindsFile.find(content, PreviewPane.NAME_VIEW));
        assertNotNull(KindsFile.find(content, ViewControls.NAME_PLAY));
        assertNotNull(InspectorPanel.of(tab.getInspector()));
        assertSame(tab.getPane().getComponent(), content);
        assertEquals("ab", text(tab));

        shell.getWorkspace().apply(first, write("/text", "c"));
        assertEquals("cb", text(tab));
        shell.getWorkspace().open(second);
        shell.getWorkspace().apply(second, write("/text", "d"));
        assertEquals("cd", text(tab), "the other note as edited, not saved");

        shell.getWorkspace().apply(first, write("/next", "missing.json"));
        assertTrue(tab.getRefusal().isVisible());
        assertTrue(tab.getRefusal().getText().startsWith(RefusalLine.NOT_SHOWN), tab.getRefusal().getText());
        assertEquals("cd", text(tab));
        shell.undo();
        assertFalse(tab.getRefusal().isVisible());
    }

    /**
     * Creates the change of a text.
     *
     * @param pointer The pointer.
     * @param text The text.
     * @return The change.
     */
    private static OperationGroup write(String pointer, String text)
    {
        return new OperationGroup(List.of(Operation.replace(pointer, text)));
    }

    /**
     * Returns the text of the view.
     *
     * @param tab The tab.
     * @return The text of the note, then of the one it names.
     */
    private static String text(GameTab tab)
    {
        return ((Note) ((GamePreview) tab.getView().getView().getScene()).getScene()).text;
    }

    /**
     * The view of a note, which draws nothing.
     */
    private static final class Note implements ViewScene
    {
        /** The text of the note, then of the one it names. */
        private final String text;

        /**
         * Creates the view.
         *
         * @param document The note.
         * @param resources The resources of its file.
         */
        Note(EditDocument document, Resources resources)
        {
            final ResourceKey next = new ResourceKey(document.getRoot().get("next").asString());
            text = document.getRoot().get("text").asString()
                   + resources.readJson(next, new JsonReader()).asObject().get("text").asString();
        }

        @Override
        public void update(double stepSeconds)
        {
            // Nothing moves
        }

        @Override
        public void render(CommandBuffer buffer, double alpha)
        {
            // Nothing drawn
        }
    }
}
