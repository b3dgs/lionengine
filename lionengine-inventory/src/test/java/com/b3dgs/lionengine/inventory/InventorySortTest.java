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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests the sort of {@link Inventory} and its {@link InventoryListener}s: the layout of the reference backpack after a
 * sort, the room a sort frees, a failed sort, a second sort, the game's order, the order of the listener calls and the
 * registration during a dispatch (REQ-INV-005, REQ-INV-007, ADR-0170 decisions 10 and 12, ADR-0175).
 */
final class InventorySortTest
{
    /** The reference backpack filled as {@code InventoryExample} fills it, before the sort. */
    private static final String[] FILLED =
    {
        ".AASSPRRLP", "WAASSL..L.", "WAA..L..SS", "W.......SS"
    };
    /** The reference backpack after the default sort. */
    private static final String[] SORTED =
    {
        "AAWSSSSLRP", "AAWSSSSLP.", "AAW.......", ".........."
    };
    /** Message of the comparator that fails. */
    private static final String FAILED = "failed";

    /**
     * Fills the reference backpack as {@code InventoryExample} does: the loot added, a second shield placed in the
     * bottom-right corner, 60 arrows shot, two scrolls split off and placed apart, the sword moved one row down.
     *
     * @return The backpack.
     */
    private static Inventory fill()
    {
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        assertEquals(0, backpack.add(sword));
        assertEquals(0, backpack.add(new Item(ReferenceItems.LEATHER_ARMOR)));
        assertEquals(0, backpack.add(new Item(ReferenceItems.ROUND_SHIELD)));
        assertEquals(0, backpack.add(new Item(ReferenceItems.HEALTH_POTION, 15)));
        assertEquals(0, backpack.add(new Item(ReferenceItems.ARROW, 80)));
        assertEquals(0, backpack.add(new Item(ReferenceItems.ARROW, 70)));
        final Item scrolls = new Item(ReferenceItems.SCROLL, 4);
        assertEquals(0, backpack.add(scrolls));
        assertTrue(backpack.place(new Item(ReferenceItems.ROUND_SHIELD), 8, 2));
        assertEquals(0, backpack.add(new Item(ReferenceItems.HEALTH_POTION, 8)));
        assertTrue(backpack.take(ReferenceItems.ARROW, 60));
        assertTrue(backpack.place(backpack.split(scrolls, 2), 5, 1));
        assertTrue(backpack.move(sword, 0, 1));
        return backpack;
    }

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
     * Fills a grid of 4 by 5 cells that the default sort cannot repack: the sword, three shields and three potions of
     * 1 apart.
     *
     * @return The inventory.
     */
    private static Inventory unsortable()
    {
        final Inventory inventory = new Inventory(4, 5);
        placed(inventory, ReferenceItems.SHORT_SWORD, 1, 0, 0);
        placed(inventory, ReferenceItems.ROUND_SHIELD, 1, 1, 0);
        placed(inventory, ReferenceItems.ROUND_SHIELD, 1, 2, 2);
        placed(inventory, ReferenceItems.ROUND_SHIELD, 1, 0, 3);
        placed(inventory, ReferenceItems.HEALTH_POTION, 1, 3, 0);
        placed(inventory, ReferenceItems.HEALTH_POTION, 1, 1, 2);
        placed(inventory, ReferenceItems.HEALTH_POTION, 1, 3, 4);
        return inventory;
    }

    /**
     * Creates the test.
     */
    InventorySortTest()
    {
        super();
    }

    /**
     * The default sort of the reference backpack merges the arrows and the scrolls, then places the tallest first,
     * the wider first among equal heights, the arrows before the potions (category {@code ammunition} before
     * {@code potion}) and the fuller potion stack first.
     */
    @Test
    void testReferenceLayout()
    {
        final Inventory backpack = fill();
        assertArrayEquals(FILLED, ReferenceItems.cells(backpack));

        assertTrue(backpack.sort());

        assertArrayEquals(SORTED, ReferenceItems.cells(backpack));
        assertEquals(8, backpack.getItems().size());
        assertEquals(90, backpack.getItemAt(8, 0).getCount());
        assertEquals(20, backpack.getItemAt(9, 0).getCount());
        assertEquals(3, backpack.getItemAt(8, 1).getCount());
        assertEquals(4, backpack.getItemAt(7, 0).getCount());
        assertEquals(90, backpack.count(ReferenceItems.ARROW));
        assertEquals(23, backpack.count(ReferenceItems.HEALTH_POTION));
        assertEquals(4, backpack.count(ReferenceItems.SCROLL));
        assertEquals(2, backpack.count(ReferenceItems.ROUND_SHIELD));
    }

