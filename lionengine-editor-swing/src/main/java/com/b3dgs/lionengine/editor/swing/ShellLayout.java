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

import java.awt.CardLayout;
import java.awt.Color;
import java.io.File;
import java.util.List;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.UIManager;

import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.Workspace;

/**
 * The parts of the window under its tool bar (desktop-editor.md, "The window", ADR-0630): the project panel on the
 * left, the tabs of the documents in the middle, or the welcome page while none is open, the problems under them and
 * the status bar at the bottom. The dividers and the panels shown are kept in the editor's state.
 */
final class ShellLayout
{
    /** The card of the tabs. */
    private static final String CARD_TABS = "tabs";
    /** The least height kept for the tabs and for the problems, in pixels. */
    private static final int MINIMUM = 120;
    /** The height of the problems when the divider kept does not fit, in pixels. */
    private static final int PROBLEMS_HEIGHT = 200;

    /** The editor's state. */
    private final EditorState state;
    /** The project panel. */
    private final ProjectPanel project;
    /** The problems. */
    private final ProblemsPanel problems;
    /** The status bar. */
    private final StatusBar status;
    /** The welcome page. */
    private final WelcomePage welcome = new WelcomePage();
    /** The cards of the tabs and the welcome page. */
    private final CardLayout cards = new CardLayout();
    /** The tabs or the welcome page. */
    private final JPanel documents = new JPanel(cards);
    /** The split of the tabs and the problems. */
    private final JSplitPane center;
    /** The split of the project panel and the center. */
    private final JSplitPane content;
    /** The panel of every part. */
    private final JPanel panel;

    /**
     * Creates the parts, without a project.
     *
     * @param state The editor's state.
     * @param thumbnails The pictures of the files.
     * @param tabs The tabs.
     * @param game The state of the attachment to a game.
     * @param opener Opens a file.
     * @param problemsToggle Shows or hides the problems.
     */
    ShellLayout(EditorState state,
                Thumbnails thumbnails,
                JComponent tabs,
                JComponent game,
                Consumer<File> opener,
                Runnable problemsToggle)
    {
        super();
        this.state = state;
        project = new ProjectPanel(state, thumbnails, opener).bind();
        problems = new ProblemsPanel(opener);
        status = new StatusBar(game, problemsToggle);
        documents.add(welcome.getComponent(), WelcomePage.NAME);
        documents.add(tabs, CARD_TABS);
        center = new JSplitPane(JSplitPane.VERTICAL_SPLIT, documents, problems.getComponent());
        center.setResizeWeight(1.0);
        center.setBorder(BorderFactory.createEmptyBorder());
        content = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, project.getComponent(), center);
        content.setBorder(BorderFactory.createEmptyBorder());
        final Color line = UIManager.getColor("Component.borderColor");
        final JComponent bar = status.getComponent();
        bar.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, line),
                                                         bar.getBorder()));
        panel = Panes.stack(null, content, bar);
        thumbnails.setListener(panel::repaint);
        project.getComponent().setVisible(state.isTreeShown());
        problems.getComponent().setVisible(state.isProblemsShown());
        restore();
    }

    /**
     * Shows or hides the project panel and the problems.
     *
     * @param treeShown {@code true} to show the project panel.
     * @param problemsShown {@code true} to show the problems.
     */
    void setPanels(boolean treeShown, boolean problemsShown)
    {
        store();
        project.getComponent().setVisible(treeShown);
        problems.getComponent().setVisible(problemsShown);
        state.setShown(treeShown, problemsShown);
        restore();
    }

    /**
     * Keeps the positions of the dividers in the editor's state.
     */
    void store()
    {
        final int treeDivider = state.isTreeShown() ? content.getDividerLocation() : state.getTreeDivider();
        final int problemsDivider = state.isProblemsShown() ? center.getDividerLocation() : state.getProblemsDivider();
        state.setDividers(treeDivider, problemsDivider);
    }

    /**
     * Shows the problems and their number.
     *
     * @param workspace The workspace.
     * @param others The problems that are not of the project.
     */
    void setProblems(Workspace workspace, List<Problem> others)
    {
        problems.setProblems(workspace.getFolders(), workspace.getProblems(), others);
        status.setProblems(problems.getTable().getRowCount());
    }

    /**
     * Shows the tabs, or the welcome page when no file is open.
     *
     * @param shown The file shown, {@code null} for none.
     * @param path The path shown in the status bar, {@code null} for none.
     */
    void showDocuments(File shown, String path)
    {
        status.setPath(path);
        cards.show(documents, shown == null ? WelcomePage.NAME : CARD_TABS);
    }

    /**
     * Fills the welcome page.
     *
     * @param workspace The workspace, {@code null} before a project is opened.
     * @param choose Asks for the folders of a project.
     * @param open Opens a recent project.
     */
    void setWelcome(Workspace workspace, Runnable choose, Consumer<List<File>> open)
    {
        if (workspace == null)
        {
            welcome.showProjects(state.getRecent(), choose, open);
        }
        else
        {
            welcome.showFiles(EditorMenus.getLabel(workspace.getFolders()), project.countKinds(), project::showKind);
        }
    }

    /**
     * Returns the project panel.
     *
     * @return The panel.
     */
    ProjectPanel getProject()
    {
        return project;
    }

    /**
     * Returns the problems.
     *
     * @return The panel.
     */
    ProblemsPanel getProblems()
    {
        return problems;
    }

    /**
     * Returns the status bar.
     *
     * @return The bar.
     */
    StatusBar getStatus()
    {
        return status;
    }

    /**
     * Returns the component.
     *
     * @return The panel of every part.
     */
    JComponent getComponent()
    {
        return panel;
    }

    /**
     * Shows the dividers at the positions of the editor's state; the problems keep a usable height whatever the size
     * of the window.
     */
    private void restore()
    {
        if (state.isTreeShown())
        {
            content.setDividerLocation(state.getTreeDivider());
        }
        if (state.isProblemsShown())
        {
            final int height = center.getHeight();
            final int divider = state.getProblemsDivider();
            final boolean fits = height == 0 || divider >= MINIMUM && divider <= height - MINIMUM;
            center.setDividerLocation(fits ? divider : Math.max(MINIMUM, height - PROBLEMS_HEIGHT));
        }
    }
}
