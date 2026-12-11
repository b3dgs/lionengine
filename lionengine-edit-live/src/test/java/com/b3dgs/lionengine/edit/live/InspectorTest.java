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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Slider;
import com.b3dgs.lionengine.ui.Stepper;
import com.b3dgs.lionengine.ui.Toggle;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Tests of the inspector of the in-game editor: one widget per parameter type showing the values of the file, the
 * {@code basic} parameters only on touch, a slider drag posted as one undo step, a stepper adding a member at its
 * default, a toggle and a choice, the widgets following an undo and a refusal, the pages of the traits of an object
 * definition (ADR-0335 decision 3, ADR-0354, REQ-EDIT-004, REQ-EDIT-007).
 */
final class InspectorTest
{
    /** Horizontal position inside the left half of a widget of the panel. */
    private static final double LEFT_HALF = 40.0;
    /** Horizontal position of the left end of the track of a slider of the panel. */
    private static final double TRACK_START = LiveEditor.PANEL_WIDTH / 2.0;
    /** Horizontal position over the {@code +} part of a stepper of the panel. */
    private static final double PLUS = LiveEditor.PANEL_WIDTH - 4.0;
    /** Index of the undo button of the bar. */
    private static final int UNDO = 5;
    /** Tolerance of the reals. */
    private static final double DELTA = 1.0E-9;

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
     * Selects the object of the file of every type.
     */
    private void selectAll()
    {
        fixture.click(fixture.screenX(2.75), fixture.screenY(1.75));
        assertEquals(EditorFixture.ALL, fixture.editor.getShownFile());
    }

