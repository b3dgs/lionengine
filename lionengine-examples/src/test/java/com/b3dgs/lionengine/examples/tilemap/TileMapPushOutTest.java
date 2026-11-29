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
package com.b3dgs.lionengine.examples.tilemap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.ecs.WorldConfig;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.memory.MemoryProvider;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileCollision;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Gravity;
import com.b3dgs.lionengine.traits.GravitySystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Integration of the tile map with the standard traits: the {@link CollisionSystem} pushes an object out of the solid
 * tiles of a real {@link TileMap} given as its shape query, and follows its changes and its placement (REQ-MAP-008,
 * REQ-MAP-002, REQ-STD-010, ADR-0083, ADR-0090).
 *
 * <p>
 * The map has the geometry of the stand-in {@code Ground} of the landing example: 8 by 4 tiles of 1 m at the origin,
 * a rock floor on the bottom row (top at 1 m) and a rock wall of two tiles on column 6 (left side at 6 m). A hero of
 * 0.5 m falls from 3 m under a gravity of -10 m/s&sup2; at 60 steps per second, as in the landing example.
 * </p>
 */
final class TileMapPushOutTest
{
    /** Key of the tileset image: 2 tiles of 1 pixel. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles/rock.png");
    /** Id of the tileset sheet. */
    private static final ResourceKey TILES = new ResourceKey("tiles/rock");
    /** The rock tile, solid. */
    private static final int ROCK = 0;
    /** The grass tile, empty in collision. */
    private static final int GRASS = 1;
    /** Width of the map in tiles. */
    private static final int WIDTH = 8;
    /** Height of the map in tiles. */
    private static final int HEIGHT = 4;
    /** Column of the wall. */
    private static final int WALL = 6;
    /** Step duration, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** Size of the hero, in meters. */
    private static final double SIZE = 0.5;
    /** Start of the hero, in meters. */
    private static final double START_X = 1.5;
    /** Start of the hero, in meters. */
    private static final double START_Y = 3.0;
    /** Step of the landing on the floor from the start. */
    private static final int LANDING_STEP = 36;

    /** The scene's handle on the sheet group. */
    private SheetGroup group;
    /** The map. */
    private TileMap map;
    /** The world. */
    private World world;
    /** The transformables. */
    private TraitStorage<Transformable> transformables;
    /** The movables. */
    private TraitStorage<Movable> movables;
    /** The jumpables. */
    private TraitStorage<Jumpable> jumpables;
    /** The hero. */
    private long hero;

    /**
     * Creates the test.
     */
    TileMapPushOutTest()
    {
        super();
    }

