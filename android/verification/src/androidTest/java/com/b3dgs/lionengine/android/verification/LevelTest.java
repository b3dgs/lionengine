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
package com.b3dgs.lionengine.android.verification;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import org.junit.Test;
import org.junit.runner.RunWith;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.composition.level.LevelProgress;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelArea;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelLayer;
import com.b3dgs.lionengine.level.LevelLoader;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.LevelWriter;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.Transition;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.resources.MemoryProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Runs the places of a level and the progress through them on Android API 26 (REQ-EDIT-014, ADR-0428): the entries,
 * the checkpoints and the exits of a level file read, written and read again equal; the links of the exits checked
 * when a level is loaded, a target missing and an entry missing refused at their line; and a {@code LevelProgress}
 * keeping the farthest checkpoint while walking back, giving the restart point, entering an exit and restoring an
 * order. Expected values are the ones of the JVM tests of {@code lionengine-level} and {@code lionengine-composition}
 * (LevelPlacesTest, LevelProgressTest).
 */
@RunWith(AndroidJUnit4.class)
public final class LevelTest
{
    /** Source name of the documents. */
    private static final String SOURCE = "levels/meadow.json";
    /** Key of the level. */
    private static final ResourceKey MEADOW = new ResourceKey(SOURCE);
    /** Key of the other level. */
    private static final ResourceKey CAVE = new ResourceKey("levels/cave.json");
    /** The name of the first entry. */
    private static final String START = "start";
    /** A level with every list in two object layers. */
    private static final String FULL = """
        {"format": "lionengine.level", "version": 1, "width": 8, "height": 3, "layers": [
          {"name": "places", "objects": [],
           "entries": [{"name": "start", "point": [1.5, 1.0]}, {"name": "back", "point": [7.0, 1.0]}],
           "checkpoints": [{"name": "middle", "area": [4.0, 1.0, 0.5, 2.0], "restart": [4.0, 1.0], "order": 2}],
           "exits": [{"name": "door", "area": [7.5, 1.0, 0.5, 2.0], "level": "levels/cave.json", "entry": "start",
                      "transition": "CUT"},
                     {"name": "loop", "area": [0.0, 0.0, 0.5, 3.0], "level": "levels/meadow.json", "entry": "back"}]},
          {"name": "more", "objects": [],
           "checkpoints": [{"name": "first", "area": [2.0, 1.0, 0.5, 2.0], "restart": [2.0, 1.0], "order": 0}],
           "exits": [{"name": "pipe", "area": [5.0, 0.0, 1.0, 0.5], "level": "levels/cave.json", "entry": "start",
                      "transition": "SEAMLESS"}]}
        ]}
        """;
    /** The other level: an entry and an exit back to the first. */
    private static final String OTHER = """
        {"format": "lionengine.level", "version": 1, "width": 4, "height": 2, "layers": [
          {"name": "places", "objects": [], "entries": [{"name": "start", "point": [0.5, 0.5]}],
           "exits": [{"name": "out", "area": [3.5, 0.0, 0.5, 2.0], "level": "levels/meadow.json", "entry": "back"}]}
        ]}
        """;
    /** A level of one exit to the entry {@code %s} of the other level. */
    private static final String ONE_EXIT = """
        {"format": "lionengine.level", "version": 1, "width": 4, "height": 2, "layers": [
          {"name": "places", "objects": [],
           "exits": [{"name": "door", "area": [3.0, 0.0, 1.0, 2.0], "level": "levels/cave.json", "entry": "%s"}]}
        ]}
        """;
    /** The entry at the start. */
    private static final LevelEntry ENTRY_START = new LevelEntry("start", 1.0, 1.0);
    /** The entry at the door. */
    private static final LevelEntry ENTRY_DOOR = new LevelEntry("door", 15.0, 1.0);
    /** The first checkpoint, at 10 m. */
    private static final LevelCheckpoint TEN = new LevelCheckpoint("ten", area(10.0), 10.0, 1.0, 1);
    /** The second checkpoint, at 20 m. */
    private static final LevelCheckpoint TWENTY = new LevelCheckpoint("twenty", area(20.0), 20.0, 1.0, 2);
    /** A checkpoint of order 0, at 5 m. */
    private static final LevelCheckpoint FIVE = new LevelCheckpoint("five", area(5.0), 5.0, 1.0, 0);
    /** The exit at 28 m. */
    private static final LevelExit OUT = new LevelExit("out",
                                                       area(28.0),
                                                       new ResourceKey("levels/cave.json"),
                                                       "start",
                                                       Transition.CUT);
    /** An exit overlapping the first, after it. */
    private static final LevelExit OTHER_EXIT = new LevelExit("other",
                                                              new LevelArea(28.5, 0.0, 2.0, 3.0),
                                                              new ResourceKey("levels/sky.json"),
                                                              "start",
                                                              Transition.FADE);
    /** The level: the entries and the checkpoints in one layer, the exits in another. */
    private static final Level LEVEL = new Level(32,
                                                 4,
                                                 1.0,
                                                 List.of(new ObjectLayer("places",
                                                                         List.of(),
                                                                         List.of(),
                                                                         List.of(ENTRY_START, ENTRY_DOOR),
                                                                         List.of(TWENTY, TEN, FIVE),
                                                                         List.of()),
                                                         new ObjectLayer("exits",
                                                                         List.of(),
                                                                         List.of(),
                                                                         List.of(),
                                                                         List.of(),
                                                                         List.of(OUT, OTHER_EXIT))),
                                                 null,
                                                 null);
    /** Tolerance of a position. */
    private static final double EPSILON = 1.0E-12;

