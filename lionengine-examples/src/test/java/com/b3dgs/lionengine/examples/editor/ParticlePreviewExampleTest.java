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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.ParticlePreview;
import com.b3dgs.lionengine.examples.graphics.ParticleLoaderExample;
import com.b3dgs.lionengine.graphics.ParticleDefinition;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.RecordedCommand;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test of {@link ParticlePreviewExample}, and the render parity of the particle preview of the editor and of a game
 * (REQ-EDIT-006, ADR-0330 decision 9, ADR-0366): for the same file, position and steps, the scene of the preview gives
 * the render commands a game gives with the definition loaded by {@link ParticleLoader}, as
 * {@link ParticleLoaderExample} loads it, through the recording backend.
 */
final class ParticlePreviewExampleTest
{
    /** The dust file of the examples, in the class path. */
    private static final String DUST = "/com/b3dgs/lionengine/examples/editor/particles/dust.json";
    /** Path of the sparks file in the project folder. */
    private static final String SPARKS_FILE = "particles/sparks.json";
    /** The sparks file of {@link ParticleLoaderExample}. */
    private static final String SPARKS = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "direction": {"angle": 90, "spread": 120},
          "speed": [3, 6],
          "life": [0.3, 0.6],
          "gravity": [0, -9.8],
          "size": {"start": 0.125, "end": 0.125},
          "color": {"start": "#FFE060", "end": "#C02000"},
          "opacity": {"start": 1, "end": 0},
          "blend": "ADDITIVE"
        }
        """;
    /** A definition whose opacity is above one, the broken file of {@link ParticleLoaderExample}. */
    private static final String BROKEN = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "opacity": {"start": 1.5, "end": 0}
        }
        """;
    /** Steps compared. */
    private static final int STEPS = 60;
    /** Initial capacity of the buffer of the game. */
    private static final int CAPACITY = 64;

    /**
     * Copies the dust file of the examples into a project folder.
     *
     * @param folder The project folder.
     * @throws IOException If the file cannot be copied.
     */
    private static void copyDust(Path folder) throws IOException
    {
        final Path target = folder.resolve(ParticlePreviewExample.DUST);
        Files.createDirectories(target.getParent());
        try (InputStream input = ParticlePreviewExampleTest.class.getResourceAsStream(DUST))
        {
            Files.copy(input, target);
        }
    }

    /**
     * Runs the preview of the editor over a particle file, one frame after each step, as the example does.
     *
     * @param folder The project folder.
     * @param path The path of the particle file in the folder.
     * @param backend The backend that records the frames.
     * @param burst {@code true} to burst particles before the first step, as the burst button does.
     * @throws IOException If the file cannot be read.
     */
    private static void preview(Path folder, String path, RecordingBackend backend, boolean burst) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));
        final EditDocument document = workspace.open(folder.resolve(path).toFile());
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        final EngineView view = new EngineView(backend,
                                               width,
                                               height,
                                               renderer -> new ParticlePreview(document,
                                                                               renderer.getTextureStore(),
                                                                               width,
                                                                               height),
                                               () -> 0L,
                                               new Log());
        view.pause();
        if (burst)
        {
            ((ParticlePreview) view.getScene()).burst();
        }
        for (int i = 0; i < STEPS; i++)
        {
            view.step();
            view.getLoop().iterate();
        }
        view.close();
    }

    /**
     * Runs a game over a particle definition: its emitter built and drawn as a game does, at the center of the default
     * logical frame of the editor, at the scale of the preview, one frame after each step.
     *
     * @param definition The definition, loaded by the game.
     * @param backend The backend that records the frames.
     * @param burst {@code true} to burst {@link ParticlePreview#BURST_PARTICLES} particles before the first step.
     */
    private static void game(ParticleDefinition definition, RecordingBackend backend, boolean burst)
    {
        final int width = EditorRegistry.DEFAULT_LOGICAL_WIDTH;
        final int height = EditorRegistry.DEFAULT_LOGICAL_HEIGHT;
        final CommandBuffer buffer = new CommandBuffer(width, height, CAPACITY);
        try (ParticleEmitter emitter = new ParticleEmitter(definition,
                                                           ParticlePreview.CAPACITY,
                                                           new RandomSource(ParticlePreview.SEED),
                                                           backend.getTextureStore()))
        {
            emitter.start();
            if (burst)
            {
                emitter.burst(ParticlePreview.BURST_PARTICLES);
            }
            for (int i = 0; i < STEPS; i++)
            {
                emitter.update(LoopConfig.DEFAULT.stepSeconds());
                buffer.clear();
                emitter.render(buffer, ParticlePreview.PIXELS_PER_METER, width * 0.5, height * 0.5, 0.0);
                backend.present(buffer);
            }
        }
    }

    /**
     * Returns the commands of every frame recorded, as text: every field a particle command sets, its texture by its
     * rank of first use, since the handles follow what else the editor creates in its store.
     *
     * @param backend The backend.
     * @return One text per command, frame by frame.
     */
    private static List<String> describe(RecordingBackend backend)
    {
        final List<String> commands = new ArrayList<>();
        final List<Integer> textures = new ArrayList<>();
        for (int frame = 0; frame < backend.getFrameCount(); frame++)
        {
            commands.add("frame " + frame);
            for (final RecordedCommand command : backend.getFrame(frame))
            {
                final Integer texture = Integer.valueOf(command.getTexture());
                if (!textures.contains(texture))
                {
                    textures.add(texture);
                }
                commands.add(textures.indexOf(texture) + " " + command.getSourceX() + " " + command.getSourceY() + " "
                             + command.getSourceWidth() + " " + command.getSourceHeight() + " " + command.getX() + " "
                             + command.getY() + " " + command.getScaleX() + " " + command.getScaleY() + " "
                             + command.getRotation() + " " + command.getPivotX() + " " + command.getPivotY() + " "
                             + Integer.toHexString(command.getTint()) + " " + command.getAlpha() + " "
                             + command.getLayer() + " " + command.getBlend());
            }
        }
        return commands;
    }

    /**
     * Writes text into memory.
     *
     * @param memory The memory provider.
     * @param key The key.
     * @param text The text.
     * @throws IOException If the text cannot be written.
     */
    private static void write(MemoryProvider memory, ResourceKey key, String text) throws IOException
    {
        try (OutputStream output = memory.openWrite(key))
        {
            output.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }

    /**
     * Test the example: the rate changed after step {@value ParticlePreviewExample#CHANGE_STEP} is run by the emitter
     * from the next step, the document holds it, one frame was presented after each step.
     *
     * @param folder The project folder.
     * @throws IOException If the file cannot be copied or read.
     */
    @Test
    void testRun(@TempDir Path folder) throws IOException
    {
        copyDust(folder);
        final RecordingBackend backend = new RecordingBackend();

        final ParticlePreviewExample.Result result = ParticlePreviewExample.run(folder.toFile(), backend, new Log());

        assertEquals(ParticlePreviewExample.CHANGE_STEP + 1, result.changedAt());
        assertEquals(ParticlePreviewExample.NEW_RATE, result.rate());
        assertTrue(result.alive() > 0);
        assertTrue(result.document().contains("\"rate\": 32"), result.document());
        assertEquals(ParticlePreviewExample.STEPS, backend.getFrameCount());
        assertEquals(result.alive(), backend.getLastFrame().size());
        final File file = folder.resolve(ParticlePreviewExample.DUST).toFile();
        assertTrue(Files.readString(file.toPath()).contains("\"rate\": 8"));
    }

    /**
     * Test the render parity for the dust file of the examples over {@value #STEPS} steps: the preview of the editor
     * and a game that loads the file with {@link ParticleLoader} give the same commands, frame by frame.
     *
     * @param folder The project folder.
     * @throws IOException If the file cannot be copied or read.
     */
    @Test
    void testParityDust(@TempDir Path folder) throws IOException
    {
        copyDust(folder);
        final RecordingBackend editor = new RecordingBackend();
        final RecordingBackend game = new RecordingBackend();

        preview(folder, ParticlePreviewExample.DUST, editor, false);
        final Resources resources = new Resources(new FileProvider(folder.toFile()));
        game(new ParticleLoader(resources).load(new ResourceKey(ParticlePreviewExample.DUST)), game, false);

        final List<String> expected = describe(game);
        assertEquals(STEPS, game.getFrameCount());
        assertTrue(expected.size() > STEPS * 2, String.valueOf(expected.size()));
        assertEquals(expected, describe(editor));
    }

    /**
     * Test the render parity for the sparks file of {@link ParticleLoaderExample} over {@value #STEPS} steps: the
     * preview of the editor and a game that runs the definition the example loads give the same commands; the file
     * has no rate, so both burst {@link ParticlePreview#BURST_PARTICLES} particles first.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be written or read.
     */
    @Test
    void testParitySparks(@TempDir Path folder) throws IOException
    {
        final Path sparks = folder.resolve(SPARKS_FILE);
        Files.createDirectories(sparks.getParent());
        Files.writeString(sparks, SPARKS, StandardCharsets.UTF_8);
        final MemoryProvider memory = new MemoryProvider();
        write(memory, ParticleLoaderExample.SPARKS, SPARKS);
        write(memory, ParticleLoaderExample.BROKEN, BROKEN);
        final RecordingBackend editor = new RecordingBackend();
        final RecordingBackend game = new RecordingBackend();

        preview(folder, SPARKS_FILE, editor, true);
        game(ParticleLoaderExample.run(new Resources(memory)).sparks(), game, true);

        final List<String> expected = describe(game);
        assertTrue(expected.size() > STEPS * 2, String.valueOf(expected.size()));
        assertEquals(expected, describe(editor));
    }
}