    /**
     * A backpack fragmented by five single potions refuses the leather armor; the sort merges the potions into one
     * stack in the top-left cell, and the armor then finds room.
     */
    @Test
    void testSortFreesRoom()
    {
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        for (int column = 1; column < ReferenceItems.COLUMNS; column += 2)
        {
            placed(backpack, ReferenceItems.HEALTH_POTION, 1, column, 1);
        }
        final Item armor = new Item(ReferenceItems.LEATHER_ARMOR);
        assertEquals(1, backpack.add(armor));
        assertFalse(armor.hasInventory());

        assertTrue(backpack.sort());

        assertEquals(1, backpack.getItems().size());
        assertEquals(5, backpack.getItemAt(0, 0).getCount());
        assertEquals(0, backpack.add(armor));
        assertSame(backpack, armor.getInventory());
        assertEquals(1, armor.getColumn());
        assertEquals(0, armor.getRow());
        assertArrayEquals(new String[]
        {
            "PAA.......", ".AA.......", ".AA.......", ".........."
        }, ReferenceItems.cells(backpack));
    }

    /**
     * A sort whose order leaves an item without room returns {@code false}: the potions stay merged into the first
     * stack, and every item is back at its cell.
     */
    @Test
    void testFailedSort()
    {
        final Inventory inventory = unsortable();
        assertArrayEquals(new String[]
        {
            "WSSP", "WSS.", "WPSS", "SSSS", "SS.P"
        }, ReferenceItems.cells(inventory));
        final Item potion = inventory.getItemAt(1, 2);
        final List<Item> before = new ArrayList<>(inventory.getItems());

        assertFalse(inventory.sort());

        assertArrayEquals(new String[]
        {
            "WSSP", "WSS.", "W.SS", "SSSS", "SS.."
        }, ReferenceItems.cells(inventory));
        assertEquals(3, inventory.getItemAt(3, 0).getCount());
        assertEquals(0, potion.getCount());
        assertFalse(potion.hasInventory());
        before.remove(potion);
        before.remove(before.size() - 1);
        assertEquals(before, inventory.getItems());
        for (final Item item : before)
        {
            assertSame(inventory, item.getInventory());
            assertSame(item, inventory.getItemAt(item.getColumn(), item.getRow()));
        }
    }

    /**
     * A second sort gives the same layout with the same items at the same cells, and reports nothing.
     */
    @Test
    void testSortTwice()
    {
        final Inventory backpack = fill();
        assertTrue(backpack.sort());
        final List<Item> first = new ArrayList<>(backpack.getItems());
        final Recorder recorder = new Recorder("");
        backpack.addListener(recorder);

        assertTrue(backpack.sort());

        assertArrayEquals(SORTED, ReferenceItems.cells(backpack));
        assertEquals(first, backpack.getItems());
        assertEquals(List.of(), recorder.events);
    }

    /**
     * The game's comparator replaces the default order; a tie keeps the previous row-major order.
     */
    @Test
    void testComparator()
    {
        final Inventory backpack = fill();
        final Comparator<Item> byCategory = (a, b) -> a.getDefinition()
                                                       .getCategory()
                                                       .compareTo(b.getDefinition().getCategory());

        assertTrue(backpack.sort(byCategory));

        assertArrayEquals(new String[]
        {
            "RAALPPSSSS", "WAAL..SSSS", "WAA.......", "W........."
        }, ReferenceItems.cells(backpack));
        assertEquals(20, backpack.getItemAt(4, 0).getCount());
        assertEquals(3, backpack.getItemAt(5, 0).getCount());
        assertThrows(IllegalArgumentException.class, () -> backpack.sort(null));
    }

    /**
     * An exception of the comparator propagates once the merge is applied and reported; every item stays at its cell.
     */
    @Test
    void testComparatorFailure()
    {
        final Inventory inventory = unsortable();
        final Recorder recorder = new Recorder("");
        inventory.addListener(recorder);
        final Comparator<Item> failing = (a, b) ->
        {
            throw new IllegalStateException(FAILED);
        };

        final IllegalStateException error = assertThrows(IllegalStateException.class, () -> inventory.sort(failing));

        assertEquals(FAILED, error.getMessage());
        assertArrayEquals(new String[]
        {
            "WSSP", "WSS.", "W.SS", "SSSS", "SS.."
        }, ReferenceItems.cells(inventory));
        assertEquals(List.of("count P3 3,0 from 1", "removed P0 1,2", "removed P0 3,4"), recorder.events);
    }

