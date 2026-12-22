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
package com.b3dgs.lionengine.showcase.meadow.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.ecs.Query;
import com.b3dgs.lionengine.graphics.SpriteSheet;
import com.b3dgs.lionengine.level.LevelObject;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.level.LevelShape;
import com.b3dgs.lionengine.level.LevelWriter;
import com.b3dgs.lionengine.level.ObjectLayer;
import com.b3dgs.lionengine.physics.Box;
import com.b3dgs.lionengine.physics.Slope;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.showcase.meadow.Actors;
import com.b3dgs.lionengine.showcase.meadow.Kind;
import com.b3dgs.lionengine.showcase.meadow.Level;
import com.b3dgs.lionengine.showcase.meadow.LevelKinds;
import com.b3dgs.lionengine.showcase.meadow.Physics;
import com.b3dgs.lionengine.showcase.meadow.Stage;
import com.b3dgs.lionengine.showcase.meadow.StageState;
import com.b3dgs.lionengine.showcase.meadow.Tiles;
import com.b3dgs.lionengine.showcase.meadow.Tuning;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.tilemap.TileOrientation;
import com.b3dgs.lionengine.tilemap.Tileset;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests of the level: its file, its design rules, its tiles, and that it can be played from the start to the den
 * (REQ-DOC-001, REQ-MAP-010, ADR-0133, ADR-0136).
 */
final class LevelTest
{
    /** Step of the game, in seconds. */
    static final double STEP = 1.0 / 60.0;
    /** Column of the foot of the hill, its 45-degree rise. */
    static final int HILL = 27;
    /** Row of the slopes of the hill, over the ground. */
    static final int HILL_ROW = 2;
    /** Widest pit of the design, in tiles. */
    private static final int WIDEST_PIT = 4;
    /** Highest step up of the design, in tiles. */
    private static final int HIGHEST_STEP = 3;
    /** Height of a full jump of the fox, in meters. */
    private static final double JUMP_HEIGHT = Tuning.JUMP_SPEED * Tuning.JUMP_SPEED / (2.0 * -Tuning.GRAVITY);
    /** Free height kept over the fox standing under a bonus block, in tiles. */
    private static final int HEADROOM = 1;
    /** Steps of a full jump press of the bot. */
    private static final int PRESS = 30;
    /** Longest play of the bot, in steps: two minutes. */
    private static final int LONGEST = 7200;
    /** Radius of the track of the loop drawn, the inner edge of its ring, in meters (56 pixels). */
    private static final double LOOP_RADIUS = 1.75;
    /** Flat tiles of ground before and after the picture of the loop. */
    private static final int LOOP_FLAT = 5;
    /** Degrees of a full turn. */
    private static final int FULL_TURN = 360;
    /** First angle of the ring of the loop above the ground, from its bottom, in degrees. */
    private static final int RING_FIRST = 30;
    /** Angle between two checks of the ring of the loop, in degrees. */
    private static final int RING_STEP = 10;
    /** Distance inside the circle of the loop that is empty, in pixels. */
    private static final double RING_HOLE = 3.0;
    /** Depth of the ring of the loop beyond its circle, in pixels. */
    private static final int RING_DEPTH = 7;
    /** Margin of the cells under a box, so that a side on a tile edge does not count the next cell, in meters. */
    private static final double EDGE = 1.0E-9;

    /**
     * Loads the assets of the game, as the game does.
     *
     * @return The assets.
     */
    static Assets load()
    {
        return new Assets(Assets.createResources(), new RecordingBackend().getTextureStore());
    }

    /**
     * Creates a level over a map, with one object layer.
     *
     * @param map The map, giving the size of the level.
     * @param objects The objects of its object layer.
     * @param shapes The shapes of its object layer.
     * @return The level.
     */
    static com.b3dgs.lionengine.level.Level level(TileMap map, List<LevelObject> objects, List<LevelShape> shapes)
    {
        return new com.b3dgs.lionengine.level.Level(map.getWidth(),
                                                    map.getHeight(),
                                                    1.0,
                                                    List.of(new ObjectLayer("objects", objects, shapes)),
                                                    null,
                                                    null);
    }

