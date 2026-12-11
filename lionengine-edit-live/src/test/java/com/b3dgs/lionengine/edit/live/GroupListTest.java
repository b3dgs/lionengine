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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Slider;
import com.b3dgs.lionengine.ui.Stepper;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Tests of the lists of groups in the inspector (ADR-0356, amending ADR-0354 decision 9, REQ-EDIT-004): one button
 * per element labeled by its {@code name}, or {@code list.index} without one, opening the page of the element whose
 * rows post at their own pointer, a {@code replace} when written, an {@code add} when absent, the changes of one drag
 * one undo step; on touch, the {@code basic} lists and the {@code basic} members of their elements.
 */
final class GroupListTest
{
    /** Horizontal position inside the left half of a widget of the panel. */
    private static final double LEFT_HALF = 40.0;
    /** Horizontal position of the start of the track of a slider of the panel. */
    private static final double TRACK_START = LiveEditor.PANEL_WIDTH / 2.0;
    /** Horizontal position of the end of the track of a slider of the panel. */
    private static final double TRACK_END = LiveEditor.PANEL_WIDTH - 1.0;
    /** Horizontal position over the {@code +} part of a stepper of the panel. */
    private static final double PLUS = LiveEditor.PANEL_WIDTH - 4.0;
    /** Id of the entry of the file. */
    private static final long ID = 3L;
    /** Horizontal center of the entry, in meters. */
    private static final double X = 8.0;
    /** Row of the button of the sky on the page of the file. */
    private static final int SKY = 1;
    /** Row of the button of the plain on the page of the file. */
    private static final int PLAIN = 2;
    /** Row of the button of the tile on the page of the file. */
    private static final int TILE = 3;
    /** Row of {@code factor.x} on the page of a layer. */
    private static final int FACTOR_X = 2;
    /** Row of {@code factor.y} on the page of a layer. */
    private static final int FACTOR_Y = 3;
    /** Row of {@code depth} on the page of a layer. */
    private static final int DEPTH = 4;
    /** Tolerance of the reals. */
    private static final double DELTA = 1.0E-9;
    /** Name of the factor group. */
    private static final String FACTOR = "factor";

    /**
     * Returns the vertical center of a row of the panel on touch.
     *
     * @param row The row, from 0.
     * @return The pixel.
     */
    private static double touchRow(int row)
    {
        final int pitch = LiveEditor.TOUCH_ROW + LiveEditor.SPACING;
        return 2.0 * pitch + row * pitch + LiveEditor.TOUCH_ROW / 2.0;
    }

    /** The editor and its interface. */
    private final EditorFixture fixture = new EditorFixture();

    /**
     * Lists the file of the lists of groups.
     */
    @BeforeEach
    void setUp()
    {
        fixture.objects.addObject(GroupLists.KEY, ID, X, 1.0, 1.0, 1.0);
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
     * Selects the file with a mouse.
     */
    private void select()
    {
        fixture.click(fixture.screenX(X), fixture.screenY(1.0));
        assertEquals(GroupLists.KEY, fixture.editor.getShownFile());
    }

    /**
     * Returns a layer of the document.
     *
     * @param index The index of the layer.
     * @return The layer.
     */
    private JsonObject layer(int index)
    {
        return fixture.member(GroupLists.KEY, "layers").asArray().get(index).asObject();
    }

    /**
     * The page of the file shows one button per element of each list, labeled by the {@code name} of the element,
     * or by {@code list.index} when its schema has no name; a button opens the page of its element, a back button
     * first, then the rows of its members named from the member, and the back button goes back.
     */
    @Test
    void testButtonsAndPage()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        select();
        final List<Widget> file = fixture.widgets();

        assertEquals(4, file.size());
        assertEquals("sky", assertInstanceOf(Button.class, file.get(SKY)).getLabel().toString());
        assertEquals("plain", assertInstanceOf(Button.class, file.get(PLAIN)).getLabel().toString());
        assertEquals("tiles.0", assertInstanceOf(Button.class, file.get(TILE)).getLabel().toString());
        assertEquals(GroupLists.KEY.path() + "/layers.1", file.get(PLAIN).getId());

        fixture.click(LEFT_HALF, EditorFixture.row(PLAIN));
        final List<Widget> plain = fixture.widgets();
        assertEquals(PageBuilder.BACK, plain.get(0).getLabel().toString());
        assertEquals("plain", assertInstanceOf(Label.class, plain.get(1)).getValueText().toString());
        assertEquals("factor.x", assertInstanceOf(Slider.class, plain.get(FACTOR_X)).getLabel().toString());
        assertEquals("0.5", plain.get(FACTOR_X).getValueText().toString());
        assertEquals("factor.y", plain.get(FACTOR_Y).getLabel().toString());
        assertEquals("3", assertInstanceOf(Stepper.class, plain.get(DEPTH)).getValueText().toString());
        assertEquals(GroupLists.KEY.path() + "/layers.1/factor.x", plain.get(FACTOR_X).getId());

        fixture.click(LEFT_HALF, EditorFixture.row(0));
        assertEquals(file, fixture.widgets());
        assertEquals(GroupLists.KEY, fixture.editor.getShownFile());
    }

