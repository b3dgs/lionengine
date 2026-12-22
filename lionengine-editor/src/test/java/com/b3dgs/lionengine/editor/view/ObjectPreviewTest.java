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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.debug.drawing.CollisionBoxes;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.FileProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.StreamProvider;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test of the {@link ObjectPreview} (object-editors.md "The object definition editor", decisions 2 to 6, 8 to 10,
 * ADR-0373): the object files of the examples, each in a world of its own; the sprite of the hero at its position with
 * the outline of its box; an object without position at the origin, its file unchanged; a rigid body outlined; the
 * object rebuilt after each change of its document, a removed trait gone; two previews apart; the sprite chosen; the
 * controls.
 */
final class ObjectPreviewTest
{
    /** The folder of the editor examples, which holds the hero sheet and the object files. */
    private static final File EXAMPLES = new File("../lionengine-examples/src/main/resources/"
                                                  + "com/b3dgs/lionengine/examples/editor");
    /** The edit format of the object files: every content accepted, the preview reads it itself. */
    private static final EditFormat FORMAT = new EditFormat(ObjectDefinition.FORMAT,
                                                            ObjectDefinition.getSchema(),
                                                            (r, s, k) ->
                                                            {
                                                                // Accepted: the preview is tested on what it reads.
                                                            });
    /** The edit format of the sheet files, every content accepted. */
    private static final EditFormat SHEET_FORMAT = new EditFormat(SheetLoader.FORMAT,
                                                                  SheetLoader.getSchema(),
                                                                  (r, s, k) ->
                                                                  {
                                                                      // Accepted: read by the preview itself.
                                                                  });
    /** The hero object file. */
    private static final String HERO = "objects/hero.json";
    /** The crate object file. */
    private static final String CRATE = "objects/crate.json";
    /** The ball object file, without a position. */
    private static final String BALL = "objects/ball.json";
    /** The wedge object file, a rigid body. */
    private static final String WEDGE = "objects/wedge.json";
    /** The hero sheet file. */
    private static final ResourceKey SHEET = new ResourceKey("hero.json");
    /** The walk of the hero sheet. */
    private static final String WALK = "walk";
    /** The pointer of the collidable of an object file. */
    private static final String COLLIDABLE = "/traits/lionengine:collidable";
    /** Logical frame width. */
    private static final int WIDTH = 640;
    /** Logical frame height. */
    private static final int HEIGHT = 360;
    /** Buffer capacity. */
    private static final int CAPACITY = 64;
    /** Cell size of the hero, in pixels. */
    private static final int CELL = 16;
    /** Pixels per meter of the editor by default. */
    private static final int SCALE = 16;
    /** Steps of one frame of the walk and a little more. */
    private static final int FRAME_STEPS = 7;
    /** A background color. */
    private static final int BLUE = 0x203040;

    /** The project folder. */
    private Path folder;
    /** The resources of the project folder. */
    private Resources resources;
    /** The registry of the editor, with the hero paired with its sheet. */
    private EditorRegistry registry;

    /**
     * Copies the hero sheet and the object files into the project folder.
     *
     * @param temporary The project folder.
     * @throws IOException If a file cannot be copied.
     */
    @BeforeEach
    void copy(@TempDir Path temporary) throws IOException
    {
        folder = temporary;
        Files.createDirectories(folder.resolve("objects"));
        for (final String path : List.of("hero.json", "hero.png", HERO, CRATE, BALL, WEDGE))
        {
            Files.copy(new File(EXAMPLES, path).toPath(), folder.resolve(path));
        }
        resources = new Resources(new FileProvider(folder.toFile()));
        registry = new EditorRegistry();
        new EngineExtension().register(registry);
        registry.addObjectSprite(new ResourceKey(HERO), SHEET, WALK);
    }

    /**
     * Opens the document of an object file.
     *
     * @param path The path of the file in the project folder.
     * @return The document.
     * @throws IOException If the file cannot be read.
     */
    private EditDocument open(String path) throws IOException
    {
        return EditDocument.open(Files.readAllBytes(folder.resolve(path)),
                                 new ResourceKey(path),
                                 FORMAT,
                                 new Resources(new StreamProvider()));
    }

