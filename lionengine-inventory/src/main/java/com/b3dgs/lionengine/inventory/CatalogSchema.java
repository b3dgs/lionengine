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
package com.b3dgs.lionengine.inventory;

import java.util.List;
import java.util.Map;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.Unit;

/**
 * The parameters of an item catalog definition file, declared once: names, types, ranges, units and requirements,
 * read by {@link CatalogReader} and {@link DefinitionReader} (REQ-INV-001, REQ-DEF-002, REQ-EDIT-002, ADR-0170,
 * ADR-0174, ADR-0331, ADR-0339, ADR-0340).
 *
 * <p>
 * The ids, names, labels, categories and image keys are texts of one character at least; the attribute values of an
 * item are a map whose values are a number or a text (a union), and its icon a key or an object ({@link #ICON_AREA}),
 * a union too. What stays in code, because no parameter states it: an id given twice, a quality or an attribute the
 * catalog does not declare, and a container of more than {@link Inventory#MAX_CELLS} cells or that is stackable (checks
 * across members or against the content of the file).
 * </p>
 *
 * @since 11.0.0
 */
final class CatalogSchema
{
    /** Name of the id of a quality, an attribute or an item. */
    private static final String ID_NAME = "id";
    /** Name of the name of a quality or an item. */
    private static final String NAME_NAME = "name";
    /** Name of the attribute declarations and of the attribute values of an item. */
    private static final String ATTRIBUTES_NAME = "attributes";
    /** End of the description of a grid side. */
    private static final String CELLS = " cells.";
    /** Name of the color of a quality or an attribute. */
    private static final String COLOR_NAME = "color";
    /** Name of the icon of an item. */
    private static final String ICON_NAME = "icon";
    /** Description of an id. */
    private static final String ID_DESCRIPTION = "Identifier, not empty and unique among its kind.";
    /** Description of a color. */
    private static final String COLOR_DESCRIPTION = "Color, #RRGGBB (opaque) or #AARRGGBB.";
    /** Name of the width of an item or of an icon area. */
    private static final String WIDTH_NAME = "width";
    /** Name of the height of an item or of an icon area. */
    private static final String HEIGHT_NAME = "height";

    /** The parameters of a quality. */
    static final Schema QUALITY = new Schema();
    /** The id of a quality. */
    static final Parameter<String> QUALITY_ID = QUALITY.text(ID_NAME)
                                                       .minLength(1)
                                                       .description(ID_DESCRIPTION)
                                                       .required();
    /** The name of a quality. */
    static final Parameter<String> QUALITY_NAME = QUALITY.text(NAME_NAME)
                                                         .minLength(1)
                                                         .description("Display name of the quality, not empty.")
                                                         .required();
    /** The color of a quality. */
    static final Parameter<Integer> QUALITY_COLOR = QUALITY.color(COLOR_NAME)
                                                           .description("Color of the names of this quality: "
                                                                        + COLOR_DESCRIPTION)
                                                           .required();

    /** The parameters of an attribute declaration. */
    static final Schema ATTRIBUTE = new Schema();
    /** The id of an attribute. */
    static final Parameter<String> ATTRIBUTE_ID = ATTRIBUTE.text(ID_NAME)
                                                           .minLength(1)
                                                           .description(ID_DESCRIPTION)
                                                           .required();
    /** The label of an attribute. */
    static final Parameter<String> ATTRIBUTE_LABEL = ATTRIBUTE.text("label")
                                                              .minLength(1)
                                                              .description("Display label of the attribute, not"
                                                                           + " empty.")
                                                              .required();
    /** The color of an attribute. */
    static final Parameter<Integer> ATTRIBUTE_COLOR = ATTRIBUTE.color(COLOR_NAME)
                                                               .description("Color of the attribute lines: "
                                                                            + COLOR_DESCRIPTION)
                                                               .required();

