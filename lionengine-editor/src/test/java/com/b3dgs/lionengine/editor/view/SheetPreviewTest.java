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
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Test of the {@link SheetPreview} (object-editors.md "The sprite sheet editor", decisions 7, 11 and 12, ADR-0371):
 * the hero sheet of the examples in its two modes, the cell under a point, its reload through the
 * {@code SheetReloader}, the sheet built again when the reloader refuses or the image changes, a sheet that cannot be
 * built leaving the view, and the controls.
 */
final class SheetPreviewTest
{
    /** The folder of the editor examples, which holds the hero sheet. */
    private static final File SHEETS = new File("../lionengine-examples/src/main/resources/"
                                                + "com/b3dgs/lionengine/examples/editor");
    /** The key of the hero file. */
    private static final ResourceKey KEY = new ResourceKey("hero.json");
    /** The edit format of the sheet files: every content accepted, the preview reads it itself. */
    private static final EditFormat FORMAT = new EditFormat(SheetLoader.FORMAT, SheetLoader.getSchema(), (r, s, k) ->
    {
        // Accepted: the preview is tested on what it reads, the check of the workspace is tested elsewhere.
    });
    /** The pointer of the image of a sheet file. */
    private static final String IMAGE = "/image";
    /** A copy of the image of the hero. */
    private static final String OTHER = "other.png";
    /** An image that does not exist. */
    private static final String MISSING = "missing.png";
    /** Logical frame width. */
    private static final int WIDTH = 640;
    /** Logical frame height. */
    private static final int HEIGHT = 360;
    /** Buffer capacity. */
    private static final int CAPACITY = 8;
    /** Cell size of the hero, in pixels. */
    private static final int CELL = 16;
    /** Image width of the hero, in pixels. */
    private static final int IMAGE_WIDTH = 64;
    /** Image height of the hero, in pixels. */
    private static final int IMAGE_HEIGHT = 32;
    /** Steps of one frame of the walk and a little more. */
    private static final int FRAME_STEPS = 7;
    /** The walk animation. */
    private static final String WALK = "walk";
    /** The attack animation. */
    private static final String ATTACK = "attack";
    /** A long duration of a frame, in seconds. */
    private static final double SLOW = 100.0;
    /** A background color. */
    private static final int BLUE = 0x203040;

    /** The project folder. */
    private Path folder;
    /** The resources of the project folder. */
    private Resources resources;

    /**
     * Copies the hero sheet into the project folder, its image also as {@code other.png}.
     *
     * @param temporary The project folder.
     * @throws IOException If a file cannot be copied.
     */
    @BeforeEach
    void copy(@TempDir Path temporary) throws IOException
    {
        folder = temporary;
        Files.copy(new File(SHEETS, "hero.json").toPath(), folder.resolve("hero.json"));
        Files.copy(new File(SHEETS, "hero.png").toPath(), folder.resolve("hero.png"));
        Files.copy(new File(SHEETS, "hero.png").toPath(), folder.resolve(OTHER));
        resources = new Resources(new FileProvider(folder.toFile()));
    }

    /**
     * Opens the document of the hero file.
     *
     * @return The document.
     * @throws IOException If the file cannot be read.
     */
    private EditDocument open() throws IOException
    {
        return EditDocument.open(Files.readAllBytes(folder.resolve(KEY.path())),
                                 KEY,
                                 FORMAT,
                                 new Resources(new StreamProvider()));
    }

