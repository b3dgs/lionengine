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
 * How a particle chooses the frames it shows, among the frames from the first to the last of its definition
 * (REQ-PART-003, ADR-0209).
 *
 * @since 11.0.0
 */
public enum ParticleFrames
{
    /** Each particle draws one of the frames at random when it appears and keeps it for its whole life. */
    RANDOM,
    /**
     * Each particle shows the frames in order over its life, each for the same share of it, the last one at the end.
     */
    LIFE;
}
