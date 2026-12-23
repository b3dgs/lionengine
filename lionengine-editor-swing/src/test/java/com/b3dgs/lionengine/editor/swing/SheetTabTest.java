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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLayer;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.SheetPreview;
import com.b3dgs.lionengine.graphics.Animation;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.runtime.Clock;

/**
 * Test the tab of a sprite sheet file without display (object-editors.md "The sprite sheet editor", decisions 7, 11
 * and 14, ADR-0374): the inspector beside the list of the animations and the view of the preview, a click on a cell
 * posting one group undone as one, the overlay matching the cells at every zoom, a change of a duration followed at
 * the next frame, the controls, the view closed with its tab.
 */
final class SheetTabTest
{
    /** Duration of one display frame at 60 Hz, in nanoseconds. */
    private static final long FRAME_NANOS = 16_666_667L;
    /** The key of the hero sheet below the folder of the examples. */
    private static final String HERO = "hero.json";
    /** The walk animation of the hero sheet. */
    private static final String WALK = "walk";
    /** The attack animation of the hero sheet. */
    private static final String ATTACK = "attack";
    /** The cells of the hero sheet. */
    private static final int CELLS = 8;
    /** A view twice the logical frame, with a margin: a scale of 2 and an offset. */
    private static final int WIDTH = EditorRegistry.DEFAULT_LOGICAL_WIDTH * 2 + 3;
    /** A view twice the logical frame, with a margin: a scale of 2 and an offset. */
    private static final int HEIGHT = EditorRegistry.DEFAULT_LOGICAL_HEIGHT * 2 + 5;

    /**
     * Returns the cells of a list of the document.
     *
     * @param value The array.
     * @return Its numbers.
     */
    private static List<Long> numbers(JsonValue value)
    {
        final JsonArray array = value.asArray();
        final List<Long> numbers = new ArrayList<>();
        for (int i = 0; i < array.size(); i++)
        {
            numbers.add(Long.valueOf(array.get(i).asLong()));
        }
        return numbers;
    }

    /**
     * Returns the center of a cell in the view.
     *
     * @param tab The tab.
     * @param cell The index of the cell.
     * @return The point.
     */
    private static Point center(SheetTab tab, int cell)
    {
        final Rectangle bounds = tab.getOverlay().getCellBounds(tab.getView(), cell);
        return new Point(bounds.x + bounds.width / 2, bounds.y + bounds.height / 2);
    }

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The dialogs of the inspectors and of the controls. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The shell. */
    private final EditorShell shell = new EditorShell(Projects.engine(), new EditorState(), dialogs);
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
     * Opens the hero sheet of a copy of the examples in the shell, its view sized to twice the logical frame.
     *
     * @param temp The folder of the copy.
     * @return The hero sheet file.
     * @throws IOException If a file cannot be copied.
     */
    private File open(Path temp) throws IOException
    {
        Projects.copyExamples(temp);
        final File hero = Projects.getFile(temp, HERO);
        shell.setClock(() -> nanos);
        shell.setInspectorDialogs(component -> questions);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(hero);
        SheetTab.of(shell.getTabs().getContent(hero)).getView().setSize(WIDTH, HEIGHT);
        return hero;
    }

    /**
     * Returns the frames of an animation of the document.
     *
     * @param file The sheet file.
     * @param animation The name of the animation.
     * @param member The member of the animation, {@code frames} or {@code frameDurations}.
     * @return The values.
     */
    private List<Long> read(File file, String animation, String member)
    {
        final JsonValue value = shell.getWorkspace()
                                     .getDocument(file)
                                     .getRoot()
                                     .get("animations")
                                     .asObject()
                                     .get(animation)
                                     .asObject()
                                     .get(member);
        final List<Long> read = new ArrayList<>();
        if (member.startsWith("frameDurations"))
        {
            for (int i = 0; i < value.asArray().size(); i++)
            {
                read.add(Long.valueOf(Math.round(value.asArray().get(i).asDouble() * 100.0)));
            }
        }
        else
        {
            read.addAll(numbers(value));
        }
        return read;
    }

    /**
     * Runs frames of 60 Hz on a view.
     *
     * @param tab The tab.
     * @param frames The number of frames.
     */
    private void run(SheetTab tab, int frames)
    {
        for (int i = 0; i < frames; i++)
        {
            tab.getView().iterate();
            nanos += FRAME_NANOS;
        }
    }

