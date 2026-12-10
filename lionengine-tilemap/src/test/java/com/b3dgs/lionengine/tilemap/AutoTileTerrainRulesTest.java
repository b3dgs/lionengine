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
package com.b3dgs.lionengine.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Tests of the terrains and the variants of {@link AutoTileRules} and its builder: the terrain of each tile, the
 * joins, the rules of each terrain, the variants, the order of the declarations and every refusal (REQ-MAP-018,
 * ADR-0318).
 */
final class AutoTileTerrainRulesTest
{
    /** First tile of the shapes of the first terrain. */
    private static final int FIRST = 0;
    /** First tile of the shapes of the second terrain. */
    private static final int SECOND = 48;
    /** A tile of no terrain. */
    private static final int LOOSE = 100;

    /**
     * Creates the test.
     */
    AutoTileTerrainRulesTest()
    {
        super();
    }

    /**
     * Creates a builder of two terrains of 48 tiles each, the 47 shapes and a plain tile.
     *
     * @return The builder, the terrains declared, no join, no rule.
     */
    private static AutoTileRules.Builder twoTerrains()
    {
        return new AutoTileRules.Builder().terrain(0, FIRST, FIRST + BlobTiles.SHAPES)
                                          .terrain(1, SECOND, SECOND + BlobTiles.SHAPES);
    }

