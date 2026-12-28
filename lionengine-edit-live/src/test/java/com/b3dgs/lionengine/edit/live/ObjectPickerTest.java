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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.camera.CameraView;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.RenderCommand;
import com.b3dgs.lionengine.render.Shapes;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordingBackend;

/**
 * Tests of the selection of the in-game editor: a click and a tap select the entry under the pointer through the view
 * of the camera at zoom 1 and 2, the last listed entry first, an effect in its square of pixels, a press elsewhere
 * clears; the outline through the view; the entries of {@link LiveObjects} (ADR-0335 decision 3, ADR-0354,
 * REQ-EDIT-004).
 */
final class ObjectPickerTest
{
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
     * A click selects the crate under the pointer at zoom 1 and 2, listed after the file of every type whose box holds
     * it too; a click in the box of the file of every type only selects it; a click elsewhere clears.
     *
     * @param zoom The zoom.
     */
    @ParameterizedTest
    @ValueSource(doubles = {1.0, 2.0})
    void testClickSelects(double zoom)
    {
        fixture.zoom(zoom);
        fixture.open(LiveFrontEnd.MOUSE);

        assertTrue(fixture.click(fixture.screenX(2.25), fixture.screenY(1.25)));
        assertEquals(LiveTesting.CRATE, fixture.editor.getShownFile());

        assertTrue(fixture.click(fixture.screenX(2.75), fixture.screenY(1.75)));
        assertEquals(EditorFixture.ALL, fixture.editor.getShownFile());

        assertTrue(fixture.click(fixture.screenX(3.25), fixture.screenY(1.0)));
        assertNull(fixture.editor.getShownFile());
    }

    /**
     * A tap selects the crate and the dust at zoom 1 and 2; a tap elsewhere clears.
     *
     * @param zoom The zoom.
     */
    @ParameterizedTest
    @ValueSource(doubles = {1.0, 2.0})
    void testTapSelects(double zoom)
    {
        fixture.zoom(zoom);
        fixture.open(LiveFrontEnd.TOUCH);

        assertTrue(fixture.tap(fixture.screenX(1.75), fixture.screenY(0.75)));
        assertEquals(LiveTesting.CRATE, fixture.editor.getShownFile());

        final double half = LiveObjects.EFFECT_SIZE / 2.0;
        assertTrue(fixture.tap(fixture.screenX(5.0) + half, fixture.screenY(1.0) - half));
        assertEquals(LiveTesting.DUST, fixture.editor.getShownFile());

        assertTrue(fixture.tap(fixture.screenX(5.0) + half + 1.0, fixture.screenY(1.0)));
        assertNull(fixture.editor.getShownFile());
    }

    /**
     * Under a camera that is turned, a click selects the crate and the dust where the turned view shows them, and the
     * outline is drawn turned with the view, the interface staying upright (ADR-0557, REQ-CAM-012).
     */
    @Test
    void testTurned()
    {
        fixture.turn(90.0);
        fixture.open(LiveFrontEnd.MOUSE);
        final CameraView view = fixture.getView();

        assertTrue(fixture.click(view.toScreenX(2.25, 1.25), view.toScreenY(2.25, 1.25)));
        assertEquals(LiveTesting.CRATE, fixture.editor.getShownFile());
        assertTrue(fixture.click(view.toScreenX(5.0, 1.0), view.toScreenY(5.0, 1.0)));
        assertEquals(LiveTesting.DUST, fixture.editor.getShownFile());

        final CommandBuffer commands = new CommandBuffer(EditorFixture.FRAME_WIDTH, EditorFixture.FRAME_HEIGHT, 1024);
        fixture.editor.render(commands, view, 10);
        final RenderCommand command = new RenderCommand();
        int turned = 0;
        for (int i = 0; i < commands.size(); i++)
        {
            commands.readEntry(i, command);
            if (command.getViewportRotation() != 0.0)
            {
                turned++;
                assertEquals(90.0, command.getViewportRotation());
                assertEquals(view.toScreenX(5.0, 1.0), command.getPlacedX(), LiveObjects.EFFECT_SIZE);
                assertEquals(view.toScreenY(5.0, 1.0), command.getPlacedY(), LiveObjects.EFFECT_SIZE);
            }
        }
        assertTrue(turned > 0);
        assertTrue(turned < commands.size());
    }

