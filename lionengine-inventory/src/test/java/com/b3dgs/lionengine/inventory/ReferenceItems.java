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

/**
 * The definitions of the reference content of {@code features/inventory.md}, built in code for the tests: sizes,
 * stacks, categories, qualities and attributes of the page; the names and the icon key are test data. The belt pouch
 * is left out (its container is the subject of batch 4, and the page gives it no quality).
 */
final class ReferenceItems
{
    /** Columns of the reference backpack. */
    static final int COLUMNS = 10;
    /** Rows of the reference backpack. */
    static final int ROWS = 4;
    /** Icon key of every definition (test data). */
    static final String ICON = "items.png";
    /** Attribute {@code level}. */
    static final String LEVEL = "level";
    /** Attribute {@code damage}. */
    static final String DAMAGE = "damage";
    /** Attribute {@code armor}. */
    static final String ARMOR = "armor";
    /** Quality {@code common}. */
    static final String COMMON = "common";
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
     * Private constructor.
     */
    private ReferenceItems()
    {
        throw new AssertionError();
    }
}
