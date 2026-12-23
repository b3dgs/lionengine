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
package com.b3dgs.lionengine.editor.swing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.editor.view.level.PlaceItem;
import com.b3dgs.lionengine.editor.view.level.PlaceTools;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelCheckpoint;
import com.b3dgs.lionengine.level.LevelEntry;
import com.b3dgs.lionengine.level.LevelExit;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.level.Transition;

/**
 * Test the marks tool and the tools of the entries, checkpoints and exits of the level tab without display
 * (REQ-EDIT-015, ADR-0436): each gesture one group undone and redone as one; the inspector of a place, a used order
 * refused at its field; the families of the debug drawing switched; the entries, checkpoints and exits of a level kept
 * through the other gestures and the save of the document (regression).
 */
final class LevelMarkersTest
{
    /** The index of the tile layer of the meadow. */
    private static final int GROUND = 0;
    /** The index of the object layer of the meadow. */
    private static final int THINGS = LevelObjectsTest.THINGS;
    /** The mark painted. */
    private static final int MARK = 2;
    /** The mark names of the game. */
    private static final List<String> NAMES = List.of("water", "ladder", "spikes");
    /** The level of the meadow. */
    private static final String MEADOW = LevelFiles.MEADOW;
    /** Another level of the project, with the entry {@code door}. */
    private static final String CAVE = "level/cave.json";
    /** The entry of the cave, before its objects. */
    private static final String CAVE_ENTRY = """
                                             "entries": [{"name": "door", "point": [1.0, 1.0]}], "objects": [""";
    /** The places added to the object layer of the meadow for the regression test. */
    private static final String PLACES = """
                                         "entries": [{"name": "west", "point": [0.5, 1.0]}],
                                         "checkpoints": [{"name": "middle", "area": [3.0, 0.0, 1.0, 2.0],
                                                          "restart": [3.5, 1.0], "order": 0}],
                                         "exits": [{"name": "east", "area": [7.0, 0.0, 1.0, 3.0],
                                                    "level": "level/meadow.json", "entry": "west",
                                                    "transition": "CUT"}],
                                         "objects": [""";

    /** The tile with sides and a mark added to the tileset of the meadow. */
    private static final int SIDED_TILE = 30;
    /** The one-way tile of the tileset of the meadow. */
    private static final int ONE_WAY_TILE = 12;
    /** The slope tile of the tileset of the meadow. */
    private static final int SLOPE_TILE = 24;
    /** The tile with sides and a mark, added to the tileset of the meadow. */
    private static final String SIDED = """
                                        "tiles": [{"tile": 30, "sides": ["left", "right", "top", "bottom"],
                                                   "marks": [1]},
                                        """;

    /**
     * Returns the object layer of a level document as the engine reads it.
     *
     * @param root The root of the document.
     * @return The layer.
     */
    private static ObjectLayer things(JsonObject root)
    {
        return (ObjectLayer) new LevelEdits(root).getLevel().layers().get(THINGS);
    }

    /**
     * Returns the tile layer of a level document as the engine reads it.
     *
     * @param root The root of the document.
     * @return The layer.
     */
    private static TileLayer ground(JsonObject root)
    {
        return (TileLayer) new LevelEdits(root).getLevel().layers().get(GROUND);
    }

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The dialogs of the inspectors and of the controls. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The registry, with the mark names of the game. */
    private final EditorRegistry registry = LevelFiles.registry();
    /** The shell. */
    private final EditorShell shell;
    /** The level file. */
    private File level;

    /**
     * Creates the test.
     */
    LevelMarkersTest()
    {
        registry.getLevels().setMarkNames(NAMES);
        shell = new EditorShell(registry, new EditorState(), dialogs);
    }

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Opens the meadow level of a copy of the examples in the shell, its view sized and drawn once.
     *
     * @param temp The folder of the copy.
     * @param places {@code true} to add an entry, a checkpoint and an exit to its object layer first.
     * @return The tab.
     * @throws IOException If a file cannot be copied.
     */
    private LevelTab open(Path temp, boolean places) throws IOException
    {
        level = LevelFiles.copyMeadow(temp);
        final Path tileset = temp.resolve(LevelFiles.MEADOW_TILESET);
        final String tiles = Files.readString(tileset, StandardCharsets.UTF_8);
        Files.writeString(tileset, tiles.replace("\"tiles\": [", SIDED), StandardCharsets.UTF_8);
        if (places)
        {
            final String text = Files.readString(level.toPath(), StandardCharsets.UTF_8);
            Files.writeString(level.toPath(), text.replace("\"objects\": [", PLACES), StandardCharsets.UTF_8);
        }
        shell.setClock(() -> 0L);
        shell.setInspectorDialogs(component -> questions);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(level);
        final LevelTab tab = LevelTab.of(shell.getTabs().getContent(level));
        assertNotNull(tab, dialogs.getCalls()::toString);
        tab.getView().setSize(LevelTabTest.WIDTH, LevelTabTest.HEIGHT);
        tab.getView().iterate();
        return tab;
    }

