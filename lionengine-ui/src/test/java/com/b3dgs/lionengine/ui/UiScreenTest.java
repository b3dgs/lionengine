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
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Tests of the focus navigation, the repeat of a held direction, the page stack, the listener and the pointer of
 * {@link UiScreen} (REQ-UI-001, REQ-UI-002, REQ-UI-003, REQ-UI-004, ADR-0198 decisions 2 to 5, 7 and 8, ADR-0201,
 * ADR-0203).
 *
 * <p>
 * Each rule of the pointer is checked with a mouse ({@code hover} {@code true}) and a finger ({@code false}). The
 * buttons of {@link #page(String...)} are 100 pixels wide and 10 high, one under the other from {@code (0, 0)}: the
 * pointer is over the first at {@link #ROW_A}, the second at {@link #ROW_B}, the third at {@link #ROW_C}, and over none
 * at {@link #OUTSIDE}.
 * </p>
 */
final class UiScreenTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Number of buttons of the long page of the repeat tests. */
    private static final int LONG = 20;
    /** Horizontal position of the pointer over the buttons. */
    private static final double MIDDLE = 50.0;
    /** Horizontal position of the pointer beside the buttons. */
    private static final double OUTSIDE = 150.0;
    /** Vertical position of the pointer over the first button. */
    private static final double ROW_A = 5.0;
    /** Vertical position of the pointer over the second button. */
    private static final double ROW_B = 15.0;
    /** Vertical position of the pointer over the third button. */
    private static final double ROW_C = 25.0;
    /** Event of the third button activated. */
    private static final String ACTIVATED_C = "activated:c";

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
     * the only page may be closed too: the screen then reads and draws nothing until a page is opened, the same one
     * included; closing without page is refused (KIT-5, ADR-0467).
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

        screen.closePage();
        assertNull(screen.getPage());
        assertThrows(IllegalStateException.class, screen::closePage);
        assertFalse(pointer(MIDDLE, ROW_A, true, true, false, true));
        back();
        listener.take();
        screen.open(title);
        assertSame(title, screen.getPage());
        assertEquals("a", focusId());
    }

    /**
     * {@link UiScreen#closePages()} goes back to the first page, each opener getting its focus back; it does nothing on
     * the first page nor without page.
     */
    @Test
    void testClosePages()
    {
        screen.closePages();
        final Page video = page("mode");
        final Page options = new Page(screen);
        options.add(new Button("sound", ""));
        options.add(new Button("video", "", video));
        final Page title = new Page(screen);
        title.add(new Button("play", ""));
        title.add(new Button("options", "", options));
        screen.open(title);
        press(Direction.DOWN);
        confirm();
        press(Direction.DOWN);
        confirm();
        assertSame(video, screen.getPage());

        screen.closePages();
        assertSame(title, screen.getPage());
        assertEquals("options", focusId());
        screen.closePages();
        assertSame(title, screen.getPage());
    }

    /**
     * A page closed while the pointer holds one of its widgets ends the press, the page cleared or not.
     */
    @Test
    void testCloseWhileCaptured()
    {
        final Page page = page("a", "b", "c");
        screen.open(page);
        pressAt(ROW_A, false);
        listener.take();
        screen.closePage();
        page.clear();

        assertTrue(dragTo(MIDDLE, ROW_A, false));
        assertNull(screen.getCaptured());
        releaseAt(MIDDLE, ROW_A, false);
        assertEquals(List.of(), listener.take());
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

    /**
     * Updates the screen with the pointer inside the frame and the primary button given; the directions keep their
     * state.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     * @param pressed {@code true} if pressed in this step.
     * @param held {@code true} if held.
     * @param released {@code true} if released in this step.
     * @return The flag returned by the update.
     */
    private boolean pointer(double x, double y, boolean hover, boolean pressed, boolean held, boolean released)
    {
        input.setPointer(x, y, true, hover);
        input.setPrimary(pressed, held, released);
        return screen.update(input, STEP);
    }

    /**
     * Presses the primary button over the buttons.
     *
     * @param y The vertical position.
     * @param hover {@code true} for a mouse.
     * @return The flag returned by the update.
     */
    private boolean pressAt(double y, boolean hover)
    {
        return pointer(MIDDLE, y, hover, true, true, false);
    }

    /**
     * Moves the pointer with the primary button held.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param hover {@code true} for a mouse.
     * @return The flag returned by the update.
     */
    private boolean dragTo(double x, double y, boolean hover)
    {
        return pointer(x, y, hover, false, true, false);
    }

    /**
     * Releases the primary button.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param hover {@code true} for a mouse.
     * @return The flag returned by the update.
     */
    private boolean releaseAt(double x, double y, boolean hover)
    {
        return pointer(x, y, hover, false, false, true);
    }

    /**
     * Moves the pointer without the primary button.
     *
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param hover {@code true} for a mouse.
     * @return The flag returned by the update.
     */
    private boolean moveTo(double x, double y, boolean hover)
    {
        return pointer(x, y, hover, false, false, false);
    }

    /**
     * Returns the events expected for a mouse, or for a finger, which hovers nothing.
     *
     * @param hover {@code true} for a mouse.
     * @param mouse The events of a mouse.
     * @param finger The events of a finger.
     * @return The events expected.
     */
    private static List<String> expected(boolean hover, List<String> mouse, List<String> finger)
    {
        final List<String> events;
        if (hover)
        {
            events = mouse;
        }
        else
        {
            events = finger;
        }
        return events;
    }

    /**
     * A press on a button captures it and gives it the focus (told for the mouse that entered it, not for the press);
     * the release over it activates it once; the flag is {@code true} on every step of the gesture.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testPressAndRelease(boolean hover)
    {
        screen.open(page("a", "b", "c"));

        assertTrue(pressAt(ROW_C, hover));
        assertEquals("c", screen.getCaptured().getId());
        assertEquals("c", focusId());
        assertTrue(dragTo(MIDDLE, ROW_C, hover));
        assertEquals(expected(hover, List.of("focused:c"), List.of()), listener.take());
        assertTrue(releaseAt(MIDDLE, ROW_C, hover));

        assertNull(screen.getCaptured());
        assertEquals(List.of(ACTIVATED_C), listener.take());
    }

    /**
     * Sliding off a captured button and releasing elsewhere activates nothing; the flag stays {@code true} until the
     * release, the step of the release included. Sliding off then back onto the button and releasing over it
     * activates it.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testSlideOff(boolean hover)
    {
        screen.open(page("a", "b", "c"));

        assertTrue(pressAt(ROW_B, hover));
        assertTrue(dragTo(OUTSIDE, ROW_B, hover));
        assertEquals("b", screen.getCaptured().getId());
        assertTrue(releaseAt(OUTSIDE, ROW_B, hover));
        assertNull(screen.getCaptured());
        assertFalse(moveTo(OUTSIDE, ROW_B, hover));
        assertEquals(expected(hover, List.of("focused:b"), List.of()), listener.take());

        assertTrue(pressAt(ROW_A, hover));
        assertTrue(dragTo(OUTSIDE, ROW_A, hover));
        assertTrue(dragTo(MIDDLE, ROW_A, hover));
        assertTrue(releaseAt(MIDDLE, ROW_A, hover));

        assertEquals(expected(hover, List.of("focused:a", "activated:a"), List.of("activated:a")), listener.take());
    }

    /**
     * A release over another button than the one captured activates nothing; while a widget is captured, a mouse
     * entering another button does not move the focus.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testReleaseOverOther(boolean hover)
    {
        screen.open(page("a", "b", "c"));

        pressAt(ROW_A, hover);
        dragTo(MIDDLE, ROW_B, hover);
        assertEquals("a", focusId());
        assertTrue(releaseAt(MIDDLE, ROW_B, hover));
        moveTo(MIDDLE, ROW_B, hover);

        assertEquals("a", focusId());
        assertEquals(List.of(), listener.take());
    }

    /**
     * A press and its release in one step are a tap, which activates the button under the pointer.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testTap(boolean hover)
    {
        screen.open(page("a", "b", "c"));

        assertTrue(pointer(MIDDLE, ROW_C, hover, true, false, true));

        assertNull(screen.getCaptured());
        assertEquals("c", focusId());
        assertEquals(expected(hover, List.of("focused:c", ACTIVATED_C), List.of(ACTIVATED_C)), listener.take());
    }

    /**
     * A finger lifted is flagged outside the frame at the step of its release, its position still where it touched:
     * the release activates the widget captured under it, and a tap within one step too (KIT-1, ADR-0467).
     *
     * @param hover {@code true} for a pointer said to hover, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testFingerLifted(boolean hover)
    {
        screen.open(page("a", "b", "c"));

        pressAt(ROW_C, hover);
        listener.take();
        input.setPointer(MIDDLE, ROW_C, false, hover);
        input.setPrimary(false, false, true);
        assertTrue(screen.update(input, STEP));
        assertNull(screen.getCaptured());
        assertEquals(List.of(ACTIVATED_C), listener.take());

        input.setPrimary(false, false, false);
        assertFalse(screen.update(input, STEP));
        input.setPrimary(true, false, true);
        assertTrue(screen.update(input, STEP));
        assertEquals(1, listener.take().stream().filter(ACTIVATED_C::equals).count());
    }

    /**
     * A pointer flagged outside the frame activates nothing without a gesture of the screen: a finger lifted that
     * pressed beside the widgets then slid over one, and a finger lifted off the widget it pressed.
     *
     * @param hover {@code true} for a pointer said to hover, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testFingerLiftedElsewhere(boolean hover)
    {
        screen.open(page("a", "b", "c"));

        pressAt(ROW_A, hover);
        listener.take();
        input.setPointer(MIDDLE, ROW_B, false, hover);
        input.setPrimary(false, false, true);
        assertTrue(screen.update(input, STEP));
        assertEquals(List.of(), listener.take());

        pointer(OUTSIDE, ROW_B, hover, true, true, false);
        input.setPointer(MIDDLE, ROW_B, false, hover);
        input.setPrimary(false, false, true);
        assertFalse(screen.update(input, STEP));
        assertEquals(List.of(), listener.take());
    }

    /**
     * A press on a label, on a disabled button or beside the widgets captures nothing and moves no focus; the flag is
     * {@code true} over the label and the disabled button, which are visible, and {@code false} beside them and with
     * a press held outside the frame; a hidden button is not under the pointer.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testPressIgnored(boolean hover)
    {
        final Page page = new Page(screen);
        page.add(new Label("title", ""));
        final Button off = new Button("off", "");
        off.setEnabled(false);
        page.add(off);
        page.add(new Button("on", ""));
        page.column(0, 0, 100, 10, 0);
        final Button hidden = new Button("hidden", "");
        hidden.setBounds(0, 0, 100, 10);
        hidden.setVisible(false);
        page.add(hidden);
        screen.open(page);

        assertTrue(pointer(MIDDLE, ROW_A, hover, true, false, true));
        assertTrue(pointer(MIDDLE, ROW_B, hover, true, false, true));
        assertFalse(pointer(OUTSIDE, ROW_C, hover, true, false, true));
        input.setPointer(MIDDLE, ROW_C, false, hover);
        input.setPrimary(true, true, false);
        assertFalse(screen.update(input, STEP));

        assertNull(screen.getCaptured());
        assertEquals("on", focusId());
        assertEquals(List.of(), listener.take());
    }

    /**
     * A mouse entering a button gives it the focus, told once while the mouse stays over it; leaving the buttons keeps
     * the focus; a direction moves the focus away from the button under a resting mouse, which does not take it back.
     * A finger that moves without pressing moves no focus.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testHover(boolean hover)
    {
        screen.open(page("a", "b", "c"));

        assertTrue(moveTo(MIDDLE, ROW_B, hover));
        assertTrue(moveTo(MIDDLE + 1.0, ROW_B, hover));
        assertEquals(expected(hover, List.of("b"), List.of("a")), List.of(focusId()));
        assertFalse(moveTo(OUTSIDE, ROW_C, hover));
        assertEquals(expected(hover, List.of("b"), List.of("a")), List.of(focusId()));
        moveTo(MIDDLE, ROW_B, hover);
        input.setHeld(Direction.DOWN, true);
        moveTo(MIDDLE, ROW_B, hover);
        input.setHeld(Direction.DOWN, false);
        moveTo(MIDDLE, ROW_B, hover);

        assertEquals(expected(hover, List.of("c"), List.of("b")), List.of(focusId()));
        assertEquals(expected(hover, List.of("focused:b", "focused:c"), List.of("focused:b")), listener.take());
    }

    /**
     * The focus is hidden after a press without hover, beside the widgets too, until the next direction or
     * {@code confirm}; a mouse press keeps it shown.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testFocusShown(boolean hover)
    {
        screen.open(page("a", "b"));
        assertTrue(screen.isFocusShown());

        pointer(MIDDLE, ROW_B, hover, true, false, true);
        assertEquals(hover, screen.isFocusShown());
        moveTo(OUTSIDE, ROW_B, hover);
        assertEquals(hover, screen.isFocusShown());
        input.setHeld(Direction.UP, true);
        moveTo(OUTSIDE, ROW_B, hover);
        input.setHeld(Direction.UP, false);
        assertTrue(screen.isFocusShown());

        pointer(OUTSIDE, ROW_B, hover, true, false, true);
        assertEquals(hover, screen.isFocusShown());
        input.setConfirmPressed(true);
        moveTo(OUTSIDE, ROW_B, hover);
        input.setConfirmPressed(false);
        assertTrue(screen.isFocusShown());
    }

    /**
     * The focus hidden by the press of a finger comes back when a mouse enters a focusable widget: not while the mouse
     * is beside the widgets or over a label, and also when the widget entered has the focus already, which is not told
     * again.
     */
    @Test
    void testHoverShowsFocus()
    {
        final Page page = new Page(screen);
        page.add(new Button("a", "a"));
        page.add(new Button("b", "b"));
        page.add(new Label("title", "TITLE"));
        page.column(0, 0, 100, 10, 0);
        screen.open(page);

        pointer(MIDDLE, ROW_B, false, true, false, true);
        assertFalse(screen.isFocusShown());
        assertEquals("b", focusId());
        listener.take();

        moveTo(OUTSIDE, ROW_B, true);
        assertFalse(screen.isFocusShown());
        moveTo(MIDDLE, ROW_C, true);
        assertFalse(screen.isFocusShown());
        moveTo(MIDDLE, ROW_A, true);
        assertTrue(screen.isFocusShown());
        assertEquals("a", focusId());
        assertEquals(List.of("focused:a"), listener.take());

        pointer(MIDDLE, ROW_A, false, true, false, true);
        assertFalse(screen.isFocusShown());
        listener.take();
        moveTo(MIDDLE, ROW_A, true);
        assertTrue(screen.isFocusShown());
        assertEquals("a", focusId());
        assertEquals(List.of(), listener.take());
    }

    /**
     * A press and a direction in one step: the press captures its button, then the direction moves the focus from it
     * and shows it; the capture is kept and the release over the button activates it.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testPressAndDirection(boolean hover)
    {
        screen.open(page("a", "b", "c"));
        input.setHeld(Direction.DOWN, true);

        pressAt(ROW_A, hover);
        input.setHeld(Direction.DOWN, false);

        assertEquals("a", screen.getCaptured().getId());
        assertEquals("b", focusId());
        assertTrue(screen.isFocusShown());
        releaseAt(MIDDLE, ROW_A, hover);
        assertEquals(List.of("focused:b", "activated:a"), listener.take());
    }

    /**
     * The flag of the update: {@code false} without page; {@code true} over a visible widget of the top page;
     * {@code false} beside the widgets, for a press there too; {@code true} through a gesture slid off its widget,
     * its release included, then {@code false}.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testReturnedFlag(boolean hover)
    {
        assertFalse(pressAt(ROW_A, hover));
        assertFalse(releaseAt(MIDDLE, ROW_A, hover));
        screen.open(page("a", "b"));

        assertTrue(moveTo(MIDDLE, ROW_B, hover));
        assertFalse(moveTo(OUTSIDE, ROW_B, hover));
        assertFalse(pointer(OUTSIDE, ROW_B, hover, true, true, false));
        assertFalse(releaseAt(OUTSIDE, ROW_B, hover));
        assertTrue(pressAt(ROW_B, hover));
        assertTrue(dragTo(OUTSIDE, ROW_C, hover));
        assertTrue(releaseAt(OUTSIDE, ROW_C, hover));
        assertFalse(moveTo(OUTSIDE, ROW_C, hover));
    }

    /**
     * A captured button made hidden, made disabled, or no longer on the top page loses the capture at the next update
     * without activation; the gesture stays the screen's until the release (the flag {@code true} beside the widgets).
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testCaptureLost(boolean hover)
    {
        final Page other = page("x", "y", "z");
        final Page page = page("a", "b", "c");
        screen.open(page);
        final Widget b = page.getWidgets().get(1);
        final Widget c = page.getWidgets().get(2);

        pressAt(ROW_B, hover);
        b.setVisible(false);
        assertTrue(dragTo(OUTSIDE, ROW_B, hover));
        assertNull(screen.getCaptured());
        assertTrue(dragTo(OUTSIDE, ROW_B, hover));
        assertTrue(releaseAt(OUTSIDE, ROW_B, hover));
        assertFalse(moveTo(OUTSIDE, ROW_B, hover));

        pressAt(ROW_C, hover);
        c.setEnabled(false);
        assertTrue(releaseAt(MIDDLE, ROW_C, hover));

        b.setVisible(true);
        pressAt(ROW_A, hover);
        screen.open(other);
        assertTrue(dragTo(OUTSIDE, ROW_A, hover));
        assertNull(screen.getCaptured());
        assertTrue(releaseAt(MIDDLE, ROW_A, hover));

        final List<String> events = listener.take();
        assertFalse(events.contains("activated:a"));
        assertFalse(events.contains("activated:b"));
        assertFalse(events.contains(ACTIVATED_C));
        assertFalse(events.contains("activated:x"));
    }

    /**
     * A capture whose primary button is neither held nor released in a step (a release the game missed) ends without
     * activation; a later release over the button activates nothing.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testCaptureEndedUnheld(boolean hover)
    {
        screen.open(page("a", "b"));

        pressAt(ROW_B, hover);
        assertTrue(moveTo(MIDDLE, ROW_B, hover));
        assertNull(screen.getCaptured());
        releaseAt(MIDDLE, ROW_B, hover);

        assertEquals(expected(hover, List.of("focused:b"), List.of()), listener.take());
    }

    /**
     * A tap on a button given a page opens it, the focus on its first button, then tells the listener; after a finger,
     * the focus of the new page stays hidden until a direction.
     *
     * @param hover {@code true} for a mouse, {@code false} for a finger.
     */
    @ParameterizedTest
    @ValueSource(booleans =
    {
        true, false
    })
    void testTapOpensPage(boolean hover)
    {
        final Page options = page("sound", "music");
        final Page title = new Page(screen);
        title.add(new Button("options", "", options));
        title.column(0, 0, 100, 10, 0);
        screen.open(title);

        pointer(MIDDLE, ROW_A, hover, true, false, true);

        assertSame(options, screen.getPage());
        assertEquals("sound", focusId());
        assertEquals(hover, screen.isFocusShown());
        assertEquals(List.of("activated:options"), listener.take());
    }

    /**
     * A listener that closes the screen when the mouse enters a button stops the update before the press; one that
     * closes it at the activation of a tap stops it before back.
     */
    @Test
    void testPointerListenerClosesScreen()
    {
        final AtomicReference<Page> backed = new AtomicReference<>();
        screen.setListener(new UiListener()
        {
            @Override
            public void onFocused(Widget widget)
            {
                screen.close();
            }

            @Override
            public void onBack(Page page)
            {
                backed.set(page);
            }
        });
        screen.open(page("a", "b"));

        assertTrue(pressAt(ROW_B, true));
        assertNull(screen.getCaptured());
        assertThrows(IllegalStateException.class, () -> screen.update(input, STEP));
    }

    /**
     * A listener that closes the screen at the activation of a tap stops the update: back pressed in the same step is
     * not handled.
     */
    @Test
    void testTapListenerClosesScreen()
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
        input.setBackPressed(true);

        assertTrue(pointer(MIDDLE, ROW_A, false, true, false, true));

        assertNull(backed.get());
        assertNull(screen.getCaptured());
    }
}
