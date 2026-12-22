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
 * Copper Coast, an arcade road racer drawn line by line: a copper roadster drives a coast road in one run of three
 * stretches, the seaside in the afternoon, a canyon at sunset and a harbor at night, against a clock that each
 * checkpoint winds back. The road is one small top-down texture shown through a line table, a source row, a start and
 * a step per screen row, which gives it its perspective, its bends, its hills and its forward motion; the clouds are a
 * ceiling in perspective, the far scenery repeats behind them, and the roadside objects and the traffic are sprites
 * scaled by their distance. The engine note follows the speed through the pitch of a sound emitter; the menu, the
 * display and the sounds share the helpers of the showcase (ADR-0455).
 *
 * <p>
 * This package holds the rules, played without a window or a sound: the course and its roadside, the traffic, the
 * pilot and a race. The sub-package {@code app} holds what plays them on a machine: the scenes, the drawing, the
 * sounds, the input and the launcher (ADR-0456).
 * </p>
 */
package com.b3dgs.lionengine.showcase.coast;
