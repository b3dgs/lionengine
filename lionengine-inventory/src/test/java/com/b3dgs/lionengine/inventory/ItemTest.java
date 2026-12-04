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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of {@link Item}: the count range, the place, the attributes read from the definition and overridden by the
 * item, and each refusal (REQ-INV-001, REQ-INV-004, ADR-0170, ADR-0172).
 */
final class ItemTest
{
    /** Attribute absent from every definition. */
    private static final String ABSENT = "absent";
    /** Text attribute. */
    private static final String MATERIAL = "material";
    /** Value of the text attribute. */
    private static final String LEATHER = "leather";

    /**
     * Creates the test.
     */
    ItemTest()
    {
        super();
    }

    /**
     * A new item has its definition, the count given (1 by default) and is nowhere.
     */
    @Test
    void testCreate()
    {
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        final Item arrows = new Item(ReferenceItems.ARROW, 37);

        assertSame(ReferenceItems.SHORT_SWORD, sword.getDefinition());
        assertEquals(1, sword.getCount());
        assertEquals(37, arrows.getCount());
        assertFalse(sword.hasInventory());
        assertNull(sword.getInventory());
        assertThrows(IllegalStateException.class, sword::getColumn);
        assertThrows(IllegalStateException.class, sword::getRow);
    }

    /**
     * The count is from 1 to the maximum stack of the definition.
     */
    @Test
    void testCountRange()
    {
        assertEquals(1, new Item(ReferenceItems.ARROW, 1).getCount());
        assertEquals(99, new Item(ReferenceItems.ARROW, 99).getCount());
        assertThrows(IllegalArgumentException.class, () -> new Item(ReferenceItems.ARROW, 0));
        assertThrows(IllegalArgumentException.class, () -> new Item(ReferenceItems.ARROW, 100));
        assertThrows(IllegalArgumentException.class, () -> new Item(ReferenceItems.ARROW, -1));
        assertThrows(IllegalArgumentException.class, () -> new Item(ReferenceItems.SHORT_SWORD, 2));
        assertThrows(IllegalArgumentException.class, () -> new Item(null));
        assertThrows(IllegalArgumentException.class, () -> new Item(null, 1));
    }

    /**
     * An item in an inventory knows it and its top-left cell; removed, it is nowhere again.
     */
    @Test
    void testPlace()
    {
        final Inventory inventory = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        final Item shield = new Item(ReferenceItems.ROUND_SHIELD);

        assertTrue(inventory.place(shield, 3, 2));
        assertTrue(shield.hasInventory());
        assertSame(inventory, shield.getInventory());
        assertEquals(3, shield.getColumn());
        assertEquals(2, shield.getRow());

        inventory.remove(shield);
        assertFalse(shield.hasInventory());
        assertNull(shield.getInventory());
        assertThrows(IllegalStateException.class, shield::getColumn);
    }

    /**
     * An item reads the attributes of its definition while it overrides none.
     */
    @Test
    void testDefinitionAttributes()
    {
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);

        assertTrue(sword.hasAttribute(ReferenceItems.LEVEL));
        assertFalse(sword.hasAttribute(ReferenceItems.ARMOR));
        assertTrue(sword.isNumber(ReferenceItems.LEVEL));
        assertEquals(4.0, sword.getNumber(ReferenceItems.LEVEL));
        assertEquals(7.0, sword.getNumber(ReferenceItems.DAMAGE));
        assertFalse(sword.isOverridden(ReferenceItems.LEVEL));

