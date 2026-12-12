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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.camera.ViewTransform;
import com.b3dgs.lionengine.debug.BodyOutlines;
import com.b3dgs.lionengine.debug.CollisionBoxes;
import com.b3dgs.lionengine.dynamics.RigidBody;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.EngineExtension;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.ObjectPreview;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.file.FileProvider;
import com.b3dgs.lionengine.runtime.LoopConfig;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Test of {@link ObjectPreviewExample}, and the render parity of the object preview of the editor and of a game
 * (REQ-EDIT-006, REQ-EDIT-012, ADR-0330 decision 9, ADR-0373): for each object file of the examples, over the same
 * steps, the scene of the preview gives the render commands a game gives with the object created from the file by the
 * object reader of the engine in its world, a {@link Transformable} at the origin added when the file gives none, the
 * walk of the hero drawn at its position as {@link SheetPreviewExampleTest} draws it, and the debug drawing of its
 * shapes ({@link CollisionBoxes}, {@link BodyOutlines}) through a {@link Camera} at the scale of the editor, through
 * the recording backend.
 */
final class ObjectPreviewExampleTest
{
    /** The folder of the editor examples, which holds the hero sheet and the object files, in the class path. */
    private static final String EXAMPLES = "/com/b3dgs/lionengine/examples/editor/";
    /** The object files of the examples. */
    private static final List<String> OBJECTS = List.of(ObjectPreviewExample.HERO,
                                                        "objects/crate.json",
                                                        "objects/ball.json",
                                                        "objects/wedge.json");
    /** Path of the image of the sheet in the project folder. */
    private static final String IMAGE = "hero.png";
    /** Initial capacity of the buffer of the game. */
    private static final int CAPACITY = 8;
    /** Commands of a frame of the hero: its sprite and the four sides of its box. */
    private static final int HERO_COMMANDS = 5;
    /** Pixels per meter of the editor by default, as a whole number. */
    private static final int SCALE = (int) EditorRegistry.DEFAULT_PIXELS_PER_METER;

    /**
     * Copies the hero sheet, its image and the object files of the examples into a project folder.
     *
     * @param folder The project folder.
     * @throws IOException If a file cannot be copied.
     */
    private static void copy(Path folder) throws IOException
    {
        Files.createDirectories(folder.resolve("objects"));
        for (final String path : OBJECTS)
        {
            copy(folder, path);
        }
        copy(folder, SheetPreviewExample.HERO);
        copy(folder, IMAGE);
    }

    /**
     * Copies a file of the examples into a project folder.
     *
     * @param folder The project folder.
     * @param path The path of the file in the folder of the editor examples.
     * @throws IOException If the file cannot be copied.
     */
    private static void copy(Path folder, String path) throws IOException
    {
        try (InputStream input = ObjectPreviewExampleTest.class.getResourceAsStream(EXAMPLES + path))
        {
            Files.copy(input, folder.resolve(path));
        }
    }

    /**
     * Runs the preview of the editor over an object file, one frame after each step, as the example does, the hero
     * paired with the walk of its sheet.
     *
     * @param folder The project folder.
     * @param path The path of the object file in the folder.
     * @param backend The backend that records the frames.
     * @throws IOException If the file cannot be read.
     */
    private static void preview(Path folder, String path, RecordingBackend backend) throws IOException
    {
        final EditorRegistry registry = new EditorRegistry();
        new EngineExtension().register(registry);
        registry.addObjectSprite(new ResourceKey(ObjectPreviewExample.HERO),
                                 new ResourceKey(SheetPreviewExample.HERO),
                                 ObjectPreviewExample.WALK);
        final Workspace workspace = new Workspace(registry, List.of(folder.toFile()));
        final File file = folder.resolve(path).toFile();
        final EditDocument document = workspace.open(file);
        final Resources resources = workspace.getResources(file);
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        final EngineView view = new EngineView(backend,
                                               width,
                                               height,
                                               renderer -> new ObjectPreview(document,
                                                                             registry,
                                                                             resources,
                                                                             renderer.getTextureStore(),
                                                                             width,
                                                                             height),
                                               () -> 0L,
                                               new Log());
        view.pause();
        for (int i = 0; i < ObjectPreviewExample.STEPS; i++)
        {
            view.step();
            view.getLoop().iterate();
        }
        view.close();
    }

    /**
     * Runs a game over an object file: the object created in the world of the game by the object reader of the
     * engine, a position at the origin added when the file gives none, the walk of the hero played on an animated
     * sprite drawn at its position, then the debug drawing of the shapes of the world, through a camera centered on
     * the origin at the scale of the editor, one frame after each step.
     *
     * @param folder The project folder.
     * @param path The path of the object file in the folder.
     * @param backend The backend that records the frames.
     * @throws IOException If the file cannot be read.
     */
    private static void game(Path folder, String path, RecordingBackend backend) throws IOException
    {
        final int width = EditorRegistry.DEFAULT_LOGICAL_WIDTH;
        final int height = EditorRegistry.DEFAULT_LOGICAL_HEIGHT;
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final TraitStorage<RigidBody> bodies = world.register(RigidBody.TYPE);
        final TraitFactoryRegistry traits = new TraitFactoryRegistry(world);
        traits.register("lionengine:transformable", transformables, Transformable.FACTORY);
        traits.register("lionengine:collidable", collidables, Collidable.FACTORY);
        traits.register("lionengine:rigid-body", bodies, RigidBody.FACTORY);
        final JsonValue root = new JsonReader().read(Files.readAllBytes(folder.resolve(path)), path);
        final long object = ObjectDefinition.read(root, traits).create();
        world.flush();
        if (!transformables.has(object))
        {
            transformables.add(object);
            world.flush();
        }
        final Camera camera = new Camera(width, height, width / EditorRegistry.DEFAULT_PIXELS_PER_METER);
        final Shapes shapes = new Shapes(backend.getTextureStore());
        final CollisionBoxes boxes = new CollisionBoxes(world, transformables, collidables);
        final BodyOutlines outlines = new BodyOutlines(world, transformables, bodies);
        final HeroSprite hero = ObjectPreviewExample.HERO.equals(path) ? new HeroSprite(folder, backend) : null;
        final CommandBuffer buffer = new CommandBuffer(width, height, CAPACITY);
        for (int i = 0; i < ObjectPreviewExample.STEPS; i++)
        {
            buffer.clear();
            final ViewTransform view = camera.getViewTransform(1.0);
            if (hero != null)
            {
                hero.update();
                hero.render(buffer, view, transformables.get(object));
            }
            boxes.draw(buffer, shapes, view, 1.0);
            outlines.draw(buffer, shapes, view, 1.0);
            backend.present(buffer);
        }
        if (hero != null)
        {
            hero.release();
        }
        shapes.close();
    }

