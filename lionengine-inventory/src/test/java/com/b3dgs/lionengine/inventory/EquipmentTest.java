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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.AllocationMeasure;

/**
 * Tests of {@link Equipment} and its {@link EquipmentListener}s: the slots, the accepted and refused categories, the
 * replaced item returned, an item already placed refused, the unequip, each refusal, the order of the listener calls,
 * the registration and the changes during a dispatch, and no allocation by the queries (REQ-INV-007, REQ-INV-008,
 * ADR-0170 decisions 11 and 12, ADR-0176).
 */
final class EquipmentTest
{
    /** Slot and category {@code weapon}. */
    private static final String WEAPON = "weapon";
    /** Slot and category {@code shield}. */
    private static final String SHIELD = "shield";
    /** Slot and category {@code armor}. */
    private static final String ARMOR = "armor";
    /** A slot no equipment declares. */
    private static final String UNKNOWN = "head";
    /** Message of the listener that fails. */
    private static final String FAILED = "failed";

    /**
     * Creates the reference equipment: the slots {@code weapon}, {@code shield} and {@code armor}, each accepting the
     * category of its name.
     *
     * @return The equipment.
     */
    private static Equipment reference()
    {
        final Equipment equipment = new Equipment();
        equipment.addSlot(WEAPON, List.of(WEAPON));
        equipment.addSlot(SHIELD, List.of(SHIELD));
        equipment.addSlot(ARMOR, List.of(ARMOR));
        return equipment;
    }

    /**
     * Creates the test.
     */
    EquipmentTest()
    {
        super();
    }

    /**
     * The slots keep their declaration order and their accepted categories, copied; a new equipment has none, and a
     * new slot is empty.
     */
    @Test
    void testSlots()
    {
        final Equipment equipment = new Equipment();
        assertTrue(equipment.getSlots().isEmpty());
        final List<String> categories = new ArrayList<>(List.of("weapon", "shield"));

        equipment.addSlot("left", categories);
        equipment.addSlot("right", List.of());
        categories.clear();

        assertEquals(List.of("left", "right"), equipment.getSlots());
        assertEquals(List.of(WEAPON, SHIELD), equipment.getAccepts("left"));
        assertEquals(List.of(), equipment.getAccepts("right"));
        assertNull(equipment.getItem("left"));
        final List<String> slots = equipment.getSlots();
        final List<String> accepts = equipment.getAccepts("left");
        assertThrows(UnsupportedOperationException.class, () -> slots.add(UNKNOWN));
        assertThrows(UnsupportedOperationException.class, accepts::clear);
    }

    /**
     * A slot with an empty, null or duplicate name, a null list or a null or empty category is refused, and nothing is
     * declared.
     */
    @Test
    void testSlotRefusals()
    {
        final Equipment equipment = reference();
        final List<String> weapons = List.of(WEAPON);
        final List<String> nullCategory = new ArrayList<>();
        nullCategory.add(null);
        final List<String> emptyCategory = List.of("");

        assertThrows(IllegalArgumentException.class, () -> equipment.addSlot(null, weapons));
        assertThrows(IllegalArgumentException.class, () -> equipment.addSlot("", weapons));
        assertThrows(IllegalArgumentException.class, () -> equipment.addSlot(WEAPON, weapons));
        assertThrows(IllegalArgumentException.class, () -> equipment.addSlot(UNKNOWN, null));
        assertThrows(IllegalArgumentException.class, () -> equipment.addSlot(UNKNOWN, nullCategory));
        assertThrows(IllegalArgumentException.class, () -> equipment.addSlot(UNKNOWN, emptyCategory));

        assertEquals(List.of(WEAPON, SHIELD, ARMOR), equipment.getSlots());
    }

    /**
     * Every call naming a slot refuses a null or undeclared slot, and every call taking an item refuses a null item.
     */
    @Test
    void testUnknownSlot()
    {
        final Equipment equipment = reference();
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);

