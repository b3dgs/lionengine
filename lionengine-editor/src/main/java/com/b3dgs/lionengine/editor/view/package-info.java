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
 * The views of the engine in the desktop editor, headless (desktop-editor.md, "Views of the engine", ADR-0364): the
 * scene a view draws, updated in fixed steps and rendered into a {@code CommandBuffer}, and the loop of a view with its
 * play, pause, one step and time scale. The components of the desktop editor present its frames through the engine's
 * own renderer; this package knows no user interface toolkit.
 */
package com.b3dgs.lionengine.editor.view;
