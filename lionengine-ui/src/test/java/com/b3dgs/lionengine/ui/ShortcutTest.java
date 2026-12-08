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

import com.b3dgs.lionengine.AllocationMeasure;
import com.b3dgs.lionengine.render.CommandBuffer;

/**
 * Tests of the shortcut codes of {@link UiScreen}: a code of the input activates the enabled, visible widget of the top
 * page that has it as {@code confirm} would, without moving the focus nor showing it, in the order of the codes, the
 * top page read again for each; a hidden or disabled widget and an unknown code do nothing; two widgets of a page with
 * one code are refused; no allocation per update (REQ-UI-007, ADR-0272 decision 10, ADR-0276).
 */
final class ShortcutTest
{
    /** Duration of a step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Code of the move command. */
    private static final int MOVE = 'M';
    /** Code of the stop command. */
    private static final int STOP = 'S';
    /** Code of the build command. */
    private static final int BUILD = 'B';
    /** Code of the farm command, on the build page. */
    private static final int FARM = 'F';
    /** Code of the toggle. */
    private static final int TOGGLE = 'T';
    /** Code of the choice. */
    private static final int CHOICE = 'C';
    /** Code of the slider. */
    private static final int SLIDER = 'V';
    /** Code of the list. */
    private static final int LIST = 'L';
    /** Code that no widget has. */
    private static final int UNKNOWN = 'Z';
    /** Updates of a round of the allocation test. */
    private static final int STEPS = 1000;
    /** Bytes tolerated for the measurement itself: far below one allocation per step. */
    private static final long ALLOCATION_TOLERANCE = 1024L;

    /** The backend, cache and font. */
    private UiFixture fixture;
    /** The screen. */
    private UiScreen screen;
    /** The listener. */
    private Recorder recorder;
    /** The input. */
    private UiInput input;
    /** The page of the commands. */
    private Page commands;
    /** The move button, focused first. */
    private ImageButton move;
    /** The stop button. */
    private Button stop;
    /** The build button, which opens the build page. */
    private ImageButton build;
    /** The page opened by the build button. */
    private Page buildPage;

