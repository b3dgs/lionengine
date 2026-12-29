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
package com.b3dgs.lionengine.ui.file;

import java.util.List;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.Slider;
import com.b3dgs.lionengine.ui.Stepper;
import com.b3dgs.lionengine.ui.TextField;
import com.b3dgs.lionengine.ui.Toggle;

/**
 * Reads the kinds of widgets of a file of pages that hold a value of the player.
 */
final class ValueKinds
{
    /**
     * Reads a kind.
     *
     * @param member The member of the widget that has it.
     * @param kind Its object.
     * @return What creates the widget.
     */
    static WidgetMaker read(Parameter<?> member, Configuration kind)
    {
        final WidgetMaker maker;
        if (member == WidgetSchema.TOGGLE)
        {
            maker = readToggle(kind);
        }
        else if (member == WidgetSchema.CHOICE)
        {
            maker = readChoice(kind);
        }
        else if (member == WidgetSchema.SLIDER)
        {
            maker = readSlider(kind);
        }
        else if (member == WidgetSchema.STEPPER)
        {
            maker = readStepper(kind);
        }
        else
        {
            final int length = ValueKindSchema.TEXT_LENGTH.readInt(kind);
            maker = (id, label, pages) -> new TextField(id, label, length);
        }
        return maker;
    }

    /**
     * Reads a toggle.
     *
     * @param kind Its object.
     * @return What creates it.
     */
    private static WidgetMaker readToggle(Configuration kind)
    {
        final String off = ValueKindSchema.TOGGLE_OFF.read(kind);
        final String on = ValueKindSchema.TOGGLE_ON.read(kind);
        return (id, label, pages) ->
        {
            final PagesContent content = pages.getContent();
            return new Toggle(id, label, content.toText(off), content.toText(on));
        };
    }

    /**
     * Reads a choice.
     *
     * @param kind Its object.
     * @return What creates it.
     */
    private static WidgetMaker readChoice(Configuration kind)
    {
        final List<String> values = ValueKindSchema.CHOICE_VALUES.read(kind);
        final WidgetMaker maker;
        if (values == null)
        {
            maker = (id, label, pages) -> new Choice(id, label, pages.getContent().getValues(id));
        }
        else
        {
            maker = (id, label, pages) ->
            {
                final String[] texts = new String[values.size()];
                for (int i = 0; i < texts.length; i++)
                {
                    texts[i] = pages.getContent().toText(values.get(i));
                }
                return new Choice(id, label, texts);
            };
        }
        return maker;
    }

    /**
     * Reads a slider.
     *
     * @param kind Its object.
     * @return What creates it.
     */
    private static WidgetMaker readSlider(Configuration kind)
    {
        final int min = ValueKindSchema.SLIDER_MIN.readInt(kind);
        final int max = ValueKindSchema.SLIDER_MAX.readInt(kind);
        if (min >= max)
        {
            throw kind.createError(ValueKindSchema.SLIDER_MAX.getName(), "Maximum not above the minimum: " + max);
        }
        final int step = ValueKindSchema.SLIDER_STEP.readInt(kind);
        return (id, label, pages) -> new Slider(id, label, min, max, step);
    }

    /**
     * Reads a stepper.
     *
     * @param kind Its object.
     * @return What creates it.
     */
    private static WidgetMaker readStepper(Configuration kind)
    {
        final Double lowest = ValueKindSchema.STEPPER_MIN.read(kind);
        final Double highest = ValueKindSchema.STEPPER_MAX.read(kind);
        final double min = lowest == null ? Stepper.NO_MIN : lowest.doubleValue();
        final double max = highest == null ? Stepper.NO_MAX : highest.doubleValue();
        if (min > max)
        {
            throw kind.createError(ValueKindSchema.STEPPER_MAX.getName(), "Maximum below the minimum: " + max);
        }
        final double step = ValueKindSchema.STEPPER_STEP.readDouble(kind);
        return (id, label, pages) -> new Stepper(id, label, min, max, step);
    }

    /**
     * Private constructor.
     */
    private ValueKinds()
    {
        throw new UnsupportedOperationException();
    }
}
