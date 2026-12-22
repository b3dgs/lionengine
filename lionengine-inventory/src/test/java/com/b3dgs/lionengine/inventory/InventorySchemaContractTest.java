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

import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.Configuration;
import com.b3dgs.lionengine.Schema;
import com.b3dgs.lionengine.SchemaContract;

/**
 * Binds the {@link SchemaContract} to the format of a saved inventory or equipment (REQ-EDIT-002, ADR-0331, ADR-0477).
 *
 * <p>
 * The suite writes the id of an item at its minimum length, {@code t}, and its attributes with the key {@code text}, in
 * each form of their union, so the catalog declares a pocket of this id that has this attribute. The saved items are
 * then read in a cell or in a slot, by the alternative the suite chose.
 * </p>
 */
final class InventorySchemaContractTest extends SchemaContract
{
    /** Id of the document. */
    private static final String SAVED = "saved";
    /** Id, category and slot the suite writes. */
    private static final String ID = "t";
    /** The quality of the definition. */
    private static final ItemQuality QUALITY = new ItemQuality(ID, ID, -1);
    /** The attribute of the definition. */
    private static final ItemAttribute ATTRIBUTE = new ItemAttribute(TEXT, TEXT, -1);
    /** The definition of the items the suite writes. */
    private static final ItemDefinition DEFINITION = ReferenceItems.builder(ID, ID, ID, ID)
                                                                   .container(1, 1)
                                                                   .attribute(TEXT, TEXT)
                                                                   .build();

    @Override
    protected List<String> getIds()
    {
        return List.of(SAVED);
    }

    @Override
    protected Schema getSchema(String id)
    {
        return InventorySchema.SCHEMA;
    }

    @Override
    protected String getValues(String id)
    {
        return "{}";
    }

    @Override
    protected void create(String id, Configuration parameters)
    {
        final ItemCatalog catalog = new ItemCatalog(List.of(QUALITY), List.of(ATTRIBUTE), -1, List.of(DEFINITION));
        final List<SavedItem> saved = new SavedItemReader(catalog).read(parameters);
        for (final SavedItem item : saved)
        {
            if (InventorySchema.PLACE.read(item.entry()) == InventorySchema.CELL)
            {
                item.place(new Inventory(1, 1));
            }
            else
            {
                final Equipment equipment = new Equipment();
                equipment.addSlot(ID, List.of(ID));
                item.equip(equipment);
            }
        }
    }

    /**
     * The published schema is the one the reader reads through, the same at every call.
     */
    @Test
    void testPublished()
    {
        assertSame(InventorySchema.SCHEMA, InventoryReader.getSchema());
        assertSame(InventoryReader.getSchema(), InventoryReader.getSchema());
    }
}
