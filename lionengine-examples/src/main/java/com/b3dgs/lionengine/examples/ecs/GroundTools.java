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
package com.b3dgs.lionengine.examples.ecs;

import java.util.List;

import com.b3dgs.lionengine.editor.swing.GameToolFactory;
import com.b3dgs.lionengine.editor.swing.ground.DecorationTool;
import com.b3dgs.lionengine.editor.swing.ground.GroundLibrary;
import com.b3dgs.lionengine.editor.swing.ground.GroundMoveTool;
import com.b3dgs.lionengine.editor.swing.ground.GroundTool;

/**
 * The ready tools a game gives to the level tab of its editor to draw its ground (ADR-0638, level-format.md, "Ground,
 * decoration and checkpoint tools").
 *
 * <p>
 * The tools share one {@link GroundLibrary}, which learns the grounds of a tileset from the levels of the project drawn
 * with it. Here every level is a model and an actor stands on the tiles alone; a game with levels that are no models,
 * or with marks that change where an actor stands, says so with the other constructor. A game with checkpoints adds
 * {@link com.b3dgs.lionengine.editor.swing.checkpoint.CheckpointTool}.
 * </p>
 *
 * @since 11.0.0
 */
public final class GroundTools
{
    /**
     * Returns what creates the tools, in the order of their toggles.
     *
     * @return The ground brush, the decorations and the move of both.
     */
    public static List<GameToolFactory> create()
    {
        final GroundLibrary grounds = new GroundLibrary();
        return List.of(context -> new GroundTool(context, grounds),
                       context -> new DecorationTool(context, grounds),
                       context -> new GroundMoveTool(context, grounds));
    }

    /**
     * Private constructor.
     */
    private GroundTools()
    {
        super();
    }
}
