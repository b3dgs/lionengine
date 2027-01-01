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

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import javax.swing.JComponent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.LevelBrush;
import com.b3dgs.lionengine.editor.view.level.BlockTools;
import com.b3dgs.lionengine.editor.view.level.BrushTools;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.editor.view.level.TileArea;
import com.b3dgs.lionengine.level.TileLayer;
import com.b3dgs.lionengine.tilemap.TileClasses;
import com.b3dgs.lionengine.tilemap.TileMap;

/**
 * Test the brush and the blocks of the level tab without display (REQ-EDIT-015, ADR-0437): a stroke of the brush one
 * group undone and redone as one, its tiles chosen from the pairs learnt, the same seed giving the same tiles; a block
 * cut from a rectangle into a new blocks file, then into a blocks file of the project as one group of its document; a
 * block put as one group with its marks; the refusals shown in the palette.
 */
final class LevelBrushBlocksTest
{
    /** The index of the tile layer of the meadow. */
    private static final int GROUND = 0;
    /** The index of the object layer of the meadow. */
    private static final int THINGS = LevelObjectsTest.THINGS;
    /** The key of the blocks file created by the tests. */
    private static final String CREATED = "tilemap/tileset/meadow-blocks.json";
    /** The key of the blocks file of the project. */
    private static final String PROJECT = "tilemap/blocks.json";
    /** The blocks file of the project, with a block with marks. */
    private static final String PROJECT_TEXT = """
                                               {"format": "lionengine.blocks", "version": 1,
                                                "tileset": "tilemap/tileset/meadow.json",
                                                "blocks": [{"name": "step", "rows": ["0 1"], "marks": ["1 ."]}]}
                                               """;
    /** The names of the first block cut. */
    private static final String FLOOR = "floor; ground; ground; ; ";
    /** The tile of the bottom-left cell of the meadow. */
    private static final int FIRST_TILE = 0;
    /** A column of the meadow whose bottom cell is empty. */
    private static final int EMPTY_COLUMN = 5;
    /** The width of the content of a window 1280 units wide. */
    private static final int WINDOW_WIDTH = 1280;
    /** The width of the content of a window too narrow for one row of controls. */
    private static final int NARROW_WIDTH = 800;
    /** The height of the content of a window 800 units high. */
    private static final int WINDOW_HEIGHT = 800;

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
    /** The registry. */
    private final EditorRegistry registry = LevelFiles.registry();
    /** The state of the editor, which keeps the seed of the brush. */
    private final EditorState state = new EditorState();
    /** The shell. */
    private final EditorShell shell = new EditorShell(registry, state, dialogs);
    /** The level file. */
    private File level;

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Opens the meadow level of a copy of the examples in the shell, with a blocks file in the project.
     *
     * @param temp The folder of the copy.
     * @return The tab.
     * @throws IOException If a file cannot be copied.
     */
    private LevelTab open(Path temp) throws IOException
    {
        level = LevelFiles.copyMeadow(temp);
        Files.writeString(temp.resolve(PROJECT), PROJECT_TEXT, StandardCharsets.UTF_8);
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
     * Test the brush: its palette lists the classes of the tileset of the tile layer; a stroke over two empty cells
     * paints the solid class, one group undone and redone as one; the same seed paints the same tiles; a stroke that
     * changes nothing applies no group; a press on an object layer or outside the level does nothing.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testBrush(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getLayers().select(GROUND);
        tab.getControls().setTool(LevelTool.BRUSH);
        tab.getControls().setSeed(2);
        assertEquals(2L, tab.getControls().getSeed());
        assertEquals(2, state.getBrushSeed(), "the seed kept in the state of the editor");
        final BrushTools brush = tab.getSides().getTools().getBrush();
        final BrushPalette palette = tab.getSides().getChoices().getBrush();
        final TileClasses classes = palette.getClasses();
        assertNotNull(classes);
        assertEquals(BrushPalette.ANY, palette.getLabels().get(0));
        assertEquals(classes.getCount() + 1, palette.getLabels().size());
        assertEquals(0, brush.getSkipped());
        final int solid = classes.classOf(TileClasses.valueOf(FIRST_TILE, 0));
        palette.setSelected(solid);
        assertEquals(solid, palette.getSelected());

        assertTrue(LevelObjectsTest.drag(tab, new double[] {5.5, 0.5}, new double[] {6.5, 0.5}, false));
        final int painted = ground(root()).getTile(EMPTY_COLUMN, 0);
        assertNotEquals(TileClasses.EMPTY, classes.classOf(TileClasses.valueOf(painted, 0)));
        assertFalse(brush.isActive());
        shell.undo();
        assertEquals(TileMap.EMPTY, ground(root()).getTile(EMPTY_COLUMN, 0));
        shell.redo();
        assertEquals(painted, ground(root()).getTile(EMPTY_COLUMN, 0));
        shell.undo();
        assertTrue(LevelObjectsTest.drag(tab, new double[] {5.5, 0.5}, new double[] {6.5, 0.5}, false));
        assertEquals(painted, ground(root()).getTile(EMPTY_COLUMN, 0), "same seed, same tiles");

        assertFalse(LevelObjectsTest.drag(tab, new double[] {5.5, 0.5}, new double[] {6.5, 0.5}, true),
                    "nothing to change");
        palette.setSelected(LevelBrush.ANY);
        assertEquals(LevelBrush.ANY, palette.getSelected());
        assertFalse(LevelObjectsTest.click(tab, -2.0, 0.5, 1));
        tab.getLayers().select(THINGS);
        assertFalse(LevelObjectsTest.click(tab, 0.5, 0.5, 1));
        assertTrue(brush.getReported().isEmpty() || palette.getReport().getText().startsWith(BrushTools.REPORTED));
    }

    /**
     * Test the width of the palettes (issue #1390): in a window 1280 units wide, the brush palette with a long report
     * of its cells takes the width of the tile palette, the view keeping its width; the report is clipped, its whole
     * text given as the tooltip.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testPaletteWidth(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getLayers().select(GROUND);
        final JComponent palettes = tab.getSides().getPalettes();
        layout(tab.getComponent());
        final int width = palettes.getWidth();
        assertTrue(width > 0, () -> String.valueOf(width));

        tab.getControls().setTool(LevelTool.BRUSH);
        final BrushPalette palette = tab.getSides().getChoices().getBrush();
        final String report = BrushTools.REPORTED + "(1, 2) ".repeat(400);
        palette.setReport(report);
        layout(tab.getComponent());
        assertEquals(width, palettes.getWidth(), "the brush palette as wide as the tiles");
        assertEquals(report, palette.getReport().getToolTipText());
        palette.setReport("");
        assertNull(palette.getReport().getToolTipText());
    }

    /**
     * Test the width of the controls (the reproducer of issue #1390): in a window 1280 units wide, every control
     * of the bar of the level tab, the toggle of the game, the seed of the brush and the button resizing the level
     * included, is laid out with a size inside the bar; in a window too narrow for one row, whatever the font of the
     * system, the bar wraps its controls onto a second one.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testControlsWidth(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        final JComponent bar = tab.getControls().getComponent();
        layout(tab.getComponent());
        assertInside(bar);

        tab.getComponent().setSize(NARROW_WIDTH, WINDOW_HEIGHT);
        layoutTree(tab.getComponent());
        assertInside(bar);
        final Component[] controls = bar.getComponents();
        assertTrue(controls[controls.length - 1].getY() > controls[0].getY(), "the bar wraps onto a second row");
        assertEquals(bar.getPreferredSize().height, bar.getHeight());
        final List<String> names = Arrays.stream(controls).map(Component::getName).toList();
        assertTrue(names.containsAll(List.of(LevelControls.NAME_GAME,
                                             LevelControls.NAME_SEED,
                                             LevelControls.NAME_RESIZE)),
                   names::toString);
    }

    /**
     * Checks that every control of a bar has a size and is inside it.
     *
     * @param bar The bar, laid out.
     */
    private static void assertInside(JComponent bar)
    {
        final Rectangle inside = new Rectangle(bar.getSize());
        for (final Component control : bar.getComponents())
        {
            final Rectangle bounds = control.getBounds();
            assertFalse(bounds.isEmpty(), control::toString);
            assertTrue(inside.contains(bounds), () -> bounds + " outside " + inside + ": " + control);
        }
    }

    /**
     * Lays a component out at the size of a window 1280 units wide, its children recursively.
     *
     * @param component The component.
     */
    private static void layout(JComponent component)
    {
        component.setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        layoutTree(component);
    }

    /**
     * Lays out a container and its children.
     *
     * @param container The container.
     */
    private static void layoutTree(Container container)
    {
        container.doLayout();
        for (final Component child : container.getComponents())
        {
            if (child instanceof final Container inner)
            {
                layoutTree(inner);
            }
        }
    }

    /**
     * Test the blocks: the select tool selects a rectangle of the tile layer, cut into a new blocks file listed at
     * once, then into the same file again; a name given twice refused in the palette.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testBlocks(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getLayers().select(GROUND);
        tab.getControls().setTool(LevelTool.SELECT);
        final BlockTools blocks = tab.getSides().getTools().getBlocks();
        final BlockPalette palette = tab.getSides().getChoices().getBlocks();
        assertEquals(List.of(PROJECT + BlockPalette.SEPARATOR + "step"), List.of(palette.getLabels().toArray()),
                     String.valueOf(shell.getWorkspace().getFile(temp.resolve(PROJECT).toFile())));
        assertFalse(palette.getCut().isEnabled());

        assertFalse(LevelObjectsTest.drag(tab, new double[] {0.5, 0.5}, new double[] {1.5, 0.5}, false),
                    "a selection applies no group");
        assertEquals(new TileArea(0, 0, 2, 1), blocks.getSelection());
        assertTrue(palette.getCut().isEnabled());
        questions.setAnswers(BlockTools.NEW_FILE);
        questions.setTexts(CREATED, FLOOR);
        assertTrue(blocks.cut(), palette.getRefusal()::getText);
        final File created = temp.resolve(CREATED).toFile();
        assertTrue(created.isFile());
        assertTrue(palette.getLabels().contains(CREATED + BlockPalette.SEPARATOR + "floor"));

        questions.setAnswers(CREATED);
        questions.setTexts("wall; ; ; ; ");
        assertTrue(blocks.cut(), palette.getRefusal()::getText);
        assertTrue(palette.getLabels().contains(CREATED + BlockPalette.SEPARATOR + "wall"));
        questions.setAnswers(CREATED);
        questions.setTexts(FLOOR);
        assertFalse(blocks.cut());
        assertTrue(palette.getRefusal().getText().startsWith(LevelTab.NOT_APPLIED), palette.getRefusal()::getText);
    }

    /**
     * Opens the level, selects the first two cells of its tile layer with the select tool.
     *
     * @param temp The copy of the project.
     * @return The tab.
     * @throws IOException If a file cannot be copied.
     */
    private LevelTab openSelected(Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getLayers().select(GROUND);
        tab.getControls().setTool(LevelTool.SELECT);
        assertFalse(LevelObjectsTest.drag(tab, new double[] {0.5, 0.5}, new double[] {1.5, 0.5}, false),
                    "a selection applies no group");
        return tab;
    }

    /**
     * Test the blocks: a cut without rectangle refused; a cut into a blocks file of the project is one group of its
     * document; the block tool puts a block as one group, its marks with its cells, undone and redone as one.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testBlocksOfProject(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = openSelected(temp);
        final BlockTools blocks = tab.getSides().getTools().getBlocks();
        final BlockPalette palette = tab.getSides().getChoices().getBlocks();

        final File project = temp.resolve(PROJECT).toFile();
        questions.setAnswers(PROJECT);
        questions.setTexts("pair; ; ; ; ");
        assertTrue(blocks.cut(), palette.getRefusal()::getText);
        assertTrue(palette.getLabels().contains(PROJECT + BlockPalette.SEPARATOR + "pair"));
        assertTrue(shell.getWorkspace().isChanged(project));
        assertNotNull(shell.getWorkspace().undo(project));
        assertFalse(shell.getWorkspace().isChanged(project));

        questions.setAnswers((String) null);
        assertFalse(blocks.cut());
        tab.getCanvas().cancel();
        assertNull(blocks.getSelection());
        assertFalse(blocks.cut());
        assertEquals(BlockTools.ERROR_SELECTION, palette.getRefusal().getText());

        tab.getControls().setTool(LevelTool.BLOCK);
        assertTrue(palette.select(PROJECT + BlockPalette.SEPARATOR + "step"));
        assertTrue(LevelObjectsTest.click(tab, 5.5, 0.5, 1));
        assertEquals(FIRST_TILE, ground(root()).getTile(EMPTY_COLUMN, 0));
        assertEquals(1, ground(root()).getMarks(EMPTY_COLUMN, 0));
        shell.undo();
        assertEquals(TileMap.EMPTY, ground(root()).getTile(EMPTY_COLUMN, 0));
        assertFalse(ground(root()).hasMarks());
        shell.redo();
        assertEquals(FIRST_TILE, ground(root()).getTile(EMPTY_COLUMN, 0));
        assertFalse(LevelObjectsTest.click(tab, 7.5, 0.5, 1), "a block outside the level is refused");
        assertFalse(LevelObjectsTest.click(tab, -2.0, 0.5, 1));
    }
}