    /**
     * Test the tab: the inspector beside the list of the animations and the view, iterated by the timer of the shell,
     * the sheet drawn in the frame captured; the table of the tabs gives a sheet tab for the sheet format.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testPreview(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp);
        final JComponent content = shell.getTabs().getContent(hero);
        final SheetTab tab = SheetTab.of(content);

        assertNotNull(tab);
        assertSame(tab, TabContents.getTab(content));
        assertNull(ParticleTab.of(content));
        assertEquals(SheetTab.NAME_SHEET, content.getName());
        assertTrue(((JSplitPane) content).getDividerLocation() > 0, "The inspector must have a width");
        assertNotNull(TabContents.getInspector(content));
        assertInstanceOf(JLayer.class, KindsFile.find(content, PreviewPane.NAME_VIEW).getParent());
        assertNotNull(KindsFile.find(content, SheetTab.NAME_CONTROLS));
        assertEquals(1, shell.getViews().size());
        assertTrue(shell.getViews().isRunning());
        assertFalse(tab.getRefusal().isVisible());
        assertEquals(List.of(WALK, ATTACK), getNames(tab));
        assertEquals(WALK, tab.getAnimations().getList().getSelectedValue());

        run(tab, 3);
        final SheetPreview preview = tab.getPreview();
        final BufferedImage frame = tab.getView().getFrame();
        assertNotEquals(0xFF000000, frame.getRGB(preview.getImageX() + 1, preview.getImageY() + 1));
    }

    /**
     * Returns the names shown by the list of the animations.
     *
     * @param tab The tab.
     * @return The names.
     */
    private static List<String> getNames(SheetTab tab)
    {
        final List<String> names = new ArrayList<>();
        for (int i = 0; i < tab.getAnimations().getList().getModel().getSize(); i++)
        {
            names.add(tab.getAnimations().getList().getModel().getElementAt(i));
        }
        return names;
    }

