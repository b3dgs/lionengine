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

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Tests of the content of a container item, a pocket: created with the item, kept across moves, sorts and slots, a
 * pocket refused in a pocket, the categories the container does not accept refused, and the automatic add that never
 * looks into a pocket (REQ-INV-006, ADR-0170 decision 9, ADR-0176).
 */
final class ContainerTest
{
    /** Slot of the belt. */
    private static final String BELT = "belt";

    /**
     * Places an item in an inventory.
     *
     * @param inventory The inventory.
     * @param definition The definition.
     * @param count The count.
     * @param column The column.
     * @param row The row.
     * @return The placed item.
     */
    private static Item placed(Inventory inventory, ItemDefinition definition, int count, int column, int row)
    {
        final Item item = new Item(definition, count);
        assertTrue(inventory.place(item, column, row));
        return item;
    }

    /**
     * Creates a belt pouch holding a stack of 7 potions at its top-left cell and a scroll at column 3.
     *
     * @return The pouch.
     */
    private static Item filledPouch()
    {
        final Item pouch = new Item(ReferenceItems.BELT_POUCH);
        placed(pouch.getContent(), ReferenceItems.HEALTH_POTION, 7, 0, 0);
        placed(pouch.getContent(), ReferenceItems.SCROLL, 1, 3, 0);
        return pouch;
    }

    /**
     * Creates the test.
     */
    ContainerTest()
    {
        super();
    }

    /**
     * The content is created with the item, empty, with the container grid of the definition, and stays the same
     * inventory; an item that is not a container has none, and each container item has its own.
     */
    @Test
    void testContentCreated()
    {
        final Item pouch = new Item(ReferenceItems.BELT_POUCH);
        final Inventory content = pouch.getContent();

        assertEquals(4, content.getColumns());
        assertEquals(2, content.getRows());
        assertTrue(content.getItems().isEmpty());
        assertSame(content, pouch.getContent());
        assertNotSame(content, new Item(ReferenceItems.BELT_POUCH).getContent());
        assertNull(new Item(ReferenceItems.SHORT_SWORD).getContent());
        assertNull(new Item(ReferenceItems.HEALTH_POTION, 5).getContent());
    }

    /**
     * The content moves with the item: placed, moved, removed, placed in another inventory, equipped and unequipped,
     * it keeps its items at their cells.
     */
    @Test
    void testContentKeptAcrossMoves()
    {
        final Item pouch = filledPouch();
        final Inventory content = pouch.getContent();
        final String[] cells =
        {
            "P..L", "...L"
        };
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        final Inventory chest = new Inventory(2, 2);
        final Equipment equipment = new Equipment();
        equipment.addSlot(BELT, List.of("pocket"));

        assertTrue(backpack.place(pouch, 0, 0));
        assertTrue(backpack.move(pouch, 5, 2));
        assertSame(content, pouch.getContent());
        assertArrayEquals(cells, ReferenceItems.cells(content));
        backpack.remove(pouch);
        assertTrue(chest.place(pouch, 0, 0));
        assertArrayEquals(cells, ReferenceItems.cells(content));
        chest.remove(pouch);
        assertNull(equipment.equip(BELT, pouch));
        assertArrayEquals(cells, ReferenceItems.cells(content));
        assertSame(pouch, equipment.unequip(BELT));

        assertSame(content, pouch.getContent());
        assertArrayEquals(cells, ReferenceItems.cells(content));
        assertEquals(7, content.count(ReferenceItems.HEALTH_POTION));
        assertSame(content, content.getItemAt(0, 0).getInventory());
    }

    /**
     * A sort of the inventory holding the pouch moves the pouch and leaves its content as it is; a sort of the content
     * repacks the content only.
     */
    @Test
    void testContentKeptAcrossSort()
    {
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        placed(backpack, ReferenceItems.HEALTH_POTION, 3, 0, 0);
        final Item pouch = filledPouch();
        assertTrue(backpack.place(pouch, 4, 1));
        placed(backpack, ReferenceItems.SHORT_SWORD, 1, 9, 0);
        final Inventory content = pouch.getContent();

        assertTrue(backpack.sort());

        assertArrayEquals(new String[]
        {
            "WBBP......", "WBB.......", "W.........", ".........."
        }, ReferenceItems.cells(backpack));
        assertArrayEquals(new String[]
        {
            "P..L", "...L"
        }, ReferenceItems.cells(content));
        assertEquals(3, backpack.count(ReferenceItems.HEALTH_POTION));

        assertTrue(content.sort());

        assertArrayEquals(new String[]
        {
            "LP..", "L..."
        }, ReferenceItems.cells(content));
        assertArrayEquals(new String[]
        {
            "WBBP......", "WBB.......", "W.........", ".........."
        }, ReferenceItems.cells(backpack));
    }

