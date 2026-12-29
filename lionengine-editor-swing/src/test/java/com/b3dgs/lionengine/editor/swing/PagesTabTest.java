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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Cursor;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLayer;
import javax.swing.JList;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;
import com.b3dgs.lionengine.editor.view.PagesPreview;
import com.b3dgs.lionengine.editor.view.page.PageArea;
import com.b3dgs.lionengine.editor.view.page.PageArrangement;
import com.b3dgs.lionengine.editor.view.page.PageHandle;
import com.b3dgs.lionengine.editor.view.page.PageWidgetKind;

/**
 * Test of the {@link PagesTab} (desktop-editor.md, "The page editor", ADR-0594): the widgets selected, moved and resized
 * with the mouse and the keys, each gesture undone in one step, the lists, the controls and the inspector.
 */
final class PagesTabTest
{
    /** Length of a frame of the view, in nanoseconds. */
    private static final long FRAME_NANOS = 16_666_667L;
    /** The pixels of the view for one of the frame. */
    private static final int SCALE = 2;
    /** The page file. */
    private static final String TEXT = """
        {
          "format": "lionengine.pages",
          "version": 1,
          "pages": [
            {
              "id": "title",
              "widgets": [
                {
                  "id": "play",
                  "label": "PLAY",
                  "bounds": {"x": 20, "y": 30, "width": 80, "height": 20},
                  "button": {}
                },
                {
                  "id": "quit",
                  "label": "QUIT",
                  "bounds": {"x": 20, "y": 60, "width": 80, "height": 20},
                  "button": {"page": "options"}
                }
              ]
            },
            {
              "id": "options",
              "column": {"x": 10, "y": 20, "width": 100, "height": 20},
              "widgets": [
                {"id": "sound", "label": "SOUND", "toggle": {"off": "OFF", "on": "ON"}}
              ]
            }
          ]
        }
        """;

    /** The questions to the user. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The editor. */
    private final EditorShell shell = new EditorShell(Projects.engine(), new EditorState(), new FakeDialogs());
    /** The time. */
    private long nanos;
    /** The file. */
    private File file;
    /** The tab. */
    private PagesTab tab;

