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
package com.b3dgs.lionengine.examples.editor;

import java.io.File;
import java.io.PrintStream;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorLauncher;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.ViewScene;
import com.b3dgs.lionengine.editor.view.ViewPictures;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;

/**
 * The view a game gives the editor for a format of its own (REQ-EDIT-012, REQ-EDIT-006, ADR-0480): a swatch, the file
 * of one color ({@value #FORMAT}).
 *
 * <p>
 * The extension of the game registers the format with its schema and its reader, then its view
 * ({@link EditorRegistry#addPreview(String, com.b3dgs.lionengine.editor.PreviewFactory)}): the scene the game draws the
 * file with, here a square of its color that covers the frame. The window of the editor, opened by
 * {@code SwingLauncher.run(args, GamePreviewExample::register)}, then shows a swatch beside its inspector, and the view
 * is created again at each change; the command {@code render} draws it without a window ({@link #run}).
 * </p>
 *
 * @since 11.0.0
 */
public final class GamePreviewExample
{
    /** Kind of the file. */
    public static final String FORMAT = "example.swatch";
    /** Newest version of the file. */
    public static final int VERSION = 1;

    /** The members of the file. */
    private static final Schema SCHEMA = new Schema();
    /** The header of the file. */
    private static final FormatHeader HEADER = SCHEMA.header(FORMAT, VERSION);
    /** The color. */
    private static final Parameter<Integer> COLOR = SCHEMA.color("color")
                                                          .description("Color of the swatch.")
                                                          .required();

    /**
     * Private constructor.
     */
    private GamePreviewExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * The extension of the game: its format, then the view of the format.
     *
     * @param registry The registry of the editor.
     */
    public static void register(EditorRegistry registry)
    {
        registry.addFormat(FORMAT, SCHEMA, file -> read(new Configuration(file.root().asObject())));
        registry.addPreview(FORMAT,
                            (document, editor, resources, textures, width, height) -> new Swatch(document,
                                                                                                 textures,
                                                                                                 width,
                                                                                                 height));
    }

    /**
     * Draws a swatch into a PNG with the command {@code render}, without a window.
     *
     * @param folder The project folder.
     * @param file The swatch file, in the folder.
     * @param output The PNG file to write.
     * @param out The standard output of the command.
     * @param err The standard error of the command.
     * @return The exit code of the command, {@code 0} when the picture is written.
     */
    public static int run(File folder, File file, File output, PrintStream out, PrintStream err)
    {
        final String[] args =
        {
            "render", file.getPath(), output.getPath(), folder.getPath()
        };
        return EditorLauncher.launch(args, out, err, new ViewPictures(), GamePreviewExample::register);
    }

    /**
     * Reads a swatch, as the game does.
     *
     * @param file The file.
     * @return The color, packed {@code 0xAARRGGBB}.
     * @throws com.b3dgs.lionengine.DefinitionException If the file is not a valid swatch.
     */
    private static int read(Configuration file)
    {
        HEADER.read(file);
        final int color = COLOR.readInt(file);
        file.checkAllRead();
        return color;
    }

    /**
     * The scene of a swatch: one pixel of its color, scaled to the frame.
     */
    private static final class Swatch implements ViewScene
    {
        /** The texture store of the view. */
        private final TextureStore textures;
        /** The texture of the color. */
        private final int texture;
        /** The width of the frame, in pixels. */
        private final int width;
        /** The height of the frame, in pixels. */
        private final int height;

        /**
         * Creates the scene.
         *
         * @param document The document of the swatch.
         * @param textures The texture store of the view.
         * @param width The width of the frame, in pixels.
         * @param height The height of the frame, in pixels.
         */
        Swatch(EditDocument document, TextureStore textures, int width, int height)
        {
            super();

            this.textures = textures;
            this.width = width;
            this.height = height;
            texture = textures.create(1, 1, new int[]
            {
                read(new Configuration(document.getRoot()))
            });
        }

        @Override
        public void update(double stepSeconds)
        {
            // A color does not move
        }

        @Override
        public void render(CommandBuffer buffer, double alpha)
        {
            buffer.add(texture, 0, 0, 1, 1).scale((float) width, (float) height);
        }

        @Override
        public void close()
        {
            textures.release(texture);
        }
    }
}
