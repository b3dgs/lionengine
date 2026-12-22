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

import com.b3dgs.lionengine.ecs.World;

/**
 * Listener of the ends of the projectiles of a {@link ProjectileSystem} (REQ-STD-025, ADR-0428).
 *
 * <p>
 * Called synchronously on the runtime thread, in the step of the system, in ascending ID of the projectiles, at most
 * once per projectile, before the projectile is removed at the flush that ends the step. A listener may create the
 * effect, an object of the game, and must not add or remove listeners of the system while it is called. One abstract
 * method, so a lambda is a listener.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface ProjectileListener
{
    /**
     * Called when a projectile ends.
     *
     * @param projectile The ID of the projectile, removed at the end of the step.
     * @param end Why it ended, not {@code null}.
     * @param x The horizontal position of the projectile at its end, in meters.
     * @param y The vertical position of the projectile at its end, in meters.
     * @param other The object hit for {@link ProjectileEnd#HIT_OBJECT}, else {@link World#NO_OBJECT}.
     * @param effect The id of the effect of the projectile, {@code null} for none.
     */
    void onEnd(long projectile, ProjectileEnd end, double x, double y, long other, String effect);
}
