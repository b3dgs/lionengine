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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test of {@link LevelPreviewExample}, and the render parity of the level view of the editor and of a game
 * (REQ-EDIT-006, REQ-EDIT-012, ADR-0330 decision 9, ADR-0387): over {@value LevelPreviewExample#STEPS} steps, the cell
 * painted and the crate removed included, the scene of the view gives the render commands a game scene of the same
 * level gives ({@link LevelGame}), through the recording backend.
 */
final class LevelPreviewExampleTest
{
    /** The resources of the examples, in the class path. */
    private static final String EXAMPLES = "/com/b3dgs/lionengine/examples/";
    /** The files of the level, by their path in the project folder and in the resources of the examples. */
    private static final List<String> FILES = List.of(LevelPreviewExample.LEVEL,
                                                      "tilemap/tileset/meadow.json",
                                                      "tutorial/platformer/images/tiles.png",
                                                      LevelPreviewExample.CRATE,
                                                      "editor/particles/dust.json",
                                                      "graphics/background/valley.json",
                                                      "floor/clouds.png",
                                                      "floor/floor.png",
                                                      "floor/mountains.png");
    /** The sheet of the sprites and its image, at the root of the project and in the editor examples. */
    private static final List<String> SHEET = List.of(LevelPreviewExample.SHEET, "hero.png");
    /** Size of the cells of the tileset, in pixels. */
    private static final int CELL = 32;
    /** Size of the cells of the sheet, in pixels. */
    private static final int SPRITE = 16;
    /** Initial capacity of the buffer of the game. */
    private static final int CAPACITY = 256;

    /**
     * Copies the files of the level and the sheet of the sprites from the examples into a project folder.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be copied.
     */
    private static void copy(Path folder) throws IOException
    {
        for (final String path : FILES)
        {
            copy(EXAMPLES + path, folder.resolve(path));
        }
        for (final String path : SHEET)
        {
            copy(EXAMPLES + "editor/" + path, folder.resolve(path));
        }
    }

    /**
     * Copies a resource of the class path into a file.
     *
     * @param resource The resource.
     * @param target The file.
     * @throws IOException If the resource cannot be copied.
     */
    private static void copy(String resource, Path target) throws IOException
    {
        Files.createDirectories(target.getParent());
        try (InputStream input = LevelPreviewExampleTest.class.getResourceAsStream(resource))
        {
            Files.copy(input, target);
        }
    }

    /**
     * Returns the commands of every frame recorded, as text: every field a command sets but its viewport.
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
     * Counts the commands of a frame drawn from a square source.
     *
     * @param frame The commands of the frame.
     * @param x The left of the source.
     * @param y The top of the source.
     * @param size The size of the source.
     * @return The count.
     */
    private static int count(List<RecordedCommand> frame, int x, int y, int size)
    {
        int count = 0;
        for (final RecordedCommand command : frame)
        {
            final boolean origin = command.getSourceX() == x && command.getSourceY() == y;
            if (origin && command.getSourceWidth() == size && command.getSourceHeight() == size)
            {
                count++;
            }
        }
        return count;
    }

    /**
     * Counts the commands of a frame drawn from the walk of the sheet, the first row of its cells: the crate.
     *
     * @param frame The commands of the frame.
     * @return The count.
     */
    private static int countWalk(List<RecordedCommand> frame)
    {
        int count = 0;
        for (int cell = 0; cell < 4; cell++)
        {
            count += count(frame, cell * SPRITE, 0, SPRITE);
        }
        return count;
    }

    /**
     * Test the example: the painted cell drawn from the frame after step {@value LevelPreviewExample#PAINT_STEP}, by
     * the map of the opening; the crate drawn until step {@value LevelPreviewExample#REMOVE_STEP} and removed from the
     * world of the view after it; the coins markers, never created; the document holds the changes, the file on the
     * disk none; one frame was presented after each step.
     *
     * @param folder The project folder.
     * @throws IOException If the files cannot be copied or read.
     */
    @Test
    void testRun(@TempDir Path folder) throws IOException
    {
        copy(folder);
        final RecordingBackend backend = new RecordingBackend();

        final LevelPreviewExample.Result result = LevelPreviewExample.run(folder.toFile(), backend, new Log());

        assertNull(result.refusal());
        assertTrue(result.sameMap());
        assertEquals(LevelPreviewExample.TILE, result.tile());
        assertTrue(result.crateRemoved());
        assertEquals(0, result.objects());
        assertEquals(2, result.markers().size());
        assertTrue(result.markers().get(0).drawn());
        assertTrue(result.document().contains("0 0 1 1 2 4 . 3"), result.document());
        assertFalse(result.document().contains(LevelPreviewExample.CRATE), result.document());
        assertEquals(LevelPreviewExample.STEPS, backend.getFrameCount());
        final int painted = LevelPreviewExample.PAINT_STEP;
        assertEquals(0, count(backend.getFrame(painted - 1), CELL * LevelPreviewExample.TILE, 0, CELL));
        assertEquals(1, count(backend.getFrame(painted), CELL * LevelPreviewExample.TILE, 0, CELL));
        final int removed = LevelPreviewExample.REMOVE_STEP;
        assertEquals(1, countWalk(backend.getFrame(removed - 1)));
        assertEquals(0, countWalk(backend.getFrame(removed)));
        final String disk = Files.readString(folder.resolve(LevelPreviewExample.LEVEL));
        assertTrue(disk.contains(LevelPreviewExample.CRATE), disk);
        assertTrue(disk.contains("0 0 1 1 2 . . 3"), disk);
    }

    /**
     * Test the render parity over {@value LevelPreviewExample#STEPS} steps: the view of the editor and a game scene of
     * the same level, the same cell painted and the same crate removed after the same steps, give the same commands,
     * frame by frame.
     *
     * @param folder The project folder.
     * @throws IOException If the files cannot be copied or read.
     */
    @Test
    void testParity(@TempDir Path folder) throws IOException
    {
        copy(folder);
        final RecordingBackend editor = new RecordingBackend();
        final RecordingBackend game = new RecordingBackend();

        LevelPreviewExample.run(folder.toFile(), editor, new Log());
        final LevelGame scene = new LevelGame(folder, game.getTextureStore());
        final int width = EditorRegistry.DEFAULT_LOGICAL_WIDTH;
        final int height = EditorRegistry.DEFAULT_LOGICAL_HEIGHT;
        scene.run(new CommandBuffer(width, height, CAPACITY), game::present, LevelPreviewExample.STEPS);
        scene.close();

        final List<String> expected = describe(game);
        assertEquals(LevelPreviewExample.STEPS, game.getFrameCount());
        assertTrue(game.getFrame(0).size() > 10, String.valueOf(game.getFrame(0).size()));
        assertEquals(expected, describe(editor));
    }
}