    /**
     * The selection follows its entry moved by the game and listed again after a clear; the picker finds the entries
     * by the pointer.
     */
    @Test
    void testSelectionFollowsEntry()
    {
        fixture.open(LiveFrontEnd.MOUSE);
        fixture.click(fixture.screenX(2.0), fixture.screenY(1.0));
        final ObjectPicker picker = fixture.editor.getInterface().getPicker();

        assertEquals(1, picker.getIndex());
        fixture.objects.move(1, 4.0, 3.0);
        assertEquals(1, picker.getIndex());
        assertEquals(1, picker.pick(fixture.getView(), fixture.screenX(4.0), fixture.screenY(3.0)));

        fixture.objects.clear();
        assertEquals(-1, picker.getIndex());
        fixture.objects.addObject(LiveTesting.CRATE, EditorFixture.CRATE_ID, 1.0, 1.0, 1.0, 1.0);
        assertEquals(0, picker.getIndex());
        assertEquals(LiveTesting.CRATE, picker.getFile());
    }

    /**
     * The outline of an object is its box through the view, of an effect its square of pixels; nothing without
     * selection.
     */
    @Test
    void testOutline()
    {
        final LiveObjects objects = new LiveObjects();
        final ResourceKey file = new ResourceKey("objects/box.json");
        objects.addObject(file, 1L, 1.0, 1.0, 2.0, 1.0);
        objects.addEffect(file, 2L, 4.0, 0.0);
        final ObjectPicker picker = new ObjectPicker(objects);
        final CameraView view = EditorFixture.view(10.0, 0.0, 100.0);
        final RecordingBackend backend = new RecordingBackend();
        final CommandBuffer commands = new CommandBuffer(200, 200, 16);
        try (Shapes shapes = new Shapes(backend))
        {
            assertFalse(picker.draw(commands, shapes, view));
            assertEquals(0, commands.size());

            picker.select(view, 10.0, 90.0);
            assertTrue(picker.draw(commands, shapes, view));
            final int box = commands.size();
            assertTrue(box > 0);
            assertEquals(ObjectPicker.OUTLINE, shapes.getColor());
            final RenderCommand command = new RenderCommand();
            commands.readEntry(0, command);
            assertEquals(0.0, command.getX(), DELTA);
            assertEquals(85.0, command.getY(), DELTA);

            picker.select(view, 40.0 + LiveObjects.EFFECT_SIZE / 2.0, 100.0);
            assertTrue(picker.draw(commands, shapes, view));
            commands.readEntry(box, command);
            assertEquals(40.0 - LiveObjects.EFFECT_SIZE / 2.0, command.getX(), DELTA);
            assertEquals(100.0 - LiveObjects.EFFECT_SIZE / 2.0, command.getY(), DELTA);
        }
    }

    /**
     * The entries refuse a missing file, a position not finite, a size not positive, an index outside the list; they
     * grow past their capacity.
     */
    @Test
    void testObjects()
    {
        final LiveObjects objects = new LiveObjects();
        final ResourceKey file = new ResourceKey("objects/box.json");

        assertNull(objects.getTraits());
        assertThrows(IllegalArgumentException.class, () -> objects.addEffect(null, 0L, 0.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> objects.addEffect(file, 0L, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> objects.addObject(file, 0L, 0.0, 0.0, 0.0, 1.0));
        assertThrows(IllegalArgumentException.class,
                     () -> objects.addObject(file, 0L, 0.0, 0.0, 1.0, Double.POSITIVE_INFINITY));
        assertThrows(IndexOutOfBoundsException.class, () -> objects.getFile(0));
        for (int i = 0; i < 40; i++)
        {
            assertEquals(i, objects.addObject(file, i, i, 0.0, 1.0, 2.0));
        }
        assertEquals(40, objects.getCount());
        assertEquals(39L, objects.getId(39));
        assertEquals(39.0, objects.getX(39));
        assertEquals(0.0, objects.getY(39));
        assertEquals(1.0, objects.getWidth(39));
        assertEquals(2.0, objects.getHeight(39));
        assertFalse(objects.isEffect(39));
        assertThrows(IllegalArgumentException.class, () -> objects.move(0, 0.0, Double.NaN));
        assertThrows(IndexOutOfBoundsException.class, () -> objects.move(40, 0.0, 0.0));
        objects.clear();
        assertEquals(0, objects.getCount());
    }
}
