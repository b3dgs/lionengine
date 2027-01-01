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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayer;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.LevelPreview;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.editor.view.level.TileArea;
import com.b3dgs.lionengine.editor.view.level.TileCell;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;

/**
 * Test the tab of a level file without display (level-format.md, "Level tab", ADR-0389): the
 * list of the layers above the inspector, the view under its overlay with its scroll bars, the palette of the tiles of
 * the selected tile layer; a drag painting a row is one group undone as one; erase, fill and pick; the view closed with
 * its tab.
 */
final class LevelTabTest
{
    /** Duration of one display frame at 60 Hz, in nanoseconds. */
    static final long FRAME_NANOS = 16_666_667L;
    /** A view twice the logical frame, with a margin: a scale of 2 and an offset. */
    static final int WIDTH = EditorRegistry.DEFAULT_LOGICAL_WIDTH * 2 + 3;
    /** A view twice the logical frame, with a margin: a scale of 2 and an offset. */
    static final int HEIGHT = EditorRegistry.DEFAULT_LOGICAL_HEIGHT * 2 + 5;
    /** The index of the tile layer of the meadow. */
    private static final int GROUND = 0;
    /** The tiles of the tileset of the meadow. */
    private static final int TILES = 32;
    /** The tile painted. */
    private static final int TILE = 4;
    /** The tile filled. */
    private static final int FILLED = 6;
    /** The last column painted. */
    private static final int LAST = 4;
    /** The tile of the cell picked. */
    private static final int PICKED = 7;

    /**
     * Returns the text of a row of a tile layer of a level document.
     *
     * @param root The root of the document.
     * @param layer The index of the layer.
     * @param row The row, from the bottom.
     * @return The text of the row.
     */
    static String row(JsonObject root, int layer, int row)
    {
        return root.get("layers").asArray().get(layer).asObject().get("rows").asArray().get(row).asString();
    }

    /**
     * Returns the names of the layers of a level document.
     *
     * @param root The root of the document.
     * @return The names, from the bottom.
     */
    static List<String> names(JsonObject root)
    {
        final JsonArray layers = root.get("layers").asArray();
        final List<String> names = new ArrayList<>();
        for (int i = 0; i < layers.size(); i++)
        {
            names.add(layers.get(i).asObject().get("name").asString());
        }
        return names;
    }

    /**
     * Returns the center of a cell of the level in the view.
     *
     * @param tab The tab.
     * @param tx The column.
     * @param ty The row.
     * @return The point, in AWT units of the view.
     */
    static Point center(LevelTab tab, int tx, int ty)
    {
        final Rectangle cell = tab.getCanvas().getOverlay().getCellBounds(tab.getView(), tx, ty);
        return new Point(cell.x + cell.width / 2, cell.y + cell.height / 2);
    }

    /**
     * Drags the left button over cells of the level.
     *
     * @param tab The tab.
     * @param cells The cells, from the press to the release, each a column then a row.
     * @return {@code true} if a group was applied.
     */
    static boolean drag(LevelTab tab, int[]... cells)
    {
        final Point first = center(tab, cells[0][0], cells[0][1]);
        tab.getCanvas().press(first.x, first.y);
        for (int i = 1; i < cells.length - 1; i++)
        {
            final Point point = center(tab, cells[i][0], cells[i][1]);
            tab.getCanvas().drag(point.x, point.y);
        }
        final Point last = center(tab, cells[cells.length - 1][0], cells[cells.length - 1][1]);
        return tab.getCanvas().release(last.x, last.y);
    }

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The dialogs of the inspectors and of the controls. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The shell. */
    private final EditorShell shell = new EditorShell(LevelFiles.registry(), new EditorState(), dialogs);
    /** Time of the clock of the views, in nanoseconds. */
    private long nanos;

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Opens the meadow level of a copy of the examples in the shell, its view sized to twice the logical frame and
     * drawn once.
     *
     * @param temp The folder of the copy.
     * @return The tab.
     * @throws IOException If a file cannot be copied.
     */
    private LevelTab open(Path temp) throws IOException
    {
        final File level = LevelFiles.copyMeadow(temp);
        shell.setClock(() -> nanos);
        shell.setInspectorDialogs(component -> questions);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(level);
        final LevelTab tab = LevelTab.of(shell.getTabs().getContent(level));
        assertNotNull(tab, () -> dialogs.getCalls() + " " + shell.getWorkspace().getFile(level));
        tab.getView().setSize(WIDTH, HEIGHT);
        run(tab, 2);
        return tab;
    }

