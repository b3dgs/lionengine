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
 * Headless engine editor (ADR-0330, ADR-0334, ADR-0337): the editor registry that a launcher fills with the engine
 * formats, then with the {@link com.b3dgs.lionengine.editor.EditorExtension} of a game; the
 * {@link com.b3dgs.lionengine.editor.Workspace} of a project, with its documents and their journal; the command line of
 * {@link com.b3dgs.lionengine.editor.EditorLauncher} ({@code schema}, {@code validate}, {@code apply}, {@code import},
 * {@code import-picture}, {@code render}, {@code playtest}, {@code serve}); the importers of Tiled maps, LDtk levels
 * ({@link com.b3dgs.lionengine.editor.LevelImporter}) and pictures
 * ({@link com.b3dgs.lionengine.editor.PictureImporter}); the playtest hook of a game
 * ({@link com.b3dgs.lionengine.editor.PlaytestGame}); the server of an agent; the level brush and the stage map.
 * Desktop only; no user interface toolkit but the hidden AWT canvas of {@link
 * com.b3dgs.lionengine.editor.ViewPlatform}; no engine module depends on it.
 */
package com.b3dgs.lionengine.editor;