    /**
     * A failed sort reports the merge only.
     */
    @Test
    void testFailedSortEvents()
    {
        final Inventory inventory = unsortable();
        final Recorder recorder = new Recorder("");
        inventory.addListener(recorder);

        assertFalse(inventory.sort());

        assertEquals(List.of("count P3 3,0 from 1", "removed P0 1,2", "removed P0 3,4"), recorder.events);
    }

    /**
     * A sort reports, once the layout is applied, the stacks its merge changed or emptied in the row-major order
     * before the sort, then the moves in the order of the placement; an item left at its cell is not reported.
     */
    @Test
    void testSortEvents()
    {
        final Inventory backpack = fill();
        final List<String> seen = new ArrayList<>();
        final Recorder recorder = new Recorder("")
        {
            @Override
            public void onItemMoved(Inventory inventory, Item item, int previousColumn, int previousRow)
            {
                super.onItemMoved(inventory, item, previousColumn, previousRow);
                seen.add(String.join("", ReferenceItems.cells(inventory)));
            }
        };
        backpack.addListener(recorder);

        assertTrue(backpack.sort());

        assertEquals(List.of("count R90 8,0 from 39",
                             "removed R0 7,0",
                             "count L4 7,0 from 2",
                             "removed L0 5,1",
                             "moved A1 0,0 from 1,0",
                             "moved W1 2,0 from 0,1",
                             "moved S1 5,0 from 8,2",
                             "moved L4 7,0 from 8,0",
                             "moved R90 8,0 from 6,0",
                             "moved P20 9,0 from 5,0",
                             "moved P3 8,1 from 9,0"),
                     recorder.events);
        final String layout = String.join("", SORTED);
        assertEquals(List.of(layout, layout, layout, layout, layout, layout, layout), seen);
    }

    /**
     * Each change call reports its events once complete, to the listeners in registration order: a placement, a move
     * (none to the same cell), a stack filled then the rest placed, a split, a merge from a held stack, a take across
     * two stacks, a removal, a merge emptying a stack of the inventory, and a sort.
     */
    @Test
    void testListenerOrder()
    {
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        final List<String> events = new ArrayList<>();
        final Recorder first = new Recorder("1 ", events);
        final Recorder second = new Recorder("2 ", events);
        backpack.addListener(first);
        backpack.addListener(second);

        final Item potions = placed(backpack, ReferenceItems.HEALTH_POTION, 10, 0, 0);
        assertTrue(backpack.move(potions, 2, 0));
        assertTrue(backpack.move(potions, 2, 0));
        assertEquals(0, backpack.add(new Item(ReferenceItems.HEALTH_POTION, 15)));
        final Item held = backpack.split(potions, 4);
        assertEquals(4, backpack.merge(held, backpack.getItemAt(0, 0)));
        final Item sword = placed(backpack, ReferenceItems.SHORT_SWORD, 1, 5, 0);
        assertTrue(backpack.take(ReferenceItems.HEALTH_POTION, 12));
        backpack.remove(sword);
        final Item rest = placed(backpack, ReferenceItems.HEALTH_POTION, 7, 9, 3);
        assertEquals(7, backpack.merge(rest, potions));
        assertTrue(backpack.sort());

        assertEquals(List.of("1 added P10 0,0",
                             "2 added P10 0,0",
                             "1 moved P10 2,0 from 0,0",
                             "2 moved P10 2,0 from 0,0",
                             "1 count P20 2,0 from 10",
                             "2 count P20 2,0 from 10",
                             "1 added P5 0,0",
                             "2 added P5 0,0",
                             "1 count P16 2,0 from 20",
                             "2 count P16 2,0 from 20",
                             "1 count P9 0,0 from 5",
                             "2 count P9 0,0 from 5",
                             "1 added W1 5,0",
                             "2 added W1 5,0",
                             "1 removed P0 0,0",
                             "2 removed P0 0,0",
                             "1 count P13 2,0 from 16",
                             "2 count P13 2,0 from 16",
                             "1 removed W1 5,0",
                             "2 removed W1 5,0",
                             "1 added P7 9,3",
                             "2 added P7 9,3",
                             "1 count P20 2,0 from 13",
                             "2 count P20 2,0 from 13",
                             "1 removed P0 9,3",
                             "2 removed P0 9,3",
                             "1 moved P20 0,0 from 2,0",
                             "2 moved P20 0,0 from 2,0"),
                     events);
    }

