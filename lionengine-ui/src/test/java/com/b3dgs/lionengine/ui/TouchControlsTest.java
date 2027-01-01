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
package com.b3dgs.lionengine.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.Image;
import com.b3dgs.lionengine.input.Action;
import com.b3dgs.lionengine.input.BindingsBuilder;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.SwipeDirection;
import com.b3dgs.lionengine.input.TouchAreas;
import com.b3dgs.lionengine.input.TouchSlide;
import com.b3dgs.lionengine.input.TouchStick;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests {@link TouchControls} on the recording backend: the rectangles, the labels, the images and the sticks of the
 * controls that are on, held or not (REQ-IN-020, ADR-0551).
 */
final class TouchControlsTest
{
    /** Layer of the shapes. */
    private static final int LAYER = 4;
    /** Bytes tolerated for the allocation measurement itself. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Digital action. */
    private static final Action JUMP = Action.digital(0, "jump");
    /** Analog action. */
    private static final Action MOVE = Action.analog(1, "move");
    /** Key of the image. */
    private static final ResourceKey ICON = new ResourceKey("ui/icon.png");

    /** Commands of a frame. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, 256);
    /** Input state. */
    private final InputState state = new InputState(new BindingsBuilder().bind(JUMP, Key.SPACE)
                                                                         .bind(MOVE, Key.RIGHT)
                                                                         .build());
    /** Its areas. */
    private final TouchAreas areas = state.getTouchAreas();
    /** Backend, cache and font. */
    private UiFixture fixture;
    /** Drawing under test. */
    private TouchControls controls;

    /**
     * Creates the fixture and the drawing.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        controls = new TouchControls(state, new UiTheme(fixture.getFont()).withScale(2), fixture.getBackend());
        areas.setEnabled(true);
    }

    /**
     * Releases everything.
     */
    @AfterEach
    void tearDown()
    {
        controls.close();
        fixture.close();
        assertEquals(0, fixture.getCache().size());
    }

    /**
     * Draws a frame, after a step.
     *
     * @return The recorded commands, in presentation order.
     */
    private List<RecordedCommand> draw()
    {
        state.advance();
        commands.clear();
        controls.render(commands, LAYER);
        fixture.getBackend().present(commands);
        return fixture.getBackend().getLastFrame();
    }

    /**
     * An area is a rectangle with its label at its center on the layer above, brighter while held; nothing is drawn of
     * one turned off.
     */
    @Test
    void testArea()
    {
        final int jump = areas.add(JUMP, 100.0, 50.0, 40.0, 30.0);
        assertEquals(1, draw().size());

        controls.setLabel(jump, "AB");
        List<RecordedCommand> frame = draw();
        assertEquals(3, frame.size());
        final RecordedCommand fill = frame.get(0);
        assertEquals(100.0F, fill.getX());
        assertEquals(50.0F, fill.getY());
        assertEquals(40.0F, fill.getScaleX());
        assertEquals(30.0F, fill.getScaleY());
        assertEquals(TouchControls.DEFAULT_COLOR, fill.getTint());
        assertEquals(LAYER, fill.getLayer());
        assertEquals(LAYER + 1, frame.get(1).getLayer());
        assertEquals(65.0F - UiFixture.GLYPH, frame.get(1).getY());
        assertEquals(120.0F - 2 * UiFixture.ADVANCE, frame.get(1).getX());

        state.setPointer(1, 110.0, 60.0, true);
        assertEquals(TouchControls.DEFAULT_HELD_COLOR, draw().get(0).getTint());
        controls.setColors(0x10203040, 0x50607080);
        assertEquals(0x50607080, draw().get(0).getTint());

        areas.setEnabled(jump, false);
        frame = draw();
        assertTrue(frame.isEmpty());
    }

    /**
     * An image takes the place of the label, at its center and at the scale of the theme.
     */
    @Test
    void testImage()
    {
        fixture.addImage(ICON, 10, 6);
        final Image image = fixture.getCache().load(ICON);
        final int first = areas.add(JUMP, 0.0, 0.0, 20.0, 20.0);
        controls.setLabel(first, "A");
        final int jump = areas.add(JUMP, 100.0, 50.0, 40.0, 30.0);
        controls.setLabel(jump, "B");
        controls.setImage(jump, image);
        final List<RecordedCommand> frame = draw();
        assertEquals(4, frame.size());
        final RecordedCommand icon = frame.get(3);
        assertEquals(image.getTexture(), icon.getTexture());
        assertEquals(110.0F, icon.getX());
        assertEquals(59.0F, icon.getY());
        assertEquals(2.0F, icon.getScaleX());
        assertEquals(LAYER + 1, icon.getLayer());

        controls.setImage(jump, null);
        assertEquals(4, draw().size());
        image.release();
    }

