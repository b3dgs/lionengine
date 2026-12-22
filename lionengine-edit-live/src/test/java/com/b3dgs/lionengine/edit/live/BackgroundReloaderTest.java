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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.graphics.Background;
import com.b3dgs.lionengine.graphics.BackgroundLoader;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PerspectiveLayer;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.LineTable;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link BackgroundReloader} through a {@link LiveEditor}: a background follows a changed background file at
 * its next render, a refused change is reported for all the backgrounds of the file and changes none, undo brings the
 * old commands back, and nothing is closed (REQ-EDIT-004).
 */
final class BackgroundReloaderTest
{
    /** Key of the background file. */
    private static final ResourceKey VALLEY = new ResourceKey("bg/valley.json");
    /** Key of the plain image: 96 by 24 pixels. */
    private static final ResourceKey PLAIN_IMAGE = new ResourceKey("bg/plain.png");
    /** Key of the sky image: 64 by 32 pixels. */
    private static final ResourceKey SKY_IMAGE = new ResourceKey("bg/sky.png");
    /** The file: a sky and a plain. */
    private static final String VALLEY_FILE = """
        {
          "format": "lionengine.background",
          "version": 1,
          "horizon": 100,
          "parallax": [
            {"name": "sky", "image": "bg/sky.png", "factor": {"x": 0.25, "y": 0.5}}
          ],
          "perspective": [
            {"name": "plain", "image": "bg/plain.png", "factor": {"near": 1, "y": 0.25},
             "scale": {"far": 0.5, "near": 2}, "anchor": "HORIZON"}
          ]
        }
        """;
    /** Key of the file of a background built from other images. */
    private static final ResourceKey OTHER = new ResourceKey("bg/other.json");
    /** Tolerance of a scale. */
    private static final double SCALE_TOLERANCE = 0.1;
    /** Pointer of the near scale of the plain. */
    private static final String NEAR = "/perspective/0/scale/near";
    /** Pointer of the image of the plain. */
    private static final String IMAGE = "/perspective/0/image";
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Rows of the plain image. */
    private static final int ROWS = 24;
    /** Near scale given by the change. */
    private static final double DEEP = 3.0;
    /** Scroll of the renders. */
    private static final double SCROLL = 50.0;
    /** Seconds of an update. */
    private static final double STEP = 0.25;
    /** Updates of the allocation measurement. */
    private static final int ITERATIONS = 10_000;
    /** Bytes tolerated for the measurement itself. */
    private static final long TOLERANCE = 1024L;

    /**
     * Returns the entries of the commands as text: source, position and line table.
     *
     * @param commands The commands.
     * @return The description.
     */
    private static String describe(CommandBuffer commands)
    {
        final StringBuilder text = new StringBuilder();
        final RenderCommand command = new RenderCommand();
        for (int rank = 0; rank < commands.size(); rank++)
        {
            commands.read(rank, command);
            text.append(command.getSourceX())
                .append(' ')
                .append(command.getSourceY())
                .append(" at ")
                .append(command.getX())
                .append(' ')
                .append(command.getY());
            final LineTable table = command.getLineTable();
            for (int line = 0; table != null && line < table.getLineCount(); line++)
            {
                text.append(' ').append(table.getStart(line)).append(':').append(table.getStep(line));
            }
            text.append('\n');
        }
        return text.toString();
    }

    /** The inbox, delivered by the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 64);
    /** The files of the game. */
    private FakeResourceProvider files;
    /** The resources of the game. */
    private Resources resources;
    /** The image cache. */
    private ImageCache cache;
    /** The editor. */
    private LiveEditor editor;
    /** The reloader. */
    private BackgroundReloader reloader;
    /** The background. */
    private Background background;

    /**
     * Builds the game: a background loaded from its file, the editor and the reloader.
     */
    @BeforeEach
    void prepare()
    {
        files = new FakeResourceProvider(false);
        files.put(PLAIN_IMAGE, PngWriter.rgba(96, ROWS, new int[96 * ROWS]).write());
        files.put(SKY_IMAGE, PngWriter.rgba(64, 32, new int[64 * 32]).write());
        files.put(VALLEY, LiveTesting.bytes(VALLEY_FILE));
        resources = new Resources(files);
        final RecordingBackend backend = new RecordingBackend();
        cache = new ImageCache(resources, backend);
        final EditFormat format = new EditFormat(BackgroundLoader.FORMAT,
                                                 BackgroundLoader.getSchema(),
                                                 (root, res, key) -> new BackgroundLoader(res).load(key));
        editor = new LiveEditor(EditProfile.DEVELOPMENT,
                                inbox,
                                resources,
                                List.of(format),
                                new SaveStore(new FakeResourceProvider(true)),
                                new Log());
        reloader = new BackgroundReloader(resources);
        editor.register(BackgroundLoader.FORMAT, reloader);
        background = new Background(new BackgroundLoader(resources).load(VALLEY), cache);
        reloader.add(VALLEY, background);
    }

    /**
     * Closes the background, which the reloader never does.
     */
    @AfterEach
    void release()
    {
        background.close();
    }

    /**
     * Renders a background at the scroll of the tests.
     *
     * @param target The background.
     * @return The commands as text.
     */
    private String render(Background target)
    {
        commands.clear();
        target.render(commands, SCROLL, 0.0, WIDTH, HEIGHT);
        return describe(commands);
    }

