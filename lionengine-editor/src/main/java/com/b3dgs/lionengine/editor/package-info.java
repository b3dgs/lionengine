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
 * Headless engine editor (ADR-0330, ADR-0334, ADR-0337): the editor registry that the engine and each game fill
 * through their {@link com.b3dgs.lionengine.editor.EditorExtension}, the command line ({@code schema},
 * {@code validate}, {@code apply}, {@code import}) of {@link com.b3dgs.lionengine.editor.EditorLauncher}, and the
 * importers of Tiled maps and LDtk levels ({@link com.b3dgs.lionengine.editor.LevelImporter}). Desktop only; no user
 * interface toolkit; no engine module depends on it.
 */
package com.b3dgs.lionengine.editor;