        final ItemDefinition armor = ReferenceItems.builder("armor", "Armor", "armor", ReferenceItems.COMMON)
                                                   .attribute(MATERIAL, LEATHER)
                                                   .build();
        final Item item = new Item(armor);
        assertFalse(item.isNumber(MATERIAL));
        assertEquals(LEATHER, item.getText(MATERIAL));
        assertThrows(IllegalArgumentException.class, () -> item.getNumber(MATERIAL));
        assertThrows(IllegalArgumentException.class, () -> sword.getText(ReferenceItems.LEVEL));
    }

    /**
     * An item overrides a number of its definition, for itself only; the kind of the value may change.
     */
    @Test
    void testOverride()
    {
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        final Item other = new Item(ReferenceItems.SHORT_SWORD);

        sword.setAttribute(ReferenceItems.LEVEL, 9.0);
        assertTrue(sword.isOverridden(ReferenceItems.LEVEL));
        assertFalse(sword.isOverridden(ReferenceItems.DAMAGE));
        assertEquals(9.0, sword.getNumber(ReferenceItems.LEVEL));
        assertEquals(7.0, sword.getNumber(ReferenceItems.DAMAGE));
        assertEquals(4.0, other.getNumber(ReferenceItems.LEVEL));
        assertEquals(4.0, ReferenceItems.SHORT_SWORD.getNumber(ReferenceItems.LEVEL));

        sword.setAttribute(ReferenceItems.LEVEL, "?");
        assertFalse(sword.isNumber(ReferenceItems.LEVEL));
        assertEquals("?", sword.getText(ReferenceItems.LEVEL));
        assertThrows(IllegalArgumentException.class, () -> sword.getNumber(ReferenceItems.LEVEL));

        sword.setAttribute(ReferenceItems.LEVEL, 5.5);
        assertTrue(sword.isNumber(ReferenceItems.LEVEL));
        assertEquals(5.5, sword.getNumber(ReferenceItems.LEVEL));
        assertThrows(IllegalArgumentException.class, () -> sword.getText(ReferenceItems.LEVEL));
    }

    /**
     * An item overrides only an attribute of its definition, with a value given, and a stackable item overrides none.
     */
    @Test
    void testOverrideRefusals()
    {
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        final ItemDefinition stackable = ReferenceItems.builder("ration", "Ration", "food", ReferenceItems.COMMON)
                                                       .maxStack(5)
                                                       .attribute(ReferenceItems.LEVEL, 1.0)
                                                       .build();
        final Item rations = new Item(stackable, 3);

        assertThrows(IllegalArgumentException.class, () -> sword.setAttribute(ABSENT, 1.0));
        assertThrows(IllegalArgumentException.class, () -> sword.setAttribute(ABSENT, "text"));
        assertThrows(IllegalArgumentException.class, () -> sword.setAttribute(null, 1.0));
        assertThrows(IllegalArgumentException.class, () -> sword.setAttribute(ReferenceItems.LEVEL, null));
        assertThrows(IllegalStateException.class, () -> rations.setAttribute(ReferenceItems.LEVEL, 2.0));
        assertThrows(IllegalStateException.class, () -> rations.setAttribute(ReferenceItems.LEVEL, "two"));
        assertThrows(IllegalArgumentException.class, () -> rations.setAttribute(ABSENT, 2.0));
        assertFalse(sword.isOverridden(ReferenceItems.LEVEL));
        assertFalse(rations.isOverridden(ReferenceItems.LEVEL));
        assertEquals(1.0, rations.getNumber(ReferenceItems.LEVEL));
    }

    /**
     * Reading an absent attribute or a {@code null} id is refused.
     */
    @Test
    void testReadRefusals()
    {
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        sword.setAttribute(ReferenceItems.LEVEL, 2.0);

        assertThrows(IllegalArgumentException.class, () -> sword.hasAttribute(null));
        assertThrows(IllegalArgumentException.class, () -> sword.isOverridden(ABSENT));
        assertThrows(IllegalArgumentException.class, () -> sword.isNumber(ABSENT));
        assertThrows(IllegalArgumentException.class, () -> sword.getNumber(ABSENT));
        assertThrows(IllegalArgumentException.class, () -> sword.getText(ABSENT));
        assertThrows(IllegalArgumentException.class, () -> sword.getNumber(null));
    }
}
