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
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of a mirrored {@link UiScreen}: each fill, icon and image of a page at the same distance of the other side of
 * the frame, the texts aligned to the other side, the pointer, the directions, the tooltip, the text field, a widget of
 * a game, and the page as before once the mirror is removed (REQ-UI-011, ADR-0626).
 */
final class MirrorTest
{
    /** Width of the frame. */
    private static final int FRAME = 320;
    /** Height of the frame. */
    private static final int FRAME_HEIGHT = 240;
    /** Left edge of the widgets. */
    private static final int LEFT = 10;
    /** Top edge of the first widget. */
    private static final int TOP = 20;
    /** Width of a widget. */
    private static final int WIDTH = 120;
    /** Height of a widget. */
    private static final int ROW = 12;
    /** Padding of the theme. */
    private static final int PADDING = UiTheme.DEFAULT_PADDING;
    /** Right edge of the widgets in the mirrored frame. */
    private static final int RIGHT = FRAME - LEFT;
    /** Layer of the fills. */
    private static final int LAYER = 4;
    /** Duration of an update step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Updates and frames of a round of the allocation test. */
    private static final int STEPS = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** Key of the image of the icon and of the theme. */
    private static final ResourceKey IMAGE = new ResourceKey("ui/image.png");

    /** The backend, cache and font. */
    private final UiFixture fixture = new UiFixture();
    /** The input. */
    private final UiInput input = new UiInput();
    /** The listener. */
    private final Recorder recorder = new Recorder();
    /** The commands of a frame. */
    private final CommandBuffer commands = new CommandBuffer(FRAME, FRAME_HEIGHT, 64);
    /** The screen. */
    private UiScreen screen;
    /** Its page. */
    private Page page;

    /**
     * Creates a mirrored screen with an empty page.
     */
    @BeforeEach
    void setUp()
    {
        fixture.addImage(IMAGE, 16, 16);
        create(new UiTheme(fixture.getFont()));
    }

    /**
     * Closes the screen: every image is released.
     */
    @AfterEach
    void tearDown()
    {
        screen.close();
        fixture.close();
        assertEquals(0, fixture.getCache().size());
    }

    /**
     * Creates the mirrored screen with an empty page.
     *
     * @param theme The theme.
     */
    private void create(UiTheme theme)
    {
        screen = new UiScreen(theme, fixture.getCache(), fixture.getBackend());
        screen.setListener(recorder);
        screen.setMirror(FRAME);
        page = new Page(screen);
    }

    /**
     * Adds widgets to the page, puts them in a column and opens the page.
     *
     * @param widgets The widgets.
     */
    private void open(Widget... widgets)
    {
        for (final Widget widget : widgets)
        {
            page.add(widget);
        }
        page.column(LEFT, TOP, WIDTH, ROW, 0);
        screen.open(page);
    }

    /**
     * Draws a frame.
     *
     * @return Its commands, in presentation order.
     */
    private List<RecordedCommand> draw()
    {
        commands.clear();
        screen.render(commands, LAYER);
        fixture.getBackend().present(commands);
        return fixture.getBackend().getLastFrame();
    }

    /**
     * Draws a frame.
     *
     * @param layer The layer to keep.
     * @return The commands of the layer, in presentation order.
     */
    private List<RecordedCommand> draw(int layer)
    {
        final List<RecordedCommand> found = new ArrayList<>();
        for (final RecordedCommand command : draw())
        {
            if (command.getLayer() == layer)
            {
                found.add(command);
            }
        }
        return found;
    }

    /**
     * Checks the glyphs of a text.
     *
     * @param first The rank of its first glyph on the layer of the texts.
     * @param text The text, in the order it is drawn.
     * @param left Its left edge.
     */
    private void assertText(int first, String text, int left)
    {
        final List<RecordedCommand> glyphs = draw(LAYER + 1);
        for (int i = 0; i < text.length(); i++)
        {
            final RecordedCommand glyph = glyphs.get(first + i);
            assertEquals(UiFixture.CHARACTERS.indexOf(text.charAt(i)) * UiFixture.GLYPH, glyph.getSourceX(), text);
            assertEquals((float) (left + i * UiFixture.ADVANCE), glyph.getX(), text);
        }
    }

