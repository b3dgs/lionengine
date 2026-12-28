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
 * Lockstep: every machine runs the whole game from the same inputs, and the session carries only those (REQ-MP-016,
 * ADR-0562). For a game of many units and few players, whose simulation is deterministic; a game of the other kind
 * replicates its world with {@link com.b3dgs.lionengine.multiplayer.ServerWorld}.
 */
package com.b3dgs.lionengine.multiplayer.lockstep;