    /**
     * Creates the test.
     */
    public LevelTest()
    {
        super();
    }

    /**
     * Returns an area of 1 m by 3 m from the ground.
     *
     * @param x The left side.
     * @return The area.
     */
    private static LevelArea area(double x)
    {
        return new LevelArea(x, 0.0, 1.0, 3.0);
    }

    /**
     * Returns the box of a character of 0.5 m by 1 m standing at a position.
     *
     * @param box The box set.
     * @param x The middle of its bottom.
     * @return The box.
     */
    private static Box at(Box box, double x)
    {
        box.set(x, 1.5, 0.5, 1.0);
        return box;
    }

    /**
     * Returns resources holding the levels.
     *
     * @param meadow The text of the first level.
     * @param cave The text of the other level, {@code null} for none.
     * @return The resources.
     * @throws IOException If a file cannot be written.
     */
    private static Resources resources(String meadow, String cave) throws IOException
    {
        final MemoryProvider provider = new MemoryProvider();
        try (OutputStream output = provider.openWrite(MEADOW))
        {
            output.write(meadow.getBytes(StandardCharsets.UTF_8));
        }
        if (cave != null)
        {
            try (OutputStream output = provider.openWrite(CAVE))
            {
                output.write(cave.getBytes(StandardCharsets.UTF_8));
            }
        }
        return new Resources(provider);
    }

    /**
     * Each list is read in the order of the file, written, and read again equal; two levels linking to each other load,
     * each with its links checked; an exit whose target is missing or whose target has no entry of its name is
     * refused at its line, its path and its member (LevelPlacesTest.testReadWrite, testLinked, testTargetMissing,
     * testEntryMissing).
     *
     * @throws IOException If a file cannot be written.
     */
    @Test
    public void testPlaces() throws IOException
    {
        final Level level = LevelReader.read(new JsonReader().read(FULL, SOURCE), null, null);
        final ObjectLayer places = (ObjectLayer) level.layers().get(0);
        assertEquals(List.of(new LevelEntry(START, 1.5, 1.0), new LevelEntry("back", 7.0, 1.0)), places.entries());
        assertEquals(List.of(new LevelCheckpoint("middle", new LevelArea(4.0, 1.0, 0.5, 2.0), 4.0, 1.0, 2)),
                     places.checkpoints());
        assertEquals(new LevelExit("door", new LevelArea(7.5, 1.0, 0.5, 2.0), CAVE, START, Transition.CUT),
                     places.exits().get(0));
        assertEquals(Transition.FADE, places.exits().get(1).transition());
        final ObjectLayer more = (ObjectLayer) level.layers().get(1);
        assertEquals(0, more.checkpoints().get(0).order());
        assertEquals(Transition.SEAMLESS, more.exits().get(0).transition());
        final byte[] written = new LevelWriter().write(level);
        assertEquals(level, LevelReader.read(new JsonReader().read(written, SOURCE), null, null));
        assertEquals(new String(written, StandardCharsets.UTF_8),
                     new String(new LevelWriter().write(LevelReader.read(new JsonReader().read(written, SOURCE),
                                                                         null,
                                                                         null)),
                                StandardCharsets.UTF_8));

        final Resources linked = resources(FULL, OTHER);
        assertEquals(level, new LevelLoader(linked).load(MEADOW));
        assertEquals(1, ((ObjectLayer) new LevelLoader(linked).load(CAVE).layers().get(0)).exits().size());

        final Resources missing = resources(String.format(Locale.ROOT, ONE_EXIT, START), null);
        final DefinitionException target = assertThrows(DefinitionException.class,
                                                        () -> new LevelLoader(missing).load(MEADOW));
        assertEquals(SOURCE, target.getSource());
        assertEquals(3, target.getLine());
        assertEquals("$.layers[0].exits[0].level", target.getPath());
        assertEquals("layers.exits.level", target.getParameter());
        assertTrue(target.getMessage(), target.getMessage().startsWith("Target level cannot be read: levels/cave.json"));

        final Resources noEntry = resources(String.format(Locale.ROOT, ONE_EXIT, "top"), OTHER);
        final DefinitionException entry = assertThrows(DefinitionException.class,
                                                       () -> new LevelLoader(noEntry).load(MEADOW));
        assertEquals(3, entry.getLine());
        assertEquals("$.layers[0].exits[0].entry", entry.getPath());
        assertTrue(entry.getMessage(), entry.getMessage().startsWith("Target level has no entry top"));
    }

