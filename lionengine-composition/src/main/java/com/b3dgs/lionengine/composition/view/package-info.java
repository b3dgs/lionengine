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
 * Views of a frame and the optional ready-made scene drawn through them (ADR-0492): one or several cameras, each with
 * its viewport ({@link com.b3dgs.lionengine.composition.view.Views},
 * {@link com.b3dgs.lionengine.composition.view.View}), the ready layouts of a split screen
 * ({@link com.b3dgs.lionengine.composition.view.SplitLayout}), what a view gives to the renderer of the game
 * ({@link com.b3dgs.lionengine.composition.view.ViewFrame},
 * {@link com.b3dgs.lionengine.composition.view.ViewRenderer}), and the scene that joins a world, its views, its tile
 * maps, its backgrounds and its music ({@link com.b3dgs.lionengine.composition.view.WorldScene}). The parent package
 * does not depend on it, and it uses nothing of its sibling {@code com.b3dgs.lionengine.composition.level}.
 */
package com.b3dgs.lionengine.composition.view;