    /**
     * A slider of a member of the second element dragged over its track replaces the member at
     * {@code /layers/1/factor/x}, the other element unchanged; the drag is one undo step.
     */
    @Test
    void testSliderReplaceOneUndoStep()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        select();
        fixture.click(LEFT_HALF, EditorFixture.row(PLAIN));

        fixture.drag(TRACK_START, TRACK_END, EditorFixture.row(FACTOR_X));
        assertTrue(fixture.inbox.getPendingCount() > 2);
        fixture.deliver();

        final EditDocument document = fixture.editor.getDocument(GroupLists.KEY);
        assertEquals(2.0, layer(1).get(FACTOR).asObject().get("x").asDouble(), DELTA);
        assertEquals(0.1, layer(0).get(FACTOR).asObject().get("x").asDouble(), DELTA);
        assertEquals(0, fixture.editor.getRefusalCount());
        assertTrue(fixture.editor.postUndo(GroupLists.KEY));
        fixture.deliver();

        assertEquals(0.5, layer(1).get(FACTOR).asObject().get("x").asDouble(), DELTA);
        assertFalse(document.canUndo());
        assertEquals("0.5", fixture.widgets().get(FACTOR_X).getValueText().toString());
    }

    /**
     * A member absent from an element is added at its pointer: {@code factor.y} of the sky in its group,
     * {@code depth} from its default; the stepper of an element of a list without name writes its own element.
     */
    @Test
    void testAbsentMembersAdded()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        select();
        fixture.click(LEFT_HALF, EditorFixture.row(SKY));
        assertEquals("1", fixture.widgets().get(FACTOR_Y).getValueText().toString());

        fixture.click(TRACK_END, EditorFixture.row(FACTOR_Y));
        fixture.click(PLUS, EditorFixture.row(DEPTH));
        fixture.click(LEFT_HALF, EditorFixture.row(0));
        fixture.click(LEFT_HALF, EditorFixture.row(TILE));
        fixture.click(PLUS, EditorFixture.row(1));
        fixture.deliver();

        final JsonObject factor = layer(0).get(FACTOR).asObject();
        assertEquals(0.1, factor.get("x").asDouble(), DELTA);
        assertEquals(2.0, factor.get("y").asDouble(), DELTA);
        assertEquals(2L, layer(0).get("depth").asLong());
        assertEquals(2.1,
                     fixture.member(GroupLists.KEY, "tiles").asArray().get(0).asObject().get("speed").asDouble(),
                     DELTA);
        assertEquals(0, fixture.editor.getRefusalCount());
    }

    /**
     * On touch, the page of the file shows the buttons of the {@code basic} list only, and the page of an element its
     * {@code basic} members only, all the rows of its {@code basic} group.
     */
    @Test
    void testTouchBasic()
    {
        fixture.open(LiveFrontEnd.TOUCH);
        fixture.tap(fixture.screenX(X), fixture.screenY(1.0));
        final List<Widget> file = fixture.widgets();

        assertEquals(3, file.size());
        assertEquals("sky", file.get(SKY).getLabel().toString());
        assertEquals("plain", file.get(PLAIN).getLabel().toString());

        fixture.tap(LEFT_HALF, touchRow(PLAIN));
        final List<Widget> plain = fixture.widgets();
        assertEquals(3, plain.size());
        assertEquals(PageBuilder.BACK, plain.get(0).getLabel().toString());
        assertEquals("factor.x", plain.get(1).getLabel().toString());
        assertEquals("factor.y", plain.get(2).getLabel().toString());
        assertEquals(LiveEditor.TOUCH_ROW, plain.get(1).getHeight());
    }

    /**
     * An update and a frame of the interface showing the page of an element allocate nothing while nothing changes.
     */
    @Test
    void testNoAllocation()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        select();
        fixture.click(LEFT_HALF, EditorFixture.row(PLAIN));
        fixture.input.setPointer(LEFT_HALF, EditorFixture.row(FACTOR_X), true, true);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            fixture.update();
            fixture.commands.clear();
            fixture.editor.render(fixture.commands, fixture.getView(), 0);
        }, 1L);

        assertEquals(0L, allocated);
        assertEquals(GroupLists.KEY, fixture.editor.getShownFile());
    }
}
