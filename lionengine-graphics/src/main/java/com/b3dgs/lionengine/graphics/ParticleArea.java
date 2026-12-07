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
 * The area of a particle emitter, around its position, where its new particles appear (REQ-PART-002, ADR-0211).
 *
 * <p>
 * The width and the height of the area are those of the definition, in meters; the area is centered on the position of
 * the emitter.
 * </p>
 *
 * @since 11.0.0
 */
public enum ParticleArea
{
    /** Every particle appears at the position of the emitter; the width and the height are not used. */
    POINT,
    /** A particle appears anywhere in the rectangle of the width and the height, each place as likely. */
    RECTANGLE,
    /**
     * A particle appears anywhere in the ellipse inscribed in the rectangle of the width and the height (a circle when
     * they are equal), each place of its surface as likely.
     */
    CIRCLE;
}
