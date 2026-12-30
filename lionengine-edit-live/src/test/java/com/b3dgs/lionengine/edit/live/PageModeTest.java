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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.Widget;
import com.b3dgs.lionengine.ui.file.Pages;

/**
 * Tests of {@link PageMode} and {@link PagesReloader} through a {@link LiveEditor}: the widgets of the page a game shows
 * are selected, moved and resized with the pointer and the directions, the menu following its file (REQ-EDIT-018,
 * ADR-0595).
 */
final class PageModeTest
{
    /** Layer of the interface. */
    private static final int LAYER = 20;
    /** Index of the undo button of the bar. */
    private static final int UNDO = 5;
    /** Index of the line of the bar. */
    private static final int STATUS = 9;
    /** Id of the first button. */
    private static final String PLAY = "play";
    /** Id of the last button, under the bar. */
    private static final String QUIT = "quit";
    /** Vertical center of the first button. */
    private static final double MIDDLE = 110.0;

    /** The editor and its interface. */
    private final EditorFixture fixture = new EditorFixture();
    /** The menu of the game. */
    private final Pages menu = fixture.addMenu();

    /**
     * Creates the test.
     */
    PageModeTest()
    {
        super();
    }

    /**
     * Closes the editor.
     */
    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    /**
     * Checks the place of a widget of the menu.
     *
     * @param id The id of the widget.
     * @param place Its left edge, its top edge, its width and its height.
     */
    private void assertPlace(String id, Integer... place)
    {
        final Widget widget = menu.getWidget(id, Widget.class);
        assertEquals(List.of(place), List.of(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()));
    }

    /**
     * Returns the text of the line of the bar.
     *
     * @return The text.
     */
    private String getStatus()
    {
        return getBar().get(STATUS).getLabel().toString();
    }

    /**
     * Returns the widgets of the bar.
     *
     * @return The widgets.
     */
    private List<Widget> getBar()
    {
        return fixture.editor.getInterface().getControls().getPage().getWidgets();
    }

    /**
     * Presses and releases a direction.
     *
     * @param direction The direction.
     */
    private void press(Direction direction)
    {
        fixture.input.setHeld(direction, true);
        fixture.update();
        fixture.update();
        fixture.input.setHeld(direction, false);
        fixture.deliver();
    }

    /**
     * Tests a drag of a widget: its outline follows the pointer, the file changes once at the release, the menu follows,
     * and the undo and the redo of the bar bring it back.
     */
    @Test
    void testMove()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.drag(240.0, 270.0, MIDDLE);
        assertEquals("play 230,100 80X20", getStatus());
        assertPlace(PLAY, 200, 100, 80, 20);
        fixture.deliver();

        assertPlace(PLAY, 230, 100, 80, 20);
        assertEquals("play 230,100 80X20", getStatus());
        assertEquals(EditorFixture.MENU, fixture.editor.getShownFile());
        assertTrue(fixture.panel().getPage().getWidgets().isEmpty());
        assertEquals(1, fixture.editor.getJournalSize());