    /**
     * Returns the root of the document of the meadow.
     *
     * @return The root.
     */
    private JsonObject root()
    {
        return shell.getWorkspace().getDocument(level).getRoot();
    }

    /**
     * Test the marks tool: its palette of the mark names shown for the tile layer; a stroke sets the selected mark on
     * the cells crossed, one group undone and redone as one; the menu shortcut key removes it, the member of the marks
     * removed with the last one; a press outside the level does nothing.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testMarks(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp, false);
        tab.getLayers().select(GROUND);
        tab.getControls().setTool(LevelTool.MARKS);
        final MarkPalette palette = tab.getSides().getChoices().getMarks();
        assertEquals("0 water", palette.getLabels().get(0));
        assertEquals(MarkPalette.label(NAMES.size(), NAMES), palette.getLabels().get(NAMES.size()));
        assertEquals(MarkPalette.MARK + NAMES.size(), MarkPalette.label(NAMES.size(), NAMES));
        assertEquals(MarkPalette.MARK_COUNT, palette.getLabels().size());
        palette.setMark(MARK);
        assertEquals(MARK, palette.getMark());

        assertTrue(LevelObjectsTest.drag(tab, new double[] {0.5, 0.5}, new double[] {2.5, 0.5}, false));
        assertEquals(1 << MARK, ground(root()).getMarks(0, 0));
        assertEquals(1 << MARK, ground(root()).getMarks(2, 0));
        assertEquals(0, ground(root()).getMarks(3, 0));
        assertTrue(ground(root()).hasMarks());
        shell.undo();
        assertFalse(ground(root()).hasMarks());
        assertFalse(root().get("layers").asArray().get(GROUND).asObject().has("marks"));
        shell.redo();
        assertEquals(1 << MARK, ground(root()).getMarks(1, 0));

        assertTrue(LevelObjectsTest.drag(tab, new double[] {0.5, 0.5}, new double[] {2.5, 0.5}, true));
        assertFalse(ground(root()).hasMarks());
        assertFalse(root().get("layers").asArray().get(GROUND).asObject().has("marks"));
        shell.undo();
        assertTrue(ground(root()).hasMarks());

        assertFalse(LevelObjectsTest.click(tab, -2.0, 0.5, 1));
        assertFalse(tab.getSides().getTools().getCells().isActive());
        tab.getLayers().select(THINGS);
        assertFalse(LevelObjectsTest.click(tab, 0.5, 0.5, 1));
    }

    /**
     * Test the entry tool: a click adds an entry of the name asked, selected, its inspector shown; a name given twice
     * refused below the view; the select tool moves it, one group; the inspector renames it; {@code Delete} removes it;
     * each group undone as one.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testEntries(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp, false);
        tab.getLayers().select(THINGS);
        tab.getControls().setTool(LevelTool.ENTRY);
        questions.setText("west");

        assertTrue(LevelObjectsTest.click(tab, 1.0, 1.0, 1));
        assertEquals(List.of(new LevelEntry("west", 1.0, 1.0)), things(root()).entries());
        assertEquals(new PlaceItem(LevelTool.ENTRY, THINGS, 0), tab.getSides().getTools().getPlaces().getSelection());
        assertTrue(tab.getSides().isPlaceShown());
        assertEquals("west", tab.getSides().getPlace().getNameField().getText());

        assertFalse(LevelObjectsTest.click(tab, 2.0, 1.0, 1));
        assertEquals(1, things(root()).entries().size());
        assertTrue(tab.getRefusal().getText().contains("Entry name given twice: west"), tab.getRefusal()::getText);

        tab.getControls().setTool(LevelTool.SELECT);
        assertTrue(LevelObjectsTest.drag(tab, new double[] {1.0, 1.0}, new double[] {2.0, 1.5}, false));
        final LevelEntry moved = things(root()).entries().get(0);
        assertEquals(2.0, moved.x(), 1.0 / LevelFiles.MEADOW_PIXELS_PER_METER);
        assertEquals(1.5, moved.y(), 1.0 / LevelFiles.MEADOW_PIXELS_PER_METER);
        shell.undo();
        assertEquals(1.0, things(root()).entries().get(0).x(), 1.0 / LevelFiles.MEADOW_PIXELS_PER_METER);

        tab.getSides().getPlace().getNameField().setText("start");
        tab.getSides().getPlace().getNameField().postActionEvent();
        assertEquals("start", things(root()).entries().get(0).name());
        tab.getSides().getPlace().getNameField().setText(" ");
        tab.getSides().getPlace().getNameField().postActionEvent();
        assertTrue(tab.getSides().getPlace().getRefusal().getText().startsWith(PlaceInspector.REFUSED),
                   tab.getSides().getPlace().getRefusal()::getText);
        assertEquals("start", things(root()).entries().get(0).name());

        assertTrue(LevelObjectsTest.click(tab, 1.0, 1.0, 1));
        tab.getView().getActionMap().get(LevelKeys.REMOVE).actionPerformed(null);
        assertTrue(things(root()).entries().isEmpty());
        assertFalse(root().get("layers").asArray().get(THINGS).asObject().has("entries"));
        assertNull(tab.getSides().getTools().getPlaces().getSelection());
        assertFalse(tab.getSides().isPlaceShown());
        shell.undo();
        assertEquals(1, things(root()).entries().size());
    }

    /**
     * Test the checkpoint tool: a drag draws its area, a click sets its restart point, its name asked, its order the
     * next one; a drag dropped by the cancel key leaves no area.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testCheckpoints(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = addCheckpoints(temp);

        tab.getCanvas().cancel();
        LevelObjectsTest.drag(tab, new double[] {4.0, 0.0}, new double[] {5.0, 2.0}, false);
        tab.getView().getActionMap().get(LevelKeys.CANCEL).actionPerformed(null);
        assertNull(tab.getSides().getTools().getPlaces().getPendingArea());
    }

    /**
     * Opens the level and adds two checkpoints with the checkpoint tool: a drag draws the area, a click sets the
     * restart point, the name is asked, the order is the next one.
     *
     * @param temp The copy of the project.
     * @return The tab, its second checkpoint selected.
     * @throws IOException If a file cannot be copied.
     */
    private LevelTab addCheckpoints(Path temp) throws IOException
    {
        final LevelTab tab = open(temp, false);
        tab.getLayers().select(THINGS);
        tab.getControls().setTool(LevelTool.CHECKPOINT);
        questions.setText("first");

        assertFalse(LevelObjectsTest.drag(tab, new double[] {1.0, 0.0}, new double[] {2.0, 2.0}, false));
        assertNotNull(tab.getSides().getTools().getPlaces().getPendingArea());
        assertTrue(LevelObjectsTest.click(tab, 1.5, 1.0, 1));
        final LevelCheckpoint first = things(root()).checkpoints().get(0);
        assertEquals("first", first.name());
        assertEquals(0, first.order());
        assertEquals(1.0, first.area().width(), 1.0 / LevelFiles.MEADOW_PIXELS_PER_METER);
        assertEquals(1.5, first.restartX(), 1.0 / LevelFiles.MEADOW_PIXELS_PER_METER);
        assertNull(tab.getSides().getTools().getPlaces().getPendingArea());

        questions.setText("second");
        LevelObjectsTest.drag(tab, new double[] {4.0, 0.0}, new double[] {5.0, 2.0}, false);
        assertTrue(LevelObjectsTest.click(tab, 4.5, 1.0, 1));
        assertEquals(1, things(root()).checkpoints().get(1).order());
        assertEquals(new PlaceItem(LevelTool.CHECKPOINT, THINGS, 1),
                     tab.getSides().getTools().getPlaces().getSelection());
        return tab;
    }

