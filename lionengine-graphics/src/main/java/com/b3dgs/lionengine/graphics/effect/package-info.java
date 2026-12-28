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
 * Particle effects made of several emitters: an explosion is a flash, sparks and a smoke, started together at a place.
 *
 * <p>
 * A {@link com.b3dgs.lionengine.graphics.effect.ParticleEffectDefinition} says which particles are thrown, when, for
 * how long and where around the place, in code or in a definition file
 * ({@link com.b3dgs.lionengine.graphics.effect.ParticleEffectLoader}); a
 * {@link com.b3dgs.lionengine.graphics.effect.ParticleEffect} plays it at any number of places at once, over one pool
 * by emitter.
 * </p>
 *
 * <p>
 * Over the emitters of the parent package, {@code com.b3dgs.lionengine.graphics}, which does not know this one.
 * </p>
 */
package com.b3dgs.lionengine.graphics.effect;
