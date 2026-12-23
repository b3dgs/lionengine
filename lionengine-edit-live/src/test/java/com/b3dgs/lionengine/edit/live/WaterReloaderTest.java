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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.InboxSpy;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.scenery.Water;
import com.b3dgs.lionengine.scenery.WaterLoader;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of {@link WaterReloader} through a {@link LiveEditor}: a water follows a changed water file at its next
 * resolve and render, a refused content changes none of the waters of the file, undo brings the old surface back, and
 * nothing is closed (REQ-EDIT-004).
 */
final class WaterReloaderTest
{
    /** Key of the water file. */
    private static final ResourceKey SEA = new ResourceKey("water/sea.json");
    /** The file: a surface at the line 100, a tide of 2 lines. */
    private static final String SEA_FILE = """
        {
          "format": "lionengine.water",
          "version": 1,
          "line": 100,
          "tide": {"lines": 2, "seconds": 6},
          "tint": {"color": "#3896E6", "opacity": 0.15}
        }
        """;
    /** Pointer of the rest line. */
    private static final String LINE = "/line";
    /** Pointer of the tide of the water. */
    private static final String TIDE = "/tide/lines";
    /** Pointer of the opacity of the tint. */
    private static final String TINT = "/tint/opacity";
    /** Width of the frame. */
    private static final int WIDTH = 320;
    /** Height of the frame. */
    private static final int HEIGHT = 180;
    /** Rest line given by the change. */
    private static final int MOVED = 150;
    /** Time of the high tide of the water, in seconds. */
    private static final double HIGH = 1.5;
    /** Updates of the allocation measurement. */
    private static final int ITERATIONS = 10_000;
    /** Bytes tolerated for the measurement itself. */
    private static final long TOLERANCE = 1024L;

    /** The inbox, delivered by the tests. */
    private final InboxSpy inbox = new InboxSpy();
    /** The commands. */
    private final CommandBuffer commands = new CommandBuffer(WIDTH, HEIGHT, 64);
    /** The files of the game. */
    private FakeResourceProvider files;
    /** The resources of the game. */
    private Resources resources;
    /** The shapes the water draws with. */
    private Shapes shapes;
    /** The editor. */
    private LiveEditor editor;
    /** The reloader. */
    private WaterReloader reloader;
    /** The water. */
    private Water water;

    /**
     * Builds the game: a water loaded from its file, the editor and the reloader.
     */
    @BeforeEach
    void prepare()
    {
        files = new FakeResourceProvider(false);
        files.put(SEA, LiveTesting.bytes(SEA_FILE));
        resources = new Resources(files);
        shapes = new Shapes(new RecordingBackend());
        final EditFormat format = new EditFormat(WaterLoader.FORMAT,
                                                 WaterLoader.getSchema(),
                                                 (root, res, key) -> new WaterLoader(res).load(key));
        editor = new LiveEditor(inbox,
                                resources,
                                List.of(format),
                                new SaveStore(new FakeResourceProvider(true)),
                                new Log());
        reloader = new WaterReloader(resources);
        editor.register(WaterLoader.FORMAT, reloader);
        water = new Water(new WaterLoader(resources).load(SEA), HEIGHT, shapes);
        reloader.add(SEA, water);
    }

    /**
     * Closes the water, which the reloader never does.
     */
    @AfterEach
    void release()
    {
        water.close();
        shapes.close();
    }

    /**
     * Resolves a water at the time of the tests and returns its surface.
     *
     * @param target The water.
     * @param time The time, in seconds.
     * @return The level line of the surface.
     */
    private int surface(Water target, double time)
    {
        target.resolve(0, time);
        return target.getSurface();
    }

    /**
     * Posts a group of one operation to the editor and delivers it.
     *
     * @param operation The operation.
     * @return {@code true} if the editor took the group.
     */
    private boolean post(Operation operation)
    {
        final boolean posted = editor.post(SEA, new OperationGroup(List.of(operation)));
        inbox.deliverAll();
        return posted;
    }

    /**
     * A change of the rest line is seen by the next resolve; undo gives the old surface back; nothing is closed.
     */
    @Test
    void testLineFollowed()
    {
        assertEquals(100, surface(water, 0.0));

        assertTrue(post(Operation.replace(LINE, MOVED)));

        assertEquals(MOVED, surface(water, 0.0));
        assertEquals(0, editor.getRefusalCount());
        assertTrue(editor.postUndo(SEA));
        inbox.deliverAll();
        assertEquals(100, surface(water, 0.0));
        assertFalse(water.isClosed());
        assertEquals(0, editor.getRefusalCount());
    }