    /**
     * Test a click on a cell: one group appending it to the frames of the selected animation, undone and redone as
     * one; a click with the modifier removing its last occurrence; nothing out of the cells or in the animation mode.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testClick(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp);
        final SheetTab tab = SheetTab.of(shell.getTabs().getContent(hero));
        final Point five = center(tab, 5);

        assertTrue(tab.click(five.x, five.y, false));
        assertEquals(List.of(0L, 1L, 2L, 3L, 5L), read(hero, WALK, "frames"));
        assertEquals("*hero.json", shell.getTabs().getTitle(hero));
        assertArrayEquals(new int[]
        {
            0, 1, 2, 3, 5
        }, frames(tab, WALK));
        assertTrue(tab.click(center(tab, 1).x, center(tab, 1).y, false));
        assertEquals(List.of(0L, 1L, 2L, 3L, 5L, 1L), read(hero, WALK, "frames"));

        shell.undo();
        assertEquals(List.of(0L, 1L, 2L, 3L, 5L), read(hero, WALK, "frames"));
        shell.undo();
        assertEquals(List.of(0L, 1L, 2L, 3L), read(hero, WALK, "frames"));
        shell.redo();
        assertEquals(List.of(0L, 1L, 2L, 3L, 5L), read(hero, WALK, "frames"));

        assertTrue(tab.click(center(tab, 1).x, center(tab, 1).y, true));
        assertEquals(List.of(0L, 2L, 3L, 5L), read(hero, WALK, "frames"));
        assertFalse(tab.click(center(tab, 7).x, center(tab, 7).y, true));
        assertFalse(tab.click(0, 0, false));
        shell.undo();
        assertEquals(List.of(0L, 1L, 2L, 3L, 5L), read(hero, WALK, "frames"));

        tab.getPreview().setMode(SheetPreview.Mode.ANIMATION);
        assertFalse(tab.click(five.x, five.y, false));
        assertEquals(List.of(0L, 1L, 2L, 3L, 5L), read(hero, WALK, "frames"));
    }

    /**
     * Test a click on a cell of an animation with a duration per frame: the duration of every frame appended with the
     * frame, removed with it; a click the document refuses (the last frame removed) shown below the view, nothing
     * changed.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testDurations(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp);
        final SheetTab tab = SheetTab.of(shell.getTabs().getContent(hero));
        tab.getAnimations().getList().setSelectedValue(ATTACK, false);
        assertEquals(ATTACK, tab.getPreview().getSelectedAnimation());

        assertTrue(tab.click(center(tab, 7).x, center(tab, 7).y, false));
        assertEquals(List.of(4L, 5L, 6L, 7L), read(hero, ATTACK, "frames"));
        assertEquals(List.of(5L, 5L, 30L, 10L), read(hero, ATTACK, "frameDurations"));
        assertTrue(tab.click(center(tab, 5).x, center(tab, 5).y, true));
        assertEquals(List.of(4L, 6L, 7L), read(hero, ATTACK, "frames"));
        assertEquals(List.of(5L, 30L, 10L), read(hero, ATTACK, "frameDurations"));
        assertEquals(ATTACK, tab.getPreview().getSelectedAnimation());

        assertTrue(tab.click(center(tab, 4).x, center(tab, 4).y, true));
        assertTrue(tab.click(center(tab, 6).x, center(tab, 6).y, true));
        assertFalse(tab.getRefusal().isVisible());
        assertFalse(tab.click(center(tab, 7).x, center(tab, 7).y, true));
        assertTrue(tab.getRefusal().isVisible());
        assertTrue(tab.getRefusal().getText().startsWith(RefusalLine.NOT_APPLIED), tab.getRefusal().getText());
        assertEquals(List.of(7L), read(hero, ATTACK, "frames"));

        shell.undo();
        assertFalse(tab.getRefusal().isVisible());
        assertEquals(List.of(6L, 7L), read(hero, ATTACK, "frames"));
    }

    /**
     * Test the overlay: the bounds of each cell hold the cell the preview finds under their center, at every zoom; the
     * frames of the selected animation labeled in their order, the cell of the current frame; the cells and the pivot
     * painted over the frame.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testOverlay(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp);
        final JComponent content = shell.getTabs().getContent(hero);
        final SheetTab tab = SheetTab.of(content);
        final SheetPreview preview = tab.getPreview();
        final ViewPanel view = tab.getView();
        final JSpinner zoom = (JSpinner) KindsFile.find(content, ViewControls.NAME_ZOOM);

        for (int z = ViewControls.MIN_ZOOM; z <= ViewControls.MAX_ZOOM; z++)
        {
            zoom.setValue(Integer.valueOf(z));
            assertEquals(z, preview.getZoom());
            for (int cell = 0; cell < CELLS; cell++)
            {
                final Rectangle bounds = tab.getOverlay().getCellBounds(view, cell);
                assertEquals(16 * z * 2, bounds.width);
                final Point center = center(tab, cell);
                assertEquals(cell, preview.getCellAt(view.toFrameX(center.x), view.toFrameY(center.y)), "zoom " + z);
                assertEquals(cell, preview.getCellAt(view.toFrameX(bounds.x), view.toFrameY(bounds.y)), "zoom " + z);
                assertEquals(cell,
                             preview.getCellAt(view.toFrameX(bounds.x + bounds.width - 1),
                                               view.toFrameY(bounds.y + bounds.height - 1)),
                             "zoom " + z);
            }
        }
        zoom.setValue(Integer.valueOf(2));

        assertArrayEquals(new String[]
        {
            "#1", "#2", "#3", "#4", null, null, null, null
        }, tab.getOverlay().getFrameLabels());
        assertEquals(0, tab.getOverlay().getCurrentCell());
        tab.click(center(tab, 0).x, center(tab, 0).y, false);
        assertEquals("#1 #5", tab.getOverlay().getFrameLabels()[0]);

        final Rectangle walk = tab.getOverlay().getCellBounds(view, 2);
        final Rectangle idle = tab.getOverlay().getCellBounds(view, 7);
        final BufferedImage sheet = paint(tab);
        assertEquals(SheetOverlay.MARK.getRGB(), sheet.getRGB(walk.x + walk.width - 1, walk.y + walk.height / 2));
        assertNotEquals(SheetOverlay.MARK.getRGB(), sheet.getRGB(idle.x + idle.width - 1, idle.y + idle.height / 2));

        ((JComboBox<?>) KindsFile.find(content, SheetControls.NAME_MODE)).setSelectedIndex(1);
        assertEquals(SheetPreview.Mode.ANIMATION, preview.getMode());
        final Point pivot = SheetOverlay.getPivot(view);
        assertEquals(new Point(1 + EditorRegistry.DEFAULT_LOGICAL_WIDTH, 2 + EditorRegistry.DEFAULT_LOGICAL_HEIGHT), pivot);
        assertEquals(SheetOverlay.MARK.getRGB(), paint(tab).getRGB(pivot.x + 2, pivot.y));
    }

    /**
     * Paints the layer of the view of a tab, with its overlay, into an image.
     *
     * @param tab The tab.
     * @return The image, of the size of the view.
     */
    private static BufferedImage paint(SheetTab tab)
    {
        final JComponent layer = (JComponent) tab.getView().getParent();
        layer.setSize(WIDTH, HEIGHT);
        layer.doLayout();
        final BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        final Graphics2D g = image.createGraphics();
        try
        {
            layer.paint(g);
        }
        finally
        {
            g.dispose();
        }
        return image;
    }

