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
package com.b3dgs.lionengine.showcase.hollow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.RandomSource;
import com.b3dgs.lionengine.inventory.Item;
import com.b3dgs.lionengine.showcase.hollow.Bag;
import com.b3dgs.lionengine.showcase.hollow.Drops;
import com.b3dgs.lionengine.showcase.hollow.Kind;
import com.b3dgs.lionengine.showcase.hollow.Tuning;

/**
 * Tests of what the slain monsters leave: never more than the most, only the items of the table of the kind, counts
 * within the bounds of the table, the odds, and the same drops for the same seed (REQ-DOC-001, ADR-0183).
 */
final class DropsTest
{
    /** Seed of the draws. */
    private static final long SEED = 11L;
    /** Draws of a test. */
    private static final int DRAWS = 3000;
    /** Id of the old bone. */
    private static final String BONE = "bone";
    /** Id of the draught that gives endurance back. */
    private static final String DRAUGHT = "stamina_draught";
    /** Id of the hatchet. */
    private static final String HATCHET = "hatchet";
    /** Id of the great axe. */
    private static final String GREAT_AXE = "great_axe";
    /** Id of the short bow. */
    private static final String SHORT_BOW = "short_bow";
    /** Id of the crossbow. */
    private static final String CROSSBOW = "crossbow";
    /** Id of the battle axe. */
    private static final String BATTLE_AXE = "battle_axe";
    /** Id of the iron sword. */
    private static final String IRON_SWORD = "iron_sword";
    /** Id of the iron helm. */
    private static final String IRON_HELM = "iron_helm";
    /** Id of the leather armor. */
    private static final String LEATHER_ARMOR = "leather_armor";
    /** Id of the wooden shield. */
    private static final String WOODEN_SHIELD = "wooden_shield";
    /** Id of the iron shield. */
    private static final String IRON_SHIELD = "iron_shield";
    /** Id of the chain mail. */
    private static final String CHAIN_MAIL = "chain_mail";
    /** Largest count of arrows or bolts left at once. */
    private static final int AMMUNITION = 10;
    /** Smallest gold of each kind. */
    private static final Map<Kind, Integer> LEAST = Map.of(Kind.SKELETON, 2, Kind.KNIGHT, 10, Kind.GOBLIN, 1,
                                                           Kind.BRUTE, 8, Kind.TROLL, 30);
    /** Largest gold of each kind. */
    private static final Map<Kind, Integer> MOST = Map.of(Kind.SKELETON, 9, Kind.KNIGHT, 30, Kind.GOBLIN, 6,
                                                          Kind.BRUTE, 24, Kind.TROLL, 60);
    /** The ids a broken barrel can leave. */
    private static final Set<String> BARREL = Set.of(Bag.GOLD, Bag.ARROW, Bag.BOLT, Bag.HEALTH_POTION, DRAUGHT, BONE);
    /** The ids the table of each kind can leave. */
    private static final Map<Kind, Set<String>> TABLES = Map.of(Kind.SKELETON,
                                                                Set.of(Bag.GOLD,
                                                                       BONE,
                                                                       Bag.HEALTH_POTION,
                                                                       DRAUGHT,
                                                                       Bag.ARROW,
                                                                       WOODEN_SHIELD,
                                                                       LEATHER_ARMOR,
                                                                       Bag.RUSTY_SWORD,
                                                                       HATCHET,
                                                                       SHORT_BOW,
                                                                       IRON_HELM,
                                                                       IRON_SWORD),
                                                                Kind.KNIGHT,
                                                                Set.of(Bag.GOLD,
                                                                       IRON_SWORD,
                                                                       IRON_SHIELD,
                                                                       IRON_HELM,
                                                                       CHAIN_MAIL,
                                                                       BATTLE_AXE,
                                                                       CROSSBOW,
                                                                       GREAT_AXE,
                                                                       Bag.BOLT,
                                                                       Bag.HEALTH_POTION),
                                                                Kind.GOBLIN,
                                                                Set.of(Bag.GOLD,
                                                                       DRAUGHT,
                                                                       Bag.HEALTH_POTION,
                                                                       Bag.ARROW,
                                                                       BONE,
                                                                       SHORT_BOW,
                                                                       WOODEN_SHIELD,
                                                                       LEATHER_ARMOR,
                                                                       HATCHET),
                                                                Kind.BRUTE,
                                                                Set.of(Bag.GOLD,
                                                                       BATTLE_AXE,
                                                                       LEATHER_ARMOR,
                                                                       IRON_HELM,
                                                                       HATCHET,
                                                                       IRON_SWORD,
                                                                       GREAT_AXE,
                                                                       CROSSBOW,
                                                                       Bag.BOLT,
                                                                       Bag.HEALTH_POTION,
                                                                       DRAUGHT),
                                                                Kind.TROLL,
                                                                Set.of(Bag.GOLD,
                                                                       GREAT_AXE,
                                                                       CROSSBOW,
                                                                       CHAIN_MAIL,
                                                                       IRON_SHIELD,
                                                                       Bag.BOLT,
                                                                       Bag.HEALTH_POTION));

