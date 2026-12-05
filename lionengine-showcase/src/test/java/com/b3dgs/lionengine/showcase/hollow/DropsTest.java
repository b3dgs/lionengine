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
    /** Smallest gold of each kind. */
    private static final Map<Kind, Integer> LEAST = Map.of(Kind.SKELETON, 2, Kind.KNIGHT, 10, Kind.GOBLIN, 1,
                                                           Kind.BRUTE, 8);
    /** Largest gold of each kind. */
    private static final Map<Kind, Integer> MOST = Map.of(Kind.SKELETON, 9, Kind.KNIGHT, 30, Kind.GOBLIN, 6,
                                                          Kind.BRUTE, 24);
    /** The ids the table of each kind can leave. */
    private static final Map<Kind, Set<String>> TABLES = Map.of(Kind.SKELETON,
                                                                Set.of(Bag.GOLD,
                                                                       BONE,
                                                                       Bag.HEALTH_POTION,
                                                                       DRAUGHT,
                                                                       "wooden_shield",
                                                                       "leather_armor",
                                                                       Bag.RUSTY_SWORD,
                                                                       "iron_helm",
                                                                       "iron_sword"),
                                                                Kind.KNIGHT,
                                                                Set.of(Bag.GOLD,
                                                                       "iron_sword",
                                                                       "iron_shield",
                                                                       "iron_helm",
                                                                       "chain_mail",
                                                                       "battle_axe",
                                                                       Bag.HEALTH_POTION),
                                                                Kind.GOBLIN,
                                                                Set.of(Bag.GOLD,
                                                                       DRAUGHT,
                                                                       Bag.HEALTH_POTION,
                                                                       BONE,
                                                                       "wooden_shield",
                                                                       "leather_armor"),
                                                                Kind.BRUTE,
                                                                Set.of(Bag.GOLD,
                                                                       "battle_axe",
                                                                       "leather_armor",
                                                                       "iron_helm",
                                                                       "iron_sword",
                                                                       Bag.HEALTH_POTION,
                                                                       DRAUGHT));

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
            final int count = Drops.roll(kind, random, bag, items);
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
     * Returns the largest count of an item a kind leaves: the gold of its table, two flasks or bones, one thing worn.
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
     * A monster never leaves more than the most items, and leaves each of them at most once.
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
            assertTrue(none, kind.toString());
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
