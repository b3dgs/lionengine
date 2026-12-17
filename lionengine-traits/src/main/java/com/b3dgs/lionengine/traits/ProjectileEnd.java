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

/**
 * Why a {@link Projectile} ended, reported to the {@link ProjectileListener}s of its {@link ProjectileSystem}
 * (REQ-STD-025, ADR-0428). When several happen in one step, the first of this order is reported.
 *
 * @since 11.0.0
 */
public enum ProjectileEnd
{
    /** It hit an object of its mask: an enter pair of the collision; of several, the lowest ID. */
    HIT_OBJECT,
    /** It touched a solid tile, by the push-out or the sweep of the collision, and the tiles end it. */
    HIT_TILE,
    /** Its {@link Lifetime} ends in the step. */
    EXPIRED
}
