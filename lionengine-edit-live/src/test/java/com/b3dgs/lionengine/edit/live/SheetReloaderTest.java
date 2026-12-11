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
package com.b3dgs.lionengine.edit.live;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.graphics.AnimatedSprite;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.Sprite;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link SheetReloader} through a {@link LiveEditor}: the animation of a living sprite follows a changed
 * sheet file (REQ-EDIT-004).
 */
final class SheetReloaderTest
{
    /** Key of the sheet file. */
    private static final ResourceKey HERO = new ResourceKey("sheets/hero.json");
    /** Key of the image, 64 by 32 pixels: 8 cells of 16 pixels. */
    private static final ResourceKey IMAGE = new ResourceKey("sprites/hero.png");
    /** The sheet file: a walk of two frames of a quarter of a second, an idle of one frame. */
    private static final String HERO_FILE = """
        {
          "format": "lionengine.sheet",
          "version": 1,
          "image": "sprites/hero.png",
          "cellWidth": 16,
          "cellHeight": 16,
          "animations": {
            "walk": {"frames": [0, 1], "frameDuration": 0.25, "loop": "loop"},
            "idle": {"frames": [4], "frameDuration": 1.0, "loop": "loop"}
          }
        }
        """;
    /** Pointer of the duration of the walk. */
    private static final String DURATION = "/animations/walk/frameDuration";
    /** Seconds of an update. */
    private static final double STEP = 0.25;
    /** Duration given to the walk by the change. */
    private static final double SLOW = 100.0;
    /** Updates of the allocation measurement. */
    private static final int ITERATIONS = 100_000;
    /** Bytes tolerated for the measurement itself. */
    private static final long TOLERANCE = 1024L;

