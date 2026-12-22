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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Named slots holding one item each, whatever its size in cells (REQ-INV-008, ADR-0170 decision 11, ADR-0176).
 *
 * <p>
 * The game declares the slots with {@link #addSlot(String, List)}, each with the categories it accepts: an empty list
 * accepts none. {@link #equip(String, Item)} puts an item that is nowhere (in no inventory and no slot) in a slot whose
 * categories hold its category, and returns what the caller holds afterwards: the item it replaced ({@code null} when
 * the slot was empty), or the item given when it refuses and changes nothing. {@link #unequip(String)} takes the item
 * of a slot out, and {@link #getItem(String)} reads it. An item in a slot is in no inventory: an inventory refuses it
 * as it refuses an item of another inventory. A container item keeps its content in a slot.
 * </p>
 *
 * <p>
 * {@link EquipmentListener}s added with {@link #addListener(EquipmentListener)} are told of every item put in or taken
 * out of a slot, synchronously, once the change call is complete. A {@code null} argument or a slot name the
 * equipment does not declare is an {@link IllegalArgumentException}, and nothing is changed.
 * </p>
 *
 * <p>
 * Its items are saved with an {@link InventoryWriter} and restored with an {@link InventoryReader} (ADR-0477).
 * </p>
 *
 * <p>
 * Plain data owned by the game, used on one thread at a time (the runtime thread in a game). The queries
 * ({@link #canEquip(String, Item)}, {@link #getItem(String)}, walking {@link #getSlots()}) allocate nothing.
 * </p>
 *
 * @since 11.0.0
 */
public final class Equipment
{
    /**
     * Checks that an item is given.
     *
     * @param item The item.
     * @throws IllegalArgumentException If the item is {@code null}.
     */
    private static void checkItem(Item item)
    {
        if (item == null)
        {
            throw new IllegalArgumentException("Item must not be null");
        }
    }

    /** Names of the slots, in declaration order. */
    private final List<String> names = new ArrayList<>();
    /** Unmodifiable view of the names. */
    private final List<String> slots = Collections.unmodifiableList(names);
    /** Categories each slot accepts, in the order of the names. */
    private final List<List<String>> accepts = new ArrayList<>();
    /** Item of each slot, {@code null} if empty, in the order of the names. */
    private final List<Item> items = new ArrayList<>();
    /** Listeners and the events of the current change call. */
    private final EquipmentEvents events = new EquipmentEvents();

    /**
     * Creates an equipment without slots.
     */
    public Equipment()
    {
        super();
    }

    /**
     * Declares a slot, empty, after the slots declared before it.
     *
     * @param slot The name of the slot, unique in this equipment (never {@code null}, not empty).
     * @param categories The categories the slot accepts (never {@code null}, no element {@code null} or empty); an
     *            empty list accepts none. The list is copied.
     * @throws IllegalArgumentException If the name is not valid or already declared, or the list or one of its
     *             categories is not valid; nothing is changed.
     */
    public void addSlot(String slot, List<String> categories)
    {
        ItemDefinition.checkText(slot, "Slot name");
        if (names.indexOf(slot) >= 0)
        {
            throw new IllegalArgumentException("Slot already declared: " + slot);
        }
        if (categories == null)
        {
            throw new IllegalArgumentException("Categories of slot " + slot + " must not be null");
        }
        final int count = categories.size();
        for (int i = 0; i < count; i++)
        {
            ItemDefinition.checkText(categories.get(i), "Category of slot " + slot);
        }
        accepts.add(List.copyOf(categories));
        items.add(null);
        names.add(slot);
    }

    /**
     * Returns the names of the slots.
     *
     * @return A live unmodifiable view of the names, in declaration order (never {@code null}). Walk it with an index
     *         to allocate nothing.
     */
    public List<String> getSlots()
    {
        return slots;
    }

    /**
     * Returns the categories a slot accepts.
     *
     * @param slot The name of a declared slot.
     * @return The categories, in the order given, unmodifiable (never {@code null}); empty if the slot accepts none.
     * @throws IllegalArgumentException If the slot is {@code null} or not declared.
     */
    public List<String> getAccepts(String slot)
    {
        return accepts.get(indexOf(slot));
    }

    /**
     * Returns the item of a slot. Allocates nothing.
     *
     * @param slot The name of a declared slot.
     * @return The item, {@code null} if the slot is empty.
     * @throws IllegalArgumentException If the slot is {@code null} or not declared.
     */
    public Item getItem(String slot)
    {
        return items.get(indexOf(slot));
    }

    /**
     * Tells whether an item could be equipped in a slot, without changing anything: the answer of
     * {@link #equip(String, Item)}. Allocates nothing.
     *
     * @param slot The name of a declared slot.
     * @param item The item (never {@code null}).
     * @return {@code true} if the item is nowhere (in no inventory and no slot, this one included), not spent, and the
     *         slot accepts its category.
     * @throws IllegalArgumentException If the slot is {@code null} or not declared, or the item is {@code null}.
     */
    public boolean canEquip(String slot, Item item)
    {
        return isEquippable(indexOf(slot), item);
    }

    /**
     * Equips an item that is nowhere in a slot, taking out the item the slot held.
     *
     * @param slot The name of a declared slot.
     * @param item The item (never {@code null}).
     * @return What the caller holds afterwards: the item the slot held, now nowhere, or {@code null} if the slot was
     *         empty; the item given if it is refused (an item in an inventory or a slot, this one included, a spent
     *         item, a category the slot does not accept) and nothing changed.
     * @throws IllegalArgumentException If the slot is {@code null} or not declared, or the item is {@code null}.
     */
    public Item equip(String slot, Item item)
    {
        final int index = indexOf(slot);
        final Item held;
        if (isEquippable(index, item))
        {
            held = items.get(index);
            if (held != null)
            {
                held.setSlot(null, null);
                events.removed(index, held);
            }
            items.set(index, item);
            item.setSlot(this, names.get(index));
            events.added(index, item);
            events.flush(this);
        }
        else
        {
            held = item;
        }
        return held;
    }

    /**
     * Takes the item of a slot out: it is nowhere afterwards.
     *
     * @param slot The name of a declared slot.
     * @return The item taken out, {@code null} if the slot was empty (nothing is reported then).
     * @throws IllegalArgumentException If the slot is {@code null} or not declared.
     */
    public Item unequip(String slot)
    {
        final int index = indexOf(slot);
        final Item item = items.get(index);
        if (item != null)
        {
            items.set(index, null);
            item.setSlot(null, null);
            events.removed(index, item);
            events.flush(this);
        }
        return item;
    }

    /**
     * Registers a listener, called after the listeners registered before it (ADR-0155: several observers, a game and
     * an interface, may listen to one equipment).
     *
     * <p>
     * Allowed at any time, also from a listener during a dispatch: it then receives the events from the next one.
     * </p>
     *
     * @param listener The listener, not registered in this equipment yet.
     * @throws IllegalArgumentException If the listener is {@code null} or already registered in this equipment.
     */
    public void addListener(EquipmentListener listener)
    {
        events.addListener(listener);
    }

    /**
     * Unregisters a listener.
     *
     * <p>
     * Allowed at any time, also from a listener during a dispatch: it then receives the rest of the current one, and
     * no event after it.
     * </p>
     *
     * @param listener A listener registered in this equipment.
     * @throws IllegalArgumentException If the listener is not registered in this equipment, {@code null} included.
     */
    public void removeListener(EquipmentListener listener)
    {
        events.removeListener(listener);
    }

    /**
     * Creates an equipment with the slots of this one, empty and without listener (ADR-0477).
     *
     * @return The equipment.
     * @throws IllegalArgumentException If a slot of this equipment is not empty.
     */
    Equipment createEmpty()
    {
        final Equipment empty = new Equipment();
        final int count = names.size();
        for (int i = 0; i < count; i++)
        {
            if (items.get(i) != null)
            {
                throw new IllegalArgumentException("Slot is not empty: " + names.get(i));
            }
            empty.addSlot(names.get(i), accepts.get(i));
        }
        return empty;
    }

    /**
     * Takes every item of an equipment made by {@link #createEmpty()}, each in its slot, as one change told to the
     * listeners once it is complete (ADR-0477).
     *
     * @param source The other equipment; this one is empty.
     */
    void adopt(Equipment source)
    {
        final int count = names.size();
        for (int i = 0; i < count; i++)
        {
            final Item item = source.items.get(i);
            if (item != null)
            {
                items.set(i, item);
                item.setSlot(this, names.get(i));
                events.added(i, item);
            }
        }
        events.flush(this);
    }

    /**
     * Returns the index of a declared slot.
     *
     * @param slot The name of the slot.
     * @return The index of the slot.
     * @throws IllegalArgumentException If the slot is {@code null} or not declared.
     */
    private int indexOf(String slot)
    {
        if (slot == null)
        {
            throw new IllegalArgumentException("Slot must not be null");
        }
        final int index = names.indexOf(slot);
        if (index < 0)
        {
            throw new IllegalArgumentException("Slot not declared: " + slot);
        }
        return index;
    }

    /**
     * Tells whether an item may be equipped in a slot.
     *
     * @param index The index of the slot.
     * @param item The item.
     * @return {@code true} if the item is nowhere, not spent, and the slot accepts its category.
     * @throws IllegalArgumentException If the item is {@code null}.
     */
    private boolean isEquippable(int index, Item item)
    {
        checkItem(item);
        return item.isNowhere()
               && item.getCount() > 0
               && accepts.get(index).contains(item.getDefinition().getCategory());
    }
}
