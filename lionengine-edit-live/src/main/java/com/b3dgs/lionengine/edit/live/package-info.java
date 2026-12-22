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
 * The in-game editor (ADR-0330, ADR-0335, ADR-0349, REQ-EDIT-004, REQ-EDIT-005, REQ-EDIT-007): edit documents of a
 * running game changed by groups of operations posted to the inbox of its loop and applied at the start of a turn,
 * never during a step, the live reloaders (particles, object definitions, sprite sheets, backgrounds, waters, levels)
 * that update what the game built from a changed file, the provider of the edited files for what it builds later
 * (ADR-0468), the pause, one step and slow time of the simulation, and the journal of the run kept in the writable
 * storage of the game. The profile of a player: the scope the game declares and the patches kept in the same storage
 * (ADR-0410, ADR-0411). Created by the game only, in the profile it chooses; no engine module depends on it. The groups
 * of the gestures on a level document, shared with the desktop editor (ADR-0382).
 */
package com.b3dgs.lionengine.edit.live;
