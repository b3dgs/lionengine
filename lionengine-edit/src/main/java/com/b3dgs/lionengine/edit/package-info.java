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
 * Edit documents over the definition files of the engine (ADR-0330, ADR-0332, REQ-EDIT-007): JSON Pointers
 * (RFC 6901), JSON Patch operations (RFC 6902) applied by groups, checked by the engine reader of their format,
 * undone and redone, kept in a journal that replays on other copies of the documents (ADR-0345), and the canonical
 * bytes the {@code JsonWriter} of {@code core} writes; headless, with no object model and no rendering.
 */
package com.b3dgs.lionengine.edit;