    /**
     * Creates a screen with a page of commands and a build page.
     */
    @BeforeEach
    void setUp()
    {
        fixture = new UiFixture();
        screen = fixture.createScreen();
        recorder = new Recorder();
        screen.setListener(recorder);
        input = new UiInput();
        buildPage = new Page(screen);
        final ImageButton farm = new ImageButton("farm", "FARM");
        farm.setShortcut(FARM);
        buildPage.add(farm);
        buildPage.add(new ImageButton("hall", "HALL"));
        commands = new Page(screen);
        move = new ImageButton("move", "MOVE");
        move.setShortcut(MOVE);
        commands.add(move);
        stop = new Button("stop", "STOP");
        commands.add(stop);
        stop.setShortcut(STOP);
        build = new ImageButton("build", "BUILD", buildPage);
        build.setShortcut(BUILD);
        commands.add(build);
        commands.row(0, 0, 32, 32, 6);
        buildPage.row(0, 0, 32, 32, 6);
        screen.open(commands);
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
     * Plays one step with shortcut codes pressed.
     *
     * @param codes The codes, in order.
     */
    private void keys(int... codes)
    {
        input.clearShortcuts();
        for (final int code : codes)
        {
            input.addShortcut(code);
        }
        screen.update(input, STEP);
        input.clearShortcuts();
    }

    /**
     * A code activates its button, which the listener hears, without moving the focus; a button with a page opens it,
     * and the next code of the step is looked for in that page.
     */
    @Test
    void testButtons()
    {
        keys(STOP);
        assertEquals(List.of("activated:stop"), recorder.take());
        assertSame(move, commands.getFocus());

        keys(BUILD, FARM, STOP);
        assertEquals(List.of("activated:build", "activated:farm"), recorder.take());
        assertSame(buildPage, screen.getPage());
        assertSame(buildPage.getWidgets().get(0), buildPage.getFocus());

        keys(MOVE);
        assertEquals(List.of(), recorder.take());
        input.setBackPressed(true);
        screen.update(input, STEP);
        input.setBackPressed(false);
        assertSame(commands, screen.getPage());
        assertSame(build, commands.getFocus());
    }

    /**
     * A code neither moves the focus nor shows it: after a finger hid it, it stays hidden.
     */
    @Test
    void testFocusNotShown()
    {
        input.setPointer(40.0, 10.0, true, false);
        input.setPrimary(true, true, false);
        screen.update(input, STEP);
        input.setPrimary(false, false, true);
        screen.update(input, STEP);
        input.setPrimary(false, false, false);
        input.setPointer(0.0, 0.0, false, false);
        assertEquals(List.of("activated:stop"), recorder.take());
        assertFalse(screen.isFocusShown());

        keys(MOVE);
        assertEquals(List.of("activated:move"), recorder.take());
        assertSame(stop, commands.getFocus());
        assertFalse(screen.isFocusShown());
    }

    /**
     * A hidden or disabled widget is not activated by its code, nor is anything by a code that no widget has; shown
     * and enabled again, the widget is.
     */
    @Test
    void testHiddenDisabledUnknown()
    {
        stop.setVisible(false);
        move.setEnabled(false);
        keys(STOP, MOVE, UNKNOWN);
        assertEquals(List.of(), recorder.take());

        stop.setVisible(true);
        move.setEnabled(true);
        keys(STOP, MOVE);
        assertEquals(List.of("activated:stop", "activated:move"), recorder.take());
    }

    /**
     * On value widgets and a list, a code acts as {@code confirm}: a toggle flips, a choice goes to its next value, a
     * list activates its selected row, a slider does nothing.
     */
    @Test
    void testValueWidgetsAndList()
    {
        final Page values = new Page(screen);
        final Toggle toggle = new Toggle("toggle", "CRT", "OFF", "ON");
        toggle.setShortcut(TOGGLE);
        values.add(toggle);
        final Choice choice = new Choice("choice", "SPEED", "SLOW", "FAST");
        choice.setShortcut(CHOICE);
        values.add(choice);
        final Slider slider = new Slider("slider", "VOLUME", 0, 10);
        slider.setShortcut(SLIDER);
        values.add(slider);
        final ListBox list = new ListBox("list", new Rows(3), 10);
        list.setShortcut(LIST);
        values.add(list);
        values.column(0, 0, 200, 30, 2);
        screen.open(values);
        list.setSelected(2);

        keys(TOGGLE, CHOICE, SLIDER, LIST);

        assertEquals(List.of("changed:toggle", "changed:choice", "activated:list"), recorder.take());
        assertTrue(toggle.isOn());
        assertEquals(1, choice.getIndex());
        assertEquals(0, slider.getValue());
        assertSame(toggle, values.getFocus());

        final ListBox empty = new ListBox("empty", new Rows(0), 10);
        empty.setShortcut(UNKNOWN);
        values.add(empty);
        keys(UNKNOWN);
        assertEquals(List.of(), recorder.take());
    }

    /**
     * Two widgets of a page with one code are refused when added and when the code is set, nothing changed; widgets of
     * two pages may share a code, and every widget may have none.
     */
    @Test
    void testDuplicateRefused()
    {
        final Button other = new Button("other", "OTHER");
        other.setShortcut(MOVE);
        assertThrows(IllegalArgumentException.class, () -> commands.add(other));
        assertEquals(3, commands.getWidgets().size());
        assertNull(other.getPage());
        assertThrows(IllegalArgumentException.class, () -> stop.setShortcut(MOVE));
        assertEquals(STOP, stop.getShortcut());

        stop.setShortcut(STOP);
        stop.setShortcut(Widget.NO_SHORTCUT);
        build.setShortcut(Widget.NO_SHORTCUT);
        assertEquals(Widget.NO_SHORTCUT, stop.getShortcut());
        final Button hall = new Button("hall2", "HALL");
        hall.setShortcut(FARM);
        commands.add(hall);
        assertEquals(FARM, hall.getShortcut());
        keys(FARM);
        assertEquals(List.of("activated:hall2"), recorder.take());
    }

    /**
     * A listener that closes the screen stops the codes after it.
     */
    @Test
    void testClosedByListener()
    {
        screen.setListener(new UiListener()
        {
            @Override
            public void onActivated(Widget widget)
            {
                recorder.onActivated(widget);
                screen.close();
            }
        });
        keys(STOP, MOVE);
        assertEquals(List.of("activated:stop"), recorder.take());
    }

    /**
     * Updates with codes pressed and frames allocate nothing: at least one allocation per step would be at least 16
     * bytes per step.
     */
    @Test
    void testNoAllocation()
    {
        screen.setListener(null);
        final CommandBuffer buffer = new CommandBuffer(320, 180, 64);
        final int[] result = new int[1];
        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < STEPS; i++)
            {
                input.clearShortcuts();
                input.addShortcut(STOP);
                input.addShortcut(MOVE);
                input.addShortcut(UNKNOWN);
                screen.update(input, STEP);
                buffer.clear();
                screen.render(buffer, 0);
                result[0] += buffer.size();
            }
        }, ALLOCATION_TOLERANCE);

        assertTrue(allocated < ALLOCATION_TOLERANCE, () -> "Allocated bytes: " + allocated);
        assertTrue(result[0] > 0);
    }
}