        assertThrows(IllegalArgumentException.class, () -> equipment.getAccepts(UNKNOWN));
        assertThrows(IllegalArgumentException.class, () -> equipment.getItem(UNKNOWN));
        assertThrows(IllegalArgumentException.class, () -> equipment.getItem(null));
        assertThrows(IllegalArgumentException.class, () -> equipment.canEquip(UNKNOWN, sword));
        assertThrows(IllegalArgumentException.class, () -> equipment.equip(UNKNOWN, sword));
        assertThrows(IllegalArgumentException.class, () -> equipment.unequip(UNKNOWN));
        assertThrows(IllegalArgumentException.class, () -> equipment.canEquip(WEAPON, null));
        assertThrows(IllegalArgumentException.class, () -> equipment.equip(WEAPON, null));

        assertTrue(sword.isNowhere());
    }

    /**
     * A slot accepts an item of a category it lists, whatever its size; the item is in the slot afterwards.
     */
    @Test
    void testEquipAccepted()
    {
        final Equipment equipment = reference();
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        final Item armor = new Item(ReferenceItems.LEATHER_ARMOR);

        assertTrue(equipment.canEquip(WEAPON, sword));
        assertNull(equipment.equip(WEAPON, sword));
        assertNull(equipment.equip(ARMOR, armor));

        assertSame(sword, equipment.getItem(WEAPON));
        assertSame(armor, equipment.getItem(ARMOR));
        assertNull(equipment.getItem(SHIELD));
        assertTrue(sword.hasEquipment());
        assertSame(equipment, sword.getEquipment());
        assertEquals(WEAPON, sword.getSlot());
        assertFalse(sword.hasInventory());
        assertFalse(sword.isNowhere());
    }

    /**
     * A slot refuses an item of a category it does not list, and a slot accepting an empty list refuses everything:
     * the item given is returned and nothing changes.
     */
    @Test
    void testEquipRefusedCategory()
    {
        final Equipment equipment = reference();
        equipment.addSlot("closed", List.of());
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        final Item potion = new Item(ReferenceItems.HEALTH_POTION, 3);

        assertFalse(equipment.canEquip(SHIELD, sword));
        assertSame(sword, equipment.equip(SHIELD, sword));
        assertSame(potion, equipment.equip(WEAPON, potion));
        assertFalse(equipment.canEquip("closed", sword));
        assertSame(sword, equipment.equip("closed", sword));

        assertNull(equipment.getItem(SHIELD));
        assertNull(equipment.getItem("closed"));
        assertTrue(sword.isNowhere());
        assertNull(sword.getSlot());
    }

    /**
     * Equipping an occupied slot returns the item it held, which is nowhere afterwards; a stack keeps its count.
     */
    @Test
    void testReplacedReturned()
    {
        final Equipment equipment = new Equipment();
        equipment.addSlot("quiver", List.of("ammunition"));
        final Item first = new Item(ReferenceItems.ARROW, 40);
        final Item second = new Item(ReferenceItems.ARROW, 99);
        assertNull(equipment.equip("quiver", first));

        assertSame(first, equipment.equip("quiver", second));

        assertSame(second, equipment.getItem("quiver"));
        assertTrue(first.isNowhere());
        assertFalse(first.hasEquipment());
        assertNull(first.getEquipment());
        assertEquals(40, first.getCount());
        assertEquals(99, second.getCount());
    }

    /**
     * An item in an inventory, in another slot, in the same slot or spent is refused by a slot; an item in a slot is
     * refused by an inventory as an item of another inventory is.
     */
    @Test
    void testAlreadyPlacedRefused()
    {
        final Equipment equipment = reference();
        final Equipment other = reference();
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        assertTrue(backpack.place(sword, 0, 0));
        final Item shield = new Item(ReferenceItems.ROUND_SHIELD);
        assertNull(equipment.equip(SHIELD, shield));

        assertFalse(equipment.canEquip(WEAPON, sword));
        assertSame(sword, equipment.equip(WEAPON, sword));
        assertSame(shield, other.equip(SHIELD, shield));
        assertSame(shield, equipment.equip(SHIELD, shield));
        assertFalse(backpack.canPlace(shield, 2, 0));
        assertFalse(backpack.place(shield, 2, 0));
        assertEquals(1, backpack.add(shield));

        assertSame(backpack, sword.getInventory());
        assertNull(equipment.getItem(WEAPON));
        assertSame(equipment, shield.getEquipment());
        assertSame(shield, equipment.getItem(SHIELD));
        assertNull(other.getItem(SHIELD));
        assertEquals(1, backpack.getItems().size());
    }

    /**
     * A spent stack is refused by a slot; a stack in a slot is refused as the source of a merge.
     */
    @Test
    void testStackRefusals()
    {
        final Equipment equipment = new Equipment();
        equipment.addSlot("quiver", List.of("ammunition"));
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        final Item stack = new Item(ReferenceItems.ARROW, 50);
        assertTrue(backpack.place(stack, 0, 0));
        final Item spent = new Item(ReferenceItems.ARROW, 10);
        assertEquals(0, backpack.add(spent));
        final Item quiver = new Item(ReferenceItems.ARROW, 30);
        assertNull(equipment.equip("quiver", quiver));

        assertFalse(equipment.canEquip("quiver", spent));
        assertSame(spent, equipment.equip("quiver", spent));
        assertThrows(IllegalArgumentException.class, () -> backpack.merge(quiver, stack));

        assertEquals(60, stack.getCount());
        assertEquals(30, quiver.getCount());
    }

    /**
     * Unequipping returns the item, nowhere afterwards, which an inventory then takes; an empty slot returns
     * {@code null}.
     */
    @Test
    void testUnequip()
    {
        final Equipment equipment = reference();
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        assertNull(equipment.equip(WEAPON, sword));

        assertSame(sword, equipment.unequip(WEAPON));
        assertNull(equipment.unequip(WEAPON));

        assertNull(equipment.getItem(WEAPON));
        assertTrue(sword.isNowhere());
        assertNull(sword.getSlot());
        final Inventory backpack = new Inventory(ReferenceItems.COLUMNS, ReferenceItems.ROWS);
        assertEquals(0, backpack.add(sword));
        assertSame(backpack, sword.getInventory());
    }

    /**
     * A replacement reports the replaced item removed, then the new one added, in one dispatch; an unequip reports
     * the item removed; listeners are called in registration order; a refusal and an empty unequip report nothing.
     */
    @Test
    void testListenerOrder()
    {
        final Equipment equipment = reference();
        final List<String> events = new ArrayList<>();
        equipment.addListener(new Recorder("first ", events));
        equipment.addListener(new Recorder("second ", events));
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        final Item other = new Item(ReferenceItems.SHORT_SWORD);

        assertNull(equipment.equip(WEAPON, sword));
        assertSame(sword, equipment.equip(WEAPON, other));
        assertSame(sword, equipment.equip(SHIELD, sword));
        assertNull(equipment.unequip(SHIELD));
        assertSame(other, equipment.unequip(WEAPON));

        assertEquals(List.of("first added W weapon",
                             "second added W weapon",
                             "first removed W weapon",
                             "second removed W weapon",
                             "first added W weapon",
                             "second added W weapon",
                             "first removed W weapon",
                             "second removed W weapon"),
                     events);
    }

    /**
     * The replaced item read in a listener is already nowhere, and the equipment already holds the new item.
     */
    @Test
    void testStateDuringDispatch()
    {
        final Equipment equipment = reference();
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        final Item other = new Item(ReferenceItems.SHORT_SWORD);
        assertNull(equipment.equip(WEAPON, sword));
        final List<String> events = new ArrayList<>();
        equipment.addListener(new EquipmentListener()
        {
            @Override
            public void onItemRemoved(Equipment source, String slot, Item item)
            {
                events.add("removed " + item.isNowhere() + " " + (source.getItem(slot) == other));
            }
        });

        assertSame(sword, equipment.equip(WEAPON, other));

        assertEquals(List.of("removed true true"), events);
    }

    /**
     * A listener added during a dispatch is first called at the next one; a listener removed during a dispatch still
     * receives the rest of it, and nothing after.
     */
    @Test
    void testRegistrationDuringDispatch()
    {
        final Equipment equipment = reference();
        assertNull(equipment.equip(WEAPON, new Item(ReferenceItems.SHORT_SWORD)));
        final List<String> events = new ArrayList<>();
        final Recorder late = new Recorder("late ", events);
        final Recorder leaving = new Recorder("leaving ", events);
        final Recorder first = new Recorder("first ", events)
        {
            @Override
            public void onItemRemoved(Equipment source, String slot, Item item)
            {
                super.onItemRemoved(source, slot, item);
                source.addListener(late);
                source.removeListener(leaving);
            }
        };
        equipment.addListener(first);
        equipment.addListener(leaving);

        assertTrue(equipment.equip(WEAPON, new Item(ReferenceItems.SHORT_SWORD)).isNowhere());
        assertNull(equipment.equip(SHIELD, new Item(ReferenceItems.ROUND_SHIELD)));

        assertEquals(List.of("first removed W weapon",
                             "leaving removed W weapon",
                             "first added W weapon",
                             "leaving added W weapon",
                             "first added S shield",
                             "late added S shield"),
                     events);
    }

    /**
     * A change made by a listener is applied at once and reported after the current dispatch reached every listener.
     */
    @Test
    void testChangeDuringDispatch()
    {
        final Equipment equipment = reference();
        final Item shield = new Item(ReferenceItems.ROUND_SHIELD);
        final List<String> events = new ArrayList<>();
        final Recorder equipper = new Recorder("first ", events)
        {
            @Override
            public void onItemAdded(Equipment source, String slot, Item item)
            {
                super.onItemAdded(source, slot, item);
                if (WEAPON.equals(slot))
                {
                    assertNull(source.equip(SHIELD, shield));
                    assertSame(shield, source.getItem(SHIELD));
                }
            }
        };
        equipment.addListener(equipper);
        equipment.addListener(new Recorder("second ", events));

        assertNull(equipment.equip(WEAPON, new Item(ReferenceItems.SHORT_SWORD)));

        assertEquals(List.of("first added W weapon",
                             "second added W weapon",
                             "first added S shield",
                             "second added S shield"),
                     events);
    }

    /**
     * An exception of a listener propagates out of the change call; the change stays applied, the rest of the events
     * is dropped, and the next call reports again.
     */
    @Test
    void testListenerFailure()
    {
        final Equipment equipment = reference();
        final Recorder recorder = new Recorder("", new ArrayList<>());
        final boolean[] fail =
        {
            true
        };
        equipment.addListener(new EquipmentListener()
        {
            @Override
            public void onItemAdded(Equipment source, String slot, Item item)
            {
                if (fail[0])
                {
                    throw new IllegalStateException(FAILED);
                }
            }
        });
        equipment.addListener(recorder);
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);

        assertThrows(IllegalStateException.class, () -> equipment.equip(WEAPON, sword));

        assertSame(sword, equipment.getItem(WEAPON));
        assertEquals(List.of(), recorder.events);
        fail[0] = false;
        assertSame(sword, equipment.unequip(WEAPON));
        assertEquals(List.of("removed W weapon"), recorder.events);
    }

    /**
     * A listener that overrides nothing receives every event and does nothing.
     */
    @Test
    void testDefaultMethods()
    {
        final Equipment equipment = reference();
        equipment.addListener(new EquipmentListener()
        {
            // Every method by default
        });
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);

        assertNull(equipment.equip(WEAPON, sword));
        assertSame(sword, equipment.equip(WEAPON, new Item(ReferenceItems.SHORT_SWORD)));
        assertTrue(equipment.unequip(WEAPON).isNowhere());

        assertNull(equipment.getItem(WEAPON));
    }

    /**
     * A null listener, a listener added twice and a listener that is not registered are refused.
     */
    @Test
    void testListenerRefusals()
    {
        final Equipment equipment = reference();
        final Recorder recorder = new Recorder("", new ArrayList<>());
        final Recorder other = new Recorder("", new ArrayList<>());
        equipment.addListener(recorder);

        assertThrows(IllegalArgumentException.class, () -> equipment.addListener(null));
        assertThrows(IllegalArgumentException.class, () -> equipment.addListener(recorder));
        assertThrows(IllegalArgumentException.class, () -> equipment.removeListener(other));
        assertThrows(IllegalArgumentException.class, () -> equipment.removeListener(null));

        equipment.addListener(other);
        equipment.removeListener(recorder);
        assertNull(equipment.equip(WEAPON, new Item(ReferenceItems.SHORT_SWORD)));
        assertEquals(List.of(), recorder.events);
        assertEquals(List.of("added W weapon"), other.events);
        equipment.removeListener(other);
        assertTrue(equipment.unequip(WEAPON).isNowhere());
        assertEquals(List.of("added W weapon"), other.events);
    }

    /**
     * The queries allocate nothing in steady state, and neither does reporting a change with a listener registered
     * (ADR-0170 decision 14, ADR-0018).
     */
    @Test
    void testNoAllocation()
    {
        final Equipment equipment = reference();
        final Item sword = new Item(ReferenceItems.SHORT_SWORD);
        final Item shield = new Item(ReferenceItems.ROUND_SHIELD);
        final Item armor = new Item(ReferenceItems.LEATHER_ARMOR);
        assertNull(equipment.equip(ARMOR, armor));
        final int[] calls = new int[1];
        equipment.addListener(new EquipmentListener()
        {
            @Override
            public void onItemAdded(Equipment source, String slot, Item item)
            {
                calls[0]++;
            }
        });

        final long allocated = AllocationMeasure.steadyState(() ->
        {
            for (int i = 0; i < 1000; i++)
            {
                calls[0] += equipment.canEquip(WEAPON, sword) ? 1 : 0;
                calls[0] += equipment.canEquip(SHIELD, sword) ? 1 : 0;
                calls[0] += equipment.canEquip(WEAPON, armor) ? 1 : 0;
                calls[0] += equipment.getItem(ARMOR) == armor ? 1 : 0;
                final List<String> slots = equipment.getSlots();
                for (int j = 0; j < slots.size(); j++)
                {
                    calls[0] += slots.get(j).length();
                }
                equipment.equip(WEAPON, sword);
                equipment.equip(SHIELD, shield);
                equipment.unequip(WEAPON);
                equipment.unequip(SHIELD);
            }
        }, 1L);

        assertEquals(0L, allocated, () -> "Allocated bytes: " + allocated);
        assertTrue(calls[0] > 0);
        assertTrue(sword.isNowhere());
    }

    /**
     * Records the events it receives, one text per event.
     */
    private static class Recorder implements EquipmentListener
    {
        /** Prefix of each text. */
        private final String prefix;
        /** Texts of the events. */
        final List<String> events;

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

        @Override
        public void onItemAdded(Equipment equipment, String slot, Item item)
        {
            events.add(prefix + "added " + ReferenceItems.letter(item.getDefinition()) + " " + slot);
        }

        @Override
        public void onItemRemoved(Equipment equipment, String slot, Item item)
        {
            events.add(prefix + "removed " + ReferenceItems.letter(item.getDefinition()) + " " + slot);
        }
    }
}
