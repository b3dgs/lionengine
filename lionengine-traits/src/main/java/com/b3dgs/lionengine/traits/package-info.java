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

/**
 * Standard traits and systems, and the steering (REQ-STD-001 to REQ-STD-025, ADR-0011, ADR-0034, ADR-0080 to
 * ADR-0085, ADR-0255, ADR-0426, ADR-0428, ADR-0463).
 *
 * <p>
 * Traits are data only, in world units ({@code double} meters, meters per second, seconds; Y up); systems implement
 * {@link com.b3dgs.lionengine.ecs.SlottedSystem}. A game registers each trait type it uses in its world with the
 * {@code TYPE} constant of the trait, then creates the systems it needs over the world, which read their storages from
 * it, and adds them: {@code world.addSystem(new MovementSystem(world));}. The object definition files name the traits
 * by their {@code ID} constants ({@link com.b3dgs.lionengine.traits.StandardTraits}). The traits and their systems:
 * </p>
 * <ul>
 * <li>{@link com.b3dgs.lionengine.traits.Transformable} (center position, full size, previous position) and
 * {@link com.b3dgs.lionengine.traits.TransformCaptureSystem}, which captures the previous position at the start of the
 * step;</li>
 * <li>{@link com.b3dgs.lionengine.traits.Movable} (velocity, maximum speed) and
 * {@link com.b3dgs.lionengine.traits.MovementSystem} (slot 3000), which clamps the speed and integrates the
 * velocity;</li>
 * <li>{@link com.b3dgs.lionengine.traits.Gravity} (vertical acceleration, terminal velocity) and
 * {@link com.b3dgs.lionengine.traits.GravitySystem} (slot 2000), which accelerates the velocity of a
 * {@link com.b3dgs.lionengine.traits.Movable};</li>
 * <li>{@link com.b3dgs.lionengine.traits.Lifetime} (remaining duration) and
 * {@link com.b3dgs.lionengine.traits.LifetimeSystem} (slot 5000), which removes the object when it expires, at the
 * flush;</li>
 * <li>{@link com.b3dgs.lionengine.traits.Collidable} (box, layer, mask, trigger flag) and
 * {@link com.b3dgs.lionengine.traits.CollisionSystem} (slot 4000), which detects the overlapping pairs, reports their
 * enter and exit events and pushes the movers out of the tiles of a map
 * ({@link com.b3dgs.lionengine.physics.TileShapes}) and of the solid objects, writing the grounded flag of their
 * {@link com.b3dgs.lionengine.traits.Jumpable};</li>
 * <li>{@link com.b3dgs.lionengine.traits.Jumpable} (impulse, grounded flag, jump held flag, coyote time, jump buffer,
 * cut factor) and {@link com.b3dgs.lionengine.traits.JumpSystem} (slot 1000), which applies the impulse with the
 * coyote time and the jump buffer and cuts an early-released jump;</li>
 * <li>{@link com.b3dgs.lionengine.traits.Steerer} (maximum acceleration, wander angle, path index) and the helper
 * {@link com.b3dgs.lionengine.traits.Steering}, which a game system of the decision band (1000 to 2000) uses to seek,
 * flee, arrive, pursue, evade, wander and follow a path, writing the velocity of a
 * {@link com.b3dgs.lionengine.traits.Movable};</li>
 * <li>{@link com.b3dgs.lionengine.traits.Depth} (depth, previous depth, anchor of the picture) and
 * {@link com.b3dgs.lionengine.traits.DepthCaptureSystem}, which captures the previous depth at the start of the step,
 * for a world drawn in depth (REQ-DEPTH-004, ADR-0250): nothing of the engine moves the depth, a game does;</li>
 * <li>{@link com.b3dgs.lionengine.traits.TrackRider} (gravity along the track, grip speed, track ridden, distance,
 * speed) and {@link com.b3dgs.lionengine.traits.TrackSystem} (slot 3100), which catches the riders on the
 * {@link com.b3dgs.lionengine.physics.Track} paths added to it, moves them along with the angle of the ground, loops,
 * walls and ceilings included, and lets them go at the ends or when too slow under a ceiling (REQ-STD-022,
 * ADR-0312);</li>
 * <li>{@link com.b3dgs.lionengine.traits.Hanger} (hands, lines caught, line held) and
 * {@link com.b3dgs.lionengine.traits.HangSystem} (slot 3200), which catches the ropes and the ledges marked on the
 * cells, holds the hangers on them and lets them climb, jump and let go (REQ-STD-024, ADR-0426);</li>
 * <li>{@link com.b3dgs.lionengine.traits.Projectile} (speed, aim, effect) and
 * {@link com.b3dgs.lionengine.traits.ProjectileSystem} (slot 4500), which fires the projectiles and ends each one on
 * the first object or tile it hits or at the end of its life (REQ-STD-025, ADR-0428).</li>
 * </ul>
 *
 * <p>
 * Pipeline: each {@code World.update(stepSeconds)} runs the systems by slot, with the constant step in seconds, then
 * flushes: the capture first, {@code Jump} (1000), {@code Gravity} (2000), {@code Movement} (3000), {@code Track}
 * (3100), {@code Hang} (3200), {@code Collision} (4000), {@code Projectile} (4500) and {@code Lifetime} (5000); game
 * systems take the slots between them (ADR-0034: input and intent below 1000, decisions that set velocities between
 * 1000 and 2000, reactions to collisions between 4000 and 5000, late bookkeeping after 5000). The structural changes
 * recorded during the step (a removal on expiry, an object created by a reaction) are applied by the flush that ends
 * it. The systems depend on no rendering, input, platform or frontend type; no trait depends on a system, and the only
 * dependency between traits, {@code Collidable} on {@code Transformable}, forms no cycle (REQ-STD-008, ADR-0085).
 * </p>
 *
 * <p>
 * Model for game-defined traits (REQ-STD-007): a game writes its own traits and systems the same way, data-only trait
 * classes with a public {@code TYPE} constant and a documented reset state, systems created with the world
 * (and optionally excluded trait types), exposing their query with {@code getQuery()},
 * added at a slot of the game ranges and allocating nothing per step; the recipe is "Recipe: a game-defined trait and
 * system" in {@code docs/game-development-guide.md}, with the example {@code PatrolExample}.
 * </p>
 *
 * <p>
 * Runtime thread only.
 * </p>
 */
package com.b3dgs.lionengine.traits;