    /**
     * A call that changes nothing reports nothing: refused placements and moves, an add with no room, a merge of two
     * definitions, a take of more than the inventory holds, the sort of an empty inventory.
     */
    @Test
    void testNoChangeNoEvent()
    {
        final Inventory backpack = new Inventory(2, 2);
        final Item shield = placed(backpack, ReferenceItems.ROUND_SHIELD, 1, 0, 0);
        final Recorder recorder = new Recorder("");
        backpack.addListener(recorder);

        assertFalse(backpack.place(new Item(ReferenceItems.ARROW), 1, 1));
        assertFalse(backpack.move(shield, 1, 0));
        assertEquals(1, backpack.add(new Item(ReferenceItems.ARROW)));
        assertEquals(0, backpack.merge(new Item(ReferenceItems.ARROW), shield));
        assertFalse(backpack.take(ReferenceItems.ARROW, 1));
        assertTrue(backpack.sort());
        assertTrue(new Inventory(1, 1).sort());

        assertEquals(List.of(), recorder.events);
    }

    /**
     * A listener added during a dispatch is first called at the next one; a listener removed during a dispatch still
     * receives the rest of it, and nothing after.
     */
    @Test
    void testRegistrationDuringDispatch()
    {
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        placed(backpack, ReferenceItems.ARROW, 98, 0, 0);
        placed(backpack, ReferenceItems.ARROW, 98, 1, 0);
        final List<String> events = new ArrayList<>();
        final Recorder late = new Recorder("late ", events);
        final Recorder leaving = new Recorder("leaving ", events);
        final Recorder first = new Recorder("first ", events)
        {
            @Override
            public void onCountChanged(Inventory inventory, Item item, int previousCount)
            {
                super.onCountChanged(inventory, item, previousCount);
                if (item.getColumn() == 0)
                {
                    inventory.addListener(late);
                    inventory.removeListener(leaving);
                }
            }
        };
        backpack.addListener(first);
        backpack.addListener(leaving);

        assertEquals(0, backpack.add(new Item(ReferenceItems.ARROW, 5)));
        assertTrue(backpack.place(new Item(ReferenceItems.SCROLL), 9, 2));

        assertEquals(List.of("first count R99 0,0 from 98",
                             "leaving count R99 0,0 from 98",
                             "first count R99 1,0 from 98",
                             "leaving count R99 1,0 from 98",
                             "first added R3 2,0",
                             "leaving added R3 2,0",
                             "first added L1 9,2",
                             "late added L1 9,2"),
                     events);
    }

    /**
     * A change made by a listener is applied at once and reported after the current dispatch reached every listener.
     */
    @Test
    void testChangeDuringDispatch()
    {
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        final Item scroll = new Item(ReferenceItems.SCROLL);
        final List<String> events = new ArrayList<>();
        final Recorder mover = new Recorder("first ", events)
        {
            @Override
            public void onItemAdded(Inventory inventory, Item item)
            {
                super.onItemAdded(inventory, item);
                if (item.getDefinition() == ReferenceItems.SHORT_SWORD)
                {
                    assertTrue(inventory.place(scroll, 5, 0));
                    assertSame(inventory, scroll.getInventory());
                }
            }
        };
        backpack.addListener(mover);
        backpack.addListener(new Recorder("second ", events));

        assertTrue(backpack.place(new Item(ReferenceItems.SHORT_SWORD), 0, 0));

        assertEquals(List.of("first added W1 0,0", "second added W1 0,0", "first added L1 5,0", "second added L1 5,0"),
                     events);
    }

    /**
     * An exception of a listener propagates out of the change call; the change stays applied, the rest of the events
     * is dropped, and the next call reports again.
     */
    @Test
    void testListenerFailure()
    {
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        final Recorder recorder = new Recorder("");
        final boolean[] fail =
        {
            true
        };
        backpack.addListener(new InventoryListener()
        {
            @Override
            public void onItemAdded(Inventory inventory, Item item)
            {
                if (fail[0])
                {
                    throw new IllegalStateException(FAILED);
                }
            }
        });
        backpack.addListener(recorder);
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);

        assertThrows(IllegalStateException.class, () -> backpack.place(sword, 0, 0));

