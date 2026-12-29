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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.input.GamepadButton;
import com.b3dgs.lionengine.input.InputState;
import com.b3dgs.lionengine.input.Key;
import com.b3dgs.lionengine.input.PointerButton;
import com.b3dgs.lionengine.input.TextEdit;

/**
 * Tests of {@link TextField} and of its editing by a {@link UiScreen}: what the player types, erases, selects, copies
 * and pastes, how the editing starts and ends, and what the listener is told (REQ-UI-009, ADR-0593).
 *
 * <p>
 * {@link TextFieldFixture} tells the page: the field {@code name}, without label, then the button {@code ok}.
 * </p>
 */
final class TextFieldTest
{
    /** A text of three words. */
    private static final String WORDS = "ONE TWO, THREE";
    /** A character outside the Basic Multilingual Plane, two {@code char}. */
    private static final int FACE = 0x1F600;

    /** The page, its screen and its input. */
    private TextFieldFixture fixture;
    /** The field. */
    private TextField field;
    /** The input of the player. */
    private InputState state;

    /**
     * Creates the screen, the field focused.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new TextFieldFixture("");
        field = fixture.getField();
        state = fixture.getState();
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
     * Checks the text, the caret and the selection of the field.
     *
     * @param text The text.
     * @param start The start of the selection.
     * @param end The end of the selection.
     * @param caret The caret.
     */
    private void assertText(String text, int start, int end, int caret)
    {
        assertEquals(text, field.getText());
        assertEquals(start, field.getSelectionStart());
        assertEquals(end, field.getSelectionEnd());
        assertEquals(caret, field.getCaret());
    }

    /**
     * Checks that the player edits the field, or nothing.
     *
     * @param edited {@code true} for the field.
     */
    private void assertEdited(boolean edited)
    {
        assertSame(edited ? field : null, fixture.getScreen().getEditedField());
        assertEquals(Boolean.valueOf(edited), Boolean.valueOf(fixture.getEntry().isStarted()));
    }

    /**
     * Starts the editing of a text, as the enter key does, and forgets the calls of the listener.
     *
     * @param text The text set first.
     */
    private void edit(String text)
    {
        field.setText(text);
        fixture.tap(Key.ENTER);
        assertEdited(true);
        fixture.take();
    }