    /** The parameters of the icon area of an item, the object form of its icon. */
    static final Schema ICON_AREA = new Schema();
    /** The image of an icon area. */
    static final Parameter<String> ICON_IMAGE = ICON_AREA.resourceKey("image")
                                                         .minLength(1)
                                                         .description("Key of the image holding the icon, not empty.")
                                                         .required();
    /** The left of an icon area. */
    static final Parameter<Integer> ICON_X = ICON_AREA.integer("x")
                                                      .description("Left of the source rectangle in the image.")
                                                      .unit(Unit.PIXELS)
                                                      .min(0)
                                                      .required();
    /** The top of an icon area. */
    static final Parameter<Integer> ICON_Y = ICON_AREA.integer("y")
                                                      .description("Top of the source rectangle in the image.")
                                                      .unit(Unit.PIXELS)
                                                      .min(0)
                                                      .required();
    /** The width of an icon area. */
    static final Parameter<Integer> ICON_WIDTH = ICON_AREA.integer(WIDTH_NAME)
                                                          .description("Width of the source rectangle.")
                                                          .unit(Unit.PIXELS)
                                                          .min(1)
                                                          .required();
    /** The height of an icon area. */
    static final Parameter<Integer> ICON_HEIGHT = ICON_AREA.integer(HEIGHT_NAME)
                                                           .description("Height of the source rectangle.")
                                                           .unit(Unit.PIXELS)
                                                           .min(1)
                                                           .required();

    /** The parameters of the container of an item. */
    static final Schema CONTAINER = new Schema();
    /** The columns of a container. */
    static final Parameter<Integer> COLUMNS = CONTAINER.integer("columns")
                                                       .description("Columns of the grid, in cells; the grid has at"
                                                                    + " most " + Inventory.MAX_CELLS + CELLS)
                                                       .min(1)
                                                       .required();
    /** The rows of a container. */
    static final Parameter<Integer> ROWS = CONTAINER.integer("rows")
                                                    .description("Rows of the grid, in cells; the grid has at most "
                                                                 + Inventory.MAX_CELLS + CELLS)
                                                    .min(1)
                                                    .required();
    /** The categories a container accepts. */
    static final Parameter<List<String>> ACCEPTS = CONTAINER.text("accepts")
                                                            .minLength(1)
                                                            .list()
                                                            .description("Categories the container accepts, each not"
                                                                         + " empty; every category when absent.")
                                                            .optional();

