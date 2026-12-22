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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.RayHit;
import com.b3dgs.lionengine.showcase.hollow.Field;
import com.b3dgs.lionengine.showcase.hollow.Level;
import com.b3dgs.lionengine.showcase.hollow.PropKind;
import com.b3dgs.lionengine.showcase.hollow.ShotPath;
import com.b3dgs.lionengine.showcase.hollow.Tiles;
import com.b3dgs.lionengine.showcase.hollow.Tuning;

/**
 * Tests of the field of the hunt: the cells a walker can enter, the boxes of the trunks and of the barrels, the stop of
 * an arrow, the barrels that break and the fires that burn (REQ-DOC-001, ADR-0188).
 */
final class FieldTest
{
    /** Tolerance of the positions, in meters. */
    private static final double DELTA = 1.0e-9;
    /** Count of boxes the queries can write. */
    private static final int BOXES = 16;
    /** Side of the small areas queried, in meters. */
    private static final double SMALL = 0.1;
    /** Drop of the box of a prop under its cell middle, in meters. */
    private static final double DROP = 0.1;
    /** Side of the area around a point that the walls are queried in, in meters. */
    private static final double POINT = 1.0e-6;
    /** Half of a size. */
    private static final double HALF = 0.5;
    /** Half of the width of the box of a trunk that stops an arrow, in meters. */
    private static final double TRUNK_WIDTH = 0.36;
    /** Half of the height of the box of a trunk that stops an arrow, in meters. */
    private static final double TRUNK_HEIGHT = 0.3;

    /** The assets, which hold the level. */
    private final Assets assets = LevelTest.load();
    /** The level. */
    private final Level level = assets.getLevel();
    /** The props of the level. */
    private final List<Level.Prop> props = level.getProps();
    /** The field. */
    private final Field field = new Field(level);

    /**
     * Creates the test.
     */
    FieldTest()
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
     * Finds the first prop of a kind.
     *
     * @param kind The kind.
     * @return The index of the prop.
     */
    private int find(PropKind kind)
    {
        int found = -1;
        for (int i = 0; i < props.size() && found < 0; i++)
        {
            if (props.get(i).kind() == kind)
            {
                found = i;
            }
        }
        assertTrue(found >= 0, "No " + kind);
        return found;
    }

    /**
     * Creates the boxes that receive the results of a query.
     *
     * @return The boxes.
     */
    private static Box[] boxes()
    {
        final Box[] boxes = new Box[BOXES];
        for (int i = 0; i < BOXES; i++)
        {
            boxes[i] = new Box();
        }
        return boxes;
    }

    /**
     * Counts the solid tiles of the map in an area.
     *
     * @param area The area.
     * @return The count.
     */
    private int tiles(Box area)
    {
        return level.getThings().query(area, boxes());
    }

    /**
     * The field has the size of the level, and tells what the props are.
     */
    @Test
    void testProps()
    {
        assertEquals(level.getWidth(), field.getWidth());
        assertEquals(level.getHeight(), field.getHeight());
        assertEquals(props.size(), field.getCount());
        for (int i = 0; i < props.size(); i++)
        {
            assertEquals(props.get(i).kind(), field.getKind(i));
            assertEquals(props.get(i).x(), field.getX(i), DELTA);
            assertEquals(props.get(i).y(), field.getY(i), DELTA);
            assertFalse(field.isBroken(i) && field.getKind(i) != PropKind.BARREL);
        }
        assertFalse(field.isBroken(find(PropKind.BARREL)));
    }

