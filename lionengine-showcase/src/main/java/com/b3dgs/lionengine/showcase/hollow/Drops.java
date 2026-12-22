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

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.inventory.Item;

/**
 * What the slain monsters leave on the ground.
 *
 * <p>
 * Each kind has a table of items, each with its odds in a hundred and its count; the entries are drawn one after the
 * other, in the order of the table, with the random source of the world, until {@value #MOST} items fell. The
 * skeletons leave bones, old gear and a little gold; the goblins mostly gold and flasks; the knights and the brutes
 * the good iron; a troll the best of it; a broken barrel a little of what a soldier needs, arrows above all. The odds
 * of every entry are multiplied by the share of the loot the player chose, in percent, and capped at a hundred
 * (ADR-0188).
 * </p>
 *
 * @since 11.0.0
 */
public final class Drops
{
    /** Most items one monster leaves. */
    public static final int MOST = 3;

    /** Odds are in a hundred. */
    private static final int PERCENT = 100;
    /** Id of the old bone. */
    private static final String BONE = "bone";
    /** Id of the draught that gives endurance back. */
    private static final String STAMINA_DRAUGHT = "stamina_draught";
    /** Id of the iron sword. */
    private static final String IRON_SWORD = "iron_sword";
    /** Id of the battle axe. */
    private static final String BATTLE_AXE = "battle_axe";
    /** Id of the wooden shield. */
    private static final String WOODEN_SHIELD = "wooden_shield";
    /** Id of the iron shield. */
    private static final String IRON_SHIELD = "iron_shield";
    /** Id of the leather armor. */
    private static final String LEATHER_ARMOR = "leather_armor";
    /** Id of the chain mail. */
    private static final String CHAIN_MAIL = "chain_mail";
    /** Id of the iron helm. */
    private static final String IRON_HELM = "iron_helm";
    /** Id of the hatchet. */
    private static final String HATCHET = "hatchet";
    /** Id of the great axe. */
    private static final String GREAT_AXE = "great_axe";
    /** Id of the short bow. */
    private static final String SHORT_BOW = "short_bow";
    /** Id of the crossbow. */
    private static final String CROSSBOW = "crossbow";
    /** What a skeleton leaves. */
    private static final Chance[] SKELETON =
    {
        new Chance(Bag.GOLD, 45, 2, 9), new Chance(BONE, 30, 1, 2), new Chance(Bag.HEALTH_POTION, 14, 1, 1),
        new Chance(STAMINA_DRAUGHT, 9, 1, 1), new Chance(Bag.ARROW, 10, 3, 8), new Chance(WOODEN_SHIELD, 8, 1, 1),
        new Chance(LEATHER_ARMOR, 6, 1, 1), new Chance(Bag.RUSTY_SWORD, 5, 1, 1), new Chance(HATCHET, 5, 1, 1),
        new Chance(SHORT_BOW, 4, 1, 1), new Chance(IRON_HELM, 3, 1, 1), new Chance(IRON_SWORD, 3, 1, 1)
    };
    /** What a knight leaves. */
    private static final Chance[] KNIGHT =
    {
        new Chance(Bag.GOLD, 85, 10, 30), new Chance(IRON_SWORD, 24, 1, 1), new Chance(IRON_SHIELD, 20, 1, 1),
        new Chance(IRON_HELM, 20, 1, 1), new Chance(CHAIN_MAIL, 14, 1, 1), new Chance(BATTLE_AXE, 10, 1, 1),
        new Chance(CROSSBOW, 8, 1, 1), new Chance(GREAT_AXE, 6, 1, 1), new Chance(Bag.BOLT, 20, 3, 8),
        new Chance(Bag.HEALTH_POTION, 30, 1, 2)
    };
    /** What a goblin leaves. */
    private static final Chance[] GOBLIN =
    {
        new Chance(Bag.GOLD, 65, 1, 6), new Chance(STAMINA_DRAUGHT, 14, 1, 1),
        new Chance(Bag.HEALTH_POTION, 11, 1, 1), new Chance(Bag.ARROW, 14, 2, 6), new Chance(BONE, 10, 1, 1),
        new Chance(SHORT_BOW, 7, 1, 1), new Chance(WOODEN_SHIELD, 5, 1, 1), new Chance(LEATHER_ARMOR, 5, 1, 1),
        new Chance(HATCHET, 4, 1, 1)
    };
    /** What a brute leaves. */
    private static final Chance[] BRUTE =
    {
        new Chance(Bag.GOLD, 85, 8, 24), new Chance(BATTLE_AXE, 15, 1, 1), new Chance(LEATHER_ARMOR, 14, 1, 1),
        new Chance(IRON_HELM, 12, 1, 1), new Chance(HATCHET, 12, 1, 1), new Chance(IRON_SWORD, 10, 1, 1),
        new Chance(GREAT_AXE, 5, 1, 1), new Chance(CROSSBOW, 4, 1, 1), new Chance(Bag.BOLT, 12, 2, 6),
        new Chance(Bag.HEALTH_POTION, 26, 1, 2), new Chance(STAMINA_DRAUGHT, 22, 1, 2)
    };
    /** What a troll leaves. */
    private static final Chance[] TROLL =
    {
        new Chance(Bag.GOLD, 100, 30, 60), new Chance(GREAT_AXE, 30, 1, 1), new Chance(CROSSBOW, 25, 1, 1),
        new Chance(CHAIN_MAIL, 25, 1, 1), new Chance(IRON_SHIELD, 25, 1, 1), new Chance(Bag.BOLT, 40, 5, 10),
        new Chance(Bag.HEALTH_POTION, 60, 1, 2)
    };
    /** What a broken barrel leaves. */
    private static final Chance[] BARREL =
    {
        new Chance(Bag.GOLD, 35, 1, 8), new Chance(Bag.ARROW, 28, 3, 8), new Chance(Bag.BOLT, 14, 2, 5),
        new Chance(Bag.HEALTH_POTION, 12, 1, 1), new Chance(STAMINA_DRAUGHT, 12, 1, 1), new Chance(BONE, 8, 1, 1)
    };

