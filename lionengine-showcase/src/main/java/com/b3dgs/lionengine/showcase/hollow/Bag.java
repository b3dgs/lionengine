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
package com.b3dgs.lionengine.showcase.hollow;

import java.util.List;

import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemCatalog;
import com.b3dgs.lionengine.inventory.ItemDefinition;

/**
 * What the soldier carries, with the inventory model of the engine (REQ-INV-001 to REQ-INV-010): a backpack of
 * {@value Tuning#BACKPACK_COLUMNS} by {@value Tuning#BACKPACK_ROWS} cells, a belt of {@value Tuning#BELT_CELLS} cells
 * that accepts only flasks, and an equipment of four slots (weapon, shield, armor, head), each accepting the category
 * of its name.
 *
 * <p>
 * The equipment decides the fight: the weapon gives the damage of a blow and the endurance it costs (the bare hands
 * {@value Tuning#FIST_DAMAGE} and {@value Tuning#FIST_EFFORT}), and the armor of the shield, the armor and the helm
 * add up. A hunt starts with a rusty sword in hand and two health potions at the belt. An item picked up goes to its
 * empty slot if it can be worn, to the belt then the backpack if it is a flask, to the backpack otherwise.
 * </p>
 */
final class Bag
{
    /** Id of the grid of the backpack in its panel. */
    static final String BACKPACK_GRID = "backpack";
    /** Id of the grid of the belt in its panel. */
    static final String BELT_GRID = "belt";
    /** Slot and category of the weapons. */
    static final String WEAPON = "weapon";
    /** Slot and category of the shields. */
    static final String SHIELD = "shield";
    /** Slot and category of the armors. */
    static final String ARMOR = "armor";
    /** Slot and category of the helms. */
    static final String HEAD = "head";
    /** Category of the flasks. */
    static final String POTION = "potion";
    /** Attribute of the damage of a weapon. */
    static final String DAMAGE = "damage";
    /** Attribute of the endurance a swing of a weapon costs. */
    static final String EFFORT = "effort";
    /** Attribute of the health a flask gives back. */
    static final String HEAL = "heal";
    /** Attribute of the endurance a flask gives back. */
    static final String VIGOR = "vigor";
    /** Id of the gold. */
    static final String GOLD = "gold";
    /** Id of the sword the soldier starts with. */
    static final String RUSTY_SWORD = "rusty_sword";
    /** Id of the flask that heals. */
    static final String HEALTH_POTION = "health_potion";

    /** The slots, each accepting the category of its name. */
    private static final String[] SLOTS =
    {
        WEAPON, SHIELD, ARMOR, HEAD
    };

    /**
     * Returns the value of an attribute of an item.
     *
     * @param item The item, {@code null} for none.
     * @param attribute The attribute.
     * @param none The value without item or without the attribute.
     * @return The value, rounded.
     */
    static int number(Item item, String attribute, int none)
    {
        final int value;
        if (item != null && item.hasAttribute(attribute) && item.isNumber(attribute))
        {
            value = (int) Math.round(item.getNumber(attribute));
        }
        else
        {
            value = none;
        }
        return value;
    }

    /**
     * Tells whether a category is worn in a slot.
     *
     * @param category The category of an item.
     * @return {@code true} for a weapon, a shield, an armor or a helm.
     */
    static boolean isWorn(String category)
    {
        boolean worn = false;
        for (final String slot : SLOTS)
        {
            worn |= slot.equals(category);
        }
        return worn;
    }

    /** The catalog of the items. */
    private final ItemCatalog catalog;
    /** The backpack. */
    private final Inventory backpack = new Inventory(Tuning.BACKPACK_COLUMNS, Tuning.BACKPACK_ROWS);
    /** The belt. */
    private final Inventory belt = new Inventory(Tuning.BELT_CELLS,
                                                 1,
                                                 definition -> POTION.equals(definition.getCategory()));
    /** What the soldier wears. */
    private final Equipment equipment = new Equipment();

    /**
     * Creates what the soldier starts a hunt with.
     *
     * @param catalog The catalog of the items.
     */
    Bag(ItemCatalog catalog)
    {
        this.catalog = catalog;
        for (final String slot : SLOTS)
        {
            equipment.addSlot(slot, List.of(slot));
        }
        equipment.equip(WEAPON, create(RUSTY_SWORD, 1));
        belt.add(create(HEALTH_POTION, 2));
    }

