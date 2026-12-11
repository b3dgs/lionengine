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
package com.b3dgs.lionengine.examples.ui;

import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.TextureStore;
import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Direction;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Stepper;
import com.b3dgs.lionengine.ui.UiInput;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.UiTheme;
import com.b3dgs.lionengine.ui.Widget;

/**
 * Plays a page of two {@link Stepper}s, a count with no bound and a speed with a minimum only, with the keys then a
 * finger, driven by a script: the numbers a slider cannot hold because it needs both its bounds (REQ-UI-005,
 * REQ-EDIT-004, ADR-0198, ADR-0207, ADR-0347).
 *
 * <p>
 * The game builds the page and writes the text of each value itself, in the {@link UiListener} told once per change
 * ({@code onChanged}): a stepper keeps no value text of its own, and the text is a {@link StringBuilder} the game
 * changes in place. Right and left step the focused stepper by its step, a held direction repeating as for a slider:
 * the count goes to 3 by three presses of right, then to 6 by right held half a second (on its press, at 0.4 s and at
 * 0.5 s). Down moves to the speed, whose left press at its minimum {@value #SPEED_MIN} changes nothing and is told to
 * no one, and whose right press goes to {@value #SPEED_STEP}. A finger then taps the {@code +} part of the speed, 10,
 * and holds the {@code -} part of the count half a second, which steps it down three times, to 3. A frame is drawn
 * then: the two parts of each stepper, its label and its value text between the parts.
 * </p>
 *
 * @since 11.0.0
 */
public final class StepperExample
{
    /** Layer of the fills and the parts; the texts are drawn on the layer above. */
    public static final int LAYER = 10;
    /** Id of the count stepper. */
    public static final String COUNT = "count";
    /** Id of the speed stepper. */
    public static final String SPEED = "speed";
    /** Id of the return button. */
    public static final String RETURN = "return";
    /** Lowest speed: the speed has no highest one. */
    public static final int SPEED_MIN = 0;
    /** Step of the speed. */
    public static final int SPEED_STEP = 5;
    /** Left edge of the widgets, in pixels of the frame. */
    static final int LEFT = 60;
    /** Top edge of the first widget, in pixels of the frame. */
    static final int TOP = 40;
    /** Width of a widget, in pixels. */
    static final int WIDTH = 200;
    /** Height of a widget, in pixels: the parts are squares of this size. */
    static final int HEIGHT = 14;
    /** Space between two widgets, in pixels. */
    static final int SPACING = 4;

    /** Duration of an update step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Steps a direction or a finger stays held after its press: half a second. */
    private static final int HOLD_STEPS = 30;
    /** Presses of right on the count before it is held. */
    private static final int COUNT_PRESSES = 3;
    /** Horizontal position of the finger over the {@code -} part of a stepper. */
    private static final double MINUS_X = LEFT + WIDTH / 2.0 + 4.0;
    /** Horizontal position of the finger over the {@code +} part of a stepper. */
    private static final double PLUS_X = LEFT + WIDTH - 4.0;
    /** Vertical position of the finger over the count, the first row. */
    private static final double COUNT_Y = TOP + HEIGHT / 2.0;
    /** Vertical position of the finger over the speed, the second row. */
    private static final double SPEED_Y = TOP + HEIGHT + SPACING + HEIGHT / 2.0;

    /**
     * Private constructor.
     */
    private StepperExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Presses a direction, holds it for some steps, then releases it.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param direction The direction.
     * @param steps The steps after the step of the press.
     */
    private static void hold(UiScreen screen, UiInput input, Direction direction, int steps)
    {
        input.setHeld(direction, true);
        for (int i = 0; i <= steps; i++)
        {
            screen.update(input, STEP);
        }
        input.setHeld(direction, false);
        screen.update(input, STEP);
    }

    /**
     * Taps a position with a finger: a press and its release in one step.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private static void tap(UiScreen screen, UiInput input, double x, double y)
    {
        input.setPointer(x, y, true, false);
        input.setPrimary(true, false, true);
        screen.update(input, STEP);
        input.setPrimary(false, false, false);
    }

    /**
     * Holds a finger on a position for some steps after its press, then releases it.
     *
     * @param screen The screen.
     * @param input The input of the game.
     * @param x The horizontal position.
     * @param y The vertical position.
     * @param steps The steps after the step of the press.
     */
    private static void press(UiScreen screen, UiInput input, double x, double y, int steps)
    {
        input.setPointer(x, y, true, false);
        input.setPrimary(true, true, false);
        screen.update(input, STEP);
        input.setPrimary(false, true, false);
        for (int i = 0; i < steps; i++)
        {
            screen.update(input, STEP);
        }
        input.setPrimary(false, false, true);
        screen.update(input, STEP);
        input.setPrimary(false, false, false);
    }

