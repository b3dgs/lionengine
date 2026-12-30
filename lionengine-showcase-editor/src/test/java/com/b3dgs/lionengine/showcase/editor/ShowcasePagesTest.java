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
package com.b3dgs.lionengine.showcase.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.edit.page.PageArea;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.PagesPreview;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Tests of the interface page files of the showcase shown by the editor launcher of their game, with its theme and its
 * texts (ADR-0594, ADR-0619).
 */
final class ShowcasePagesTest
{
    /** The folder of the files of Bog and Bone, from the folder of this module. */
    private static final File GAME = new File("../lionengine-showcase/src/main/resources"
                                              + "/com/b3dgs/lionengine/showcase/bog");
    /** Width of the frame of the game, in pixels. */
    private static final int WIDTH = 640;
    /** Height of the frame of the game, in pixels. */
    private static final int HEIGHT = 360;

    /**
     * Creates the test.
     */
    ShowcasePagesTest()
    {
        super();
    }

    /**
     * The pause page of Bog and Bone is shown with its English texts, its options where the game draws them.
     *
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testPause() throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        new BogAndBoneEditor().register(registry);
        final Workspace workspace = new Workspace(registry, List.of(GAME));
        final File file = new File(GAME, "pages/pause.json");
        final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 256);
        final PagesPreview preview = new PagesPreview(workspace.open(file),
                                                      registry,
                                                      workspace.getLiveResources(file),
                                                      new TilesetTextures(),
                                                      WIDTH,
                                                      HEIGHT);
        assertEquals(List.of("pause"), preview.getPageIds());
        assertEquals(List.of("RESUME", "SURRENDER", "QUIT", "LEAVE"),
                     preview.getWidgets().stream().map(widget -> widget.getLabel().toString()).toList());
        assertEquals(new PageArea(330, 169, 120, 19), preview.getAreas().get(0));
        assertEquals(new PageArea(330, 188, 120, 19), preview.getAreas().get(1));
        preview.render(commands, 0.0);
        assertTrue(commands.size() > "RESUME".length());
        preview.close();
    }
}
