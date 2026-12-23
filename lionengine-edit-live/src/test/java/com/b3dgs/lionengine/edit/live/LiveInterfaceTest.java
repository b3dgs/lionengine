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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Tests of the interface of the in-game editor: it pauses when it opens; the controls bar pauses, resumes, steps,
 * slows, undoes, saves and closes; closing resumes and saves; the pointer is the editor's while it is open; no
 * allocation per update and frame while nothing changes (ADR-0335 decisions 1 and 3, ADR-0354, REQ-EDIT-004).
 */
final class LiveInterfaceTest
{
    /** The alpha bits of a fully opaque color. */
    private static final int OPAQUE = 0xFF000000;
    /** Index of the pause button. */
    private static final int PAUSE = 0;
    /** Index of the step button. */
    private static final int STEP = 1;
    /** Index of the normal speed button. */
    private static final int NORMAL = 2;
    /** Index of the half speed button. */
    private static final int HALF = 3;
    /** Index of the quarter speed button. */
    private static final int QUARTER = 4;
    /** Index of the redo button. */
    private static final int REDO = 6;
    /** Index of the save button. */
    private static final int SAVE = 7;
    /** Index of the close button. */
    private static final int CLOSE = 8;
    /** Index of the status line. */
    private static final int STATUS = 9;
    /** Vertical center of the bar. */
    private static final double BAR = LiveEditor.MOUSE_ROW / 2.0;
    /** Layer of the interface. */
    private static final int LAYER = 20;
    /** Tolerance of the positions. */
    private static final double DELTA = 1.0E-6;

    /** The editor and its interface. */
    private final EditorFixture fixture = new EditorFixture();

    /**
     * Closes the editor.
     */
    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    /**
     * Clicks a button of the bar.
     *
     * @param index The index of the button.
     */
    private void bar(int index)
    {
        fixture.click(EditorFixture.button(index), BAR);
    }

    /**
     * Opening pauses; the pause button resumes and pauses again, its label following; step lets the world make one
     * step; the slowdown buttons set the slowdown.
     */
    @Test
    void testSimulationButtons()
    {
        assertFalse(fixture.editor.isInterfaceOpen());
        assertFalse(fixture.update());
        fixture.open(LiveFrontEnd.MOUSE);
        assertTrue(fixture.editor.isInterfaceOpen());
        assertTrue(fixture.editor.isPaused());
        final Widget pause = fixture.editor.getInterface().getControls().getPage().getWidgets().get(PAUSE);

        bar(PAUSE);
        assertFalse(fixture.editor.isPaused());
        assertEquals(ControlsBar.PAUSE_TEXT, pause.getLabel().toString());
        bar(PAUSE);
        assertTrue(fixture.editor.isPaused());
        assertEquals(ControlsBar.RESUME_TEXT, pause.getLabel().toString());
        bar(STEP);
        assertTrue(fixture.editor.beginStep());
        assertFalse(fixture.editor.beginStep());
        bar(HALF);
        assertEquals(LiveEditor.HALF, fixture.editor.getSlowdown());
        bar(QUARTER);
        assertEquals(LiveEditor.QUARTER, fixture.editor.getSlowdown());
        bar(NORMAL);
        assertEquals(LiveEditor.NORMAL, fixture.editor.getSlowdown());
        assertThrows(IllegalStateException.class, () -> fixture.open(LiveFrontEnd.MOUSE));
    }

    /**
     * Redo applies the change undone again; undo and redo are enabled only when the file shown can; save writes the
     * journal; close saves it, resumes the world and closes the interface, which then takes no pointer and draws
     * nothing.
     */
    @Test
    void testFileButtons()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.click(fixture.screenX(2.75), fixture.screenY(1.75));
        final Widget redo = fixture.editor.getInterface().getControls().getPage().getWidgets().get(REDO);
        assertFalse(redo.isEnabled());
        fixture.click(LiveEditor.PANEL_WIDTH - 1.0, EditorFixture.row(1));
        fixture.deliver();
        assertTrue(fixture.editor.postUndo(EditorFixture.ALL));
        fixture.deliver();
        assertTrue(redo.isEnabled());

        bar(REDO);
        fixture.deliver();
        assertEquals(10L, fixture.member(EditorFixture.ALL, "count").asLong());
        assertFalse(redo.isEnabled());
        bar(SAVE);
        assertTrue(fixture.storage.has(LiveEditor.JOURNAL));