    /**
     * Opens the file in a project of its own, its view twice as large as the frame.
     *
     * @param temp The folder of the project.
     * @throws IOException If the file cannot be written.
     */
    @BeforeEach
    void open(@TempDir Path temp) throws IOException
    {
        Files.writeString(temp.resolve("menu.json"), TEXT);
        file = Projects.getFile(temp, "menu.json");
        shell.setClock(() -> nanos);
        shell.setInspectorDialogs(component -> questions);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(file);
        tab = PagesTab.of(shell.getTabs().getContent(file));
        tab.getView().setSize(EditorRegistry.DEFAULT_LOGICAL_WIDTH * SCALE,
                              EditorRegistry.DEFAULT_LOGICAL_HEIGHT * SCALE);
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
     * Sends an event of the mouse to the view.
     *
     * @param id The kind of event.
     * @param x The horizontal position, in pixels of the frame.
     * @param y The vertical position, in pixels of the frame.
     * @param button The button.
     */
    private void mouse(int id, int x, int y, int button)
    {
        final int mask = button == MouseEvent.NOBUTTON ? 0 : InputEvent.getMaskForButton(button);
        tab.getView().dispatchEvent(new MouseEvent(tab.getView(), id, 0L, mask, x * SCALE, y * SCALE, 1, false, button));
    }

    /**
     * Drags with the left button, in several moves.
     *
     * @param x The horizontal position of the press.
     * @param y The vertical position of the press.
     * @param toX The horizontal position of the release.
     * @param toY The vertical position of the release.
     */
    private void drag(int x, int y, int toX, int toY)
    {
        mouse(MouseEvent.MOUSE_PRESSED, x, y, MouseEvent.BUTTON1);
        mouse(MouseEvent.MOUSE_DRAGGED, x + 1, y, MouseEvent.BUTTON1);
        mouse(MouseEvent.MOUSE_DRAGGED, x, y, MouseEvent.BUTTON1);
        mouse(MouseEvent.MOUSE_DRAGGED, toX, toY, MouseEvent.BUTTON1);
        mouse(MouseEvent.MOUSE_RELEASED, toX, toY, MouseEvent.BUTTON1);
    }

    /**
     * Presses a key of the view.
     *
     * @param code The code of the key.
     */
    private void key(int code)
    {
        final Object name = tab.getView()
                               .getInputMap(JComponent.WHEN_FOCUSED)
                               .get(KeyStroke.getKeyStroke(code, 0));
        tab.getView().getActionMap().get(name).actionPerformed(null);
    }

    /**
     * Finds a component of the tab.
     *
     * @param <T> The type of the component.
     * @param name Its name.
     * @param type Its type.
     * @return The component.
     */
    private <T extends JComponent> T find(String name, Class<T> type)
    {
        return type.cast(KindsFile.find(tab.getComponent(), name));
    }

    /**
     * Returns the document.
     *
     * @return The document.
     */
    private EditDocument document()
    {
        return shell.getWorkspace().getDocument(file);
    }

    /**
     * Returns the rectangle of a widget of the page shown.
     *
     * @param widget The index of the widget.
     * @return The rectangle.
     */
    private PageArea area(int widget)
    {
        return tab.getCanvas().getArea(widget);
    }

    /**
     * Tests the tab as it opens: the page drawn, the lists filled, the file in the inspector.
     */
    @Test
    void testOpen()
    {
        assertSame(tab, TabContents.getTab(shell.getTabs().getContent(file)));
        assertNull(SheetTab.of(shell.getTabs().getContent(file)));
        assertFalse(tab.getRefusal().isVisible());
        assertEquals(0, find(PagesLists.NAME_PAGES, JList.class).getSelectedIndex());
        assertTrue(find(PagesLists.NAME_WIDGETS, JList.class).isSelectionEmpty());
        assertEquals(2, find(PagesLists.NAME_WIDGETS, JList.class).getModel().getSize());
        assertNull(tab.getWidgetInspector().getPanel());
        for (int i = 0; i < 3; i++)
        {
            tab.getView().iterate();
            nanos += FRAME_NANOS;
        }
        boolean drawn = false;
        for (int x = 20; x < 100; x++)
        {
            drawn |= (tab.getView().getFrame().getRGB(x, 40) & 0xFFFFFF) != 0;
        }
        assertTrue(drawn, "The label must be drawn");
    }

    /**
     * Tests the moves with the mouse: the widget pressed is selected and follows, and one undo gives the file back.
     */
    @Test
    void testMove()
    {
        final byte[] before = document().toBytes();
        drag(50, 40, 60, 45);

        assertEquals(0, tab.getCanvas().getSelection());
        assertEquals(new PageArea(30, 35, 80, 20), area(0));
        assertEquals("play", find(PagesLists.NAME_WIDGETS, JList.class).getSelectedValue());

        shell.undo();

        assertArrayEquals(before, document().toBytes());
        assertEquals(new PageArea(20, 30, 80, 20), area(0));

        find(PagesControls.NAME_GRID, JComboBox.class).setSelectedIndex(3);
        drag(50, 40, 59, 40);

        assertEquals(new PageArea(32, 30, 80, 20), area(0));
    }

    /**
     * Tests the handles: they resize the widget selected, and the cursor tells them.
     */
    @Test
    void testResize()
    {
        mouse(MouseEvent.MOUSE_PRESSED, 50, 40, MouseEvent.BUTTON1);
        mouse(MouseEvent.MOUSE_RELEASED, 50, 40, MouseEvent.BUTTON1);
        mouse(MouseEvent.MOUSE_MOVED, 100, 50, MouseEvent.NOBUTTON);

        assertEquals(Cursor.SE_RESIZE_CURSOR, tab.getView().getCursor().getType());

        drag(100, 50, 110, 55);

        assertEquals(new PageArea(20, 30, 90, 25), area(0));

        mouse(MouseEvent.MOUSE_MOVED, 60, 70, MouseEvent.NOBUTTON);

        assertEquals(Cursor.MOVE_CURSOR, tab.getView().getCursor().getType());

        mouse(MouseEvent.MOUSE_MOVED, 300, 170, MouseEvent.NOBUTTON);

        assertEquals(Cursor.DEFAULT_CURSOR, tab.getView().getCursor().getType());
        assertEquals(Cursor.N_RESIZE_CURSOR, PageMouse.getCursor(PageHandle.TOP));
        assertEquals(Cursor.W_RESIZE_CURSOR, PageMouse.getCursor(PageHandle.LEFT));

        drag(300, 170, 310, 175);

        assertEquals(PagesPreview.NO_WIDGET, tab.getCanvas().getSelection());

        mouse(MouseEvent.MOUSE_PRESSED, 50, 40, MouseEvent.BUTTON3);
        mouse(MouseEvent.MOUSE_DRAGGED, 60, 40, MouseEvent.BUTTON3);
        mouse(MouseEvent.MOUSE_RELEASED, 60, 40, MouseEvent.BUTTON3);

        assertEquals(PagesPreview.NO_WIDGET, tab.getCanvas().getSelection());
    }

    /**
     * Tests the keys: the arrows move in one step of undo, escape gives up a drag then the selection, delete removes.
     */
    @Test
    void testKeys()
    {
        final byte[] before = document().toBytes();
        key(KeyEvent.VK_RIGHT);

        assertArrayEquals(before, document().toBytes());

        tab.getCanvas().select(1);
        key(KeyEvent.VK_RIGHT);
        key(KeyEvent.VK_RIGHT);
        key(KeyEvent.VK_DOWN);
        key(KeyEvent.VK_LEFT);
        key(KeyEvent.VK_UP);
        key(KeyEvent.VK_UP);

        assertEquals(new PageArea(21, 59, 80, 20), area(1));

        shell.undo();

        assertArrayEquals(before, document().toBytes());

        mouse(MouseEvent.MOUSE_PRESSED, 50, 40, MouseEvent.BUTTON1);
        mouse(MouseEvent.MOUSE_DRAGGED, 70, 40, MouseEvent.BUTTON1);
        key(KeyEvent.VK_DELETE);

        assertEquals(new PageArea(40, 30, 80, 20), area(0));

        key(KeyEvent.VK_ESCAPE);

        assertArrayEquals(before, document().toBytes());
        assertEquals(0, tab.getCanvas().getSelection());

        key(KeyEvent.VK_ESCAPE);
        key(KeyEvent.VK_DELETE);

        assertEquals(2, tab.getPreview().getWidgets().size());

        tab.getCanvas().select(0);
        key(KeyEvent.VK_DELETE);

        assertEquals(1, tab.getPreview().getWidgets().size());
        assertEquals(PagesPreview.NO_WIDGET, tab.getCanvas().getSelection());
    }

    /**
     * Tests the controls: a widget added under the last one and selected, its order, the arrangement of the page, the
     * outlines and the background.
     */
    @Test
    void testControls()
    {
        final JComboBox<?> arrangement = find(PagesControls.NAME_ARRANGEMENT, JComboBox.class);
        find(PagesControls.NAME_KIND, JComboBox.class).setSelectedIndex(PageWidgetKind.GAUGE.ordinal());
        find(PagesControls.NAME_ADD, JButton.class).doClick();

        assertEquals(2, tab.getCanvas().getSelection());
        assertEquals(new PageArea(20, 84, 80, 20), area(2));

        find(PagesControls.NAME_LATER, JButton.class).doClick();

        assertEquals(2, tab.getCanvas().getSelection());

        find(PagesControls.NAME_EARLIER, JButton.class).doClick();

        assertEquals(1, tab.getCanvas().getSelection());
        assertEquals("gauge1", tab.getPreview().getWidgets().get(1).getId());

        arrangement.setSelectedIndex(PageArrangement.ROW.ordinal());

        assertEquals(new PageArea(104, 30, 80, 20), area(1));
        assertEquals(PageArrangement.ROW, tab.getCanvas().getArrangement());

        shell.undo();

        assertEquals(PageArrangement.FREE.ordinal(), arrangement.getSelectedIndex());

        find(PagesControls.NAME_REMOVE, JButton.class).doClick();

        assertEquals(2, tab.getPreview().getWidgets().size());

        questions.setColor(Integer.valueOf(0x102030));
        find(ViewControls.NAME_BACKGROUND, JButton.class).doClick();

        assertEquals(0x102030, tab.getPreview().getBackground());
    }

    /**
     * Tests the pages: shown from the list, added, and removed unless a button opens them.
     */
    @Test
    void testPages()
    {
        final JList<?> pages = find(PagesLists.NAME_PAGES, JList.class);
        pages.setSelectedIndex(1);

        assertEquals(1, tab.getPreview().getPageIndex());
        assertEquals(1, find(PagesLists.NAME_WIDGETS, JList.class).getModel().getSize());

        find(PagesLists.NAME_REMOVE, JButton.class).doClick();

        assertTrue(tab.getRefusal().isVisible());
        assertTrue(tab.getRefusal().getText().startsWith(RefusalLine.NOT_APPLIED), tab.getRefusal().getText());
        assertEquals(2, pages.getModel().getSize());

        find(PagesLists.NAME_ADD, JButton.class).doClick();

        assertFalse(tab.getRefusal().isVisible());
        assertEquals(2, pages.getSelectedIndex());
        assertEquals("page1", pages.getSelectedValue());

        find(PagesLists.NAME_REMOVE, JButton.class).doClick();

        assertEquals(2, pages.getModel().getSize());
        assertEquals(1, tab.getPreview().getPageIndex());
    }

    /**
     * Tests the inspector of the widget selected: it changes the file, and follows it.
     */
    @Test
    void testInspector()
    {
        find(PagesLists.NAME_WIDGETS, JList.class).setSelectedIndex(1);
        final InspectorPanel panel = tab.getWidgetInspector().getPanel();
        final InspectorRow label = panel.getModel()
                                        .getRows()
                                        .stream()
                                        .filter(row -> "label".equals(row.getName()))
                                        .findFirst()
                                        .orElseThrow();
        panel.postValue(label, "LEAVE");

        assertEquals("LEAVE", tab.getPreview().getWidgets().get(1).getLabel().toString());

        drag(50, 70, 60, 70);

        assertSame(panel, tab.getWidgetInspector().getPanel());
        assertEquals(document().getRevision(), panel.getModel().getRevision());

        tab.getCanvas().select(PagesPreview.NO_WIDGET);

        assertNull(tab.getWidgetInspector().getPanel());
        assertNotNull(TabContents.getInspector(shell.getTabs().getContent(file)));
    }

    /**
     * Tests what is drawn over the view: the outlines, hidden or not, and the handles of the widget selected.
     */
    @Test
    void testOverlay()
    {
        final Rectangle bounds = tab.getOverlay().getBounds(tab.getView(), 0);

        assertEquals(new Rectangle(40, 60, 160, 40), bounds);
        assertNotEquals(0, paint().getRGB(bounds.x + 9, bounds.y) & 0xFFFFFF);

        find(PagesControls.NAME_OUTLINES, JCheckBox.class).doClick();

        assertEquals(0, paint().getRGB(bounds.x + 9, bounds.y) & 0xFFFFFF);

        tab.getCanvas().select(0);

        assertEquals(PagesOverlay.SELECTED.getRGB(), paint().getRGB(bounds.x + bounds.width / 2, bounds.y + 1));
    }

    /**
     * Paints the view and what is over it.
     *
     * @return The image.
     */
    private BufferedImage paint()
    {
        final JLayer<?> layer = (JLayer<?>) tab.getView().getParent();
        layer.setSize(tab.getView().getSize());
        final BufferedImage image = new BufferedImage(layer.getWidth(), layer.getHeight(), BufferedImage.TYPE_INT_RGB);
        final Graphics2D g = image.createGraphics();
        layer.paint(g);
        g.dispose();
        return image;
    }
}