    /** The assets, which hold the catalog. */
    private final Assets assets = LevelTest.load();
    /** The bag, which creates the items. */
    private final Bag bag = new Bag(assets.getWares().getCatalog());

    /**
     * Creates the test.
     */
    DropsTest()
    {
        super();
    }

    /**
     * Releases the assets.
     */
    @AfterEach
    void release()
    {
        assets.release();
    }

    /**
     * Draws what a kind leaves many times.
     *
     * @param kind The kind.
     * @param seed The seed.
     * @return The items of each draw, one list per draw.
     */
    private List<List<Item>> draw(Kind kind, long seed)
    {
        final RandomSource random = new RandomSource(seed);
        final List<List<Item>> draws = new ArrayList<>();
        for (int i = 0; i < DRAWS; i++)
        {
            final Item[] items = new Item[Drops.MOST + 1];
            final int count = Drops.roll(kind, random, bag, items, Tuning.DEFAULT_LOOT);
            assertTrue(count <= Drops.MOST);
            assertNull(items[count]);
            final List<Item> drawn = new ArrayList<>();
            for (int j = 0; j < count; j++)
            {
                drawn.add(items[j]);
            }
            draws.add(drawn);
        }
        return draws;
    }

    /**
     * Returns the largest count of an item a kind leaves: the gold of its table, ten arrows or bolts, two flasks or
     * bones, one thing worn.
     *
     * @param kind The kind.
     * @param item The item left.
     * @return The largest count.
     */
    private static int largest(Kind kind, Item item)
    {
        final int largest;
        if (Bag.GOLD.equals(item.getDefinition().getId()))
        {
            largest = MOST.get(kind);
        }
        else if (Bag.isWorn(item.getDefinition().getCategory()))
        {
            largest = 1;
        }
        else if (Bag.AMMO.equals(item.getDefinition().getCategory()))
        {
            largest = AMMUNITION;
        }
        else
        {
            largest = 2;
        }
        return largest;
    }

    /**
     * Returns the share of the draws that left gold.
     *
     * @param draws The draws.
     * @return The share, from {@code 0} to {@code 1}.
     */
    private static double goldShare(List<List<Item>> draws)
    {
        int gold = 0;
        for (final List<Item> drawn : draws)
        {
            for (final Item item : drawn)
            {
                gold += Bag.GOLD.equals(item.getDefinition().getId()) ? 1 : 0;
            }
        }
        return (double) gold / draws.size();
    }

    /**
     * A monster never leaves more than the most items, and leaves each of them at most once; all but the troll, which
     * always leaves gold, leave nothing now and then.
     */
    @Test
    void testMost()
    {
        for (final Kind kind : Kind.values())
        {
            boolean most = false;
            boolean none = false;
            for (final List<Item> drawn : draw(kind, SEED))
            {
                most |= drawn.size() == Drops.MOST;
                none |= drawn.isEmpty();
                final Set<String> ids = new HashSet<>();
                for (final Item item : drawn)
                {
                    assertTrue(ids.add(item.getDefinition().getId()), kind + " left twice " + ids);
                }
            }
            assertEquals(kind != Kind.TROLL, none, kind.toString());
            assertTrue(kind != Kind.KNIGHT || most, kind.toString());
        }
    }

    /**
     * A kind leaves only the items of its table, each of them at some draw, with a count within the bounds of the
     * table.
     */
    @Test
    void testTables()
    {
        for (final Kind kind : Kind.values())
        {
            final Set<String> seen = new HashSet<>();
            for (final List<Item> drawn : draw(kind, SEED))
            {
                for (final Item item : drawn)
                {
                    final String id = item.getDefinition().getId();
                    seen.add(id);
                    assertTrue(TABLES.get(kind).contains(id), kind + " left " + id);
                    assertTrue(item.getCount() >= 1, kind + " left " + item.getCount() + " " + id);
                    assertTrue(item.getCount() <= largest(kind, item), kind + " left " + item.getCount() + " " + id);
                }
            }
            assertEquals(TABLES.get(kind), seen, kind.toString());
        }
    }

