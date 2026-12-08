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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of the tooltips of {@link UiScreen}: shown under a hovering mouse after the delay and not before, hidden on
 * leaving, on a press and on a change of the top page, for a disabled widget and a label too; shown by the long press
 * of a finger, whose release then activates nothing, a move of 5 pixels cancelling it and of 4 not; the box, its lines,
 * its colors and layers, kept in the bounds at the four edges, drawn with the tooltip image of the theme; the refusals;
 * no allocation per update and frame with a tooltip shown (REQ-UI-007, ADR-0272 decision 10, ADR-0276).
 *
 * <p>
 * The font of {@link UiFixture} has glyphs 8 pixels high advancing 6 pixels; the padding is 2. The text
 * {@code MOVE\nGO THERE} has two lines, the widest 48 pixels: its box is 52 by 20 pixels. The widgets are 40 by 20
 * pixels: {@code move} at {@code (100, 100)}, {@code stop} at {@code (150, 100)}, both with empty labels, so that a
 * frame holds only their fills and the tooltip.
 * </p>
 */
final class WidgetTooltipTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps of the default delay of 0.5 s. */
    private static final int DELAY_STEPS = 30;
    /** Layer of the fills. */
    private static final int LAYER = 6;
    /** Width of the frame, the tooltip bounds. */
    private static final int WIDTH = 320;
    /** Height of the frame, the tooltip bounds. */
    private static final int HEIGHT = 180;
    /** Left edge of the move widget. */
    private static final int MOVE_X = 100;
    /** Left edge of the stop widget. */
    private static final int STOP_X = 150;
    /** Top edge of the widgets. */
    private static final int TOP = 100;
    /** Width of a widget. */
    private static final int SIZE_X = 40;
    /** Height of a widget. */
    private static final int SIZE_Y = 20;
    /** The tooltip of the move widget. */
    private static final String MOVE_TIP = "MOVE\nGO THERE";
    /** Width of the box of the move tooltip. */
    private static final int BOX_WIDTH = 52;
    /** Height of the box of the move tooltip. */
    private static final int BOX_HEIGHT = 20;
    /** Glyphs of the move tooltip: its characters but the space and the line break. */
    private static final int GLYPHS = "MOVEGOTHERE".length();
    /** Updates and frames of a round of the allocation test. */
    private static final int STEPS = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /**
     * Returns the commands of a layer.
     *
     * @param frame The recorded frame.
     * @param layer The layer.
     * @return The commands of that layer, in presentation order.
     */
    private static List<RecordedCommand> layer(List<RecordedCommand> frame, int layer)
    {
        final List<RecordedCommand> found = new ArrayList<>();
        for (final RecordedCommand command : frame)
        {
            if (command.getLayer() == layer)
            {
                found.add(command);
            }
        }
        return found;
    }

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The screen. */
    private UiScreen screen;
    /** The listener. */
    private Recorder recorder;
    /** The input. */
    private UiInput input;
    /** The page. */
    private Page page;
    /** The move button, with a tooltip of two lines. */
    private Button move;
    /** The stop button, with a tooltip of one line. */
    private Button stop;
    /** The commands of a frame. */
    private CommandBuffer commands;

    /**
     * Creates a screen with two buttons and their tooltips, bounded by the frame.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        screen = fixture.createScreen();
        screen.setTooltipBounds(0, 0, WIDTH, HEIGHT);
        recorder = new Recorder();
        screen.setListener(recorder);
        input = new UiInput();
        page = new Page(screen);
        move = new Button("move", "");
        move.setTooltip(MOVE_TIP);
        page.add(move);
        stop = new Button("stop", "");
        stop.setTooltip("STOP");
        page.add(stop);
        move.setBounds(MOVE_X, TOP, SIZE_X, SIZE_Y);
        stop.setBounds(STOP_X, TOP, SIZE_X, SIZE_Y);
        screen.open(page);
        commands = new CommandBuffer(WIDTH, HEIGHT, 64);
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
     * Plays steps with the input as it is.
     *
     * @param count The number of steps.
     * @return The flag of the last update.
     */
    private boolean steps(int count)
    {
        boolean taken = false;
        for (int i = 0; i < count; i++)
        {
            taken = screen.update(input, STEP);
        }
        return taken;
    }

    /**
     * Moves a hovering mouse and plays one step.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private void hover(double x, double y)
    {
        input.setPointer(x, y, true, true);
        screen.update(input, STEP);
    }

    /**
     * Puts a finger down and plays one step.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private void touch(double x, double y)
    {
        input.setPointer(x, y, true, false);
        input.setPrimary(true, true, false);
        screen.update(input, STEP);
        input.setPrimary(false, true, false);
    }

    /**
     * Lifts the finger and plays one step.
     *
     * @return The flag of the update.
     */
    private boolean lift()
    {
        input.setPrimary(false, false, true);
        final boolean taken = screen.update(input, STEP);
        input.setPrimary(false, false, false);
        input.setPointer(0.0, 0.0, false, false);
        return taken;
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
     * A hovering mouse shows the tooltip of the widget it entered once it stayed the delay over it, the steps after the
     * step it entered summed, and not one step before; moving over the same widget does not start again.
     */
    @Test
    void testMouseDelay()
    {
        hover(MOVE_X + 5.0, TOP + 5.0);
        steps(DELAY_STEPS - 2);
        hover(MOVE_X + 30.0, TOP + 15.0);
        assertNull(screen.getTooltipWidget());
        assertTrue(layer(draw(), LAYER + 2).isEmpty());

        steps(1);
        assertSame(move, screen.getTooltipWidget());
        assertEquals(List.of(), recorder.take());
        assertEquals(1, layer(draw(), LAYER + 2).size());

        screen.setTooltipDelay(1.0);
        assertEquals(1.0, screen.getTooltipDelay());
        hover(STOP_X + 5.0, TOP + 5.0);
        steps(2 * DELAY_STEPS - 1);
        assertNull(screen.getTooltipWidget());
        steps(1);
        assertSame(stop, screen.getTooltipWidget());
    }

    /**
     * Leaving the widget hides the tooltip, and entering it again starts the delay again; leaving the frame hides it.
     */
    @Test
    void testMouseLeave()
    {
        hover(MOVE_X + 5.0, TOP + 5.0);
        steps(DELAY_STEPS);
        assertSame(move, screen.getTooltipWidget());

        hover(MOVE_X + 45.0, TOP + 5.0);
        assertNull(screen.getTooltipWidget());
        hover(MOVE_X + 5.0, TOP + 5.0);
        steps(DELAY_STEPS - 1);
        assertNull(screen.getTooltipWidget());
        steps(1);
        assertSame(move, screen.getTooltipWidget());

        input.setPointer(MOVE_X + 5.0, TOP + 5.0, false, true);
        steps(1);
        assertNull(screen.getTooltipWidget());
    }

    /**
     * A press hides the tooltip, and it stays hidden while the pointer stays over the widget, until it leaves and
     * enters again.
     */
    @Test
    void testMousePress()
    {
        hover(MOVE_X + 5.0, TOP + 5.0);
        steps(DELAY_STEPS);
        assertSame(move, screen.getTooltipWidget());

        input.setPrimary(true, true, false);
        steps(1);
        assertNull(screen.getTooltipWidget());
        input.setPrimary(false, false, true);
        steps(1);
        input.setPrimary(false, false, false);
        assertEquals(List.of("activated:move"), recorder.take());
        steps(2 * DELAY_STEPS);
        assertNull(screen.getTooltipWidget());

        hover(STOP_X + 5.0, TOP + 5.0);
        hover(MOVE_X + 5.0, TOP + 5.0);
        steps(DELAY_STEPS);
        assertSame(move, screen.getTooltipWidget());
    }

    /**
     * A change of the top page hides the tooltip, as does its widget hidden; the pointer resting over a widget of the
     * new page starts the delay for it.
     */
    @Test
    void testPageChangeAndHidden()
    {
        final Page other = new Page(screen);
        final Button over = new Button("over", "");
        over.setTooltip("OTHER");
        other.add(over);
        over.setBounds(MOVE_X, TOP, SIZE_X, SIZE_Y);
        hover(MOVE_X + 5.0, TOP + 5.0);
        steps(DELAY_STEPS);
        assertSame(move, screen.getTooltipWidget());

        screen.open(other);
        steps(1);
        assertNull(screen.getTooltipWidget());
        assertTrue(layer(draw(), LAYER + 2).isEmpty());
        steps(DELAY_STEPS);
        assertSame(over, screen.getTooltipWidget());

        screen.closePage();
        steps(DELAY_STEPS + 1);
        assertSame(move, screen.getTooltipWidget());
        move.setVisible(false);
        assertTrue(layer(draw(), LAYER + 2).isEmpty());
        steps(1);
        assertNull(screen.getTooltipWidget());
    }

    /**
     * A disabled widget and a label show their tooltip under a mouse, a disabled command telling why; a widget without
     * tooltip shows none, until it is given one.
     */
    @Test
    void testDisabledLabelAndNoText()
    {
        stop.setEnabled(false);
        hover(STOP_X + 5.0, TOP + 5.0);
        steps(DELAY_STEPS);
        assertSame(stop, screen.getTooltipWidget());

        final Label label = new Label("label", "");
        label.setTooltip("GOLD");
        page.add(label);
        label.setBounds(0, 0, SIZE_X, SIZE_Y);
        hover(5.0, 5.0);
        steps(DELAY_STEPS);
        assertSame(label, screen.getTooltipWidget());

        label.setTooltip("");
        steps(1);
        assertNull(screen.getTooltipWidget());
        label.setTooltip("WOOD");
        steps(1);
        assertSame(label, screen.getTooltipWidget());
        assertEquals(List.of(), recorder.take());
    }

    /**
     * A finger held still the delay on a widget shows its tooltip until the release, which activates nothing; the
     * gesture stays the screen's.
     */
    @Test
    void testFingerLongPress()
    {
        touch(MOVE_X + 5.0, TOP + 5.0);
        steps(DELAY_STEPS - 1);
        assertNull(screen.getTooltipWidget());
        assertSame(move, screen.getCaptured());
        assertTrue(steps(1));
        assertSame(move, screen.getTooltipWidget());
        assertNull(screen.getCaptured());
        assertEquals(1, layer(draw(), LAYER + 2).size());
        assertTrue(steps(DELAY_STEPS));
        assertSame(move, screen.getTooltipWidget());

        assertTrue(lift());
        assertNull(screen.getTooltipWidget());
        assertEquals(List.of(), recorder.take());

        touch(MOVE_X + 5.0, TOP + 5.0);
        assertTrue(lift());
        assertEquals(List.of("activated:move"), recorder.take());
        assertNull(screen.getTooltipWidget());
    }

    /**
     * A finger that moves more than 4 pixels from its press on an axis shows no tooltip for the rest of the press,
     * whose release activates as before; a move of 4 pixels still shows it.
     */
    @Test
    void testFingerMove()
    {
        touch(MOVE_X + 5.0, TOP + 5.0);
        input.setPointer(MOVE_X + 9.0, TOP + 9.0, true, false);
        steps(DELAY_STEPS);
        assertSame(move, screen.getTooltipWidget());
        lift();
        assertEquals(List.of(), recorder.take());

        touch(MOVE_X + 5.0, TOP + 5.0);
        input.setPointer(MOVE_X + 10.0, TOP + 5.0, true, false);
        steps(1);
        input.setPointer(MOVE_X + 5.0, TOP + 5.0, true, false);
        steps(2 * DELAY_STEPS);
        assertNull(screen.getTooltipWidget());
        lift();
        assertEquals(List.of("activated:move"), recorder.take());

        touch(STOP_X + 5.0, TOP + 5.0);
        input.setPointer(STOP_X + 5.0, TOP + 10.0, true, false);
        steps(2 * DELAY_STEPS);
        assertNull(screen.getTooltipWidget());
        lift();
        assertEquals(List.of("activated:stop"), recorder.take());
    }

    /**
     * A finger held on a disabled widget shows its tooltip too; a finger held beside the widgets shows nothing.
     */
    @Test
    void testFingerDisabledAndBeside()
    {
        stop.setEnabled(false);
        touch(STOP_X + 5.0, TOP + 5.0);
        steps(DELAY_STEPS);
        assertSame(stop, screen.getTooltipWidget());
        lift();

        touch(5.0, 5.0);
        steps(DELAY_STEPS);
        assertNull(screen.getTooltipWidget());
        lift();
        assertEquals(List.of(), recorder.take());
    }

    /**
     * The box: above the widget, its left edge at the widget's, as wide as the widest line plus the padding on each
     * side and as high as the lines plus the padding, filled with the tooltip color on {@code layer + 2}; the lines in
     * the normal text color on {@code layer + 3}, one under the other inside the padding.
     */
    @Test
    void testBox()
    {
        hover(MOVE_X + 5.0, TOP + 5.0);
        steps(DELAY_STEPS);
        final int fontLayer = fixture.getFont().getLayer();
        final List<RecordedCommand> frame = draw();

        final List<RecordedCommand> box = layer(frame, LAYER + 2);
        assertEquals(1, box.size());
        assertEquals((float) MOVE_X, box.get(0).getX());
        assertEquals((float) (TOP - BOX_HEIGHT), box.get(0).getY());
        assertEquals((float) BOX_WIDTH, box.get(0).getScaleX());
        assertEquals((float) BOX_HEIGHT, box.get(0).getScaleY());
        assertEquals(UiTheme.DEFAULT_TOOLTIP_COLOR, box.get(0).getTint());

        final List<RecordedCommand> text = layer(frame, LAYER + 3);
        assertEquals(GLYPHS, text.size());
        assertEquals(MOVE_X + 2.0F, text.get(0).getX());
        assertEquals(TOP - BOX_HEIGHT + 2.0F, text.get(0).getY());
        assertEquals(MOVE_X + 2.0F, text.get(4).getX());
        assertEquals(TOP - BOX_HEIGHT + 10.0F, text.get(4).getY());
        for (final RecordedCommand glyph : text)
        {
            assertEquals(UiTheme.DEFAULT_TEXT_NORMAL, glyph.getTint());
        }
        assertEquals(fontLayer, fixture.getFont().getLayer());
    }

    /**
     * The box kept inside the bounds at each edge: moved left at the right edge, below the widget at the top edge,
     * moved up at the bottom edge when there is no room below either, and at the left edge of bounds narrower than the
     * box.
     */
    @Test
    void testBounds()
    {
        hover(MOVE_X + 5.0, TOP + 5.0);
        steps(DELAY_STEPS);

        screen.setTooltipBounds(0, 0, 130, HEIGHT);
        RecordedCommand box = layer(draw(), LAYER + 2).get(0);
        assertEquals(130.0F - BOX_WIDTH, box.getX());
        assertEquals((float) (TOP - BOX_HEIGHT), box.getY());

        screen.setTooltipBounds(0, 90, WIDTH, HEIGHT);
        box = layer(draw(), LAYER + 2).get(0);
        assertEquals((float) MOVE_X, box.getX());
        assertEquals((float) (TOP + SIZE_Y), box.getY());

        screen.setTooltipBounds(0, 90, WIDTH, 45);
        box = layer(draw(), LAYER + 2).get(0);
        assertEquals(135.0F - BOX_HEIGHT, box.getY());

        screen.setTooltipBounds(110, 95, 30, 10);
        box = layer(draw(), LAYER + 2).get(0);
        assertEquals(110.0F, box.getX());
        assertEquals(95.0F, box.getY());

        screen.setTooltipBounds(0, 0, Integer.MAX_VALUE, Integer.MAX_VALUE);
        box = layer(draw(), LAYER + 2).get(0);
        assertEquals((float) MOVE_X, box.getX());
        assertEquals((float) (TOP - BOX_HEIGHT), box.getY());
    }

    /**
     * The tooltip image of the theme is drawn in place of the fill, acquired with the screen and released at its
     * close; a tooltip color of {@link UiTheme#NO_FILL} draws no box, the text still drawn.
     */
    @Test
    void testImageAndNoFill()
    {
        final ResourceKey key = new ResourceKey("ui/tooltip.png");
        fixture.addImage(key, 4, 4);
        final UiTheme theme = new UiTheme(fixture.getFont()).withTooltipImage(new NineSlice(key, 0, 0, 0, 0));
        try (UiScreen imaged = new UiScreen(theme, fixture.getCache(), fixture.getBackend()))
        {
            assertEquals(2, fixture.getCache().size());
            final Page single = new Page(imaged);
            final Button button = new Button("single", "");
            button.setTooltip("STOP");
            single.add(button);
            button.setBounds(MOVE_X, TOP, SIZE_X, SIZE_Y);
            imaged.open(single);
            input.setPointer(MOVE_X + 5.0, TOP + 5.0, true, true);
            for (int i = 0; i <= DELAY_STEPS; i++)
            {
                imaged.update(input, STEP);
            }
            commands.clear();
            imaged.render(commands, LAYER);
            fixture.getBackend().present(commands);
            final List<RecordedCommand> box = layer(fixture.getBackend().getLastFrame(), LAYER + 2);
            assertEquals(1, box.size());
            assertEquals(0, box.get(0).getSourceX());
            assertEquals(4, box.get(0).getSourceWidth());
            assertEquals(28.0F / 4.0F, box.get(0).getScaleX());
            assertEquals(12.0F / 4.0F, box.get(0).getScaleY());
        }
        assertEquals(1, fixture.getCache().size());

        try (UiScreen plain = new UiScreen(new UiTheme(fixture.getFont()).withTooltipColor(UiTheme.NO_FILL),
                                           fixture.getCache(),
                                           fixture.getBackend()))
        {
            final Page single = new Page(plain);
            final Button button = new Button("plain", "");
            button.setTooltip("STOP");
            single.add(button);
            button.setBounds(MOVE_X, TOP, SIZE_X, SIZE_Y);
            plain.open(single);
            input.setPointer(MOVE_X + 5.0, TOP + 5.0, true, true);
            for (int i = 0; i <= DELAY_STEPS; i++)
            {
                plain.update(input, STEP);
            }
            commands.clear();
            plain.render(commands, LAYER);
            fixture.getBackend().present(commands);
            final List<RecordedCommand> frame = fixture.getBackend().getLastFrame();
            assertTrue(layer(frame, LAYER + 2).isEmpty());
            assertEquals("STOP".length(), layer(frame, LAYER + 3).size());
        }
    }

    /**
     * The delay and the bounds refused: a delay not finite or not positive, a size below 1, nothing changed; a
     * {@code null} tooltip; the setters after the close.
     */
    @Test
    void testRefused()
    {
        assertEquals(UiScreen.DEFAULT_TOOLTIP_DELAY, screen.getTooltipDelay());
        assertThrows(IllegalArgumentException.class, () -> screen.setTooltipDelay(0.0));
        assertThrows(IllegalArgumentException.class, () -> screen.setTooltipDelay(-1.0));
        assertThrows(IllegalArgumentException.class, () -> screen.setTooltipDelay(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> screen.setTooltipDelay(Double.POSITIVE_INFINITY));
        assertEquals(UiScreen.DEFAULT_TOOLTIP_DELAY, screen.getTooltipDelay());
        assertThrows(IllegalArgumentException.class, () -> screen.setTooltipBounds(0, 0, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> screen.setTooltipBounds(0, 0, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> move.setTooltip(null));
        assertEquals(MOVE_TIP, move.getTooltip());
        assertEquals("", new Button("new", "").getTooltip());

        screen.close();
        assertThrows(IllegalStateException.class, () -> screen.setTooltipDelay(1.0));
        assertThrows(IllegalStateException.class, () -> screen.setTooltipBounds(0, 0, 1, 1));
        assertNull(screen.getTooltipWidget());
    }

    /**
     * Updates with a mouse going from one widget to the other and frames with a tooltip of two lines shown allocate
     * nothing: at least one allocation per step would be at least 16 bytes per step.
     */
    @Test
    void testNoAllocation()
    {
        screen.setListener(null);
        final StringBuilder tip = new StringBuilder(MOVE_TIP);
        move.setTooltip(tip);
        final int[] result = new int[1];
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                final double x;
                if (i % (2 * DELAY_STEPS) < DELAY_STEPS + 5)
                {
                    x = MOVE_X + 5.0;
                }
                else
                {
                    x = STOP_X + 5.0;
                }
                tip.setCharAt(0, (char) ('A' + i % 26));
                input.setPointer(x, TOP + 5.0, true, true);
                screen.update(input, STEP);
                commands.clear();
                screen.render(commands, LAYER);
                result[0] += commands.size();
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(result[0] > 0);
    }
}
