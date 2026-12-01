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
 * Outcome of a {@link NetworkInputExample} run.
 *
 * @param localJumps The jumps the local game counted from the device state.
 * @param serverJumps The jumps the server counted from the input of the player.
 * @param localX The position of the local car once the player stopped, in meters, from the raw device values.
 * @param serverX The position of the car on the server at that time, from the quantized input frames.
 * @param clientX The position of the car as the client's last snapshot gave it at that time.
 * @param framesCompared The ticks whose frame the client sent and the server applied.
 * @param framesEqual Those whose applied frame equals the frame sent, the others having arrived late.
 * @param droppedFrames The frames the server dropped because too far ahead.
 * @param homeX The position of the car on the client after the home order.
 * @param orders The home orders the server applied.
 * @since 11.0.0
 */
public record NetworkInputResult(int localJumps,
                                 int serverJumps,
                                 double localX,
                                 double serverX,
                                 double clientX,
                                 int framesCompared,
                                 int framesEqual,
                                 int droppedFrames,
                                 double homeX,
                                 int orders)
{
    // Plain value.
}
