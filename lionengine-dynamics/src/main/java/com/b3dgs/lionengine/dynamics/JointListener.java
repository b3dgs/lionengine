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
package com.b3dgs.lionengine.dynamics;

/**
 * Receives the joints of a {@link DynamicsSystem} removed with one of their bodies (REQ-DYN-004, ADR-0018, ADR-0221,
 * ADR-0236).
 *
 * <p>
 * Registered with {@link DynamicsSystem#addJointListener(JointListener)}, called synchronously on the runtime thread
 * during the flush that removes the {@link RigidBody} of one of the bodies of a joint, or its object, once per joint
 * in the order the joints were created; the listeners in registration order. During the call the joint is already
 * removed ({@link Joint#isRemoved()}) and its other body woken; both objects are still alive. A joint the game removes
 * itself ({@link DynamicsSystem#removeJoint(Joint)}) is not reported.
 * </p>
 *
 * <p>
 * The rules of {@link com.b3dgs.lionengine.ecs.TraitListener} apply: the listener may read the world and change trait
 * data, and may create or remove joints and listeners (a change of the listeners takes effect from the next event);
 * it must not change the structure of the world (create or remove an object, add or remove a trait, flush, update),
 * which throws {@link IllegalStateException}: a listener that needs one keeps the ID and lets a system record the
 * change in the next step. No allocation by the system per event.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface JointListener
{
    /**
     * Called when a joint is removed with one of its bodies.
     *
     * @param joint The joint removed.
     * @param objectId The object whose {@link RigidBody} or whole object is removed: {@link Joint#getObjectA()} or
     *            {@link Joint#getObjectB()}.
     */
    void onRemoved(Joint joint, long objectId);
}
