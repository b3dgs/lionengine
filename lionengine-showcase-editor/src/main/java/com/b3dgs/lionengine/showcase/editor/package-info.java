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
 * The editor launchers of the showcase games (ADR-0342, REQ-EDIT-012, editor-command-line.md, "Launchers and
 * extensions"): one editor extension per game, which gives the editor the resource root, the actions and the scale of
 * the game (the logical pixels per meter of its camera, object-editors.md, "Data of the game"), and the tile counts of
 * the auto-tiling rules its code gives to a tileset, with a {@code main} that runs the command line of the editor with
 * it.
 */
package com.b3dgs.lionengine.showcase.editor;