    /**
     * Returns the root of the document of the meadow.
     *
     * @param temp The folder of the copy.
     * @return The root.
     */
    private JsonObject root(Path temp)
    {
        return shell.getWorkspace().getDocument(Projects.getFile(temp, LevelFiles.MEADOW)).getRoot();
    }

    /**
     * Runs frames of 60 Hz on a view.
     *
     * @param tab The tab.
     * @param frames The number of frames.
     */
    private void run(LevelTab tab, int frames)
    {
        for (int i = 0; i < frames; i++)
        {
            tab.getView().iterate();
            nanos += FRAME_NANOS;
        }
    }

    /**
     * Test the content of the tab: the layers from the top one above the inspector, the view under its overlay with
     * its scroll bars, the controls without background, the palette of the tiles of the top tile layer; the table of
     * the tabs gives a level tab for the level format.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testContent(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        final JComponent content = tab.getComponent();

        assertSame(tab, TabContents.getTab(content));
        assertNull(ObjectTab.of(content));
        assertEquals(LevelTab.NAME_LEVEL, content.getName());
        assertInstanceOf(SideSplit.class, content);
        assertNotNull(TabContents.getInspector(content));
        assertInstanceOf(JLayer.class, KindsFile.find(content, PreviewPane.NAME_VIEW).getParent());
        assertNotNull(KindsFile.find(content, LevelNavigation.NAME_HORIZONTAL));
        assertNotNull(KindsFile.find(content, ToolStrip.NAME_TOOL));
        assertNull(KindsFile.find(content, ViewControls.NAME_BACKGROUND));
        assertFalse(tab.getRefusal().isVisible());
        assertEquals(List.of("things (objects)", "ground (tiles)"), LevelFiles.rows(tab.getLayers().getList()));
        assertEquals(1, tab.getLayers().getLayer());
        assertEquals(0, tab.getPalette().getCells().getTileCount());
        assertEquals(TilePalette.NO_TILES, ((JLabel) KindsFile.find(content, TilePalette.NAME_SELECTED)).getText());

        tab.getLayers().select(GROUND);
        assertEquals(TILES, tab.getPalette().getCells().getTileCount());
        assertEquals(0, tab.getPalette().getTile());
        assertEquals(1, shell.getViews().size());
        assertTrue(shell.getViews().isRunning());
    }

    /**
     * Test a drag painting a row with the selected tile and orientation: one group, its cells shown by the view, undone
     * and redone as one; the cells of the drag drawn by the overlay until the release.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testPaintRow(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getLayers().select(GROUND);
        tab.getPalette().select(TILE, TileOrientation.FLIP_HORIZONTAL);
        final String before = row(root(temp), GROUND, 1);

        final Point first = center(tab, 0, 1);
        assertTrue(tab.getCanvas().press(first.x, first.y));
        final Point last = center(tab, LAST, 1);
        tab.getCanvas().drag(last.x, last.y);
        assertEquals(LAST + 1, tab.getCanvas().getPainter().getStroke().size());
        assertTrue(tab.getCanvas().release(last.x, last.y));

        assertEquals("4h 4h 4h 4h 4h . 5h .", row(root(temp), GROUND, 1));
        assertEquals(TILE, tab.getPreview().getMap(GROUND).get(LAST, 1));
        assertTrue(tab.getCanvas().getPainter().getStroke().isEmpty());
        shell.undo();
        assertEquals(before, row(root(temp), GROUND, 1));
        assertEquals(TileMap.EMPTY, tab.getPreview().getMap(GROUND).get(LAST, 1));
        assertFalse(shell.canUndo());
        shell.redo();
        assertEquals("4h 4h 4h 4h 4h . 5h .", row(root(temp), GROUND, 1));
    }

    /**
     * Test the erase, the fill of a rectangle and the pick, each gesture one group; a press outside the level or on an
     * object layer does nothing.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testTools(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getLayers().select(GROUND);

        tab.getControls().setTool(LevelTool.ERASE);
        assertTrue(drag(tab, new int[] {0, 0}, new int[] {1, 0}));
        assertEquals(". . 1 1 2 . . 3", row(root(temp), GROUND, 0));

        tab.getControls().setTool(LevelTool.FILL);
        tab.getPalette().select(FILLED, TileOrientation.NONE);
        assertTrue(drag(tab, new int[] {LAST + 1, 2}, new int[] {LAST + 2, 1}, new int[] {LAST + 3, 1}));
        assertEquals(". . . . . 6 6 6", row(root(temp), GROUND, 1));
        assertEquals(". . 7dv . . 6 6 6", row(root(temp), GROUND, 2));
        shell.undo();
        assertEquals(". . . . . . 5h .", row(root(temp), GROUND, 1));

        tab.getControls().setTool(LevelTool.PICK);
        final Point picked = center(tab, 2, 2);
        assertTrue(tab.getCanvas().press(picked.x, picked.y));
        assertFalse(tab.getCanvas().release(picked.x, picked.y));
        assertEquals(PICKED, tab.getPalette().getTile());
        assertEquals(TileOrientation.ROTATE_90, tab.getPalette().getOrientation());
        final Point empty = center(tab, 0, 2);
        assertFalse(tab.getCanvas().press(empty.x, empty.y));

        tab.getControls().setTool(LevelTool.PAINT);
        assertFalse(tab.getCanvas().press(-1, -1));
        tab.getLayers().select(1);
        assertFalse(tab.getCanvas().press(empty.x, empty.y));
        assertFalse(tab.getCanvas().release(empty.x, empty.y));
    }

    /**
     * Test the overlay: the cell under the pointer, the grid and the rectangle of a fill drawn over the view, the cells
     * of the overlay those of the view.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testOverlay(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        final LevelPreview preview = tab.getPreview();
        final Point point = center(tab, 3, 1);
        final double frameX = tab.getView().toFrameX(point.x);
        final double frameY = tab.getView().toFrameY(point.y);
        assertEquals(3, preview.getColumn(frameX, frameY));
        assertEquals(1, preview.getRow(frameX, frameY));

        tab.getCanvas().hover(point.x, point.y);
        assertEquals(new TileCell(3, 1), tab.getCanvas().getOverlay().getHover());
        tab.getCanvas().hover(-1, -1);
        assertNull(tab.getCanvas().getOverlay().getHover());

        tab.getLayers().select(GROUND);
        tab.getControls().setTool(LevelTool.FILL);
        final Point first = center(tab, 1, 1);
        tab.getCanvas().press(first.x, first.y);
        tab.getCanvas().drag(point.x, point.y + 1000);
        assertEquals(new TileArea(1, 0, 3, 2), tab.getCanvas().getPainter().getFill());
        tab.getCanvas().hover(point.x, point.y);

        final BufferedImage image = LevelFiles.paint(tab);
        final Rectangle hovered = tab.getCanvas().getOverlay().getCellBounds(tab.getView(), 3, 1);
        assertEquals(LevelOverlay.MARK.getRGB(), image.getRGB(hovered.x, hovered.y + 1));
        tab.getCanvas().getPainter().cancel();
    }

    /**
     * Test the pointer over the view: a drag of the left button paints as one group, a drag of the middle button moves
     * the level, a move outlines the cell under the pointer, an exit drops it.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testPointer(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getLayers().select(GROUND);
        final ViewPanel view = tab.getView();
        final Point first = center(tab, 0, 1);
        final Point last = center(tab, 1, 1);

        view.dispatchEvent(mouse(view, MouseEvent.MOUSE_MOVED, first, MouseEvent.NOBUTTON));
        assertEquals(new TileCell(0, 1), tab.getCanvas().getOverlay().getHover());
        view.dispatchEvent(mouse(view, MouseEvent.MOUSE_PRESSED, first, MouseEvent.BUTTON1));
        view.dispatchEvent(mouse(view, MouseEvent.MOUSE_DRAGGED, last, MouseEvent.BUTTON1));
        view.dispatchEvent(mouse(view, MouseEvent.MOUSE_RELEASED, last, MouseEvent.BUTTON1));
        assertEquals("0 0 . . . . 5h .", row(root(temp), GROUND, 1));

        final double x = tab.getPreview().getX();
        view.dispatchEvent(mouse(view, MouseEvent.MOUSE_PRESSED, last, MouseEvent.BUTTON2));
        view.dispatchEvent(mouse(view, MouseEvent.MOUSE_DRAGGED, first, MouseEvent.BUTTON2));
        view.dispatchEvent(mouse(view, MouseEvent.MOUSE_RELEASED, first, MouseEvent.BUTTON2));
        assertEquals(x + 1.0, tab.getPreview().getX(), 1.0E-9);
        view.dispatchEvent(mouse(view, MouseEvent.MOUSE_EXITED, first, MouseEvent.NOBUTTON));
        assertNull(tab.getCanvas().getOverlay().getHover());
        assertEquals("0 0 . . . . 5h .", row(root(temp), GROUND, 1));
    }

    /**
     * Test the palette: a click on a tile selects it, the tiles and the selection painted as the sheet overlay paints
     * its cells; a tile or an orientation outside the palette refused.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testPalette(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getLayers().select(GROUND);
        final TileCells cells = tab.getPalette().getCells();
        final Rectangle bounds = cells.getTileBounds(TILE);
        final Point inside = new Point(bounds.x + 1, bounds.y + 1);

        cells.dispatchEvent(mouse(cells, MouseEvent.MOUSE_PRESSED, inside, MouseEvent.BUTTON1));
        assertEquals(TILE, tab.getPalette().getTile());
        assertEquals(TileMap.EMPTY, cells.getTileAt(-1, -1));
        cells.dispatchEvent(mouse(cells, MouseEvent.MOUSE_PRESSED, new Point(-1, -1), MouseEvent.BUTTON1));
        assertEquals(TILE, tab.getPalette().getTile());

        cells.setSize(cells.getPreferredSize());
        final BufferedImage image = new BufferedImage(cells.getWidth(), cells.getHeight(), BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = image.createGraphics();
        cells.paint(g);
        g.dispose();
        assertEquals(SheetOverlay.MARK.getRGB(), image.getRGB(bounds.x, bounds.y + bounds.height / 2));
        final TilePalette palette = tab.getPalette();
        assertThrows(IllegalArgumentException.class, () -> palette.select(TILES, 0));
        assertThrows(IllegalArgumentException.class, () -> palette.select(0, TileOrientation.COUNT));

        tab.getLayers().select(1);
        assertEquals(TileMap.EMPTY, tab.getPalette().getTile());
        assertEquals(TilePalette.NO_TILES, ((JLabel) KindsFile.find(tab.getComponent(), TilePalette.NAME_SELECTED))
                                                                                                    .getText());
    }

    /**
     * Test a level whose tileset image is missing: the tab shows the refusal of the view and no layer, the tools doing
     * nothing; a level the reader refuses has no tab.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testRefusedView(@TempDir Path temp) throws IOException
    {
        final File level = LevelFiles.copyMeadow(temp);
        Files.delete(temp.resolve(LevelFiles.MEADOW_IMAGE));
        final Workspace workspace = new Workspace(LevelFiles.registry(), List.of(temp.toFile()));
        final JTextArea inspector = new JTextArea();
        workspace.open(level);
        final LevelTab tab = (LevelTab) TabContents.createPreview(inspector,
                                                                  workspace,
                                                                  level,
                                                                  questions,
                                                                  () -> 0L,
                                                                  new EditorState());
        try
        {
            assertTrue(tab.getRefusal().isVisible());
            assertTrue(tab.getRefusal().getText().startsWith(LevelTab.REFUSED), tab.getRefusal().getText());
            assertTrue(LevelFiles.rows(tab.getLayers().getList()).isEmpty());
            assertFalse(tab.getCanvas().press(0, 0));
            assertFalse(tab.resize());
            assertFalse(tab.getCanvas().getNavigation().getHorizontal().isEnabled());
        }
        finally
        {
            tab.close();
        }
    }

    /**
     * Returns a mouse event of a button.
     *
     * @param component The component.
     * @param id The kind of the event.
     * @param point The point, in the component.
     * @param button The button.
     * @return The event.
     */
    private static MouseEvent mouse(Component component, int id, Point point, int button)
    {
        final int modifiers = button == MouseEvent.NOBUTTON || id == MouseEvent.MOUSE_RELEASED
                              ? 0
                              : InputEvent.getMaskForButton(button);
        return new MouseEvent(component, id, 0L, modifiers, point.x, point.y, 1, false, button);
    }

