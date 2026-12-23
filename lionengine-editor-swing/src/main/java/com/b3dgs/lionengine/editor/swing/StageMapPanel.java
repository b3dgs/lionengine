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

import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;

import com.b3dgs.lionengine.editor.StageMap;
import com.b3dgs.lionengine.editor.WorkspaceChange;
import com.b3dgs.lionengine.editor.WorkspaceListener;

/**
 * The tab of the stage map of the project (REQ-EDIT-015, ADR-0438): the {@link StageMapView} of the map of the
 * workspace and its problems in a list beside it, {@code level: message}. A double click on a box opens the level; on
 * an arrow, the level of the exit with the exit selected ({@link StageMapView#click(int, int, int)}). The map is built
 * again on each change of the workspace but the opening of a document: a level saved, added or removed updates it.
 * Thread: the Swing event thread.
 */
final class StageMapPanel implements WorkspaceListener
{
    /** The title of the tab. */
    static final String TITLE = "Stage map";
    /** The name of the view of the map. */
    static final String NAME_MAP = "stageMap";
    /** The name of the list of the problems. */
    static final String NAME_PROBLEMS = "stageProblems";
    /** The separator of a problem. */
    private static final String SEPARATOR = ": ";

    /**
     * Shows the stage map of the project of a shell in a tab, created when it is not shown, and makes it the follower
     * of the shell.
     *
     * @param shell The shell.
     * @return The tab shown, {@code null} without project.
     */
    static StageMapPanel show(EditorShell shell)
    {
        if (shell.getWorkspace() == null)
        {
            return null;
        }
        StageMapPanel shown = shell.getFollower() instanceof final StageMapPanel panel ? panel : null;
        final DocumentTabs tabs = shell.getTabs();
        if (shown == null || !shown.isShown())
        {
            shown = new StageMapPanel(shell);
            tabs.add(shown.getKey(), TITLE, TITLE, shown.getComponent());
        }
        tabs.select(shown.getKey());
        shell.setFollower(shown);
        return shown;
    }

    /** The shell. */
    private final EditorShell shell;
    /** The view of the map. */
    private final StageMapView view = new StageMapView();
    /** The problems. */
    private final DefaultListModel<String> problems = new DefaultListModel<>();
    /** The content of the tab. */
    private final JSplitPane split;
    /** The key of the tab: a file of the first folder of the project that no data file has. */
    private final File key;
    /** The map shown. */
    private StageMap map;

    /**
     * Creates the tab of the project of a shell.
     *
     * @param shell The shell, with a project.
     */
    StageMapPanel(EditorShell shell)
    {
        super();

        this.shell = shell;
        key = shell.getWorkspace().getFolders().get(0).toPath().resolve(TITLE).toFile();
        view.setName(NAME_MAP);
        view.bind(node -> shell.openFile(node.file()), this::openExit);
        final JList<String> list = new JList<>(problems);
        list.setName(NAME_PROBLEMS);
        split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(view), new JScrollPane(list));
        split.setResizeWeight(1.0);
        refresh();
    }

    /**
     * Builds the map again from the workspace of the shell.
     */
    void refresh()
    {
        map = StageMap.of(shell.getWorkspace());
        view.show(map);
        problems.clear();
        for (final StageMap.Issue issue : map.getProblems())
        {
            problems.addElement(issue.level() + SEPARATOR + issue.message());
        }
    }

    /**
     * Follows a change of the workspace: the map built again while the tab is shown, unless a document was opened.
     *
     * @param change The change.
     * @param file The file changed.
     */
    @Override
    public void notifyWorkspaceChanged(WorkspaceChange change, File file)
    {
        if (change != WorkspaceChange.OPENED && isShown())
        {
            refresh();
        }
    }

    /**
     * Opens the level of an exit, the exit selected in its tab.
     *
     * @param edge The exit.
     */
    void openExit(StageMap.Edge edge)
    {
        final StageMap.Node from = map.getNode(edge.from());
        if (from != null)
        {
            final File file = from.file();
            shell.openFile(file);
            final DocumentTabs tabs = shell.getTabs();
            final LevelTab tab = tabs.contains(file) ? LevelTab.of(tabs.getContent(file)) : null;
            if (tab != null)
            {
                tab.getSides().getTools().getPlaces().selectExit(edge.layer(), edge.index());
            }
        }
    }

    /**
     * Tells whether the tab is shown by the shell.
     *
     * @return {@code true} if its tab is open.
     */
    boolean isShown()
    {
        return shell.getTabs().contains(key) && shell.getTabs().getContent(key) == split;
    }

    /**
     * Returns the key of the tab.
     *
     * @return A file of the first folder of the project that no data file has.
     */
    File getKey()
    {
        return key;
    }

    /**
     * Returns the map shown.
     *
     * @return The map.
     */
    StageMap getMap()
    {
        return map;
    }

    /**
     * Returns the problems listed.
     *
     * @return The problems, {@code level: message}.
     */
    DefaultListModel<String> getProblems()
    {
        return problems;
    }

    /**
     * Returns the view of the map.
     *
     * @return The view.
     */
    StageMapView getView()
    {
        return view;
    }

    /**
     * Returns the content of the tab.
     *
     * @return The split of the map and of the problems.
     */
    JComponent getComponent()
    {
        return split;
    }
}
