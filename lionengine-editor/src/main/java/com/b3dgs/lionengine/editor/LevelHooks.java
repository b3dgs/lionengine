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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The hooks a game gives to the level tab of the window (ADR-0445, ADR-0446), reached by
 * {@link EditorRegistry#getLevelHooks()}: the drawings of the game over the view of a level, and the start of its play
 * at a point of a level. None at first. Not thread-safe, as the registry: filled by the launcher, read by the window on
 * the Swing event thread.
 *
 * @since 11.0.0
 */
public final class LevelHooks
{
    /** The drawings of the game over the view of a level, in registration order. */
    private final List<LevelDrawing> drawingList = new ArrayList<>();
    /** The view of the drawings. */
    private final List<LevelDrawing> drawings = Collections.unmodifiableList(drawingList);
    /** The hook starting the game at a point of a level, {@code null} when the game gives none. */
    private PlayFrom playFrom;

    /**
     * Creates the hooks of a registry, empty.
     */
    LevelHooks()
    {
        super();
    }

    /**
     * Adds a drawing of the game over the view of a level (ADR-0445): the window calls the drawings, in the order they
     * were added, each time it paints the view of a level tab, so that a game shows what its objects do (the path of a
     * platform, the reach of a shooter) from its own types. A game that adds none sees the level as the engine draws
     * it.
     *
     * @param drawing The drawing (never {@code null}).
     * @throws IllegalArgumentException If the drawing is {@code null}.
     * @since 11.0.0
     */
    public void addDrawing(LevelDrawing drawing)
    {
        if (drawing == null)
        {
            throw new IllegalArgumentException("Drawing must not be null");
        }
        drawingList.add(drawing);
    }

    /**
     * Returns the drawings of the game over the view of a level.
     *
     * @return The drawings, in the order they were added; unmodifiable, empty when the game gives none.
     * @since 11.0.0
     */
    public List<LevelDrawing> getDrawings()
    {
        return drawings;
    }

    /**
     * Gives the hook that starts the game at a point of a level (ADR-0446): the window offers
     * {@code Game > Play from cursor} on a level tab, which calls it with the level as edited and the cell under the
     * pointer, to test a passage without playing the whole stage. A second call replaces the hook.
     *
     * @param hook The hook of the game (never {@code null}).
     * @throws IllegalArgumentException If the hook is {@code null}.
     * @since 11.0.0
     */
    public void setPlayFrom(PlayFrom hook)
    {
        if (hook == null)
        {
            throw new IllegalArgumentException("Play from must not be null");
        }
        playFrom = hook;
    }

    /**
     * Returns the hook that starts the game at a point of a level.
     *
     * @return The hook given, {@code null} if the launcher gives none: the window then refuses to play from the cursor.
     * @since 11.0.0
     */
    public PlayFrom getPlayFrom()
    {
        return playFrom;
    }
}
