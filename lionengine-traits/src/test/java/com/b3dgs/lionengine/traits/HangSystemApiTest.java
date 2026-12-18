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
package com.b3dgs.lionengine.traits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * Tests of the construction, the settings, the listeners and the operations of {@link HangSystem} on a free object
 * (REQ-STD-024, ADR-0426).
 */
final class HangSystemApiTest
{
    /** The kinds. */
    private static final HangKind[] KINDS =
    {
        HangScene.ROPE, HangScene.EDGE
    };

    /**
     * The kinds are copied and read back; the mark query and the shape query are kept; the slot is between the
     * tracks and the collision.
     */
    @Test
    void testSettings()
    {
        final HangKind[] kinds = KINDS.clone();
        final World world = new World();
        final HangSystem system = new HangSystem(world,
                                                 world.register(Transformable.TYPE),
                                                 world.register(Movable.TYPE),
                                                 world.register(Collidable.TYPE),
                                                 world.register(Jumpable.TYPE),
                                                 world.register(Hanger.TYPE),
                                                 kinds);
        kinds[0] = HangScene.EDGE;

        assertEquals(2, system.getKindCount());
        assertSame(HangScene.ROPE, system.getKind(0));
        assertSame(HangScene.EDGE, system.getKind(1));
        assertNull(system.getMarkQuery());
        assertNull(system.getShapeQuery());
        assertEquals(0, system.getQuery().getCount());
        assertTrue(HangSystem.SLOT > TrackSystem.SLOT);
        assertTrue(HangSystem.SLOT < CollisionSystem.SLOT);

        final MarkCells marks = new MarkCells(1, 1);
        final TileGrid tiles = new TileGrid(1, 1);
        system.setMarkQuery(marks);
        system.setShapeQuery(tiles);

        assertSame(marks, system.getMarkQuery());
        assertSame(tiles, system.getShapeQuery());
    }

    /**
     * Kinds that are {@code null}, empty, too many or holding {@code null}, and {@code null} storages, are refused.
     */
    @Test
    void testRefused()
    {
        final World world = new World();
        final TraitStorage<Transformable> transformables = world.register(Transformable.TYPE);
        final TraitStorage<Movable> movables = world.register(Movable.TYPE);
        final TraitStorage<Collidable> collidables = world.register(Collidable.TYPE);
        final TraitStorage<Jumpable> jumpables = world.register(Jumpable.TYPE);
        final TraitStorage<Hanger> hangers = world.register(Hanger.TYPE);
        final HangKind[] empty = new HangKind[0];
        final HangKind[] many = new HangKind[HangSystem.MAX_KINDS + 1];
        Arrays.fill(many, HangScene.ROPE);
        final HangKind[] holes =
        {
            HangScene.ROPE, null
        };

        for (final HangKind[] kinds : List.of(empty, many, holes))
        {
            assertThrows(IllegalArgumentException.class,
                         () -> new HangSystem(world, transformables, movables, collidables, jumpables, hangers, kinds));
        }
        assertThrows(IllegalArgumentException.class,
                     () -> new HangSystem(world, transformables, movables, collidables, jumpables, hangers, null));
        assertThrows(IllegalArgumentException.class,
                     () -> new HangSystem(world, transformables, movables, collidables, null, hangers, KINDS));
        assertThrows(IllegalArgumentException.class,
                     () -> new HangSystem(world, transformables, movables, collidables, jumpables, null, KINDS));
        assertThrows(IllegalArgumentException.class,
                     () -> new HangSystem(null, transformables, movables, collidables, jumpables, hangers, KINDS));
    }

    /**
     * A listener {@code null} or added twice is refused; a removed listener is no longer called, removing it again
     * does nothing.
     */
    @Test
    void testListeners()
    {
        final HangScene scene = new HangScene(20, 14);
        scene.marks.set(5, 5, 4, HangScene.ROPE.marks());
        final List<HangEvent> events = new ArrayList<>();
        final HangListener listener = (id, event, kind, minX, maxX, y) -> events.add(event);
        final HangListener removed = (id, event, kind, minX, maxX, y) -> events.add(null);
        for (int i = 0; i < 9; i++)
        {
            scene.system.addListener((id, event, kind, minX, maxX, y) -> events.add(event));
        }
        scene.system.addListener(listener);
        scene.system.addListener(removed);
        scene.system.removeListener(removed);
        scene.system.removeListener(removed);

        assertThrows(IllegalArgumentException.class, () -> scene.system.addListener(null));
        assertThrows(IllegalArgumentException.class, () -> scene.system.addListener(listener));

        final long id = scene.add(6.5, 7.5);
        scene.stepUntilHanging(id, 240);

        assertEquals(10, events.size());
        assertFalse(events.contains(null));
    }

    /**
     * The operations do nothing on a free object.
     */
    @Test
    void testFree()
    {
        final HangScene scene = new HangScene(20, 14);
        final long id = scene.add(6.5, 7.5);

        assertFalse(scene.system.climb(id));
        assertFalse(scene.system.descend(id));
        assertFalse(scene.system.release(id));
        assertFalse(scene.system.jump(id, 1.0, 1.0));
        assertEquals(HangState.FREE, scene.hanger(id).getState());
        assertEquals(0.0, scene.movables.get(id).getVelocityX());
        assertTrue(scene.events.isEmpty());
    }

    /**
     * A jump velocity that is not finite is refused.
     *
     * @param velocity The velocity.
     */
    @ParameterizedTest
    @ValueSource(doubles =
    {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    })
    void testJumpRefused(double velocity)
    {
        final HangScene scene = new HangScene(20, 14);
        final long id = scene.add(6.5, 7.5);

        assertThrows(IllegalArgumentException.class, () -> scene.system.jump(id, velocity, 0.0));
        assertThrows(IllegalArgumentException.class, () -> scene.system.jump(id, 0.0, velocity));
    }
}