    /**
     * Runs steps of the preview.
     *
     * @param preview The preview.
     * @param steps The number of steps.
     */
    private static void run(SheetPreview preview, int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            preview.update(LoopConfig.DEFAULT.stepSeconds());
        }
    }

    /**
     * Applies one operation to a document as one group.
     *
     * @param document The document.
     * @param operation The operation.
     */
    private static void apply(EditDocument document, Operation operation)
    {
        document.apply(new OperationGroup(List.of(operation), "change"));
    }

    /**
     * Test the sheet mode: the whole image centered at the zoom, the cell under a point.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testSheetMode() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final SheetPreview preview = new SheetPreview(open(), resources, backend.getTextureStore(), WIDTH, HEIGHT);
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);

        assertEquals(SheetPreview.Mode.SHEET, preview.getMode());
        assertEquals(List.of(WALK, ATTACK), preview.getAnimationNames());
        assertEquals(WALK, preview.getSelectedAnimation());
        assertEquals((WIDTH - IMAGE_WIDTH) / 2, preview.getImageX());
        assertEquals((HEIGHT - IMAGE_HEIGHT) / 2, preview.getImageY());
        preview.render(buffer, 0.0);
        assertEquals(1, buffer.size());
        final RenderCommand command = new RenderCommand();
        buffer.readEntry(0, command);
        assertEquals(IMAGE_WIDTH, command.getSourceWidth());
        assertEquals(IMAGE_HEIGHT, command.getSourceHeight());
        assertEquals((float) preview.getImageX(), command.getX());
        assertEquals((float) preview.getImageY(), command.getY());
        assertEquals(0.0F, command.getPivotX());

        final int x = preview.getImageX();
        final int y = preview.getImageY();
        assertEquals(0, preview.getCellAt(x, y));
        assertEquals(1, preview.getCellAt(x + CELL + 1.0, y + 1.0));
        assertEquals(5, preview.getCellAt(x + CELL + 1.0, y + CELL + 1.0));
        assertEquals(SheetPreview.NO_CELL, preview.getCellAt(x - 1.0, y));
        assertEquals(SheetPreview.NO_CELL, preview.getCellAt(x + IMAGE_WIDTH, y));

        preview.setZoom(2);
        assertEquals((WIDTH - IMAGE_WIDTH * 2) / 2, preview.getImageX());
        assertEquals(1, preview.getCellAt(preview.getImageX() + CELL * 2 + 1.0, preview.getImageY() + 1.0));
        buffer.clear();
        preview.render(buffer, 0.0);
        buffer.readEntry(0, command);
        assertEquals(2.0F, command.getScaleX());
        preview.close();
    }

    /**
     * Test the animation mode: the selected animation played at the center of the frame, one cell per frame.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testAnimationMode() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final SheetPreview preview = new SheetPreview(open(), resources, backend.getTextureStore(), WIDTH, HEIGHT);
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);

        preview.setMode(SheetPreview.Mode.ANIMATION);
        preview.render(buffer, 0.0);
        assertEquals(1, buffer.size());
        final RenderCommand command = new RenderCommand();
        buffer.readEntry(0, command);
        assertEquals(CELL, command.getSourceWidth());
        assertEquals(0, command.getSourceX());
        assertEquals(WIDTH / 2.0F, command.getX());
        assertEquals(HEIGHT / 2.0F, command.getY());
        assertEquals(CELL / 2.0F, command.getPivotX());

        run(preview, FRAME_STEPS);
        assertEquals(1, preview.getSprite().getFrameIndex());
        buffer.clear();
        preview.render(buffer, 0.0);
        buffer.readEntry(0, command);
        assertEquals(CELL, command.getSourceX());

        preview.selectAnimation(ATTACK);
        assertEquals(ATTACK, preview.getSelectedAnimation());
        assertEquals(0, preview.getSprite().getFrameIndex());
        buffer.clear();
        preview.render(buffer, 0.0);
        buffer.readEntry(0, command);
        assertEquals(0, command.getSourceX());
        assertEquals(CELL, command.getSourceY());
        assertThrows(IllegalArgumentException.class, () -> preview.selectAnimation("jump"));
        assertThrows(IllegalArgumentException.class, () -> preview.selectAnimation(null));
        preview.close();
    }

    /**
     * Test the reload: a change of a duration through the reloader keeps the sprite, its frame and its time; a change
     * of the cell size builds the sheet again, the animation played from its start; its undo too.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testReload() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final EditDocument document = open();
        final SheetPreview preview = new SheetPreview(document, resources, backend.getTextureStore(), WIDTH, HEIGHT);
        run(preview, FRAME_STEPS);
        final AnimatedSprite sprite = preview.getSprite();
        final double time = sprite.getFrameTime();

        apply(document, Operation.replace("/animations/walk/frameDuration", SLOW));
        assertTrue(preview.reload(document));
        assertNull(preview.getRefusal());
        assertSame(sprite, preview.getSprite());
        assertEquals(1, sprite.getFrameIndex());
        assertEquals(time, sprite.getFrameTime());
        assertEquals(SLOW, preview.getSheet().getAnimation(WALK).getFrameDuration(0));

        preview.setZoom(2);
        apply(document, Operation.replace("/cellWidth", CELL / 2));
        assertTrue(preview.reload(document));
        assertNotSame(sprite, preview.getSprite());
        assertEquals(CELL / 2, preview.getSheet().getCellWidth());
        assertEquals(WALK, preview.getSelectedAnimation());
        assertEquals(0, preview.getSprite().getFrameIndex());
        assertEquals(2.0, preview.getSprite().getSprite().getScaleX());

        document.undo();
        assertTrue(preview.reload(document));
        assertEquals(CELL, preview.getSheet().getCellWidth());
        preview.close();
    }

    /**
     * Test the sheet built again for a removed animation and for another image, and a sheet that cannot be built: the
     * view unchanged, the refusal kept until a reload succeeds.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testRebuild() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final EditDocument document = open();
        final SheetPreview preview = new SheetPreview(document, resources, backend.getTextureStore(), WIDTH, HEIGHT);

        apply(document, Operation.remove("/animations/walk"));
        assertTrue(preview.reload(document));
        assertEquals(List.of(ATTACK), preview.getAnimationNames());
        assertEquals(ATTACK, preview.getSelectedAnimation());

        apply(document, Operation.replace(IMAGE, OTHER));
        assertTrue(preview.reload(document));
        assertEquals(OTHER, preview.getSheet().getImage().getKey().path());

        final AnimatedSprite sprite = preview.getSprite();
        apply(document, Operation.replace(IMAGE, MISSING));
        assertFalse(preview.reload(document));
        assertTrue(preview.getRefusal().contains("missing.png"), preview.getRefusal());
        assertSame(sprite, preview.getSprite());
        assertEquals(OTHER, preview.getSheet().getImage().getKey().path());

        document.undo();
        assertTrue(preview.reload(document));
        assertNull(preview.getRefusal());

        final EditDocument other = EditDocument.open(Files.readAllBytes(folder.resolve(KEY.path())),
                                                     new ResourceKey("other.json"),
                                                     FORMAT,
                                                     new Resources(new StreamProvider()));
        assertThrows(IllegalArgumentException.class, () -> preview.reload(other));
        assertThrows(IllegalArgumentException.class, () -> preview.reload(null));
        preview.close();
    }

    /**
     * Test the controls: the mode, the zoom and the background, and the close that releases the textures.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testControls() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final SheetPreview preview = new SheetPreview(open(), resources, backend.getTextureStore(), WIDTH, HEIGHT);
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);

        assertThrows(IllegalArgumentException.class, () -> preview.setMode(null));
        assertThrows(IllegalArgumentException.class, () -> preview.setZoom(SheetPreview.MAX_ZOOM + 1));
        assertThrows(IllegalArgumentException.class, () -> preview.setZoom(0));
        assertEquals(SheetPreview.MIN_ZOOM, preview.getZoom());

        assertEquals(SheetPreview.NO_BACKGROUND, preview.getBackground());
        preview.setBackground(BLUE);
        assertEquals(BLUE, preview.getBackground());
        preview.render(buffer, 0.0);
        assertEquals(2, buffer.size());
        final RenderCommand command = new RenderCommand();
        buffer.readEntry(0, command);
        assertEquals(0xFF000000 | BLUE, command.getTint());
        assertEquals((float) WIDTH, command.getScaleX());
        assertThrows(IllegalArgumentException.class, () -> preview.setBackground(0x1000000));
        assertThrows(IllegalArgumentException.class, () -> preview.setBackground(-2));

        buffer.readEntry(0, command);
        final int background = command.getTexture();
        buffer.readEntry(1, command);
        final int image = command.getTexture();
        assertTrue(backend.isAlive(background));
        assertTrue(backend.isAlive(image));
        preview.close();
        preview.close();
        assertFalse(backend.isAlive(background));
        assertFalse(backend.isAlive(image));
        assertThrows(IllegalStateException.class, () -> preview.update(1.0));
        assertThrows(IllegalStateException.class, () -> preview.selectAnimation(WALK));
    }

    /**
     * Test the refusals of the creation: no document, resources or textures, a size not positive, another format, an
     * image that cannot be read.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testCreateRefused() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final EditDocument document = open();
        final EditFormat other = new EditFormat("game.other", ParticleLoader.getSchema(), (r, s, k) ->
        {
            // Every file of the format accepted.
        });
        final EditDocument wrong = EditDocument.open("{\"format\": \"game.other\", \"version\": 1}".getBytes(UTF_8),
                                                     KEY,
                                                     other,
                                                     new Resources(new StreamProvider()));
        final EditDocument missing = open();
        apply(missing, Operation.replace(IMAGE, MISSING));
        final var textures = backend.getTextureStore();

        assertThrows(IllegalArgumentException.class, () -> new SheetPreview(null, resources, textures, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> new SheetPreview(document, null, textures, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> new SheetPreview(document, resources, null, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> new SheetPreview(document, resources, textures, 0, HEIGHT));
        assertThrows(IllegalArgumentException.class, () -> new SheetPreview(document, resources, textures, WIDTH, 0));
        assertThrows(IllegalArgumentException.class, () -> new SheetPreview(wrong, resources, textures, WIDTH, HEIGHT));
        assertThrows(ResourceException.class, () -> new SheetPreview(missing, resources, textures, WIDTH, HEIGHT));
    }
}
