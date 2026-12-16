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
package com.b3dgs.lionengine.examples.editor.level;

import java.io.File;
import java.io.PrintStream;

import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.view.ViewPictures;

/**
 * The picture of a level drawn by the command {@code render} of the editor, without a window and without a display
 * (editor-agents.md decision 1, REQ-EDIT-010, REQ-EDIT-006, ADR-0414).
 *
 * <p>
 * A launcher gives the registry the pictures of the views of the engine ({@link ViewPictures}, which the launcher of
 * the window, {@code SwingLauncher}, gives by itself), the engine formats and the game data of its levels, here those
 * of {@link LevelPreviewExample}; then {@code render <file> <out.png> <folder>} draws the level {@value #LEVEL} of the
 * project folder as the level tab of the window draws it, whole at the scale of the game
 * ({@value LevelPreviewExample#PIXELS_PER_METER} pixels per meter: the 8 by 3 cells of one meter give 256 by 96
 * pixels), and writes it as a PNG. {@code --size <width>x<height>} gives another size, {@code --steps <count>} runs the
 * view for some fixed steps before the frame (the particles of an emitter need some). The exit code is {@code 0} when
 * the file is written, {@code 1} when the level is invalid, {@code 2} on a usage, input or output error.
 * </p>
 *
 * @since 11.0.0
 */
public final class LevelPictureExample
{
    /** Path of the level file in the project folder. */
    public static final String LEVEL = LevelPreviewExample.LEVEL;

    /**
     * Private constructor.
     */
    private LevelPictureExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Draws the level of a project into a PNG.
     *
     * @param folder The project folder, holding {@value #LEVEL}, the files it names and their images.
     * @param output The PNG file to write.
     * @param out The standard output of the command.
     * @param err The standard error of the command.
     * @return The exit code of the command.
     */
    public static int run(File folder, File output, PrintStream out, PrintStream err)
    {
        // #region level-picture
        final String[] args =
        {
            "render", new File(folder, LEVEL).getPath(), output.getPath(), folder.getPath()
        };
        return EditorLauncher.launch(args,
                                     out,
                                     err,
                                     registry -> registry.setPictures(new ViewPictures()),
                                     new EngineExtension(),
                                     LevelPictureExample::register);
        // #endregion level-picture
    }

    /**
     * The extension of the game: the game data of its levels.
     *
     * @param registry The registry.
     */
    private static void register(EditorRegistry registry)
    {
        LevelPreviewData.register(registry);
    }
}