    /**
     * A pocket is refused in the content of any container item: another pocket, the pocket itself, and a container
     * that accepts every category; the content of a container accepting every category takes the other items.
     */
    @Test
    void testPocketRefusedInPocket()
    {
        final Item pouch = new Item(ReferenceItems.BELT_POUCH);
        final Item other = new Item(ReferenceItems.BELT_POUCH);
        final ItemDefinition bagDefinition = ReferenceItems.builder("bag", "Bag", "pocket", ReferenceItems.COMMON)
                                                           .size(2, 2)
                                                           .container(4, 4)
                                                           .build();
        final Item bag = new Item(bagDefinition);
        final Inventory content = pouch.getContent();

        assertFalse(content.canPlace(other, 0, 0));
        assertFalse(content.place(other, 0, 0));
        assertEquals(1, content.add(other));
        assertFalse(content.place(pouch, 0, 0));
        assertFalse(bag.getContent().place(other, 0, 0));
        assertFalse(bag.getContent().place(bag, 0, 0));
        assertEquals(1, bag.getContent().add(new Item(bagDefinition)));

        assertTrue(content.getItems().isEmpty());
        assertTrue(bag.getContent().getItems().isEmpty());
        assertTrue(other.isNowhere());
        assertTrue(bag.getContent().place(new Item(ReferenceItems.SHORT_SWORD), 0, 0));
        assertEquals(0, bag.getContent().add(new Item(ReferenceItems.ARROW, 30)));
    }

    /**
     * The categories a container lists are checked like a filter: the potion and the scroll enter the belt pouch,
     * the arrow, the sword, the shield and the armor do not; a container accepting an empty list takes nothing.
     */
    @Test
    void testCategoriesRefused()
    {
        final Inventory content = new Item(ReferenceItems.BELT_POUCH).getContent();
        final Item arrows = new Item(ReferenceItems.ARROW, 30);
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);

        assertFalse(content.canPlace(arrows, 0, 0));
        assertEquals(30, content.add(arrows));
        assertFalse(content.place(sword, 0, 0));
        assertEquals(1, content.add(new Item(ReferenceItems.ROUND_SHIELD)));
        assertEquals(1, content.add(new Item(ReferenceItems.LEATHER_ARMOR)));
        assertTrue(content.getItems().isEmpty());
        assertEquals(30, arrows.getCount());

        assertEquals(0, content.add(new Item(ReferenceItems.HEALTH_POTION, 20)));
        assertEquals(0, content.add(new Item(ReferenceItems.HEALTH_POTION, 5)));
        assertEquals(0, content.add(new Item(ReferenceItems.SCROLL, 4)));
        assertArrayEquals(new String[]
        {
            "PPL.", "..L."
        }, ReferenceItems.cells(content));

        final ItemDefinition closed = ReferenceItems.builder("closed", "Closed", "pocket", ReferenceItems.COMMON)
                                                    .container(1, 1, List.of())
                                                    .build();
        final Inventory nothing = new Item(closed).getContent();
        assertEquals(1, nothing.add(new Item(ReferenceItems.HEALTH_POTION)));
        assertTrue(nothing.getItems().isEmpty());
    }

    /**
     * The automatic add and the counts of an inventory never look into its pockets: a potion added to the backpack
     * starts its own stack beside the stack of the pouch.
     */
    @Test
    void testAddDoesNotLookIntoPockets()
    {
        final Inventory backpack = new Inventory(4, 2);
        final Item pouch = filledPouch();
        assertTrue(backpack.place(pouch, 0, 0));

        assertEquals(0, backpack.add(new Item(ReferenceItems.HEALTH_POTION, 2)));

        assertEquals(2, backpack.count(ReferenceItems.HEALTH_POTION));
        assertEquals(7, pouch.getContent().count(ReferenceItems.HEALTH_POTION));
        assertArrayEquals(new String[]
        {
            "BBP.", "BB.."
        }, ReferenceItems.cells(backpack));
    }

    /**
     * An item moves between the backpack and a pocket with a remove and a place; a listener of the content receives
     * the content as its inventory, a listener of the backpack sees nothing of the content.
     */
    @Test
    void testContentListeners()
    {
        final Inventory backpack = new Inventory(4, 2);
        final Item pouch = new Item(ReferenceItems.BELT_POUCH);
        assertTrue(backpack.place(pouch, 0, 0));
        final Item potions = placed(backpack, ReferenceItems.HEALTH_POTION, 5, 2, 0);
        final Inventory content = pouch.getContent();
        final List<String> events = new ArrayList<>();
        backpack.addListener(new InventoryListener()
        {
            @Override
            public void onItemRemoved(Inventory inventory, Item item, int column, int row)
            {
                events.add((inventory == backpack ? "backpack" : "?") + " removed " + column + "," + row);
            }
        });
        content.addListener(new InventoryListener()
        {
            @Override
            public void onItemAdded(Inventory inventory, Item item)
            {
                events.add((inventory == content ? "content" : "?") + " added " + item.getColumn() + "," + item.getRow());
            }
        });

        backpack.remove(potions);
        assertTrue(content.place(potions, 1, 1));
        assertTrue(content.move(potions, 2, 1));

        assertEquals(List.of("backpack removed 2,0", "content added 1,1"), events);
        assertSame(content, potions.getInventory());
    }
}
