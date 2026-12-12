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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.SheetPreview;
import com.b3dgs.lionengine.examples.graphics.AnimationDefinitionExample;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test of {@link SheetPreviewExample}, and the render parity of the sheet preview of the editor and of a game
 * (REQ-EDIT-006, ADR-0330 decision 9, ADR-0371): for the same file, animation and steps, the scene of the preview in
 * its animation mode gives the render commands a game gives with the sheet loaded by {@link SheetLoader}, as
 * {@link AnimationDefinitionExample} loads it, and an {@link AnimatedSprite} drawn at the same place, through the
 * recording backend.
 */
final class SheetPreviewExampleTest
{
    /** The folder of the editor examples, which holds the hero sheet, in the class path. */
    private static final String SHEETS = "/com/b3dgs/lionengine/examples/editor/";
    /** Path of the image of the sheet in the project folder. */
    private static final String IMAGE = "hero.png";
    /** Steps compared. */
    private static final int STEPS = 60;
    /** Initial capacity of the buffer of the game. */
    private static final int CAPACITY = 8;
    /** Width of the cells in the file. */
    private static final int CELL = 16;

    /**
     * Copies the hero sheet of the examples into a project folder.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be copied.
     */
    private static void copyHero(Path folder) throws IOException
    {
        for (final String path : List.of(SheetPreviewExample.HERO, IMAGE))
        {
            final Path target = folder.resolve(path);
            try (InputStream input = SheetPreviewExampleTest.class.getResourceAsStream(SHEETS + path))
            {
                Files.copy(input, target);
            }
        }
    }