    /**
     * Test the view following a change of a frame duration at the next frame, the frame of the sprite kept; a change
     * of the cells building the sheet again; a renamed animation shown by the list.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testFollow(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp);
        final SheetTab tab = SheetTab.of(shell.getTabs().getContent(hero));
        final EngineView view = tab.getView().getView();
        view.pause();
        for (int i = 0; i < 8; i++)
        {
            view.step();
        }
        assertEquals(1, tab.getPreview().getSprite().getFrameIndex());

        shell.getWorkspace()
             .apply(hero,
                    new OperationGroup(List.of(Operation.replace("/animations/walk/frameDuration", 0.5)), "duration"));

        assertEquals(1, tab.getPreview().getSprite().getFrameIndex());
        assertEquals(0.5, tab.getPreview().getSprite().getAnimation().getFrameDuration(0));
        view.step();
        assertEquals(1, tab.getPreview().getSprite().getFrameIndex());

        shell.getWorkspace().apply(hero, new OperationGroup(List.of(Operation.move("/animations/walk",
                                                                                   "/animations/run")),
                                                            "rename"));
        assertEquals(List.of(ATTACK, "run"), getNames(tab));
        assertEquals(tab.getPreview().getSelectedAnimation(), tab.getAnimations().getList().getSelectedValue());
        assertFalse(tab.getRefusal().isVisible());
    }

    /**
     * Test the controls: play and pause, one step, the time scale, the mode, the background.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testControls(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp);
        final JComponent content = shell.getTabs().getContent(hero);
        final SheetTab tab = SheetTab.of(content);
        final EngineView view = tab.getView().getView();
        final JButton play = (JButton) KindsFile.find(content, ViewControls.NAME_PLAY);

        play.doClick();
        assertTrue(view.isPaused());
        assertEquals(ViewControls.TEXT_PLAY, play.getText());
        ((JButton) KindsFile.find(content, ViewControls.NAME_STEP)).doClick();
        assertEquals(1L, view.getSteps());
        ((JComboBox<?>) KindsFile.find(content, ViewControls.NAME_SCALE)).setSelectedIndex(1);
        assertEquals(EngineView.SCALE_HALF, view.getTimeScale());
        ((JComboBox<?>) KindsFile.find(content, SheetControls.NAME_MODE)).setSelectedIndex(1);
        assertEquals(SheetPreview.Mode.ANIMATION, tab.getPreview().getMode());
        ((JComboBox<?>) KindsFile.find(content, SheetControls.NAME_MODE)).setSelectedIndex(0);
        assertEquals(SheetPreview.Mode.SHEET, tab.getPreview().getMode());

        questions.setColor(Integer.valueOf(0xFF102030));
        ((JButton) KindsFile.find(content, ViewControls.NAME_BACKGROUND)).doClick();
        assertEquals(0x102030, tab.getPreview().getBackground());
        assertEquals(ViewControls.MAX_ZOOM, SheetPreview.MAX_ZOOM);
        assertEquals(ViewControls.MIN_ZOOM, SheetPreview.MIN_ZOOM);

        final MouseEvent click = new MouseEvent(tab.getView(),
                                                MouseEvent.MOUSE_CLICKED,
                                                0L,
                                                InputEvent.BUTTON1_DOWN_MASK,
                                                center(tab, 6).x,
                                                center(tab, 6).y,
                                                1,
                                                false,
                                                MouseEvent.BUTTON1);
        tab.getView().dispatchEvent(click);
        assertEquals(List.of(0L, 1L, 2L, 3L, 6L), read(hero, WALK, "frames"));
        assertTrue(ShortcutKey.isHeld(InputEvent.CTRL_DOWN_MASK));
        assertFalse(ShortcutKey.isHeld(InputEvent.SHIFT_DOWN_MASK));
    }

    /**
     * Test the view closed with its tab and with the project, the timer stopped; a sheet whose image cannot be read
     * refused by the view, nothing left open.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied or deleted.
     */
    @Test
    void testClose(@TempDir Path temp) throws IOException
    {
        final File hero = open(temp);
        final SheetTab tab = SheetTab.of(shell.getTabs().getContent(hero));

        shell.close(hero);

        assertFalse(shell.getTabs().contains(hero));
        assertEquals(0, shell.getViews().size());
        assertFalse(shell.getViews().isRunning());
        assertFalse(tab.getView().getView().isActive());

        final Workspace workspace = shell.getWorkspace();
        workspace.open(hero);
        Files.delete(temp.resolve("hero.png"));
        final Clock clock = () -> nanos;
        final IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                                                              () -> PreviewViews.open(workspace, hero, clock));
        assertInstanceOf(ResourceException.class, refused.getCause());
    }

    /**
     * Returns the frames of an animation of the sheet of the preview.
     *
     * @param tab The tab.
     * @param animation The name of the animation.
     * @return The cells of its frames.
     */
    private static int[] frames(SheetTab tab, String animation)
    {
        final Animation played = tab.getPreview().getSheet().getAnimation(animation);
        final int[] frames = new int[played.getFrameCount()];
        for (int i = 0; i < frames.length; i++)
        {
            frames[i] = played.getFrame(i);
        }
        return frames;
    }
}
