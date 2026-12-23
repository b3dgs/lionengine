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

import static java.nio.charset.StandardCharsets.UTF_8;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test of the {@link ParticlePreview} (desktop-editor.md "The particle editor", decisions 14 and 17, ADR-0366): the
 * emitter of the dust file of the examples, its reload by the {@code ParticleReloader}, a refusal leaving it unchanged,
 * and the controls of the preview.
 */
final class ParticlePreviewTest
{
    /** The dust file of the examples. */
    private static final File DUST = new File("../lionengine-examples/src/main/resources/"
                                              + "com/b3dgs/lionengine/examples/editor/particles/dust.json");
    /** The key of the dust file. */
    private static final ResourceKey KEY = new ResourceKey("particles/dust.json");
    /** The edit format of the particle files. */
    private static final EditFormat PARTICLES = new EditFormat(ParticleLoader.FORMAT,
                                                               ParticleLoader.getSchema(),
                                                               (root, res, key) -> new ParticleLoader(res).load(key));
    /** Logical frame width. */
    private static final int WIDTH = 640;
    /** Logical frame height. */
    private static final int HEIGHT = 360;
    /** Steps of one second. */
    private static final int SECOND = 60;
    /** Rate of the dust file, in particles per second. */
    private static final double RATE = 8.0;
    /** Rate after the change, in particles per second. */
    private static final long NEW_RATE = 32L;
    /** A background color. */
    private static final int BLUE = 0x203040;

    /**
     * Opens the document of the dust file.
     *
     * @return The document.
     * @throws IOException If the file cannot be read.
     */
    private static EditDocument open() throws IOException
    {
        return EditDocument.open(Files.readAllBytes(DUST.toPath()), KEY, PARTICLES, new Resources(new StreamProvider()));
    }

