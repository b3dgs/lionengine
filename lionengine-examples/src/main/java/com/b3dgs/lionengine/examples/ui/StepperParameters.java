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

import com.b3dgs.lionengine.ui.Button;
import com.b3dgs.lionengine.ui.Page;
import com.b3dgs.lionengine.ui.Stepper;
import com.b3dgs.lionengine.ui.UiListener;
import com.b3dgs.lionengine.ui.UiScreen;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The page and the listener of {@link StepperExample}: the count and the speed in a column and a return button. The
 * listener writes the text of the stepper changed from its value, as a game does with the value it shows, and writes
 * down what it did.
 */
final class StepperParameters implements UiListener
{
    /** Characters reserved in the text of a value. */
    private static final int TEXT_CAPACITY = 16;

    /** What the game did, in order. */
    private final List<String> events = new ArrayList<>();
    /** The count, without bounds. */
    private final Stepper count = new Stepper(StepperExample.COUNT, "COUNT", 1.0);
    /** The speed, from {@link StepperExample#SPEED_MIN} on. */
    private final Stepper speed = new Stepper(StepperExample.SPEED,
                                                 "SPEED",
                                                 StepperExample.SPEED_MIN,
                                                 Stepper.NO_MAX,
                                                 StepperExample.SPEED_STEP);
    /** The text of the count, changed in place. */
    private final StringBuilder countText = new StringBuilder(TEXT_CAPACITY);
    /** The text of the speed, changed in place. */
    private final StringBuilder speedText = new StringBuilder(TEXT_CAPACITY);

    /**
     * Creates the listener.
     */
    StepperParameters()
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
        page.add(new Button(StepperExample.RETURN, "RETURN"));
        page.setWrap(false);
        page.column(StepperExample.LEFT,
                    StepperExample.TOP,
                    StepperExample.WIDTH,
                    StepperExample.HEIGHT,
                    StepperExample.SPACING);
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