        fixture.click(EditorFixture.button(UNDO), getBar().get(UNDO).getY() + 2.0);
        fixture.deliver();
        assertPlace(PLAY, 200, 100, 80, 20);
        assertEquals("play 200,100 80X20", getStatus());
        fixture.click(EditorFixture.button(UNDO + 1), getBar().get(UNDO).getY() + 2.0);
        fixture.deliver();
        assertPlace(PLAY, 230, 100, 80, 20);
    }

    /**
     * Tests a mirrored menu (REQ-UI-011): a widget is taken and moved where it is drawn, and its place in the file goes
     * the other way.
     */
    @Test
    void testMirrored()
    {
        final int frame = EditorFixture.FRAME_WIDTH;
        menu.getPage("title").getScreen().setMirror(frame);
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.drag(frame - 240.0, frame - 210.0, MIDDLE);
        fixture.editor.render(fixture.commands, fixture.getView(), LAYER);
        final RenderCommand command = new RenderCommand();
        int left = frame;
        for (int i = 0; i < fixture.commands.size(); i++)
        {
            fixture.commands.readEntry(i, command);
            if (command.getTint() == ObjectPicker.OUTLINE)
            {
                left = Math.min(left, (int) command.getX());
            }
        }
        assertEquals(frame - 170 - 80, left);
        fixture.deliver();
        assertPlace(PLAY, 170, 100, 80, 20);

        press(Direction.RIGHT);
        assertPlace(PLAY, 169, 100, 80, 20);
        press(Direction.LEFT);
        assertPlace(PLAY, 170, 100, 80, 20);
    }

    /**
     * Tests an edge: it resizes the widget; and a page in a column: a widget carries all of them.
     */
    @Test
    void testEdges()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.drag(279.0, 289.0, MIDDLE);
        fixture.deliver();
        assertPlace(PLAY, 200, 100, 90, 20);

        menu.getPage("title").getScreen().open(menu.getPage("options"));
        fixture.update();
        assertNull(fixture.editor.getShownFile());
        fixture.drag(340.0, 350.0, 154.0);
        fixture.deliver();
        assertPlace("sound", 310, 120, 90, 20);
        assertPlace("back", 310, 144, 90, 20);
        fixture.drag(399.0, 409.0, 154.0);
        fixture.deliver();
        assertPlace("sound", 310, 120, 100, 20);
        assertPlace("back", 310, 144, 100, 20);
    }

    /**
     * Tests the selection: a click selects without a change, a press on no widget reaches the objects under the menu,
     * a page that is closed drops it, and a hidden widget is never taken.
     */
    @Test
    void testSelection()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.click(240.0, MIDDLE);
        assertEquals("play 200,100 80X20", getStatus());
        fixture.deliver();
        assertEquals(0, fixture.editor.getJournalSize());

        fixture.click(fixture.screenX(2.75), fixture.screenY(1.75));
        assertEquals(EditorFixture.ALL, fixture.editor.getShownFile());
        assertEquals("", getStatus());
        fixture.click(270.0, MIDDLE);
        assertEquals(EditorFixture.MENU, fixture.editor.getShownFile());

        menu.getPage("title").getScreen().closePage();
        fixture.update();
        assertNull(fixture.editor.getShownFile());
        assertFalse(fixture.editor.getInterface().getPicker().getIndex() >= 0);
    }

    /**
     * Tests the keyboard and the gamepad: confirm takes the next visible widget, a direction moves it by a pixel, the
     * moves in a row are one undo step, back drops the selection.
     */
    @Test
    void testButtons()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.input.setConfirmPressed(true);
        fixture.update();
        fixture.input.setConfirmPressed(false);
        press(Direction.RIGHT);
        press(Direction.RIGHT);
        press(Direction.DOWN);
        press(Direction.LEFT);
        press(Direction.UP);
        assertPlace(PLAY, 201, 100, 80, 20);
        assertTrue(fixture.editor.postUndo(EditorFixture.MENU));
        fixture.deliver();
        assertPlace(PLAY, 200, 100, 80, 20);

        fixture.input.setConfirmPressed(true);
        fixture.update();
        assertEquals("quit 200,10 80X20", getStatus());
        fixture.input.setConfirmPressed(false);
        fixture.input.setBackPressed(true);
        fixture.update();
        assertNull(fixture.editor.getShownFile());
    }

    /**
     * Tests the bar: at the top while it hides nothing, at the bottom while the widget selected is under it, back at the
     * top for the panel of an object.
     */
    @Test
    void testBar()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.update();
        final int bottom = EditorFixture.FRAME_HEIGHT - 2 * LiveEditor.MOUSE_ROW - LiveEditor.SPACING;
        assertEquals(bottom, getBar().get(0).getY());
        assertEquals(bottom + LiveEditor.MOUSE_ROW + LiveEditor.SPACING, getBar().get(STATUS).getY());
        fixture.click(240.0, 20.0);
        assertEquals("quit 200,10 80X20", getStatus());

        fixture.click(fixture.screenX(2.75), fixture.screenY(1.75));
        fixture.update();
        assertEquals(0, getBar().get(0).getY());
        assertEquals(LiveEditor.MOUSE_ROW + LiveEditor.SPACING, getBar().get(STATUS).getY());
    }

    /**
     * Tests touch: an edge is held from farther, and a tap selects.
     */
    @Test
    void testTouch()
    {
        fixture.open(LiveFrontEnd.TOUCH);
        fixture.tap(240.0, MIDDLE);
        fixture.update();
        assertEquals(EditorFixture.MENU, fixture.editor.getShownFile());
        fixture.drag(286.0, 296.0, MIDDLE);
        fixture.deliver();
        assertPlace(PLAY, 200, 100, 90, 20);
    }

    /**
     * Tests a file whose widgets are not those of the menu any more: the change of the file is reported, the menu stays,
     * and a drag of a widget the file lost is refused.
     */
    @Test
    void testRefused()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        final JsonPointer id = JsonPointer.parse("/pages/0/widgets/0/id");
        final Operation operation = Operation.replace(id, JsonValue.of("start"));
        fixture.editor.post(EditorFixture.MENU, new OperationGroup(List.of(operation)));
        fixture.deliver();
        assertEquals(1, fixture.editor.getRefusalCount());

        fixture.drag(240.0, 270.0, MIDDLE);
        fixture.deliver();
        assertEquals(2, fixture.editor.getRefusalCount());
        assertPlace(PLAY, 200, 100, 80, 20);
        assertPlace(QUIT, 200, 10, 80, 20);
    }

    /**
     * Tests the drawing: the outline and eight handles, and nothing allocated while nothing changes.
     */
    @Test
    void testDraw()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.click(240.0, MIDDLE);
        fixture.editor.render(fixture.commands, fixture.getView(), LAYER);
        final RenderCommand command = new RenderCommand();
        int handles = 0;
        for (int i = 0; i < fixture.commands.size(); i++)
        {
            fixture.commands.readEntry(i, command);
            if (command.getTint() == ObjectPicker.OUTLINE
                && (int) command.getScaleX() == PageMode.HANDLE_SIZE
                && (int) command.getScaleY() == PageMode.HANDLE_SIZE)
            {
                handles++;
            }
        }
        assertEquals(8, handles);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            fixture.update();
            fixture.commands.clear();
            fixture.editor.render(fixture.commands, fixture.getView(), LAYER);
        }, 1L);
        assertEquals(0L, allocated);
    }

    /**
     * Tests the registry of the reloader and the arguments.
     */
    @Test
    void testReloader()
    {
        final PagesReloader reloader = new PagesReloader();
        reloader.add(EditorFixture.MENU, menu);
        assertEquals(1, reloader.getCount(EditorFixture.MENU));
        assertThrows(IllegalArgumentException.class, () -> reloader.add(EditorFixture.MENU, menu));
        assertTrue(reloader.remove(EditorFixture.MENU, menu));
        assertFalse(reloader.remove(EditorFixture.MENU, menu));
        reloader.reload(fixture.editor.getDocument(EditorFixture.MENU));

        assertEquals(EditorFixture.MENU, fixture.objects.getPagesKey());
        assertThrows(IllegalArgumentException.class, () -> fixture.objects.setPages(null, menu));
        assertThrows(IllegalArgumentException.class, () -> fixture.objects.setPages(EditorFixture.MENU, null));
    }
}
