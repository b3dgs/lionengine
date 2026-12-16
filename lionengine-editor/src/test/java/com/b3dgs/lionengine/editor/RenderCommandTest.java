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
package com.b3dgs.lionengine.editor;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.ViewPictures;
import com.b3dgs.lionengine.editor.view.ViewPlatform;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngDecoder;
import com.b3dgs.lionengine.render.FrameSource;
import com.b3dgs.lionengine.render.awt.AwtRenderBackend;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Test of the command {@code render} (editor-agents.md decision 1, ADR-0414): a level of the examples drawn at its
 * whole size with the pixels of the view of the window, an object, a sprite sheet and a particle file after steps,
 * and each exit code with nothing written.
 */
final class RenderCommandTest
{
    /** The folder of the resources of the examples. */
    private static final File EXAMPLES = new File("../lionengine-examples/src/main/resources/com/b3dgs/lionengine/examples");
    /** The level. */
    private static final String LEVEL = "level/meadow.json";
    /** The object. */
    private static final String CRATE = "editor/objects/crate.json";
    /** The particles. */
    private static final String DUST = "editor/particles/dust.json";
    /** The sheet. */
    private static final String HERO = "hero.json";
    /** The tileset, a format without picture. */
    private static final String TILESET = "tilemap/tileset/meadow.json";
    /** The files of the project. */
    private static final List<String> FILES = List.of(LEVEL,
                                                      TILESET,
                                                      "tutorial/platformer/images/tiles.png",
                                                      CRATE,
                                                      DUST,
                                                      "graphics/background/valley.json",
                                                      "floor/clouds.png",
                                                      "floor/floor.png",
                                                      "floor/mountains.png");
    /** Pixels per meter of the project. */
    private static final int SCALE = 32;
    /** Width of the meadow in pixels: 8 cells of 1 meter. */
    private static final int LEVEL_WIDTH = 8 * SCALE;
    /** Height of the meadow in pixels: 3 cells of 1 meter. */
    private static final int LEVEL_HEIGHT = 3 * SCALE;
    /** Output file. */
    private static final String OUT = "out.png";
    /** Steps of the particles. */
    private static final String STEPS = "30";
    /** Width of a small picture. */
    private static final int SMALL_WIDTH = 64;
    /** Height of a small picture. */
    private static final int SMALL_HEIGHT = 48;
    /** Size of a small picture. */
    private static final String SMALL = SMALL_WIDTH + "x" + SMALL_HEIGHT;

    /**
     * The extension of the project: the views of the engine, the engine formats, the game data of the examples, the
     * scale and the sprite of the crate.
     *
     * @param registry The registry.
     */
    private static void register(EditorRegistry registry)
    {
        registry.setPictures(new ViewPictures());
        new EngineExtension().register(registry);
        new ExamplesGame().register(registry);
        registry.setPixelsPerMeter(SCALE);
        registry.addObjectSprite(new ResourceKey(CRATE), new ResourceKey(HERO), "walk");
    }

    /**
     * Copies the files of the project.
     *
     * @param folder The folder.
     * @throws IOException If a copy fails.
     */
    private static void copy(Path folder) throws IOException
    {
        for (final String path : FILES)
        {
            final Path target = folder.resolve(path);
            Files.createDirectories(target.getParent());
            Files.copy(new File(EXAMPLES, path).toPath(), target);
        }
        for (final String path : List.of(HERO, "hero.png"))
        {
            Files.copy(new File(EXAMPLES, "editor/" + path).toPath(), folder.resolve(path));
        }
    }

    /**
     * Runs the command.
     *
     * @param args The arguments after {@code render}.
     * @return The launch.
     */
    private static Launch render(String... args)
    {
        final String[] all = new String[args.length + 1];
        all[0] = "render";
        System.arraycopy(args, 0, all, 1, args.length);
        return Launch.run(all, RenderCommandTest::register);
    }

    /**
     * Reads a PNG.
     *
     * @param file The file.
     * @return The pixels.
     * @throws IOException If it cannot be read.
     */
    private static PixelBuffer read(Path file) throws IOException
    {
        try (InputStream input = Files.newInputStream(file))
        {
            return new PngDecoder().decode(input);
        }
    }

    /**
     * Counts the colors of a picture.
     *
     * @param picture The picture.
     * @return The colors.
     */
    private static int colors(PixelBuffer picture)
    {
        final Set<Integer> colors = new HashSet<>();
        for (final int pixel : picture.copyPixels())
        {
            colors.add(Integer.valueOf(pixel));
        }
        return colors.size();
    }

