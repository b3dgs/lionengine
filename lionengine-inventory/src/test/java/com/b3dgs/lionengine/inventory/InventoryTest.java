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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests of {@link Inventory}: the grid, placement, move, removal, the filter, the order of the items, the automatic
 * add, the stacks (merge, split, count, take), each refusal, and no allocation by the queries (REQ-INV-002,
 * REQ-INV-003, REQ-INV-004, REQ-INV-010, ADR-0170, ADR-0172).
 */
final class InventoryTest
{
    /** Category accepted by the filtered inventories. */
    private static final String POTION = "potion";

    /**
     * Creates the reference backpack, empty.
     *
     * @return The backpack.
     */
    private static Inventory backpack()
    {
        return new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
    }

    /**
     * Creates an item placed in an inventory.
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
     * Adds the reference items in a fixed order.
     *
     * @param inventory The inventory.
     */
    private static void addReference(Inventory inventory)
    {
        assertEquals(0, inventory.add(new Item(ReferenceItems.SHORT_SWORD)));
        assertEquals(0, inventory.add(new Item(ReferenceItems.ROUND_SHIELD)));
        assertEquals(0, inventory.add(new Item(ReferenceItems.LEATHER_ARMOR)));
        assertEquals(0, inventory.add(new Item(ReferenceItems.HEALTH_POTION, 5)));
        assertEquals(0, inventory.add(new Item(ReferenceItems.ARROW, 40)));
        assertEquals(0, inventory.add(new Item(ReferenceItems.SCROLL, 3)));
        assertEquals(0, inventory.add(new Item(ReferenceItems.ROUND_SHIELD)));
        assertEquals(0, inventory.add(new Item(ReferenceItems.LEATHER_ARMOR)));
    }

    /**
     * Creates the test.
     */
    InventoryTest()
    {
        super();
    }