    /**
     * Writes a blank image of 64 by 32 pixels.
     *
     * @return The bytes of the PNG.
     * @throws IOException If the image cannot be written.
     */
    private static byte[] image() throws IOException
    {
        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB), "png", output);
        return output.toByteArray();
    }

    /** The inbox, delivered by the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** The files of the game. */
    private FakeResourceProvider files;
    /** The resources of the game. */
    private Resources resources;
    /** The editor. */
    private LiveEditor editor;
    /** The reloader. */
    private SheetReloader reloader;
    /** The sheet. */
    private SpriteSheet sheet;
    /** The living sprite, walking. */
    private AnimatedSprite hero;

    /**
     * Builds the game: a sheet loaded from its file, a sprite walking, the editor and the reloader.
     *
     * @throws IOException If the image cannot be written.
     */
    @BeforeEach
    void prepare() throws IOException
    {
        files = new FakeResourceProvider(false);
        files.put(IMAGE, image());
        files.put(HERO, LiveTesting.bytes(HERO_FILE));
        resources = new Resources(files);
        final RecordingBackend backend = new RecordingBackend();
        final EditFormat format = new EditFormat(SheetLoader.FORMAT,
                                                 SheetLoader.getSchema(),
                                                 (root, res, key) -> check(res, key, backend));
        editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                inbox,
                                resources,
                                List.of(format),
                                new SaveStore(new FakeResourceProvider(true)),
                                new Log());
        reloader = new SheetReloader(resources);
        editor.register(SheetLoader.FORMAT, reloader);
        sheet = new SheetLoader(resources).load(new SheetGroup(new ImageCache(resources, backend)), HERO);
        hero = new AnimatedSprite(new Sprite(sheet));
        hero.play(sheet.getAnimation("walk"));
        reloader.add(HERO, sheet, hero);
    }

    /**
     * The check of the format: the engine reader, on a group released at once.
     *
     * @param res The resources serving the content to check.
     * @param key The key.
     * @param backend The backend.
     */
    private static void check(Resources res, ResourceKey key, RecordingBackend backend)
    {
        final SheetGroup group = new SheetGroup(new ImageCache(res, backend));
        try
        {
            new SheetLoader(res).load(group, key);
        }
        finally
        {
            group.release();
        }
    }

    /**
     * Posts a group that replaces the duration of the walk and delivers it.
     *
     * @param duration The duration.
     * @return {@code true} if the editor took the group.
     */
    private boolean setDuration(double duration)
    {
        final boolean posted = editor.post(HERO, new OperationGroup(List.of(Operation.replace(DURATION, duration))));
        inbox.deliverAll();
        return posted;
    }

    /**
     * A longer duration of a frame is followed by the animation of the living sprite, which keeps its frame, then
     * updates without allocating; undo brings the old duration back.
     */
    @Test
    void testDurationFollowed()
    {
        hero.update(STEP);
        assertEquals(1, hero.getSprite().getFrame());

        assertTrue(setDuration(SLOW));
        hero.update(STEP);

        assertEquals(SLOW, hero.getAnimation().getFrameDuration(0), 0.0);
        assertEquals(SLOW, sheet.getAnimation("walk").getFrameDuration(1), 0.0);
        assertEquals(1, hero.getFrameIndex());
        assertEquals(STEP, hero.getFrameTime(), 0.0);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                hero.update(STEP);
            }
        }, TOLERANCE);
        assertTrue(allocated < TOLERANCE, "Allocated " + allocated + " bytes");
        assertTrue(editor.postUndo(HERO));
        inbox.deliverAll();
        assertEquals(STEP, hero.getAnimation().getFrameDuration(0), 0.0);
        assertEquals(0, editor.getRefusalCount());
    }

    /**
     * New frames of an animation are shown at once; a sprite that plays another animation of the sheet, or none, is
     * left alone.
     */
    @Test
    void testFramesFollowed()
    {
        final AnimatedSprite idle = new AnimatedSprite(new Sprite(sheet));
        idle.play(sheet.getAnimation("idle"));
        final AnimatedSprite none = new AnimatedSprite(new Sprite(sheet));
        reloader.add(HERO, sheet, idle);
        reloader.add(HERO, sheet, none);
        assertEquals(3, reloader.getCount(HERO));

        final JsonReader reader = new JsonReader();
        assertTrue(editor.post(HERO,
                               new OperationGroup(List.of(Operation.replace("/animations/walk/frames",
                                                                            reader.read(LiveTesting.bytes("[6, 7, 5]"),
                                                                                        "test"))))));
        inbox.deliverAll();

        assertEquals(3, sheet.getAnimation("walk").getFrameCount());
        assertEquals(3, hero.getAnimation().getFrameCount());
        assertEquals(6, hero.getSprite().getFrame());
        assertEquals(4, idle.getSprite().getFrame());
        assertEquals(1, idle.getAnimation().getFrameCount());
        assertEquals(0, editor.getRefusalCount());
    }

    /**
     * A change of the cells, a frame outside them, or a missing animation that a sprite plays is refused and
     * reported, the sheet and the sprite unchanged.
     */
    @Test
    void testRefused()
    {
        final Animation walk = hero.getAnimation();
        assertTrue(editor.post(HERO, new OperationGroup(List.of(Operation.replace("/cellWidth", 8L)))));
        inbox.deliverAll();
        assertEquals(1, editor.getRefusalCount());
        assertInstanceOf(IllegalArgumentException.class, editor.getLastRefusal());

        assertTrue(editor.post(HERO, new OperationGroup(List.of(Operation.remove("/animations/walk")))));
        inbox.deliverAll();
        assertEquals(2, editor.getRefusalCount());
        assertInstanceOf(IllegalArgumentException.class, editor.getLastRefusal());
        assertEquals(walk, hero.getAnimation());
        assertEquals(walk, sheet.getAnimation("walk"));
    }

    /**
     * A removed sprite is left alone, and the arguments are checked.
     */
    @Test
    void testRemoveAndArguments()
    {
        assertTrue(reloader.remove(HERO, hero));
        assertFalse(reloader.remove(HERO, hero));
        assertEquals(0, reloader.getCount(HERO));
        assertTrue(setDuration(SLOW));
        assertEquals(STEP, hero.getAnimation().getFrameDuration(0), 0.0);

        assertThrows(IllegalArgumentException.class, () -> new SheetReloader(null));
        assertThrows(IllegalArgumentException.class, () -> reloader.add(null, sheet, hero));
        assertThrows(IllegalArgumentException.class, () -> reloader.add(HERO, null, hero));
        assertThrows(IllegalArgumentException.class, () -> reloader.add(HERO, sheet, null));
        assertThrows(IllegalArgumentException.class, () -> reloader.remove(null, hero));
        assertThrows(IllegalArgumentException.class, () -> reloader.remove(HERO, null));
        reloader.add(HERO, sheet, hero);
        assertThrows(IllegalArgumentException.class, () -> reloader.add(HERO, sheet, hero));
    }
}
