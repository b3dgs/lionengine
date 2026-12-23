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

import com.b3dgs.lionengine.Alternatives;
import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.FormatHeader;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.Schema;

/**
 * The parameters of a saved inventory or equipment, declared once: written by {@link InventoryWriter}, read by
 * {@link SavedItemReader} (REQ-INV-001, REQ-DEF-002, REQ-EDIT-002, ADR-0477).
 *
 * <p>
 * One schema describes an item wherever it is: in cells (its column and its row) or in a slot (its name), an either/or
 * group ({@link #PLACE}); the content of a pocket is a list of the same objects. What stays in code, because no
 * parameter states it: an item the catalog does not declare, a count above its stack, an attribute its definition does
 * not have, a content without container, and a place its inventory or its equipment refuses.
 * </p>
 */
final class InventorySchema
{
    /** Name of the attribute values of an item. */
    private static final String ATTRIBUTES_NAME = "attributes";
    /** Name of the slot of an item, and of the alternative that has it. */
    private static final String SLOT_NAME = "slot";

    /** The parameters of an item. */
    static final Schema ITEM = new Schema();
    /** The id of the definition of an item. */
    static final Parameter<String> ITEM_ID = ITEM.text("item")
                                                 .minLength(1)
                                                 .description("Id of an item the catalog declares.")
                                                 .required();
    /** The count of an item. */
    static final Parameter<Integer> COUNT = ITEM.integer("count")
                                                .description("Count of the stack, up to the maxStack of the item.")
                                                .min(1)
                                                .defaultValue(Integer.valueOf(1));
    /** The number form of an attribute value. */
    static final Parameter<Double> ATTRIBUTE_NUMBER = ITEM.real(ATTRIBUTES_NAME).form();
    /** The text form of an attribute value. */
    static final Parameter<String> ATTRIBUTE_TEXT = ITEM.text(ATTRIBUTES_NAME).form();
    /** The attribute values an item overrides. */
    static final Parameter<Map<String, Object>> ATTRIBUTES = ITEM.union(ATTRIBUTES_NAME,
                                                                        ATTRIBUTE_NUMBER,
                                                                        ATTRIBUTE_TEXT)
                                                                 .map(Parameter.Type.TEXT)
                                                                 .skipComment()
                                                                 .description("Values the item overrides, by id of an"
                                                                              + " attribute of its definition, each a"
                                                                              + " number or a text.")
                                                                 .optional();
    /** The column of an item. */
    static final Parameter<Integer> COLUMN = ITEM.integer("column")
                                                 .description("Column of the top-left cell of the item, from 0 at the"
                                                              + " left.")
                                                 .min(0)
                                                 .required();
    /** The row of an item. */
    static final Parameter<Integer> ROW = ITEM.integer("row")
                                              .description("Row of the top-left cell of the item, from 0 at the top.")
                                              .min(0)
                                              .required();
    /** The slot of an item. */
    static final Parameter<String> SLOT = ITEM.text(SLOT_NAME)
                                              .minLength(1)
                                              .description("Name of the slot of the equipment holding the item.")
                                              .required();
    /** The place of an item: {@link #CELL} for a cell of an inventory, else a slot of an equipment. */
    static final Alternatives PLACE = ITEM.alternatives("place")
                                          .description("Where the item is: a cell of an inventory or a slot of an"
                                                       + " equipment.")
                                          .alternative("cell", COLUMN, ROW)
                                          .alternative(SLOT_NAME, SLOT)
                                          .required();
    /** The items a pocket holds. */
    static final Parameter<List<Configuration>> CONTENT = ITEM.object("content", ITEM)
                                                              .list()
                                                              .description("Items the container holds, each in a cell"
                                                                           + " of its grid.")
                                                              .optional();

    /** The members of the document. */
    static final Schema SCHEMA = new Schema();
    /** The header of the document. */
    static final FormatHeader HEADER = SCHEMA.header(InventoryReader.FORMAT, InventoryReader.VERSION);
    /** The items. */
    static final Parameter<List<Configuration>> ITEMS = SCHEMA.object("items", ITEM)
                                                              .list()
                                                              .description("Items of the inventory, each in a cell, or"
                                                                           + " of the equipment, each in a slot.")
                                                              .required();

    /** Index of the alternative of {@link #PLACE} for a cell. */
    static final int CELL = 0;

    static
    {
        SCHEMA.close();
    }

    /**
     * Private constructor.
     */
    private InventorySchema()
    {
        throw new UnsupportedOperationException();
    }
}