    /**
     * Runs the preview of the editor over the hero file in its animation mode, one frame after each step, as the
     * example does.
     *
     * @param folder The project folder.
     * @param animation The animation played.
     * @param backend The backend that records the frames.
     * @throws IOException If the file cannot be read.
     */
    private static void preview(Path folder, String animation, RecordingBackend backend) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));
        final EditDocument document = workspace.open(folder.resolve(SheetPreviewExample.HERO).toFile());
        final Resources resources = new Resources(new FileProvider(folder.toFile()));
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        final EngineView view = new EngineView(backend,
                                               width,
                                               height,
                                               renderer -> new SheetPreview(document,
                                                                            resources,
                                                                            renderer.getTextureStore(),
                                                                            width,
                                                                            height),
                                               () -> 0L,
                                               new Log());
        final SheetPreview preview = (SheetPreview) view.getScene();
        preview.setMode(SheetPreview.Mode.ANIMATION);
        preview.selectAnimation(animation);
        view.pause();
        for (int i = 0; i < STEPS; i++)
        {
            view.step();
            view.getLoop().iterate();
        }
        view.close();
    }

    /**
     * Runs a game over the hero file: the sheet loaded as {@link AnimationDefinitionExample} loads it, under its key
     * {@link AnimationDefinitionExample#HERO}, the animation played on an animated sprite drawn at the center of the
     * default logical frame of the editor, one frame after each step.
     *
     * @param resources The resources of the game, serving the hero file under {@link AnimationDefinitionExample#HERO}
     *            and its image.
     * @param animation The animation played.
     * @param backend The backend that records the frames.
     */
    private static void game(Resources resources, String animation, RecordingBackend backend)
    {
        final int width = EditorRegistry.DEFAULT_LOGICAL_WIDTH;
        final int height = EditorRegistry.DEFAULT_LOGICAL_HEIGHT;
        final CommandBuffer buffer = new CommandBuffer(width, height, CAPACITY);
        final SheetGroup group = new SheetGroup(new ImageCache(resources, backend.getTextureStore()));
        final SpriteSheet hero = new SheetLoader(resources).load(group, AnimationDefinitionExample.HERO);
        final AnimatedSprite sprite = new AnimatedSprite(new Sprite(hero));
        sprite.play(hero.getAnimation(animation));
        for (int i = 0; i < STEPS; i++)
        {
            sprite.update(LoopConfig.DEFAULT.stepSeconds());
            buffer.clear();
            sprite.render(buffer, width * 0.5, height * 0.5);
            backend.present(buffer);
        }
        group.release();
    }

    /**
     * Returns the commands of every frame recorded, as text: every field a sprite command sets.
     *
     * @param backend The backend.
     * @return One text per command, frame by frame.
     */
    private static List<String> describe(RecordingBackend backend)
    {
        final List<String> commands = new ArrayList<>();
        for (int frame = 0; frame < backend.getFrameCount(); frame++)
        {
            commands.add("frame " + frame);
            for (final RecordedCommand command : backend.getFrame(frame))
            {
                commands.add(command.getTexture() + " " + command.getSourceX() + " " + command.getSourceY() + " "
                             + command.getSourceWidth() + " " + command.getSourceHeight() + " " + command.getX() + " "
                             + command.getY() + " " + command.getScaleX() + " " + command.getScaleY() + " "
                             + command.getRotation() + " " + command.getPivotX() + " " + command.getPivotY() + " "
                             + Integer.toHexString(command.getTint()) + " " + command.getAlpha() + " "
                             + command.getLayer() + " " + command.getBlend() + " " + command.getNormalMap());
            }
        }
        return commands;
    }

    /**
     * Writes the bytes of a file into memory.
     *
     * @param memory The memory provider.
     * @param key The key.
     * @param file The file.
     * @throws IOException If the file cannot be read or the bytes written.
     */
    private static void write(MemoryProvider memory, ResourceKey key, Path file) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(Files.readAllBytes(file));
        }
    }

    /**
     * Test the example: the walk changes frame before the change of its duration, keeps its frame and its time at the
     * change and stays on it after; the change of the width of the cells builds the sheet again; the document holds
     * both changes, the file on the disk none; one frame was presented after each step.
     *
     * @param folder The project folder.
     * @throws IOException If the files cannot be copied or read.
     */
    @Test
    void testRun(@TempDir Path folder) throws IOException
    {
        copyHero(folder);
        final RecordingBackend backend = new RecordingBackend();

        final SheetPreviewExample.Result result = SheetPreviewExample.run(folder.toFile(),
                                                                          new Resources(new FileProvider(folder
                                                                                                                .toFile())),
                                                                          backend,
                                                                          new Log());

        assertTrue(result.switchesBefore() > 1, String.valueOf(result.switchesBefore()));
        assertEquals(0, result.switchesAfter());
        assertTrue(result.frameKept());
        assertEquals(SheetPreviewExample.NEW_DURATION, result.duration());
        assertEquals(SheetPreviewExample.NEW_CELL_WIDTH, result.cellWidth());
        assertTrue(result.document().contains("\"cellWidth\": 8"), result.document());
        assertTrue(result.document().contains("0.5"), result.document());
        assertEquals(SheetPreviewExample.STEPS, backend.getFrameCount());
        assertEquals(1, backend.getLastFrame().size());
        assertEquals(CELL / 2, backend.getLastFrame().get(0).getSourceWidth());
        final File file = folder.resolve(SheetPreviewExample.HERO).toFile();
        final String disk = Files.readString(file.toPath());
        assertTrue(disk.contains("\"cellWidth\": 16"), disk);
        assertFalse(disk.contains("0.5"), disk);
    }

    /**
     * Test the render parity for the walk and the attack of the hero file over {@value #STEPS} steps: the preview of
     * the editor in its animation mode and a game that loads the file as {@link AnimationDefinitionExample} does give
     * the same commands, frame by frame.
     *
     * @param folder The project folder.
     * @throws IOException If the files cannot be copied or read.
     */
    @Test
    void testParity(@TempDir Path folder) throws IOException
    {
        copyHero(folder);
        final MemoryProvider memory = new MemoryProvider();
        write(memory, AnimationDefinitionExample.HERO, folder.resolve(SheetPreviewExample.HERO));
        write(memory, new ResourceKey(IMAGE), folder.resolve(IMAGE));
        final Resources resources = new Resources(memory);
        final RecordingBackend loaded = new RecordingBackend();
        assertEquals(List.of(SheetPreviewExample.WALK, "attack"),
                     AnimationDefinitionExample.run(resources, loaded.getTextureStore()).names());

        for (final String animation : List.of(SheetPreviewExample.WALK, "attack"))
        {
            final RecordingBackend editor = new RecordingBackend();
            final RecordingBackend game = new RecordingBackend();

            preview(folder, animation, editor);
            game(resources, animation, game);

            final List<String> expected = describe(game);
            assertEquals(STEPS, game.getFrameCount());
            assertEquals(STEPS * 2, expected.size());
            assertEquals(expected, describe(editor), animation);
        }
    }
}
