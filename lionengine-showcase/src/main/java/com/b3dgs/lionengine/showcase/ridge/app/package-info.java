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
 * Windfall Ridge as it is played on a machine: the game, its launcher and its scenes. This package only wires: it plays
 * the rules of {@code com.b3dgs.lionengine.showcase.ridge} with what its sub-packages give, one per subject, the stage
 * ({@code stage}), the heads-up display ({@code hud}), the input ({@code input}), the settings
 * ({@code save}), the last match ({@code replay}) and the match between two machines ({@code net}).
 *
 * <p>
 * The sub-packages use the rules, the shared classes of the showcase and the engine only: never each other, which the
 * package rule of the build refuses, and never a class of this package. The classes of this package are the only ones
 * that name them all, and the only ones the package rule leaves out.
 * </p>
 */
package com.b3dgs.lionengine.showcase.ridge.app;