    /**
     * A change of the tide moves the surface at the high tide, and of the tint the next render.
     */
    @Test
    void testTideAndTintFollowed()
    {
        assertEquals(102, surface(water, HIGH));

        assertTrue(post(Operation.replace(TIDE, 0)));
        assertEquals(100, surface(water, HIGH));

        assertTrue(post(Operation.replace(TINT, 0.5)));
        water.resolve(HEIGHT - 10, 0.0);
        commands.clear();
        water.render(commands, WIDTH);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(0, command);
        assertEquals(0.5F, command.getAlpha(), 0.0F);
        assertEquals(0, editor.getRefusalCount());
    }

    /**
     * A content the water reader refuses is reported and changes no water of the file, nor the journal.
     */
    @Test
    void testRefusedChangesNone()
    {
        final Water other = new Water(new WaterLoader(resources).load(SEA), HEIGHT, shapes);
        reloader.add(SEA, other);

        assertTrue(post(Operation.replace(LINE, -1)));

        assertEquals(1, editor.getRefusalCount());
        assertInstanceOf(DefinitionException.class, editor.getLastRefusal());
        assertEquals(100, surface(water, 0.0));
        assertEquals(100, surface(other, 0.0));
        assertEquals(0, editor.getJournalSize());
        other.close();
    }

    /**
     * A water closed by the game while still added is skipped and reported as a refusal; the others follow.
     */
    @Test
    void testClosedSkipped()
    {
        final Water closed = new Water(new WaterLoader(resources).load(SEA), HEIGHT, shapes);
        reloader.add(SEA, closed);
        closed.close();

        assertTrue(post(Operation.replace(LINE, MOVED)));

        assertEquals(1, editor.getRefusalCount());
        assertInstanceOf(IllegalArgumentException.class, editor.getLastRefusal());
        assertEquals(MOVED, surface(water, 0.0));
        assertTrue(closed.isClosed());
    }

    /**
     * The reloader counts and forgets its waters, ignores a file without water and checks its arguments.
     */
    @Test
    void testRemoveAndArguments()
    {
        assertEquals(1, reloader.getCount(SEA));
        assertEquals(0, reloader.getCount(new ResourceKey("water/other.json")));
        assertFalse(reloader.remove(new ResourceKey("water/other.json"), water));
        assertTrue(reloader.remove(SEA, water));
        assertFalse(reloader.remove(SEA, water));
        assertEquals(0, reloader.getCount(SEA));
        assertTrue(post(Operation.replace(LINE, MOVED)));
        assertEquals(100, surface(water, 0.0));
        assertFalse(water.isClosed());

        assertThrows(IllegalArgumentException.class, () -> new WaterReloader(null));
        assertThrows(IllegalArgumentException.class, () -> reloader.add(null, water));
        assertThrows(IllegalArgumentException.class, () -> reloader.add(SEA, null));
        assertThrows(IllegalArgumentException.class, () -> reloader.remove(null, water));
        assertThrows(IllegalArgumentException.class, () -> reloader.remove(SEA, null));
        reloader.add(SEA, water);
        assertThrows(IllegalArgumentException.class, () -> reloader.add(SEA, water));
    }

    /**
     * The reader refuses a content out of range with its field, which the reloader lets through.
     */
    @Test
    void testReaderRefusal()
    {
        files.put(SEA, LiveTesting.bytes(SEA_FILE.replace("\"line\": 100", "\"line\": -1")));
        final WaterLoader loader = new WaterLoader(resources);
        assertThrows(DefinitionException.class, () -> loader.load(SEA));
    }

    /**
     * Nothing is allocated by the resolves and renders of a water while no file changes.
     */
    @Test
    void testNoAllocationWhileUnchanged()
    {
        water.resolve(HEIGHT - 10, 0.0);
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < ITERATIONS; i++)
            {
                water.resolve(HEIGHT - 10, i * 0.01);
                commands.clear();
                water.render(commands, WIDTH);
            }
        }, TOLERANCE);
        assertTrue(allocated < TOLERANCE, "Allocated " + allocated + " bytes");
    }
}
