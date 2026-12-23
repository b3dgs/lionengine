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
 * Rigid-body dynamics, optional (REQ-DYN-001, REQ-DYN-002, REQ-DYN-003, REQ-DYN-004, ADR-0221, ADR-0224, ADR-0227,
 * ADR-0233, ADR-0239).
 *
 * <p>
 * The trait {@link com.b3dgs.lionengine.dynamics.RigidBody}, beside a
 * {@link com.b3dgs.lionengine.traits.Transformable} that holds its center of mass, gives an object a type
 * ({@link com.b3dgs.lionengine.dynamics.BodyType}), a shape (a {@link com.b3dgs.lionengine.physics.Circle} or a
 * {@link com.b3dgs.lionengine.physics.ConvexShape}), a density, an angle, velocities, damping, friction and
 * restitution. The {@link com.b3dgs.lionengine.dynamics.DynamicsSystem} (slot 3500) steps them with the gravity and
 * the solver values of its {@link com.b3dgs.lionengine.dynamics.DynamicsSettings}: integration, broad and narrow
 * phase, sequential impulses with friction, restitution and warm starting, then split position correction; the solid
 * tiles of a {@link com.b3dgs.lionengine.physics.ShapeQuery} are static boxes. The still islands of bodies sleep and
 * cost no solver iteration; triggers report their contacts without response; swept bodies do not cross the static and
 * kinematic bodies and the tiles; the {@link com.b3dgs.lionengine.dynamics.RigidContactListener}s receive the begin
 * and the end of each contact as a {@link com.b3dgs.lionengine.dynamics.RigidContact}. The system joins two bodies
 * with a {@link com.b3dgs.lionengine.dynamics.DistanceJoint} (a rod or a spring), a
 * {@link com.b3dgs.lionengine.dynamics.RevoluteJoint} (a pin, with limits and a motor) or a
 * {@link com.b3dgs.lionengine.dynamics.WeldJoint}, solved with the contacts; a
 * {@link com.b3dgs.lionengine.dynamics.JointListener} hears the joints removed with their bodies.
 * </p>
 *
 * <p>
 * Units: meters, seconds, kilograms, degrees in the public API (radians inside), meters per second, degrees per
 * second, newtons, newton seconds, newton meters, kilograms per square meter. Headless, on {@code core},
 * {@code physics}, {@code ecs} and {@code traits} only; no core module depends on it. Runtime thread only.
 * </p>
 */
package com.b3dgs.lionengine.dynamics;