    /**
     * Draws what a monster leaves.
     *
     * @param kind The kind of the monster.
     * @param random The random source of the world.
     * @param bag The bag, which creates the items of the catalog.
     * @param items Receives the items, from its first element; at least {@value #MOST} long.
     * @param rate The share of the loot, in percent: {@code 100} keeps the odds of the tables.
     * @return The count of items written.
     */
    public static int roll(Kind kind, RandomSource random, Bag bag, Item[] items, int rate)
    {
        return roll(table(kind), random, bag, items, rate);
    }

    /**
     * Draws what a broken barrel leaves.
     *
     * @param random The random source of the world.
     * @param bag The bag, which creates the items of the catalog.
     * @param items Receives the items, from its first element; at least {@value #MOST} long.
     * @param rate The share of the loot, in percent: {@code 100} keeps the odds of the table.
     * @return The count of items written.
     */
    public static int rollBarrel(RandomSource random, Bag bag, Item[] items, int rate)
    {
        return roll(BARREL, random, bag, items, rate);
    }

    /**
     * Draws the entries of a table, in its order.
     *
     * @param table The table.
     * @param random The random source of the world.
     * @param bag The bag, which creates the items of the catalog.
     * @param items Receives the items, from its first element.
     * @param rate The share of the loot, in percent.
     * @return The count of items written.
     */
    private static int roll(Chance[] table, RandomSource random, Bag bag, Item[] items, int rate)
    {
        int count = 0;
        for (int i = 0; i < table.length && count < MOST; i++)
        {
            final Chance chance = table[i];
            if (random.nextInt(PERCENT) < Math.min(PERCENT, chance.percent() * rate / PERCENT))
            {
                final int stack = chance.least() + random.nextInt(chance.most() - chance.least() + 1);
                items[count] = bag.create(chance.id(), stack);
                count++;
            }
        }
        return count;
    }

    /**
     * Returns the table of a kind.
     *
     * @param kind The kind.
     * @return Its table.
     */
    private static Chance[] table(Kind kind)
    {
        return switch (kind)
        {
            case SKELETON -> SKELETON;
            case KNIGHT -> KNIGHT;
            case GOBLIN -> GOBLIN;
            case BRUTE -> BRUTE;
            case TROLL -> TROLL;
        };
    }

    /**
     * Private constructor.
     */
    private Drops()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * An entry of a table.
     *
     * @param id The id of the item.
     * @param percent Its odds, in a hundred.
     * @param least The smallest count.
     * @param most The largest count.
     */
    private record Chance(String id, int percent, int least, int most)
    {
        // Value type of the tables.
    }
}
