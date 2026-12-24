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
package com.b3dgs.lionengine.showcase.fell;

/**
 * The phases of a match.
 *
 * @since 11.0.0
 */
public enum Phase
{
    /** The introduction of a round: the two soldiers walk in, the inputs are not read. */
    INTRO,
    /** The fight: the clock goes down. */
    FIGHT,
    /** The round is over, won or drawn; the next one follows by itself. */
    ROUND_END,
    /** The match is over, from its last blow; it stays there until another one is started. */
    MATCH_END
}
