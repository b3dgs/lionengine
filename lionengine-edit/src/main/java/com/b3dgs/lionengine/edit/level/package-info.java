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
 * The groups of the gestures on a level document ({@code lionengine.level}), shared by the in-game editor and the
 * desktop editor (ADR-0382, ADR-0478, REQ-EDIT-015): from the root of an edit document at one revision to the group
 * of operations of one gesture, each with the {@code test} of the values it replaces; headless, over the model, the
 * reader and the writer of {@code level}.
 */
package com.b3dgs.lionengine.edit.level;
