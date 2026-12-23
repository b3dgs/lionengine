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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.edit.level.LevelEdits;
import com.b3dgs.lionengine.edit.level.LevelFiles;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.ListBox;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Tests of the level mode of the interface ({@link LevelMode}, ADR-0385, level-format.md, "In a running game",
 * REQ-EDIT-004): with a mouse and on touch, an object of the level selected shows the page of the level, dragged it
 * posts one move, removed it posts its removal; a press on no entry sets the point where a definition is placed in the
 * last object layer; a gesture that cannot be built is reported; without a level nothing changes.
 *
 * <p>
 * The level of {@link LevelFiles} is listed over the entries of {@link EditorFixture}: the crate at (1, 1), the post at
 * (3.5, 1) and the lamp at (2, 2), boxes of 1 by 1 m. Rows of the page of the level: the key, the selected object,
 * {@value LevelMode#REMOVE}, {@value LevelMode#PLACE}, the coin, the sign.
 * </p>
 */
final class LevelModeTest
{
    /** Layer of the interface. */
    private static final int LAYER = 20;
    /** Tolerance of the positions. */
    private static final double DELTA = 1.0E-6;
    /** Index of the object layer with objects. */
    private static final int THINGS = 1;
    /** Index of the last object layer. */
    private static final int MARKERS = 2;
    /** Index of the post in the level. */
    private static final long POST = 1L;
    /** Horizontal position of the post, in meters. */
    private static final double POST_X = 3.5;
    /** Horizontal position of the point of placing, in meters. */
    private static final double POINT_X = 8.0;
    /** Vertical position of the point of placing, in meters. */
    private static final double POINT_Y = 5.0;
    /** Horizontal position of an entry the level does not hold, in meters. */
    private static final double MISSING_X = 8.0;
    /** Pixels a drag moves. */
    private static final double MOVE = 32.0;
    /** Pixels a touch drag moves. */
    private static final double TOUCH_MOVE = 20.0;
    /** Horizontal pixel of the buttons of the panel. */
    private static final double BUTTON_X = 10.0;
    /** Row of the label of the selected object. */
    private static final int OBJECT_ROW = 1;
    /** Row of the remove button. */
    private static final int REMOVE_ROW = 2;
    /** Row of the coin. */
    private static final int COIN_ROW = 4;
    /** Row of the sign. */
    private static final int SIGN_ROW = 5;
    /** The coin, a definition of a registry id. */
    private static final LevelObject COIN = new LevelObject(null, "test:coin", null, 0.0, 0.0, null);
    /** The sign, a definition of a file, named. */
    private static final LevelObject SIGN = new LevelObject(new ResourceKey("objects/post.json"),
                                                            null,
                                                            "sign",
                                                            0.0,
                                                            0.0,
                                                            null);

    /**
     * Returns the vertical center of a row of the panel on touch.
     *
     * @param row The row, from 0.
     * @return The pixel.
     */
    private static double touchRow(int row)
    {
        return 2.0 * (LiveEditor.TOUCH_ROW + LiveEditor.SPACING) + row * (LiveEditor.TOUCH_ROW + LiveEditor.SPACING)
               + LiveEditor.TOUCH_ROW / 2.0;
    }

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
     * Sets the level, lists its objects and opens the interface.
     *
     * @param frontEnd The front-end.
     */
    private void open(LiveFrontEnd frontEnd)
    {
        fixture.objects.setLevel(LevelFiles.KEY, List.of(COIN, SIGN));
        fixture.objects.addObject(LevelFiles.KEY, 0L, 1.0, 1.0, 1.0, 1.0);
        fixture.objects.addObject(LevelFiles.KEY, POST, POST_X, 1.0, 1.0, 1.0);
        fixture.objects.addObject(LevelFiles.KEY, 2L, 2.0, 2.0, 1.0, 1.0);
        fixture.open(frontEnd);
    }

    /**
     * Returns the level mode.
     *
     * @return The level mode of the interface.
     */
    private LevelMode mode()
    {
        return fixture.editor.getInterface().getLevel();
    }

    /**
     * Returns the level of the document.
     *
     * @return The level read from the document.
     */
    private Level level()
    {
        return LevelFiles.level(fixture.editor.getDocument(LevelFiles.KEY));
    }

    /**
     * Returns an object of the level.
     *
     * @param layer The index of its object layer.
     * @param index Its index in the layer.
     * @return The object.
     */
    private LevelObject object(int layer, int index)
    {
        return ((ObjectLayer) level().layers().get(layer)).objects().get(index);
    }

    /**
     * Returns the number of objects of an object layer of the level.
     *
     * @param layer The index of the layer.
     * @return The number of objects.
     */
    private int count(int layer)
    {
        return ((ObjectLayer) level().layers().get(layer)).objects().size();
    }

    /**
     * Returns the label of a widget of the page shown.
     *
     * @param row The row of the widget.
     * @return Its label.
     */
    private String label(int row)
    {
        return fixture.widgets().get(row).getLabel().toString();
    }

    /**
     * Renders a frame and returns the first command of the outline color in the layer of the interface.
     *
     * @return The index of the command, {@code -1} if none.
     */
    private int outline()
    {
        final CommandBuffer commands = fixture.commands;
        commands.clear();
        fixture.editor.render(commands, fixture.getView(), LAYER);
        int found = -1;
        final RenderCommand command = new RenderCommand();
        for (int i = 0; found < 0 && i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            if (command.getTint() == ObjectPicker.OUTLINE && command.getLayer() == LAYER)
            {
                found = i;
            }
        }
        return found;
    }

    /**
     * Presses with a mouse, moves the pointer held, then releases it.
     *
     * @param x The horizontal position of the press, in pixels.
     * @param y The vertical position, in pixels.
     * @param moved The pixels moved to the right while held.
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    private void press(double x, double y, double moved, boolean hover)
    {
        fixture.input.setPointer(x, y, true, hover);
        fixture.input.setPrimary(true, true, false);
        fixture.update();
        fixture.input.setPrimary(false, true, false);
        fixture.input.setPointer(x + moved, y, true, hover);
        fixture.update();
        fixture.input.setPrimary(false, false, true);
        fixture.update();
        fixture.input.setPrimary(false, false, false);
    }

    /**
     * A click on an object of the level shows the page of the level with the object, labeled by its name, its file or
     * its registry id; remove enabled, the definitions disabled without a point.
     */
    @Test
    void testSelect()
    {
        open(LiveFrontEnd.MOUSE);

        fixture.click(fixture.screenX(POST_X), fixture.screenY(1.0));

        assertEquals(LevelFiles.KEY, fixture.editor.getShownFile());
        assertEquals(LevelFiles.KEY.path(), label(0));
        assertEquals("post", label(OBJECT_ROW));
        assertEquals(LevelMode.REMOVE, label(REMOVE_ROW));
        assertTrue(fixture.widgets().get(REMOVE_ROW).isEnabled());
        assertEquals(LevelMode.PLACE, label(REMOVE_ROW + 1));
        assertEquals("test:coin", label(COIN_ROW));
        assertEquals("sign", label(SIGN_ROW));
        assertFalse(fixture.widgets().get(COIN_ROW).isEnabled());
        assertEquals(POST, mode().getSelected());
        assertFalse(mode().isPointed());

        fixture.click(fixture.screenX(2.0), fixture.screenY(2.25));
        assertEquals("objects/lamp.json", label(OBJECT_ROW));
        fixture.click(fixture.screenX(0.75), fixture.screenY(1.0));
        assertEquals(LevelFiles.CRATE, label(OBJECT_ROW));
        assertEquals(0L, mode().getSelected());
    }

    /**
     * A drag of an object of the level moves its outline with the pointer and posts one move at the release, applied
     * at the next delivery; the outline goes back to the entry after it.
     */
    @Test
    void testDrag()
    {
        open(LiveFrontEnd.MOUSE);
        final double x = fixture.screenX(POST_X);
        final double y = fixture.screenY(1.0);
        final double left = fixture.screenX(POST_X - 0.5);
        fixture.input.setPointer(x, y, true, true);
        fixture.input.setPrimary(true, true, false);
        fixture.update();
        fixture.input.setPrimary(false, true, false);
        fixture.input.setPointer(x + MOVE / 2.0, y, true, true);
        fixture.update();
        final RenderCommand command = new RenderCommand();
        fixture.commands.readEntry(outline(), command);
        assertEquals(left + MOVE / 2.0, command.getX(), DELTA);

        fixture.input.setPointer(x + MOVE, y, true, true);
        fixture.input.setPrimary(false, false, true);
        fixture.update();
        fixture.input.setPrimary(false, false, false);

        assertEquals(1, fixture.inbox.getPendingCount());
        assertEquals(POST_X, object(THINGS, (int) POST).x(), DELTA);
        fixture.deliver();
        assertEquals(POST_X + MOVE / EditorFixture.SCALE, object(THINGS, (int) POST).x(), DELTA);
        assertEquals(1.0, object(THINGS, (int) POST).y(), DELTA);
        assertEquals(1, fixture.editor.getJournalSize());
        assertEquals(POST, mode().getSelected());
        fixture.commands.readEntry(outline(), command);
        assertEquals(left, command.getX(), DELTA);
        assertEquals(0, fixture.editor.getRefusalCount());
    }

    /**
     * A press moved by the drag distance or less posts nothing; one pixel more posts the move.
     */
    @Test
    void testDragDistance()
    {
        open(LiveFrontEnd.MOUSE);
        final double x = fixture.screenX(POST_X);
        final double y = fixture.screenY(1.0);

        press(x, y, ListBox.DRAG_DISTANCE, true);
        assertEquals(0, fixture.inbox.getPendingCount());
        assertEquals(POST, mode().getSelected());

        press(x, y, ListBox.DRAG_DISTANCE + 1.0, true);
        assertEquals(1, fixture.inbox.getPendingCount());
    }

    /**
     * On touch, a drag moves the object, and a tap on remove posts its removal and clears the selection.
     */
    @Test
    void testTouch()
    {
        open(LiveFrontEnd.TOUCH);
        final double x = fixture.screenX(POST_X);
        final double y = fixture.screenY(1.0);

        press(x, y, TOUCH_MOVE, false);
        fixture.deliver();
        assertEquals(POST_X + TOUCH_MOVE / EditorFixture.SCALE, object(THINGS, (int) POST).x(), DELTA);
        assertEquals(LevelFiles.KEY, fixture.editor.getShownFile());

        fixture.tap(BUTTON_X, touchRow(REMOVE_ROW));
        assertEquals(-1L, mode().getSelected());
        assertNull(fixture.editor.getInterface().getPicker().getFile());
        fixture.deliver();
        assertEquals(2, count(THINGS));
        assertEquals("objects/lamp.json", object(THINGS, 1).file().path());
        assertFalse(fixture.widgets().get(REMOVE_ROW).isEnabled());
        assertEquals("", label(OBJECT_ROW));
    }

    /**
     * A click on no entry sets the point, drawn as a square, and shows the page of the level; each definition is
     * placed at the point at the end of the last object layer.
     */
    @Test
    void testPlace()
    {
        open(LiveFrontEnd.MOUSE);

        fixture.click(fixture.screenX(POINT_X), fixture.screenY(POINT_Y));

        assertEquals(LevelFiles.KEY, fixture.editor.getShownFile());
        assertTrue(mode().isPointed());
        assertEquals(-1L, mode().getSelected());
        assertFalse(fixture.widgets().get(REMOVE_ROW).isEnabled());
        assertTrue(fixture.widgets().get(COIN_ROW).isEnabled());
        final int point = outline();
        final double half = LiveObjects.EFFECT_SIZE / 2.0;
        final RenderCommand command = new RenderCommand();
        fixture.commands.readEntry(point, command);
        assertEquals(fixture.screenX(POINT_X) - half, command.getX(), DELTA);
        fixture.commands.readEntry(point, command);
        assertEquals(fixture.screenY(POINT_Y) - half, command.getY(), DELTA);

        fixture.click(BUTTON_X, EditorFixture.row(COIN_ROW));
        fixture.deliver();
        fixture.click(BUTTON_X, EditorFixture.row(SIGN_ROW));
        fixture.deliver();

        assertEquals(2, count(MARKERS));
        assertEquals(3, count(THINGS));
        final LevelObject coin = object(MARKERS, 0);
        assertEquals(COIN.id(), coin.id());
        assertEquals(POINT_X, coin.x(), DELTA);
        assertEquals(POINT_Y, coin.y(), DELTA);
        assertEquals(SIGN.file(), object(MARKERS, 1).file());
        assertEquals(SIGN.name(), object(MARKERS, 1).name());
        assertEquals(2, fixture.editor.getJournalSize());
    }

    /**
     * A gesture whose group cannot be built is reported and posts nothing: the removal of an object the level does not
     * hold, a definition placed in a level without object layer.
     */
    @Test
    void testRefused()
    {
        fixture.objects.addObject(LevelFiles.KEY, 9L, MISSING_X, 3.0, 1.0, 1.0);
        open(LiveFrontEnd.MOUSE);

        fixture.click(fixture.screenX(MISSING_X), fixture.screenY(3.0));
        assertEquals("", label(OBJECT_ROW));
        fixture.click(BUTTON_X, EditorFixture.row(REMOVE_ROW));
        assertEquals(1, fixture.editor.getRefusalCount());
        assertEquals(0, fixture.inbox.getPendingCount());

        final LevelEdits edits = new LevelEdits(fixture.editor.getDocument(LevelFiles.KEY).getRoot());
        assertTrue(fixture.editor.post(LevelFiles.KEY, edits.removeLayer(MARKERS)));
        fixture.deliver();
        final LevelEdits next = new LevelEdits(fixture.editor.getDocument(LevelFiles.KEY).getRoot());
        assertTrue(fixture.editor.post(LevelFiles.KEY, next.removeLayer(THINGS)));
        fixture.deliver();
        fixture.click(fixture.screenX(POINT_X), fixture.screenY(POINT_Y));
        fixture.click(BUTTON_X, EditorFixture.row(COIN_ROW));

        assertEquals(2, fixture.editor.getRefusalCount());
        assertEquals("No object layer in the level: " + LevelFiles.KEY.path(),
                     fixture.editor.getLastRefusal().getMessage());
        assertEquals(0, fixture.inbox.getPendingCount());
    }

    /**
     * A click on an entry of another file shows its file and forgets the point; without a level, a click on no entry
     * shows nothing.
     */
    @Test
    void testOtherEntryAndNoLevel()
    {
        open(LiveFrontEnd.MOUSE);
        fixture.click(fixture.screenX(POINT_X), fixture.screenY(POINT_Y));

        fixture.click(fixture.screenX(5.0), fixture.screenY(1.0));

        assertEquals(LiveTesting.DUST, fixture.editor.getShownFile());
        assertFalse(mode().isPointed());

        try (EditorFixture other = new EditorFixture())
        {
            other.open(LiveFrontEnd.MOUSE);
            other.click(other.screenX(POINT_X), other.screenY(POINT_Y));
            assertNull(other.editor.getShownFile());
            assertFalse(other.editor.getInterface().getLevel().isPointed());
        }
    }

    /**
     * The level is checked, its definitions copied.
     */
    @Test
    void testSetLevel()
    {
        final LiveObjects objects = new LiveObjects();
        assertNull(objects.getLevel());
        assertTrue(objects.getDefinitions().isEmpty());
        final List<LevelObject> definitions = new ArrayList<>();
        definitions.add(COIN);
        assertThrows(IllegalArgumentException.class, () -> objects.setLevel(null, definitions));
        assertThrows(IllegalArgumentException.class, () -> objects.setLevel(LevelFiles.KEY, null));
        definitions.add(null);
        assertThrows(IllegalArgumentException.class, () -> objects.setLevel(LevelFiles.KEY, definitions));
        definitions.remove(1);

        objects.setLevel(LevelFiles.KEY, definitions);
        definitions.add(SIGN);

        assertEquals(LevelFiles.KEY, objects.getLevel());
        assertEquals(List.of(COIN), objects.getDefinitions());
        final List<LevelObject> copy = objects.getDefinitions();
        assertThrows(UnsupportedOperationException.class, () -> copy.add(SIGN));
    }

    /**
     * An update and a frame of the page of the level, an object selected or the point set, allocate nothing while
     * nothing changes.
     */
    @Test
    void testNoAllocation()
    {
        open(LiveFrontEnd.MOUSE);
        fixture.click(fixture.screenX(POST_X), fixture.screenY(1.0));
        final Runnable frame = () ->
        {
            fixture.update();
            fixture.commands.clear();
            fixture.editor.render(fixture.commands, fixture.getView(), LAYER);
        };

        assertEquals(0L, AllocationMeasure.steadyState(frame, 1L));

        fixture.click(fixture.screenX(POINT_X), fixture.screenY(POINT_Y));
        assertEquals(0L, AllocationMeasure.steadyState(frame, 1L));
        assertTrue(mode().isPointed());
        final Widget coin = fixture.widgets().get(COIN_ROW);
        assertTrue(coin.isEnabled());
    }
}