    /** The parameters of an item. */
    static final Schema ITEM = new Schema();
    /** The id of an item. */
    static final Parameter<String> ITEM_ID = ITEM.text(ID_NAME).minLength(1).description(ID_DESCRIPTION).required();
    /** The name of an item. */
    static final Parameter<String> ITEM_NAME = ITEM.text(NAME_NAME)
                                                   .minLength(1)
                                                   .description("Display name of the item, not empty.")
                                                   .required();
    /** The category of an item. */
    static final Parameter<String> CATEGORY = ITEM.text("category")
                                                  .minLength(1)
                                                  .description("Category of the item, not empty.")
                                                  .required();
    /** The quality of an item. */
    static final Parameter<String> QUALITY_REF = ITEM.text("quality")
                                                     .minLength(1)
                                                     .description("Id of a quality the catalog declares.")
                                                     .required();
    /** The width of an item. */
    static final Parameter<Integer> WIDTH = ITEM.integer(WIDTH_NAME)
                                                .description("Width of the item, in cells.")
                                                .min(1)
                                                .defaultValue(Integer.valueOf(ItemDefinition.DEFAULT_WIDTH));
    /** The height of an item. */
    static final Parameter<Integer> HEIGHT = ITEM.integer(HEIGHT_NAME)
                                                 .description("Height of the item, in cells.")
                                                 .min(1)
                                                 .defaultValue(Integer.valueOf(ItemDefinition.DEFAULT_HEIGHT));
    /** The maximum stack of an item. */
    static final Parameter<Integer> MAX_STACK = ITEM.integer("maxStack")
                                                    .description("Largest number of items in one stack; above 1 the"
                                                                 + " item is stackable and cannot be a container.")
                                                    .min(1)
                                                    .defaultValue(Integer.valueOf(ItemDefinition.DEFAULT_MAX_STACK));
    /** The container of an item. */
    static final Parameter<Configuration> ITEM_CONTAINER = ITEM.object("container", CONTAINER)
                                                               .description("Grid the item holds, when it is a"
                                                                            + " container; not stackable.")
                                                               .optional();
    /** The number form of an attribute value. */
    static final Parameter<Double> ATTRIBUTE_NUMBER = ITEM.real(ATTRIBUTES_NAME).form();
    /** The text form of an attribute value. */
    static final Parameter<String> ATTRIBUTE_TEXT = ITEM.text(ATTRIBUTES_NAME).form();
    /** The attribute values of an item. */
    static final Parameter<Map<String, Object>> ITEM_ATTRIBUTES = ITEM.union(ATTRIBUTES_NAME,
                                                                             ATTRIBUTE_NUMBER,
                                                                             ATTRIBUTE_TEXT)
                                                                      .map(Parameter.Type.TEXT)
                                                                      .skipComment()
                                                                      .description("Values by attribute id the"
                                                                                   + " catalog declares, each a"
                                                                                   + " number or a text.")
                                                                      .optional();
    /** The description lines of an item. */
    static final Parameter<List<String>> DESCRIPTION = ITEM.text("description")
                                                           .list()
                                                           .description("Description lines of the item.")
                                                           .optional();
    /** The key form of the icon of an item. */
    static final Parameter<String> ICON_KEY = ITEM.resourceKey(ICON_NAME).minLength(1).form();
    /** The object form of the icon of an item: an image and a source rectangle. */
    static final Parameter<Configuration> ICON_OBJECT = ITEM.object(ICON_NAME, ICON_AREA).form();
    /** The icon of an item. */
    static final Parameter<Object> ICON = ITEM.union(ICON_NAME, ICON_KEY, ICON_OBJECT)
                                              .description("Key of the icon image, not empty; or an object with an"
                                                           + " image and a source rectangle to take a part of an"
                                                           + " image.")
                                              .required();

    /** The members of the file. */
    static final Schema SCHEMA = new Schema();
    /** The kind of the file. */
    static final Parameter<String> KIND = SCHEMA.choice(Configuration.FORMAT, ItemCatalog.FORMAT)
                                                .description("Kind of the file.")
                                                .required();
    /** The version of the file. */
    static final Parameter<Integer> FILE_VERSION = SCHEMA.integer(Configuration.VERSION)
                                                         .description("Version of the file format.")
                                                         .min(1)
                                                         .max(ItemCatalog.VERSION)
                                                         .required();
    /** The qualities. */
    static final Parameter<List<Configuration>> QUALITIES = SCHEMA.object("qualities", QUALITY)
                                                                  .list()
                                                                  .description("Qualities of the items, in order.")
                                                                  .required();
    /** The attribute declarations. */
    static final Parameter<List<Configuration>> ATTRIBUTES = SCHEMA.object(ATTRIBUTES_NAME, ATTRIBUTE)
                                                                   .list()
                                                                   .description("Attributes items may have, in"
                                                                                + " order.")
                                                                   .required();
    /** The color of the description lines. */
    static final Parameter<Integer> DESCRIPTION_COLOR = SCHEMA.color("descriptionColor")
                                                              .description("Color of the description lines: "
                                                                           + COLOR_DESCRIPTION)
                                                              .required();
    /** The items. */
    static final Parameter<List<Configuration>> ITEMS = SCHEMA.object("items", ITEM)
                                                              .list()
                                                              .description("Item definitions, in order.")
                                                              .required();

    static
    {
        SCHEMA.close();
    }

    /**
     * Private constructor.
     */
    private CatalogSchema()
    {
        throw new UnsupportedOperationException();
    }
}
