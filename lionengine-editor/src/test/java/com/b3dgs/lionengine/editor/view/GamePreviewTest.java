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
package com.b3dgs.lionengine.editor.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.PreviewFactory;
import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test the view a game registers for its format (ADR-0480): created by its factory, again at each change, the last one
 * kept when a change is refused; the names refused.
 */
final class GamePreviewTest
{
    /** The format of the game. */
    private static final String FORMAT = "test.dot";

    /** The scenes created. */
    private final List<Dot> scenes = new ArrayList<>();

    /**
     * Creates the scene of a document; a negative position is refused.
     *
     * @param document The document.
     * @return The scene, {@code null} at the position 9.
     */
    private Dot create(EditDocument document)
    {
        final long x = document.getRoot().get("x").asLong();
        if (x < 0)
        {
            throw new IllegalArgumentException("Outside: " + x);
        }
        final Dot dot = x == 9L ? null : new Dot();
        scenes.add(dot);
        return dot;
    }

    /**
     * The view follows its document.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be written.
     */
    @Test
    void testReload(@TempDir Path folder) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        registry.addFormat(FORMAT, file -> file.root().asObject());
        final File file = Files.writeString(folder.resolve("dot.json"),
                                            "{\"format\": \"test.dot\", \"version\": 1, \"x\": 1}",
                                            StandardCharsets.UTF_8)
                               .toFile();
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));
        final EditDocument document = workspace.open(file);
        final TextureStore textures = new RecordingBackend().getTextureStore();
        assertFalse(PreviewScenes.has(registry, FORMAT));
        final Resources resources = workspace.getResources(file);
        assertThrows(IllegalArgumentException.class,
                     () -> new GamePreview(document, registry, resources, textures, 4, 4));

        registry.addPreview(FORMAT, (shown, editor, files, store, width, height) -> create(shown));
        assertTrue(PreviewScenes.has(registry, FORMAT));
        assertTrue(new ViewPictures().isDrawn(registry, FORMAT));
        final ViewScene view = PreviewScenes.create(document, registry, resources, textures, 4, 4);
        final GamePreview preview = assertInstanceOf(GamePreview.class, view);
        final Dot first = scenes.get(0);
        assertSame(first, preview.getScene());
        preview.update(1.0);
        preview.render(new CommandBuffer(4, 4, 1), 0.0);
        assertEquals(1, first.steps);
        assertEquals(1, first.frames);

        move(workspace, file, 2L);
        assertTrue(preview.reload(document));
        assertTrue(first.closed);
        assertNotSame(first, preview.getScene());
        move(workspace, file, -1L);
        assertFalse(preview.reload(document));
        assertEquals("Outside: -1", preview.getRefusal());
        move(workspace, file, 9L);
        assertFalse(preview.reload(document));
        assertNotNull(preview.getRefusal());
        assertFalse(scenes.get(1).closed, "the last view stays shown");
        move(workspace, file, 3L);
        assertTrue(preview.reload(document));
        assertNull(preview.getRefusal());
        preview.close();
        assertTrue(scenes.get(3).closed);
    }

    /**
     * Moves the dot.
     *
     * @param workspace The workspace.
     * @param file The file.
     * @param x The position.
     */
    private static void move(Workspace workspace, File file, long x)
    {
        workspace.apply(file, new OperationGroup(List.of(Operation.replace("/x", x))));
    }

    /**
     * A view is registered once, for a format of a game.
     */
    @Test
    void testRegistration()
    {
        final EditorRegistry registry = new EditorRegistry();
        final PreviewFactory factory = (document, editor, resources, textures, width, height) -> new Dot();
        assertNull(registry.getPreview(null));
        assertNull(registry.getPreview(FORMAT));
        registry.addPreview(FORMAT, factory);
        assertSame(factory, registry.getPreview(FORMAT));
        assertThrows(IllegalArgumentException.class, () -> registry.addPreview(FORMAT, factory));
        assertThrows(IllegalArgumentException.class, () -> registry.addPreview("test.other", null));
        assertThrows(IllegalArgumentException.class, () -> registry.addPreview("lionengine.level", factory));
        assertThrows(IllegalArgumentException.class, () -> registry.addPreview("", factory));
    }

    /**
     * The scene of a dot.
     */
    private static final class Dot implements ViewScene
    {
        /** The steps run. */
        private int steps;
        /** The frames drawn. */
        private int frames;
        /** {@code true} once closed. */
        private boolean closed;

        @Override
        public void update(double stepSeconds)
        {
            steps++;
        }

        @Override
        public void render(CommandBuffer buffer, double alpha)
        {
            frames++;
        }

        @Override
        public void close()
        {
            closed = true;
        }
    }
}