    /**
     * Test the example: the walk changes frame; the box is widened at step {@value ObjectPreviewExample#WIDEN_STEP}
     * and the next frame outlines the wider box; the collidable is removed at step
     * {@value ObjectPreviewExample#REMOVE_STEP} and the next frame shows the sprite alone; the world of the preview
     * holds the object alone; the document holds the changes, the file on the disk none; one frame was presented
     * after each step.
     *
     * @param folder The project folder.
     * @throws IOException If the files cannot be copied or read.
     */
    @Test
    void testRun(@TempDir Path folder) throws IOException
    {
        copy(folder);
        final RecordingBackend backend = new RecordingBackend();

        final ObjectPreviewExample.Result result = ObjectPreviewExample.run(folder.toFile(), backend, new Log());

        assertTrue(result.switches() > 1, String.valueOf(result.switches()));
        assertEquals(ObjectPreviewExample.OLD_WIDTH, result.widthBefore());
        assertEquals(ObjectPreviewExample.NEW_WIDTH, result.widthAfter());
        assertTrue(result.boxRemoved());
        assertEquals(1, result.objects());
        assertFalse(result.document().contains("lionengine:collidable"), result.document());
        assertEquals(ObjectPreviewExample.STEPS, backend.getFrameCount());
        final int widened = ObjectPreviewExample.WIDEN_STEP;
        assertEquals(ObjectPreviewExample.OLD_WIDTH * SCALE, backend.getFrame(widened - 1).get(1).getScaleX());
        assertEquals(ObjectPreviewExample.NEW_WIDTH * SCALE, backend.getFrame(widened).get(1).getScaleX());
        assertEquals(HERO_COMMANDS, backend.getFrame(ObjectPreviewExample.REMOVE_STEP - 1).size());
        assertEquals(1, backend.getFrame(ObjectPreviewExample.REMOVE_STEP).size());
        final String disk = Files.readString(folder.resolve(ObjectPreviewExample.HERO));
        assertTrue(disk.contains("lionengine:collidable"), disk);
        assertTrue(disk.contains("0.75"), disk);
    }

    /**
     * Test the render parity for each object file of the examples over {@value ObjectPreviewExample#STEPS} steps: the
     * preview of the editor and a game that creates the object from the file give the same commands, frame by frame.
     *
     * @param folder The project folder.
     * @throws IOException If the files cannot be copied or read.
     */
    @Test
    void testParity(@TempDir Path folder) throws IOException
    {
        copy(folder);

        for (final String path : OBJECTS)
        {
            final RecordingBackend editor = new RecordingBackend();
            final RecordingBackend game = new RecordingBackend();

            preview(folder, path, editor);
            game(folder, path, game);

            final List<String> expected = SheetPreviewExampleTest.describe(game);
            assertEquals(ObjectPreviewExample.STEPS, game.getFrameCount(), path);
            assertTrue(game.getFrame(0).size() > 1, path);
            assertEquals(expected, SheetPreviewExampleTest.describe(editor), path);
        }
    }

    /**
     * The sprite of the hero in the game: the sheet of its object loaded by {@link SheetLoader} from the project
     * folder, its walk played on an animated sprite drawn at the position of the object, as
     * {@link SheetPreviewExampleTest} draws it.
     */
    private static final class HeroSprite
    {
        /** The group of the sheet. */
        private final SheetGroup group;
        /** The walk. */
        private final AnimatedSprite sprite;

        /**
         * Loads the sheet of the hero and plays its walk.
         *
         * @param folder The project folder, the resource root of the game.
         * @param backend The backend of the textures.
         */
        HeroSprite(Path folder, RecordingBackend backend)
        {
            final Resources resources = new Resources(new FileProvider(folder.toFile()));
            group = new SheetGroup(new ImageCache(resources, backend.getTextureStore()));
            final SpriteSheet sheet = new SheetLoader(resources).load(group, new ResourceKey(SheetPreviewExample.HERO));
            sprite = new AnimatedSprite(new Sprite(sheet));
            sprite.play(sheet.getAnimation(ObjectPreviewExample.WALK));
        }

        /**
         * Plays one step of the walk.
         */
        void update()
        {
            sprite.update(LoopConfig.DEFAULT.stepSeconds());
        }

        /**
         * Draws the walk at the position of the object.
         *
         * @param buffer The buffer of the frame.
         * @param view The view of the camera.
         * @param position The position of the object.
         */
        void render(CommandBuffer buffer, ViewTransform view, Transformable position)
        {
            sprite.render(buffer, view.toScreenX(position.getX()), view.toScreenY(position.getY()));
        }

        /**
         * Releases the sheet.
         */
        void release()
        {
            group.release();
        }
    }
}
