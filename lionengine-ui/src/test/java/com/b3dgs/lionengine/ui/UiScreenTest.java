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

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of the focus navigation, the repeat of a held direction, the page stack and the listener of {@link UiScreen}
 * (REQ-UI-001, REQ-UI-002, REQ-UI-003, ADR-0198 decisions 2, 3, 5, 7 and 8, ADR-0200).
 */
final class UiScreenTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Number of buttons of the long page of the repeat tests. */
    private static final int LONG = 20;

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The screen. */
    private UiScreen screen;
    /** The listener. */
    private Recorder listener;
    /** The input, reused. */
    private UiInput input;

    /**
     * Creates the screen and its listener.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        screen = fixture.createScreen();
        listener = new Recorder();
        screen.setListener(listener);
        input = new UiInput();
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
     * Creates a page of buttons, one per id, in a column.
     *
     * @param ids The ids of the buttons.
     * @return The page.
     */
    private Page page(String... ids)
    {
        final Page page = new Page(screen);
        for (final String id : ids)
        {
            page.add(new Button(id, id));
        }
        page.column(0, 0, 100, 10, 0);
        return page;
    }

    /**
     * Creates the long page of the repeat tests, without wrap, and opens it.
     *
     * @return The page, focused on its first button.
     */
    private Page openLong()
    {
        final Page page = new Page(screen);
        for (int i = 0; i < LONG; i++)
        {
            page.add(new Button(String.valueOf(i), ""));
        }
        page.setWrap(false);
        screen.open(page);
        return page;
    }

    /**
     * Returns the index of the focused widget of the top page.
     *
     * @return The index in the page.
     */
    private int focusIndex()
    {
        final Page page = screen.getPage();
        return page.getWidgets().indexOf(page.getFocus());
    }

    /**
     * Returns the id of the focused widget of the top page.
     *
     * @return The id, {@code null} for no focus.
     */
    private String focusId()
    {
        final Widget focus = screen.getPage().getFocus();
        String id = null;
        if (focus != null)
        {
            id = focus.getId();
        }
        return id;
    }

    /**
     * Updates the screen with the directions given held, and no other.
     *
     * @param seconds The duration of the step.
     * @param held The directions held.
     */
    private void step(double seconds, Direction... held)
    {
        for (final Direction direction : Direction.values())
        {
            input.setHeld(direction, List.of(held).contains(direction));
        }
        screen.update(input, seconds);
    }

    /**
     * Presses a direction for one step, then releases it for one step.
     *
     * @param direction The direction.
     */
    private void press(Direction direction)
    {
        step(STEP, direction);
        step(STEP);
    }

    /**
     * Updates the screen with {@code confirm} pressed.
     */
    private void confirm()
    {
        input.setConfirmPressed(true);
        step(STEP);
        input.setConfirmPressed(false);
    }

    /**
     * Updates the screen with {@code back} pressed.
     */
    private void back()
    {
        input.setBackPressed(true);
        step(STEP);
        input.setBackPressed(false);
    }

    /**
     * Holds a direction from its press for a time, in steps of a duration.
     *
     * @param direction The direction.
     * @param seconds The duration of each step after the press.
     * @param steps The number of steps after the press.
     */
    private void hold(Direction direction, double seconds, int steps)
    {
        step(STEP, direction);
        for (int i = 0; i < steps; i++)
        {
            step(seconds, direction);
        }
    }

    /**
     * A page takes the focus of its first button when opened, without telling the listener; down and up move the focus
     * in the order of the page, wrapping at both ends, each move told once.
     */
    @Test
    void testFocusOrderWrap()
    {
        screen.open(page("a", "b", "c"));
        assertEquals("a", focusId());

        press(Direction.DOWN);
        assertEquals("b", focusId());
        press(Direction.DOWN);
        press(Direction.DOWN);
        assertEquals("a", focusId());
        press(Direction.UP);
        assertEquals("c", focusId());
        press(Direction.UP);
        assertEquals("b", focusId());

        assertEquals(List.of("focused:b", "focused:c", "focused:a", "focused:c", "focused:b"), listener.take());
    }

    /**
     * Without wrap, the focus stops at both ends and nothing is told there.
     */
    @Test
    void testFocusWithoutWrap()
    {
        final Page page = page("a", "b", "c");
        page.setWrap(false);
        screen.open(page);

        press(Direction.UP);
        assertEquals("a", focusId());
        press(Direction.DOWN);
        press(Direction.DOWN);
        press(Direction.DOWN);
        assertEquals("c", focusId());

        assertEquals(List.of("focused:b", "focused:c"), listener.take());
    }

    /**
     * On a horizontal page, left and right move the focus and up and down go to the focused button, which ignores
     * them; on a vertical page, left and right do nothing to a button.
     */
    @Test
    void testAxis()
    {
        final Page row = page("a", "b", "c");
        row.setAxis(Page.Axis.HORIZONTAL);
        screen.open(row);

        press(Direction.RIGHT);
        press(Direction.RIGHT);
        assertEquals("c", focusId());
        press(Direction.LEFT);
        press(Direction.UP);
        press(Direction.DOWN);
        assertEquals("b", focusId());

        final Page column = page("d", "e");
        screen.open(column);
        press(Direction.LEFT);
        press(Direction.RIGHT);
        assertEquals("d", focusId());

        assertEquals(List.of("focused:b", "focused:c", "focused:b"), listener.take());
    }

    /**
     * A disabled and a hidden button are skipped by the focus in both directions, and by the first focus of a page; a
     * label never takes the focus.
     */
    @Test
    void testSkipped()
    {
        final Page page = new Page(screen);
        final Label title = new Label("title", "TITLE");
        page.add(title);
        final Button disabled = new Button("disabled", "");
        disabled.setEnabled(false);
        page.add(disabled);
        page.add(new Button("a", ""));
        final Button hidden = new Button("hidden", "");
        hidden.setVisible(false);
        page.add(hidden);
        page.add(new Button("b", ""));
        screen.open(page);

        assertEquals("a", focusId());
        press(Direction.DOWN);
        assertEquals("b", focusId());
        press(Direction.DOWN);
        assertEquals("a", focusId());
        press(Direction.UP);
        assertEquals("b", focusId());

        assertEquals(List.of("focused:b", "focused:a", "focused:b"), listener.take());
    }

    /**
     * A link overrides the axis rule for its widget and direction, along and across the axis; a link to a widget that
     * is not focusable moves nothing.
     */
    @Test
    void testLinks()
    {
        final Page page = page("a", "b", "c", "d");
        final List<Widget> widgets = page.getWidgets();
        page.link(widgets.get(0), Direction.RIGHT, widgets.get(2));
        page.link(widgets.get(2), Direction.LEFT, widgets.get(0));
        page.link(widgets.get(0), Direction.DOWN, widgets.get(3));
        screen.open(page);

        press(Direction.RIGHT);
        assertEquals("c", focusId());
        press(Direction.LEFT);
        assertEquals("a", focusId());
        press(Direction.DOWN);
        assertEquals("d", focusId());
        press(Direction.UP);
        assertEquals("c", focusId());
        press(Direction.LEFT);
        widgets.get(2).setEnabled(false);
        press(Direction.RIGHT);
        assertEquals("a", focusId());

        assertEquals(List.of("focused:c", "focused:a", "focused:d", "focused:c", "focused:a"), listener.take());
    }

    /**
     * A page without focusable widget has no focus: directions and confirm do nothing; once a button becomes focusable,
     * the next update gives it the focus without telling the listener.
     */
    @Test
    void testNoFocusableWidget()
    {
        final Page page = new Page(screen);
        page.add(new Label("title", "TITLE"));
        final Button button = new Button("button", "");
        button.setEnabled(false);
        page.add(button);
        screen.open(page);
        assertNull(page.getFocus());

        press(Direction.DOWN);
        press(Direction.UP);
        confirm();
        assertNull(page.getFocus());
        assertEquals(List.of(), listener.take());

        button.setEnabled(true);
        step(STEP);
        assertSame(button, page.getFocus());
        assertEquals(List.of(), listener.take());
    }

    /**
     * A focused button made disabled passes the focus to the next focusable one at the next update, from the end back
     * to the start for the last one; a hidden one does the same; with no focusable button left, the page has no focus.
     * None of these is told.
     */
    @Test
    void testFocusPassedOn()
    {
        final Page page = page("a", "b", "c");
        screen.open(page);
        press(Direction.DOWN);
        listener.take();
        final List<Widget> widgets = page.getWidgets();

        widgets.get(1).setEnabled(false);
        step(STEP);
        assertEquals("c", focusId());
        widgets.get(2).setVisible(false);
        step(STEP);
        assertEquals("a", focusId());
        widgets.get(0).setEnabled(false);
        step(STEP);
        assertNull(page.getFocus());

        assertEquals(List.of(), listener.take());
    }

    /**
     * A button the listener disables when it is activated passes the focus on in the same update.
     */
    @Test
    void testFocusPassedOnAfterListener()
    {
        screen.setListener(new UiListener()
        {
            @Override
            public void onActivated(Widget widget)
            {
                widget.setEnabled(false);
            }
        });
        screen.open(page("a", "b"));

        confirm();

        assertEquals("b", focusId());
    }

    /**
     * A held direction moves once on its press, then at 0.4 s and every 0.1 s: held for 1 s, it moves 8 times, however
     * the steps divide the second.
     *
     * @param seconds The duration of a step.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        1.0 / 60.0, 0.05, 0.1, 0.2, 0.25, 0.5, 1.0
    })
    void testRepeat(double seconds)
    {
        openLong();

        hold(Direction.DOWN, seconds, (int) Math.round(1.0 / seconds));

        assertEquals(8, focusIndex());
        assertEquals(8, listener.take().size());
    }

    /**
     * The repeat starts at 0.4 s, not before, then comes every 0.1 s, counted over uneven steps.
     */
    @Test
    void testRepeatInstants()
    {
        openLong();

        hold(Direction.DOWN, STEP, 23);
        assertEquals(1, focusIndex());
        step(STEP, Direction.DOWN);
        assertEquals(2, focusIndex());
        step(0.05, Direction.DOWN);
        assertEquals(2, focusIndex());
        step(0.05, Direction.DOWN);
        assertEquals(3, focusIndex());
        step(0.03, Direction.DOWN);
        step(0.03, Direction.DOWN);
        step(0.03, Direction.DOWN);
        assertEquals(3, focusIndex());
        step(0.01, Direction.DOWN);
        assertEquals(4, focusIndex());
        step(0.35, Direction.DOWN);
        assertEquals(7, focusIndex());
    }

    /**
     * The last direction pressed wins while held; releasing it stops the repeat even though the other one stays held,
     * until a new press. Two directions pressed in the same step: the first in the order of {@link Direction} wins.
     */
    @Test
    void testLastPressedWins()
    {
        openLong();
        for (int i = 0; i < 10; i++)
        {
            press(Direction.DOWN);
        }
        assertEquals(10, focusIndex());

        step(STEP, Direction.DOWN);
        assertEquals(11, focusIndex());
        step(0.2, Direction.DOWN);
        step(STEP, Direction.DOWN, Direction.UP);
        assertEquals(10, focusIndex());
        step(0.4, Direction.DOWN, Direction.UP);
        assertEquals(9, focusIndex());
        step(0.1, Direction.DOWN, Direction.UP);
        assertEquals(8, focusIndex());

        step(1.0, Direction.DOWN);
        assertEquals(8, focusIndex());
        step(STEP);
        step(STEP, Direction.UP, Direction.DOWN);
        assertEquals(7, focusIndex());
    }

    /**
     * The repeat times are set per screen; a time that is not finite or not positive is refused, and nothing changes.
     */
    @Test
    void testRepeatTimes()
    {
        assertEquals(UiScreen.DEFAULT_REPEAT_DELAY, screen.getRepeatDelay());
        assertEquals(UiScreen.DEFAULT_REPEAT_INTERVAL, screen.getRepeatInterval());
        screen.setRepeat(0.2, 0.05);
        assertEquals(0.2, screen.getRepeatDelay());
        assertEquals(0.05, screen.getRepeatInterval());
        openLong();

        hold(Direction.DOWN, 0.1, 3);

        assertEquals(1 + 3, focusIndex());
        assertThrows(IllegalArgumentException.class, () -> screen.setRepeat(0.0, 0.1));
        assertThrows(IllegalArgumentException.class, () -> screen.setRepeat(Double.NaN, 0.1));
        assertThrows(IllegalArgumentException.class, () -> screen.setRepeat(Double.POSITIVE_INFINITY, 0.1));
        assertThrows(IllegalArgumentException.class, () -> screen.setRepeat(0.4, 0.0));
        assertThrows(IllegalArgumentException.class, () -> screen.setRepeat(0.4, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> screen.setRepeat(0.4, Double.POSITIVE_INFINITY));
        assertEquals(0.2, screen.getRepeatDelay());
        assertEquals(0.05, screen.getRepeatInterval());
    }

    /**
     * Changing the repeat times while a direction is held goes on from the instants already reached, without a burst
     * of moves.
     */
    @Test
    void testRepeatTimesWhileHeld()
    {
        openLong();
        hold(Direction.DOWN, 0.1, 6);
        assertEquals(4, focusIndex());

        screen.setRepeat(0.1, 0.01);
        step(0.0, Direction.DOWN);
        assertEquals(4, focusIndex());
        step(0.01, Direction.DOWN);
        assertEquals(5, focusIndex());
    }

    /**
     * A button given a page opens it, the page taking the focus of its first button; back closes it and gives the focus
     * back to the button; back on the only page tells the listener. Only the moves and the activation are told.
     */
    @Test
    void testStack()
    {
        final Page options = page("sound", "video", "return");
        final Page title = new Page(screen);
        title.add(new Button("play", "PLAY"));
        title.add(new Button("options", "OPTIONS", options));
        title.add(new Button("quit", "QUIT"));
        screen.open(title);

        press(Direction.DOWN);
        confirm();
        assertSame(options, screen.getPage());
        assertEquals("sound", focusId());
        press(Direction.DOWN);
        back();
        assertSame(title, screen.getPage());
        assertEquals("options", focusId());
        confirm();
        assertEquals("sound", focusId());
        back();
        back();
        assertSame(title, screen.getPage());

        assertEquals(List.of("focused:options",
                             "activated:options",
                             "focused:video",
                             "activated:options",
                             "back:play"),
                     listener.take());
    }

    /**
     * The opener disabled while its page is open passes the focus on when the page closes.
     */
    @Test
    void testOpenerDisabled()
    {
        final Page options = page("sound");
        final Page title = new Page(screen);
        final Button opener = new Button("options", "", options);
        title.add(opener);
        title.add(new Button("quit", ""));
        screen.open(title);
        confirm();

        opener.setEnabled(false);
        back();

        assertEquals("quit", focusId());
    }

    /**
     * A page opened by the game is closed by {@link UiScreen#closePage()} or back, the page under it keeping its focus;
     * closing the only page is refused.
     */
    @Test
    void testOpenAndClosePage()
    {
        assertNull(screen.getPage());
        final Page title = page("a", "b");
        final Page dialog = page("yes", "no");
        screen.open(title);
        press(Direction.DOWN);
        screen.open(dialog);
        assertEquals("yes", focusId());

        screen.closePage();
        assertSame(title, screen.getPage());
        assertEquals("b", focusId());
        screen.open(dialog);
        back();
        assertEquals("b", focusId());

        assertThrows(IllegalStateException.class, screen::closePage);
        assertSame(title, screen.getPage());
    }

    /**
     * A page given twice to the stack, of another screen, or {@code null}, is refused and nothing changes.
     */
    @Test
    void testOpenRefused()
    {
        final Page title = page("a");
        screen.open(title);
        try (UiScreen other = fixture.createScreen())
        {
            final Page foreign = new Page(other);

            assertThrows(IllegalArgumentException.class, () -> screen.open(title));
            assertThrows(IllegalArgumentException.class, () -> screen.open(foreign));
            assertThrows(IllegalArgumentException.class, () -> screen.open(null));
        }
        assertSame(title, screen.getPage());
    }

    /**
     * A button whose page is already in the stack opens nothing, and its activation is still told.
     */
    @Test
    void testButtonPageInStack()
    {
        final Page title = new Page(screen);
        final Page options = new Page(screen);
        title.add(new Button("options", "", options));
        options.add(new Button("title", "", title));
        screen.open(title);
        confirm();
        listener.take();

        confirm();

        assertSame(options, screen.getPage());
        assertEquals(List.of("activated:title"), listener.take());
    }

    /**
     * In one step, the directions move the focus, then confirm activates the widget focused, then back closes the page
     * it opened.
     */
    @Test
    void testStepOrder()
    {
        final Page options = page("sound");
        final Page title = new Page(screen);
        title.add(new Button("play", ""));
        title.add(new Button("options", "", options));
        screen.open(title);

        input.setConfirmPressed(true);
        input.setBackPressed(true);
        step(STEP, Direction.DOWN);

        assertSame(title, screen.getPage());
        assertEquals("options", focusId());
        assertEquals(List.of("focused:options", "activated:options"), listener.take());
    }

    /**
     * A listener that closes the screen stops the update: back pressed in the same step is not handled, and a later
     * update is refused.
     */
    @Test
    void testListenerClosesScreen()
    {
        final AtomicReference<Page> backed = new AtomicReference<>();
        screen.setListener(new UiListener()
        {
            @Override
            public void onActivated(Widget widget)
            {
                screen.close();
            }

            @Override
            public void onBack(Page page)
            {
                backed.set(page);
            }
        });
        screen.open(page("a"));

        input.setConfirmPressed(true);
        input.setBackPressed(true);
        screen.update(input, STEP);

        assertNull(backed.get());
        assertThrows(IllegalStateException.class, () -> screen.update(input, STEP));
    }

    /**
     * The listener cleared with {@code null} hears nothing; the default methods of a listener do nothing.
     */
    @Test
    void testListenerCleared()
    {
        final Page options = page("sound");
        final Page title = new Page(screen);
        title.add(new Button("options", "", options));
        title.add(new Button("quit", ""));
        screen.open(title);
        screen.setListener(new UiListener()
        {
            // Every default method
        });
        press(Direction.DOWN);
        press(Direction.UP);
        confirm();
        back();
        back();
        screen.setListener(null);

        press(Direction.DOWN);

        assertEquals(List.of(), listener.take());
        assertEquals("quit", focusId());
    }

    /**
     * An update without page does nothing.
     */
    @Test
    void testUpdateWithoutPage()
    {
        input.setConfirmPressed(true);
        input.setBackPressed(true);

        step(STEP, Direction.DOWN);

        assertNull(screen.getPage());
        assertEquals(List.of(), listener.take());
    }

    /**
     * A {@code null} input and a duration that is not finite or negative are refused, and the held direction is not
     * read.
     */
    @Test
    void testUpdateRefused()
    {
        screen.open(page("a", "b"));
        input.setHeld(Direction.DOWN, true);

        assertThrows(IllegalArgumentException.class, () -> screen.update(null, STEP));
        assertThrows(IllegalArgumentException.class, () -> screen.update(input, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> screen.update(input, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> screen.update(input, -STEP));

        assertEquals("a", focusId());
        screen.update(input, 0.0);
        assertEquals("b", focusId());
    }

    /**
     * Every change after the close is refused; a second close is harmless.
     */
    @Test
    void testClosed()
    {
        final Page page = page("a");
        screen.close();
        screen.close();

        assertThrows(IllegalStateException.class, () -> screen.update(input, STEP));
        assertThrows(IllegalStateException.class, () -> screen.open(page));
        assertThrows(IllegalStateException.class, screen::closePage);
        assertThrows(IllegalStateException.class, () -> screen.setListener(listener));
        assertThrows(IllegalStateException.class, () -> screen.setRepeat(0.4, 0.1));
    }

    /**
     * An update on another thread than the one of the first update is refused (ADR-0018).
     *
     * @throws InterruptedException If the test thread is interrupted.
     */
    @Test
    void testOtherThread() throws InterruptedException
    {
        screen.update(input, STEP);
        final AtomicReference<RuntimeException> failure = new AtomicReference<>();
        final Thread thread = new Thread(() ->
        {
            try
            {
                screen.update(input, STEP);
            }
            catch (final IllegalStateException exception)
            {
                failure.set(exception);
            }
        });

        thread.start();
        thread.join();

        assertTrue(failure.get() instanceof IllegalStateException);
    }
}