    /**
     * Runs steps of the preview.
     *
     * @param preview The preview.
     * @param steps The number of steps.
     */
    private static void run(ParticlePreview preview, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            preview.update(LoopConfig.DEFAULT.stepSeconds());
        }
    }

    /**
     * Test the emitter of the preview: built from the document, emitting at the center of the frame, one command per
     * particle alive.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testEmits() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final ParticlePreview preview = new ParticlePreview(open(), backend.getTextureStore(), WIDTH, HEIGHT);
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, SECOND);

        assertEquals(RATE, preview.getEmitter().getDefinition().getRate());
        assertTrue(preview.getEmitter().isEmitting());
        assertEquals(ParticlePreview.CAPACITY, preview.getEmitter().getCapacity());
        preview.render(buffer, 0.0);
        assertEquals(0, buffer.size());

        preview.update(ParticlePreview.BURST_PARTICLES / RATE);
        buffer.clear();
        preview.render(buffer, 0.0);
        assertEquals(ParticlePreview.BURST_PARTICLES, buffer.size());
        final RenderCommand command = new RenderCommand();
        buffer.readEntry(0, command);
        assertEquals(WIDTH / 2.0, command.getX(), 1.0);
        assertEquals(HEIGHT / 2.0, command.getY(), 1.0);

        run(preview, SECOND);
        buffer.clear();
        preview.render(buffer, 0.0);
        assertTrue(preview.getEmitter().getCount() > 0);
        assertEquals(preview.getEmitter().getCount(), buffer.size());

        preview.close();
        preview.close();
        assertThrows(IllegalStateException.class, () -> preview.update(1.0));
    }

    /**
     * Test the reload: a change of the rate is taken by the emitter for the next step, its undo too; a definition the
     * reloader refuses (another last frame) leaves the emitter unchanged and is kept as the refusal until a reload is
     * accepted.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testReload() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final EditDocument document = open();
        final ParticlePreview preview = new ParticlePreview(document, backend.getTextureStore(), WIDTH, HEIGHT);

        document.apply(new OperationGroup(List.of(Operation.replace("/rate", NEW_RATE)), "rate"));
        assertTrue(preview.reload(document));
        assertEquals(NEW_RATE, preview.getEmitter().getDefinition().getRate());
        assertNull(preview.getRefusal());

        document.undo();
        assertTrue(preview.reload(document));
        assertEquals(RATE, preview.getEmitter().getDefinition().getRate());

        final JsonValue frames = new JsonReader().read("{\"last\": 1}", "frames");
        document.apply(new OperationGroup(List.of(Operation.add("/frames", frames),
                                                  Operation.replace("/rate", NEW_RATE)),
                                          "frames"));
        assertFalse(preview.reload(document));
        assertEquals(RATE, preview.getEmitter().getDefinition().getRate());
        assertEquals(0, preview.getEmitter().getDefinition().getLastFrame());
        assertTrue(preview.getRefusal().contains("Frames differ"), preview.getRefusal());

        document.undo();
        assertTrue(preview.reload(document));
        assertNull(preview.getRefusal());

        final EditDocument other = EditDocument.open(Files.readAllBytes(DUST.toPath()),
                                                     new ResourceKey("particles/other.json"),
                                                     PARTICLES,
                                                     new Resources(new StreamProvider()));
        assertThrows(IllegalArgumentException.class, () -> preview.reload(other));
        assertThrows(IllegalArgumentException.class, () -> preview.reload(null));
        preview.close();
    }

    /**
     * Test the controls: restart, burst, the position, the zoom and the background.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testControls() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final ParticlePreview preview = new ParticlePreview(open(), backend.getTextureStore(), WIDTH, HEIGHT);
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, SECOND);

        preview.burst();
        assertEquals(ParticlePreview.BURST_PARTICLES, preview.getEmitter().getCount());
        preview.restart();
        assertEquals(0, preview.getEmitter().getCount());
        assertTrue(preview.getEmitter().isEmitting());

        preview.setZoom(2);
        assertEquals(2, preview.getZoom());
        assertEquals(ParticlePreview.PIXELS_PER_METER * 2, preview.getScale());
        assertEquals(1.0, preview.toMetersX(WIDTH / 2.0 + ParticlePreview.PIXELS_PER_METER * 2));
        assertEquals(-1.0, preview.toMetersY(HEIGHT / 2.0 + ParticlePreview.PIXELS_PER_METER * 2));
        preview.setPosition(1.0, -1.0);
        assertEquals(1.0, preview.getEmitter().getX());
        assertEquals(-1.0, preview.getEmitter().getY());
        assertThrows(IllegalArgumentException.class, () -> preview.setZoom(ParticlePreview.MAX_ZOOM + 1));
        assertThrows(IllegalArgumentException.class, () -> preview.setZoom(0));

        assertEquals(ParticlePreview.NO_BACKGROUND, preview.getBackground());
        preview.setBackground(BLUE);
        assertEquals(BLUE, preview.getBackground());
        preview.burst();
        preview.render(buffer, 0.0);
        assertEquals(ParticlePreview.BURST_PARTICLES + 1, buffer.size());
        final RenderCommand command = new RenderCommand();
        buffer.readEntry(0, command);
        assertEquals(0xFF000000 | BLUE, command.getTint());
        assertEquals(WIDTH, command.getScaleX());
        assertEquals(HEIGHT, command.getScaleY());
        assertThrows(IllegalArgumentException.class, () -> preview.setBackground(0x1000000));
        assertThrows(IllegalArgumentException.class, () -> preview.setBackground(-2));
        preview.setBackground(ParticlePreview.NO_BACKGROUND);

        buffer.readEntry(0, command);
        final int texture = command.getTexture();
        assertTrue(backend.isAlive(texture));
        preview.close();
        assertFalse(backend.isAlive(texture));
        assertThrows(IllegalStateException.class, preview::burst);
    }

    /**
     * Test the refusals of the creation: no document or textures, a size not positive, another format, a definition
     * that asks for a frame beyond the first.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testCreateRefused() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final EditDocument document = open();
        final EditFormat other = new EditFormat("game.other", ParticleLoader.getSchema(), (root, resources, key) ->
        {
            // Every file of the format accepted.
        });
        final EditDocument wrong = EditDocument.open("{\"format\": \"game.other\", \"version\": 1}"
                                                                                                  .getBytes(UTF_8),
                                                     KEY,
                                                     other,
                                                     new Resources(new StreamProvider()));
        final JsonValue frames = new JsonReader().read("{\"last\": 1}", "frames");
        final EditDocument framed = open();
        framed.apply(new OperationGroup(List.of(Operation.add("/frames", frames))));
        final var textures = backend.getTextureStore();

        assertThrows(IllegalArgumentException.class, () -> new ParticlePreview(null, textures, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> new ParticlePreview(document, null, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> new ParticlePreview(document, textures, 0, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> new ParticlePreview(document, textures, WIDTH, 0));
        assertThrows(IllegalArgumentException.class, () -> new ParticlePreview(wrong, textures, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> new ParticlePreview(framed, textures, WIDTH, HEIGHT));
    }
}
