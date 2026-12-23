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
package com.b3dgs.lionengine.composition.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.camera.Camera;
import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;
import com.b3dgs.lionengine.graphics.ImageCache;
import com.b3dgs.lionengine.graphics.PngWriter;
import com.b3dgs.lionengine.graphics.SheetGrid;
import com.b3dgs.lionengine.graphics.SheetGroup;
import com.b3dgs.lionengine.physics.TileSides;
import com.b3dgs.lionengine.render.CommandBuffer;
import com.b3dgs.lionengine.render.Viewport;
import com.b3dgs.lionengine.resources.FakeResourceProvider;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.testsupport.RecordingBackend;
import com.b3dgs.lionengine.tilemap.TileMap;
import com.b3dgs.lionengine.traits.Collidable;
import com.b3dgs.lionengine.traits.CollisionSystem;
import com.b3dgs.lionengine.traits.Jumpable;
import com.b3dgs.lionengine.traits.Movable;
import com.b3dgs.lionengine.traits.MovementSystem;
import com.b3dgs.lionengine.traits.TransformCaptureSystem;
import com.b3dgs.lionengine.traits.Transformable;

/**
 * Regression test of the map a {@link WorldScene} hands to the collision system: its slopes and its cells solid on some
 * of their sides act on the movers, as its solid and one-way tiles do (REQ-MAP-014, REQ-MAP-021, ADR-0463).
 */
final class WorldSceneTilesTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;
    /** The size of a tile, in pixels. */
    private static final int TILE = 16;
    /** The tiles of the sheet. */
    private static final int TILES = 2;
    /** The size of the map and of the view, in tiles. */
    private static final int SIZE = 10;
    /** The column of the slope, from 0 m at its left to 1 m at its right. */
    private static final int SLOPE_X = 2;
    /** The column of the cell solid on its left side. */
    private static final int SIDED_X = 7;
    /** The side of a mover, in meters. */
    private static final double MOVER = 0.5;
    /** The speed of a mover, in meters per second. */
    private static final double SPEED = 6.0;
    /** Tolerance of a position, in meters. */
    private static final double EPSILON = 1.0E-6;
    /** The image of the tiles. */
    private static final ResourceKey IMAGE = new ResourceKey("tiles.png");
    /** The sheet of the tiles. */
    private static final ResourceKey SHEET = new ResourceKey("tiles");

    /** The world. */
    private final World world = new World();
    /** The positions. */
    private final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
    /** The boxes. */
    private final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
    /** The velocities. */
    private final TraitStorage<Movable> movables = world.register(Movable.TYPE);
    /** The grounded flags. */
    private final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
    /** The sheets. */
    private SheetGroup group;
    /** The map. */
    private TileMap map;

    /**
     * Creates the map: a slope and a sided cell, alone.
     */
    @BeforeEach
    void create()
    {
        final FakeResourceProvider provider = new FakeResourceProvider(false);
        provider.put(IMAGE, PngWriter.rgba(TILE * TILES, TILE, new int[TILE * TILES * TILE]).write());
        group = new SheetGroup(new ImageCache(new Resources(provider), new RecordingBackend()));
        group.add(SHEET, IMAGE, new SheetGrid(TILE, TILE));
        map = new TileMap(group, SHEET, SIZE, SIZE);
        map.getTileset().setSlope(0, 0.0, 1.0);
        map.getTileset().setSides(1, TileSides.LEFT);
        map.set(SLOPE_X, 0, 0);
        map.set(SIDED_X, 0, 1);
    }

    /**
     * Releases the map.
     */
    @AfterEach
    void release()
    {
        map.close();
        group.release();
    }

    /**
     * Creates a mover.
     *
     * @param x The horizontal center, in meters.
     * @param y The vertical center, in meters.
     * @param velocityX The horizontal velocity, in meters per second.
     * @param velocityY The vertical velocity, in meters per second.
     * @return Its ID.
     */
    private long mover(double x, double y, double velocityX, double velocityY)
    {
        final long id = world.create();
        transformables.add(id).place(x, y);
        movables.add(id).setVelocity(velocityX, velocityY);
        collidables.add(id).setSize(MOVER, MOVER);
        jumpables.add(id);
        return id;
    }

    /**
     * A mover falls onto the slope and another walks into the sided cell: both stop on them.
     */
    @Test
    void testSlopeAndSide()
    {
        final CollisionSystem collision = new CollisionSystem(world);
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new MovementSystem(world));
        world.addSystem(collision);
        final long falling = mover(SLOPE_X + 0.5, 2.0, 0.0, -SPEED);
        final long walking = mover(SIDED_X - 1.0, 0.5, SPEED, 0.0);
        world.flush();
        final Camera camera = new Camera(SIZE * TILE, SIZE * TILE, SIZE);
        final WorldScene scene = WorldScene.builder(new CommandBuffer(SIZE * TILE, SIZE * TILE, 1),
                                                    world,
                                                    new Views(List.of(new View(camera, new Viewport(0, 0, SIZE * TILE, SIZE * TILE)))))
                                           .tileMap(map, collision)
                                           .build();

        scene.enter();
        for (int i = 0; i < 1.0 / STEP; i++)
        {
            scene.update(STEP);
        }

        assertEquals(0.5 + MOVER / 2.0, transformables.get(falling).getY(), EPSILON);
        assertEquals(SIDED_X - MOVER / 2.0, transformables.get(walking).getX(), EPSILON);
        scene.exit();
    }
}
