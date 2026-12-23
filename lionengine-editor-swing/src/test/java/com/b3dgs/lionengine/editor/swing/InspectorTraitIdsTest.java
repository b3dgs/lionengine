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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.JButton;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;

/**
 * Test the add of a trait to an object definition in the {@link InspectorPanel} (object-editors.md, "Data of the game",
 * ADR-0370): the key of the new entry chosen among the trait ids of the registry not in the file, one group per add.
 */
final class InspectorTraitIdsTest
{
    /** The name of the add button of the traits. */
    private static final String ADD = "/traits" + StructureEditors.ADD;
    /** The id of the transformable trait. */
    private static final String TRANSFORMABLE = "lionengine:transformable";
    /** The id of the depth trait. */
    private static final String DEPTH = "lionengine:depth";
    /** An object definition with one trait. */
    private static final String OBJECT = """
        {
          "format": "lionengine.object",
          "version": 1,
          "traits": {"lionengine:transformable": {}}
        }
        """;

    /**
     * Returns the traits of the document of a file.
     *
     * @param workspace The workspace.
     * @param file The file, opened.
     * @return The map of the traits.
     */
    private static JsonObject traits(Workspace workspace, File file)
    {
        return workspace.getDocument(file).getRoot().get("traits").asObject();
    }

    /**
     * Test the trait ids offered when a trait is added: the ids not in the file, the one chosen added in one group,
     * then no longer offered.
     *
     * @param temp The folder of the file.
     * @throws IOException If the file cannot be written or read.
     */
    @Test
    void testTraitAdded(@TempDir Path temp) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final File file = temp.resolve("bomb.json").toFile();
        Files.writeString(file.toPath(), OBJECT, StandardCharsets.UTF_8);
        final Workspace workspace = new Workspace(registry, List.of(temp.toFile()));
        workspace.open(file);
        final FakeInspectorDialogs dialogs = new FakeInspectorDialogs();
        final InspectorPanel panel = InspectorPanel.create(new InspectorModel(workspace, file),
                                                           Map.of(),
                                                           component -> dialogs,
                                                           ObjectDefinition.FORMAT);
        final List<String> offered = new ArrayList<>(registry.getTraits().getIds());
        offered.remove(TRANSFORMABLE);
        final List<String> first = List.copyOf(offered);
        offered.remove(DEPTH);

        dialogs.setChosen(DEPTH);
        KindsFile.get(panel, ADD, JButton.class).doClick();

        assertTrue(traits(workspace, file).has(DEPTH));
        assertEquals(1, workspace.getDocument(file).getRevision());

        dialogs.setChosen(null);
        KindsFile.get(panel, ADD, JButton.class).doClick();

        assertTrue(traits(workspace, file).has(offered.get(0)));
        assertEquals(List.of("choose " + first, "choose " + offered), dialogs.getQuestions());
        workspace.undo(file);
        assertFalse(traits(workspace, file).has(offered.get(0)));
        assertTrue(traits(workspace, file).has(DEPTH));
    }
}
