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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;
import com.b3dgs.lionengine.editor.view.level.LevelTool;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.TileLayer;

/**
 * Test the tools of a game in the level tab without display (ADR-0631): the first one selected with its palette, the
 * gestures, the keys Delete and Escape given to it, its drawing, its changes of the level and of another file undone in
 * their order, saved and closed with the tab; a tool of the engine taking over; a gesture that fails told below the
 * view.
 */
final class GameToolTest
{
    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The registry. */
    private final EditorRegistry registry = LevelFiles.registry();
    /** The shell. */
    private final EditorShell shell = new EditorShell(registry, new EditorState(), dialogs);
    /** The tool. */
    private final Recorder tool = new Recorder();
    /** The context given to the tool. */
    private GameToolContext context;
    /** The level file. */
    private File file;
    /** Another level, changed by the tool. */
    private File other;
    /** The tab. */
    private LevelTab tab;

    /**
     * Opens the meadow with the tool.
     *
     * @param temp The folder of the copy.
     * @throws IOException If a file cannot be copied.
     */
    @BeforeEach
    void open(@TempDir Path temp) throws IOException
    {
        file = LevelFiles.copyMeadow(temp);
        other = new File(file.getParentFile(), "other.level.json");
        Files.copy(file.toPath(), other.toPath());
        shell.setClock(() -> 0L);
        shell.setInspectorDialogs(component -> new FakeInspectorDialogs());
        shell.addTool(created ->
        {
            context = created;
            return tool;
        });
        shell.addTool(created -> null);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(file);
        tab = LevelTab.of(shell.getTabs().getContent(file));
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
     * Returns the tile of the first cell of the level shown.
     *
     * @return The value.
     */
    private int getTile()
    {
        final Level level = context.getLevel();
        return ((TileLayer) level.layers().get(getTileLayer())).getTile(0, 0);
    }

    /**
     * Returns the first tile layer of the level shown.
     *
     * @return The index of the layer.
     */
    private int getTileLayer()
    {
        int layer = 0;
        while (!(context.getLevel().layers().get(layer) instanceof TileLayer))
        {
            layer++;
        }
        return layer;
    }

    /**
     * Changes the first cell of a level.
     *
     * @param changed The file.
     * @param value The tile.
     */
    private void paint(File changed, int value)
    {
        final List<LevelEdits.Cell> cells = List.of(new LevelEdits.Cell(0, 0, value, 0));
        final int layer = getTileLayer();
        if (changed.equals(file))
        {
            assertTrue(context.apply(edits -> edits.setCells(layer, cells)), "Level changed");
        }
        else
        {
            final LevelEdits edits = new LevelEdits(context.open(changed).getRoot());
            assertTrue(context.apply(changed, edits.setCells(layer, cells)), "Other file changed");
        }
    }

    /**
     * Test the first tool selected, its gestures and the keys.
     */
    @Test
    void testGestures()
    {
        final ToolStrip strip = tab.getControls().getTools();
        assertSame(tool, strip.getGame().getSelected());
        assertEquals(List.of(tool), strip.getGame().getTools());
        assertSame(tool.palette.getParent(), tab.getSides().getPalettes());
        assertTrue(tool.palette.isVisible(), "Palette shown");
        assertSame(file, context.getFile());
        assertEquals(1L, context.getSeed());

        tool.calls.clear();
        final LevelCanvas canvas = tab.getCanvas();
        canvas.press(10, 10);
        canvas.drag(12, 12);
        canvas.release(12, 12);
        canvas.hover(14, 14);
        canvas.remove();
        canvas.cancel();
        assertEquals(List.of("press", "drag", "release", "move", "remove", "cancel"), tool.calls);
        assertTrue(tool.last.tolerance() > 0.0, "Tolerance in meters");

        strip.select(LevelTool.PAINT);
        assertNull(strip.getGame().getSelected());
        assertFalse(tool.palette.isVisible(), "Palette of the engine shown");
        tool.calls.clear();
        canvas.hover(10, 10);
        assertEquals(List.of(), tool.calls);

        strip.selectGame(tool);
        assertEquals("update", tool.calls.get(0));
        context.showProperties(true);
        assertTrue(tool.properties.isVisible(), "Properties shown");
        context.showProperties(false);
        context.center(1.0, 1.0);
    }

    /**
     * Test a change of the level and one of another file, undone and redone in their order, then saved together.
     *
     * @throws IOException If a file cannot be read.
     */
    @Test
    void testFiles() throws IOException
    {
        final int before = getTile();
        final int first = before == 1 ? 2 : 1;
        final int second = first + 1 == before ? first + 2 : first + 1;
        final String saved = Files.readString(other.toPath());
        paint(file, first);
        paint(other, first);
        paint(file, second);
        assertEquals(second, getTile());
        assertNotNull(shell.getWorkspace().getDocument(other));

        shell.undo();
        assertEquals(first, getTile());
        assertTrue(shell.getWorkspace().isChanged(other), "Other file still changed");
        shell.undo();
        assertFalse(shell.getWorkspace().isChanged(other), "Other file undone");
        assertTrue(shell.canRedo(), "Two groups to redo");
        shell.redo();
        assertTrue(shell.getWorkspace().isChanged(other), "Other file redone");
        shell.redo();
        assertEquals(second, getTile());
        assertFalse(shell.canRedo(), "Nothing to redo");

        assertTrue(shell.getTabs().getTitle(file).startsWith(DocumentTabs.CHANGED), "Tab changed");
        assertTrue(shell.save(), "Saved");
        assertFalse(shell.hasChanges(), "Both files saved");
        assertFalse(shell.canSave(), "Nothing to save");
        assertNotEquals(saved, Files.readString(other.toPath()), "Other file written");

        paint(other, before);
        assertTrue(shell.canSave(), "The other file alone");
        assertTrue(shell.getTabs().getTitle(file).startsWith(DocumentTabs.CHANGED), "Tab changed by its tool");
        shell.undo();
        shell.close(file);
        assertNull(shell.getWorkspace().getDocument(other));
    }

    /**
     * Test the drawing of the tool, and a gesture that fails.
     */
    @Test
    void testDrawAndFailure()
    {
        final ViewPanel view = tab.getView();
        view.setSize(640, 360);
        view.iterate();
        final java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(640,
                                                                                     360,
                                                                                     java.awt.image.BufferedImage.TYPE_INT_ARGB);
        tab.getControls().setGame(false);
        final JComponent layered = (JComponent) view.getParent();
        layered.setSize(640, 360);
        layered.paint(image.getGraphics());
        assertTrue(tool.calls.contains("draw"), "Drawn without the toggle of the drawings");

        tool.failing = true;
        tab.getCanvas().press(10, 10);
        assertEquals(GameTools.FAILED + "broken", tab.getRefusal().getText());
        context.tell(null);
        assertFalse(tab.getRefusal().isVisible(), "Message hidden");
        final GameTools twice = new GameTools();
        twice.add(tool);
        assertThrows(IllegalArgumentException.class, () -> twice.add(tool));
    }

    /**
     * A tool that keeps its calls.
     */
    private static final class Recorder implements GameTool
    {
        /** The calls. */
        private final List<String> calls = new ArrayList<>();
        /** The palette. */
        private final JComponent palette = new JLabel("palette");
        /** The properties. */
        private final JComponent properties = new JLabel("properties");
        /** The last pointer. */
        private GameToolPress last;
        /** {@code true} to fail at the next press. */
        private boolean failing;

        @Override
        public String getName()
        {
            return "Recorder";
        }

        @Override
        public Icon getIcon()
        {
            return EditorIcon.BRUSH;
        }

        @Override
        public String getUse()
        {
            return "keep the calls";
        }

        @Override
        public int getKey()
        {
            return KeyEvent.VK_G;
        }

        @Override
        public JComponent getPalette()
        {
            return palette;
        }

        @Override
        public JComponent getProperties()
        {
            return properties;
        }

        @Override
        public void press(GameToolPress press)
        {
            last = press;
            calls.add("press");
            if (failing)
            {
                throw new IllegalStateException("broken");
            }
        }

        @Override
        public void drag(GameToolPress press)
        {
            calls.add("drag");
        }

        @Override
        public void release(GameToolPress press)
        {
            calls.add("release");
        }

        @Override
        public void move(GameToolPress press)
        {
            calls.add("move");
        }

        @Override
        public void cancel()
        {
            calls.add("cancel");
        }

        @Override
        public void remove()
        {
            calls.add("remove");
        }

        @Override
        public void update()
        {
            calls.add("update");
        }

        @Override
        public void draw(LevelShown shown, LevelPen pen)
        {
            calls.add("draw");
        }
    }
}
