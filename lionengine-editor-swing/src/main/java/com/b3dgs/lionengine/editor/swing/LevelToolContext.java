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

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * The level tab given to the tools of the game ({@link GameToolContext}).
 */
final class LevelToolContext implements GameToolContext
{
    /**
     * Creates the tools of the game for a tab.
     *
     * @param tab The tab.
     * @param workspace The workspace.
     * @param history The files of the tab, its level first.
     * @param factories What creates the tools, in their order.
     * @return The tools, without those a factory does not give for this level.
     */
    static List<GameTool> createTools(LevelTab tab,
                                      Workspace workspace,
                                      TabHistory history,
                                      List<GameToolFactory> factories)
    {
        final GameToolContext context = new LevelToolContext(tab, workspace, history.getFiles().get(0), history);
        final List<GameTool> tools = new ArrayList<>();
        for (final GameToolFactory factory : factories)
        {
            final GameTool tool = factory.create(context);
            if (tool != null)
            {
                tools.add(tool);
            }
        }
        return tools;
    }

    /** The tab. */
    private final LevelTab tab;
    /** The workspace. */
    private final Workspace workspace;
    /** The file of the level. */
    private final File file;
    /** The files of the tab. */
    private final TabHistory history;

    /**
     * Creates the context of a tab.
     *
     * @param tab The tab.
     * @param workspace The workspace.
     * @param file The file of the level.
     * @param history The files of the tab.
     */
    private LevelToolContext(LevelTab tab, Workspace workspace, File file, TabHistory history)
    {
        super();

        this.tab = tab;
        this.workspace = workspace;
        this.file = file;
        this.history = history;
    }

    @Override
    public Workspace getWorkspace()
    {
        return workspace;
    }

    @Override
    public File getFile()
    {
        return file;
    }

    @Override
    public Level getLevel()
    {
        return tab.getPreview().getLevel();
    }

    @Override
    public int getLayer()
    {
        return tab.getLayers().getLayer();
    }

    @Override
    public long getSeed()
    {
        return tab.getControls().getSeed();
    }

    @Override
    public boolean apply(LevelEdit edit)
    {
        return tab.post(edit);
    }

    @Override
    public boolean apply(File changed, OperationGroup group)
    {
        boolean applied = false;
        if (open(changed) != null)
        {
            try
            {
                workspace.apply(changed, group);
                tell(null);
                applied = true;
            }
            catch (final DefinitionException | ResourceException | IllegalArgumentException exception)
            {
                tell(LevelTab.NOT_APPLIED + Problem.describe(exception));
            }
        }
        return applied;
    }

    @Override
    public EditDocument open(File other)
    {
        EditDocument document = workspace.getDocument(other);
        try
        {
            if (document == null)
            {
                document = workspace.open(other);
            }
            history.add(other);
        }
        catch (final IOException | DefinitionException | ResourceException | IllegalArgumentException exception)
        {
            tell(LevelTab.REFUSED + Problem.describe(exception));
        }
        return document;
    }

    @Override
    public void showProperties(boolean shown)
    {
        tab.getSides().showGameProperties(shown);
    }

    @Override
    public void center(double x, double y)
    {
        tab.getCanvas().getNavigation().moveTo(x, y);
        repaint();
    }

    @Override
    public void tell(String message)
    {
        tab.tell(message);
    }

    @Override
    public void repaint()
    {
        tab.getCanvas().repaint();
    }
}
