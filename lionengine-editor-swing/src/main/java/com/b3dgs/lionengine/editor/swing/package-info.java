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
 * The desktop editor on Swing and FlatLaf (ADR-0334, ADR-0363): the window over the {@code Workspace} of the module
 * {@code editor} (the file tree, the tabs of the documents, the problems, the menus and keys, the themes, the editor's
 * own state), the views of the engine (the editor platform, the view component and the timer of the views, ADR-0364,
 * moved here from a sub-package by ADR-0366 so that the tabs can compose them), the inspector components (ADR-0365),
 * the tab of a particle file with its preview and its controls (ADR-0366), the tab of a sprite sheet file with its
 * preview, the overlay of its cells and its controls (ADR-0374), and its launcher,
 * {@link com.b3dgs.lionengine.editor.swing.SwingLauncher}, which runs a command of the command line when given one.
 * Desktop only; holds only the components, the logic staying headless in {@code editor}; no engine module depends on
 * it.
 */
package com.b3dgs.lionengine.editor.swing;