    /**
     * Plays the script on the page, draws one frame, then closes the screen and releases the font: every image and
     * texture acquired is released.
     *
     * @param cache The image cache of the game, whose resources hold {@link MenuExample#FONT_IMAGE}.
     * @param textures The texture store of the render backend of the cache, for the shapes of the screen.
     * @param commands The command buffer of the frame.
     * @return What the game did, in order: {@code <id> <value text>} for a value changed, {@code back} for back on the
     *         page.
     */
    public static List<String> run(ImageCache cache, TextureStore textures, CommandBuffer commands)
    {
        final SheetGroup sheets = new SheetGroup(cache);
        final List<String> events;
        final UiTheme theme = TitleMenu.createTheme(sheets);
        try (UiScreen screen = new UiScreen(theme, cache, textures))
        {
            final Parameters parameters = new Parameters();
            screen.setListener(parameters);
            screen.open(parameters.createPage(screen));
            final UiInput input = new UiInput();

            for (int i = 0; i < COUNT_PRESSES; i++)
            {
                hold(screen, input, Direction.RIGHT, 0);
            }
            hold(screen, input, Direction.RIGHT, HOLD_STEPS);
            hold(screen, input, Direction.DOWN, 0);
            hold(screen, input, Direction.LEFT, 0);
            hold(screen, input, Direction.RIGHT, 0);
            tap(screen, input, PLUS_X, SPEED_Y);
            press(screen, input, MINUS_X, COUNT_Y, HOLD_STEPS);
            screen.render(commands, LAYER);
            input.setBackPressed(true);
            screen.update(input, STEP);
            input.setBackPressed(false);
            events = parameters.getEvents();
        }
        sheets.release();
        return events;
    }

    /**
     * The page and the listener: the count and the speed in a column and a return button. The listener writes the text
     * of the stepper changed from its value, as a game does with the value it shows, and writes down what it did.
     */
    private static final class Parameters implements UiListener
    {
        /** Characters reserved in the text of a value. */
        private static final int TEXT_CAPACITY = 16;

        /** What the game did, in order. */
        private final List<String> events = new ArrayList<>();
        /** The count, without bounds. */
        private final Stepper count = new Stepper(COUNT, "COUNT", 1.0);
        /** The speed, from {@link StepperExample#SPEED_MIN} on. */
        private final Stepper speed = new Stepper(SPEED, "SPEED", SPEED_MIN, Stepper.NO_MAX, SPEED_STEP);
        /** The text of the count, changed in place. */
        private final StringBuilder countText = new StringBuilder(TEXT_CAPACITY);
        /** The text of the speed, changed in place. */
        private final StringBuilder speedText = new StringBuilder(TEXT_CAPACITY);

        /**
         * Creates the listener.
         */
        Parameters()
        {
            super();
        }

        /**
         * Creates the page, with the values shown.
         *
         * @param screen The screen of the page.
         * @return The page, to open.
         */
        Page createPage(UiScreen screen)
        {
            final Page page = new Page(screen);
            page.add(count);
            page.add(speed);
            page.add(new Button(RETURN, "RETURN"));
            page.setWrap(false);
            page.column(LEFT, TOP, WIDTH, HEIGHT, SPACING);
            show(count, countText);
            show(speed, speedText);
            return page;
        }

        /**
         * Returns what the game did.
         *
         * @return The events, in order.
         */
        List<String> getEvents()
        {
            return List.copyOf(events);
        }

        @Override
        public void onChanged(Widget widget)
        {
            if (widget == count)
            {
                show(count, countText);
            }
            else if (widget == speed)
            {
                show(speed, speedText);
            }
            events.add(widget.getId() + " " + widget.getValueText());
        }

        @Override
        public void onBack(Page page)
        {
            events.add("back");
        }

        /**
         * Writes the value of a stepper as the whole number it holds, without allocation, as its value text.
         *
         * @param stepper The stepper.
         * @param text The text of the stepper.
         */
        private static void show(Stepper stepper, StringBuilder text)
        {
            text.setLength(0);
            text.append((long) stepper.getValue());
            stepper.setValueText(text);
        }
    }
}
