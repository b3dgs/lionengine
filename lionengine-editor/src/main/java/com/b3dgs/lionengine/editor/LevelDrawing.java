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
package com.b3dgs.lionengine.editor;

import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelObject;

/**
 * A drawing of the game over the view of a level in the editor (ADR-0445): what the objects of a level do, drawn from
 * the game's own types (the path of a moving platform, the reach of a shooter, the area of a generator), given to the
 * registry by the launcher of the game ({@link EditorRegistry#addLevelDrawing(LevelDrawing)}).
 *
 * <p>
 * The window calls each drawing of the registry, in the order given, every time it paints the view of a level tab,
 * after the engine's frame and the editor's own overlay, while the toggle {@code Game} of the tab is on (on at
 * first). A drawing reads the level and draws with the pen in meters of the level, Y up; it changes nothing and keeps
 * nothing of the pen after it returns. A drawing that throws an {@link IllegalArgumentException}, an
 * {@link IllegalStateException}, an {@link IndexOutOfBoundsException}, a
 * {@link com.b3dgs.lionengine.DefinitionException} or a {@link com.b3dgs.lionengine.resources.ResourceException} (a
 * value of an object its type refuses) is skipped for that paint and its message shown over the view. Swing event
 * thread, headless in a test.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface LevelDrawing
{
    /**
     * Draws over the view of a level.
     *
     * @param level The level as edited, as the view shows it (never {@code null}).
     * @param selected The object selected by the tools of the tab, one of the objects of the level (the same instance,
     *            so it may be compared with {@code ==}), {@code null} if no object is selected.
     * @param pen The pen, in meters of the level, Y up (never {@code null}); valid during the call only.
     * @since 11.0.0
     */
    void draw(Level level, LevelObject selected, LevelPen pen);
}