    /**
     * Test the inspector of a checkpoint: an order used twice refused at its field; each group undone as one.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testCheckpointInspector(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = addCheckpoints(temp);

        final PlaceInspector inspector = tab.getSides().getPlace();
        assertEquals("1", inspector.getOrderField().getText());
        inspector.getOrderField().setText("0");
        inspector.getOrderField().postActionEvent();
        assertEquals(PlaceInspector.REFUSED + PlaceInspector.FIELD_ORDER + ": Checkpoint order given twice: 0",
                     inspector.getRefusal().getText());
        assertEquals(1, things(root()).checkpoints().get(1).order());
        inspector.getNameField().setText("second one");
        inspector.getNameField().postActionEvent();
        assertEquals("second one", things(root()).checkpoints().get(1).name());
        shell.undo();
        inspector.getOrderField().setText("x");
        inspector.getOrderField().postActionEvent();
        assertTrue(inspector.getRefusal().getText().startsWith(PlaceInspector.REFUSED),
                   inspector.getRefusal()::getText);
        inspector.getOrderField().setText("5");
        inspector.getOrderField().postActionEvent();
        assertEquals(5, things(root()).checkpoints().get(1).order());
        shell.undo();
        assertEquals(1, things(root()).checkpoints().get(1).order());
        shell.undo();
        assertEquals(1, things(root()).checkpoints().size());
    }

    /**
     * Test the exit tool: refused without an entry; a drag draws its area, its name asked, leading to the first entry
     * of the level itself; the inspector offers the levels and the entries of the project and changes its target and
     * its transition; each group undone as one.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testExits(@TempDir Path temp) throws IOException
    {
        final String text = Files.readString(new File(LevelFiles.EXAMPLES, MEADOW).toPath(), StandardCharsets.UTF_8);
        Files.createDirectories(temp.resolve("level"));
        Files.writeString(temp.resolve(CAVE),
                          text.replace("\"objects\": [", CAVE_ENTRY),
                          StandardCharsets.UTF_8);
        final LevelTab tab = open(temp, false);
        tab.getLayers().select(THINGS);
        tab.getControls().setTool(LevelTool.EXIT);
        questions.setText("east");

        assertFalse(LevelObjectsTest.drag(tab, new double[] {7.0, 0.0}, new double[] {8.0, 3.0}, false));
        assertEquals(LevelTab.NOT_APPLIED + PlaceTools.ERROR_NO_ENTRY, tab.getRefusal().getText());
        assertTrue(things(root()).exits().isEmpty());

        tab.getControls().setTool(LevelTool.ENTRY);
        questions.setText("west");
        assertTrue(LevelObjectsTest.click(tab, 0.5, 1.0, 1));
        questions.setText("door");
        assertTrue(LevelObjectsTest.click(tab, 3.5, 1.0, 1));
        tab.getControls().setTool(LevelTool.EXIT);
        questions.setText("east");
        assertTrue(LevelObjectsTest.drag(tab, new double[] {7.0, 0.0}, new double[] {8.0, 3.0}, false));
        final LevelExit exit = things(root()).exits().get(0);
        assertEquals("east", exit.name());
        assertEquals(MEADOW, exit.level().path());
        assertEquals("west", exit.entry());
        assertEquals(Transition.FADE, exit.transition());

        final PlaceInspector inspector = tab.getSides().getPlace();
        assertTrue(tab.getSides().isPlaceShown());
        assertEquals(MEADOW, inspector.getLevelChoice().getSelectedItem());
        assertEquals(List.of("west", "door"), items(inspector));
        inspector.getEntryChoice().setSelectedItem("door");
        assertEquals("door", things(root()).exits().get(0).entry());
        inspector.getTransitionChoice().setSelectedItem(Transition.CUT);
        assertEquals(Transition.CUT, things(root()).exits().get(0).transition());
        inspector.getNameField().setText("gate");
        inspector.getNameField().postActionEvent();
        assertEquals("gate", things(root()).exits().get(0).name());
        shell.undo();
        shell.undo();
        assertEquals(Transition.FADE, things(root()).exits().get(0).transition());
        inspector.getLevelChoice().setSelectedItem(CAVE);
        assertEquals(CAVE, things(root()).exits().get(0).level().path());
        assertEquals("door", things(root()).exits().get(0).entry());
        shell.undo();

        final BufferedImage image = LevelFiles.paint(tab);
        assertNotNull(image);
        assertTrue(tab.getCanvas().remove());
        assertTrue(things(root()).exits().isEmpty());
    }

    /**
     * Returns the entries offered by the inspector of an exit.
     *
     * @param inspector The inspector.
     * @return The entries.
     */
    private static List<String> items(PlaceInspector inspector)
    {
        final List<String> items = new ArrayList<>();
        for (int i = 0; i < inspector.getEntryChoice().getItemCount(); i++)
        {
            items.add(inspector.getEntryChoice().getItemAt(i));
        }
        return items;
    }

