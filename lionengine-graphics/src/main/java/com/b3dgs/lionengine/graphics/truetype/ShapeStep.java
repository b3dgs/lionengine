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
package com.b3dgs.lionengine.graphics.truetype;

/**
 * A lookup to apply to a text.
 *
 * @param lookup The lookup.
 * @param mask The features it is applied for: only a glyph with one of them is changed.
 * @param overNonJoiners {@code true} to skip a character that forbids to join, {@code false} to stop there.
 * @param overJoiners {@code true} to skip a character that makes join, {@code false} to stop there.
 * @param inSyllable {@code true} to look at one syllable only.
 */
record ShapeStep(ShapeLookup lookup, int mask, boolean overNonJoiners, boolean overJoiners, boolean inSyllable)
{
    /**
     * Returns the same lookup applied for the features of two steps.
     *
     * @param other The other step.
     * @return The step of both.
     */
    ShapeStep merge(ShapeStep other)
    {
        return new ShapeStep(lookup,
                             mask | other.mask,
                             overNonJoiners && other.overNonJoiners,
                             overJoiners && other.overJoiners,
                             inSyllable && other.inSyllable);
    }
}
