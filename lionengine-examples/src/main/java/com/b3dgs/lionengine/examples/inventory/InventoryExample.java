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
import com.b3dgs.lionengine.inventory.Inventory;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.inventory.ItemDefinition;
import com.b3dgs.lionengine.inventory.ItemDefinitionBuilder;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Fills the reference backpack of 10 by 4 cells with the reference items and prints its cells (REQ-INV-001 to
 * REQ-INV-004, ADR-0170).
 *
 * <p>
 * The definitions are built in code with the sizes, stacks, categories, qualities and attributes of the reference
 * content of {@code features/inventory.md}; their names and icon keys are the example's own, and no image is loaded.
 * The backpack takes the loot with {@link Inventory#add(Item)}, which pours a stack into the stacks of its definition
 * before it looks for the first free rectangle, rows from the top then columns from the left; a second shield is
 * placed at a chosen cell, arrows are shot with {@link Inventory#take(ItemDefinition, int)}, two scrolls are split
 * off their stack and placed apart, and the sword is moved one row down. Cell {@code (0, 0)} is the top-left one, rows
 * downward. Headless.
 * </p>
 *
 * <p>
 * The cells print as one line per row, one letter per cell: {@code W} short sword, {@code A} leather armor, {@code S}
 * round shield, {@code P} health potion, {@code R} arrow, {@code L} scroll, {@code B} belt pouch, and {@code .} for a
 * free cell.
 * </p>
 *
 * @since 11.0.0
 */
public final class InventoryExample
{
    /** Columns of the backpack. */
    public static final int COLUMNS = 10;
    /** Rows of the backpack. */
    public static final int ROWS = 4;
    /** Short sword: a weapon of 1 by 3 cells, magic, level 4, damage 7. */
    public static final ItemDefinition SHORT_SWORD = shortSword();
    /** Round shield: a shield of 2 by 2 cells, common, armor 5. */
    public static final ItemDefinition ROUND_SHIELD = roundShield();
    /** Leather armor: an armor of 2 by 3 cells, rare, level 6, armor 12. */
    public static final ItemDefinition LEATHER_ARMOR = leatherArmor();
    /** Health potion: a potion of 1 cell, stacks of 20, common. */
    public static final ItemDefinition HEALTH_POTION = healthPotion();
    /** Arrow: ammunition of 1 cell, stacks of 99, common. */
    public static final ItemDefinition ARROW = arrow();
    /** Scroll: paper of 1 by 2 cells, stacks of 10, common. */
    public static final ItemDefinition SCROLL = scroll();
    /** Belt pouch: a pocket of 2 by 2 cells, common, holding a grid of 4 by 2 cells for potions and paper. */
    public static final ItemDefinition BELT_POUCH = beltPouch();

    /** Attribute {@code level}. */
    private static final String LEVEL = "level";
    /** Attribute {@code armor}. */
    private static final String ARMOR = "armor";
    /** Quality {@code common}. */
    private static final String COMMON = "common";
    /** Category {@code potion}. */
    private static final String POTION = "potion";
    /** Category {@code paper}. */
    private static final String PAPER = "paper";
    /** Height of the short sword and of the leather armor, in cells. */
    private static final int TALL = 3;
    /** Level of the short sword. */
    private static final double SWORD_LEVEL = 4.0;
    /** Damage of the short sword. */
    private static final double SWORD_DAMAGE = 7.0;
    /** Armor of the round shield. */
    private static final double SHIELD_ARMOR = 5.0;
    /** Level of the leather armor. */
    private static final double ARMOR_LEVEL = 6.0;
    /** Armor of the leather armor. */
    private static final double ARMOR_ARMOR = 12.0;
    /** Maximum stack of the health potion. */
    private static final int POTION_STACK = 20;
    /** Maximum stack of the arrow. */
    private static final int ARROW_STACK = 99;
    /** Maximum stack of the scroll. */
    private static final int SCROLL_STACK = 10;
    /** Potions found first. */
    private static final int POTIONS_FOUND = 15;
    /** Potions bought later: 5 fill the first stack, 3 start another. */
    private static final int POTIONS_BOUGHT = 8;
    /** Arrows of the first quiver. */
    private static final int ARROWS_FIRST = 80;
    /** Arrows of the second quiver: 19 fill the first stack, 51 start another. */
    private static final int ARROWS_SECOND = 70;
    /** Arrows shot, taken from the first stack in row-major order. */
    private static final int ARROWS_SHOT = 60;
    /** Scrolls found. */
    private static final int SCROLLS = 4;
    /** Column of the second shield, in the bottom-right corner. */
    private static final int SHIELD_COLUMN = 8;
    /** Row of the second shield. */
    private static final int SHIELD_ROW = 2;
    /** Column where the split scrolls are placed. */
    private static final int SCROLL_COLUMN = 5;
    /** Columns of the grid of the belt pouch. */
    private static final int POUCH_COLUMNS = 4;
    /** Column asked for the leather armor. */
    private static final int ASKED_COLUMN = 6;
    /** The reference definitions, in the order of {@link #LETTERS}. */
    private static final List<ItemDefinition> DEFINITIONS = List.of(SHORT_SWORD,
                                                                    LEATHER_ARMOR,
                                                                    ROUND_SHIELD,
                                                                    HEALTH_POTION,
                                                                    ARROW,
                                                                    SCROLL,
                                                                    BELT_POUCH);
    /** Letter of each definition of {@link #DEFINITIONS} in the printed cells. */
    private static final String LETTERS = "WASPRLB";

    /**
     * Returns a builder with the values every reference definition gives.
     *
     * @param id The id.
     * @param name The name.
     * @param category The category.
     * @param quality The quality id.
     * @return The builder.
     */
    private static ItemDefinitionBuilder builder(String id, String name, String category, String quality)
    {
        return new ItemDefinitionBuilder(id).name(name)
                                            .category(category)
                                            .quality(quality)
                                            .icon(new ResourceKey("inventory/" + id + ".png"));
    }

    /**
     * Builds the short sword.
     *
     * @return The definition.
     */
    private static ItemDefinition shortSword()
    {
        return builder("short_sword", "Short sword", "weapon", "magic").size(1, TALL)
                                                                       .attribute(LEVEL, SWORD_LEVEL)
                                                                       .attribute("damage", SWORD_DAMAGE)
                                                                       .build();
    }

    /**
     * Builds the round shield.
     *
     * @return The definition.
     */
    private static ItemDefinition roundShield()
    {
        return builder("round_shield", "Round shield", "shield", COMMON).size(2, 2)
                                                                        .attribute(ARMOR, SHIELD_ARMOR)
                                                                        .build();
    }

    /**
     * Builds the leather armor.
     *
     * @return The definition.
     */
    private static ItemDefinition leatherArmor()
    {
        return builder("leather_armor", "Leather armor", ARMOR, "rare").size(2, TALL)
                                                                       .attribute(LEVEL, ARMOR_LEVEL)
                                                                       .attribute(ARMOR, ARMOR_ARMOR)
                                                                       .build();
    }

    /**
     * Builds the health potion.
     *
     * @return The definition.
     */
    private static ItemDefinition healthPotion()
    {
        return builder("health_potion", "Health potion", POTION, COMMON).maxStack(POTION_STACK).build();
    }

    /**
     * Builds the arrow.
     *
     * @return The definition.
     */
    private static ItemDefinition arrow()
    {
        return builder("arrow", "Arrow", "ammunition", COMMON).maxStack(ARROW_STACK).build();
    }

    /**
     * Builds the scroll.
     *
     * @return The definition.
     */
    private static ItemDefinition scroll()
    {
        return builder("scroll", "Scroll", PAPER, COMMON).size(1, 2).maxStack(SCROLL_STACK).build();
    }

    /**
     * Builds the belt pouch.
     *
     * @return The definition.
     */
    private static ItemDefinition beltPouch()
    {
        return builder("belt_pouch", "Belt pouch", "pocket", COMMON).size(2, 2)
                                                                    .container(POUCH_COLUMNS,
                                                                               2,
                                                                               List.of(POTION, PAPER))
                                                                    .build();
    }

    /**
     * Private constructor.
     */
    private InventoryExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Fills the backpack with the loot.
     *
     * @return The backpack: 10 items, 90 arrows, 23 potions and 4 scrolls.
     */
    public static Inventory fill()
    {
        final Inventory backpack = new Inventory(COLUMNS, ROWS);
        final Item sword = new Item(SHORT_SWORD);
        backpack.add(sword);
        backpack.add(new Item(LEATHER_ARMOR));
        backpack.add(new Item(ROUND_SHIELD));
        backpack.add(new Item(HEALTH_POTION, POTIONS_FOUND));
        backpack.add(new Item(ARROW, ARROWS_FIRST));
        backpack.add(new Item(ARROW, ARROWS_SECOND));
        final Item scrolls = new Item(SCROLL, SCROLLS);
        backpack.add(scrolls);
        backpack.place(new Item(ROUND_SHIELD), SHIELD_COLUMN, SHIELD_ROW);
        backpack.add(new Item(HEALTH_POTION, POTIONS_BOUGHT));

        backpack.take(ARROW, ARROWS_SHOT);
        backpack.place(backpack.split(scrolls, 2), SCROLL_COLUMN, 1);
        backpack.move(sword, 0, 1);
        return backpack;
    }

    /**
     * Drops a belt pouch held by the cursor on the second shield of the backpack: the pouch takes its cells and the
     * shield is held in its place ({@link Inventory#exchange(Item, int, int)}).
     *
     * @param backpack The backpack of {@link #fill()}.
     * @return What the cursor holds afterwards: the shield, in no inventory.
     */
    public static Item swap(Inventory backpack)
    {
        return backpack.exchange(new Item(BELT_POUCH), SHIELD_COLUMN, SHIELD_ROW);
    }

    /**
     * Returns the cells of an inventory of reference items, one text per row.
     *
     * @param inventory The inventory.
     * @return The rows, top first, one letter per cell.
     */
    public static String[] cells(Inventory inventory)
    {
        final String[] lines = new String[inventory.getRows()];
        final StringBuilder line = new StringBuilder(inventory.getColumns());
        for (int row = 0; row < inventory.getRows(); row++)
        {
            line.setLength(0);
            for (int column = 0; column < inventory.getColumns(); column++)
            {
                final Item item = inventory.getItemAt(column, row);
                if (item == null)
                {
                    line.append('.');
                }
                else
                {
                    line.append(letter(item.getDefinition()));
                }
            }
            lines[row] = line.toString();
        }
        return lines;
    }

    /**
     * Fills the backpack and logs, at the level {@link LogLevel#INFO}, its cells (one line per row), its number of
     * items, its counts of arrows and potions, and whether the leather armor would fit at column 6, row 1.
     *
     * @param log The log (never {@code null}); its level decides what is written.
     */
    public static void log(Log log)
    {
        final Inventory backpack = fill();
        final String[] rows = cells(backpack);
        for (final String row : rows)
        {
            log.log(LogLevel.INFO, row);
        }
        log.log(LogLevel.INFO, "Items:", backpack.getItems().size());
        log.log(LogLevel.INFO, "Arrows:", backpack.count(ARROW));
        log.log(LogLevel.INFO, "Potions:", backpack.count(HEALTH_POTION));
        final boolean fits = backpack.canPlace(new Item(LEATHER_ARMOR), ASKED_COLUMN, 1);
        log.log(LogLevel.INFO, "Leather armor fits at column 6, row 1: " + fits);
    }

    /**
     * Returns the letter of a reference definition.
     *
     * @param definition The definition.
     * @return Its letter, {@code ?} for another definition.
     */
    private static char letter(ItemDefinition definition)
    {
        final int index = DEFINITIONS.indexOf(definition);
        final char letter;
        if (index < 0)
        {
            letter = '?';
        }
        else
        {
            letter = LETTERS.charAt(index);
        }
        return letter;
    }
}
