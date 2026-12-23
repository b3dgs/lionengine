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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorExtension;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.ViewPictures;
import com.b3dgs.lionengine.graphics.PixelBuffer;

/**
 * Test of the render parity of the command {@code render} (editor-agents.md, "The command render", ADR-0414,
 * REQ-EDIT-006): the picture of the meadow of the examples drawn by {@link ViewPictures} at the logical frame of the
 * window has the pixels of the level tab of the window, its {@link ViewPanel}; the launcher gives the pictures to the
 * registry of a command.
 */
final class RenderParityTest
{
    /** Opaque alpha. */
    private static final int OPAQUE = 0xFF00_0000;

    /**
     * The picture of a level has the pixels of the view of the window.
     *
     * @param temp The project.
     * @throws IOException If a file cannot be copied or read.
     */
    @Test
    void testLevel(@TempDir Path temp) throws IOException
    {
        final File level = LevelFiles.copyMeadow(temp);
        final EditorRegistry registry = LevelFiles.registry();
        final Workspace workspace = new Workspace(registry, List.of(temp.toFile()));
        final EditDocument document = workspace.open(level);
        final ViewPanel panel = PreviewViews.open(workspace, level, () -> 0L);
        try
        {
            panel.iterate();
            final BufferedImage frame = panel.getFrame();
            final PixelBuffer picture = new ViewPictures().draw(document,
                                                                registry,
                                                                workspace.getResources(level),
                                                                frame.getWidth(),
                                                                frame.getHeight(),
                                                                0);
            int colored = 0;
            for (int y = 0; y < frame.getHeight(); y++)
            {
                for (int x = 0; x < frame.getWidth(); x++)
                {
                    final int pixel = frame.getRGB(x, y);
                    assertEquals(pixel, OPAQUE | picture.getPixel(x, y), x + "," + y);
                    if (pixel != OPAQUE)
                    {
                        colored++;
                    }
                }
            }
            assertTrue(colored > 0);
        }
        finally
        {
            panel.close();
        }
    }

    /**
     * The extensions of a command run by the launcher start with the pictures of the views of the engine.
     */
    @Test
    void testPictures()
    {
        final EditorExtension[] extensions = SwingLauncher.withPictures(registry -> registry.setPixelsPerMeter(1.0));
        assertEquals(2, extensions.length);
        final EditorRegistry registry = new EditorRegistry();
        for (final EditorExtension extension : extensions)
        {
            extension.register(registry);
        }
        assertTrue(registry.getPictures() instanceof ViewPictures);
        assertTrue(EditorLauncher.createRegistry(new ViewPictures()).getPictures() instanceof ViewPictures);
    }
}
