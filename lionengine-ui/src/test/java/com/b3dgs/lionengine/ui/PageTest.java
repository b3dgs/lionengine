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

/**
 * Tests of {@link Page}: the widgets and their refusals, the axis, the wrap flag, the links and their refusals, and the
 * column and row placements (REQ-UI-002, REQ-UI-005, ADR-0198 decisions 3, 8 and 10, ADR-0201).
 */
final class PageTest
{
    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The screen. */
    private UiScreen screen;
    /** The page, of the screen. */
    private Page page;

    /**
     * Creates the screen and an empty page.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        screen = fixture.createScreen();
        page = new Page(screen);
    }

    /**
     * Closes the screen and releases the font.
     */
    @AfterEach
    void tearDown()
    {
        screen.close();
        fixture.close();
    }

    /**
     * A new page is vertical, wraps, has no widget and no focus, and belongs to its screen.
     */
    @Test
    void testDefaults()
    {
        assertSame(screen, page.getScreen());
        assertEquals(Page.Axis.VERTICAL, page.getAxis());
        assertTrue(page.isWrap());
        assertEquals(List.of(), page.getWidgets());
        assertNull(page.getFocus());
        assertThrows(IllegalArgumentException.class, () -> new Page(null));
    }

    /**
     * The axis and the wrap flag are set; a {@code null} axis is refused.
     */
    @Test
    void testAxisAndWrap()
    {
        page.setAxis(Page.Axis.HORIZONTAL);
        page.setWrap(false);

        assertEquals(Page.Axis.HORIZONTAL, page.getAxis());
        assertFalse(page.isWrap());
        assertThrows(IllegalArgumentException.class, () -> page.setAxis(null));
        assertEquals(Page.Axis.HORIZONTAL, page.getAxis());
    }

    /**
     * Widgets keep the order of their addition in a live unmodifiable view, and know their page.
     */
    @Test
    void testAdd()
    {
        final Label title = new Label("title", "TITLE");
        final Button play = new Button("play", "PLAY");
        final List<Widget> widgets = page.getWidgets();

        page.add(title);
        page.add(play);

        assertEquals(List.of(title, play), widgets);
        assertSame(page, title.getPage());
        assertSame(page, play.getPage());
        assertThrows(UnsupportedOperationException.class, () -> widgets.add(title));
    }

    /**
     * A {@code null} widget, a widget already in a page, an id used in another page of the screen and a button opening
     * a page of another screen are refused, and nothing changes: the id of a refused button stays free.
     */
    @Test
    void testAddRefused()
    {
        final Button play = new Button("play", "");
        page.add(play);
        final Page other = new Page(screen);
        final Button twin = new Button("play", "");
        try (UiScreen foreign = fixture.createScreen())
        {
            final Button lost = new Button("lost", "", new Page(foreign));

            assertThrows(IllegalArgumentException.class, () -> page.add(null));
            assertThrows(IllegalArgumentException.class, () -> page.add(play));
            assertThrows(IllegalArgumentException.class, () -> other.add(play));
            assertThrows(IllegalArgumentException.class, () -> other.add(twin));
            assertThrows(IllegalArgumentException.class, () -> other.add(lost));
        }
        assertEquals(List.of(play), page.getWidgets());
        assertEquals(List.of(), other.getWidgets());
        assertNull(twin.getPage());

        final Button free = new Button("lost", "");
        other.add(free);
        assertSame(other, free.getPage());
    }

    /**
     * A link needs both widgets in the page; {@code null} arguments are refused.
     */
    @Test
    void testLinkRefused()
    {
        final Button a = new Button("a", "");
        final Button b = new Button("b", "");
        page.add(a);
        final Page other = new Page(screen);
        other.add(b);
        final Button loose = new Button("loose", "");

        assertThrows(IllegalArgumentException.class, () -> page.link(null, Direction.UP, a));
        assertThrows(IllegalArgumentException.class, () -> page.link(a, null, a));
        assertThrows(IllegalArgumentException.class, () -> page.link(a, Direction.UP, null));
        assertThrows(IllegalArgumentException.class, () -> page.link(a, Direction.UP, b));
        assertThrows(IllegalArgumentException.class, () -> page.link(b, Direction.UP, a));
        assertThrows(IllegalArgumentException.class, () -> page.link(a, Direction.UP, loose));
        assertNull(a.getLink(Direction.UP));

        page.link(a, Direction.UP, a);
        assertSame(a, a.getLink(Direction.UP));
    }

    /**
     * A column places the visible widgets one under the other, a hidden one keeping its rectangle; placed again after
     * it is shown, it takes its row.
     */
    @Test
    void testColumn()
    {
        final Button a = new Button("a", "");
        final Button hidden = new Button("hidden", "");
        final Button b = new Button("b", "");
        page.add(a);
        page.add(hidden);
        page.add(b);
        hidden.setVisible(false);

        page.column(10, 20, 100, 12, 3);

        assertBounds(a, 10, 20, 100, 12);
        assertBounds(hidden, 0, 0, 1, 1);
        assertBounds(b, 10, 35, 100, 12);

        hidden.setVisible(true);
        page.column(10, 20, 100, 12, 0);
        assertBounds(hidden, 10, 32, 100, 12);
        assertBounds(b, 10, 44, 100, 12);
    }