    /**
     * Test closing the tab of a level from the window: the tools of the tab leave the workspace while it tells the
     * document is closed, and nothing is thrown (ADR-0469).
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testClosedFromShell(@TempDir Path temp) throws IOException
    {
        open(temp);

        shell.close(Projects.getFile(temp, LevelFiles.MEADOW));

        assertEquals(List.of(), shell.getTabs().getFiles());
        assertEquals(List.of(), shell.getWorkspace().getOpened());
        assertEquals(0, shell.getViews().size());
    }

    /**
     * Test the tab follows an edit of the tileset of the level, not saved, then its undo (ADR-0480).
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testTilesetEdited(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        final File tileset = Projects.getFile(temp, LevelFiles.MEADOW_TILESET);
        shell.getWorkspace().open(tileset);
        final TileMap shown = tab.getPreview().getMap(0);

        shell.getWorkspace().apply(tileset,
                                   new OperationGroup(List.of(Operation.replace("/tiles/0/collision", "one-way"))));

        final TileMap followed = tab.getPreview().getMap(0);
        assertNotSame(shown, followed);
        assertEquals(TileCollision.ONE_WAY, followed.getTileset().getCollision(0));
        assertFalse(tab.getRefusal().isVisible());

        shell.getWorkspace().undo(tileset);
        assertEquals(TileCollision.SOLID, tab.getPreview().getMap(0).getTileset().getCollision(0));
    }

    /**
     * Test the tools: each with its tool tip, chosen by its toggle or its key, and the one a layer needs.
     */
    @Test
    void testTools()
    {
        final ToolStrip tools = new ToolStrip();
        final int[] changes = new int[1];
        tools.setChanged(() -> changes[0]++);
        assertEquals("Paint (P): paint the selected tile", ToolStrip.getTip(LevelTool.PAINT));
        for (final LevelTool tool : LevelTool.values())
        {
            ((JToggleButton) KindsFile.find(tools.getComponent(), ToolStrip.NAME_TOOL + tool.name())).doClick(0);
            assertEquals(tool, tools.getSelected());
            assertFalse(ToolStrip.getTip(tool).endsWith("null"), tool.name());
        }

        tools.select(LevelTool.FILL);
        changes[0] = 0;
        tools.select(LevelTool.FILL);
        assertEquals(0, changes[0]);
        tools.follow(true);
        assertEquals(LevelTool.FILL, tools.getSelected());
        tools.follow(false);
        assertEquals(LevelTool.SELECT, tools.getSelected());
        tools.follow(true);
        assertEquals(LevelTool.FILL, tools.getSelected(), "the last tool of the tiles is taken again");
        tools.select(LevelTool.SELECT);
        tools.follow(true);
        assertEquals(LevelTool.SELECT, tools.getSelected(), "a tool chosen is kept");
        tools.select(LevelTool.PLACE);
        tools.follow(false);
        assertEquals(LevelTool.PLACE, tools.getSelected());
        tools.follow(true);
        assertEquals(LevelTool.FILL, tools.getSelected());
    }

