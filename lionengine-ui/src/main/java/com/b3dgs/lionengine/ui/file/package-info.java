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
 * Pages of the interface described by files, which the desktop editor lays out (REQ-UI-010, ADR-0594): a {@link
 * com.b3dgs.lionengine.ui.file.PagesLoader} reads a {@link com.b3dgs.lionengine.ui.file.PagesDefinition}, which creates
 * its {@link com.b3dgs.lionengine.ui.file.Pages} on a {@link com.b3dgs.lionengine.ui.UiScreen} with the {@link
 * com.b3dgs.lionengine.ui.file.PagesContent} of the game. The files hold the widgets, their places and their texts;
 * the look is the theme of the screen and what the widgets do is code. Runtime thread only for the pages and widgets
 * created; a definition is immutable.
 */
package com.b3dgs.lionengine.ui.file;