    /**
     * Walking forward keeps each checkpoint crossed, walking back over a nearer one keeps the farthest, the restart
     * point follows the checkpoint kept; an exit is entered while the box overlaps it, the first of the level when two
     * do; the order set is kept as a save restored; the arguments are checked (LevelProgressTest.testWalkBack,
     * testExit, testOrderRestored, testRefusals).
     */
    @Test
    public void testProgress()
    {
        final LevelProgress progress = new LevelProgress(LEVEL, "start");
        final Box box = new Box();
        assertEquals(LevelProgress.NO_ORDER, progress.getOrder());
        assertNull(progress.getCheckpoint());
        assertEquals(1.0, progress.getRestartX(), EPSILON);
        assertSame(ENTRY_START, progress.getEntry());

        progress.update(at(box, 5.5));
        assertSame(FIVE, progress.getReached());
        progress.update(at(box, 7.0));
        assertNull(progress.getReached());
        progress.update(at(box, 10.5));
        assertSame(TEN, progress.getReached());
        progress.update(at(box, 20.5));
        assertSame(TWENTY, progress.getReached());
        assertEquals(20.0, progress.getRestartX(), EPSILON);
        progress.update(at(box, 10.5));
        assertNull(progress.getReached());
        progress.update(at(box, 5.5));
        assertNull(progress.getReached());
        assertSame(TWENTY, progress.getCheckpoint());
        assertEquals(2, progress.getOrder());
        assertEquals(20.0, progress.getRestartX(), EPSILON);
        assertEquals(1.0, progress.getRestartY(), EPSILON);

        progress.update(at(box, 27.0));
        assertNull(progress.getExit());
        progress.update(at(box, 28.75));
        assertSame(OUT, progress.getExit());
        progress.update(at(box, 30.0));
        assertSame(OTHER_EXIT, progress.getExit());
        progress.update(at(box, 3.0));
        assertNull(progress.getExit());

        final LevelProgress door = new LevelProgress(LEVEL, "door");
        box.set(15.0, 1.5, 12.0, 1.0);
        door.update(box);
        assertSame(TWENTY, door.getReached());
        assertEquals(15.0, new LevelProgress(LEVEL, "door").getRestartX(), EPSILON);

        final LevelProgress restored = new LevelProgress(LEVEL, "start");
        restored.setOrder(1);
        assertSame(TEN, restored.getCheckpoint());
        assertEquals(10.0, restored.getRestartX(), EPSILON);
        restored.update(at(box, 5.5));
        assertNull(restored.getReached());
        assertEquals(1, restored.getOrder());
        restored.setOrder(LevelProgress.NO_ORDER);
        assertNull(restored.getCheckpoint());
        assertThrows(IllegalArgumentException.class, () -> restored.setOrder(7));
        assertThrows(IllegalArgumentException.class, () -> new LevelProgress(LEVEL, "nowhere"));
        assertThrows(IllegalArgumentException.class, () -> new LevelProgress(null, "start"));
        final List<LevelLayer> none = List.of();
        assertThrows(IllegalArgumentException.class, () -> new LevelProgress(new Level(1, 1, 1.0, none, null, null), "start"));
        assertThrows(IllegalArgumentException.class, () -> restored.update(null));
    }
}
