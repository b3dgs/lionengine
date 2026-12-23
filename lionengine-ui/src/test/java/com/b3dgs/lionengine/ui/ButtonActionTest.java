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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests of the action given to a {@link Button} or an {@link ImageButton}: run once per activation by {@code confirm},
 * the pointer or a shortcut code, after the page of the button is opened and before the listener is told, which hears
 * nothing once the action closed the screen (REQ-UI-005, ADR-0477).
 */
final class ButtonActionTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Event of the action. */
    private static final String RUN = "run";
    /** Event of the listener. */
    private static final String TOLD = "told:";

    /** What happened, in order. */
    private final List<String> events = new ArrayList<>();
    /** The input. */
    private final UiInput input = new UiInput();
    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The screen. */
    private UiScreen screen;

    /**
     * Creates the screen, whose listener writes the activations it hears.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        screen = fixture.createScreen();
        screen.setListener(new UiListener()
        {
            @Override
            public void onActivated(Widget widget)
            {
                events.add(TOLD + widget.getId());
            }
        });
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
     * Opens a page of one widget.
     *
     * @param widget The widget.
     */
    private void open(Widget widget)
    {
        final Page page = new Page(screen);
        page.add(widget);
        screen.open(page);
    }

    /**
     * Plays one step with {@code confirm} pressed.
     */
    private void confirm()
    {
        input.setConfirmPressed(true);
        screen.update(input, STEP);
        input.setConfirmPressed(false);
    }

    /**
     * A button has no action by default; the action set is run before the listener is told, once per activation, and no
     * more once it is removed.
     */
    @Test
    void testButton()
    {
        final Button button = new Button("a", "");
        assertNull(button.getAction());
        final ButtonAction action = () -> events.add(RUN);
        button.setAction(action);
        assertSame(action, button.getAction());
        open(button);

        confirm();
        assertEquals(List.of(RUN, "told:a"), events);

        button.setAction(null);
        confirm();
        assertEquals(List.of(RUN, "told:a", "told:a"), events);
    }

    /**
     * An image button runs its action too, by its shortcut code and by a tap.
     */
    @Test
    void testImageButton()
    {
        final ImageButton button = new ImageButton("a", "");
        assertNull(button.getAction());
        final ButtonAction action = () -> events.add(RUN);
        button.setAction(action);
        assertSame(action, button.getAction());
        button.setShortcut('A');
        open(button);

        input.addShortcut('A');
        screen.update(input, STEP);
        assertEquals(List.of(RUN, "told:a"), events);

        input.clearShortcuts();
        input.setPointer(0.0, 0.0, true, false);
        input.setPrimary(true, false, true);
        screen.update(input, STEP);
        assertEquals(List.of(RUN, "told:a", RUN, "told:a"), events);
    }

    /**
     * The page of a button is open when its action runs, which may close it again.
     */
    @Test
    void testPageOpened()
    {
        final Page target = new Page(screen);
        target.add(new Button("b", ""));
        final Button button = new Button("a", "", target);
        final List<Page> tops = new ArrayList<>();
        button.setAction(() ->
        {
            tops.add(screen.getPage());
            screen.closePage();
        });
        open(button);

        confirm();

        assertSame(target, tops.get(0));
        assertSame(button, screen.getPage().getFocus());
        assertEquals(List.of("told:a"), events);
    }

    /**
     * An action that closes the screen ends the update: the listener is not told.
     */
    @Test
    void testScreenClosed()
    {
        final Button button = new Button("a", "");
        button.setAction(screen::close);
        open(button);

        confirm();

        assertEquals(List.of(), events);
        assertThrows(IllegalStateException.class, () -> screen.update(input, STEP));
    }
}