    /**
     * Each tile has the terrain of its range, the others none; a list without terrains has none.
     */
    @Test
    void testTerrainOfTiles()
    {
        final AutoTileRules rules = twoTerrains().terrain(0, LOOSE + 1, LOOSE + 2).build();

        assertTrue(rules.hasTerrains());
        assertFalse(AutoTileRules.NONE.hasTerrains());
        assertFalse(BlobTiles.createRules().hasTerrains());
        for (int tile = 0; tile <= BlobTiles.SHAPES; tile++)
        {
            assertEquals(0, rules.getTerrain(FIRST + tile));
            assertEquals(1, rules.getTerrain(SECOND + tile));
        }
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(LOOSE));
        assertEquals(0, rules.getTerrain(LOOSE + 2));
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(LOOSE + 3));
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(TileMap.EMPTY));
        assertEquals(AutoTileRules.NO_TERRAIN, BlobTiles.createRules().getTerrain(0));
        assertEquals(0, rules.size());
    }

    /**
     * A terrain joins itself; a join goes one way; undeclared terrains and {@link AutoTileRules#NO_TERRAIN} join
     * nothing.
     */
    @Test
    void testJoins()
    {
        final AutoTileRules apart = twoTerrains().build();
        final AutoTileRules joined = twoTerrains().join(0, 1).build();

        assertTrue(apart.joins(0, 0));
        assertTrue(apart.joins(1, 1));
        assertFalse(apart.joins(0, 1));
        assertFalse(apart.joins(1, 0));
        assertTrue(joined.joins(0, 1));
        assertFalse(joined.joins(1, 0));
        assertFalse(joined.joins(2, 2));
        assertFalse(joined.joins(0, AutoTileRules.NO_TERRAIN));
        assertFalse(joined.joins(AutoTileRules.NO_TERRAIN, 0));
        assertFalse(joined.joins(AutoTileRules.MAX_TERRAINS, 0));
        assertFalse(joined.joins(0, AutoTileRules.MAX_TERRAINS));
    }

    /**
     * Each terrain matches its own rules only; the rules keep their terrain; the match without terrain finds none in a
     * list of terrains.
     */
    @Test
    void testMatchByTerrain()
    {
        final AutoTileRules.Builder builder = twoTerrains();
        BlobTiles.addRules(builder, 0, FIRST);
        BlobTiles.addRules(builder, 1, SECOND);
        final AutoTileRules rules = builder.build();

        assertEquals(BlobTiles.SHAPES * 2, rules.size());
        assertEquals(0, rules.getRuleTerrain(0));
        assertEquals(1, rules.getRuleTerrain(BlobTiles.SHAPES));
        assertEquals(AutoTileRules.NO_TERRAIN, BlobTiles.createRules().getRuleTerrain(0));
        for (int mask = 0; mask <= AutoTileRules.ALL; mask++)
        {
            assertEquals(FIRST + BlobTiles.tile(mask), rules.match(0, mask));
            assertEquals(SECOND + BlobTiles.tile(mask), rules.match(1, mask));
            assertEquals(AutoTileRules.NO_MATCH, rules.match(2, mask));
            assertEquals(AutoTileRules.NO_MATCH, rules.match(mask));
            assertEquals(BlobTiles.tile(mask), BlobTiles.createRules().match(AutoTileRules.NO_TERRAIN, mask));
        }
        assertThrows(IllegalArgumentException.class, () -> rules.match(0, AutoTileRules.ALL + 1));
        assertThrows(IndexOutOfBoundsException.class, () -> rules.getRuleTerrain(BlobTiles.SHAPES * 2));
    }

    /**
     * A variant stands for its tile, any other value for itself, with or without terrains.
     */
    @Test
    void testVariants()
    {
        final AutoTileRules rules = twoTerrains().variant(FIRST + BlobTiles.SHAPES - 1, FIRST + BlobTiles.SHAPES)
                                                 .variant(SECOND, SECOND + 1)
                                                 .build();
        final AutoTileRules filled = new AutoTileRules.Builder().variant(2, LOOSE).build();

        assertEquals(FIRST + BlobTiles.SHAPES - 1, rules.getBaseTile(FIRST + BlobTiles.SHAPES));
        assertEquals(FIRST + BlobTiles.SHAPES - 1, rules.getBaseTile(FIRST + BlobTiles.SHAPES - 1));
        assertEquals(SECOND, rules.getBaseTile(SECOND + 1));
        assertEquals(SECOND + 2, rules.getBaseTile(SECOND + 2));
        assertEquals(TileMap.EMPTY, rules.getBaseTile(TileMap.EMPTY));
        assertEquals(LOOSE * 2, rules.getBaseTile(LOOSE * 2));
        assertEquals(2, filled.getBaseTile(LOOSE));
        assertFalse(filled.hasTerrains());
    }

    /**
     * Terrains and ranges outside their bounds, an empty range and a tile of two terrains are refused, nothing added.
     */
    @Test
    void testRefusedRanges()
    {
        final AutoTileRules.Builder builder = twoTerrains();
        final int last = TileMap.MAX_TILES;

        assertThrows(IllegalArgumentException.class, () -> builder.terrain(-1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> builder.terrain(AutoTileRules.MAX_TERRAINS, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> builder.terrain(2, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> builder.terrain(2, 0, last));
        assertThrows(IllegalArgumentException.class, () -> builder.terrain(2, LOOSE, LOOSE - 1));
        assertThrows(IllegalArgumentException.class, () -> builder.terrain(2, SECOND - 1, SECOND));
        assertThrows(IllegalArgumentException.class, () -> builder.terrain(1, FIRST, FIRST));
        final AutoTileRules rules = builder.terrain(0, LOOSE + 1, LOOSE + 2).build();
        assertEquals(AutoTileRules.NO_TERRAIN, rules.getTerrain(LOOSE));
        assertEquals(0, rules.getTerrain(SECOND - 1));
        assertFalse(rules.joins(2, 2));
    }

    /**
     * A terrain declared after a rule or a variant, and a rule without terrain in a list of terrains, are refused.
     */
    @Test
    void testRefusedOrder()
    {
        final AutoTileRules.Builder filled = new AutoTileRules.Builder().add(0, 0, 0);
        final AutoTileRules.Builder varied = new AutoTileRules.Builder().variant(0, 1);
        final AutoTileRules.Builder terrains = twoTerrains();

        assertThrows(IllegalStateException.class, () -> filled.terrain(0, 0, 1));
        assertThrows(IllegalStateException.class, () -> varied.terrain(0, 0, 1));
        assertThrows(IllegalStateException.class, () -> terrains.add(0, 0, FIRST));
        assertFalse(filled.build().hasTerrains());
        assertFalse(varied.build().hasTerrains());
        assertEquals(0, terrains.build().size());
    }

    /**
     * A rule of an undeclared terrain or of a tile of another terrain, and a join of an undeclared terrain, are
     * refused, nothing added.
     */
    @Test
    void testRefusedRulesAndJoins()
    {
        final AutoTileRules.Builder builder = twoTerrains();

        assertThrows(IllegalArgumentException.class, () -> builder.add(2, 0, 0, FIRST));
        assertThrows(IllegalArgumentException.class, () -> builder.add(-1, 0, 0, FIRST));
        assertThrows(IllegalArgumentException.class, () -> builder.add(0, 0, 0, SECOND));
        assertThrows(IllegalArgumentException.class, () -> builder.add(0, 0, 0, LOOSE));
        assertThrows(IllegalArgumentException.class, () -> builder.add(0, AutoTileRules.ALL + 1, 0, FIRST));
        assertThrows(IllegalArgumentException.class, () -> builder.add(0, 0, -1, FIRST));
        assertThrows(IllegalArgumentException.class, () -> builder.join(0, 2));
        assertThrows(IllegalArgumentException.class, () -> builder.join(2, 0));
        assertThrows(IllegalArgumentException.class, () -> builder.join(0, AutoTileRules.MAX_TERRAINS));
        final AutoTileRules rules = builder.build();
        assertEquals(0, rules.size());
        assertFalse(rules.joins(0, 1));
    }

    /**
     * A variant of itself, of a variant, already a variant, with variants, of another terrain or outside the tiles is
     * refused, nothing added.
     */
    @Test
    void testRefusedVariants()
    {
        final AutoTileRules.Builder builder = twoTerrains().variant(FIRST, FIRST + 1);

        assertThrows(IllegalArgumentException.class, () -> builder.variant(FIRST + 2, FIRST + 2));
        assertThrows(IllegalArgumentException.class, () -> builder.variant(FIRST + 1, FIRST + 2));
        assertThrows(IllegalArgumentException.class, () -> builder.variant(FIRST + 2, FIRST + 1));
        assertThrows(IllegalArgumentException.class, () -> builder.variant(FIRST + 2, FIRST));
        assertThrows(IllegalArgumentException.class, () -> builder.variant(FIRST + 2, SECOND));
        assertThrows(IllegalArgumentException.class, () -> builder.variant(FIRST + 2, LOOSE));
        assertThrows(IllegalArgumentException.class, () -> builder.variant(-1, FIRST + 2));
        assertThrows(IllegalArgumentException.class, () -> builder.variant(FIRST + 2, TileMap.MAX_TILES));
        final AutoTileRules rules = builder.build();
        assertEquals(FIRST + 2, rules.getBaseTile(FIRST + 2));
        assertEquals(FIRST, rules.getBaseTile(FIRST + 1));
    }

    /**
     * The builder goes on after a build: a second list holds the first one's terrains and rules and its own.
     */
    @Test
    void testBuildAgain()
    {
        final AutoTileRules.Builder builder = twoTerrains().add(0, 0, 0, FIRST);
        final AutoTileRules first = builder.build();
        final AutoTileRules second = builder.add(1, 0, 0, SECOND).join(1, 0).build();

        assertEquals(1, first.size());
        assertFalse(first.joins(1, 0));
        assertEquals(2, second.size());
        assertTrue(second.joins(1, 0));
        assertEquals(SECOND, second.match(1, 0));
    }
}