    /**
     * Arguments out of the contract are refused, and change nothing.
     */
    @Test
    void testInvalid()
    {
        assertThrows(IllegalArgumentException.class, () -> new TextField("a", "", 0));
        assertThrows(IllegalArgumentException.class, () -> new TextField("a", "", TextField.MAX_LENGTH + 1));
        field.setText("AB");
        assertThrows(IllegalArgumentException.class, () -> field.setText(null));
        assertThrows(IllegalArgumentException.class, () -> field.setText("A\nB"));
        assertThrows(IllegalArgumentException.class, () -> field.setText("A" + (char) 0x2028));
        assertThrows(IllegalArgumentException.class, () -> field.setText("A" + (char) 0xD83D));
        assertThrows(IllegalArgumentException.class, () -> field.setText("0123456789ABCDEFG"));
        assertThrows(IllegalArgumentException.class, () -> field.select(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> field.select(0, 3));
        assertText("AB", 2, 2, 2);
        field.setText(Character.toString(FACE));
        assertThrows(IllegalArgumentException.class, () -> field.select(0, 1));
        assertEquals(TextFieldFixture.MAX_LENGTH, field.getMaxLength());
        field.setText("0123456789ABCDEF");
        assertEquals("0123456789ABCDEF", field.getText());
    }

    /**
     * Only a focusable field of the top page can be edited by the game.
     */
    @Test
    void testInvalidEdit()
    {
        final UiScreen screen = fixture.getScreen();
        final TextField other = new TextField("other", "", 1);
        assertThrows(IllegalArgumentException.class, () -> screen.edit(null));
        assertThrows(IllegalArgumentException.class, () -> screen.edit(other));
        field.setEnabled(false);
        assertThrows(IllegalArgumentException.class, () -> screen.edit(field));
        assertEdited(false);
    }

    /**
     * The key that starts the editing types nothing, the next ones type; enter accepts and tells the listener, and does
     * not start the editing again.
     */
    @Test
    void testTypeAndAccept()
    {
        state.type('X');
        fixture.tap(Key.ENTER);
        assertEdited(true);
        assertText("", 0, 0, 0);
        assertEquals(List.of(), fixture.take());

        state.type('A');
        state.type(FACE);
        state.type('B');
        fixture.step();
        assertText("A" + Character.toString(FACE) + "B", 4, 4, 4);
        assertEquals(List.of("changed:name"), fixture.take());

        fixture.tap(Key.ENTER);
        assertEdited(false);
        assertEquals(List.of("activated:name"), fixture.take());
    }

    /**
     * Escape gives the text of the start back, and does not leave the page.
     */
    @Test
    void testCancel()
    {
        edit("OLD");
        state.type('X');
        fixture.step();
        assertEquals("OLDX", field.getText());
        fixture.take();
        fixture.tap(Key.ESCAPE);
        assertEdited(false);
        assertText("OLD", 3, 3, 3);
        assertEquals(List.of("changed:name"), fixture.take());

        fixture.tap(Key.ESCAPE);
        assertEquals(List.of("back:name"), fixture.take());

        fixture.tap(Key.ENTER);
        fixture.tap(Key.ESCAPE);
        assertEquals(List.of(), fixture.take());
    }

    /**
     * The directions and the shortcut codes do nothing else while a field is edited.
     */
    @Test
    void testKeysKept()
    {
        fixture.getOk().setShortcut(Key.O);
        edit("");
        state.press(Key.DOWN);
        fixture.getInput().addShortcut(Key.O);
        fixture.step();
        state.release(Key.DOWN);
        fixture.step();
        assertSame(field, fixture.getPage().getFocus());
        assertEquals(List.of(), fixture.take());
        fixture.tap(Key.ENTER);
        fixture.tap(Key.DOWN);
        assertSame(fixture.getOk(), fixture.getPage().getFocus());
    }

    /**
     * The arrows move the caret by characters, extend the selection with a shift key, and leave it by its end.
     */
    @Test
    void testArrows()
    {
        edit("A" + Character.toString(FACE) + "B");
        fixture.tap(Key.LEFT);
        assertText(field.getText(), 3, 3, 3);
        fixture.tap(Key.LEFT);
        assertText(field.getText(), 1, 1, 1);
        state.press(Key.SHIFT_LEFT);
        fixture.tap(Key.RIGHT);
        assertText(field.getText(), 1, 3, 3);
        fixture.tap(Key.HOME);
        assertText(field.getText(), 0, 1, 0);
        state.release(Key.SHIFT_LEFT);
        fixture.tap(Key.RIGHT);
        assertText(field.getText(), 1, 1, 1);
        field.select(3, 1);
        fixture.tap(Key.LEFT);
        assertText(field.getText(), 1, 1, 1);
        fixture.tap(Key.HOME);
        fixture.tap(Key.LEFT);
        assertText(field.getText(), 0, 0, 0);
        fixture.tap(Key.END);
        fixture.tap(Key.RIGHT);
        assertText(field.getText(), 4, 4, 4);
        assertEquals(List.of(), fixture.take());
    }

    /**
     * Control and an arrow go from word to word, over the characters between them.
     */
    @Test
    void testWords()
    {
        edit(WORDS);
        state.press(Key.CONTROL_LEFT);
        fixture.tap(Key.LEFT);
        assertEquals(9, field.getCaret());
        fixture.tap(Key.LEFT);
        assertEquals(4, field.getCaret());
        fixture.tap(Key.LEFT);
        fixture.tap(Key.LEFT);
        assertEquals(0, field.getCaret());
        fixture.tap(Key.RIGHT);
        assertEquals(4, field.getCaret());
        fixture.tap(Key.RIGHT);
        fixture.tap(Key.RIGHT);
        fixture.tap(Key.RIGHT);
        assertEquals(WORDS.length(), field.getCaret());
    }

    /**
     * The caret goes over a letter and its accent at once, a word holds its accents, delete erases both and backspace
     * the accent alone.
     */
    @Test
    void testAccent()
    {
        final String letter = "E" + (char) 0x0301;
        edit("A" + letter + "B");
        fixture.tap(Key.LEFT);
        fixture.tap(Key.LEFT);
        assertEquals(1, field.getCaret());
        fixture.tap(Key.RIGHT);
        assertEquals(3, field.getCaret());
        state.erase(1);
        fixture.step();
        assertText("AEB", 2, 2, 2);
        field.setText("A" + letter + " " + letter);
        state.edit(TextEdit.WORD_LEFT);
        fixture.step();
        assertEquals(4, field.getCaret());
        state.edit(TextEdit.WORD_LEFT);
        state.edit(TextEdit.RIGHT);
        state.edit(TextEdit.DELETE);
        fixture.step();
        assertText("A " + letter, 1, 1, 1);
    }

    /**
     * Backspace and delete erase around the caret, or the selection.
     */
    @Test
    void testErase()
    {
        edit("ABCDEF");
        field.select(3, 3);
        state.erase(1);
        state.edit(TextEdit.DELETE);
        fixture.step();
        assertText("ABEF", 2, 2, 2);
        field.select(1, 3);
        state.erase(2);
        fixture.step();
        assertText("F", 0, 0, 0);
        field.setText("ABC");
        field.select(3, 1);
        fixture.tap(Key.DELETE);
        assertText("A", 1, 1, 1);
        fixture.take();
        fixture.tap(Key.DELETE);
        state.erase(3);
        fixture.step();
        state.erase(1);
        fixture.step();
        assertEquals(List.of("changed:name"), fixture.take());
        assertText("", 0, 0, 0);
    }

    /**
     * What is typed takes the place of the selection; a character with no room is dropped, unless the selection makes
     * some.
     */
    @Test
    void testRoom()
    {
        edit("0123456789ABCDEF");
        state.type('X');
        fixture.step();
        assertEquals(List.of(), fixture.take());
        field.select(2, 4);
        state.type('X');
        state.type('Y');
        state.type('Z');
        fixture.step();
        assertText("01XY456789ABCDEF", 4, 4, 4);
    }

    /**
     * The filter refuses characters typed and pasted, the selection staying when nothing is taken; it does not reach
     * what the game sets.
     */
    @Test
    void testFilter()
    {
        field.setFilter(Character::isDigit);
        edit("AB");
        field.select(0, 2);
        state.type('C');
        state.paste("C\nD");
        fixture.step();
        assertText("AB", 0, 2, 2);
        assertEquals(List.of(), fixture.take());
        state.paste("C1\n2");
        fixture.step();
        assertText("12", 2, 2, 2);
        field.setFilter(null);
        state.type('C');
        fixture.step();
        assertEquals("12C", field.getText());
    }

    /**
     * A selection is copied, cut and pasted; line breaks are left out of a paste, and it is cut to the room left.
     */
    @Test
    void testClipboard()
    {
        edit("ABCD");
        state.edit(TextEdit.COPY);
        state.edit(TextEdit.CUT);
        fixture.step();
        assertNull(fixture.getClipboard().getText());
        field.select(1, 3);
        state.edit(TextEdit.COPY);
        fixture.step();
        assertEquals("BC", fixture.getClipboard().getText());
        assertText("ABCD", 1, 3, 3);
        state.edit(TextEdit.SELECT_ALL);
        state.edit(TextEdit.CUT);
        fixture.step();
        assertEquals("ABCD", fixture.getClipboard().getText());
        assertText("", 0, 0, 0);
        assertEquals(List.of("changed:name"), fixture.take());
        state.paste("0123\r\n4567");
        state.paste("89ABCDEFGH");
        fixture.step();
        assertText("0123456789ABCDEF", 16, 16, 16);
        assertEquals(List.of("changed:name"), fixture.take());
    }

    /**
     * Without a clipboard, a cut erases nothing; the keyboard still types.
     */
    @Test
    void testNoPlatform()
    {
        fixture.getScreen().setPlatform(null);
        field.setText("AB");
        fixture.tap(Key.ENTER);
        state.edit(TextEdit.SELECT_ALL);
        state.edit(TextEdit.CUT);
        fixture.step();
        assertEquals("AB", field.getText());
        state.type('C');
        fixture.step();
        assertEquals("C", field.getText());
        assertEquals(0, fixture.getEntry().getStarts());
    }

    /**
     * The confirm button of a gamepad starts the editing and accepts, its back button cancels.
     */
    @Test
    void testGamepad()
    {
        fixture.tap(GamepadButton.A);
        assertEdited(true);
        state.type('A');
        fixture.step();
        fixture.take();
        fixture.tap(GamepadButton.A);
        assertEdited(false);
        assertEquals(List.of("activated:name"), fixture.take());
        fixture.tap(GamepadButton.A);
        state.type('B');
        fixture.step();
        fixture.tap(GamepadButton.B);
        assertEdited(false);
        assertEquals("A", field.getText());
    }

    /**
     * A press puts the caret at the nearest edge of a character and starts the editing; a drag selects.
     */
    @Test
    void testPointer()
    {
        field.setText("ABCDEF");
        fixture.press(TextFieldFixture.TEXT_X + 14);
        assertEdited(true);
        assertText("ABCDEF", 2, 2, 2);
        fixture.move(TextFieldFixture.TEXT_X + 28);
        assertText("ABCDEF", 2, 5, 5);
        fixture.move(TextFieldFixture.TEXT_X + 1);
        assertText("ABCDEF", 0, 2, 0);
        fixture.tap(Key.END);
        assertText("ABCDEF", 6, 6, 6);
        field.select(2, 0);
        fixture.release();
        assertText("ABCDEF", 0, 2, 0);
        fixture.move(TextFieldFixture.TEXT_X + 28);
        assertText("ABCDEF", 0, 2, 0);
        fixture.press(TextFieldFixture.TEXT_X + 80);
        fixture.release();
        assertText("ABCDEF", 6, 6, 6);
        assertEquals(2, fixture.getEntry().getStarts());
        assertEdited(true);
    }

    /**
     * A press on another widget, or on none, ends the editing and keeps the text; a mouse over another widget does not
     * take the focus meanwhile.
     */
    @Test
    void testPressElsewhere()
    {
        edit("");
        state.type('A');
        fixture.move(TextFieldFixture.TEXT_X, TextFieldFixture.OK_Y);
        assertSame(field, fixture.getPage().getFocus());
        assertEdited(true);
        fixture.take();
        state.press(PointerButton.LEFT);
        fixture.step();
        assertEdited(false);
        fixture.release();
        assertEquals(List.of("activated:ok"), fixture.take());
        assertEquals("A", field.getText());

        fixture.getScreen().edit(field);
        assertEdited(true);
        fixture.move(1, 1);
        state.press(PointerButton.LEFT);
        fixture.step();
        assertEdited(false);
    }

    /**
     * The editing ends with the page, the focus, the field and the screen.
     */
    @Test
    void testEnd()
    {
        final UiScreen screen = fixture.getScreen();
        screen.edit(field);
        screen.endEdit();
        assertEdited(false);

        screen.edit(field);
        final Page dialog = new Page(screen);
        dialog.add(new Button("yes", "YES"));
        screen.open(dialog);
        assertEdited(false);
        screen.closePage();

        screen.edit(field);
        fixture.getPage().setFocus(fixture.getOk());
        fixture.step();
        assertEdited(false);

        screen.edit(field);
        field.setEnabled(false);
        fixture.step();
        assertEdited(false);
        field.setEnabled(true);

        screen.edit(field);
        screen.close();
        assertEdited(false);
        assertThrows(IllegalStateException.class, () -> screen.edit(field));
        assertThrows(IllegalStateException.class, screen::endEdit);
        assertThrows(IllegalStateException.class, () -> screen.setPlatform(null));
    }

    /**
     * A listener that closes the screen when the text is accepted stops the update there.
     */
    @Test
    void testCloseOnAccept()
    {
        final UiScreen screen = fixture.getScreen();
        edit("A");
        screen.setListener(new UiListener()
        {
            @Override
            public void onActivated(Widget widget)
            {
                screen.close();
            }
        });
        state.press(Key.ENTER);
        fixture.move(TextFieldFixture.TEXT_X, TextFieldFixture.OK_Y);
        assertTrue(screen.isClosed());
        assertSame(field, fixture.getPage().getFocus());
        assertFalse(fixture.getEntry().isStarted());
    }
}