    /**
     * Holds the primary button at a position for one step.
     *
     * @param x The horizontal position in the frame.
     * @param rank The rank of the widget of the column.
     * @param pressed {@code true} for the step of the press.
     */
    private void hold(double x, int rank, boolean pressed)
    {
        input.setPointer(x, TOP + rank * ROW + 5.0, true, true);
        input.setPrimary(pressed, true, false);
        screen.update(input, STEP);
    }

    /**
     * Releases the primary button.
     */
    private void release()
    {
        input.setPrimary(false, false, true);
        screen.update(input, STEP);
        input.setPrimary(false, false, false);
    }

    /**
     * Presses and releases a direction.
     *
     * @param direction The direction the player presses.
     */
    private void press(Direction direction)
    {
        input.setHeld(direction, true);
        screen.update(input, STEP);
        input.setHeld(direction, false);
        screen.update(input, STEP);
    }

    /**
     * Every fill, image and icon of a page with a frame is at the same distance of the other side, unturned, whatever
     * the widget; the two frames are otherwise the same, and removing the mirror gives the first one back.
     */
    @Test
    void testEachRectangle()
    {
        screen.close();
        create(new UiTheme(fixture.getFont()).withImage(WidgetState.NORMAL, new NineSlice(IMAGE, 4, 2, 4, 2)));
        final Slider slider = new Slider("slider", "S", 0, 10);
        slider.setValue(3);
        final Stepper stepper = new Stepper("stepper", "T", 1.0);
        final ListBox list = new ListBox("list", new Rows(9), 6);
        list.setScrollBar(true);
        final Gauge gauge = new Gauge("gauge", "G");
        gauge.setFraction(0.25);
        final ImageButton button = new ImageButton("button", "");
        button.setIcon(new Icon(IMAGE, 1, 2, 7, 5));
        page.setFrame(5, 8, 200, 100);
        open(slider, stepper, list, gauge, button);

        final List<RecordedCommand> mirrored = draw(LAYER);
        screen.removeMirror();
        assertFalse(screen.isMirrored());
        final List<RecordedCommand> plain = draw(LAYER);
        assertEquals(plain.size(), mirrored.size());
        final List<RecordedCommand> rest = new ArrayList<>(mirrored);
        for (final RecordedCommand command : plain)
        {
            final double width = command.getSourceWidth() * command.getScaleX();
            assertTrue(rest.removeIf(other -> isMirror(command, other, width)), command::toString);
        }
        screen.setMirror(FRAME);
        assertTrue(screen.isMirrored());
    }

    /**
     * Tells whether a command is drawn on the other side of the frame.
     *
     * @param plain The command without mirror.
     * @param other The command with it.
     * @param width The width of the plain one.
     * @return {@code true} for the same size, height and color at the mirrored place.
     */
    private static boolean isMirror(RecordedCommand plain, RecordedCommand other, double width)
    {
        final double size = other.getSourceWidth() * other.getScaleX();
        final double place = FRAME - plain.getX() - width;
        final boolean placed = Math.abs(place - other.getX()) < 0.01 && Math.abs(size - width) < 0.01;
        return placed && Float.compare(plain.getY(), other.getY()) == 0 && plain.getTint() == other.getTint();
    }

    /**
     * The label is at the right and the value at the left, their letters in their order, between markers that point
     * outside; the row of a list and the hint of a button go to the other side, a gauge keeps its label centered.
     */
    @Test
    void testTexts()
    {
        screen.close();
        create(new UiTheme(fixture.getFont()).withMarkers(true, 0xFF00FF00));
        final ImageButton button = new ImageButton("button", "");
        button.setHint("K");
        final Gauge gauge = new Gauge("gauge", "GH");
        open(new Choice("choice", "ABC", "LOW", "HIGH"), button, gauge);
        final int value = RIGHT - WIDTH + PADDING;

        assertText(0, "ABC", RIGHT - PADDING - 3 * UiFixture.ADVANCE);
        assertText(3, "LOW", value);
        assertText(6, ">", value + 3 * UiFixture.ADVANCE + 5);
        assertText(7, "<", value - 5 - UiFixture.ADVANCE);
        assertText(8, "K", value);
        assertText(9, "GH", RIGHT - WIDTH / 2 - UiFixture.ADVANCE);
    }

