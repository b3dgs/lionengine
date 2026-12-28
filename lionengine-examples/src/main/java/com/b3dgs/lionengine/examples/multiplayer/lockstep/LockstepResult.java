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
package com.b3dgs.lionengine.examples.multiplayer.lockstep;

import com.b3dgs.lionengine.input.replay.Replay;

/**
 * What came out of a match.
 *
 * @param steps The steps run by the first player.
 * @param otherSteps The steps run by the second player.
 * @param x The horizontal position of the first unit of the first army for the first player, in meters.
 * @param otherX The same for the second player.
 * @param divergence The first step after which the two worlds differ,
 *            {@link com.b3dgs.lionengine.multiplayer.lockstep.LockstepClient#NO_STEP} if none.
 * @param replay The recording of the second player.
 * @since 11.0.0
 */
public record LockstepResult(int steps, int otherSteps, double x, double otherX, int divergence, Replay replay)
{
    // Nothing more.
}
