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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.platform.PresentationGeometry;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.testsupport.RecordedCommand;

/**
 * Tests of the drawing of a {@link TextField} on the recording backend: its label and its text, the line under it, the
 * caret that blinks, the selection, the scrolling, a text being composed, the place the text entry is told, and no
 * allocation per update and frame (REQ-UI-009, ADR-0593). {@link TextFieldFixture} tells the page.
 */
final class TextFieldRenderTest
{
    /** Layer of the fills. */
    private static final int LAYER = 4;
    /** Top of the texts of the field. */
    private static final int TEXT_TOP = TextFieldFixture.TOP + 2;
    /** Top of the line under the text. */
    private static final int LINE_Y = TEXT_TOP + UiFixture.GLYPH;
    /** Left edge of the text without a label. */
    private static final int TEXT_X = TextFieldFixture.TEXT_X;
    /** Width of the text without a label. */
    private static final int AREA = TextFieldFixture.WIDTH - 2 * UiTheme.DEFAULT_PADDING;
    /** Color of the selection. */
    private static final int SELECTION = UiTheme.DEFAULT_SELECTION_COLOR;
    /** Update steps and frames of a round of the allocation test. */
    private static final int STEPS = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;
    /** A letter read from right to left. */
    private static final char ALEF = 0x05D0;
    /** Another letter read from right to left. */
    private static final char BET = 0x05D1;
    /** A surface of the size of the frame. */
    private static final PresentationGeometry GEOMETRY = new PresentationGeometry(0, 0, 320, 180, 1.0, 1.0);

    /** The commands of a frame. */
    private final CommandBuffer commands = new CommandBuffer(320, 180, 64);
    /** The page, its screen and its input. */
    private TextFieldFixture fixture = new TextFieldFixture("");

    /**
     * Checks a filled rectangle of the shapes of the screen.
     *
     * @param command The command.
     * @param x The left edge.
     * @param y The top edge.
     * @param width The width.
     * @param height The height.
     * @param argb The color.
     */
    private static void assertRectangle(RecordedCommand command, int x, int y, int width, int height, int argb)
    {
        assertEquals((float) x, command.getX());
        assertEquals((float) y, command.getY());
        assertEquals((float) width, command.getScaleX());
        assertEquals((float) height, command.getScaleY());
        assertEquals(argb, command.getTint());
        assertEquals(LAYER, command.getLayer());
    }

    /**
     * Checks the glyph commands of a text.
     *
     * @param frame The recorded frame.
     * @param first The rank of the first glyph.
     * @param text The text.
     * @param left The left edge of the text.
     * @param scale The scale.
     * @param tint The text color.
     * @return The rank after the last glyph.
     */
    private static int assertText(List<RecordedCommand> frame, int first, String text, int left, int scale, int tint)
    {
        for (int i = 0; i < text.length(); i++)
        {
            final RecordedCommand glyph = frame.get(first + i);
            assertEquals(UiFixture.CHARACTERS.indexOf(text.charAt(i)) * UiFixture.GLYPH, glyph.getSourceX());
            final int x = left + i * UiFixture.ADVANCE * scale;
            assertEquals((float) x, glyph.getX());
            assertEquals(tint, glyph.getTint());
            assertEquals(LAYER + 1, glyph.getLayer());
        }
        return first + text.length();
    }

    /**
     * Closes the screen.
     */
    @AfterEach
    void tearDown()
    {
        fixture.close();
    }

    /**
     * Draws a frame and records it.
     *
     * @return The recorded commands without those of the button, in presentation order: the fills, then the texts.
     */
    private List<RecordedCommand> draw()
    {
        commands.clear();
        fixture.getScreen().render(commands, LAYER);
        fixture.getUi().getBackend().present(commands);
        final List<RecordedCommand> frame = fixture.getUi().getBackend().getLastFrame();
        return frame.subList(0, frame.size() - "OK".length());
    }

    /**
     * Starts the editing of a text.
     *
     * @param text The text.
     */
    private void edit(String text)
    {
        fixture.getField().setText(text);
        fixture.getScreen().edit(fixture.getField());
        fixture.step();
    }

