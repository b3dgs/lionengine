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
 * The session of the desktop editor attached to a running game in a development build (ADR-0335 decision 4, ADR-0402,
 * REQ-EDIT-005): the protocol over the game messages of {@code network}, the game side over the in-game editor of
 * {@code edit-live} ({@link com.b3dgs.lionengine.edit.session.GameSession}) and the editor side
 * ({@link com.b3dgs.lionengine.edit.session.EditorLink}). A release build links none of it; no engine module depends on
 * it.
 */
package com.b3dgs.lionengine.edit.session;
