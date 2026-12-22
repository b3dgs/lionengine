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
 * Neon Rally, a two-paddle ball game: a menu scene and a match scene sharing one game context, the court seen
 * horizontally or vertically, mouse and keyboard players, a computer opponent, a bitmap font for the menu and the
 * heads-up display, and short sounds (ADR-0104).
 *
 * <p>
 * This package holds the rules, played without a window or a sound: the ball, the paddles, the computer opponent, a
 * match and the settings it reads. The sub-package {@code app} holds what plays them on a machine: the scenes, the
 * drawing, the sounds, the input and the launcher (ADR-0456).
 * </p>
 */
package com.b3dgs.lionengine.showcase.rally;
