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
package com.b3dgs.lionengine.editor.view.page;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonReader;

/**
 * The kinds of widgets the page editor adds, each with the values a new one starts with.
 *
 * @since 11.0.0
 */
public enum PageWidgetKind
{
    /** A text. */
    LABEL("Label", null, null),
    /** A button. */
    BUTTON("Button", "button", null),
    /** A button with an image, none at first. */
    IMAGE_BUTTON("Image button", "imageButton", null),
    /** An on or off value. */
    TOGGLE("Toggle", "toggle", "{\"off\": \"Off\", \"on\": \"On\"}"),
    /** One value of several. */
    CHOICE("Choice", "choice", "{\"values\": [\"First\", \"Second\"]}"),
    /** A value on a track. */
    SLIDER("Slider", "slider", "{\"min\": 0, \"max\": 100, \"step\": 10}"),
    /** A value changed step by step. */
    STEPPER("Stepper", "stepper", "{\"min\": 0, \"max\": 10, \"step\": 1}"),
    /** A text the player types. */
    TEXT_FIELD("Text field", "textField", "{\"maxLength\": 16}"),
    /** A bar. */
    GAUGE("Gauge", "gauge", null),
    /** Rows that scroll. */
    LIST("List", "list", "{\"rowHeight\": 12}"),
    /** A widget of the game. */
    CUSTOM("Custom widget", "custom", null);

    /** The name shown, and the label of a new one. */
    private final String title;
    /** The member of the widget, {@code null} for none. */
    private final String member;
    /** The value of the member of a new one. */
    private final JsonObject value;

    /**
     * Creates the kind.
     *
     * @param title The name shown.
     * @param member The member of the widget, {@code null} for none.
     * @param value The value of the member of a new one, {@code null} for an object without members.
     */
    PageWidgetKind(String title, String member, String value)
    {
        this.title = title;
        this.member = member;
        this.value = value == null ? PageJson.EMPTY : new JsonReader().read(value, title).asObject();
    }

    /**
     * Returns the name shown.
     *
     * @return The name, in English.
     */
    public String getTitle()
    {
        return title;
    }

    /**
     * Returns the start of the id of a new one.
     *
     * @return The member of the kind, {@code label} for a label.
     */
    String getPrefix()
    {
        return member == null ? "label" : member;
    }

    /**
     * Adds the member of the kind to a new widget.
     *
     * @param widget The widget.
     * @return The widget with its kind.
     */
    JsonObject write(JsonObject widget)
    {
        return member == null ? widget : widget.with(member, value);
    }
}
