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
package com.b3dgs.lionengine.editor.view.level;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.Transition;

/**
 * Test the gestures of the entries, the checkpoints and the exits of a level without a toolkit (ADR-0436, ADR-0480),
 * and what the inspector of a place offers.
 */
final class PlaceToolsTest
{
    /** The places added to the level. */
    private static final String PLACES = """
        "entries": [{"name": "west", "point": [0.5, 1.0]}],
        "checkpoints": [{"name": "middle", "area": [3.0, 0.0, 1.0, 2.0], "restart": [3.5, 1.0], "order": 0}],
        "exits": [{"name": "east", "area": [7.0, 0.0, 1.0, 3.0], "level": "level/meadow.json", "entry": "west",
                   "transition": "CUT"}],
        "objects": [""";

    /** The front end. */
    private GestureBench bench;
    /** The tools. */
    private PlaceTools places;

    /**
     * Opens the level with its places.
     *
     * @param folder The folder of the project.
     * @throws IOException If a file cannot be copied.
     */
    @BeforeEach
    void open(@TempDir Path folder) throws IOException
    {
        bench = new GestureBench(folder, PLACES);
        places = bench.getTools().getPlaces();
    }

    /**
     * Creates a pointer.
     *
     * @param tool The tool.
     * @param x The horizontal position, in meters.
     * @param y The vertical position, in meters.
     * @return The pointer.
     */
    private static LevelPress at(LevelTool tool, double x, double y)
    {
        return GestureBench.at(tool, x, y, 1, false);
    }

    /**
     * A click adds an entry, selected and named by a question.
     */
    @Test
    void testEntry()
    {
        bench.answer("");
        assertFalse(bench.getTools().press(at(LevelTool.ENTRY, 2.25, 1.0)));
        bench.answer("door");
        assertTrue(bench.getTools().press(at(LevelTool.ENTRY, 2.25, 1.0)), bench::getRefused);
        assertEquals(PlaceTools.PLACE_NAME + ": entry 2", bench.getQuestions().get(1));
        assertEquals(new LevelEntry("door", 2.25, 1.0), bench.getThings().entries().get(1));
        assertEquals(new PlaceItem(LevelTool.ENTRY, GestureBench.THINGS, 1), places.getSelection());
        assertFalse(bench.getTools().press(GestureBench.on(GestureBench.GROUND, LevelTool.ENTRY, 2.0, 1.0, 1, false)));
    }

    /**
     * A drag then a click add a checkpoint, a drag an exit to the level itself.
     */
    @Test
    void testCheckpointAndExit()
    {
        assertFalse(bench.gesture(at(LevelTool.CHECKPOINT, 1.0, 0.0), at(LevelTool.CHECKPOINT, 2.0, 2.0)));
        assertEquals(new LevelArea(1.0, 0.0, 1.0, 2.0), places.getPendingArea());
        bench.answer("second");
        assertTrue(bench.getTools().press(at(LevelTool.CHECKPOINT, 1.5, 1.0)), bench::getRefused);
        final LevelCheckpoint added = bench.getThings().checkpoints().get(1);
        assertEquals(1, added.order());
        assertEquals(1.5, added.restartX());
        assertNull(places.getPendingArea());

        bench.answer("out");
        assertTrue(bench.gesture(at(LevelTool.EXIT, 5.0, 0.0), at(LevelTool.EXIT, 6.0, 1.0)), bench::getRefused);
        final LevelExit exit = bench.getThings().exits().get(1);
        assertEquals(GestureBench.MEADOW, exit.level().path());
        assertEquals("west", exit.entry());
        assertEquals(Transition.FADE, exit.transition());
        assertFalse(bench.gesture(at(LevelTool.EXIT, 5.0, 0.0), at(LevelTool.EXIT, 5.0, 0.0)), "no area");
    }

    /**
     * The select tool moves each kind of place and drops it for an object; a removed place is no longer selected.
     */
    @Test
    void testMoveAndRemove()
    {
        assertTrue(bench.gesture(at(LevelTool.SELECT, 0.5, 1.0), at(LevelTool.SELECT, 1.0, 2.0)), bench::getRefused);
        assertEquals(new LevelEntry("west", 1.0, 2.0), bench.getThings().entries().get(0));
        assertNotNull(places.getSelection().getArea(bench.getLevel()));
        assertTrue(bench.gesture(at(LevelTool.SELECT, 3.5, 0.5), at(LevelTool.SELECT, 4.5, 0.5)), bench::getRefused);
        assertEquals(4.5, bench.getThings().checkpoints().get(0).restartX());
        places.selectExit(GestureBench.THINGS, 0);
        assertEquals("east", places.getSelection().getExit(bench.getLevel()).name());
        assertTrue(bench.gesture(at(LevelTool.SELECT, 7.75, 0.5), at(LevelTool.SELECT, 6.75, 0.5)), bench::getRefused);
        assertEquals(6.0, bench.getThings().exits().get(0).area().x());
        assertFalse(bench.gesture(at(LevelTool.SELECT, 6.75, 0.5), at(LevelTool.SELECT, 6.75, 0.5)), "not moved");

        assertTrue(bench.getTools().remove());
        assertEquals(List.of(), bench.getThings().exits());
        assertNull(places.getSelection());
        places.select(new PlaceItem(LevelTool.CHECKPOINT, GestureBench.THINGS, 0));
        assertTrue(places.remove());
        places.select(new PlaceItem(LevelTool.ENTRY, GestureBench.THINGS, 0));
        assertTrue(places.remove());
        assertFalse(places.remove());
        bench.answer("lost");
        assertFalse(bench.gesture(at(LevelTool.EXIT, 5.0, 0.0), at(LevelTool.EXIT, 6.0, 1.0)));
        assertEquals(PlaceTools.ERROR_NO_ENTRY, bench.getRefused());
    }

    /**
     * An exit is offered the levels of the project and the entries of its target, those of the level edited included;
     * a target that cannot be read offers none.
     */
    @Test
    void testLinks()
    {
        final LevelLinks links = new LevelLinks(bench.getWorkspace(), bench.getFile());
        assertEquals(List.of(GestureBench.MEADOW), links.getLevels());
        assertEquals(List.of("west"), links.getEntries(GestureBench.MEADOW));
        assertEquals(List.of(), links.getEntries("level/missing.json"));
        assertEquals(List.of(GestureBench.MEADOW),
                     LevelLinks.getKeys(bench.getWorkspace(), bench.getFile(), LevelReader.FORMAT));
    }

    /**
     * A field of the inspector changes one value of a place, the others kept.
     */
    @Test
    void testChanges()
    {
        final LevelEntry entry = bench.getThings().entries().get(0);
        final LevelCheckpoint checkpoint = bench.getThings().checkpoints().get(0);
        final LevelExit exit = bench.getThings().exits().get(0);

        assertEquals(new LevelEntry("a", entry.x(), entry.y()), PlaceChanges.rename(entry, "a"));
        assertEquals(checkpoint.area(), PlaceChanges.change(checkpoint, "b", 3).area());
        final LevelExit changed = PlaceChanges.change(exit, "c", "level/other.json", "door", Transition.FADE);
        assertEquals("level/other.json", changed.level().path());
        assertEquals(exit.area(), changed.area());
    }
}
