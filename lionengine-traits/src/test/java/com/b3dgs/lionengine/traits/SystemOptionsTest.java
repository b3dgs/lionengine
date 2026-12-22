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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.b3dgs.lionengine.ecs.TraitStorage;
import com.b3dgs.lionengine.ecs.World;

/**
 * Tests of what {@link HangSystem} and {@link ProjectileSystem} share with the other standard systems: the excluded
 * trait types, the optional traits a world does not have, and the listeners removed by a callback (REQ-STD-011,
 * ADR-0463).
 */
final class SystemOptionsTest
{
    /** The step, in seconds. */
    private static final double STEP = 1.0 / 60.0;

    /**
     * Adds the traits of a projectile flying right to a new object.
     *
     * @param world The world, its types registered.
     * @return The object, pending.
     */
    private static long shot(World world)
    {
        final long id = world.create();
        world.getStorage(Transformable.TYPE).add(id).place(0.0, 0.0);
        world.getStorage(Movable.TYPE).add(id);
        world.getStorage(Projectile.TYPE).add(id).setSpeed(1.0);
        return id;
    }

    /**
     * Creates a world with the types a projectile needs.
     *
     * @return The world.
     */
    private static World createProjectiles()
    {
        final World world = new World();
        world.register(Transformable.TYPE);
        world.register(Movable.TYPE);
        world.register(Projectile.TYPE);
        return world;
    }

    /**
     * Creates a world with the types a hanger needs.
     *
     * @return The world.
     */
    private static World createHangers()
    {
        final World world = new World();
        world.register(Transformable.TYPE);
        world.register(Movable.TYPE);
        world.register(Collidable.TYPE);
        world.register(Hanger.TYPE);
        return world;
    }

    /**
     * In a world without {@link Gravity} nor {@link Lifetime}, a projectile is fired straight, aimed or not, and ends
     * by a hit only.
     */
    @Test
    void testProjectileWithoutOptions()
    {
        final World world = createProjectiles();
        final ProjectileSystem system = new ProjectileSystem(world);
        world.addSystem(system);
        final long id = shot(world);
        world.flush();
        world.getStorage(Projectile.TYPE).get(id).setAimed(true);

        system.aim(id, 3.0, 4.0);
        world.update(STEP);

        assertEquals(ProjectileSystem.SLOT, system.getSlot());
        assertEquals(0.6, world.getStorage(Movable.TYPE).get(id).getVelocityX(), 1.0E-12);
        assertTrue(world.isAlive(id));

        system.onSolidContact(id, id + 1L, MoverSide.RIGHT);
        world.update(STEP);

        assertFalse(world.isAlive(id));
    }

    /**
     * A projectile that has an excluded trait is not ended by the system.
     */
    @Test
    void testProjectileExcluded()
    {
        final World world = createProjectiles();
        final TraitStorage<Lifetime> lifetimes = world.register(Lifetime.TYPE);
        final TraitStorage<Object> proxies = world.register(new MarkerType());
        final ProjectileSystem system = new ProjectileSystem(world, new TraitStorage<?>[]
        {
            proxies
        });
        world.addSystem(system);
        final long local = shot(world);
        final long proxy = shot(world);
        lifetimes.add(local).setDuration(STEP);
        lifetimes.add(proxy).setDuration(STEP);
        proxies.add(proxy);
        world.flush();

        world.update(STEP);

        assertFalse(world.isAlive(local));
        assertTrue(world.isAlive(proxy));
        assertThrows(IllegalArgumentException.class, () -> new ProjectileSystem(null));
        assertThrows(IllegalArgumentException.class, () -> new ProjectileSystem(world, null));
        final World empty = new World();
        assertThrows(IllegalStateException.class, () -> new ProjectileSystem(empty));
    }

    /**
     * A hanger that has an excluded trait catches nothing; without {@link Jumpable} in the world, a hanger catches a
     * line and does not climb down.
     */
    @Test
    void testHangerExcludedWithoutJumpable()
    {
        final World world = createHangers();
        final TraitStorage<Object> proxies = world.register(new MarkerType());
        final HangKind[] kinds =
        {
            HangScene.LINE
        };
        final HangSystem system = new HangSystem(world, kinds, new TraitStorage<?>[]
        {
            proxies
        });
        final MarkCells marks = new MarkCells(4, 4);
        marks.set(0, 0, 4, HangScene.LINE.marks());
        system.setMarkQuery(marks);
        world.addSystem(new TransformCaptureSystem(world));
        world.addSystem(new MovementSystem(world));
        world.addSystem(system);
        final long[] ids = new long[2];
        for (int i = 0; i < ids.length; i++)
        {
            ids[i] = world.create();
            world.getStorage(Transformable.TYPE).add(ids[i]).place(1.5, 0.52);
            world.getStorage(Movable.TYPE).add(ids[i]).setVelocity(0.0, -3.0);
            world.getStorage(Collidable.TYPE).add(ids[i]).setSize(0.5, 1.0);
            world.getStorage(Hanger.TYPE).add(ids[i]);
        }
        proxies.add(ids[1]);
        world.flush();

        assertFalse(system.descend(ids[0]));
        world.update(STEP);

        final TraitStorage<Hanger> hangers = world.getStorage(Hanger.TYPE);
        assertEquals(HangSystem.SLOT, system.getSlot());
        assertSame(HangState.HANGING, hangers.get(ids[0]).getState());
        assertSame(HangState.FREE, hangers.get(ids[1]).getState());
    }

    /**
     * A listener of the hang events that removes itself does not make the next one miss the event.
     */
    @Test
    void testHangListenerRemovedByCallback()
    {
        final HangScene scene = new HangScene(20, 14);
        scene.marks.set(5, 5, 4, HangScene.ROPE.marks());
        final List<String> calls = new ArrayList<>();
        final HangListener[] once = new HangListener[1];
        once[0] = (id, event, kind, minX, maxX, y) ->
        {
            calls.add("once");
            scene.system.removeHangListener(once[0]);
        };
        scene.system.addHangListener(once[0]);
        scene.system.addHangListener((id, event, kind, minX, maxX, y) -> calls.add("always"));
        final long id = scene.add(6.5, 7.5);
        scene.stepUntilHanging(id, 240);

        assertTrue(scene.system.release(id));

        assertEquals(List.of("once", "always", "always"), calls);
    }

    /**
     * A listener of the ends that removes itself does not make the next one miss the end.
     */
    @Test
    void testProjectileListenerRemovedByCallback()
    {
        final ProjectileScene scene = new ProjectileScene();
        final List<String> calls = new ArrayList<>();
        final ProjectileListener[] once = new ProjectileListener[1];
        once[0] = (id, end, x, y, other, effect) ->
        {
            calls.add("once");
            scene.system.removeProjectileListener(once[0]);
        };
        scene.system.addProjectileListener(once[0]);
        scene.system.addProjectileListener((id, end, x, y, other, effect) -> calls.add("always"));
        for (int i = 0; i < 2; i++)
        {
            scene.system.fire(scene.shot(39.0, 1.0 + i, 600.0), 1.0, 0.0);
        }

        scene.step(1);

        assertEquals(List.of("once", "always", "always"), calls);
    }
}
