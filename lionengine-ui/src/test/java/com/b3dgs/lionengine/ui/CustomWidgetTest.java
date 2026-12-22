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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.graphics.TextAlign;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of {@link CustomWidget} and {@link WidgetCanvas}: a widget of a game driven and drawn by a screen as those of
 * the module (KIT-4, ADR-0467).
 */
final class CustomWidgetTest
{
    /** Duration of a step. */
    private static final double STEP = 0.1;
    /** Layer of the fills. */
    private static final int LAYER = 5;
    /** Width of the widgets. */
    private static final int WIDTH = 60;
    /** Height of the widgets. */
    private static final int HEIGHT = 10;
    /** Color of the bar. */
    private static final int BAR = 0xFF112233;
    /** Tint of the icon. */
    private static final int TINT = 0xFF445566;
    /** Key of the image of the icon. */
    private static final ResourceKey SHEET = new ResourceKey("ui/icon.png");
    /** Frames of a round of the allocation test. */
    private static final int FRAMES = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per frame. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * A bar of ten units with an icon, set by the pointer and the directions.
     */
    private static final class Bar extends CustomWidget
    {
        /** The calls of the pointer. */
        private final List<Boolean> presses = new ArrayList<>();
        /** The icon, {@code null} for none. */
        private final Icon icon;
        /** The value. */
        private int value;

        /**
         * Creates the bar.
         *
         * @param icon The icon, {@code null} for none.
         */
        Bar(Icon icon)
        {
            super("bar", "BAR");

            this.icon = icon;
        }

        /**
         * Sets the value.
         *
         * @param next The value.
         * @return {@code true} if it changed.
         */
        private boolean set(int next)
        {
            final boolean changed = next != value;
            value = next;
            return changed;
        }

        @Override
        protected void onActivate()
        {
            value = 0;
            tellChanged();
        }

        @Override
        protected boolean onShift(Direction direction, boolean pressed)
        {
            final int delta = direction == Direction.RIGHT ? 1 : -1;
            return set(Math.clamp(value + delta, 0, 10));
        }

        @Override
        protected boolean onDrag(double px, double py, boolean pressed)
        {
            presses.add(Boolean.valueOf(pressed));
            return set((int) (px - getX()) * 10 / getWidth());
        }

        @Override
        protected void prepare(WidgetCanvas canvas)
        {
            if (icon != null)
            {
                canvas.acquire(icon);
            }
        }

        @Override
        protected void draw(WidgetCanvas canvas, WidgetState state)
        {
            canvas.fill(getX(), getY(), getWidth() * value / 10, getHeight(), BAR);
            canvas.fill(getX(), getY(), getWidth(), getHeight(), UiTheme.NO_FILL);
            if (icon != null)
            {
                canvas.drawIcon(icon, getX() + 1, getY() + 2, TINT);
            }
            final int center = getX() + getWidth() / 2;
            canvas.drawText("A", center, canvas.getTextTop(getY(), getHeight()), TextAlign.CENTER, BAR);
        }
    }

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The screen. */
    private UiScreen screen;
    /** The listener. */
    private Recorder listener;
    /** The input, reused. */
    private UiInput input;
    /** The page. */
    private Page page;
    /** The commands of a frame. */
    private CommandBuffer commands;

    /**
     * Creates the screen, its listener and an empty page.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        fixture.addImage(SHEET, 8, 8);
        screen = fixture.createScreen();
        listener = new Recorder();
        screen.setListener(listener);
        input = new UiInput();
        page = new Page(screen);
        commands = new CommandBuffer(320, 180, 64);
    }

    /**
     * Closes the screen and releases the font: every image is released.
     */
    @AfterEach
    void tearDown()
    {
        screen.close();
        fixture.close();
        assertEquals(0, fixture.getCache().size());
    }

    /**
     * Adds a widget to the page and opens it.
     *
     * @param widget The widget.
     */
    private void open(Widget widget)
    {
        page.add(widget);
        page.column(10, 20, WIDTH, HEIGHT, 0);
        screen.open(page);
    }

    /**
     * Draws a frame and records it.
     *
     * @return The recorded commands, in presentation order.
     */
    private List<RecordedCommand> draw()
    {
        commands.clear();
        screen.render(commands, LAYER);
        fixture.getBackend().present(commands);
        return fixture.getBackend().getLastFrame();
    }

    /**
     * Holds a direction for a step, then releases it for one.
     *
     * @param direction The direction.
     */
    private void press(Direction direction)
    {
        input.setHeld(direction, true);
        screen.update(input, STEP);
        input.setHeld(direction, false);
        screen.update(input, STEP);
    }