    /**
     * A fixed stick is always shown, a floating one while held only, with its knob where the finger is.
     */
    @Test
    void testStick()
    {
        final TouchStick stick = areas.addStick(MOVE, null, 0.0, 100.0, 40.0, 40.0);
        assertEquals(40 + 16, draw().size());

        stick.setFloating(true);
        assertTrue(draw().isEmpty());
        state.setPointer(1, 10.0, 110.0, true);
        state.advance();
        state.setPointer(1, 20.0, 110.0, true);
        final List<RecordedCommand> frame = draw();
        assertEquals(40 + 16, frame.size());
        assertEquals(TouchControls.DEFAULT_COLOR, frame.get(0).getTint());
        final RecordedCommand knob = frame.get(40 + 8);
        assertEquals(TouchControls.DEFAULT_HELD_COLOR, knob.getTint());
        assertEquals(20.0F, knob.getX() + knob.getScaleX() / 2.0F);

        stick.setEnabled(false);
        assertTrue(draw().isEmpty());
        stick.setEnabled(true);
        stick.setFloating(false);
        areas.setEnabled(false);
        assertTrue(draw().isEmpty());
    }

    /**
     * A floating stick whose place at rest is chosen is shown there before a finger holds it.
     */
    @Test
    void testStickAtRest()
    {
        final TouchStick stick = areas.addStick(MOVE, null, 0.0, 100.0, 40.0, 40.0);
        stick.setFloating(true);
        stick.setRest(30.0, 120.0);
        final List<RecordedCommand> frame = draw();
        assertEquals(40 + 16, frame.size());
        final RecordedCommand knob = frame.get(40 + 8);
        assertEquals(30.0F, knob.getX() + knob.getScaleX() / 2.0F);
    }

    /**
     * A slide is a disc with an arrow in each direction that acts, one of them brighter once the finger slid there.
     */
    @Test
    void testSlide()
    {
        final TouchSlide slide = areas.addSlide(JUMP, 100.0, 40.0, 40.0, 40.0);
        slide.setDistance(8.0);
        assertEquals(40, draw().size());

        slide.setAction(SwipeDirection.UP, MOVE);
        final int oneArrow = draw().size();
        assertTrue(oneArrow > 40);
        slide.setAction(SwipeDirection.LEFT, JUMP);
        slide.setAction(SwipeDirection.RIGHT, JUMP);
        slide.setAction(SwipeDirection.DOWN, JUMP);
        final int arrows = draw().size();
        assertTrue(arrows > oneArrow);

        state.setPointer(1, 120.0, 60.0, true);
        assertEquals(TouchControls.DEFAULT_HELD_COLOR, draw().get(0).getTint());
        state.setPointer(1, 120.0, 50.0, true);
        final List<RecordedCommand> slid = draw();
        assertEquals(TouchControls.DEFAULT_COLOR, slid.get(0).getTint());
        assertEquals(arrows + oneArrow - 40, slid.size());

        slide.setEnabled(false);
        assertTrue(draw().isEmpty());
    }

    /**
     * Wrong arguments are refused.
     */
    @Test
    void testArguments()
    {
        final UiTheme theme = new UiTheme(fixture.getFont());
        final TextureStore textures = fixture.getBackend();
        assertThrows(IllegalArgumentException.class, () -> new TouchControls(null, theme, textures));
        assertThrows(IllegalArgumentException.class, () -> new TouchControls(state, null, textures));
        assertThrows(IllegalArgumentException.class, () -> controls.setLabel(0, "A"));
        assertThrows(IllegalArgumentException.class, () -> controls.setImage(-1, null));
    }

    /**
     * A frame allocates nothing.
     */
    @Test
    void testAllocation()
    {
        controls.setLabel(areas.add(JUMP, 100.0, 50.0, 40.0, 30.0), "AB");
        areas.addStick(MOVE, null, 0.0, 100.0, 40.0, 40.0);
        areas.addSlide(JUMP, 100.0, 100.0, 40.0, 40.0).setAction(SwipeDirection.UP, JUMP);
        state.advance();
        final Runnable round = () ->
        {
            commands.clear();
            controls.render(commands, LAYER);
        };

        final long allocated = AllocationMeasure.steadyState(round, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
