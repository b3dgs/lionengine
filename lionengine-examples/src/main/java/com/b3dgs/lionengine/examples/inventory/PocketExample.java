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
package com.b3dgs.lionengine.examples.inventory;

import java.util.List;

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.inventory.Equipment;
import com.b3dgs.lionengine.inventory.EquipmentListener;
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;

/**
 * Stores potions and a scroll in the belt pouch of the reference backpack and equips the short sword (REQ-INV-006,
 * REQ-INV-007, REQ-INV-008, ADR-0170).
 *
 * <p>
 * The belt pouch is a container item: {@link Item#getContent()} is the inventory of 4 by 2 cells it owns, created with
 * it. Its filter takes potions and paper only, and never another pocket: arrows and a second pouch are left out. An
 * item goes from the backpack into the pouch with {@link Inventory#remove(Item)} then {@link Inventory#add(Item)}. The
 * {@link Equipment} has the reference slots {@code weapon}, {@code shield} and {@code armor}, each accepting the
 * category of its name. {@link Equipment#equip(String, Item)} takes an item that is nowhere: the sword is refused while
 * it lies in the backpack, then equipped once removed from it, and an {@link EquipmentListener} logs it. Moving the
 * pouch in the backpack moves its content with it. Cell {@code (0, 0)} is the top-left one, rows downward. Headless.
 * </p>
 *
 * <p>
 * The cells print as {@link InventoryExample#cells(Inventory)} prints them: one line per row, one letter per cell,
 * {@code W} short sword, {@code A} leather armor, {@code S} round shield, {@code P} health potion, {@code R} arrow,
 * {@code L} scroll, {@code B} belt pouch, and {@code .} for a free cell.
 * </p>
 *
 * @since 11.0.0
 */
public final class PocketExample
{
    /** Slot of the weapon. */
    public static final String WEAPON = "weapon";
    /** Slot of the shield. */
    public static final String SHIELD = "shield";
    /** Slot of the armor. */
    public static final String ARMOR = "armor";

    /** Separator of a name and its value. */
    private static final String SEPARATOR = ": ";
    /** Column of the full stack of potions in the backpack. */
    private static final int POTIONS_COLUMN = 5;
    /** Column of the stack of scrolls in the backpack. */
    private static final int SCROLLS_COLUMN = 8;
    /** Arrows offered to the pouch. */
    private static final int ARROWS = 10;
    /** Column where the pouch is moved. */
    private static final int POUCH_COLUMN = 3;
    /** Row where the pouch is moved. */
    private static final int POUCH_ROW = 2;

    /**
     * Private constructor.
     */
    private PocketExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Creates the reference equipment: the slots {@code weapon}, {@code shield} and {@code armor}, each accepting the
     * category of its name.
     *
     * @return The equipment, empty.
     */
    public static Equipment createEquipment()
    {
        final Equipment equipment = new Equipment();
        equipment.addSlot(WEAPON, List.of(WEAPON));
        equipment.addSlot(SHIELD, List.of(SHIELD));
        equipment.addSlot(ARMOR, List.of(ARMOR));
        return equipment;
    }

    /**
     * Fills the backpack as {@link InventoryExample#fill()} does, adds the belt pouch, stores the full stack of potions
     * and the scrolls in it, equips the sword and moves the pouch; logs, at the level {@link LogLevel#INFO}, each
     * step, the cells of the backpack and of the pouch, and the item of each slot.
     *
     * @param log The log (never {@code null}); its level decides what is written.
     */
    public static void log(Log log)
    {
        final Inventory backpack = InventoryExample.fill();
        final Item pouch = new Item(InventoryExample.BELT_POUCH);
        backpack.add(pouch);
        log.log(LogLevel.INFO, "Pouch added at " + pouch.getColumn() + ", " + pouch.getRow());

        final Inventory content = pouch.getContent();
        store(backpack, content, backpack.getItemAt(POTIONS_COLUMN, 0));
        store(backpack, content, backpack.getItemAt(SCROLLS_COLUMN, 0));
        log.log(LogLevel.INFO, "Arrows left out of the pouch:", content.add(new Item(InventoryExample.ARROW, ARROWS)));
        log.log(LogLevel.INFO, "Pouches left out of the pouch:", content.add(new Item(InventoryExample.BELT_POUCH)));

        final Equipment equipment = createEquipment();
        equipment.addListener(new EquipmentListener()
        {
            @Override
            public void onItemAdded(Equipment source, String slot, Item item)
            {
                log.log(LogLevel.INFO, "Equipped " + slot + SEPARATOR + item.getDefinition().getName());
            }
        });
        final Item sword = backpack.getItemAt(0, 1);
        final boolean refused = equipment.equip(WEAPON, sword) == sword;
        log.log(LogLevel.INFO, "Sword refused while in the backpack" + SEPARATOR + refused);
        backpack.remove(sword);
        equipment.equip(WEAPON, sword);

        final boolean moved = backpack.move(pouch, POUCH_COLUMN, POUCH_ROW);
        log.log(LogLevel.INFO, "Pouch moved to 3, 2" + SEPARATOR + moved);
        logCells(log, backpack);
        log.log(LogLevel.INFO, "Pouch:");
        logCells(log, content);
        log.log(LogLevel.INFO, "Potions in the pouch:", content.count(InventoryExample.HEALTH_POTION));
        final List<String> slots = equipment.getSlots();
        for (int i = 0; i < slots.size(); i++)
        {
            final Item item = equipment.getItem(slots.get(i));
            final String name;
            if (item == null)
            {
                name = "empty";
            }
            else
            {
                name = item.getDefinition().getName();
            }
            log.log(LogLevel.INFO, slots.get(i) + SEPARATOR + name);
        }
    }

    /**
     * Moves an item of the backpack into the pouch.
     *
     * @param backpack The backpack.
     * @param content The content of the pouch.
     * @param item The item, in the backpack.
     */
    private static void store(Inventory backpack, Inventory content, Item item)
    {
        backpack.remove(item);
        content.add(item);
    }

    /**
     * Logs the cells of an inventory, one line per row.
     *
     * @param log The log.
     * @param inventory The inventory.
     */
    private static void logCells(Log log, Inventory inventory)
    {
        for (final String row : InventoryExample.cells(inventory))
        {
            log.log(LogLevel.INFO, row);
        }
    }
}