        assertSame(sword, backpack.getItemAt(0, 0));
        assertEquals(List.of(), recorder.events);
        fail[0] = false;
        assertTrue(backpack.move(sword, 1, 0));
        assertEquals(List.of("moved W1 1,0 from 0,0"), recorder.events);
    }

    /**
     * A listener that overrides nothing receives every event and does nothing.
     */
    @Test
    void testDefaultMethods()
    {
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        backpack.addListener(new InventoryListener()
        {
            // Every method by default
        });
        final Item arrows = placed(backpack, ReferenceItems.ARROW, 10, 0, 0);

        assertTrue(backpack.move(arrows, 1, 0));
        assertEquals(4, backpack.split(arrows, 4).getCount());
        backpack.remove(arrows);

        assertTrue(backpack.getItems().isEmpty());
        assertEquals(6, arrows.getCount());
    }

    /**
     * A null listener, a listener added twice and a listener that is not registered are refused.
     */
    @Test
    void testListenerRefusals()
    {
        final Inventory backpack = new Inventory(1, 1);
        final Recorder recorder = new Recorder("");
        final Recorder other = new Recorder("");
        backpack.addListener(recorder);

        assertThrows(IllegalArgumentException.class, () -> backpack.addListener(null));
        assertThrows(IllegalArgumentException.class, () -> backpack.addListener(recorder));
        assertThrows(IllegalArgumentException.class, () -> backpack.removeListener(other));
        assertThrows(IllegalArgumentException.class, () -> backpack.removeListener(null));

        backpack.addListener(other);
        backpack.removeListener(recorder);
        assertTrue(backpack.place(new Item(ReferenceItems.ARROW), 0, 0));
        assertEquals(List.of(), recorder.events);
        assertEquals(List.of("added R1 0,0"), other.events);
        backpack.removeListener(other);
        backpack.remove(backpack.getItemAt(0, 0));
        assertNull(backpack.getItemAt(0, 0));
        assertEquals(List.of("added R1 0,0"), other.events);
    }

    /**
     * Reporting a change allocates nothing in steady state: a stack moved back and forth, and two stacks merged into
     * each other, with a listener registered (ADR-0018).
     */
    @Test
    void testNoAllocationPerEvent()
    {
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        final Item first = placed(backpack, ReferenceItems.ARROW, 50, 0, 0);
        final Item second = placed(backpack, ReferenceItems.ARROW, 50, 2, 0);
        final int[] calls = new int[1];
        backpack.addListener(new InventoryListener()
        {
            @Override
            public void onItemMoved(Inventory inventory, Item item, int previousColumn, int previousRow)
            {
                calls[0]++;
            }

            @Override
            public void onCountChanged(Inventory inventory, Item item, int previousCount)
            {
                calls[0]++;
            }
        });

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                backpack.move(first, 1, 0);
                backpack.move(first, 0, 0);
                backpack.merge(second, first);
                backpack.merge(first, second);
            }
        }, 1L);

        assertEquals(0L, allocated, () -> "Allocated bytes: " + allocated);
        assertTrue(calls[0] > 0);
        assertEquals(100, backpack.count(ReferenceItems.ARROW));
    }

    /**
     * Records the events it receives, one text per event.
     */
    private static class Recorder implements InventoryListener
    {
        /** Prefix of each text. */
        private final String prefix;
        /** Texts of the events. */
        final List<String> events;

        /**
         * Creates a recorder with its own list.
         *
         * @param prefix The prefix of each text.
         */
        Recorder(String prefix)
        {
            this(prefix, new ArrayList<>());
        }

        /**
         * Creates a recorder writing to a list.
         *
         * @param prefix The prefix of each text.
         * @param events The list of the texts.
         */
        Recorder(String prefix, List<String> events)
        {
            super();

            this.prefix = prefix;
            this.events = events;
        }

        /**
         * Records a text.
         *
         * @param kind The kind of event.
         * @param item The item.
         * @param cell The cell.
         */
        private void write(String kind, Item item, String cell)
        {
            events.add(prefix + kind + " " + ReferenceItems.letter(item.getDefinition()) + item.getCount() + " " + cell);
        }

        @Override
        public void onItemAdded(Inventory inventory, Item item)
        {
            write("added", item, item.getColumn() + "," + item.getRow());
        }

        @Override
        public void onItemRemoved(Inventory inventory, Item item, int column, int row)
        {
            write("removed", item, column + "," + row);
        }

        @Override
        public void onItemMoved(Inventory inventory, Item item, int previousColumn, int previousRow)
        {
            write("moved", item, item.getColumn() + "," + item.getRow() + " from " + previousColumn + "," + previousRow);
        }

        @Override
        public void onCountChanged(Inventory inventory, Item item, int previousCount)
        {
            write("count", item, item.getColumn() + "," + item.getRow() + " from " + previousCount);
        }
    }
}
