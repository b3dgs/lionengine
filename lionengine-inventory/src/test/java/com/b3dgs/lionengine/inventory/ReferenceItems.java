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

import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * The definitions of the reference content of {@code features/inventory.md}, built in code for the tests: sizes,
 * stacks, categories, qualities, attributes and container of the page; the names and the icon key are test data. The
 * cells of an inventory print as one letter per cell ({@link #cells(Inventory)}).
 */
final class ReferenceItems
{
    /** Columns of the reference backpack. */
    static final int COLUMNS = 10;
    /** Rows of the reference backpack. */
    static final int ROWS = 4;
    /** Icon key of every definition (test data). */
    static final ResourceKey ICON = new ResourceKey("items.png");
    /** Attribute {@code level}. */
    static final String LEVEL = "level";
    /** Attribute {@code damage}. */
    static final String DAMAGE = "damage";
    /** Attribute {@code armor}. */
    static final String ARMOR = "armor";
    /** Quality {@code common}. */
    static final String COMMON = "common";
    /** A free cell in {@link #cells(Inventory)}. */
    static final char FREE = '.';
    /** Short sword: weapon, 1 by 3, magic, level 4, damage 7. */
    static final ItemDefinition SHORT_SWORD = shortSword();
    /** Round shield: shield, 2 by 2, common, armor 5. */
    static final ItemDefinition ROUND_SHIELD = roundShield();
    /** Leather armor: armor, 2 by 3, rare, level 6, armor 12. */
    static final ItemDefinition LEATHER_ARMOR = leatherArmor();
    /** Health potion: potion, 1 by 1, stacks of 20, common. */
    static final ItemDefinition HEALTH_POTION = builder("health_potion", "Health potion", "potion", COMMON).maxStack(20)
                                                                                                          .build();
    /** Arrow: ammunition, 1 by 1, stacks of 99, common. */
    static final ItemDefinition ARROW = builder("arrow", "Arrow", "ammunition", COMMON).maxStack(99).build();
    /** Scroll: paper, 1 by 2, stacks of 10, common. */
    static final ItemDefinition SCROLL = builder("scroll", "Scroll", "paper", COMMON).size(1, 2).maxStack(10).build();
    /** Belt pouch: pocket, 2 by 2, common, container of 4 by 2 cells accepting potion and paper. */
    static final ItemDefinition BELT_POUCH = beltPouch();

    /**
     * Returns the letter of a reference definition.
     *
     * @param definition The definition.
     * @return {@code W} sword, {@code S} shield, {@code A} armor, {@code P} potion, {@code R} arrow, {@code B} belt
     *         pouch, {@code L} scroll.
     */
    static char letter(ItemDefinition definition)
    {
        final String id = definition.getId();
        final char letter;
        if (definition == ReferenceItems.SHORT_SWORD)
        {
            letter = 'W';
        }
        else if (definition == ReferenceItems.ROUND_SHIELD)
        {
            letter = 'S';
        }
        else if (definition == ReferenceItems.LEATHER_ARMOR)
        {
            letter = 'A';
        }
        else if (definition == ReferenceItems.HEALTH_POTION)
        {
            letter = 'P';
        }
        else if (definition == ReferenceItems.ARROW)
        {
            letter = 'R';
        }
        else if (definition == ReferenceItems.BELT_POUCH)
        {
            letter = 'B';
        }
        else
        {
            letter = Character.toUpperCase(id.charAt(id.length() - 1));
        }
        return letter;
    }

    /**
     * Returns the cells of an inventory, one text per row, one letter per cell.
     *
     * @param inventory The inventory.
     * @return The rows, top first; {@code .} is a free cell.
     */
    static String[] cells(Inventory inventory)
    {
        final String[] rows = new String[inventory.getRows()];
        for (int row = 0; row < inventory.getRows(); row++)
        {
            final StringBuilder line = new StringBuilder();
            for (int column = 0; column < inventory.getColumns(); column++)
            {
                final Item item = inventory.getItemAt(column, row);
                if (item == null)
                {
                    line.append(FREE);
                }
                else
                {
                    line.append(letter(item.getDefinition()));
                }
            }
            rows[row] = line.toString();
        }
        return rows;
    }

    /**
     * Returns a builder with the required values set.
     *
     * @param id The id.
     * @param name The name.
     * @param category The category.
     * @param quality The quality.
     * @return The builder.
     */
    static ItemDefinitionBuilder builder(String id, String name, String category, String quality)
    {
        return new ItemDefinitionBuilder(id).name(name).category(category).quality(quality).icon(ICON);
    }

    /**
     * Builds the short sword.
     *
     * @return The definition.
     */
    private static ItemDefinition shortSword()
    {
        final ItemDefinitionBuilder builder = builder("short_sword", "Short sword", "weapon", "magic");
        return builder.size(1, 3).attribute(LEVEL, 4.0).attribute(DAMAGE, 7.0).build();
    }

    /**
     * Builds the round shield.
     *
     * @return The definition.
     */
    private static ItemDefinition roundShield()
    {
        return builder("round_shield", "Round shield", "shield", COMMON).size(2, 2).attribute(ARMOR, 5.0).build();
    }

    /**
     * Builds the leather armor.
     *
     * @return The definition.
     */
    private static ItemDefinition leatherArmor()
    {
        final ItemDefinitionBuilder builder = builder("leather_armor", "Leather armor", "armor", "rare");
        return builder.size(2, 3).attribute(LEVEL, 6.0).attribute(ARMOR, 12.0).build();
    }

    /**
     * Builds the belt pouch.
     *
     * @return The definition.
     */
    private static ItemDefinition beltPouch()
    {
        final ItemDefinitionBuilder builder = builder("belt_pouch", "Belt pouch", "pocket", COMMON).size(2, 2);
        return builder.container(4, 2, List.of("potion", "paper")).build();
    }

    /**
     * Private constructor.
     */
    private ReferenceItems()
    {
        throw new AssertionError();
    }
}