    /**
     * The grid keeps its size; each side is at least 1 and the grid at most 4,096 cells.
     */
    @Test
    void testSize()
    {
        final Inventory inventory = backpack();
        assertEquals(10, inventory.getColumns());
        assertEquals(4, inventory.getRows());
        assertTrue(inventory.getItems().isEmpty());
        assertEquals(4096, Inventory.MAX_CELLS);
        assertEquals(64, new Inventory(64, 64).getRows());
        assertEquals(4096, new Inventory(4096, 1).getColumns());
        assertEquals(1, new Inventory(1, 1).getColumns());

        final ItemFilter all = definition -> true;
        assertThrows(IllegalArgumentException.class, () -> new Inventory(0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(-1, 5));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(4097, 1));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(1, 4097));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(65, 64));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(0, 1, all));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(65, 64, all));
        assertThrows(IllegalArgumentException.class, () -> new Inventory(2, 2, null));
    }

    /**
     * A cell is read inside the grid only; a free cell has no item.
     */
    @Test
    void testItemAt()
    {
        final Inventory inventory = backpack();

        assertNull(inventory.getItemAt(0, 0));
        assertNull(inventory.getItemAt(9, 3));
        assertThrows(IllegalArgumentException.class, () -> inventory.getItemAt(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> inventory.getItemAt(10, 0));
        assertThrows(IllegalArgumentException.class, () -> inventory.getItemAt(0, -1));
        assertThrows(IllegalArgumentException.class, () -> inventory.getItemAt(0, 4));
    }

    /**
     * A placed item covers its rectangle of cells from its top-left cell, rows downward.
     */
    @Test
    void testPlace()
    {
        final Inventory inventory = backpack();
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        final Item armor = new Item(ReferenceItems.LEATHER_ARMOR);

        assertTrue(inventory.place(sword, 2, 1));
        assertTrue(inventory.place(armor, 8, 1));
        assertSame(inventory, sword.getInventory());
        assertEquals(2, sword.getColumn());
        assertEquals(1, sword.getRow());
        assertArrayEquals(new String[]
        {
            "..........", "..W.....AA", "..W.....AA", "..W.....AA"
        }, ReferenceItems.cells(inventory));
        assertSame(sword, inventory.getItemAt(2, 3));
        assertSame(armor, inventory.getItemAt(9, 1));
        assertEquals(List.of(sword, armor), inventory.getItems());
    }

    /**
     * Two items never share a cell.
     */
    @Test
    void testPlaceOverlap()
    {
        final Inventory inventory = backpack();
        placed(inventory, ReferenceItems.ROUND_SHIELD, 1, 0, 0);
        final Item potion = new Item(ReferenceItems.HEALTH_POTION);
        final Item armor = new Item(ReferenceItems.LEATHER_ARMOR);

        assertFalse(inventory.place(potion, 1, 1));
        assertFalse(inventory.place(armor, 1, 0));
        assertFalse(potion.hasInventory());
        assertFalse(armor.hasInventory());
        assertTrue(inventory.place(potion, 2, 0));
        assertTrue(inventory.place(armor, 2, 1));
        assertArrayEquals(new String[]
        {
            "SSP.......", "SSAA......", "..AA......", "..AA......"
        }, ReferenceItems.cells(inventory));
    }

    /**
     * An exchange places the item held and returns the one item of its cells, in one change told as a removal then an
     * addition, both once complete; on free cells it is a placement (KIT-10, ADR-0467).
     */
    @Test
    void testExchange()
    {
        final Inventory inventory = backpack();
        final Item shield = placed(inventory, ReferenceItems.ROUND_SHIELD, 1, 3, 0);
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        final List<String> events = new ArrayList<>();
        inventory.addListener(new InventoryListener()
        {
            @Override
            public void onItemRemoved(Inventory source, Item item, int column, int row)
            {
                events.add("removed " + column + "," + row + " " + (source.getItemAt(4, 0) == sword));
            }

            @Override
            public void onItemAdded(Inventory source, Item item)
            {
                events.add("added " + item.getColumn() + "," + item.getRow());
            }
        });

        assertSame(shield, inventory.exchange(sword, 4, 0));
        assertFalse(shield.hasInventory());
        assertSame(sword, inventory.getItemAt(4, 2));
        assertNull(inventory.getItemAt(3, 0));
        assertEquals(List.of(sword), inventory.getItems());
        assertEquals(List.of("removed 3,0 true", "added 4,0"), events);

        events.clear();
        assertNull(inventory.exchange(shield, 0, 0));
        assertSame(shield, inventory.getItemAt(1, 1));
        assertEquals(List.of("added 0,0"), events);
    }

    /**
     * A refused exchange returns the item given and changes nothing: two items covered, cells outside the grid, an item
     * already placed, a spent item, a definition the filter refuses.
     */
    @Test
    void testExchangeRefused()
    {
        final Inventory inventory = backpack();
        final Item shield = placed(inventory, ReferenceItems.ROUND_SHIELD, 1, 0, 0);
        final Item potion = placed(inventory, ReferenceItems.HEALTH_POTION, 1, 2, 0);
        final Item armor = new Item(ReferenceItems.LEATHER_ARMOR);

        assertSame(armor, inventory.exchange(armor, 1, 0));
        assertSame(armor, inventory.exchange(armor, 9, 0));
        assertSame(armor, inventory.exchange(armor, 0, 2));
        assertSame(armor, inventory.exchange(armor, -1, 0));
        assertSame(shield, inventory.exchange(shield, 2, 0));
        assertFalse(armor.hasInventory());
        assertEquals(List.of(shield, potion), inventory.getItems());
        final Item spent = new Item(ReferenceItems.HEALTH_POTION);
        inventory.merge(spent, potion);
        assertSame(spent, inventory.exchange(spent, 5, 0));
        final Inventory picky = new Inventory(4, 4, definition -> false);
        assertSame(armor, picky.exchange(armor, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> inventory.exchange(null, 0, 0));
    }

    /**
     * No item crosses an edge; a refused placement changes nothing.
     */
    @Test
    void testPlaceEdges()
    {
        final Inventory inventory = backpack();
        final Item armor = new Item(ReferenceItems.LEATHER_ARMOR);

        assertFalse(inventory.place(armor, 9, 0));
        assertFalse(inventory.place(armor, 0, 2));
        assertFalse(inventory.place(armor, -1, 0));
        assertFalse(inventory.place(armor, 0, -1));
        assertFalse(inventory.place(armor, Integer.MAX_VALUE, 0));
        assertFalse(inventory.place(armor, 0, Integer.MAX_VALUE));
        assertFalse(inventory.place(armor, Integer.MIN_VALUE, Integer.MIN_VALUE));
        assertFalse(armor.hasInventory());
        assertTrue(inventory.getItems().isEmpty());
        assertTrue(inventory.place(armor, 8, 1));
        assertEquals(1, inventory.getItems().size());
    }

    /**
     * An item already in an inventory, this one included, and a {@code null} item are refused by a placement.
     */
    @Test
    void testPlaceRefusals()
    {
        final Inventory inventory = backpack();
        final Inventory other = backpack();
        final Item sword = placed(inventory, ReferenceItems.SHORT_SWORD, 1, 0, 0);
        final Item shield = placed(other, ReferenceItems.ROUND_SHIELD, 1, 0, 0);

        assertFalse(inventory.place(sword, 3, 0));
        assertFalse(inventory.place(shield, 3, 0));
        assertEquals(0, sword.getColumn());
        assertSame(other, shield.getInventory());
        assertEquals(1, inventory.getItems().size());
        assertThrows(IllegalArgumentException.class, () -> inventory.place(null, 0, 0));
    }

    /**
     * A placement is asked without changing anything: as a placement for an item that is nowhere, as a move for an
     * item of this inventory, refused for an item of another inventory.
     */
    @Test
    void testCanPlace()
    {
        final Inventory inventory = backpack();
        final Inventory other = backpack();
        final Item sword = placed(inventory, ReferenceItems.SHORT_SWORD, 1, 0, 0);
        final Item potion = placed(other, ReferenceItems.HEALTH_POTION, 1, 0, 0);
        final Item shield = new Item(ReferenceItems.ROUND_SHIELD);

        assertTrue(inventory.canPlace(sword, 0, 1));
        assertFalse(inventory.canPlace(sword, 0, 2));
        assertTrue(inventory.canPlace(sword, 9, 0));
        assertFalse(inventory.canPlace(shield, 0, 0));
        assertTrue(inventory.canPlace(shield, 1, 0));
        assertFalse(inventory.canPlace(shield, 9, 0));
        assertFalse(inventory.canPlace(potion, 5, 0));
        assertTrue(other.canPlace(potion, 5, 0));
        assertThrows(IllegalArgumentException.class, () -> inventory.canPlace(null, 0, 0));

        assertFalse(shield.hasInventory());
        assertEquals(0, sword.getRow());
        assertSame(other, potion.getInventory());
        assertEquals(1, inventory.getItems().size());
    }

    /**
     * A move changes the cell of an item of this inventory, its own cells counting as free; a refused move changes
     * nothing.
     */
    @Test
    void testMove()
    {
        final Inventory inventory = backpack();
        final Item sword = placed(inventory, ReferenceItems.SHORT_SWORD, 1, 0, 0);
        final Item potion = placed(inventory, ReferenceItems.HEALTH_POTION, 1, 1, 1);

        assertTrue(inventory.move(sword, 0, 1));
        assertEquals(1, sword.getRow());
        assertNull(inventory.getItemAt(0, 0));
        assertSame(sword, inventory.getItemAt(0, 3));

        assertFalse(inventory.move(sword, 1, 0));
        assertFalse(inventory.move(sword, 9, 2));
        assertFalse(inventory.move(sword, -1, 0));
        assertTrue(inventory.move(sword, 0, 1));
        assertArrayEquals(new String[]
        {
            "..........", "WP........", "W.........", "W........."
        }, ReferenceItems.cells(inventory));
        assertSame(potion, inventory.getItemAt(1, 1));
    }

    /**
     * A move of an item that is not in this inventory, or of a {@code null} item, is refused with an exception.
     */
    @Test
    void testMoveRefusals()
    {
        final Inventory inventory = backpack();
        final Inventory other = backpack();
        final Item elsewhere = placed(other, ReferenceItems.HEALTH_POTION, 1, 0, 0);
        final Item nowhere = new Item(ReferenceItems.HEALTH_POTION);

        assertThrows(IllegalArgumentException.class, () -> inventory.move(null, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> inventory.move(nowhere, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> inventory.move(elsewhere, 1, 0));
        assertFalse(nowhere.hasInventory());
        assertEquals(0, elsewhere.getColumn());
        assertTrue(inventory.getItems().isEmpty());
    }

    /**
     * A removed item is nowhere and its cells are free; only an item of this inventory is removed.
     */
    @Test
    void testRemove()
    {
        final Inventory inventory = backpack();
        final Inventory other = backpack();
        final Item shield = placed(inventory, ReferenceItems.ROUND_SHIELD, 1, 4, 2);
        final Item elsewhere = placed(other, ReferenceItems.HEALTH_POTION, 1, 0, 0);

        inventory.remove(shield);
        assertFalse(shield.hasInventory());
        assertNull(inventory.getItemAt(4, 2));
        assertNull(inventory.getItemAt(5, 3));
        assertTrue(inventory.getItems().isEmpty());

        assertThrows(IllegalArgumentException.class, () -> inventory.remove(shield));
        assertThrows(IllegalArgumentException.class, () -> inventory.remove(elsewhere));
        assertThrows(IllegalArgumentException.class, () -> inventory.remove(null));
        assertSame(other, elsewhere.getInventory());
        assertTrue(inventory.place(shield, 0, 0));
    }

    /**
     * The filter is checked by a placement asked, a placement and an add.
     */
    @Test
    void testFilter()
    {
        final Inventory belt = new Inventory(4, 2, definition -> POTION.equals(definition.getCategory()));
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        final Item scroll = new Item(ReferenceItems.SCROLL, 2);

        assertFalse(belt.canPlace(sword, 0, 0));
        assertFalse(belt.place(sword, 0, 0));
        assertEquals(2, belt.add(scroll));
        assertEquals(2, scroll.getCount());
        assertFalse(scroll.hasInventory());
        assertTrue(belt.getItems().isEmpty());

        final Item potion = new Item(ReferenceItems.HEALTH_POTION, 4);
        assertTrue(belt.canPlace(potion, 3, 1));
        assertTrue(belt.place(potion, 3, 1));
        assertEquals(0, belt.add(new Item(ReferenceItems.HEALTH_POTION, 6)));
        assertEquals(10, potion.getCount());
    }

    /**
     * The query of the filter: {@code true} for every definition without a filter, the answer of the filter
     * otherwise, a pocket refusing a pocket and the categories it does not list; the content and the cells are not
     * looked at, and the arguments are checked.
     */
    @Test
    void testAccepts()
    {
        final Inventory open = new Inventory(2, 2);
        assertTrue(open.accepts(ReferenceItems.SHORT_SWORD));
        assertTrue(open.accepts(ReferenceItems.BELT_POUCH));

        final Inventory belt = new Inventory(4, 2, definition -> POTION.equals(definition.getCategory()));
        assertTrue(belt.accepts(ReferenceItems.HEALTH_POTION));
        assertFalse(belt.accepts(ReferenceItems.SHORT_SWORD));

        final Inventory pocket = new Item(ReferenceItems.BELT_POUCH).getContent();
        assertFalse(pocket.accepts(ReferenceItems.BELT_POUCH));
        assertTrue(pocket.accepts(ReferenceItems.HEALTH_POTION));
        assertFalse(pocket.accepts(ReferenceItems.SHORT_SWORD));

        assertThrows(IllegalArgumentException.class, () -> open.accepts(null));
    }

    /**
     * The items are walked in row-major order of their top-left cells, whatever the order of the calls; the view
     * cannot be changed.
     */
    @Test
    void testItemsOrder()
    {
        final Inventory inventory = backpack();
        final Item a = placed(inventory, ReferenceItems.HEALTH_POTION, 1, 5, 2);
        final Item b = placed(inventory, ReferenceItems.HEALTH_POTION, 1, 0, 3);
        final Item c = placed(inventory, ReferenceItems.HEALTH_POTION, 1, 9, 0);
        final Item d = placed(inventory, ReferenceItems.HEALTH_POTION, 1, 2, 2);

        assertEquals(List.of(c, d, a, b), inventory.getItems());
        assertTrue(inventory.move(c, 1, 3));
        assertEquals(List.of(d, a, b, c), inventory.getItems());
        inventory.remove(a);
        assertEquals(List.of(d, b, c), inventory.getItems());

        final List<Item> items = inventory.getItems();
        final Item e = new Item(ReferenceItems.ARROW);
        assertThrows(UnsupportedOperationException.class, () -> items.add(e));
        assertSame(items, inventory.getItems());
    }

    /**
     * An add places each item at the first free rectangle in row-major order.
     */
    @Test
    void testAddOrder()
    {
        final Inventory inventory = backpack();
        addReference(inventory);

        assertArrayEquals(new String[]
        {
            "WSSAAPRLSS", "WSSAAAALSS", "W..AAAA...", ".....AA..."
        }, ReferenceItems.cells(inventory));
        assertEquals(8, inventory.getItems().size());
    }

    /**
     * The same content gives the same layout.
     */
    @Test
    void testAddDeterministic()
    {
        final Inventory first = backpack();
        final Inventory second = backpack();
        addReference(first);
        addReference(second);

        assertArrayEquals(ReferenceItems.cells(first), ReferenceItems.cells(second));
        for (int i = 0; i < first.getItems().size(); i++)
        {
            final Item a = first.getItems().get(i);
            final Item b = second.getItems().get(i);
            assertSame(a.getDefinition(), b.getDefinition());
            assertEquals(a.getColumn(), b.getColumn());
            assertEquals(a.getRow(), b.getRow());
            assertEquals(a.getCount(), b.getCount());
        }
    }

    /**
     * A stackable count fills the stack that is not full, and the rest becomes a new stack.
     */
    @Test
    void testAddStacks()
    {
        final Inventory inventory = backpack();
        final Item first = new Item(ReferenceItems.ARROW, 60);
        final Item second = new Item(ReferenceItems.ARROW, 60);
        final Item third = new Item(ReferenceItems.ARROW, 99);

        assertEquals(0, inventory.add(first));
        assertEquals(0, inventory.add(second));
        assertEquals(99, first.getCount());
        assertEquals(21, second.getCount());
        assertEquals(1, second.getColumn());

        assertEquals(0, inventory.add(third));
        assertEquals(99, second.getCount());
        assertEquals(21, third.getCount());
        assertEquals(2, third.getColumn());
        assertEquals(0, third.getRow());
        assertEquals(219, inventory.count(ReferenceItems.ARROW));
    }

    /**
     * The count is poured into the stacks in row-major order of their cells, not in the order they were placed; full
     * stacks are skipped.
     */
    @Test
    void testAddPourOrder()
    {
        final Inventory inventory = backpack();
        placed(inventory, ReferenceItems.HEALTH_POTION, 1, 0, 0);
        final Item lower = placed(inventory, ReferenceItems.ARROW, 90, 3, 1);
        final Item upper = placed(inventory, ReferenceItems.ARROW, 95, 7, 0);
        final Item full = placed(inventory, ReferenceItems.ARROW, 99, 0, 2);
        final Item added = new Item(ReferenceItems.ARROW, 20);

        assertEquals(0, inventory.add(added));
        assertEquals(99, upper.getCount());
        assertEquals(99, lower.getCount());
        assertEquals(99, full.getCount());
        assertEquals(7, added.getCount());
        assertEquals(1, added.getColumn());
        assertEquals(0, added.getRow());
    }

    /**
     * An item whose whole count was poured is spent: count 0, nowhere, refused by every placement.
     */
    @Test
    void testAddSpent()
    {
        final Inventory inventory = backpack();
        final Item stack = placed(inventory, ReferenceItems.HEALTH_POTION, 15, 0, 0);
        final Item target = placed(inventory, ReferenceItems.HEALTH_POTION, 1, 5, 0);
        final Item added = new Item(ReferenceItems.HEALTH_POTION, 5);

        assertEquals(0, inventory.add(added));
        assertEquals(20, stack.getCount());
        assertEquals(0, added.getCount());
        assertFalse(added.hasInventory());
        assertEquals(2, inventory.getItems().size());

        assertFalse(inventory.canPlace(added, 1, 0));
        assertFalse(inventory.place(added, 1, 0));
        assertEquals(0, inventory.add(added));
        assertEquals(0, inventory.merge(added, target));
        assertEquals(1, target.getCount());
        assertEquals(2, inventory.getItems().size());
    }

    /**
     * The count that finds no room stays with the item, which stays nowhere.
     */
    @Test
    void testAddNoRoom()
    {
        final Inventory quiver = new Inventory(1, 1);
        final Item stack = placed(quiver, ReferenceItems.ARROW, 90, 0, 0);
        final Item arrows = new Item(ReferenceItems.ARROW, 20);

        assertEquals(11, quiver.add(arrows));
        assertEquals(99, stack.getCount());
        assertEquals(11, arrows.getCount());
        assertFalse(arrows.hasInventory());

        final Inventory small = new Inventory(2, 2);
        assertEquals(0, small.add(new Item(ReferenceItems.ROUND_SHIELD)));
        final Item potion = new Item(ReferenceItems.HEALTH_POTION, 3);
        assertEquals(3, small.add(potion));
        assertEquals(3, potion.getCount());
        assertFalse(potion.hasInventory());

        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        assertEquals(1, new Inventory(10, 2).add(sword));
        assertFalse(sword.hasInventory());
    }

    /**
     * An item already in an inventory keeps its whole count and nothing changes; a {@code null} item is refused.
     */
    @Test
    void testAddRefusals()
    {
        final Inventory inventory = backpack();
        final Inventory other = backpack();
        final Item stack = placed(inventory, ReferenceItems.HEALTH_POTION, 10, 0, 0);
        final Item here = placed(inventory, ReferenceItems.HEALTH_POTION, 5, 1, 0);
        final Item elsewhere = placed(other, ReferenceItems.HEALTH_POTION, 7, 0, 0);

        assertEquals(5, inventory.add(here));
        assertEquals(7, inventory.add(elsewhere));
        assertEquals(10, stack.getCount());
        assertEquals(5, here.getCount());
        assertEquals(7, elsewhere.getCount());
        assertSame(other, elsewhere.getInventory());
        assertEquals(2, inventory.getItems().size());
        assertThrows(IllegalArgumentException.class, () -> inventory.add(null));
    }

    /**
     * A merge pours as much as fits; an emptied source is removed and spent.
     */
    @Test
    void testMerge()
    {
        final Inventory inventory = backpack();
        final Item target = placed(inventory, ReferenceItems.HEALTH_POTION, 15, 0, 0);
        final Item source = placed(inventory, ReferenceItems.HEALTH_POTION, 12, 1, 0);
        final Item small = placed(inventory, ReferenceItems.HEALTH_POTION, 3, 2, 0);

        assertEquals(5, inventory.merge(source, target));
        assertEquals(20, target.getCount());
        assertEquals(7, source.getCount());
        assertSame(source, inventory.getItemAt(1, 0));

        assertEquals(0, inventory.merge(source, target));
        assertEquals(7, source.getCount());

        assertEquals(7, inventory.merge(source, small));
        assertEquals(10, small.getCount());
        assertEquals(0, source.getCount());
        assertFalse(source.hasInventory());
        assertNull(inventory.getItemAt(1, 0));
        assertEquals(List.of(target, small), inventory.getItems());
    }

    /**
     * A stack that is nowhere (held by the pointer) is poured into a stack of the inventory.
     */
    @Test
    void testMergeHeld()
    {
        final Inventory inventory = backpack();
        final Item first = placed(inventory, ReferenceItems.HEALTH_POTION, 15, 0, 0);
        final Item second = placed(inventory, ReferenceItems.HEALTH_POTION, 10, 1, 0);
        final Item held = new Item(ReferenceItems.HEALTH_POTION, 8);

        assertEquals(5, inventory.merge(held, first));
        assertEquals(3, held.getCount());
        assertFalse(held.hasInventory());
        assertEquals(3, inventory.merge(held, second));
        assertEquals(13, second.getCount());
        assertEquals(0, held.getCount());
        assertEquals(2, inventory.getItems().size());
    }

    /**
     * A merge of the same item, of different definitions or of items that do not stack moves nothing; a target that
     * is not in this inventory or a source in another one is refused with an exception.
     */
    @Test
    void testMergeRefusals()
    {
        final Inventory inventory = backpack();
        final Inventory other = backpack();
        final Item potion = placed(inventory, ReferenceItems.HEALTH_POTION, 5, 0, 0);
        final Item scroll = placed(inventory, ReferenceItems.SCROLL, 2, 1, 0);
        final Item sword = placed(inventory, ReferenceItems.SHORT_SWORD, 1, 2, 0);
        final Item elsewhere = placed(other, ReferenceItems.HEALTH_POTION, 5, 0, 0);
        final Item nowhere = new Item(ReferenceItems.HEALTH_POTION, 2);
        final Item swordHeld = new Item(ReferenceItems.SHORT_SWORD);

        assertEquals(0, inventory.merge(potion, potion));
        assertEquals(0, inventory.merge(scroll, potion));
        assertEquals(0, inventory.merge(swordHeld, sword));
        assertThrows(IllegalArgumentException.class, () -> inventory.merge(null, potion));
        assertThrows(IllegalArgumentException.class, () -> inventory.merge(nowhere, null));
        assertThrows(IllegalArgumentException.class, () -> inventory.merge(potion, nowhere));
        assertThrows(IllegalArgumentException.class, () -> inventory.merge(potion, elsewhere));
        assertThrows(IllegalArgumentException.class, () -> inventory.merge(elsewhere, potion));
        assertEquals(5, potion.getCount());
        assertEquals(2, scroll.getCount());
        assertEquals(2, nowhere.getCount());
        assertEquals(5, elsewhere.getCount());
        assertEquals(1, swordHeld.getCount());
    }

    /**
     * A split takes a part of a stack out as a new item that is nowhere; the stack keeps its cells and the rest.
     */
    @Test
    void testSplit()
    {
        final Inventory inventory = backpack();
        final Item stack = placed(inventory, ReferenceItems.HEALTH_POTION, 20, 3, 1);

        final Item part = inventory.split(stack, 7);
        assertNotSame(stack, part);
        assertSame(ReferenceItems.HEALTH_POTION, part.getDefinition());
        assertEquals(7, part.getCount());
        assertFalse(part.hasInventory());
        assertEquals(13, stack.getCount());
        assertSame(stack, inventory.getItemAt(3, 1));

        assertEquals(1, inventory.split(stack, 1).getCount());
        assertEquals(11, inventory.split(stack, 11).getCount());
        assertEquals(1, stack.getCount());
        assertEquals(1, inventory.getItems().size());
    }

    /**
     * A split count out of {@code [1, count - 1]}, an item that is not in this inventory and a {@code null} item are
     * refused with an exception, and nothing is changed.
     */
    @Test
    void testSplitRefusals()
    {
        final Inventory inventory = backpack();
        final Inventory other = backpack();
        final Item stack = placed(inventory, ReferenceItems.HEALTH_POTION, 5, 0, 0);
        final Item sword = placed(inventory, ReferenceItems.SHORT_SWORD, 1, 1, 0);
        final Item elsewhere = placed(other, ReferenceItems.HEALTH_POTION, 5, 0, 0);
        final Item nowhere = new Item(ReferenceItems.HEALTH_POTION, 5);

        assertThrows(IllegalArgumentException.class, () -> inventory.split(stack, 0));
        assertThrows(IllegalArgumentException.class, () -> inventory.split(stack, 5));
        assertThrows(IllegalArgumentException.class, () -> inventory.split(stack, -1));
        assertThrows(IllegalArgumentException.class, () -> inventory.split(sword, 1));
        assertThrows(IllegalArgumentException.class, () -> inventory.split(nowhere, 1));
        assertThrows(IllegalArgumentException.class, () -> inventory.split(elsewhere, 1));
        assertThrows(IllegalArgumentException.class, () -> inventory.split(null, 1));
        assertEquals(5, stack.getCount());
        assertEquals(5, nowhere.getCount());
        assertEquals(5, elsewhere.getCount());
        assertEquals(4, inventory.split(stack, 4).getCount());
    }

    /**
     * The count of a definition is the sum of its items in the inventory.
     */
    @Test
    void testCount()
    {
        final Inventory inventory = backpack();
        placed(inventory, ReferenceItems.ARROW, 30, 0, 0);
        placed(inventory, ReferenceItems.ARROW, 50, 5, 0);
        placed(inventory, ReferenceItems.ARROW, 99, 0, 1);
        placed(inventory, ReferenceItems.HEALTH_POTION, 4, 1, 1);
        placed(inventory, ReferenceItems.SHORT_SWORD, 1, 9, 0);
        placed(inventory, ReferenceItems.SHORT_SWORD, 1, 8, 0);

        assertEquals(179, inventory.count(ReferenceItems.ARROW));
        assertEquals(4, inventory.count(ReferenceItems.HEALTH_POTION));
        assertEquals(2, inventory.count(ReferenceItems.SHORT_SWORD));
        assertEquals(0, inventory.count(ReferenceItems.SCROLL));
        assertThrows(IllegalArgumentException.class, () -> inventory.count(null));
    }

    /**
     * A count above the largest {@code int} is given as the largest {@code int}.
     */
    @Test
    void testCountSaturates()
    {
        final ItemDefinition coin = ReferenceItems.builder("coin", "Coin", "money", ReferenceItems.COMMON)
                                                  .maxStack(Integer.MAX_VALUE)
                                                  .build();
        final Inventory inventory = backpack();
        placed(inventory, coin, Integer.MAX_VALUE - 1, 0, 0);
        placed(inventory, coin, 1, 1, 0);
        assertEquals(Integer.MAX_VALUE, inventory.count(coin));

        placed(inventory, coin, Integer.MAX_VALUE, 2, 0);
        assertEquals(Integer.MAX_VALUE, inventory.count(coin));
        assertTrue(inventory.take(coin, Integer.MAX_VALUE));
        assertEquals(Integer.MAX_VALUE, inventory.count(coin));
    }

    /**
     * A take empties the stacks in row-major order of their cells; an emptied stack is removed and spent.
     */
    @Test
    void testTake()
    {
        final Inventory inventory = backpack();
        final Item full = placed(inventory, ReferenceItems.ARROW, 99, 0, 1);
        final Item middle = placed(inventory, ReferenceItems.ARROW, 50, 5, 0);
        final Item first = placed(inventory, ReferenceItems.ARROW, 30, 0, 0);
        final Item potion = placed(inventory, ReferenceItems.HEALTH_POTION, 4, 1, 0);

        assertTrue(inventory.take(ReferenceItems.ARROW, 60));
        assertEquals(0, first.getCount());
        assertFalse(first.hasInventory());
        assertEquals(20, middle.getCount());
        assertEquals(99, full.getCount());
        assertEquals(119, inventory.count(ReferenceItems.ARROW));

        assertTrue(inventory.take(ReferenceItems.ARROW, 119));
        assertEquals(0, inventory.count(ReferenceItems.ARROW));
        assertFalse(middle.hasInventory());
        assertFalse(full.hasInventory());
        assertEquals(List.of(potion), inventory.getItems());
        assertEquals(4, potion.getCount());
    }

    /**
     * A take is all or nothing; items that do not stack are taken one by one in row-major order.
     */
    @Test
    void testTakeAllOrNothing()
    {
        final Inventory inventory = backpack();
        final Item first = placed(inventory, ReferenceItems.ARROW, 30, 0, 0);
        final Item second = placed(inventory, ReferenceItems.ARROW, 10, 1, 0);

        assertFalse(inventory.take(ReferenceItems.ARROW, 41));
        assertEquals(30, first.getCount());
        assertEquals(10, second.getCount());
        assertFalse(inventory.take(ReferenceItems.SCROLL, 1));
        assertTrue(inventory.take(ReferenceItems.ARROW, 40));
        assertTrue(inventory.getItems().isEmpty());

        final Item right = placed(inventory, ReferenceItems.SHORT_SWORD, 1, 3, 0);
        final Item left = placed(inventory, ReferenceItems.SHORT_SWORD, 1, 0, 0);
        assertTrue(inventory.take(ReferenceItems.SHORT_SWORD, 1));
        assertFalse(left.hasInventory());
        assertSame(inventory, right.getInventory());

        assertThrows(IllegalArgumentException.class, () -> inventory.take(ReferenceItems.SHORT_SWORD, 0));
        assertThrows(IllegalArgumentException.class, () -> inventory.take(ReferenceItems.SHORT_SWORD, -1));
        assertThrows(IllegalArgumentException.class, () -> inventory.take(null, 1));
        assertEquals(1, inventory.count(ReferenceItems.SHORT_SWORD));
    }

    /**
     * The queries allocate nothing in steady state: a placement asked (in a pocket content too), the item at a cell,
     * the counts, walking the items and reading their attributes (REQ-INV-010, ADR-0170 decision 14).
     */
    @Test
    void testNoAllocation()
    {
        final Inventory inventory = backpack();
        addReference(inventory);
        assertEquals(0, inventory.add(new Item(ReferenceItems.ARROW, 99)));
        final Inventory belt = new Inventory(4, 2, definition -> POTION.equals(definition.getCategory()));
        final Item held = new Item(ReferenceItems.SHORT_SWORD);
        final Item potion = new Item(ReferenceItems.HEALTH_POTION, 3);
        final Item placed = inventory.getItemAt(0, 0);
        final Item pouch = new Item(ReferenceItems.BELT_POUCH);
        final Inventory pocket = pouch.getContent();
        final int[] result = new int[1];

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            int sum = 0;
            for (int i = 0; i < 1000; i++)
            {
                final int column = i % ReferenceItems.COLUMNS;
                final int row = i % ReferenceItems.ROWS;
                sum += inventory.canPlace(held, column, row) ? 1 : 0;
                sum += inventory.canPlace(placed, column, row) ? 1 : 0;
                sum += belt.canPlace(potion, column % 4, row % 2) ? 1 : 0;
                sum += belt.canPlace(held, 0, 0) ? 1 : 0;
                sum += pocket.canPlace(potion, column % 4, row % 2) ? 1 : 0;
                sum += pocket.canPlace(pouch, 0, 0) ? 1 : 0;
                sum += inventory.getItemAt(column, row) == null ? 0 : 1;
                sum += inventory.count(ReferenceItems.ARROW) + inventory.count(ReferenceItems.ROUND_SHIELD);
                final List<Item> items = inventory.getItems();
                for (int j = 0; j < items.size(); j++)
                {
                    sum += items.get(j).getCount();
                }
                sum += (int) placed.getNumber(ReferenceItems.LEVEL);
            }
            result[0] = sum;
        }, 1L);

        assertEquals(0L, allocated, () -> "Allocated bytes: " + allocated);
        assertTrue(result[0] > 0);
    }
}