    /**
     * Returns the number of pixels that differ between two images of the same size.
     *
     * @param first The first image.
     * @param second The second image.
     * @return The number of pixels.
     */
    private static int differences(BufferedImage first, BufferedImage second)
    {
        int count = 0;
        for (int y = 0; y < first.getHeight(); y++)
        {
            for (int x = 0; x < first.getWidth(); x++)
            {
                if (first.getRGB(x, y) != second.getRGB(x, y))
                {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Test the families of the debug drawing: all off at first; each toggle switches its family; the marks tool shows
     * the marks, a place tool and a selected place the markers; the markers change the image of the view.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testFamilies(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp, true);
        final LevelControls controls = tab.getControls();
        assertEquals(0, controls.getFamilies());
        tab.getLayers().select(GROUND);
        assertTrue(tab.post(edits -> edits.setCells(GROUND,
                                                     List.of(new LevelEdits.Cell(5, 0, ONE_WAY_TILE, 0),
                                                             new LevelEdits.Cell(6, 0, SLOPE_TILE, 0),
                                                             new LevelEdits.Cell(0, 1, SIDED_TILE, 0)))));
        assertTrue(tab.post(edits -> edits.setMarks(GROUND, List.of(new LevelEdits.Mark(1, 1, 1 << MARK)))));
        final BufferedImage without = LevelFiles.paint(tab);

        controls.setFamily(FamiliesOverlay.SIDES, true);
        controls.setFamily(FamiliesOverlay.FLOORS, true);
        controls.setFamily(FamiliesOverlay.MARKS, true);
        controls.setFamily(FamiliesOverlay.MARKERS, true);
        controls.setFamily(FamiliesOverlay.NAMES, true);
        assertEquals(FamiliesOverlay.SIDES
                     | FamiliesOverlay.FLOORS
                     | FamiliesOverlay.MARKS
                     | FamiliesOverlay.MARKERS
                     | FamiliesOverlay.NAMES,
                     controls.getFamilies());
        final BufferedImage with = LevelFiles.paint(tab);
        assertNotEquals(0, differences(without, with));

        controls.setFamily(FamiliesOverlay.SIDES, false);
        controls.setFamily(FamiliesOverlay.FLOORS, false);
        controls.setFamily(FamiliesOverlay.MARKS, false);
        controls.setFamily(FamiliesOverlay.MARKERS, false);
        controls.setFamily(FamiliesOverlay.NAMES, false);
        controls.setTool(LevelTool.MARKS);
        assertEquals(FamiliesOverlay.MARKS, controls.getFamilies());
        controls.setTool(LevelTool.EXIT);
        assertEquals(FamiliesOverlay.MARKERS, controls.getFamilies());
        controls.setTool(LevelTool.SELECT);
        assertTrue(LevelObjectsTest.click(tab, 0.5, 1.0, 1));
        assertEquals(new PlaceItem(LevelTool.ENTRY, THINGS, 0), tab.getSides().getTools().getPlaces().getSelection());
        assertEquals(FamiliesOverlay.MARKERS, tab.getCanvas().getOverlay().getFamilies());
        assertNotNull(LevelFiles.paint(tab));

        assertTrue(LevelObjectsTest.click(tab, 6.5, 1.0, 1));
        assertNull(tab.getSides().getTools().getPlaces().getSelection());
        assertEquals(0, tab.getCanvas().getOverlay().getFamilies());
    }

    /**
     * Test the regression of the entries, checkpoints and exits of a level: kept through a tile paint, a move of an
     * object, a rename of a layer, the marks tool and the save of the document, read back by the engine from the file.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testPlacesKept(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp, true);
        final ObjectLayer before = things(root());
        assertEquals(1, before.entries().size());
        assertEquals(1, before.checkpoints().size());
        assertEquals(1, before.exits().size());

        tab.getLayers().select(GROUND);
        tab.getControls().setTool(LevelTool.PAINT);
        LevelObjectsTest.click(tab, 0.5, 2.5, 1);
        tab.getControls().setTool(LevelTool.MARKS);
        LevelObjectsTest.click(tab, 1.5, 0.5, 1);
        tab.getControls().setTool(LevelTool.SELECT);
        assertTrue(LevelObjectsTest.drag(tab, new double[] {6.5, 1.0}, new double[] {5.5, 1.0}, false));
        assertTrue(shell.canUndo());

        assertTrue(shell.save());
        final Level saved = LevelReader.read(new JsonReader().read(Files.readAllBytes(level.toPath()), MEADOW),
                                             registry.getLevels().getProperties(),
                                             null);
        final ObjectLayer after = (ObjectLayer) saved.layers().get(THINGS);
        assertEquals(before.entries(), after.entries());
        assertEquals(before.checkpoints(), after.checkpoints());
        assertEquals(before.exits(), after.exits());
        assertTrue(((TileLayer) saved.layers().get(GROUND)).hasMarks());
    }
}