    /**
     * A press reaches the widget drawn under it, from its first pixel to its last, and not the place the game gave.
     */
    @Test
    void testPointer()
    {
        open(new Button("ok", "OK"));
        for (final int x : new int[]
        {
            RIGHT - WIDTH, RIGHT - 1
        })
        {
            hold(x, 0, true);
            release();
            assertTrue(recorder.take().contains("activated:ok"), () -> "At " + x);
        }
        for (final int x : new int[]
        {
            RIGHT - WIDTH - 1, RIGHT, LEFT
        })
        {
            hold(x, 0, true);
            release();
            assertFalse(recorder.take().contains("activated:ok"), () -> "At " + x);
        }
        assertEquals(RIGHT - WIDTH, screen.mirrorX(LEFT, WIDTH));
        assertEquals(LEFT, screen.mirrorX(RIGHT - WIDTH, WIDTH));
    }

    /**
     * The lowest value of a slider is at the right of its track, and the plus part of a stepper at its left.
     */
    @Test
    void testDragAndParts()
    {
        final Slider slider = new Slider("slider", "S", 0, 10);
        final Stepper stepper = new Stepper("stepper", "T", 1.0);
        open(slider, stepper);
        final int track = LEFT + WIDTH / 2;
        final int width = WIDTH / 2 - PADDING - 2 * UiFixture.ADVANCE;

        hold(FRAME - track - width / 2.0, 0, true);
        assertEquals(5, slider.getValue());
        hold(FRAME - track - width, 0, false);
        assertEquals(10, slider.getValue());
        hold(FRAME - track, 0, false);
        assertEquals(0, slider.getValue());
        release();

        hold(RIGHT - WIDTH + 1.0, 1, true);
        assertEquals(1.0, stepper.getValue());
        release();
        hold(RIGHT - WIDTH / 2.0 - 1.0, 1, true);
        assertEquals(0.0, stepper.getValue());
        release();
    }

    /**
     * Left goes to the next value, as the marker at the left of the value shows; in a row, a grid and by the links, the
     * focus goes where the player points.
     */
    @Test
    void testDirections()
    {
        final Choice choice = new Choice("choice", "C", "LOW", "MID", "HIGH");
        final Slider slider = new Slider("slider", "S", 0, 10);
        open(choice, slider);
        press(Direction.LEFT);
        assertEquals(1, choice.getIndex());
        press(Direction.RIGHT);
        assertEquals(0, choice.getIndex());
        press(Direction.DOWN);
        press(Direction.LEFT);
        assertEquals(1, slider.getValue());

        page.setAxis(Page.Axis.HORIZONTAL);
        page.setWrap(false);
        page.row(LEFT, TOP, 40, ROW, 0);
        press(Direction.LEFT);
        assertSame(slider, page.getFocus());
        press(Direction.RIGHT);
        assertSame(choice, page.getFocus());
        page.grid(LEFT, TOP, 2, 40, ROW, 0);
        press(Direction.LEFT);
        assertSame(slider, page.getFocus());
        page.link(slider, Direction.RIGHT, choice);
        press(Direction.LEFT);
        assertSame(choice, page.getFocus());
    }

    /**
     * A widget of a game draws, and is told of, the places and the directions of the page.
     */
    @Test
    void testCustomWidget()
    {
        final List<String> calls = new ArrayList<>();
        final CustomWidget widget = new CustomWidget("custom", "")
        {
            @Override
            protected boolean onShift(Direction direction, boolean pressed)
            {
                calls.add(direction.name());
                return false;
            }

            @Override
            protected boolean onDrag(double px, double py, boolean pressed)
            {
                calls.add(Long.toString(Math.round(px - getX())));
                return false;
            }

            @Override
            protected void draw(WidgetCanvas canvas, WidgetState state)
            {
                calls.add(canvas.isMirrored() + " " + canvas.mirrorX(getX(), 4));
            }
        };
        open(widget);
        press(Direction.LEFT);
        hold(RIGHT - 7.0, 0, true);
        draw();
        screen.removeMirror();
        draw();

        assertEquals(List.of("RIGHT", "7", "true " + (RIGHT - 4), "false " + LEFT), calls);
    }