    /**
     * Opens the file with every type of parameter, with a mouse.
     *
     * @return The widgets of its page.
     */
    private List<Widget> openAll()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        selectAll();
        return fixture.widgets();
    }

    /**
     * With a mouse, the page of the file holds its key and one widget per parameter by its type, the header left out:
     * the label and the sliders, each showing the value of the file or the default of an absent member.
     */
    @Test
    void testWidgetPerTypeSliders()
    {
        final List<Widget> widgets = openAll();

        assertEquals(10, widgets.size());
        assertEquals(EditorFixture.ALL.path(), assertInstanceOf(Label.class, widgets.get(0)).getLabel().toString());
        final Slider count = assertInstanceOf(Slider.class, widgets.get(1));
        assertEquals(10, count.getMax());
        assertEquals(3, count.getValue());
        final Slider big = assertInstanceOf(Slider.class, widgets.get(2));
        assertEquals(5, big.getStep());
        assertEquals(10, big.getValue());
        final Slider ratio = assertInstanceOf(Slider.class, widgets.get(3));
        assertEquals(ParameterWidget.REAL_DIVISIONS, ratio.getMax());
        assertEquals(25, ratio.getValue());
        assertEquals("0.25", ratio.getValueText().toString());
    }

    /**
     * With a mouse, the steppers, the toggle, the choice and the label of the page show the value of the file or the
     * default of an absent member.
     */
    @Test
    void testWidgetPerTypeOthers()
    {
        final List<Widget> widgets = openAll();

        final Stepper score = assertInstanceOf(Stepper.class, widgets.get(4));
        assertEquals(Stepper.NO_MIN, score.getMin());
        assertEquals(1.0, score.getStep());
        assertEquals("2", score.getValueText().toString());
        final Stepper speed = assertInstanceOf(Stepper.class, widgets.get(5));
        assertEquals(0.0, speed.getMin());
        assertEquals(Stepper.NO_MAX, speed.getMax());
        assertEquals(ParameterWidget.REAL_STEP, speed.getStep());
        assertEquals(1.0, speed.getValue());
        assertTrue(assertInstanceOf(Toggle.class, widgets.get(6)).isOn());
        assertEquals(1, assertInstanceOf(Choice.class, widgets.get(7)).getIndex());
        assertEquals("crate", assertInstanceOf(Label.class, widgets.get(8)).getValueText().toString());
        final Stepper limit = assertInstanceOf(Stepper.class, widgets.get(9));
        assertEquals(Double.POSITIVE_INFINITY, limit.getValue());
        assertEquals("Infinity", limit.getValueText().toString());
    }

    /**
     * The changes of a slider while a direction repeats are one undo step; a new press of the direction is another.
     */
    @Test
    void testHeldDirectionOneUndoStep()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        selectAll();
        fixture.input.setPointer(LEFT_HALF, EditorFixture.row(1), true, true);
        fixture.update();
        assertEquals("data/all.json/count", fixture.panel().getPage().getFocus().getId());

        fixture.input.setHeld(Direction.RIGHT, true);
        for (int i = 0; i < 30; i++)
        {
            fixture.update();
        }
        fixture.input.setHeld(Direction.RIGHT, false);
        fixture.update();
        final Slider count = (Slider) fixture.widgets().get(1);
        final long held = count.getValue();
        assertTrue(held > 4L, String.valueOf(held));
        assertTrue(held < 10L, String.valueOf(held));
        fixture.input.setHeld(Direction.RIGHT, true);
        fixture.update();
        fixture.input.setHeld(Direction.RIGHT, false);
        fixture.deliver();

        assertEquals(held + 1L, fixture.member(EditorFixture.ALL, "count").asLong());
        assertTrue(fixture.editor.postUndo(EditorFixture.ALL));
        fixture.deliver();
        assertEquals(held, fixture.member(EditorFixture.ALL, "count").asLong());
        assertTrue(fixture.editor.postUndo(EditorFixture.ALL));
        fixture.deliver();
        assertEquals(3L, fixture.member(EditorFixture.ALL, "count").asLong());
        assertFalse(fixture.editor.getDocument(EditorFixture.ALL).canUndo());
    }

    /**
     * On touch, the page lists the {@code basic} parameters only.
     */
    @Test
    void testTouchBasicOnly()
    {
        fixture.open(LiveFrontEnd.TOUCH);
        fixture.tap(fixture.screenX(2.75), fixture.screenY(1.75));
        final List<Widget> widgets = fixture.widgets();

        assertEquals(4, widgets.size());
        assertEquals("data/all.json/count", widgets.get(1).getId());
        assertEquals("data/all.json/ratio", widgets.get(2).getId());
        assertEquals("data/all.json/speed", widgets.get(3).getId());
        assertEquals(LiveEditor.TOUCH_ROW, widgets.get(1).getHeight());
    }

    /**
     * A slider dragged over its track posts a group at each change, merged into one undo step: one undo brings the
     * value of the file back.
     */
    @Test
    void testSliderDragOneUndoStep()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        selectAll();

        fixture.drag(TRACK_START, LiveEditor.PANEL_WIDTH - 1.0, EditorFixture.row(1));
        assertTrue(fixture.inbox.getPendingCount() > 2);
        fixture.deliver();

        final EditDocument document = fixture.editor.getDocument(EditorFixture.ALL);
        assertEquals(10L, fixture.member(EditorFixture.ALL, "count").asLong());
        assertTrue(document.canUndo());
        assertTrue(fixture.editor.postUndo(EditorFixture.ALL));
        fixture.deliver();

        assertEquals(3L, fixture.member(EditorFixture.ALL, "count").asLong());
        assertFalse(document.canUndo());
        assertEquals(3, ((Slider) fixture.widgets().get(1)).getValue());
        assertEquals(0, fixture.editor.getRefusalCount());
    }

    /**
     * A real slider writes the real of its whole step; a stepper adds an absent member from its default, each tap a
     * new undo step; the undo button of the bar takes the last one back and the widget follows.
     */
    @Test
    void testRealSliderAndStepper()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        selectAll();

        fixture.click(LiveEditor.PANEL_WIDTH - 1.0, EditorFixture.row(3));
        assertEquals("1", fixture.widgets().get(3).getValueText().toString());
        fixture.click(PLUS, EditorFixture.row(5));
        fixture.click(PLUS, EditorFixture.row(5));
        assertEquals("1.2", fixture.widgets().get(5).getValueText().toString());
        fixture.deliver();

        assertEquals(1.0, fixture.member(EditorFixture.ALL, "ratio").asDouble(), DELTA);
        assertEquals(1.2, fixture.member(EditorFixture.ALL, "speed").asDouble(), DELTA);
        fixture.click(EditorFixture.button(UNDO), LiveEditor.MOUSE_ROW / 2.0);
        fixture.deliver();

        assertEquals(1.1, fixture.member(EditorFixture.ALL, "speed").asDouble(), DELTA);
        assertEquals(1.1, ((Stepper) fixture.widgets().get(5)).getValue(), DELTA);
        assertEquals("1.1", fixture.widgets().get(5).getValueText().toString());
    }

    /**
     * A choice goes to its next value; a toggle refused by the check of the format changes nothing, its refusal is
     * shown in the line of the bar and the toggle shows the document again.
     */
    @Test
    void testChoiceAndRefusal()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        selectAll();

        fixture.click(LEFT_HALF, EditorFixture.row(7));
        fixture.click(LEFT_HALF, EditorFixture.row(6));
        assertFalse(((Toggle) fixture.widgets().get(6)).isOn());
        fixture.deliver();

        assertEquals("FAST", fixture.member(EditorFixture.ALL, "mode").asString());
        assertTrue(fixture.member(EditorFixture.ALL, "visible").asBoolean());
        assertEquals(1, fixture.editor.getRefusalCount());
        assertTrue(((Toggle) fixture.widgets().get(6)).isOn());
        final Widget status = fixture.editor.getInterface().getControls().getPage().getWidgets().get(9);
        assertEquals(ControlsBar.STATUS, status.getId());
        assertTrue(status.getLabel().toString().contains("Not visible"), status.getLabel().toString());
    }

    /**
     * The page of an object definition lists its traits; a trait button opens the page of its parameters from the
     * schema of its trait, whose stepper changes the member of the trait; the back button and {@code back} go back,
     * the second clearing the selection.
     */
    @Test
    void testTraitPages()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.click(fixture.screenX(2.0), fixture.screenY(1.0));
        assertEquals(LiveTesting.CRATE, fixture.editor.getShownFile());
        final List<Widget> traits = fixture.widgets();
        assertEquals(3, traits.size());
        assertEquals(LiveTesting.SPEED, assertInstanceOf(Button.class, traits.get(1)).getLabel().toString());
        assertEquals(LiveTesting.MASS, traits.get(2).getLabel().toString());

        fixture.click(LEFT_HALF, EditorFixture.row(1));
        final List<Widget> speed = fixture.widgets();
        assertEquals(PageBuilder.BACK, speed.get(0).getLabel().toString());
        final Stepper value = assertInstanceOf(Stepper.class, speed.get(1));
        assertEquals(2.0, value.getValue());
        fixture.click(PLUS, EditorFixture.row(1));
        fixture.deliver();
        final JsonValue changed = fixture.editor.getDocument(LiveTesting.CRATE)
                                                .getRoot()
                                                .get("traits")
                                                .asObject()
                                                .get(LiveTesting.SPEED)
                                                .asObject()
                                                .get("value");
        assertEquals(2.1, changed.asDouble(), DELTA);

        fixture.click(LEFT_HALF, EditorFixture.row(0));
        assertEquals(3, fixture.widgets().size());
        fixture.input.setBackPressed(true);
        fixture.update();
        fixture.input.setBackPressed(false);
        assertNull(fixture.editor.getShownFile());
        assertEquals(-1, fixture.editor.getInterface().getPicker().getIndex());
    }

    /**
     * A file without edit format is reported and shows nothing.
     */
    @Test
    void testFileRefused()
    {
        fixture.objects.addObject(new ResourceKey("missing.json"), 9L, 2.0, 1.0, 1.0, 1.0);
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.click(fixture.screenX(2.0), fixture.screenY(1.0));

        assertNull(fixture.editor.getShownFile());
        assertEquals(1, fixture.editor.getRefusalCount());
    }
}