    /**
     * A field not edited draws its fill, the line under its text over the right half, its label and its text.
     */
    @Test
    void testLabel()
    {
        fixture.close();
        fixture = new TextFieldFixture("NAME");
        fixture.getField().setText("ABCDEFGHIJ");

        final List<RecordedCommand> frame = draw();

        final int left = TextFieldFixture.LEFT + TextFieldFixture.WIDTH / 2;
        assertRectangle(frame.get(1), left, LINE_Y, 48, 1, UiTheme.DEFAULT_TRACK_COLOR);
        final int color = UiTheme.DEFAULT_TEXT_FOCUSED;
        int rank = assertText(frame, 2, "NAME", TextFieldFixture.LEFT + 2, 1, color);
        rank = assertText(frame, rank, "ABCDEFGH", left, 1, color);
        assertEquals(rank, frame.size());
    }

    /**
     * An edited field draws its caret after its text, tells it to the text entry, and hides it half a second later,
     * until it shows again or an edit shows it.
     */
    @Test
    void testCaret()
    {
        edit("AB");
        final int caret = TEXT_X + 2 * UiFixture.ADVANCE;

        List<RecordedCommand> frame = draw();
        assertRectangle(frame.get(1), TEXT_X, LINE_Y, AREA, 1, UiTheme.DEFAULT_TRACK_COLOR);
        assertRectangle(frame.get(2), caret, TEXT_TOP, 1, UiFixture.GLYPH, UiTheme.DEFAULT_KNOB_COLOR);
        assertEquals(assertText(frame, 3, "AB", TEXT_X, 1, UiTheme.DEFAULT_TEXT_FOCUSED), frame.size());
        assertEquals(caret, fixture.getEntry().getCaretX(GEOMETRY));
        assertEquals(TEXT_TOP, fixture.getEntry().getCaretY(GEOMETRY));

        for (int i = 0; i < 32; i++)
        {
            fixture.step();
        }
        assertEquals(4, draw().size());
        for (int i = 0; i < 32; i++)
        {
            fixture.step();
        }
        assertEquals(5, draw().size());
        for (int i = 0; i < 32; i++)
        {
            fixture.step();
        }
        fixture.getState().type('C');
        fixture.step();
        frame = draw();
        assertRectangle(frame.get(2), caret + UiFixture.ADVANCE, TEXT_TOP, 1, 8, UiTheme.DEFAULT_KNOB_COLOR);
    }

    /**
     * The selection is filled behind its characters.
     */
    @Test
    void testSelection()
    {
        edit("ABCD");
        fixture.getField().select(3, 1);

        final List<RecordedCommand> frame = draw();

        assertRectangle(frame.get(2), TEXT_X + 6, TEXT_TOP, 12, UiFixture.GLYPH, SELECTION);
        assertRectangle(frame.get(3), TEXT_X + 6, TEXT_TOP, 1, UiFixture.GLYPH, UiTheme.DEFAULT_KNOB_COLOR);
    }

    /**
     * A text longer than its area scrolls to keep the caret in sight, by the keys and by a drag held on its left, and
     * goes back to its start once the editing ends.
     */
    @Test
    void testScroll()
    {
        fixture.close();
        fixture = new TextFieldFixture("NAME");
        final int left = TextFieldFixture.LEFT + TextFieldFixture.WIDTH / 2;
        final int color = UiTheme.DEFAULT_TEXT_FOCUSED;
        edit("ABCDEFGHIJ");

        assertText(draw(), 3 + "NAME".length(), "DEFGHIJ", left, 1, color);
        fixture.tap(Key.HOME);
        assertText(draw(), 3 + "NAME".length(), "ABCDEFGH", left, 1, color);
        fixture.tap(Key.END);
        fixture.getState().erase(1);
        fixture.step();
        assertText(draw(), 3 + "NAME".length(), "CDEFGHI", left, 1, color);

        fixture.press(left + 1);
        fixture.move(left - 5);
        assertEquals(1, fixture.getField().getCaret());
        fixture.step();
        fixture.step();
        assertEquals(0, fixture.getField().getCaret());
        assertEquals(2, fixture.getField().getSelectionEnd());
        fixture.release();
        fixture.tap(Key.END);
        fixture.tap(Key.ENTER);
        assertText(draw(), 2 + "NAME".length(), "ABCDEFGH", left, 1, color);
    }

