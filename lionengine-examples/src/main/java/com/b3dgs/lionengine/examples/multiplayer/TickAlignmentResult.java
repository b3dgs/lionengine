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
package com.b3dgs.lionengine.examples.multiplayer;

/**
 * Outcome of a {@link TickAlignmentExample} run.
 *
 * @param wideLead The input lead the server reported while the target was 10 ticks.
 * @param skipped The updates that ran no world tick after the target was lowered to 0.
 * @param tightLead The input lead the server reported at the end, with the target 0.
 * @param doubles The updates that ran two world ticks.
 * @param jumps The jumps of the client tick.
 * @since 11.0.0
 */
public record TickAlignmentResult(int wideLead, int skipped, int tightLead, int doubles, int jumps)
{
    // Plain value.
}
