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
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.graphics.ParticleEmitter;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Stepper;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Tests of the nested rows of the inspector on a particle file: the items of a range edited by their stepper and
 * written at their pointer, the emitter given the new value by the reloader; the rows past the frame on the pages
 * opened by {@value PageBuilder#MORE}; on touch, the members of the {@code basic} ranges and list (ADR-0354,
 * REQ-EDIT-004).
 */
final class NestedRowsTest
{
    /** Horizontal position inside the left half of a widget of the panel. */
    private static final double LEFT_HALF = 40.0;
    /** Horizontal position over the {@code +} part of a stepper of the panel. */
    private static final double PLUS = LiveEditor.PANEL_WIDTH - 4.0;
    /** Row of {@code speed.min} with a mouse. */
    private static final int SPEED_MIN = 7;
    /** Row of the button of the next rows with a mouse. */
    private static final int MORE = 17;
    /** Capacity of the emitter. */
    private static final int CAPACITY = 16;
    /** Tolerance of the reals. */
    private static final double DELTA = 1.0E-9;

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
     * Closes the editor.
     */
    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    /**
     * Selects the dust with a mouse.
     */
    private void selectDust()
    {
        fixture.click(fixture.screenX(5.0), fixture.screenY(1.0));
        assertEquals(LiveTesting.DUST, fixture.editor.getShownFile());
    }

    /**
     * The {@code +} of {@code speed.min} writes the minimum of the range at {@code /speed/0}, its maximum kept; the
     * reloader gives the emitter the new speed; undo brings the file and the stepper back.
     */
    @Test
    void testRangeItemReloaded()
    {
        final ParticleReloader reloader = new ParticleReloader(new Resources(fixture.files));
        fixture.editor.register(ParticleLoader.FORMAT, reloader);
        final ParticleLoader loader = new ParticleLoader(new Resources(fixture.files));
        try (ParticleEmitter emitter = new ParticleEmitter(loader.load(LiveTesting.DUST),
                                                           CAPACITY,
                                                           new RandomSource(1L),
                                                           fixture.backend))
        {
            reloader.add(LiveTesting.DUST, emitter);
            fixture.open(LiveFrontEnd.MOUSE);
            selectDust();
            final Stepper min = assertInstanceOf(Stepper.class, fixture.widgets().get(SPEED_MIN));
            assertEquals("speed.min", min.getLabel().toString());
            assertEquals("0.5", min.getValueText().toString());

            fixture.click(PLUS, EditorFixture.row(SPEED_MIN));
            fixture.deliver();

            final JsonArray speed = fixture.member(LiveTesting.DUST, "speed").asArray();
            assertEquals(0.6, speed.get(0).asDouble(), DELTA);
            assertEquals(1.5, speed.get(1).asDouble(), DELTA);
            assertEquals(0.6, emitter.getDefinition().getSpeed().min(), DELTA);
            assertEquals(1.5, emitter.getDefinition().getSpeed().max(), DELTA);
            assertEquals(0, fixture.editor.getRefusalCount());
            assertTrue(fixture.editor.postUndo(LiveTesting.DUST));
            fixture.deliver();
            assertEquals(0.5, emitter.getDefinition().getSpeed().min(), DELTA);
            assertEquals("0.5", min.getValueText().toString());
        }
    }

    /**
     * With a mouse, the page of the particle file holds as many rows as the frame does, the last one opening the
     * next rows, whose page starts with a back button and ends the same way while rows remain; a member of a group not
     * written shows its default.
     */
    @Test
    void testPages()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        selectDust();
        final List<Widget> first = fixture.widgets();

        assertEquals(MORE + 1, first.size());
        assertEquals("area.shape", first.get(2).getLabel().toString());
        assertEquals("POINT", first.get(2).getValueText().toString());
        assertEquals("gravity.1", first.get(12).getLabel().toString());
        assertEquals(PageBuilder.MORE, assertInstanceOf(Button.class, first.get(MORE)).getLabel().toString());

        fixture.click(LEFT_HALF, EditorFixture.row(MORE));
        final List<Widget> next = fixture.widgets();
        assertEquals(PageBuilder.BACK, next.get(0).getLabel().toString());
        assertEquals("ground.friction", next.get(1).getLabel().toString());
        assertEquals("size.end.max", next.get(5).getLabel().toString());
        assertEquals("color.start", assertInstanceOf(Label.class, next.get(6)).getLabel().toString());
        assertEquals(PageBuilder.MORE, assertInstanceOf(Button.class, next.get(MORE)).getLabel().toString());

        fixture.click(LEFT_HALF, EditorFixture.row(MORE));
        final List<Widget> last = fixture.widgets();
        assertEquals(PageBuilder.BACK, last.get(0).getLabel().toString());
        assertEquals("blend", last.get(last.size() - 1).getLabel().toString());

        fixture.click(LEFT_HALF, EditorFixture.row(0));
        assertEquals(next, fixture.widgets());
        fixture.click(LEFT_HALF, EditorFixture.row(0));
        assertEquals(first, fixture.widgets());
        assertEquals(LiveTesting.DUST, fixture.editor.getShownFile());
    }

    /**
     * On touch, the page lists the members of the {@code basic} ranges and list, the rows past the frame on the page
     * opened by the last row.
     */
    @Test
    void testTouchBasicMembers()
    {
        fixture.open(LiveFrontEnd.TOUCH);
        fixture.tap(fixture.screenX(5.0), fixture.screenY(1.0));
        final String[] ids =
        {
            "rate", "speed.min", "speed.max", "life.min", "life.max", "gravity.0"
        };
        final List<Widget> first = fixture.widgets();

        assertEquals(ids.length + 2, first.size());
        for (int i = 0; i < ids.length; i++)
        {
            assertEquals(LiveTesting.DUST.path() + "/" + ids[i], first.get(i + 1).getId());
        }
        fixture.tap(LEFT_HALF, touchRow(ids.length + 1));
        final List<Widget> next = fixture.widgets();
        assertEquals(3, next.size());
        assertEquals("gravity.1", next.get(1).getLabel().toString());
        assertEquals("drag", next.get(2).getLabel().toString());
        assertFalse(fixture.editor.getDocument(LiveTesting.DUST).canUndo());
    }

    /**
     * An update and a frame of the interface showing the nested rows allocate nothing while nothing changes.
     */
    @Test
    void testNoAllocation()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        selectDust();
        fixture.input.setPointer(LEFT_HALF, EditorFixture.row(SPEED_MIN), true, true);

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            fixture.update();
            fixture.commands.clear();
            fixture.editor.render(fixture.commands, fixture.getView(), 0);
        }, 1L);

        assertEquals(0L, allocated);
        assertEquals(LiveTesting.DUST, fixture.editor.getShownFile());
    }
}
