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

import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.ui.TextField;

/**
 * The schemas of the kinds of widgets that hold a value of the player.
 */
final class ValueKindSchema
{
    /** Name of a lowest value. */
    private static final String MIN = "min";
    /** Name of a highest value. */
    private static final String MAX = "max";
    /** Name of a step. */
    private static final String STEP = "step";

    /** A toggle. */
    static final Schema TOGGLE = new Schema();
    /** The text of a toggle off. */
    static final Parameter<String> TOGGLE_OFF = TOGGLE.text("off")
                                                      .description("Text of the value when off. A text starting with"
                                                                   + " @ is a key of the strings files.")
                                                      .required();
    /** The text of a toggle on. */
    static final Parameter<String> TOGGLE_ON = TOGGLE.text("on")
                                                     .description("Text of the value when on. A text starting with @"
                                                                  + " is a key of the strings files.")
                                                     .required();

    /** A choice. */
    static final Schema CHOICE = new Schema();
    /** The values of a choice. */
    static final Parameter<List<String>> CHOICE_VALUES = CHOICE.text("values")
                                                               .list()
                                                               .description("Texts of the values, in order; given by"
                                                                            + " the game when absent. A text starting"
                                                                            + " with @ is a key of the strings files.")
                                                               .minCount(1)
                                                               .optional();

    /** A slider. */
    static final Schema SLIDER = new Schema();
    /** The lowest value of a slider. */
    static final Parameter<Integer> SLIDER_MIN = SLIDER.integer(MIN)
                                                       .description("Lowest value, below the highest one.")
                                                       .required();
    /** The highest value of a slider. */
    static final Parameter<Integer> SLIDER_MAX = SLIDER.integer(MAX)
                                                       .description("Highest value.")
                                                       .required();
    /** The step of a slider. */
    static final Parameter<Integer> SLIDER_STEP = SLIDER.integer(STEP)
                                                        .description("Change of the value by a direction.")
                                                        .min(1)
                                                        .defaultValue(1);

    /** A stepper. */
    static final Schema STEPPER = new Schema();
    /** The lowest value of a stepper. */
    static final Parameter<Double> STEPPER_MIN = STEPPER.real(MIN)
                                                        .description("Lowest value; no limit when absent.")
                                                        .optional();
    /** The highest value of a stepper. */
    static final Parameter<Double> STEPPER_MAX = STEPPER.real(MAX)
                                                        .description("Highest value, not below the lowest one; no"
                                                                     + " limit when absent.")
                                                        .optional();
    /** The step of a stepper. */
    static final Parameter<Double> STEPPER_STEP = STEPPER.real(STEP)
                                                         .description("Change of the value by a press.")
                                                         .min(Double.valueOf(Double.MIN_VALUE))
                                                         .required();

    /** A text field. */
    static final Schema TEXT_FIELD = new Schema();
    /** The length of a text field. */
    static final Parameter<Integer> TEXT_LENGTH = TEXT_FIELD.integer("maxLength")
                                                            .description("Highest number of characters.")
                                                            .min(1)
                                                            .max(TextField.MAX_LENGTH)
                                                            .required();

    /**
     * Private constructor.
     */
    private ValueKindSchema()
    {
        throw new UnsupportedOperationException();
    }
}