    /**
     * Test the wheel over the view: the level moved, or its zoom changed within its bounds.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testWheel(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        final JSpinner zoom = (JSpinner) KindsFile.find(tab.getComponent(), ViewControls.NAME_ZOOM);
        final int first = ((Number) zoom.getValue()).intValue();

        tab.getCanvas().turn(-1, false, true);
        assertEquals(first + 1, ((Number) zoom.getValue()).intValue());
        tab.getCanvas().turn(-100, false, true);
        final int most = ((Number) zoom.getValue()).intValue();
        final int across = tab.getCanvas().getNavigation().getHorizontal().getValue();
        tab.getCanvas().turn(-1, true, false);
        assertTrue(tab.getCanvas().getNavigation().getHorizontal().getValue() <= across);
        final int down = tab.getCanvas().getNavigation().getVertical().getValue();
        tab.getCanvas().turn(1, false, false);
        assertTrue(tab.getCanvas().getNavigation().getVertical().getValue() >= down);
        tab.getCanvas().turn(100, false, true);
        assertTrue(((Number) zoom.getValue()).intValue() < most);
    }

    /**
     * Test the tiles of the palette chosen by the arrow keys, and named by their tool tip.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testTileKeys(@TempDir Path temp) throws IOException
    {
        final LevelTab tab = open(temp);
        tab.getLayers().select(GROUND);
        final TileCells cells = tab.getPalette().getCells();
        final var keys = cells.getInputMap(JComponent.WHEN_FOCUSED);
        final Object right = keys.get(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0));
        final Object left = keys.get(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0));

        cells.getActionMap().get(right).actionPerformed(null);
        assertEquals(1, tab.getPalette().getTile());
        cells.getActionMap().get(left).actionPerformed(null);
        cells.getActionMap().get(left).actionPerformed(null);
        assertEquals(0, tab.getPalette().getTile(), "nothing before the first tile");
        final Rectangle bounds = cells.getTileBounds(1);
        final MouseEvent over = new MouseEvent(cells, 0, 0L, 0, bounds.x + 1, bounds.y + 1, 0, false);
        assertEquals("Tile 1", cells.getToolTipText(over));
    }
}