    /**
     * The tooltip has its right edge at the one of the widget and its lines at its right; it stays inside the bounds of
     * the frame.
     */
    @Test
    void testTooltip()
    {
        final Button button = new Button("ok", "");
        button.setTooltip("ABCD\nEF");
        open(button);
        screen.setTooltipBounds(0, 0, FRAME, FRAME_HEIGHT);
        input.setPointer(RIGHT - 5.0, TOP + 5.0, true, true);
        screen.update(input, STEP);
        screen.update(input, UiScreen.DEFAULT_TOOLTIP_DELAY);

        final int box = 4 * UiFixture.ADVANCE + 2 * PADDING;
        assertEquals((float) (RIGHT - box), draw(LAYER + 2).get(0).getX());
        final List<RecordedCommand> lines = draw(LAYER + 3);
        assertEquals((float) (RIGHT - PADDING - 4 * UiFixture.ADVANCE), lines.get(0).getX());
        assertEquals((float) (RIGHT - PADDING - 2 * UiFixture.ADVANCE), lines.get(4).getX());

        screen.setTooltipBounds(0, 0, 200, FRAME_HEIGHT);
        assertEquals((float) (200 - box), draw(LAYER + 2).get(0).getX());
        page.column(FRAME - 10, TOP, 10, ROW, 0);
        assertEquals(0.0F, draw(LAYER + 2).get(0).getX());
        screen.removeMirror();
        assertEquals((float) (200 - box), draw(LAYER + 2).get(0).getX());
        assertEquals((float) (200 - box + PADDING), draw(LAYER + 3).get(4).getX());
    }

    /**
     * The area of a text field is on the other side; its text keeps its own direction, and an empty one waits at the
     * right.
     */
    @Test
    void testTextField()
    {
        final TextField field = new TextField("name", "NAME", 16);
        open(field);
        final int areaRight = RIGHT - WIDTH / 2;
        final int areaLeft = RIGHT - WIDTH + PADDING;
        screen.edit(field);
        screen.update(input, STEP);
        final List<RecordedCommand> empty = draw(LAYER);
        assertEquals((float) areaLeft, empty.get(1).getX());
        assertEquals((float) (areaRight - areaLeft), empty.get(1).getScaleX());
        assertEquals((float) (areaRight - 1), empty.get(2).getX());
        assertText(0, "NAME", RIGHT - PADDING - 4 * UiFixture.ADVANCE);

        field.setText("ABCD");
        assertText(4, "ABCD", areaLeft);
        hold(areaLeft + 2.0 * UiFixture.ADVANCE + 1.0, 0, true);
        assertEquals(2, field.getCaret());
        hold(areaLeft + 3.0 * UiFixture.ADVANCE + 1.0, 0, false);
        assertEquals(2, field.getSelectionStart());
        assertEquals(3, field.getSelectionEnd());
        final RecordedCommand selection = draw(LAYER).get(2);
        assertEquals((float) (areaLeft + 2 * UiFixture.ADVANCE), selection.getX());
        assertEquals((float) UiFixture.ADVANCE, selection.getScaleX());
        release();

        final String word = String.valueOf((char) 0x05D0) + (char) 0x05D1;
        field.setText(word);
        assertText(4, new StringBuilder(word).reverse().toString(), areaRight - 1 - 2 * UiFixture.ADVANCE);
        hold(areaRight - 2.0, 0, true);
        assertEquals(0, field.getCaret());
        release();
    }

    /**
     * A width below one pixel and a closed screen are refused, the mirror staying as it was.
     */
    @Test
    void testRefusals()
    {
        screen.removeMirror();
        assertThrows(IllegalArgumentException.class, () -> screen.setMirror(0));
        assertFalse(screen.isMirrored());
        assertEquals(LEFT, screen.mirrorX(LEFT, WIDTH));
        assertNull(new Mirror().turn(null));
        screen.close();
        assertThrows(IllegalStateException.class, () -> screen.setMirror(FRAME));
        assertThrows(IllegalStateException.class, screen::removeMirror);
    }

    /**
     * A mirrored screen allocates nothing per update and frame.
     */
    @Test
    void testNoAllocation()
    {
        final TextField field = new TextField("name", "NAME", 16);
        open(new Choice("choice", "C", "LOW", "HIGH"), new Slider("slider", "S", 0, 10), field);
        screen.setListener(null);
        final int[] result = new int[1];
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                input.setHeld(Direction.LEFT, i % 4 == 0);
                hold(RIGHT - i % WIDTH, i % 2, i % 8 == 0);
                commands.clear();
                screen.render(commands, LAYER);
                result[0] += commands.size();
            }
        }, ALLOCATION_TOLERANCE);
        assertTrue(result[0] > 0);
        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
    }
}
