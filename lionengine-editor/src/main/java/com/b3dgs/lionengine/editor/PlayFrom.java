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

/**
 * The hook a game gives to be started from a point of a level by the editor (ADR-0446): "play from the cursor", to
 * test a passage without playing the whole stage. Given by the launcher of the game
 * ({@link EditorRegistry#setPlayFrom(PlayFrom)}).
 *
 * <p>
 * The window calls it on the Swing event thread, from the item {@code Game > Play from cursor} (key {@code F5}), with
 * the level of the level tab shown and the cell under the pointer of its view. The game starts its play its own way
 * (a window of its own, a thread of its own) and returns at once; the editor does not wait for the play, stop it or
 * read it. The level and the files it names are read through the resources given, in their state in the editor, so a
 * change not saved is played; nothing is written into the level. A hook that throws an
 * {@link IllegalArgumentException}, an {@link IllegalStateException}, a
 * {@link com.b3dgs.lionengine.DefinitionException} or a {@link com.b3dgs.lionengine.resources.ResourceException} is
 * reported below the view of the level.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface PlayFrom
{
    /**
     * Starts the game at a point of a level.
     *
     * @param start The level, its resources and the point (never {@code null}).
     * @since 11.0.0
     */
    void play(PlayStart start);
}