    /**
     * A text being composed takes the place of the selection on the screen only, over a line in the color of the caret,
     * the caret inside it.
     */
    @Test
    void testComposition()
    {
        edit("ABCD");
        final InputState state = fixture.getState();
        fixture.getField().select(1, 3);
        state.compose("XYZ", 2);
        fixture.step();

        final List<RecordedCommand> frame = draw();

        assertRectangle(frame.get(2), TEXT_X + 6, LINE_Y, 18, 1, UiTheme.DEFAULT_KNOB_COLOR);
        assertRectangle(frame.get(3), TEXT_X + 18, TEXT_TOP, 1, UiFixture.GLYPH, UiTheme.DEFAULT_KNOB_COLOR);
        assertEquals(assertText(frame, 4, "AXYZD", TEXT_X, 1, UiTheme.DEFAULT_TEXT_FOCUSED), frame.size());
        assertEquals("ABCD", fixture.getField().getText());

        state.compose("", 0);
        state.type('X');
        fixture.step();
        assertEquals("AXD", fixture.getField().getText());
    }

    /**
     * A text read from right to left starts at the right edge of the area, its caret at the left of its last letter;
     * the arrows move it to their side, and a press puts it under the pointer.
     */
    @Test
    void testRightToLeft()
    {
        final int right = TEXT_X + AREA - 1;
        final String word = String.valueOf(ALEF) + BET + ALEF;
        edit(word);

        List<RecordedCommand> frame = draw();
        assertRectangle(frame.get(2), right - 18, TEXT_TOP, 1, UiFixture.GLYPH, UiTheme.DEFAULT_KNOB_COLOR);
        final int color = UiTheme.DEFAULT_TEXT_FOCUSED;
        assertEquals(assertText(frame, 3, word, right - 18, 1, color), frame.size());

        fixture.tap(Key.RIGHT);
        assertEquals(2, fixture.getField().getCaret());
        frame = draw();
        assertRectangle(frame.get(2), right - 12, TEXT_TOP, 1, UiFixture.GLYPH, UiTheme.DEFAULT_KNOB_COLOR);
        fixture.tap(Key.LEFT);
        assertEquals(3, fixture.getField().getCaret());

        fixture.press(right - 5);
        fixture.release();
        assertEquals(1, fixture.getField().getCaret());
        fixture.getField().select(1, 3);
        assertRectangle(draw().get(2), right - 18, TEXT_TOP, 12, UiFixture.GLYPH, SELECTION);
    }

    /**
     * A long text read from right to left scrolls to its end, which is at its left, then back to its start.
     */
    @Test
    void testScrollRightToLeft()
    {
        fixture.close();
        fixture = new TextFieldFixture("NAME");
        final int left = TextFieldFixture.LEFT + TextFieldFixture.WIDTH / 2;
        final int right = left + 47;
        final int color = UiTheme.DEFAULT_TEXT_FOCUSED;
        final String word = String.valueOf(ALEF) + BET;
        edit(word.repeat(5));

        List<RecordedCommand> frame = draw();
        assertEquals(left + 5.0F, frame.get(2).getX());
        assertEquals(3 + "NAME".length() + 7, assertText(frame, 7, "" + BET + ALEF + BET + ALEF + BET + ALEF + BET,
                                                        left + 5, 1, color));
        assertEquals(14, frame.size());
        fixture.tap(Key.HOME);
        frame = draw();
        assertEquals((float) right, frame.get(2).getX());
        assertEquals(14, frame.size());
        assertText(frame, 7, "" + ALEF + BET + ALEF + BET + ALEF + BET + ALEF, right - 42, 1, color);
    }

    /**
     * A selection over a text of two directions is in several pieces.
     */
    @Test
    void testTwoDirections()
    {
        edit("AB" + ALEF + BET);
        fixture.getField().select(0, 3);

        final List<RecordedCommand> frame = draw();

        assertRectangle(frame.get(2), TEXT_X, TEXT_TOP, 12, UiFixture.GLYPH, SELECTION);
        assertRectangle(frame.get(3), TEXT_X + 18, TEXT_TOP, 6, UiFixture.GLYPH, SELECTION);
    }

    /**
     * Typing, moving, selecting, erasing and drawing allocate nothing.
     */
    @Test
    void testAllocation()
    {
        edit("ABCDEFGHIJKL");
        final InputState state = fixture.getState();
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                state.type('X');
                state.press(Key.LEFT);
                fixture.step();
                state.release(Key.LEFT);
                state.erase(1);
                state.type('Y');
                fixture.step();
                commands.clear();
                fixture.getScreen().render(commands, LAYER);
            }
        }, ALLOCATION_TOLERANCE);
        assertTrue(allocated <= ALLOCATION_TOLERANCE, () -> "Allocated " + allocated + " bytes");
    }
}