    /**
     * Draws the frame of the level as the window does: its view at the frame size, captured after one frame.
     *
     * @param folder The project.
     * @param width The width.
     * @param height The height.
     * @return The pixels.
     * @throws IOException If the level cannot be read.
     */
    private static int[] window(Path folder, int width, int height) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        register(registry);
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));
        final File file = folder.resolve(LEVEL).toFile();
        final EditDocument document = workspace.open(file);
        final ViewPlatform platform = new ViewPlatform(width, height, new Log().getSink());
        final AwtRenderBackend backend = new AwtRenderBackend(platform);
        platform.attach(backend);
        final EngineView view = new EngineView(backend,
                                               width,
                                               height,
                                               created -> new LevelPreview(document,
                                                                           registry,
                                                                           workspace.getResources(file),
                                                                           created.getTextureStore(),
                                                                           width,
                                                                           height),
                                               () -> 0L,
                                               new Log());
        final int[] pixels = new int[width * height];
        view.setFrameListener(presented -> presented.capture(FrameSource.LOGICAL, pixels));
        platform.start(view.getLoop(), view.getLoop().getInbox());
        platform.iterate();
        view.close();
        platform.close();
        return pixels;
    }

    /**
     * A level is drawn whole at scale 1, with the pixels of the view the window shows.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testLevel(@TempDir Path folder) throws IOException
    {
        copy(folder);
        final Path out = folder.resolve(OUT);
        final Launch launch = render(folder.resolve(LEVEL).toString(), out.toString(), folder.toString());

        assertEquals(CommandLine.SUCCESS, launch.code(), launch::toString);
        assertEquals("Wrote " + out + ".\n", launch.out());
        final PixelBuffer picture = read(out);
        assertEquals(LEVEL_WIDTH, picture.getWidth());
        assertEquals(LEVEL_HEIGHT, picture.getHeight());
        assertTrue(colors(picture) > 2);
        assertArrayEquals(window(folder, LEVEL_WIDTH, LEVEL_HEIGHT), picture.copyPixels());
    }

    /**
     * An object, a sheet and a particle file are drawn at the default size or the size given; the steps move the
     * particles.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testDefinitions(@TempDir Path folder) throws IOException
    {
        copy(folder);
        final Path out = folder.resolve(OUT);
        assertEquals(CommandLine.SUCCESS, render(folder.resolve(CRATE).toString(), out.toString(), folder.toString()).code());
        final PixelBuffer crate = read(out);
        assertEquals(DocumentPicture.DEFAULT_WIDTH, crate.getWidth());
        assertEquals(DocumentPicture.DEFAULT_HEIGHT, crate.getHeight());
        assertTrue(colors(crate) > 1);

        assertEquals(CommandLine.SUCCESS,
                     render(RenderCommand.SIZE, SMALL, folder.resolve(HERO).toString(), out.toString(), folder.toString())
                                                                                                                   .code());
        final PixelBuffer hero = read(out);
        assertEquals(SMALL_WIDTH, hero.getWidth());
        assertEquals(SMALL_HEIGHT, hero.getHeight());
        assertTrue(colors(hero) > 1);

        final String dust = folder.resolve(DUST).toString();
        assertEquals(CommandLine.SUCCESS, render(dust, out.toString(), RenderCommand.SIZE, SMALL, folder.toString()).code());
        final int[] still = read(out).copyPixels();
        assertEquals(CommandLine.SUCCESS,
                     render(dust, out.toString(), RenderCommand.STEPS, STEPS, RenderCommand.SIZE, SMALL, folder.toString())
                                                                                                                   .code());
        assertNotEquals(colors(read(out)), 0);
        assertFalse(java.util.Arrays.equals(still, read(out).copyPixels()));
    }

    /**
     * A usage, input or output error exits with 2, an invalid file with 1, and nothing is written.
     *
     * @param folder The project.
     * @throws IOException If a file fails.
     */
    @Test
    void testErrors(@TempDir Path folder) throws IOException
    {
        copy(folder);
        final Path out = folder.resolve(OUT);
        final String level = folder.resolve(LEVEL).toString();
        final String project = folder.toString();
        final String output = out.toString();

        assertEquals(CommandLine.USAGE, render(folder.resolve(TILESET).toString(), output, project).code());
        assertEquals(CommandLine.USAGE, render(RenderCommand.SIZE, "0x5", level, output, project).code());
        assertEquals(CommandLine.USAGE, render(RenderCommand.SIZE, "4097x1", level, output, project).code());
        assertEquals(CommandLine.USAGE, render(RenderCommand.SIZE, "12", level, output, project).code());
        assertEquals(CommandLine.USAGE, render(RenderCommand.SIZE, "99999999999x1", level, output, project).code());
        assertEquals(CommandLine.USAGE, render(RenderCommand.STEPS, "-1", level, output, project).code());
        assertEquals(CommandLine.USAGE, render(RenderCommand.STEPS, "1", RenderCommand.STEPS, "1", level, output, project)
                                                                                                                  .code());
        assertEquals(CommandLine.USAGE, render(level, output, project, RenderCommand.SIZE).code());
        assertEquals(CommandLine.USAGE, render("--other", "1", level, output, project).code());
        assertEquals(CommandLine.USAGE, render(level, output, folder.resolve("missing").toString()).code());
        assertEquals(CommandLine.USAGE, render(folder.resolve("missing.json").toString(), output, project).code());
        assertEquals(CommandLine.USAGE, render(level, output).code());
        assertFalse(Files.exists(out));

        final Launch none = Launch.engine("render", level, output, project);
        assertEquals(CommandLine.USAGE, none.code());
        assertEquals(DocumentPicture.NO_PICTURES + "\n", none.err());
        assertFalse(Files.exists(out));

        final Launch unwritable = render(level, folder.resolve("none/out.png").toString(), project);
        assertEquals(CommandLine.USAGE, unwritable.code());
        assertTrue(unwritable.err().startsWith("Cannot write "), unwritable::toString);

        Files.writeString(folder.resolve(LEVEL), """
            {"format": "lionengine.level", "version": 1, "width": 0, "height": 3, "layers": []}
            """, StandardCharsets.UTF_8);
        final Launch invalid = render(level, output, project);
        assertEquals(CommandLine.INVALID, invalid.code(), invalid::toString);
        assertTrue(invalid.out().startsWith(level + ':'), invalid::toString);
        assertFalse(Files.exists(out));
    }
}