    /**
     * The directions across the axis and {@code confirm} reach the widget, which tells its changes to the listener.
     */
    @Test
    void testKeys()
    {
        final Bar bar = new Bar(null);
        open(bar);

        assertSame(bar, page.getFocus());
        press(Direction.RIGHT);
        press(Direction.RIGHT);
        press(Direction.LEFT);
        assertEquals(1, bar.value);
        press(Direction.LEFT);
        press(Direction.LEFT);
        assertEquals(List.of("changed:bar", "changed:bar", "changed:bar", "changed:bar"), listener.take());
        input.setConfirmPressed(true);
        screen.update(input, STEP);
        assertEquals(List.of("changed:bar"), listener.take());
    }

    /**
     * The pointer that presses the widget is followed from the press to the release, the first call marked.
     */
    @Test
    void testPointer()
    {
        final Bar bar = new Bar(null);
        open(bar);

        input.setPointer(40.0, 25.0, true, false);
        input.setPrimary(true, true, false);
        screen.update(input, STEP);
        assertEquals(5, bar.value);
        input.setPointer(64.0, 100.0, true, false);
        input.setPrimary(false, true, false);
        screen.update(input, STEP);
        assertEquals(9, bar.value);
        input.setPrimary(false, false, true);
        screen.update(input, STEP);
        assertEquals(List.of(Boolean.TRUE, Boolean.FALSE, Boolean.FALSE), bar.presses);
        assertEquals(List.of("changed:bar", "changed:bar"), listener.take());
    }

    /**
     * The canvas draws the fill of the state, then what the widget asks: fills and icons on the layer of the fills,
     * texts above; a fill without color or size draws nothing.
     */
    @Test
    void testDraw()
    {
        final Bar bar = new Bar(new Icon(SHEET, 2, 3, 4, 5));
        open(bar);
        final int acquired = fixture.getCache().size();

        List<RecordedCommand> frame = draw();
        assertEquals(acquired, fixture.getCache().size());
        assertEquals(3, frame.size());
        bar.value = 5;
        frame = draw();
        assertEquals(4, frame.size());
        assertEquals(LAYER, frame.get(1).getLayer());
        assertEquals(BAR, frame.get(1).getTint());
        assertEquals(30.0F, frame.get(1).getScaleX());
        final RecordedCommand icon = frame.get(2);
        assertEquals(TINT, icon.getTint());
        assertEquals(LAYER, icon.getLayer());
        assertEquals(11.0F, icon.getX());
        assertEquals(22.0F, icon.getY());
        assertEquals(LAYER + 1, frame.get(3).getLayer());
        assertEquals(21.0F, frame.get(3).getY());
    }

    /**
     * A page whose widget misses its image does not open, and no frame reads a file.
     */
    @Test
    void testMissingImage()
    {
        final Bar bar = new Bar(new Icon(new ResourceKey("ui/missing.png"), 0, 0, 4, 4));
        page.add(bar);

        assertThrows(ResourceException.class, () -> screen.open(page));
        assertNull(screen.getPage());
        assertEquals(List.of(), draw());
    }

    /**
     * By default a widget takes the focus, is activated as a button, ignores the other gestures and draws its label and
     * its value text; one that takes no focus is not pressed; its page is needed to tell the listener.
     */
    @Test
    void testDefaults()
    {
        final CustomWidget plain = new CustomWidget("plain", "AB")
        {
            // Everything by default
        };
        final CustomWidget passive = new CustomWidget("passive", "")
        {
            @Override
            protected boolean canFocus()
            {
                return false;
            }
        };
        assertThrows(IllegalStateException.class, plain::tellActivated);
        plain.setValueText("C");
        page.add(plain);
        open(passive);
        assertTrue(plain.isFocusable());
        assertFalse(passive.isFocusable());

        press(Direction.RIGHT);
        input.setPointer(20.0, 25.0, true, false);
        input.setPrimary(true, false, true);
        screen.update(input, STEP);
        input.setPointer(20.0, 35.0, true, false);
        screen.update(input, STEP);
        assertEquals(List.of("activated:plain"), listener.take());
        assertEquals(3, draw().size());
    }

    /**
     * Updating and drawing a widget of a game allocate nothing.
     */
    @Test
    void testAllocatesNothing()
    {
        final Bar bar = new Bar(new Icon(SHEET, 0, 0, 8, 8));
        open(bar);
        bar.value = 3;

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < FRAMES; i++)
            {
                input.setHeld(Direction.RIGHT, i % 2 == 0);
                screen.update(input, STEP);
                commands.clear();
                screen.render(commands, LAYER);
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
