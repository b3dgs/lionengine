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

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * The schemas of the kinds of widgets that hold no value of the player.
 */
final class WidgetKindSchema
{
    /** Name of a page opened. */
    private static final String PAGE = "page";

    /** A button. */
    static final Schema BUTTON = new Schema();
    /** The page a button opens. */
    static final Parameter<String> BUTTON_PAGE = BUTTON.text(PAGE)
                                                       .description("Id of the page of the file it opens, if any.")
                                                       .minLength(1)
                                                       .optional();

    /** A part of an image. */
    static final Schema ICON = new Schema();
    /** The image of an icon. */
    static final Parameter<String> ICON_IMAGE = ICON.resourceKey("image")
                                                    .description("Key of the image.")
                                                    .minLength(1)
                                                    .required();
    /** The left edge of an icon. */
    static final Parameter<Integer> ICON_X = ICON.integer(BoxSchema.X)
                                                 .description("Left edge of the part drawn, in the image.")
                                                 .unit(Unit.PIXELS)
                                                 .min(0)
                                                 .defaultValue(0);
    /** The top edge of an icon. */
    static final Parameter<Integer> ICON_Y = ICON.integer(BoxSchema.Y)
                                                 .description("Top edge of the part drawn, in the image.")
                                                 .unit(Unit.PIXELS)
                                                 .min(0)
                                                 .defaultValue(0);
    /** The width of an icon. */
    static final Parameter<Integer> ICON_WIDTH = ICON.integer(BoxSchema.WIDTH)
                                                     .description("Width of the part drawn.")
                                                     .unit(Unit.PIXELS)
                                                     .min(1)
                                                     .required();
    /** The height of an icon. */
    static final Parameter<Integer> ICON_HEIGHT = ICON.integer(BoxSchema.HEIGHT)
                                                      .description("Height of the part drawn.")
                                                      .unit(Unit.PIXELS)
                                                      .min(1)
                                                      .required();

    /** An image button. */
    static final Schema IMAGE_BUTTON = new Schema();
    /** The icon of an image button. */
    static final Parameter<Configuration> IMAGE_ICON = IMAGE_BUTTON.object("icon", ICON)
                                                                   .description("Icon drawn in the button, if any.")
                                                                   .optional();
    /** The hint of an image button. */
    static final Parameter<String> IMAGE_HINT = IMAGE_BUTTON.text("hint")
                                                            .description("Short text in a corner, such as the name of"
                                                                         + " a key. A text starting with @ is a key of"
                                                                         + " the strings files.")
                                                            .defaultValue("");
    /** The page an image button opens. */
    static final Parameter<String> IMAGE_PAGE = IMAGE_BUTTON.text(PAGE)
                                                            .description("Id of the page of the file it opens, if"
                                                                         + " any.")
                                                            .minLength(1)
                                                            .optional();

    /** A gauge. */
    static final Schema GAUGE = new Schema();
    /** The color of a gauge. */
    static final Parameter<Integer> GAUGE_COLOR = GAUGE.color("color")
                                                       .description("Color of the bar; the one of the theme by"
                                                                    + " default.")
                                                       .optional();

    /** A list of rows. */
    static final Schema LIST = new Schema();
    /** The height of a row. */
    static final Parameter<Integer> LIST_ROW = LIST.integer("rowHeight")
                                                   .description("Height of a row.")
                                                   .unit(Unit.PIXELS)
                                                   .min(1)
                                                   .required();
    /** The scroll bar of a list. */
    static final Parameter<Boolean> LIST_BAR = LIST.bool("scrollBar")
                                                   .description("Shows a scroll bar when the rows do not fit.")
                                                   .defaultValue(Boolean.TRUE);

    /** A widget of the game. */
    static final Schema CUSTOM = new Schema();

    /**
     * Private constructor.
     */
    private WidgetKindSchema()
    {
        throw new UnsupportedOperationException();
    }
}
