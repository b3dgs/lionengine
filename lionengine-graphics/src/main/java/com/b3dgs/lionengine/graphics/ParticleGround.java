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
 * What a {@link ParticleDefinition} says of the ground, checked by {@link ParticleDefinitionBuilder} (REQ-PART-006,
 * ADR-0508).
 *
 * @param contact What becomes of a particle that lands.
 * @param bounces The bounces before a particle lands.
 * @param restitution The share of the speed towards the ground given back by a bounce.
 * @param friction The share of the speed along the ground, and of the spin, lost by a bounce.
 */
record ParticleGround(ParticleContact contact, int bounces, double restitution, double friction)
{
    // Checked by the builder.
}
