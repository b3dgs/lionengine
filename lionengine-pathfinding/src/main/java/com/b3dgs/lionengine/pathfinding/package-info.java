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
 * Headless searches over a rectangular grid of cells given by a passability predicate: the breadth-first distance map
 * (ADR-0141), the cheapest path of an A* search over the costs of the cells, with four or eight moves, to a cell or to
 * an area, in one call or spread over several by a budget of cells (ADR-0230, ADR-0272), and the cost field from
 * several areas with the cells nearest an area (ADR-0278). It owns no grid, map or object model and moves nothing.
 */
package com.b3dgs.lionengine.pathfinding;