    /**
     * A row places the visible widgets side by side, a hidden one keeping its rectangle.
     */
    @Test
    void testRow()
    {
        final Button a = new Button("a", "");
        final Button hidden = new Button("hidden", "");
        final Button b = new Button("b", "");
        page.add(a);
        page.add(hidden);
        page.add(b);
        hidden.setVisible(false);

        page.row(5, 6, 40, 10, 2);

        assertBounds(a, 5, 6, 40, 10);
        assertBounds(hidden, 0, 0, 1, 1);
        assertBounds(b, 47, 6, 40, 10);
    }

    /**
     * The gap of a widget is added before it in a column and in a row, not before the first visible one; {@link
     * Page#layout()} places the widgets again as the last call did, with those shown now (KIT-16, USE-8, ADR-0467).
     */
    @Test
    void testGapsAndLayout()
    {
        final Button a = new Button("a", "");
        final Button b = new Button("b", "");
        final Button c = new Button("c", "");
        page.add(a);
        page.add(b);
        page.layout();
        assertBounds(a, 0, 0, 1, 1);
        a.setGapBefore(7);
        b.setGapBefore(5);
        assertEquals(5, b.getGapBefore());
        assertEquals(0, c.getGapBefore());
        assertThrows(IllegalArgumentException.class, () -> b.setGapBefore(-1));

        page.column(10, 20, 100, 12, 3);
        assertBounds(a, 10, 20, 100, 12);
        assertBounds(b, 10, 40, 100, 12);
        page.add(c);
        a.setVisible(false);
        page.layout();
        assertBounds(b, 10, 20, 100, 12);
        assertBounds(c, 10, 35, 100, 12);

        a.setVisible(true);
        page.row(0, 0, 40, 10, 2);
        assertBounds(b, 47, 0, 40, 10);
        page.grid(0, 0, 2, 40, 10, 0);
        assertBounds(b, 40, 0, 40, 10);
        c.setBounds(1, 1, 1, 1);
        page.layout();
        assertBounds(c, 0, 10, 40, 10);
        assertEquals(2, page.getColumns());
    }

    /**
     * The game gives the focus to a widget of an open page, a disabled one passing it on; a widget of another page is
     * refused (KIT-16, USE-8, ADR-0467).
     */
    @Test
    void testSetFocus()
    {
        final Button a = new Button("a", "");
        final Button b = new Button("b", "");
        final Button c = new Button("c", "");
        page.add(a);
        page.add(b);
        page.add(c);
        screen.open(page);

        page.setFocus(b);
        assertSame(b, page.getFocus());
        b.setEnabled(false);
        page.setFocus(b);
        assertSame(c, page.getFocus());
        final Button loose = new Button("loose", "");
        assertThrows(IllegalArgumentException.class, () -> page.setFocus(loose));
        assertThrows(IllegalArgumentException.class, () -> page.setFocus(null));
        assertSame(c, page.getFocus());
    }

    /**
     * A page cleared frees the ids and the shortcut codes of its widgets, drops their links and keeps its placement; it
     * is refused while the page is in the stack (KIT-17, ADR-0467).
     */
    @Test
    void testClear()
    {
        final Button a = new Button("a", "");
        final Button b = new Button("b", "");
        a.setShortcut('A');
        page.add(a);
        page.add(b);
        page.link(a, Direction.UP, b);
        page.column(10, 20, 100, 12, 3);
        screen.open(page);
        screen.open(new Page(screen));
        assertThrows(IllegalStateException.class, page::clear);
        assertEquals(List.of(a, b), page.getWidgets());
        screen.closePage();
        screen.closePage();

        page.clear();
        assertEquals(List.of(), page.getWidgets());
        assertNull(page.getFocus());
        assertNull(a.getPage());
        assertNull(a.getLink(Direction.UP));
        final Button twin = new Button("a", "");
        twin.setShortcut('A');
        page.add(twin);
        page.layout();
        assertBounds(twin, 10, 20, 100, 12);
        final Page other = new Page(screen);
        other.add(b);
        assertSame(other, b.getPage());
    }

    /**
     * A size below 1 or a negative spacing is refused by the column and the row, and nothing changes.
     */
    @Test
    void testPlacementRefused()
    {
        final Button a = new Button("a", "");
        page.add(a);

        assertThrows(IllegalArgumentException.class, () -> page.column(0, 0, 0, 10, 0));
        assertThrows(IllegalArgumentException.class, () -> page.column(0, 0, 10, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> page.column(0, 0, 10, 10, -1));
        assertThrows(IllegalArgumentException.class, () -> page.row(0, 0, 0, 10, 0));
        assertThrows(IllegalArgumentException.class, () -> page.row(0, 0, 10, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> page.row(0, 0, 10, 10, -1));

        assertBounds(a, 0, 0, 1, 1);
    }

    /**
     * Checks the rectangle of a widget.
     *
     * @param widget The widget.
     * @param x The expected left edge.
     * @param y The expected top edge.
     * @param width The expected width.
     * @param height The expected height.
     */
    private static void assertBounds(Widget widget, int x, int y, int width, int height)
    {
        assertEquals(x, widget.getX());
        assertEquals(y, widget.getY());
        assertEquals(width, widget.getWidth());
        assertEquals(height, widget.getHeight());
    }
}
