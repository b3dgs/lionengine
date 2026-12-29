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

import java.util.Map;

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * The schema of a widget in a file of pages: what every widget has, and its kind.
 */
final class WidgetSchema
{
    /** A widget. */
    static final Schema WIDGET = new Schema();
    /** The id of a widget. */
    static final Parameter<String> ID = WIDGET.text("id")
                                              .description("Identifier, unique in the file, by which the game finds"
                                                           + " the widget.")
                                              .minLength(1)
                                              .basic()
                                              .required();
    /** The label of a widget. */
    static final Parameter<String> LABEL = WIDGET.text("label")
                                                 .description("Text of the widget; a list has none. A text starting"
                                                              + " with @ is a key of the strings files.")
                                                 .basic()
                                                 .defaultValue("");
    /** The place of a widget. */
    static final Parameter<Configuration> BOUNDS = WIDGET.object("bounds", BoxSchema.BOX)
                                                         .description("Place of the widget; required in a page"
                                                                      + " without column, row nor grid, refused in one"
                                                                      + " with it.")
                                                         .basic()
                                                         .optional();
    /** The tooltip of a widget. */
    static final Parameter<String> TOOLTIP = WIDGET.text("tooltip")
                                                   .description("Text shown when the pointer stays over the widget;"
                                                                + " none when empty. A text starting with @ is a key of"
                                                                + " the strings files.")
                                                   .defaultValue("");
    /** The shortcut of a widget. */
    static final Parameter<String> SHORTCUT = WIDGET.text("shortcut")
                                                    .description("Name of the input code that activates the widget,"
                                                                 + " unique in the page, such as KEY_F1; none if not"
                                                                 + " given.")
                                                    .minLength(1)
                                                    .optional();
    /** Whether a widget is enabled. */
    static final Parameter<Boolean> ENABLED = WIDGET.bool("enabled")
                                                    .description("Whether the widget may be used at first.")
                                                    .defaultValue(Boolean.TRUE);
    /** Whether a widget is visible. */
    static final Parameter<Boolean> VISIBLE = WIDGET.bool("visible")
                                                    .description("Whether the widget is shown at first; a hidden one"
                                                                 + " takes no place in a column or a row.")
                                                    .defaultValue(Boolean.TRUE);
    /** The gap before a widget. */
    static final Parameter<Integer> GAP = WIDGET.integer("gapBefore")
                                                .description("Space added before the widget in a column or a row, but"
                                                             + " before the first one.")
                                                .unit(Unit.PIXELS)
                                                .min(0)
                                                .defaultValue(0);
    /** The links of a widget. */
    static final Parameter<Map<String, String>> LINKS = WIDGET.text("links")
                                                              .minLength(1)
                                                              .map(Parameter.Type.CHOICE, "up", "down", "left", "right")
                                                              .description("Id of the widget of the page that takes"
                                                                           + " the focus, by direction, instead of the"
                                                                           + " next one.")
                                                              .optional();
    /** The kind button. */
    static final Parameter<Configuration> BUTTON = WIDGET.object("button", WidgetKindSchema.BUTTON)
                                                         .description("Button, which opens a page or tells the game.")
                                                         .optional();
    /** The kind imageButton. */
    static final Parameter<Configuration> IMAGE_BUTTON = WIDGET.object("imageButton", WidgetKindSchema.IMAGE_BUTTON)
                                                               .description("Button showing an icon.")
                                                               .optional();
    /** The kind toggle. */
    static final Parameter<Configuration> TOGGLE = WIDGET.object("toggle", ValueKindSchema.TOGGLE)
                                                         .description("Value on or off.")
                                                         .optional();
    /** The kind choice. */
    static final Parameter<Configuration> CHOICE = WIDGET.object("choice", ValueKindSchema.CHOICE)
                                                         .description("Value among texts.")
                                                         .optional();
    /** The kind slider. */
    static final Parameter<Configuration> SLIDER = WIDGET.object("slider", ValueKindSchema.SLIDER)
                                                         .description("Whole value on a track.")
                                                         .optional();
    /** The kind stepper. */
    static final Parameter<Configuration> STEPPER = WIDGET.object("stepper", ValueKindSchema.STEPPER)
                                                          .description("Number with two buttons.")
                                                          .optional();
    /** The kind textField. */
    static final Parameter<Configuration> TEXT_FIELD = WIDGET.object("textField", ValueKindSchema.TEXT_FIELD)
                                                             .description("Line of text the player types.")
                                                             .optional();
    /** The kind gauge. */
    static final Parameter<Configuration> GAUGE = WIDGET.object("gauge", WidgetKindSchema.GAUGE)
                                                        .description("Bar showing a fraction.")
                                                        .optional();
    /** The kind list. */
    static final Parameter<Configuration> LIST = WIDGET.object("list", WidgetKindSchema.LIST)
                                                       .description("Rows given by the game, one selected.")
                                                       .optional();
    /** The kind custom. */
    static final Parameter<Configuration> CUSTOM = WIDGET.object("custom", WidgetKindSchema.CUSTOM)
                                                         .description("Widget given by the game.")
                                                         .optional();
    /** The kind of a widget: none for a label. */
    static final Alternatives KIND = WIDGET.alternatives("kind")
                                           .description("Kind of the widget; without one, a text the player"
                                                        + " cannot use.")
                                           .alternative(BUTTON.getName(), BUTTON)
                                           .alternative(IMAGE_BUTTON.getName(), IMAGE_BUTTON)
                                           .alternative(TOGGLE.getName(), TOGGLE)
                                           .alternative(CHOICE.getName(), CHOICE)
                                           .alternative(SLIDER.getName(), SLIDER)
                                           .alternative(STEPPER.getName(), STEPPER)
                                           .alternative(TEXT_FIELD.getName(), TEXT_FIELD)
                                           .alternative(GAUGE.getName(), GAUGE)
                                           .alternative(LIST.getName(), LIST)
                                           .alternative(CUSTOM.getName(), CUSTOM)
                                           .optional();

    /**
     * Private constructor.
     */
    private WidgetSchema()
    {
        throw new UnsupportedOperationException();
    }
}