    /**
     * Creates an item of the catalog.
     *
     * @param id The id of its definition.
     * @param count Its count.
     * @return The item, in no inventory.
     */
    Item create(String id, int count)
    {
        return new Item(catalog.getDefinition(id), count);
    }

    /**
     * Stores an item picked up: in its empty slot, at the belt, or in the backpack.
     *
     * @param item The item, in no inventory and no slot.
     * @return The count that found no room, which the item keeps; {@code 0} when everything is stored.
     */
    int store(Item item)
    {
        final String category = item.getDefinition().getCategory();
        int left = item.getCount();
        if (isWorn(category) && equipment.getItem(category) == null)
        {
            equipment.equip(category, item);
            left = 0;
        }
        else
        {
            if (POTION.equals(category))
            {
                left = belt.add(item);
            }
            if (left > 0)
            {
                left = backpack.add(item);
            }
        }
        return left;
    }

    /**
     * Wears an item of the backpack in the slot of its category; what the slot held goes to the backpack.
     *
     * @param item The item, in the backpack.
     * @return {@code true} if it is worn, {@code false} if nothing changed: it cannot be worn, or what it replaces
     *         found no room.
     */
    boolean wear(Item item)
    {
        final String slot = item.getDefinition().getCategory();
        final boolean worn = isWorn(slot) && item.getInventory() == backpack;
        boolean done = false;
        if (worn)
        {
            final int column = item.getColumn();
            final int row = item.getRow();
            backpack.remove(item);
            final Item held = equipment.equip(slot, item);
            done = held == null || backpack.add(held) == 0;
            if (!done)
            {
                equipment.equip(slot, held);
                backpack.place(item, column, row);
            }
        }
        return done;
    }

    /**
     * Takes a worn item off, into the backpack.
     *
     * @param item The item, in a slot.
     * @return {@code true} if it is in the backpack, {@code false} if it found no room and stays worn.
     */
    boolean takeOff(Item item)
    {
        final String slot = item.getSlot();
        boolean done = false;
        if (item.getEquipment() == equipment && slot != null)
        {
            equipment.unequip(slot);
            done = backpack.add(item) == 0;
            if (!done)
            {
                equipment.equip(slot, item);
            }
        }
        return done;
    }

    /**
     * Uses up one of a stack.
     *
     * @param item The stack, in the backpack or at the belt.
     */
    static void spend(Item item)
    {
        final Inventory inventory = item.getInventory();
        if (item.getCount() > 1)
        {
            inventory.split(item, 1);
        }
        else
        {
            inventory.remove(item);
        }
    }

    /**
     * Returns the damage of a blow of the soldier.
     *
     * @return The damage of the weapon worn, or of the bare hands.
     */
    int getDamage()
    {
        return number(equipment.getItem(WEAPON), DAMAGE, Tuning.FIST_DAMAGE);
    }

    /**
     * Returns the endurance a swing costs.
     *
     * @return The effort of the weapon worn, or of the bare hands.
     */
    int getEffort()
    {
        return number(equipment.getItem(WEAPON), EFFORT, Tuning.FIST_EFFORT);
    }

    /**
     * Returns the armor of the soldier.
     *
     * @return The sum of the armor of the shield, the armor and the helm worn.
     */
    int getArmor()
    {
        return number(equipment.getItem(SHIELD), ARMOR, 0) + number(equipment.getItem(ARMOR), ARMOR, 0)
               + number(equipment.getItem(HEAD), ARMOR, 0);
    }

    /**
     * Returns the gold gathered.
     *
     * @return The count of gold in the backpack.
     */
    int getGold()
    {
        return backpack.count(catalog.getDefinition(GOLD));
    }

    /**
     * Returns the flask of a cell of the belt.
     *
     * @param cell The cell, from {@code 0}.
     * @return The flask, {@code null} if the cell is empty.
     */
    Item getBeltItem(int cell)
    {
        return belt.getItemAt(cell, 0);
    }

    /**
     * Returns the definition of an item.
     *
     * @param id Its id.
     * @return The definition.
     */
    ItemDefinition getDefinition(String id)
    {
        return catalog.getDefinition(id);
    }

    /**
     * Returns the backpack.
     *
     * @return The backpack.
     */
    Inventory getBackpack()
    {
        return backpack;
    }

    /**
     * Returns the belt.
     *
     * @return The belt.
     */
    Inventory getBelt()
    {
        return belt;
    }

    /**
     * Returns what the soldier wears.
     *
     * @return The equipment.
     */
    Equipment getEquipment()
    {
        return equipment;
    }
}