    /**
     * Creates the preview of a document.
     *
     * @param document The document.
     * @param backend The backend of the textures.
     * @return The preview.
     */
    private ObjectPreview preview(EditDocument document, RecordingBackend backend)
    {
        return new ObjectPreview(document, registry, resources, backend.getTextureStore(), WIDTH, HEIGHT);
    }

    /**
     * Renders a frame of a preview.
     *
     * @param preview The preview.
     * @return The commands of the frame.
     */
    private static CommandBuffer render(ObjectPreview preview)
    {
        final CommandBuffer buffer = new CommandBuffer(WIDTH, HEIGHT, CAPACITY);
        preview.render(buffer, 0.0);
        return buffer;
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
     * Returns the collidable of the object of a preview.
     *
     * @param preview The preview.
     * @return The collidable, {@code null} if the object has none.
     */
    private static Collidable collidable(ObjectPreview preview)
    {
        final TraitStorage<Collidable> storage = preview.getTraits().getStorage(Collidable.TYPE);
        return storage.has(preview.getObject()) ? storage.get(preview.getObject()) : null;
    }

    /**
     * Test the hero: its object in a world of its own, its sprite at its position with the pivot of the sheet, the
     * outline of its box around it, in the solid color of the debug overlay; the sprite playing the walk.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testHero() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final ObjectPreview preview = preview(open(HERO), backend);

        assertNotSame(registry.getWorld(), preview.getWorld());
        assertEquals(1, preview.getWorld().getObjectCount());
        assertEquals(0, registry.getWorld().getObjectCount());
        assertTrue(preview.getWorld().isAlive(preview.getObject()));
        assertEquals(new ObjectSprite(SHEET, WALK), preview.getObjectSprite());
        assertNull(preview.getSpriteRefusal());
        assertEquals(SCALE, preview.getScale());

        final CommandBuffer buffer = render(preview);
        assertEquals(5, buffer.size());
        assertEquals(WIDTH / 2.0F + 2 * SCALE, buffer.getX(0));
        assertEquals(HEIGHT / 2.0F + SCALE, buffer.getY(0));
        assertEquals(CELL, buffer.getSourceWidth(0));
        assertEquals(CELL / 2.0F, buffer.getPivotX(0));
        assertEquals(346.0F, buffer.getX(1));
        assertEquals(188.0F, buffer.getY(1));
        assertEquals(12.0F, buffer.getScaleX(1));
        assertEquals(CollisionBoxes.DEFAULT_SOLID, buffer.getTint(1));

        for (int i = 0; i < FRAME_STEPS; i++)
        {
            preview.update(LoopConfig.DEFAULT.stepSeconds());
        }
        assertEquals(1, preview.getSprite().getFrameIndex());
        assertEquals(CELL, render(preview).getSourceX(0));
        preview.close();
    }

    /**
     * Test an object file without a position: the preview adds one at the origin to its object, the circle is
     * outlined above the center of the frame, and the file is unchanged.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testWithoutTransformable() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final EditDocument document = open(BALL);
        final byte[] bytes = document.toBytes();
        final ObjectPreview preview = preview(document, backend);
        final Transformable position = preview.getTraits()
                                              .getStorage(Transformable.TYPE)
                                              .get(preview.getObject());

        assertEquals(0.0, position.getX());
        assertEquals(0.0, position.getY());
        assertNull(preview.getObjectSprite());
        assertNull(preview.getSprite());
        assertTrue(collidable(preview).isCircle());
        final CommandBuffer buffer = render(preview);
        assertTrue(buffer.size() > 4, String.valueOf(buffer.size()));
        assertEquals(HEIGHT / 2.0F - SCALE, buffer.getY(0));
        assertEquals(CollisionBoxes.DEFAULT_SOLID, buffer.getTint(0));
        assertEquals(0, document.getRevision());
        assertArrayEquals(bytes, document.toBytes());
        assertFalse(new String(document.toBytes(), UTF_8).contains("transformable"));
        preview.close();
    }

    /**
     * Test a rigid body: its triangle outlined at its angle by one line per edge, around its position.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testRigidBody() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final ObjectPreview preview = preview(open(WEDGE), backend);

        final CommandBuffer buffer = render(preview);
        assertTrue(buffer.size() >= 3, String.valueOf(buffer.size()));
        for (int i = 0; i < buffer.size(); i++)
        {
            assertEquals(CollisionBoxes.DEFAULT_SOLID, buffer.getTint(i));
            assertTrue(buffer.getY(i) > HEIGHT / 2.0F, String.valueOf(buffer.getY(i)));
        }
        preview.close();
    }

    /**
     * Test the reload: the box widened is seen at the next frame, the collidable removed is gone, its undo brings it
     * back, a document the reader refuses leaves the object and keeps the refusal.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testReload() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final EditDocument document = open(HERO);
        final ObjectPreview preview = preview(document, backend);
        final long first = preview.getObject();

        apply(document, Operation.replace(COLLIDABLE + "/width", 2.0));
        assertTrue(preview.reload(document));
        assertNull(preview.getRefusal());
        assertNotEquals(first, preview.getObject());
        assertEquals(1, preview.getWorld().getObjectCount());
        assertEquals(2.0F * SCALE, render(preview).getScaleX(1));

        apply(document, Operation.remove(COLLIDABLE));
        assertTrue(preview.reload(document));
        assertNull(collidable(preview));
        assertEquals(1, render(preview).size());

        document.undo();
        assertTrue(preview.reload(document));
        assertEquals(2.0, collidable(preview).getWidth());

        final long kept = preview.getObject();
        apply(document, Operation.replace(COLLIDABLE + "/width", -1.0));
        assertFalse(preview.reload(document));
        assertTrue(preview.getRefusal().contains("width"), preview.getRefusal());
        assertEquals(kept, preview.getObject());
        assertEquals(2.0, collidable(preview).getWidth());

        document.undo();
        assertTrue(preview.reload(document));
        assertNull(preview.getRefusal());
        final EditDocument other = open(CRATE);
        assertThrows(IllegalArgumentException.class, () -> preview.reload(other));
        assertThrows(IllegalArgumentException.class, () -> preview.reload(null));
        preview.close();
    }

    /**
     * Test two previews at once: each object in its own world, drawn alone, a reload of one leaving the other.
     *
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testTwoPreviews() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final EditDocument crate = open(CRATE);
        final ObjectPreview first = preview(crate, backend);
        final ObjectPreview second = preview(open(BALL), backend);

        assertNotSame(first.getWorld(), second.getWorld());
        assertEquals(1, first.getWorld().getObjectCount());
        assertEquals(1, second.getWorld().getObjectCount());
        assertEquals(4, render(first).size());
        assertEquals(CollisionBoxes.DEFAULT_TRIGGER, render(first).getTint(0));
        assertEquals(CollisionBoxes.DEFAULT_SOLID, render(second).getTint(0));

        final long ball = second.getObject();
        apply(crate, Operation.remove(COLLIDABLE));
        assertTrue(first.reload(crate));
        assertEquals(0, render(first).size());
        assertEquals(ball, second.getObject());
        assertTrue(collidable(second).isCircle());
        assertEquals(0, registry.getWorld().getObjectCount());
        first.close();
        second.close();
    }

    /**
     * Test the choice of the sprite: none, the sheet file, an animation the sheet lacks, a sheet missing, the open
     * document of the sheet file, a document of another file.
     *
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testSprite() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final ObjectPreview preview = preview(open(CRATE), backend);
        final ObjectSprite walk = new ObjectSprite(SHEET, WALK);

        assertNull(preview.getObjectSprite());
        assertEquals(4, render(preview).size());
        assertTrue(preview.setSprite(walk, null));
        assertEquals(walk, preview.getObjectSprite());
        assertEquals(5, render(preview).size());

        assertFalse(preview.setSprite(new ObjectSprite(SHEET, "jump"), null));
        assertTrue(preview.getSpriteRefusal().contains("jump"), preview.getSpriteRefusal());
        assertEquals(walk, preview.getObjectSprite());
        assertFalse(preview.setSprite(new ObjectSprite(new ResourceKey("missing.json"), WALK), null));
        assertTrue(preview.getSpriteRefusal().contains("missing.json"), preview.getSpriteRefusal());

        final EditDocument sheet = EditDocument.open(Files.readAllBytes(folder.resolve(SHEET.path())),
                                                     SHEET,
                                                     SHEET_FORMAT,
                                                     new Resources(new StreamProvider()));
        apply(sheet, Operation.replace("/animations/attack/frames/0", 2));
        final ObjectSprite attack = new ObjectSprite(SHEET, "attack");
        assertTrue(preview.setSprite(attack, sheet));
        assertNull(preview.getSpriteRefusal());
        assertEquals(CELL * 2, render(preview).getSourceX(0));

        final EditDocument crate = open(CRATE);
        assertThrows(IllegalArgumentException.class, () -> preview.setSprite(attack, crate));
        assertTrue(preview.setSprite(null, null));
        assertNull(preview.getSprite());
        assertEquals(4, render(preview).size());
        preview.close();
    }

    /**
     * Test the controls: the zoom, the toggles, the background, and the close that releases the textures.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testControls() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final ObjectPreview preview = preview(open(HERO), backend);

        preview.setZoom(2);
        assertEquals(2, preview.getZoom());
        assertEquals(SCALE * 2.0, preview.getScale());
        assertEquals(2.0F, render(preview).getScaleX(0));
        assertEquals(WIDTH / 2.0F + 4 * SCALE, render(preview).getX(0));
        assertThrows(IllegalArgumentException.class, () -> preview.setZoom(ObjectPreview.MAX_ZOOM + 1));
        assertThrows(IllegalArgumentException.class, () -> preview.setZoom(0));

        preview.setShapesVisible(false);
        assertFalse(preview.isShapesVisible());
        assertEquals(1, render(preview).size());
        preview.setShapesVisible(true);
        preview.setSpriteVisible(false);
        assertFalse(preview.isSpriteVisible());
        assertEquals(4, render(preview).size());
        preview.setSpriteVisible(true);

        assertEquals(ObjectPreview.NO_BACKGROUND, preview.getBackground());
        preview.setBackground(BLUE);
        final CommandBuffer buffer = render(preview);
        assertEquals(0xFF000000 | BLUE, buffer.getTint(0));
        assertEquals((float) WIDTH, buffer.getScaleX(0));
        assertThrows(IllegalArgumentException.class, () -> preview.setBackground(0x1000000));
        assertThrows(IllegalArgumentException.class, () -> preview.setBackground(-2));

        final int shapes = buffer.getTexture(0);
        final int image = buffer.getTexture(1);
        preview.close();
        preview.close();
        assertFalse(backend.isAlive(shapes));
        assertFalse(backend.isAlive(image));
        assertEquals(0, preview.getWorld().getObjectCount());
        assertThrows(IllegalStateException.class, () -> preview.update(1.0));
    }

    /**
     * Test the refusals of the creation: no document, registry, resources or textures, a size not positive, another
     * format, a file the reader refuses.
     *
     * @throws IOException If the file cannot be read.
     */
    @Test
    void testCreateRefused() throws IOException
    {
        final RecordingBackend backend = new RecordingBackend();
        final EditDocument document = open(HERO);
        final EditDocument sheet = EditDocument.open(Files.readAllBytes(folder.resolve(SHEET.path())),
                                                     SHEET,
                                                     SHEET_FORMAT,
                                                     new Resources(new StreamProvider()));
        final EditDocument unknown = open(HERO);
        apply(unknown, Operation.add("/traits/game:unknown", "none"));
        final var textures = backend.getTextureStore();

        assertThrows(IllegalArgumentException.class,
                     () -> new ObjectPreview(null, registry, resources, textures, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class,
                     () -> new ObjectPreview(document, null, resources, textures, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class,
                     () -> new ObjectPreview(document, registry, null, textures, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class,
                     () -> new ObjectPreview(document, registry, resources, null, WIDTH, HEIGHT));
        assertThrows(IllegalArgumentException.class,
                     () -> new ObjectPreview(document, registry, resources, textures, 0, HEIGHT));
        assertThrows(IllegalArgumentException.class,
                     () -> new ObjectPreview(document, registry, resources, textures, WIDTH, 0));
        assertThrows(IllegalArgumentException.class,
                     () -> new ObjectPreview(sheet, registry, resources, textures, WIDTH, HEIGHT));
        assertThrows(DefinitionException.class,
                     () -> new ObjectPreview(unknown, registry, resources, textures, WIDTH, HEIGHT));
    }
}