    /**
     * Builds the map, its floor and wall, and a world whose collision system has the map as its shape query.
     *
     * @throws IOException If the image cannot be written.
     */
    @BeforeEach
    void prepare() throws IOException
    {
        final MemoryProvider memory = new MemoryProvider();
        try (OutputStream output = memory.openWrite(IMAGE))
        {
            output.write(PngWriter.rgba(2, 1, new int[2]).write());
        }
        group = new SheetGroup(new ImageCache(new Resources(memory), new RecordingBackend()));
        group.add(TILES, IMAGE, new SheetGrid(1, 1));
        map = new TileMap(group, TILES, WIDTH, HEIGHT);
        map.getTileset().setCollision(ROCK, TileCollision.SOLID);
        for (int tx = 0; tx < WIDTH; tx++)
        {
            map.set(tx, 0, ROCK);
        }
        map.set(WALL, 1, ROCK);
        map.set(WALL, 2, ROCK);

        world = new World(new WorldConfig(1, 1));
        transformables = world.register(Transformable.TYPE);
        movables = world.register(Movable.TYPE);
        final TraitStorage<Gravity> gravities = world.register(Gravity.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        jumpables = world.register(Jumpable.TYPE);
        hero = world.create();
        final Transformable transformable = transformables.add(hero);
        transformable.setPosition(START_X, START_Y);
        transformable.setPreviousPosition(START_X, START_Y);
        transformable.setSize(SIZE, SIZE);
        movables.add(hero);
        final Gravity gravity = gravities.add(hero);
        gravity.setAcceleration(-10.0);
        gravity.setTerminalVelocity(10.0);
        collidables.add(hero).setSize(SIZE, SIZE);
        jumpables.add(hero);
        world.addSystem(new TransformCaptureSystem(world, transformables), TransformCaptureSystem.SLOT);
        world.addSystem(new GravitySystem(world, movables, gravities), GravitySystem.SLOT);
        world.addSystem(new MovementSystem(world, transformables, movables), MovementSystem.SLOT);
        world.addSystem(new CollisionSystem(world, transformables, collidables, movables, jumpables, map),
                        CollisionSystem.SLOT);
        world.flush();
    }

    /**
     * Closes the map and releases the group.
     */
    @AfterEach
    void close()
    {
        map.close();
        group.release();
    }

    /**
     * Plays steps.
     *
     * @param steps The number of steps.
     */
    private void play(int steps)
    {
        for (int i = 0; i < steps; i++)
        {
            world.update(STEP);
        }
    }

    /**
     * Returns the hero.
     *
     * @return The transformable of the hero.
     */
    private Transformable hero()
    {
        return transformables.get(hero);
    }

    /**
     * Tells whether the hero is grounded.
     *
     * @return {@code true} if grounded.
     */
    private boolean isGrounded()
    {
        return jumpables.get(hero).isGrounded();
    }

    /**
     * The hero falls onto the rock floor at the step of the landing example, its box exactly on the floor, grounded,
     * and stays there.
     */
    @Test
    void testLanding()
    {
        play(LANDING_STEP - 1);
        assertFalse(isGrounded());
        assertTrue(hero().getY() > 1.0 + SIZE / 2.0);

        play(1);
        assertTrue(isGrounded());
        assertEquals(1.0 + SIZE / 2.0, hero().getY());
        assertEquals(0.0, movables.get(hero).getVelocityY());

        play(60);
        assertTrue(isGrounded());
        assertEquals(1.0 + SIZE / 2.0, hero().getY());
        assertEquals(START_X, hero().getX());
    }

    /**
     * Walking right, the hero crosses the seams of the floor tiles and is stopped by the wall, its box touching it.
     */
    @Test
    void testWall()
    {
        movables.get(hero).setVelocity(2.0, 0.0);

        play(240);

        assertEquals(WALL - SIZE / 2.0, hero().getX());
        assertEquals(1.0 + SIZE / 2.0, hero().getY());
        assertEquals(0.0, movables.get(hero).getVelocityX());
        assertTrue(isGrounded());
    }

    /**
     * Once the floor tile under the hero is destroyed, the next step finds no floor: the hero falls through the hole
     * and out of the map, which has no solid cell outside.
     */
    @Test
    void testDestroyed()
    {
        play(LANDING_STEP);
        assertTrue(isGrounded());

        map.destroy(1, 0);
        play(1);
        assertFalse(isGrounded());
        assertTrue(hero().getY() < 1.0 + SIZE / 2.0);

        play(60);
        assertFalse(isGrounded());
        assertTrue(hero().getY() < -1.0, () -> "Height " + hero().getY());
    }

    /**
     * A tile empty in collision does not block: the hero falls through a grass floor; set solid, it lands on it.
     */
    @Test
    void testEmptyCollision()
    {
        map.set(1, 0, GRASS);
        play(LANDING_STEP + 1);
        assertFalse(isGrounded());

        hero().setPosition(START_X, START_Y);
        hero().setPreviousPosition(START_X, START_Y);
        movables.get(hero).setVelocity(0.0, 0.0);
        map.getTileset().setCollision(GRASS, TileCollision.SOLID);
        play(LANDING_STEP);
        assertTrue(isGrounded());
        assertEquals(1.0 + SIZE / 2.0, hero().getY());
    }

    /**
     * The placement moves the floor: with the origin 2 m lower, the hero lands with its box on the floor top at
     * -1 m.
     */
    @Test
    void testPlacement()
    {
        map.setPlacement(0.0, -2.0, 1.0);

        play(120);

        assertTrue(isGrounded());
        assertEquals(-1.0 + SIZE / 2.0, hero().getY());
    }
}