    /**
     * A cell is open as in the level, but for the cell of a standing barrel, which is closed until it breaks; a cell
     * outside the map is never free.
     */
    @Test
    void testFree()
    {
        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                boolean barrel = false;
                for (final Level.Prop prop : props)
                {
                    barrel |= prop.kind() == PropKind.BARREL && (int) prop.x() == x && (int) prop.y() == y;
                }
                assertEquals(level.isPassable(x, y) && !barrel, field.isPassable(x, y), x + "," + y);
                assertEquals(field.isPassable(x, y), field.isFree(x, y));
            }
        }
        assertTrue(field.isFree((int) level.getStartX(), (int) level.getStartY()));
        assertFalse(field.isFree(-1, 5));
        assertFalse(field.isFree(5, -1));
        assertFalse(field.isFree(level.getWidth(), 5));
        assertFalse(field.isFree(5, level.getHeight()));
    }

    /**
     * A query finds the solid tiles as the map does, adds the trunk of a tree where the area is on it and not beside
     * it in the same cell.
     */
    @Test
    void testTrunk()
    {
        final Level.Prop tree = props.get(find(PropKind.TREE));
        final Box on = new Box(tree.x(), tree.y() - DROP, SMALL, SMALL);
        final Box beside = new Box(tree.x() + 0.4, tree.y() - DROP, SMALL, SMALL);
        final Box[] results = boxes();

        final int base = tiles(on);
        assertEquals(base + 1, field.query(on, results));
        assertEquals(tree.x(), results[base].getX(), DELTA);
        assertEquals(tree.y() - DROP, results[base].getY(), DELTA);
        assertEquals(0.36, results[base].getWidth(), DELTA);
        assertEquals(0.3, results[base].getHeight(), DELTA);
        assertEquals(tiles(beside), field.query(beside, results));
        assertEquals(Math.floor(tree.x()), Math.floor(beside.getX()), DELTA);
    }

    /**
     * A rock, small stones, a bush, a stump, a grave and a cross stop the walkers by their visible base only: a box
     * of the size of the footprint of the tile standing on the foot of its cell, and nothing in the rest of it.
     */
    @Test
    void testFootprints()
    {
        final int[] simple =
        {
            Tiles.STONES, Tiles.BUSH, Tiles.STUMP, Tiles.GRAVE, Tiles.CROSS
        };
        for (final int tile : simple)
        {
            final int[] cell = TilesTest.find(level.getThings(), tile);
            assertNotNull(cell, "No tile " + tile);
            final double width = Tiles.getFootprintWidth(tile);
            final double height = Tiles.getFootprintHeight(tile);
            assertTrue(width < 1.0 && height < 1.0, "Footprint of " + tile);

            final Box base = new Box(cell[0] + HALF, cell[1] + height * HALF, SMALL, SMALL);
            final Box[] results = boxes();
            assertEquals(1, field.query(base, results), "Base of " + tile);
            assertEquals(cell[0] + HALF, results[0].getX(), DELTA);
            assertEquals(cell[1] + height * HALF, results[0].getY(), DELTA);
            assertEquals(width, results[0].getWidth(), DELTA);
            assertEquals(height, results[0].getHeight(), DELTA);

            final Box above = new Box(cell[0] + HALF, cell[1] + height + SMALL, SMALL, SMALL);
            assertEquals(0, field.query(above, boxes()), "Above " + tile);
            final Box side = new Box(cell[0] + (1.0 - width) * 0.25, cell[1] + HALF * height, SMALL, SMALL);
            assertEquals(0, field.query(side, boxes()), "Beside " + tile);
        }
    }

    /**
     * The tiles that are not simple props stop the walkers whole.
     */
    @Test
    void testFootprintWhole()
    {
        assertEquals(1.0, Tiles.getFootprintWidth(Tiles.WALL), DELTA);
        assertEquals(1.0, Tiles.getFootprintHeight(Tiles.WALL), DELTA);
        assertEquals(1.0, Tiles.getFootprintWidth(Tiles.WATER), DELTA);
        assertEquals(1.0, Tiles.getFootprintHeight(Tiles.CLIFF), DELTA);
        assertTrue(Tiles.getFootprintWidth(Tiles.ROCK) < 1.0);
        assertTrue(Tiles.getFootprintHeight(Tiles.ROCK) < 1.0);
    }

    /**
     * A query finds the solid tiles of a wall as the map does, and finds none in open ground.
     */
    @Test
    void testTiles()
    {
        final Box wall = new Box(24.5, 40.5, SMALL, SMALL);
        final Box open = new Box(23.5, 40.5, SMALL, SMALL);

        assertEquals(1, field.query(wall, boxes()));
        assertEquals(0, field.query(open, boxes()));
        assertEquals(0, field.query(new Box(-5.0, -5.0, 1.0, 1.0), boxes()));
    }

    /**
     * A standing barrel has a box of its own, and more boxes than the results hold are counted without being written.
     */
    @Test
    void testBarrelBox()
    {
        final Level.Prop barrel = props.get(find(PropKind.BARREL));
        final Box area = new Box(barrel.x(), barrel.y() - DROP, SMALL, SMALL);
        final Box[] results = boxes();

        final int base = tiles(area);
        assertEquals(base + 1, field.query(area, results));
        assertEquals(barrel.x(), results[base].getX(), DELTA);
        assertEquals(barrel.y() - DROP, results[base].getY(), DELTA);
        assertEquals(0.52, results[base].getWidth(), DELTA);
        assertEquals(0.44, results[base].getHeight(), DELTA);

        final Box[] none = new Box[0];
        assertEquals(base + 1, field.query(area, none));
    }

    /**
     * A query over the whole level finds the boxes of every standing prop and writes none past the results.
     */
    @Test
    void testWholeQuery()
    {
        final Box all = new Box(level.getWidth() / 2.0, level.getHeight() / 2.0, level.getWidth(), level.getHeight());
        int standing = 0;
        for (final Level.Prop prop : props)
        {
            standing += prop.kind().isStanding() ? 1 : 0;
        }

        assertEquals(level.getThings().query(all, boxes()) + standing, field.query(all, boxes()));
    }

    /**
     * An arrow stops outside the map, in a tall tile and in a trunk; it flies over open ground, the cell of a barrel
     * and the water.
     */
    @Test
    void testStops()
    {
        assertTrue(stops(-0.5, 5.0));
        assertTrue(stops(5.0, -0.5));
        assertTrue(stops(level.getWidth() + 0.5, 5.0));
        assertTrue(stops(5.0, level.getHeight() + 0.5));
        assertTrue(stops(24.5, 40.5));
        assertFalse(stops(23.5, 40.5));
        assertFalse(stops(level.getStartX(), level.getStartY()));

        final Level.Prop tree = props.get(find(PropKind.TREE));
        assertTrue(stops(tree.x(), tree.y() - DROP));
        assertTrue(stops(tree.x() + 0.3, tree.y() - DROP));
        assertEquals(tall(tree.x() + 0.4, tree.y() - DROP), stops(tree.x() + 0.4, tree.y() - DROP));
        assertEquals(tall(tree.x(), tree.y() + 0.4), stops(tree.x(), tree.y() + 0.4));

        final Level.Prop barrel = props.get(find(PropKind.BARREL));
        assertEquals(tall(barrel.x(), barrel.y()), stops(barrel.x(), barrel.y()));
    }

    /**
     * Tells whether an arrow stops at a place: a wall of {@link Field#queryWalls(Box, Box[])} overlaps a tiny box
     * around it.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return {@code true} if a wall is there.
     */
    private boolean stops(double x, double y)
    {
        return field.queryWalls(new Box(x, y, POINT, POINT), boxes()) > 0;
    }

    /**
     * The walls are whole cells outside the map and in the tall tiles, and the boxes of the trunks inside their
     * cell; a wall that only touches the area is not found, and the count goes beyond the buffer.
     */
    @Test
    void testQueryWalls()
    {
        final Box[] boxes = boxes();

        assertEquals(1, field.queryWalls(new Box(-0.5, 5.5, SMALL, SMALL), boxes));
        assertEquals(-0.5, boxes[0].getX(), DELTA);
        assertEquals(5.5, boxes[0].getY(), DELTA);
        assertEquals(1.0, boxes[0].getWidth(), DELTA);
        assertEquals(1.0, boxes[0].getHeight(), DELTA);
        assertEquals(4, field.queryWalls(new Box(-1.0, -1.0, 1.5, 1.5), new Box[]
        {
            new Box()
        }));
        final double startX = Math.floor(level.getStartX()) + 0.5;
        final double startY = Math.floor(level.getStartY()) + 0.5;
        assertTrue(field.isFree((int) startX, (int) startY));
        assertEquals(0, field.queryWalls(new Box(startX, startY, 1.0, 1.0), boxes));

        final Level.Prop tree = props.get(find(PropKind.TREE));
        final int row = (int) Math.floor(tree.y());
        final int count = field.queryWalls(new Box(tree.x(), tree.y() - DROP, SMALL, SMALL), boxes);
        assertTrue(count >= 1);
        final Box trunk = boxes[count - 1];
        assertEquals(tree.x(), trunk.getX(), DELTA);
        assertEquals(2.0 * TRUNK_WIDTH, trunk.getWidth(), DELTA);
        assertEquals(Math.max(row, tree.y() - DROP - TRUNK_HEIGHT), trunk.getMinY(), DELTA);
        assertEquals(Math.min(row + 1.0, tree.y() - DROP + TRUNK_HEIGHT), trunk.getMaxY(), DELTA);
    }

    /**
     * A ray meets the first standing barrel on its way as a circle around its foot, the nearer of two, none that it
     * passes beside, and no barrel once it is broken.
     */
    @Test
    void testCastBarrel()
    {
        final int index = find(PropKind.BARREL);
        final Level.Prop barrel = props.get(index);
        final RayHit hit = new RayHit();

        assertEquals(index, field.castBarrel(barrel.x() - 2.0, barrel.y(), 4.0, 0.0, ShotPath.BARREL_REACH, hit));
        assertEquals((2.0 - ShotPath.BARREL_REACH) / 4.0, hit.getFraction(), DELTA);
        assertEquals(-1.0, hit.getNormalX(), DELTA);
        assertEquals(-1, field.castBarrel(barrel.x() - 2.0, barrel.y() + 0.5, 4.0, 0.0, 0.4, hit));
        assertEquals(-1, field.castBarrel(barrel.x() - 2.0, barrel.y(), 1.0, 0.0, 0.4, hit));
        assertEquals(-1, field.castBarrel(-3.0, -3.0, -1.0, 0.0, 0.4, hit));

        assertTrue(field.strike(index, Tuning.BARREL_HEALTH));
        assertEquals(-1, field.castBarrel(barrel.x() - 2.0, barrel.y(), 4.0, 0.0, ShotPath.BARREL_REACH, hit));
    }

    /**
     * Tells whether a place is in a tall tile of the things layer.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return {@code true} if the tile is tall.
     */
    private boolean tall(double x, double y)
    {
        final int column = (int) Math.floor(x);
        final int row = (int) Math.floor(y);
        return !level.getThings().isEmpty(column, row) && Tiles.isTall(level.getThings().get(column, row));
    }

    /**
     * An arrow flies over every water cell of the map, and stops in every tall one.
     */
    @Test
    void testStopsWater()
    {
        int water = 0;
        int walls = 0;
        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                if (!level.getThings().isEmpty(x, y))
                {
                    final int tile = level.getThings().get(x, y);
                    if (TilesTest.isWater(tile))
                    {
                        water++;
                        assertFalse(stops(x + 0.5, y + 0.5));
                    }
                    else if (Tiles.isTall(tile))
                    {
                        walls++;
                        assertTrue(stops(x + 0.5, y + 0.5));
                    }
                }
            }
        }
        assertTrue(walls > 0);
        assertTrue(water > 0);
    }

    /**
     * The nearest standing barrel within reach is found, none when no barrel is that near.
     */
    @Test
    void testGetBarrel()
    {
        final int index = find(PropKind.BARREL);
        final Level.Prop barrel = props.get(index);

        assertEquals(index, field.getBarrel(barrel.x(), barrel.y(), 0.1));
        assertEquals(index, field.getBarrel(barrel.x() + 0.3, barrel.y() - 0.2, Tuning.BARREL_REACH));
        for (int i = 0; i < props.size(); i++)
        {
            if (props.get(i).kind() == PropKind.BARREL)
            {
                assertEquals(i, field.getBarrel(props.get(i).x(), props.get(i).y(), 1.0));
            }
        }
        assertEquals(-1, field.getBarrel(level.getStartX(), level.getStartY(), 0.5));
        assertEquals(-1, field.getBarrel(-3.0, -3.0, 1.0));
    }

    /**
     * Of two barrels in reach, the nearer is found.
     */
    @Test
    void testNearestBarrel()
    {
        for (int i = 0; i < props.size(); i++)
        {
            final Level.Prop first = props.get(i);
            for (int j = i + 1; j < props.size(); j++)
            {
                final Level.Prop second = props.get(j);
                if (first.kind() == PropKind.BARREL && second.kind() == PropKind.BARREL
                    && Math.hypot(first.x() - second.x(), first.y() - second.y()) <= 2.5)
                {
                    assertEquals(i, field.getBarrel(first.x() + 0.1, first.y(), 5.0));
                    assertEquals(j, field.getBarrel(second.x() - 0.1, second.y(), 5.0));
                }
            }
        }
    }

    /**
     * A barrel breaks once the damage of the blows takes its health: its cell opens, it is not found any more and its
     * box is gone; a broken barrel and any other prop take no blow.
     */
    @Test
    void testStrike()
    {
        final int index = find(PropKind.BARREL);
        final Level.Prop barrel = props.get(index);
        final int column = (int) barrel.x();
        final int row = (int) barrel.y();
        final Box area = new Box(barrel.x(), barrel.y() - DROP, SMALL, SMALL);
        final int base = tiles(area);
        assertFalse(field.isFree(column, row));

        assertFalse(field.strike(index, Tuning.BARREL_HEALTH - 1));
        assertFalse(field.isBroken(index));
        assertFalse(field.isFree(column, row));
        assertEquals(index, field.getBarrel(barrel.x(), barrel.y(), 1.0));

        assertTrue(field.strike(index, 1));
        assertTrue(field.isBroken(index));
        assertEquals(level.isPassable(column, row), field.isFree(column, row));
        assertNotEquals(index, field.getBarrel(barrel.x(), barrel.y(), 0.1));
        assertEquals(base, field.query(area, boxes()));
        assertFalse(field.strike(index, Tuning.BARREL_HEALTH));
        assertEquals(props.size(), field.getCount());

        final int tree = find(PropKind.TREE);
        assertFalse(field.strike(tree, Tuning.BARREL_HEALTH));
        assertFalse(field.isBroken(tree));
    }

    /**
     * A strong blow breaks a barrel at once, and two blows that add up break it.
     */
    @Test
    void testStrikeTwice()
    {
        final int index = find(PropKind.BARREL);

        assertFalse(field.strike(index, Tuning.BARREL_HEALTH / 2));
        assertTrue(field.strike(index, Tuning.BARREL_HEALTH));
        assertTrue(field.isBroken(index));
    }

    /**
     * A place burns within the radius of a fire and not beyond; a fire is near within the distance asked.
     */
    @Test
    void testFire()
    {
        final Level.Prop fire = props.get(find(PropKind.FIRE));

        assertTrue(field.burns(fire.x(), fire.y()));
        assertTrue(field.burns(fire.x() + Tuning.FIRE_RADIUS - 0.01, fire.y()));
        assertTrue(field.isFireNear(fire.x() + 3.0, fire.y(), 3.0 + 0.01));
        assertFalse(field.isFireNear(level.getStartX(), level.getStartY(), 0.5));
        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                final double nearest = nearestFire(x + 0.5, y + 0.5);
                assertEquals(nearest <= Tuning.FIRE_RADIUS, field.burns(x + 0.5, y + 0.5), x + "," + y);
                assertEquals(nearest <= Tuning.FIRE_HEARD, field.isFireNear(x + 0.5, y + 0.5, Tuning.FIRE_HEARD));
            }
        }
    }

    /**
     * Measures the distance to the nearest fire of the level.
     *
     * @param x The horizontal coordinate, in meters.
     * @param y The vertical coordinate, in meters.
     * @return The distance, in meters.
     */
    private double nearestFire(double x, double y)
    {
        double nearest = Double.MAX_VALUE;
        for (final Level.Prop prop : props)
        {
            if (prop.kind() == PropKind.FIRE)
            {
                nearest = Math.min(nearest, Math.hypot(prop.x() - x, prop.y() - y));
            }
        }
        return nearest;
    }
}
