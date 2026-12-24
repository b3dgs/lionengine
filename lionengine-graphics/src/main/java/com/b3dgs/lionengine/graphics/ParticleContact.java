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
package com.b3dgs.lionengine.graphics;

/**
 * What becomes of a particle that lands on the ground of its emitter, once its bounces are used
 * ({@link ParticleEmitter#setGround(double)}, REQ-PART-006, ADR-0508).
 *
 * @since 11.0.0
 */
public enum ParticleContact
{
    /** The particle is removed by the update in which it lands. */
    DIE,
    /** The particle stays where it landed, without moving nor turning, until the end of its life. */
    STAY;
}