    /**
     * Reads a level from its document as the game does, the values of its objects checked.
     *
     * @param level The level written in the document.
     * @return The level read.
     */
    static com.b3dgs.lionengine.level.Level read(com.b3dgs.lionengine.level.Level level)
    {
        return LevelReader.read(new JsonReader().read(LevelWriter.write(level), "test"),
                                null,
                                Physics.check(Assets.createResources()));
    }

    /**
     * Returns the kind of a monster of a level.
     *
     * @param monster The monster, as the level places it.
     * @return The kind its values name.
     */
    static Kind kind(LevelObject monster)
    {
        return Kind.of(monster.values().get(LevelKinds.KIND).asString());
    }

    /**
     * Returns the monsters of a level.
     *
     * @param level The level.
     * @return The monsters, in the order of the level.
     */
    private static List<LevelObject> monsters(Level level)
    {
        return level.getObjects().stream().filter(object -> Game.MONSTER.equals(object.id())).toList();
    }

    /** The renderer holding the textures of the assets. */
    private final RecordingBackend backend = new RecordingBackend();
    /** The assets. */
    private final Assets assets = new Assets(Assets.createResources(), backend.getTextureStore());

    /**
     * Creates the test.
     */
    LevelTest()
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
     * The level is 212 by 15 tiles, with its start, its den, coins, bonus blocks, planks and monsters of every kind.
     */
    @Test
    void testFile()
    {
        final Level level = assets.getLevel();
        assertEquals(212, level.getWidth());
        assertEquals(15, level.getHeight());
        assertEquals(3.5, level.getStart().x());
        assertEquals(2.0, level.getStart().y());
        assertEquals(206.5, level.getDen().getCenterX());
        assertEquals(2.0, level.getDen().y());
        final int[] kinds = new int[Kind.values().length];
        for (final LevelObject monster : monsters(level))
        {
            kinds[kind(monster).ordinal()]++;
        }
        for (final int count : kinds)
        {
            assertTrue(count > 0);
        }
        int coins = 0;
        int blocks = 0;
        int planks = 0;
        int hearts = 0;
        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                coins += level.hasCoin(x, y) ? 1 : 0;
                blocks += level.getTile(x, y) == Tiles.BONUS ? 1 : 0;
                planks += level.getTile(x, y) == Tiles.PLANK ? 1 : 0;
                hearts += level.isHeart(x, y) ? 1 : 0;
            }
        }
        assertTrue(coins >= 40);
        assertTrue(blocks >= 8);
        assertTrue(planks > 0);
        assertEquals(2, hearts);
    }

    /**
     * The design rules: no pit wider than {@value #WIDEST_PIT} tiles, no step up of the ground higher than
     * {@value #HIGHEST_STEP} tiles, and every walker standing on solid ground.
     */
    @Test
    void testDesign()
    {
        final Level level = assets.getLevel();
        int pit = 0;
        for (int x = 0; x < level.getWidth(); x++)
        {
            pit = hasGroundUnder(level, x, level.getHeight()) ? 0 : pit + 1;
            final int column = x;
            assertTrue(pit <= WIDEST_PIT, () -> "Pit too wide at " + column);
            if (x > 0 && level.isSolid(x - 1, 0))
            {
                assertTrue(top(level, x) - top(level, x - 1) <= HIGHEST_STEP, "Step too high at " + x);
            }
        }
        for (final LevelObject monster : monsters(level))
        {
            final int x = (int) Math.floor(monster.x());
            final int y = (int) Math.floor(monster.y());
            if (kind(monster).isWalker())
            {
                assertTrue(level.isSolid(x, y - 1), "Walker in the air at " + x);
            }
        }
    }

    /**
     * Returns the top of the ground of a column.
     *
     * @param level The level.
     * @param x The column.
     * @return The row above the last solid tile of the column from the bottom.
     */
    private static int top(Level level, int x)
    {
        int y = 0;
        while (level.isSolid(x, y))
        {
            y++;
        }
        return y;
    }

    /**
     * The tiles of the map join their neighbors: grass on top of the ground, dirt under it, planks with their ends; the
     * tileset gives the collisions; a map changed by a life is restored as designed.
     */
    @Test
    void testTiles()
    {
        final Level level = assets.getLevel();
        final TileMap map = assets.getMap();

        assertEquals(Tiles.GROUND, map.get(3, 1));
        assertEquals(Tiles.GROUND + 4, map.get(3, 0));
        assertEquals(Tiles.GROUND + 2, map.get(35, 1));
        assertEquals(Tiles.GROUND + 1, map.get(38, 1));
        assertEquals(Tiles.PLANK_LEFT, map.get(44, 5));
        assertEquals(Tiles.PLANK, map.get(45, 5));
        assertEquals(Tiles.PLANK_RIGHT, map.get(47, 5));
        assertEquals(Tiles.BONUS, map.get(16, 5));
        assertEquals(Tiles.BRICK, map.get(15, 5));
        assertEquals(Tiles.STONE, map.get(66, 2));
        assertTrue(map.isEmpty(36, 1));
        assertSame(TileCollision.EMPTY, map.getTileset().getCollision(map.get(17, 2)));
        assertSame(TileCollision.ONE_WAY, map.getTileset().getCollision(Tiles.PLANK));
        assertSame(TileCollision.SOLID, map.getTileset().getCollision(Tiles.HIDDEN));
        assertTrue(level.isGround(45, 5));
        assertFalse(level.isSolid(45, 5));
        assertFalse(level.isGround(-1, 0));

        map.set(16, 5, Tiles.USED);
        map.clear(15, 5);
        level.restore();
        assertEquals(Tiles.BONUS, map.get(16, 5));
        assertEquals(Tiles.BRICK, map.get(15, 5));
    }

    /**
     * The hill before the first pit (ADR-0268): a 45-degree rise, a flat top of slopes of full height and a descent
     * of one tile over two, the tiles of a rise placed mirrored, on dirt, a foot tile under each low end (ADR-0298),
     * mirrored as the slope above it. Its slopes answer the slope query of the map, the mirrored ones with their
     * heights swapped; a restored map keeps the orientations as designed.
     */
    @Test
    void testHill()
    {
        final Level level = assets.getLevel();
        final TileMap map = assets.getMap();
        final Tileset tileset = map.getTileset();
        final int[] tiles =
        {
            Tiles.HILL, Tiles.HILL_TOP, Tiles.HILL_TOP, Tiles.HILL_HIGH, Tiles.HILL_LOW
        };
        final int[] under =
        {
            Tiles.HILL_FOOT, Tiles.GROUND + 4, Tiles.GROUND + 4, Tiles.GROUND + 4, Tiles.HILL_LOW_FOOT
        };
        final double[] heights =
        {
            0.0, 1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 0.5, 0.5, 0.0
        };
        final Slope[] slopes = new Slope[tiles.length + 1];
        for (int i = 0; i < slopes.length; i++)
        {
            slopes[i] = new Slope();
        }

        final Box area = new Box(HILL + tiles.length / 2.0, HILL_ROW + 0.5, tiles.length, 1.0);
        final int count = map.querySlopes(area, slopes);

        assertEquals(tiles.length, count);
        for (int i = 0; i < tiles.length; i++)
        {
            final int x = HILL + i;
            assertEquals(tiles[i], map.get(x, HILL_ROW));
            final int orientation = i < 3 ? TileOrientation.NONE : TileOrientation.FLIP_HORIZONTAL;
            assertEquals(orientation, map.getOrientation(x, HILL_ROW));
            assertEquals(under[i], map.get(x, HILL_ROW - 1));
            final int mirrored = i == tiles.length - 1 ? TileOrientation.FLIP_HORIZONTAL : TileOrientation.NONE;
            assertEquals(mirrored, map.getOrientation(x, HILL_ROW - 1));
            assertSame(TileCollision.SOLID, tileset.getCollision(under[i]));
            assertTrue(level.isSolid(x, HILL_ROW - 1));
            assertSame(TileCollision.SLOPE, tileset.getCollision(tiles[i]));
            assertTrue(level.isSlope(x, HILL_ROW));
            assertTrue(level.isGround(x, HILL_ROW));
            assertFalse(level.isSolid(x, HILL_ROW));
            assertEquals(x, slopes[i].getMinX());
            assertEquals(heights[2 * i], slopes[i].getLeft());
            assertEquals(heights[2 * i + 1], slopes[i].getRight());
        }
        assertEquals(HILL_ROW + 0.5, slopes[0].getSurfaceY(HILL + 0.5), 1.0E-12);
        assertEquals(HILL_ROW + 0.75, slopes[3].getSurfaceY(HILL + 3.5), 1.0E-12);
        assertEquals(0.5, tileset.getSlopeLeft(Tiles.HILL_HIGH));
        assertEquals(0.5, tileset.getSlopeRight(Tiles.HILL_LOW));
        assertFalse(level.isSlope(HILL - 1, HILL_ROW));
        assertFalse(level.isSlope(-1, HILL_ROW));

        map.set(HILL + 3, HILL_ROW, Tiles.HILL_HIGH);
        map.set(HILL + 4, HILL_ROW - 1, Tiles.GROUND + 4);
        level.restore();
        assertEquals(TileOrientation.FLIP_HORIZONTAL, map.getOrientation(HILL + 3, HILL_ROW));
        assertEquals(TileOrientation.NONE, map.getOrientation(HILL, HILL_ROW));
        assertEquals(Tiles.HILL_LOW_FOOT, map.get(HILL + 4, HILL_ROW - 1));
        assertEquals(TileOrientation.FLIP_HORIZONTAL, map.getOrientation(HILL + 4, HILL_ROW - 1));
    }

    /**
     * The other hills and ramps (ADR-0311): a ramp of one tile over four rising to a flat top of three tiles and
     * descending by its quarters placed mirrored, a foot tile under each of its first two quarters, mirrored under the
     * descent; a rise of one tile over two onto the plateau of the beetle; a 45-degree descent from the plateau after
     * the high ledges. Each slope cell has the tile, the orientation and the heights given, the cell under it the tile
     * given.
     */
    @Test
    void testSlopes()
    {
        final int flipped = TileOrientation.FLIP_HORIZONTAL;
        final int none = TileOrientation.NONE;
        final int dirt = Tiles.GROUND + 4;
        final int[][] cells =
        {
            {
                5, Tiles.RAMP_1, none, Tiles.RAMP_1_FOOT, none, 0, 25
            },
            {
                6, Tiles.RAMP_2, none, Tiles.RAMP_2_FOOT, none, 25, 50
            },
            {
                7, Tiles.RAMP_3, none, dirt, none, 50, 75
            },
            {
                8, Tiles.RAMP_4, none, dirt, none, 75, 100
            },
            {
                9, Tiles.HILL_TOP, none, dirt, none, 100, 100
            },
            {
                11, Tiles.HILL_TOP, none, dirt, none, 100, 100
            },
            {
                12, Tiles.RAMP_4, flipped, dirt, none, 100, 75
            },
            {
                13, Tiles.RAMP_3, flipped, dirt, none, 75, 50
            },
            {
                14, Tiles.RAMP_2, flipped, Tiles.RAMP_2_FOOT, flipped, 50, 25
            },
            {
                15, Tiles.RAMP_1, flipped, Tiles.RAMP_1_FOOT, flipped, 25, 0
            },
            {
                40, Tiles.HILL_LOW, none, Tiles.HILL_LOW_FOOT, none, 0, 50
            },
            {
                41, Tiles.HILL_HIGH, none, dirt, none, 50, 100
            },
            {
                42, Tiles.HILL_TOP, none, dirt, none, 100, 100
            },
            {
                121, Tiles.HILL_TOP, none, dirt, none, 100, 100
            },
            {
                122, Tiles.HILL, flipped, Tiles.HILL_FOOT, flipped, 100, 0
            }
        };
        final TileMap map = assets.getMap();
        final Slope[] slopes =
        {
            new Slope(), new Slope()
        };
        for (final int[] cell : cells)
        {
            final int x = cell[0];
            final String place = "Column " + x;
            assertEquals(cell[1], map.get(x, HILL_ROW), place);
            assertEquals(cell[2], map.getOrientation(x, HILL_ROW), place);
            assertEquals(cell[3], map.get(x, HILL_ROW - 1), place);
            assertEquals(cell[4], map.getOrientation(x, HILL_ROW - 1), place);
            assertTrue(assets.getLevel().isSolid(x, HILL_ROW - 1), place);
            assertEquals(1, map.querySlopes(new Box(x + 0.5, HILL_ROW + 0.5, 0.5, 0.5), slopes), place);
            assertEquals(cell[5] / 100.0, slopes[0].getLeft(), place);
            assertEquals(cell[6] / 100.0, slopes[0].getRight(), place);
        }
        assertEquals(0.75, map.getTileset().getSlopeLeft(Tiles.RAMP_4));
        assertEquals(0.25, map.getTileset().getSlopeRight(Tiles.RAMP_1));
    }

    /**
     * The level holds one loop before the den, on the flat run left for it (ADR-0311, ADR-0312): its radius is the one
     * of its picture and its floor on the ground; the ground is flat, with no slope and no pit, from
     * {@value #LOOP_FLAT} tiles before its picture to {@value #LOOP_FLAT} tiles after it, for the run-up and the way
     * out; the box of the fox riding it meets no ground tile at any angle, so that nothing but the loop holds it.
     */
    @Test
    void testLoop()
    {
        final Level level = assets.getLevel();
        assertEquals(1, level.getLoops().size());
        final Level.Loop loop = level.getLoops().get(0);
        assertEquals(LOOP_RADIUS, loop.radius());
        final int floor = (int) loop.y();
        assertEquals(floor, loop.y());
        assertTrue(loop.x() + loop.radius() + LOOP_FLAT < level.getDen().getCenterX());
        final int first = (int) Math.floor(loop.x() - loop.radius()) - LOOP_FLAT;
        final int last = (int) Math.floor(loop.x() + loop.radius()) + LOOP_FLAT;
        for (int x = first; x <= last; x++)
        {
            assertTrue(level.isSolid(x, floor - 1) && !level.isGround(x, floor), "Column " + x);
        }
        for (int angle = 0; angle < FULL_TURN; angle++)
        {
            final double radians = Math.toRadians(angle);
            final double distance = loop.radius() - Tuning.HERO_HEIGHT / 2.0;
            final double x = loop.x() + Math.sin(radians) * distance;
            final double y = loop.y() + loop.radius() - Math.cos(radians) * distance;
            assertFalse(meetsGround(level, x, y), "Angle " + angle);
        }
    }

    /**
     * The picture of the loop holds its back and its front, of {@value Assets#LOOP_WIDTH} by
     * {@value Assets#LOOP_HEIGHT} pixels, together a ring on the circle the fox runs on: empty well inside
     * {@value #LOOP_RADIUS} meters, opaque from it to the outer edge of the ring at every angle above the ground.
     */
    @Test
    void testLoopPicture()
    {
        final SpriteSheet sheet = assets.getLoop();
        assertEquals(2, sheet.getCellCount());
        assertEquals(Assets.LOOP_WIDTH, sheet.getCellWidth());
        assertEquals(Assets.LOOP_HEIGHT, sheet.getCellHeight());
        final double radius = LOOP_RADIUS * Assets.CELL;
        for (int angle = RING_FIRST; angle <= FULL_TURN - RING_FIRST; angle += RING_STEP)
        {
            assertFalse(isRing(sheet, angle, radius - RING_HOLE), "Hole at " + angle);
            for (int depth = 0; depth < RING_DEPTH; depth++)
            {
                assertTrue(isRing(sheet, angle, radius + depth), "Ring at " + angle + ", " + depth);
            }
        }
    }

    /**
     * Tells whether the back or the front of the loop is opaque at a point of the picture.
     *
     * @param sheet The picture of the loop.
     * @param angle The angle from the bottom of the ring, counterclockwise, in degrees.
     * @param distance The distance from the center of the ring, in pixels.
     * @return {@code true} if one of the two cells is opaque there.
     */
    private boolean isRing(SpriteSheet sheet, int angle, double distance)
    {
        final int texture = sheet.getImage().getTexture();
        final int[] pixels = backend.getPixels(texture);
        final int width = backend.getTextureWidth(texture);
        final double radians = Math.toRadians(angle);
        final int x = (int) Math.floor(Assets.LOOP_WIDTH / 2.0 + Math.sin(radians) * distance);
        final int y = (int) Math.floor(Assets.LOOP_WIDTH / 2.0 + Math.cos(radians) * distance);
        boolean opaque = false;
        for (int cell = 0; cell < sheet.getCellCount(); cell++)
        {
            final int pixel = pixels[(sheet.getCellY(cell) + y) * width + sheet.getCellX(cell) + x];
            opaque = opaque || pixel >>> 24 == 0xFF;
        }
        return opaque;
    }

    /**
     * Tells whether the box of the fox meets a ground tile.
     *
     * @param level The level.
     * @param x The horizontal center of the box, in meters.
     * @param y The vertical center of the box, in meters.
     * @return {@code true} if a cell the box overlaps holds ground.
     */
    private static boolean meetsGround(Level level, double x, double y)
    {
        final double halfWidth = Tuning.HERO_WIDTH / 2.0;
        final double halfHeight = Tuning.HERO_HEIGHT / 2.0;
        boolean meets = false;
        for (int column = (int) Math.floor(x - halfWidth + EDGE); column <= (int) Math.floor(x + halfWidth - EDGE);
             column++)
        {
            for (int row = (int) Math.floor(y - halfHeight + EDGE); row <= (int) Math.floor(y + halfHeight - EDGE);
                 row++)
            {
                meets = meets || level.isGround(column, row);
            }
        }
        return meets;
    }

    /**
     * Every tile the level places is drawn: its cell of the tileset image has opaque pixels; the hidden tile of a
     * bumping block is drawn empty.
     */
    @Test
    void testDrawn()
    {
        final TileMap map = assets.getMap();
        final SpriteSheet sheet = assets.getTiles();
        final boolean[] placed = new boolean[sheet.getCellCount()];
        for (int y = 0; y < map.getHeight(); y++)
        {
            for (int x = 0; x < map.getWidth(); x++)
            {
                if (map.get(x, y) != TileMap.EMPTY)
                {
                    placed[map.get(x, y)] = true;
                }
            }
        }
        int tiles = 0;
        for (int tile = 0; tile < placed.length; tile++)
        {
            if (placed[tile])
            {
                tiles++;
                assertTrue(countOpaque(sheet, tile) > 0, "Tile " + tile);
            }
        }
        assertEquals(0, countOpaque(sheet, Tiles.HIDDEN));
        assertTrue(placed[Tiles.HILL_FOOT]);
        assertTrue(placed[Tiles.HILL_LOW_FOOT]);
        for (int tile = Tiles.RAMP_1; tile <= Tiles.RAMP_2_FOOT; tile++)
        {
            assertTrue(placed[tile], "Tile " + tile);
        }
        assertTrue(tiles > 20, "Tiles placed: " + tiles);
    }

    /**
     * Counts the opaque pixels of a tile in the tileset image.
     *
     * @param sheet The tiles.
     * @param tile The tile.
     * @return The number of opaque pixels of its cell.
     */
    private int countOpaque(SpriteSheet sheet, int tile)
    {
        final int texture = sheet.getImage().getTexture();
        final int[] pixels = backend.getPixels(texture);
        final int width = backend.getTextureWidth(texture);
        int opaque = 0;
        for (int y = 0; y < sheet.getCellHeight(); y++)
        {
            final int row = (sheet.getCellY(tile) + y) * width + sheet.getCellX(tile);
            for (int x = 0; x < sheet.getCellWidth(); x++)
            {
                opaque += pixels[row + x] >>> 24 == 0xFF ? 1 : 0;
            }
        }
        return opaque;
    }

    /**
     * A level without a start or with two dens is refused by the game, and one with an unknown monster kind when its
     * file is read.
     */
    @Test
    void testRefused()
    {
        final TileMap map = assets.getMap();
        final LevelShape start = new LevelShape("start", LevelShape.Kind.POINT, List.of(1.0, 1.0));
        final LevelShape den = new LevelShape("den", LevelShape.Kind.RECTANGLE, List.of(5.0, 1.0, 2.0, 3.0));
        final byte[] values = "{\"kind\": \"bird\"}".getBytes(StandardCharsets.UTF_8);
        final LevelObject bird = new LevelObject(null,
                                                 Game.MONSTER,
                                                 null,
                                                 3.0,
                                                 1.0,
                                                 new JsonReader().read(values, "bird").asObject());

        final com.b3dgs.lionengine.level.Level noStart = level(map, List.of(), List.of(den));
        final com.b3dgs.lionengine.level.Level twoDens = level(map, List.of(), List.of(start, den, den));
        final com.b3dgs.lionengine.level.Level unknown = level(map, List.of(bird), List.of(start, den));

        final com.b3dgs.lionengine.level.Level empty = level(map, List.of(), List.of(start, den));
        final Resources resources = Assets.createResources();

        assertThrows(IllegalArgumentException.class, () -> new Level(noStart, map, resources));
        assertThrows(IllegalArgumentException.class, () -> new Level(twoDens, map, resources));
        assertThrows(DefinitionException.class, () -> read(unknown));
        assertEquals(0, new Level(read(empty), map, resources).getObjects().size());
    }

    /**
     * Every bonus block can be hit from below with a normal jump: its bottom is at least a tile over the head of the fox
     * standing on the floor below it, at most a jump height over that head, and that floor can be reached from the
     * start by jumps of at most the height of a step of the design.
     */
    @Test
    void testBlocksReachable()
    {
        final Level level = assets.getLevel();
        final boolean[][] reached = reachable(level);
        int blocks = 0;
        for (int y = 0; y < level.getHeight(); y++)
        {
            for (int x = 0; x < level.getWidth(); x++)
            {
                if (level.getTile(x, y) == Tiles.BONUS)
                {
                    blocks++;
                    final int column = x;
                    final int row = y;
                    final double floor = highestReached(level, reached, x, y);
                    assertTrue(floor >= 0.0, () -> "No floor under the block " + column + "," + row);
                    assertTrue(y - floor >= Tuning.HERO_HEIGHT + HEADROOM,
                               () -> "Block " + column + "," + row + " too low over " + floor);
                    assertTrue(y - floor <= Tuning.HERO_HEIGHT + JUMP_HEIGHT,
                               () -> "Block " + column + "," + row + " out of reach over " + floor);
                }
            }
        }
        assertTrue(blocks >= 8);
    }

    /**
     * Searches the floors the fox can stand on: from the start, by walking, falling and jumping up at most
     * {@value #HIGHEST_STEP} tiles over at most {@value #WIDEST_PIT} columns.
     *
     * @param level The level.
     * @return The floors reached, by column and by row of the tile holding the fox.
     */
    private static boolean[][] reachable(Level level)
    {
        final boolean[][] reached = new boolean[level.getWidth()][level.getHeight() + 1];
        final ArrayDeque<int[]> open = new ArrayDeque<>();
        final int startX = (int) Math.floor(level.getStart().x());
        for (int y = level.getHeight() - 1; y >= 0; y--)
        {
            if (isFloor(level, startX, y + 1) && y + 1 <= level.getStart().y())
            {
                reached[startX][y + 1] = true;
                open.add(new int[] {startX, y + 1});
                break;
            }
        }
        while (!open.isEmpty())
        {
            final int[] from = open.poll();
            for (int x = Math.max(0, from[0] - WIDEST_PIT); x <= Math.min(level.getWidth() - 1, from[0] + WIDEST_PIT);
                 x++)
            {
                for (int y = 1; y <= Math.min(level.getHeight(), from[1] + HIGHEST_STEP); y++)
                {
                    if (!reached[x][y] && isFloor(level, x, y))
                    {
                        reached[x][y] = true;
                        open.add(new int[] {x, y});
                    }
                }
            }
        }
        return reached;
    }

    /**
     * Tells whether the fox can stand at a height of a column: ground right under, and two free tiles over.
     *
     * @param level The level.
     * @param x The column.
     * @param height The height of the floor, in tiles.
     * @return {@code true} for a floor.
     */
    private static boolean isFloor(Level level, int x, int height)
    {
        return level.isGround(x, height - 1) && !level.isGround(x, height) && !level.isGround(x, height + 1);
    }

    /**
     * Returns the highest floor reached under a block of its column, with nothing solid between them.
     *
     * @param level The level.
     * @param reached The floors reached.
     * @param x The column of the block.
     * @param y The row of the block.
     * @return The height of the floor, negative if none.
     */
    private static double highestReached(Level level, boolean[][] reached, int x, int y)
    {
        double floor = -1.0;
        for (int h = y - 1; h >= 1; h--)
        {
            if (reached[x][h])
            {
                floor = h;
                break;
            }
            if (level.isGround(x, h - 1))
            {
                break;
            }
        }
        return floor;
    }

    /**
     * The level can be played from the start to the den: a simple player holding right, jumping at the pits, the walls
     * and what stops it, and braking in the air over a landing place, reaches the den in time, the monsters removed.
     */
    @Test
    void testFeasible()
    {
        final Stage stage = new Stage(assets.getLevel());
        stage.start(1, Tuning.MAX_HEALTH);
        final Actors actors = stage.getActors();
        final Query monsters = actors.getMonsterQuery();
        for (int i = 0; i < monsters.getCount(); i++)
        {
            actors.getWorld().remove(monsters.getId(i));
        }
        actors.getWorld().flush();
        int hold = 0;
        boolean jump = false;
        int steps = 0;
        double before = Double.NaN;
        while (stage.getState() != StageState.CLEARED && stage.getState() != StageState.OVER && steps < LONGEST)
        {
            final Transformable fox = actors.getTransformables().get(actors.getHero());
            final boolean grounded = actors.getJumpables().get(actors.getHero()).isGrounded();
            if (hold == 0 && !jump && grounded && shouldJump(stage.getLevel(), fox, before))
            {
                hold = PRESS;
            }
            jump = hold > 0;
            hold = Math.max(0, hold - 1);
            final double fall = actors.getMovables().get(actors.getHero()).getVelocityY();
            before = stage.getState() == StageState.PLAYING ? fox.getX() : Double.NaN;
            stage.update(!grounded && fall < 0.0 && shouldBrake(stage.getLevel(), fox) ? -1 : 1, jump, STEP);
            steps++;
        }
        final double x = actors.getTransformables().get(actors.getHero()).getX();
        assertEquals(StageState.CLEARED, stage.getState(), () -> "Stopped at " + x);
    }

    /**
     * Tells whether the bot jumps: a pit ahead, a wall ahead, or something that stopped it (the crate pushed against
     * a wall).
     *
     * @param level The level.
     * @param fox The fox.
     * @param before Its horizontal position before the last step, {@code NaN} if it was not playing.
     * @return {@code true} to jump.
     */
    private static boolean shouldJump(Level level, Transformable fox, double before)
    {
        final int feet = (int) Math.floor(fox.getY() - fox.getHeight() / 2.0 - 0.01);
        final int ahead = (int) Math.floor(fox.getX() + 0.9);
        final int wall = (int) Math.floor(fox.getX() + 0.6);
        final boolean stopped = Double.compare(fox.getX(), before) == 0;
        return stopped || !hasGroundUnder(level, ahead, feet) || level.isSolid(wall, feet + 1);
    }

    /**
     * Tells whether the bot brakes in the air: ground below it, a pit after it.
     *
     * @param level The level.
     * @param fox The fox.
     * @return {@code true} to brake.
     */
    private static boolean shouldBrake(Level level, Transformable fox)
    {
        final int x = (int) Math.floor(fox.getX());
        final int feet = (int) Math.floor(fox.getY() - fox.getHeight() / 2.0);
        return hasGroundUnder(level, x, feet) && !hasGroundUnder(level, x + 1, feet);
    }

    /**
     * Tells whether a column has ground under a row.
     *
     * @param level The level.
     * @param x The column.
     * @param row The row.
     * @return {@code true} if a solid tile or a plank is at or under the row.
     */
    private static boolean hasGroundUnder(Level level, int x, int row)
    {
        for (int y = Math.min(row, level.getHeight() - 1); y >= 0; y--)
        {
            if (isGround(level, x, y))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * Tells whether a tile holds the fox.
     *
     * @param level The level.
     * @param x The column.
     * @param y The row.
     * @return {@code true} for a solid tile or a plank.
     */
    private static boolean isGround(Level level, int x, int y)
    {
        return level.isGround(x, y);
    }
}
