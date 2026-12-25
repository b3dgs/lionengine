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
     * The kinds are copied and read back; the mark query and the tiles are kept; the slot is between the
     * tracks and the collision.
     */
    @Test
    void testSettings()
    {
        final HangKind[] kinds = KINDS.clone();
        final World world = new World();
        registerTypes(world);
        final HangSystem system = new HangSystem(world, kinds);
        kinds[0] = HangScene.EDGE;

        assertEquals(2, system.getKindCount());
        assertSame(HangScene.ROPE, system.getKind(0));
        assertSame(HangScene.EDGE, system.getKind(1));
        assertNull(system.getMarkQuery());
        assertNull(system.getTiles());
        assertEquals(0, system.getQuery().getCount());
        assertTrue(HangSystem.SLOT > TrackSystem.SLOT);
        assertTrue(HangSystem.SLOT < CollisionSystem.SLOT);

        final MarkCells marks = new MarkCells(1, 1);
        final TileGrid tiles = new TileGrid(1, 1);
        system.setMarkQuery(marks);
        system.setTiles(tiles);

        assertSame(marks, system.getMarkQuery());
        assertSame(tiles, system.getTiles());
    }

    /**
     * Kinds that are {@code null}, empty, too many or holding {@code null}, a {@code null} world and a world without
     * the types needed are refused; {@link Jumpable} is not needed.
     */
    @Test
    void testRefused()
    {
        final World world = new World();
        registerTypes(world);
        final HangKind[] empty = new HangKind[0];
        final HangKind[] many = new HangKind[HangSystem.MAX_KINDS + 1];
        Arrays.fill(many, HangScene.ROPE);
        final HangKind[] holes =
        {
            HangScene.ROPE, null
        };

        for (final HangKind[] kinds : List.of(empty, many, holes))
        {
            assertThrows(IllegalArgumentException.class, () -> new HangSystem(world, kinds));
        }
        assertThrows(IllegalArgumentException.class, () -> new HangSystem(world, null));
        assertThrows(IllegalArgumentException.class, () -> new HangSystem(world, KINDS, null));
        assertThrows(IllegalArgumentException.class, () -> new HangSystem(null, KINDS));
        final World empties = new World();
        assertThrows(IllegalStateException.class, () -> new HangSystem(empties, KINDS));
    }

    /**
     * Registers the types a hang system needs.
     *
     * @param world The world.
     */
    private static void registerTypes(World world)
    {
        world.register(Transformable.TYPE);
        world.register(Movable.TYPE);
        world.register(Collidable.TYPE);
        world.register(Hanger.TYPE);
    }

    /**
     * A listener {@code null} or added twice is refused; a removed listener is no longer called, removing it again
     * is refused.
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
            scene.system.addHangListener((id, event, kind, minX, maxX, y) -> events.add(event));
        }
        scene.system.addHangListener(listener);
        scene.system.addHangListener(removed);
        scene.system.removeHangListener(removed);
        assertThrows(IllegalArgumentException.class, () -> scene.system.removeHangListener(removed));

        assertThrows(IllegalArgumentException.class, () -> scene.system.addHangListener(null));
        assertThrows(IllegalArgumentException.class, () -> scene.system.addHangListener(listener));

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
        assertFalse(scene.system.cancel(id));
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

    /**
     * The usual kinds have their names: a rope is moved along, a ledge is climbed, both at the top of their cells.
     */
    @Test
    void testNamedKinds()
    {
        assertEquals(new HangKind(1, true, false, HangKind.TOP), HangKind.rope(1));
        assertEquals(new HangKind(2, false, true, HangKind.TOP), HangKind.ledge(2));
        assertThrows(IllegalArgumentException.class, () -> HangKind.rope(0));
        assertThrows(IllegalArgumentException.class, () -> HangKind.ledge(0));
    }
}