        fixture.storage.delete(LiveEditor.JOURNAL);
        bar(CLOSE);
        assertFalse(fixture.editor.isInterfaceOpen());
        assertFalse(fixture.editor.isPaused());
        assertTrue(fixture.storage.has(LiveEditor.JOURNAL));
        assertNull(fixture.editor.getShownFile());
        assertFalse(fixture.click(EditorFixture.button(CLOSE), BAR));
        fixture.editor.render(fixture.commands, fixture.getView(), LAYER);
        assertEquals(0, fixture.commands.size());
        fixture.editor.closeInterface();
        assertEquals(3, fixture.editor.getJournalSize());
    }

    /**
     * While the interface is open the pointer pressed inside the frame is the editor's, over a widget or not; the
     * arguments are checked.
     */
    @Test
    void testPointer()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.input.setPointer(500.0, 300.0, true, true);

        assertFalse(fixture.update());
        fixture.input.setPrimary(false, true, false);
        assertTrue(fixture.update());
        fixture.input.setPointer(500.0, 300.0, false, true);
        assertFalse(fixture.update());
        final CameraView view = fixture.getView();
        assertThrows(IllegalArgumentException.class, () -> fixture.editor.update(null, view, 0.0));
        assertThrows(IllegalArgumentException.class, () -> fixture.editor.update(fixture.input, null, 0.0));
        assertThrows(IllegalArgumentException.class, () -> fixture.editor.render(null, view, 0));
        assertThrows(IllegalArgumentException.class, () -> fixture.editor.render(fixture.commands, null, 0));
        assertThrows(IllegalArgumentException.class,
                     () -> fixture.editor.openInterface(null, null, null, fixture.objects, LiveFrontEnd.MOUSE, 1, 1));
    }

    /**
     * The bar and the page of the inspector are drawn over a background in the tooltip color of the theme, on the
     * layer of the outline and before it, under every text: the bar and its line from the top left corner, the panel
     * from the line of the refusal down to its last row; the base page of the inspector has none.
     */
    @Test
    void testBackgrounds()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.editor.render(fixture.commands, fixture.getView(), LAYER);
        final CommandBuffer commands = fixture.commands;
        assertBack(0, 0.0, EditorFixture.FRAME_WIDTH, 2.0 * LiveEditor.MOUSE_ROW + 2 * LiveEditor.SPACING);
        final RenderCommand command = new RenderCommand();
        commands.readEntry(1, command);
        assertTrue(command.getLayer() > LAYER);

        fixture.click(fixture.screenX(2.75), fixture.screenY(1.75));
        commands.clear();
        fixture.editor.render(commands, fixture.getView(), LAYER);
        final double top = 2.0 * (LiveEditor.MOUSE_ROW + LiveEditor.SPACING) - LiveEditor.SPACING;
        final int rows = fixture.widgets().size();
        final double bottom = EditorFixture.row(rows - 1) + LiveEditor.MOUSE_ROW / 2.0 + LiveEditor.SPACING;
        assertBack(1, top, LiveEditor.PANEL_WIDTH + LiveEditor.SPACING, bottom - top);
        commands.readEntry(2, command);
        assertEquals(ObjectPicker.OUTLINE, command.getTint());
        commands.read(0, command);
        assertEquals(UiTheme.DEFAULT_TOOLTIP_COLOR | OPAQUE, command.getTint());
        assertEquals(0.0, command.getY(), DELTA);
        commands.read(1, command);
        assertEquals(UiTheme.DEFAULT_TOOLTIP_COLOR, command.getTint());
        assertEquals(top, command.getY(), DELTA);
        for (int i = 2; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            final boolean outline = command.getLayer() == LAYER && command.getTint() == ObjectPicker.OUTLINE;
            assertTrue(outline || command.getLayer() > LAYER, String.valueOf(i));
        }
    }

    /**
     * Checks a background.
     *
     * @param index The submission index.
     * @param y The expected top edge.
     * @param width The expected width.
     * @param height The expected height.
     */
    private void assertBack(int index, double y, double width, double height)
    {
        final CommandBuffer commands = fixture.commands;
        final RenderCommand command = new RenderCommand();
        commands.readEntry(index, command);
        assertEquals(index == 0 ? UiTheme.DEFAULT_TOOLTIP_COLOR | OPAQUE : UiTheme.DEFAULT_TOOLTIP_COLOR,
                     command.getTint());
        assertEquals(LAYER, command.getLayer());
        assertEquals(0.0, command.getX(), DELTA);
        assertEquals(y, command.getY(), DELTA);
        assertEquals(width, command.getScaleX(), DELTA);
        assertEquals(height, command.getScaleY(), DELTA);
    }

    /**
     * A finger lifted is outside the frame at the step of its release: a tap within one step still selects the object
     * under it, and the interface keeps the pointer of the step (KIT-1, ADR-0467).
     */
    @Test
    void testFingerTap()
    {
        fixture.open(LiveFrontEnd.TOUCH);
        fixture.input.setPointer(fixture.screenX(2.75), fixture.screenY(1.75), false, false);
        fixture.input.setPrimary(true, false, true);

        assertTrue(fixture.update());
        assertEquals(EditorFixture.ALL, fixture.editor.getShownFile());
        fixture.input.setPrimary(false, false, false);
        assertFalse(fixture.update());
    }

    /**
     * Closing the editor closes its interface.
     */
    @Test
    void testCloseEditor()
    {
        fixture.open(LiveFrontEnd.TOUCH);
        fixture.editor.close();

        assertFalse(fixture.editor.isInterfaceOpen());
        assertThrows(IllegalStateException.class, () -> fixture.open(LiveFrontEnd.MOUSE));
    }

    /**
     * An update and a frame of the open interface, a file shown and selected, allocate nothing while nothing changes.
     */
    @Test
    void testNoAllocation()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.click(fixture.screenX(2.75), fixture.screenY(1.75));
        fixture.input.setPointer(EditorFixture.button(PAUSE), EditorFixture.row(3), true, true);
        final int[] drawn = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            fixture.update();
            fixture.commands.clear();
            fixture.editor.render(fixture.commands, fixture.getView(), LAYER);
            drawn[0] = fixture.commands.size();
        }, 1L);

        assertEquals(0L, allocated);
        assertTrue(drawn[0] > 0);
        assertEquals(EditorFixture.ALL, fixture.editor.getShownFile());
    }

    /**
     * A notice set before the interface opens is shown in the status line; a later one replaces it (ADR-0401).
     */
    @Test
    void testNotice()
    {
        fixture.editor.setNotice("Attach: 123456 (port 19890)");
        fixture.open(LiveFrontEnd.MOUSE);
        final Widget status = fixture.editor.getInterface().getControls().getPage().getWidgets().get(STATUS);
        assertEquals(ControlsBar.STATUS, status.getId());
        assertEquals("Attach: 123456 (port 19890)", status.getLabel().toString());

        fixture.editor.setNotice("Attach: 654321 (port 19890)");
        fixture.update();
        assertEquals("Attach: 654321 (port 19890)", status.getLabel().toString());
    }
}