    /**
     * Posts a group of one operation to the editor and delivers it.
     *
     * @param operation The operation.
     * @return {@code true} if the editor took the group.
     */
    private boolean post(Operation operation)
    {
        final boolean posted = editor.post(VALLEY, new OperationGroup(List.of(operation)));
        inbox.deliverAll();
        return posted;
    }

    /**
     * A change of the near scale of the plain is seen by the next render, and by no other; undo gives the old commands
     * back; nothing is closed.
     */
    @Test
    void testScaleFollowed()
    {
        final String before = render(background);

        assertTrue(post(Operation.replace(NEAR, DEEP)));
        final String after = render(background);

        assertNotEquals(before, after);
        assertEquals(0, editor.getRefusalCount());
        assertTrue(editor.postUndo(VALLEY));
        inbox.deliverAll();
        assertEquals(before, render(background));
        assertFalse(background.isClosed());
        assertEquals(0, editor.getRefusalCount());
    }

    /**
     * The plain spreads by the new near scale: its nearest row is scaled by it at the next render.
     */
    @Test
    void testNearScale()
    {
        final PerspectiveLayer plain = background.getPerspective("plain");
        render(background);
        assertEquals(2.0, plain.getRowScale(ROWS - 1), SCALE_TOLERANCE);

        assertTrue(post(Operation.replace(NEAR, DEEP)));
        render(background);

        assertEquals(DEEP, plain.getRowScale(ROWS - 1), SCALE_TOLERANCE);
    }

    /**
     * A change of the image is refused for every background of the file, reported, and changes none.
     */
    @Test
    void testImageRefused()
    {
        try (Background other = new Background(new BackgroundLoader(resources).load(VALLEY), cache))
        {
            reloader.add(VALLEY, other);
            final String before = render(background);

            assertTrue(post(Operation.replace(IMAGE, "bg/sky.png")));

            assertEquals(1, editor.getRefusalCount());
            assertInstanceOf(IllegalArgumentException.class, editor.getLastRefusal());
            assertEquals(before, render(background));
            assertEquals(before, render(other));
            assertEquals(1, editor.getJournalSize());
        }
    }

    /**
     * A refusal for one background of the file changes none of the others: the background built from other images
     * refuses a change the first accepts, and the first is not changed either.
     */
    @Test
    void testCheckedBeforeAnyChange()
    {
        files.put(OTHER, LiveTesting.bytes(VALLEY_FILE.replace("bg/plain.png", "bg/sky.png")));
        try (Background other = new Background(new BackgroundLoader(resources).load(OTHER), cache))
        {
            reloader.add(VALLEY, other);
            final String before = render(background);

            assertTrue(post(Operation.replace(NEAR, DEEP)));

            assertEquals(1, editor.getRefusalCount());
            assertInstanceOf(IllegalArgumentException.class, editor.getLastRefusal());
            assertEquals(before, render(background));
        }
    }

    /**
     * A background closed by the game while still added is skipped and reported as a refusal; the others follow.
     */
    @Test
    void testClosedSkipped()
    {
        final Background closed = new Background(new BackgroundLoader(resources).load(VALLEY), cache);
        reloader.add(VALLEY, closed);
        closed.close();
        final String before = render(background);

        assertTrue(post(Operation.replace(NEAR, DEEP)));

        assertEquals(1, editor.getRefusalCount());
        assertInstanceOf(IllegalArgumentException.class, editor.getLastRefusal());
        assertNotEquals(before, render(background));
        assertTrue(closed.isClosed());
    }

    /**
     * The reloader counts and forgets its backgrounds, ignores a file without background and checks its arguments.
     */
    @Test
    void testRemoveAndArguments()
    {
        assertEquals(1, reloader.getCount(VALLEY));
        assertEquals(0, reloader.getCount(SKY_IMAGE));
        assertFalse(reloader.remove(SKY_IMAGE, background));
        assertTrue(reloader.remove(VALLEY, background));
        assertFalse(reloader.remove(VALLEY, background));
        assertEquals(0, reloader.getCount(VALLEY));
        final String before = render(background);
        assertTrue(post(Operation.replace(NEAR, DEEP)));
        assertEquals(before, render(background));
        assertFalse(background.isClosed());

        assertThrows(IllegalArgumentException.class, () -> new BackgroundReloader(null));
        assertThrows(IllegalArgumentException.class, () -> reloader.add(null, background));
        assertThrows(IllegalArgumentException.class, () -> reloader.add(VALLEY, null));
        assertThrows(IllegalArgumentException.class, () -> reloader.remove(null, background));
        assertThrows(IllegalArgumentException.class, () -> reloader.remove(VALLEY, null));
        reloader.add(VALLEY, background);
        assertThrows(IllegalArgumentException.class, () -> reloader.add(VALLEY, background));
    }

    /**
     * Nothing is allocated by the updates and renders of a background while no file changes.
     */
    @Test
    void testNoAllocationWhileUnchanged()
    {
        render(background);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                background.update(STEP);
                commands.clear();
                background.render(commands, SCROLL, 0.0, WIDTH, HEIGHT);
            }
        }, TOLERANCE);
        assertTrue(allocated < TOLERANCE, "Allocated " + allocated + " bytes");
    }
}