    /**
     * The gold left spans the whole range of the table, bounds included.
     */
    @Test
    void testGoldRange()
    {
        for (final Kind kind : Kind.values())
        {
            int least = Integer.MAX_VALUE;
            int most = 0;
            for (final List<Item> drawn : draw(kind, SEED))
            {
                for (final Item item : drawn)
                {
                    if (Bag.GOLD.equals(item.getDefinition().getId()))
                    {
                        least = Math.min(least, item.getCount());
                        most = Math.max(most, item.getCount());
                    }
                }
            }
            assertEquals(LEAST.get(kind), least, kind.toString());
            assertEquals(MOST.get(kind), most, kind.toString());
        }
    }

    /**
     * The odds of the tables: the knights leave gold most of the time, the skeletons about half of it, and the elite
     * of a family leaves more of it.
     */
    @Test
    void testOdds()
    {
        final double knight = goldShare(draw(Kind.KNIGHT, SEED));
        final double skeleton = goldShare(draw(Kind.SKELETON, SEED));
        final double goblin = goldShare(draw(Kind.GOBLIN, SEED));
        final double brute = goldShare(draw(Kind.BRUTE, SEED));

        assertEquals(0.85, knight, 0.05);
        assertEquals(0.45, skeleton, 0.05);
        assertEquals(0.65, goblin, 0.05);
        assertEquals(0.85, brute, 0.05);
        assertTrue(knight > skeleton);
        assertTrue(brute > goblin);
    }

    /**
     * A broken barrel leaves only the items of its table, each of them at some draw, never more than the most, and
     * nothing now and then.
     */
    @Test
    void testBarrel()
    {
        final RandomSource random = new RandomSource(SEED);
        final Set<String> seen = new HashSet<>();
        boolean none = false;
        for (int i = 0; i < DRAWS; i++)
        {
            final Item[] items = new Item[Drops.MOST + 1];
            final int count = Drops.rollBarrel(random, bag, items, Tuning.DEFAULT_LOOT);
            assertTrue(count <= Drops.MOST);
            assertNull(items[count]);
            none |= count == 0;
            for (int j = 0; j < count; j++)
            {
                seen.add(items[j].getDefinition().getId());
                assertTrue(items[j].getCount() >= 1);
                assertTrue(items[j].getCount() <= AMMUNITION);
            }
        }

        assertEquals(BARREL, seen);
        assertTrue(none);
    }

    /**
     * The share of the loot scales the odds of each item: half of them at the lowest, twice at the highest, and never
     * more than a certainty.
     */
    @Test
    void testRate()
    {
        final double[] shares = new double[3];
        final int[] rates =
        {
            Tuning.LOOT_STEP, Tuning.DEFAULT_LOOT, Tuning.MAX_LOOT
        };
        for (int rate = 0; rate < rates.length; rate++)
        {
            final RandomSource random = new RandomSource(SEED);
            final Item[] items = new Item[Drops.MOST];
            int gold = 0;
            for (int i = 0; i < DRAWS; i++)
            {
                final int count = Drops.roll(Kind.GOBLIN, random, bag, items, rates[rate]);
                for (int j = 0; j < count; j++)
                {
                    gold += Bag.GOLD.equals(items[j].getDefinition().getId()) ? 1 : 0;
                }
            }
            shares[rate] = (double) gold / DRAWS;
        }

        assertEquals(0.32, shares[0], 0.05);
        assertEquals(0.65, shares[1], 0.05);
        assertEquals(1.0, shares[2], 0.0);
    }

    /**
     * The same seed leaves the same items, another seed does not.
     */
    @Test
    void testDeterministic()
    {
        for (final Kind kind : Kind.values())
        {
            final List<List<Item>> first = draw(kind, SEED);
            final List<List<Item>> second = draw(kind, SEED);
            final List<List<Item>> other = draw(kind, SEED + 1L);
            boolean differs = false;
            for (int i = 0; i < DRAWS; i++)
            {
                assertEquals(first.get(i).size(), second.get(i).size());
                for (int j = 0; j < first.get(i).size(); j++)
                {
                    assertEquals(first.get(i).get(j).getDefinition(), second.get(i).get(j).getDefinition());
                    assertEquals(first.get(i).get(j).getCount(), second.get(i).get(j).getCount());
                }
                differs |= first.get(i).size() != other.get(i).size();
            }
            assertTrue(differs, kind.toString());
        }
    }
}
