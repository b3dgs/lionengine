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
package com.b3dgs.lionengine.composition.level;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Registry;
import com.b3dgs.lionengine.ecs.ObjectListener;
import com.b3dgs.lionengine.ecs.TraitFactoryRegistry;
import com.b3dgs.lionengine.ecs.TraitListener;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Tests {@link LevelObjects#build(Level)}: the objects of a level created in a world in the order of the level, each
 * object file read once, the values of an object over its file, the {@link Transformable} placed at the position of
 * the object or added, the objects of registry ids created by the kinds of the game, and a refused level creating
 * nothing (REQ-EDIT-008, ADR-0383).
 */
final class LevelObjectsTest
{
    /** A crate without values. */
    private static final String CRATE = "{\"file\": \"objects/crate.json\", \"name\": \"a\", \"x\": 2.5, \"y\": 1.5}";
    /** A crate with a value over its box. */
    private static final String WIDE_CRATE = "{\"file\": \"objects/crate.json\", \"x\": 1.0, \"y\": 0.5,"
                                             + " \"values\": {\"lionengine:collidable\": {\"width\": 3.0}}}";
    /** A ball, whose file has no position. */
    private static final String BALL = "{\"file\": \"objects/ball.json\", \"x\": 3.0, \"y\": 1.25}";
    /** A coin of five points. */
    private static final String COIN = "{\"id\": \"game:coin\", \"x\": 0.5, \"y\": 1.5, \"values\": {\"points\": 5}}";
    /** A coin of the default points. */
    private static final String SMALL_COIN = "{\"id\": \"game:coin\", \"x\": 3.5, \"y\": 0.5}";

    /**
     * Creates the test.
     */
    LevelObjectsTest()
    {
        super();
    }

    /**
     * Asserts the position of an object, its previous position the same.
     *
     * @param game The game.
     * @param id The object.
     * @param x The horizontal position.
     * @param y The vertical position.
     */
    private static void assertPosition(LevelGame game, long id, double x, double y)
    {
        final Transformable transformable = game.getTransformables().get(id);
        assertEquals(x, transformable.getX());
        assertEquals(y, transformable.getY());
        assertEquals(x, transformable.getPreviousX());
        assertEquals(y, transformable.getPreviousY());
    }

    /**
     * The objects of a level are created in its order, alive, each placed at its position; the crates and the ball
     * from their files, the crate with values over its file, the ball given a position, the coins by their kind.
     */
    @Test
    void testBuild()
    {
        final LevelGame game = new LevelGame();
        final Level level = game.read(LevelGame.level(CRATE, COIN, BALL, WIDE_CRATE, SMALL_COIN, CRATE));

        final long[] ids = game.createBuilder().build(level);

        assertEquals(6, ids.length);
        for (final long id : ids)
        {
            assertTrue(game.getWorld().isAlive(id));
            assertTrue(game.getTransformables().has(id));
        }
        assertEquals(6, game.getWorld().getObjectCount());
        assertPosition(game, ids[0], 2.5, 1.5);
        assertEquals(LevelGame.CRATE_WIDTH, game.getTransformables().get(ids[0]).getWidth());
        assertEquals(LevelGame.CRATE_WIDTH, game.getCollidables().get(ids[0]).getWidth());
        assertPosition(game, ids[2], 3.0, 1.25);
        assertEquals(0.0, game.getTransformables().get(ids[2]).getWidth());
        assertPosition(game, ids[3], 1.0, 0.5);
        assertEquals(3.0, game.getCollidables().get(ids[3]).getWidth());
        assertEquals(LevelGame.CRATE_WIDTH, game.getTransformables().get(ids[3]).getWidth());
        assertPosition(game, ids[5], 2.5, 1.5);
        assertEquals(LevelGame.CRATE_WIDTH, game.getCollidables().get(ids[5]).getWidth());
        assertEquals(List.of(Long.valueOf(ids[1]), Long.valueOf(ids[4])), game.getCreated());
        assertEquals(List.of(Integer.valueOf(5), Integer.valueOf(1)), game.getCoins());
        assertEquals(0.5, game.getTransformables().get(ids[1]).getX());
        assertEquals(0.5, game.getTransformables().get(ids[4]).getY());
    }

    /**
     * The listeners of the world see each object of a file at its place in the level when it gets its position, the one
     * of its file or the one added, in the flush that creates it (ADR-0463).
     */
    @Test
    void testPlacedBeforeEvents()
    {
        final LevelGame game = new LevelGame();
        final Level level = game.read(LevelGame.level(CRATE, BALL));
        final int positions = game.getTransformables().getTypeId();
        final List<String> events = new ArrayList<>();
        final World world = game.getWorld();
        world.addObjectListener(new ObjectListener()
        {
            @Override
            public void onCreated(long objectId)
            {
                events.add("created");
            }
        });
        world.addTraitListener(new TraitListener()
        {
            @Override
            public void onTraitAdded(long objectId, int traitTypeId)
            {
                if (traitTypeId == positions)
                {
                    final Transformable transformable = game.getTransformables().get(objectId);
                    events.add(transformable.getX() + " " + transformable.getPreviousY());
                }
            }
        });

        game.createBuilder().build(level);

        assertEquals(List.of("created", "2.5 1.5", "created", "3.0 1.25"), events);
    }

    /**
     * A level built at an offset has each object at its position in the level plus the offset, the coins by their kind
     * and the crates and the ball by their files; an offset that is not finite is refused.
     */
    @Test
    void testBuildOffset()
    {
        final LevelGame game = new LevelGame();
        final Level level = game.read(LevelGame.level(CRATE, COIN, BALL));
        final LevelObjects builder = game.createBuilder();

        final long[] ids = builder.build(level, 10.0, -0.5);

        assertEquals(3, ids.length);
        assertPosition(game, ids[0], 12.5, 1.0);
        assertEquals(10.5, game.getTransformables().get(ids[1]).getX());
        assertEquals(1.0, game.getTransformables().get(ids[1]).getY());
        assertPosition(game, ids[2], 13.0, 0.75);
        assertThrows(IllegalArgumentException.class, () -> builder.build(level, Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class, () -> builder.build(level, 0.0, Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> builder.build(null, 0.0, 0.0));
        assertEquals(3, game.getWorld().getObjectCount());
    }

    /**
     * Each object file is read once by a build, whatever the number of its objects, and again by the next build,
     * which creates new objects.
     */
    @Test
    void testFilesReadOnce()
    {
        final LevelGame game = new LevelGame();
        final Level level = LevelReader.read(LevelGame.json(LevelGame.level(CRATE, BALL, WIDE_CRATE, CRATE, BALL)),
                                             null,
                                             null);
        final LevelObjects builder = game.createBuilder();

        final long[] first = builder.build(level);

        assertEquals(2, game.getProvider().getOpened());
        assertEquals(0, game.getProvider().getUnclosed());

        final long[] second = builder.build(level);

        assertEquals(4, game.getProvider().getOpened());
        assertEquals(10, game.getWorld().getObjectCount());
        assertNotEquals(first[0], second[0]);
    }

    /**
     * A level without objects creates nothing and needs no flush.
     */
    @Test
    void testEmpty()
    {
        final LevelGame game = new LevelGame();
        final Level level = game.read(LevelGame.level());

        assertArrayEquals(new long[0], game.createBuilder().build(level));
        assertEquals(0, game.getWorld().getObjectCount());
    }

    /**
     * A level refused by the builder creates nothing: a value over a trait its file does not name, an unknown kind, a
     * value its kind refuses, an object file that is not valid.
     */
    @Test
    void testRefusedCreatesNothing()
    {
        final LevelGame game = new LevelGame();
        final LevelObjects builder = game.createBuilder();
        final String gravity = "{\"file\": \"objects/crate.json\", \"x\": 1.0, \"y\": 1.0,"
                               + " \"values\": {\"lionengine:gravity\": {\"acceleration\": -1.0}}}";
        final Level notNamed = LevelReader.read(LevelGame.json(LevelGame.level(CRATE, gravity)), null, null);
        final String bat = "{\"id\": \"game:bat\", \"x\": 1.0, \"y\": 1.0}";
        final Level unknown = LevelReader.read(LevelGame.json(LevelGame.level(CRATE, bat)), null, null);
        final Level zero = LevelReader.read(LevelGame.json(LevelGame.level(CRATE,
                                                                           COIN.replace("5", "0"))),
                                            null,
                                            null);
        final Level broken = LevelReader.read(LevelGame.json(LevelGame.level(CRATE,
                                                                             CRATE.replace("crate", "broken"))),
                                              null,
                                              null);

        assertThrows(DefinitionException.class, () -> builder.build(notNamed));
        final DefinitionException error = assertThrows(DefinitionException.class, () -> builder.build(unknown));
        assertTrue(error.getMessage().startsWith(LevelValues.ERROR_UNKNOWN_KIND + "game:bat"), error.getMessage());
        assertEquals("game:bat", error.getId());
        assertThrows(DefinitionException.class, () -> builder.build(zero));
        assertThrows(DefinitionException.class, () -> builder.build(broken));
        game.getWorld().flush();
        assertEquals(0, game.getWorld().getObjectCount());
        assertTrue(game.getCreated().isEmpty());
    }

    /**
     * A kind that creates no object of the world is refused, and the objects created before it are removed by the
     * next flush.
     */
    @Test
    void testKindWithoutObject()
    {
        final LevelGame game = new LevelGame();
        final Level level = game.read(LevelGame.level(CRATE, COIN, "{\"id\": \"game:free\", \"x\": 1.0, \"y\": 1.0}"));
        final LevelObjects builder = game.createBuilder();

        final IllegalStateException error = assertThrows(IllegalStateException.class, () -> builder.build(level));

        assertEquals(LevelObjects.ERROR_NO_OBJECT + LevelGame.FREE, error.getMessage());
        game.getWorld().flush();
        assertEquals(0, game.getWorld().getObjectCount());
        assertEquals(1, game.getCreated().size());
        assertFalse(game.getWorld().isAlive(game.getCreated().get(0).longValue()));
    }

    /**
     * A build during an update of the world is refused by its flush, the objects it created removed by the flush that
     * ends the update.
     */
    @Test
    void testBuildDuringFlush()
    {
        final LevelGame game = new LevelGame();
        final Level level = game.read(LevelGame.level(SMALL_COIN));
        final LevelObjects builder = game.createBuilder();
        final IllegalStateException[] error = new IllegalStateException[1];
        game.getWorld().addSystem(seconds -> error[0] = assertThrows(IllegalStateException.class,
                                                                     () -> builder.build(level)),
                                  0);

        game.getWorld().update(1.0);

        assertNotNull(error[0]);
        assertEquals(1, game.getCreated().size());
        assertEquals(0, game.getWorld().getObjectCount());
    }

    /**
     * The builder refuses a missing argument and a trait registry without an id of {@link Transformable}.
     */
    @Test
    void testRefusedArguments()
    {
        final LevelGame game = new LevelGame();
        final World world = new World();
        final TraitFactoryRegistry boxes = new TraitFactoryRegistry(world);
        boxes.register(Collidable.ID, world.register(Collidable.TYPE), Collidable.FACTORY);
        final Registry<LevelObjectKind> kinds = game.getKinds();
        final Resources resources = game.getResources();
        final TraitFactoryRegistry traits = game.getTraits();
        final LevelObjects builder = game.createBuilder();

        assertThrows(IllegalArgumentException.class, () -> new LevelObjects(null, traits, kinds, world));
        assertThrows(IllegalArgumentException.class, () -> new LevelObjects(resources, null, kinds, world));
        assertThrows(IllegalArgumentException.class, () -> new LevelObjects(resources, traits, null, world));
        assertThrows(IllegalArgumentException.class, () -> new LevelObjects(resources, traits, kinds, null));
        final IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                                                            () -> new LevelObjects(resources,
                                                                                   boxes,
                                                                                   kinds,
                                                                                   world));
        assertEquals(LevelObjects.ERROR_TRANSFORMABLE, error.getMessage());
        assertThrows(IllegalArgumentException.class, () -> builder.build(null));
    }
}
