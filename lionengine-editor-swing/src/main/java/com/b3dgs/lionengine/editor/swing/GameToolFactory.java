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
package com.b3dgs.lionengine.editor.swing;

/**
 * Creates a tool of the game for a level tab, given to the launcher
 * ({@link SwingLauncher#run(String[], java.util.Map, java.util.List, com.b3dgs.lionengine.editor.EditorExtension...)}).
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface GameToolFactory
{
    /**
     * Creates the tool of a tab, once per level opened, on the Swing event thread.
     *
     * @param context The level tab, which the tool keeps to read the level and to change files (never {@code null}).
     *            Its level is the one shown.
     * @return The tool, {@code null} when the game has none for this level.
     */
    GameTool create(GameToolContext context);
}
