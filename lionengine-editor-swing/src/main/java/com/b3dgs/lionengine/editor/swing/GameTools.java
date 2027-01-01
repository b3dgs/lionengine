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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The tools of the game in a level tab ({@link GameTool}, ADR-0631): the one selected, which takes the gestures of the
 * view, and the message of a gesture that failed.
 */
final class GameTools
{
    /** The text before the message of a gesture that failed. */
    static final String FAILED = "Tool failed: ";

    /** The tools, in the order of their toggles. */
    private final List<GameTool> tools = new ArrayList<>();
    /** The tool selected, {@code null} while a tool of the engine is. */
    private GameTool selected;
    /** Shows a message below the view. */
    private Consumer<String> teller = message ->
    {
        // Nowhere to tell before the tab binds it
    };

    /**
     * Creates the tools, none yet.
     */
    GameTools()
    {
        super();
    }

    /**
     * Sets where the messages are shown.
     *
     * @param teller Shows a message below the view.
     */
    void setTeller(Consumer<String> teller)
    {
        this.teller = teller;
    }

    /**
     * Adds a tool.
     *
     * @param tool The tool.
     * @throws IllegalArgumentException If another tool has its name.
     */
    void add(GameTool tool)
    {
        for (final GameTool other : tools)
        {
            if (other.getName().equals(tool.getName()))
            {
                throw new IllegalArgumentException("Two tools of the game have the name " + tool.getName());
            }
        }
        tools.add(tool);
    }

    /**
     * Returns the tools.
     *
     * @return The tools, in the order of their toggles.
     */
    List<GameTool> getTools()
    {
        return List.copyOf(tools);
    }

    /**
     * Returns the tool selected.
     *
     * @return The tool, {@code null} while a tool of the engine is selected.
     */
    GameTool getSelected()
    {
        return selected;
    }

    /**
     * Selects a tool, the former one dropping its gesture.
     *
     * @param tool The tool, {@code null} for none.
     */
    void select(GameTool tool)
    {
        if (tool != selected)
        {
            run(GameTool::cancel);
            selected = tool;
            update();
        }
    }

    /**
     * Tells the tool selected that a file changed.
     */
    void update()
    {
        run(GameTool::update);
    }

    /**
     * Gives a gesture to the tool selected.
     *
     * @param gesture The gesture.
     * @return {@code true} if a tool of the game is selected.
     */
    boolean run(Consumer<GameTool> gesture)
    {
        if (selected != null)
        {
            try
            {
                gesture.accept(selected);
            }
            catch (final IllegalArgumentException
                         | IllegalStateException
                         | IndexOutOfBoundsException
                         | DefinitionException
                         | ResourceException exception)
            {
                teller.accept(FAILED + Problem.describe(exception));
            }
        }
        return selected != null;
    }
}
