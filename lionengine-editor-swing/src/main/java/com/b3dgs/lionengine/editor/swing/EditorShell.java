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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import javax.swing.JComponent;
import javax.swing.JSplitPane;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.WorkspaceChange;
import com.b3dgs.lionengine.editor.WorkspaceListener;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.runtime.Clock;

/**
 * The content of the window over a {@link Workspace} (desktop-editor.md, "The shell", ADR-0363): the file tree on the
 * left, the tabs of the documents in the middle and the problems at the bottom, split by resizable dividers; and the
 * actions of the menus (open a project, open a file, save, save all, close, undo and redo of the document shown,
 * export the journal, import a level (ADR-0391), the question on closing).
 *
 * <p>
 * Every change goes through the workspace: its listener updates the tree, the problems and the tabs. The questions
 * and errors go to the {@link Dialogs}, so the shell runs without a display. Not thread-safe: the Swing event thread
 * makes every call.
 * </p>
 */
final class EditorShell implements WorkspaceListener
{
    /** The name of the changed documents in the question on closing. */
    static final String CHANGED_DOCUMENTS = "the changed documents";

    /** The registry. */
    private final EditorRegistry registry;
    /** The editor's state. */
    private final EditorState state;
    /** The dialogs. */
    private final Dialogs dialogs;
    /** The file tree. */
    private final ProjectTree tree = new ProjectTree(this::openFile);
    /** The tabs of the documents. */
    private final DocumentTabs tabs = new DocumentTabs(this::close);
    /** The problems. */
    private final ProblemsPanel problems = new ProblemsPanel(this::openFile);
    /** The attachment to a running game (ADR-0404). */
    private final GameControls game = new GameControls(this);
    /** The split of the tabs and the problems. */
    private final JSplitPane center;
    /** The split of the tree and the center. */
    private final JSplitPane content;
    /** Notified after each change, to update the menus. */
    private Runnable changed = () ->
    {
        // Nothing to update before the menus are created
    };
    /** The workspace, {@code null} before a project is opened. */
    private Workspace workspace;
    /** The components of the inspectors of the extensions, by inspector name (ADR-0365). */
    private final Map<String, CustomInspector> inspectors = new HashMap<>();
    /** Follows the changes of the workspace beside the tabs: the stage map, {@code null} for none (ADR-0438). */
    private WorkspaceListener follower;
    /** The questions of the inspectors, created over each inspector. */
    private Function<JComponent, InspectorDialogs> inspectorDialogs = SwingInspectorDialogs.FACTORY;
    /** The timer of the views of the tabs (ADR-0364, ADR-0366). */
    private final ViewTimer views = new ViewTimer();
    /** The clock of the loops of the views. */
    private Clock clock = System::nanoTime;

    /**
     * Creates the shell, without a project.
     *
     * @param registry The registry, filled by the extensions (never {@code null}).
     * @param state The editor's state, giving the layout (never {@code null}).
     * @param dialogs The dialogs (never {@code null}).
     */
    EditorShell(EditorRegistry registry, EditorState state, Dialogs dialogs)
    {
        super();
        this.registry = registry;
        this.state = state;
        this.dialogs = dialogs;
        center = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tabs.getComponent(), problems.getComponent());
        center.setResizeWeight(1.0);
        center.setDividerLocation(state.getProblemsDivider());
        content = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, tree.getComponent(), center);
        content.setDividerLocation(state.getTreeDivider());
        setPanels(state.isTreeShown(), state.isProblemsShown());
    }

    /**
     * Sets the task notified after each change of the project, a document or the tab shown.
     *
     * @param changed The task (never {@code null}).
     */
    void setChanged(Runnable changed)
    {
        this.changed = changed;
        tabs.getComponent().addChangeListener(event -> changed.run());
    }

    /**
     * Opens a project in place of the current one, after the question on its changed documents.
     *
     * @param folders The folders of the project.
     * @return {@code true} if the project is opened, {@code false} if cancelled or refused (the error shown).
     */
    boolean openProject(List<File> folders)
    {
        boolean opened = false;
        if (!folders.isEmpty() && askClose())
        {
            try
            {
                final Workspace next = new Workspace(registry, folders);
                game.detach();
                if (workspace != null)
                {
                    workspace.removeListener(this);
                }
                closeViews();
                tabs.clear();
                workspace = next;
                workspace.addListener(this);
                state.addRecent(workspace.getFolders());
                refreshProject();
                opened = true;
            }
            catch (final IllegalArgumentException exception)
            {
                dialogs.showError(exception);
            }
            changed.run();
        }
        return opened;
    }

    /**
     * Opens a data file in a tab, or selects its tab: as a document when the workspace can open it, else read-only as
     * text at the line of its first problem (decision 8).
     *
     * @param file A data file of the project.
     */
    void openFile(File file)
    {
        if (tabs.contains(file))
        {
            tabs.select(file);
        }
        else
        {
            try
            {
                if (workspace.canOpen(file))
                {
                    workspace.open(file);
                    final JComponent inspector = TabContents.createInspector(workspace,
                                                                             file,
                                                                             inspectors,
                                                                             inspectorDialogs);
                    tabs.add(file, getTitle(file), file.getPath(), createContent(file, inspector));
                }
                else
                {
                    final String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                    final int line = TabContents.getLine(workspace.getFile(file));
                    tabs.add(file, file.getName(), file.getPath(), TabContents.createText(text, line));
                }
            }
            catch (final IOException | DefinitionException | ResourceException exception)
            {
                dialogs.showError(exception);
            }
        }
        changed.run();
    }

    /**
     * Asks for the folders of a project, then opens it.
     */
    void chooseProject()
    {
        openProject(dialogs.chooseFolders());
    }

    /**
     * Tells whether the document shown has a group to undo.
     *
     * @return {@code true} if the document shown can undo.
     */
    boolean canUndo()
    {
        final File shown = getDocumentShown();
        return shown != null && workspace.getDocument(shown).canUndo();
    }

    /**
     * Tells whether the document shown has a group to redo.
     *
     * @return {@code true} if the document shown can redo.
     */
    boolean canRedo()
    {
        final File shown = getDocumentShown();
        return shown != null && workspace.getDocument(shown).canRedo();
    }

    /**
     * Undoes the last group of the document shown, if any; a refusal is shown.
     */
    void undo()
    {
        if (canUndo())
        {
            try
            {
                workspace.undo(getDocumentShown());
            }
            catch (final DefinitionException | ResourceException exception)
            {
                dialogs.showError(exception);
            }
        }
    }

    /**
     * Redoes the last group undone of the document shown, if any; a refusal is shown.
     */
    void redo()
    {
        if (canRedo())
        {
            try
            {
                workspace.redo(getDocumentShown());
            }
            catch (final DefinitionException | ResourceException exception)
            {
                dialogs.showError(exception);
            }
        }
    }

    /**
     * Tells whether the document shown is changed.
     *
     * @return {@code true} if a document is shown and changed.
     */
    boolean canSave()
    {
        final File shown = getDocumentShown();
        return shown != null && workspace.isChanged(shown);
    }

    /**
     * Saves the document shown, if any; a failure is shown, the file unchanged.
     *
     * @return {@code true} if saved, {@code false} if not or on a failure.
     */
    boolean save()
    {
        final File shown = getDocumentShown();
        boolean saved = false;
        if (shown != null)
        {
            try
            {
                workspace.save(shown);
                saved = true;
            }
            catch (final IOException | DefinitionException | ResourceException exception)
            {
                dialogs.showError(exception);
            }
        }
        return saved;
    }

    /**
     * Tells whether a document of the project is changed.
     *
     * @return {@code true} if a document is changed.
     */
    boolean hasChanges()
    {
        return workspace != null && workspace.hasChanges();
    }

    /**
     * Saves every changed document; a failure is shown and stops.
     *
     * @return {@code true} if every changed document is saved.
     */
    boolean saveAll()
    {
        boolean saved = true;
        if (workspace != null)
        {
            try
            {
                workspace.saveAll();
            }
            catch (final IOException | DefinitionException | ResourceException exception)
            {
                saved = false;
                dialogs.showError(exception);
            }
        }
        return saved;
    }

    /**
     * Asks for a file, then writes the journal of the session to it; a failure is shown.
     */
    void exportJournal()
    {
        final File file = workspace == null ? null : dialogs.chooseJournal();
        if (file != null)
        {
            try
            {
                workspace.writeJournal(file);
            }
            catch (final IOException exception)
            {
                dialogs.showError(exception);
            }
        }
    }

    /**
     * Imports a Tiled map or an LDtk level into the level format from the menu ({@link LevelImports}), the report
     * shown; then, when the level is written under a folder of the project, opens the project again so that it lists
     * the new files (after the question on its changed documents) and opens the level.
     *
     * @return {@code true} if the level was imported and opened.
     */
    boolean importLevel()
    {
        final File level = workspace == null ? null : LevelImports.importLevel(registry, dialogs);
        final List<File> folders = workspace == null ? List.of() : workspace.getFolders();
        final boolean opened = level != null
                               && ProjectPaths.getFolder(folders, level) != null
                               && openProject(folders);
        if (opened)
        {
            openFile(level);
        }
        return opened;
    }

    /**
     * Imports a level from a picture from the menu (ADR-0438), as {@link #importLevel()}: the project opened again to
     * list the new file, then the level opened.
     *
     * @return {@code true} if the level was imported and opened.
     */
    boolean importPicture()
    {
        final File level = workspace == null ? null : LevelImports.importPicture(registry, dialogs);
        final List<File> folders = workspace == null ? List.of() : workspace.getFolders();
        final boolean opened = level != null
                               && ProjectPaths.getFolder(folders, level) != null
                               && openProject(folders);
        if (opened)
        {
            openFile(level);
        }
        return opened;
    }

    /**
     * Sets what follows the changes of the workspace beside the tabs, as the stage map (ADR-0438), and updates the
     * menus.
     *
     * @param follower The follower, {@code null} for none.
     */
    void setFollower(WorkspaceListener follower)
    {
        this.follower = follower;
        changed.run();
    }

    /**
     * Returns what follows the changes of the workspace beside the tabs.
     *
     * @return The follower, {@code null} for none.
     */
    WorkspaceListener getFollower()
    {
        return follower;
    }

    /**
     * Starts the game at the cell under the pointer of the level tab shown (ADR-0446); nothing when the tab shown is
     * not a level tab.
     *
     * @return {@code true} if the hook of the game was called and returned.
     */
    boolean playFromCursor()
    {
        final File shown = tabs.getShown();
        final LevelTab level = shown == null ? null : LevelTab.of(tabs.getContent(shown));
        return level != null && level.playFromCursor();
    }

    /**
     * Closes the tab shown, after the question on its changes.
     */
    void closeShown()
    {
        final File shown = tabs.getShown();
        if (shown != null)
        {
            close(shown);
        }
    }

    /**
     * Closes the tab of a file: a changed document after the question (save, discard or cancel).
     *
     * @param file A file shown.
     */
    void close(File file)
    {
        if (workspace.getDocument(file) == null)
        {
            removeTab(file);
        }
        else
        {
            closeDocument(file);
        }
        changed.run();
    }

    /**
     * Checks the files of the opened documents on the disk, as when the window regains the focus: a file changed
     * while its document is changed is asked, and opened again when the answer is yes.
     */
    void checkDisk()
    {
        if (workspace != null)
        {
            try
            {
                for (final File file : workspace.checkDisk())
                {
                    reload(file);
                }
            }
            catch (final IOException | DefinitionException | ResourceException exception)
            {
                dialogs.showError(exception);
            }
        }
    }

    /**
     * Opens a changed file again when the answer is yes.
     *
     * @param file The file changed on the disk.
     * @throws IOException If the file cannot be read.
     */
    private void reload(File file) throws IOException
    {
        if (dialogs.askReload(file.getName()))
        {
            workspace.reload(file);
        }
    }

    /**
     * Asks before the changed documents of the project are dropped: save all, discard or cancel.
     *
     * @return {@code true} to go on (nothing changed, saved or discarded), {@code false} to stop.
     */
    boolean askClose()
    {
        boolean close = true;
        if (hasChanges())
        {
            final Answer answer = dialogs.askSave(CHANGED_DOCUMENTS);
            close = answer == Answer.DISCARD || answer == Answer.SAVE && saveAll();
        }
        return close;
    }

    /**
     * Shows or hides the file tree and the problems.
     *
     * @param treeShown {@code true} to show the file tree.
     * @param problemsShown {@code true} to show the problems.
     */
    void setPanels(boolean treeShown, boolean problemsShown)
    {
        storeLayout();
        tree.getComponent().setVisible(treeShown);
        problems.getComponent().setVisible(problemsShown);
        state.setShown(treeShown, problemsShown);
        restoreLayout();
    }

    /**
     * Keeps the positions of the dividers in the editor's state.
     */
    void storeLayout()
    {
        final int treeDivider = state.isTreeShown() ? content.getDividerLocation() : state.getTreeDivider();
        final int problemsDivider = state.isProblemsShown() ? center.getDividerLocation() : state.getProblemsDivider();
        state.setDividers(treeDivider, problemsDivider);
    }

    /**
     * Binds the component of an extension to the name of an inspector it registers in the registry (ADR-0365), for
     * the documents opened next.
     *
     * @param inspector The name given to {@link EditorRegistry#addInspector(com.b3dgs.lionengine.Schema, String)} or
     *            {@link EditorRegistry#addInspector(com.b3dgs.lionengine.Parameter.Type, String)}.
     * @param component The component (never {@code null}).
     */
    void addInspector(String inspector, CustomInspector component)
    {
        inspectors.put(inspector, component);
    }

    /**
     * Sets the clock of the loops of the views opened next, in place of {@code System::nanoTime}.
     *
     * @param clock The clock (never {@code null}).
     */
    void setClock(Clock clock)
    {
        this.clock = clock;
    }

    /**
     * Closes the views of the tabs, as before the window closes; their tabs stay.
     */
    void closeViews()
    {
        final List<File> files = tabs.getFiles();
        for (int i = 0; i < files.size(); i++)
        {
            TabContents.close(tabs.getContent(files.get(i)), views);
        }
    }

    /**
     * Returns the timer of the views of the tabs.
     *
     * @return The timer.
     */
    ViewTimer getViews()
    {
        return views;
    }

    /**
     * Sets the questions of the inspectors opened next, in place of the dialogs of Swing.
     *
     * @param dialogs The questions, created over each inspector (never {@code null}).
     */
    void setInspectorDialogs(Function<JComponent, InspectorDialogs> dialogs)
    {
        inspectorDialogs = dialogs;
    }

    /**
     * Shows the problems of the workspace, then the groups skipped or refused by the attachment to a game.
     */
    void refreshProblems()
    {
        if (workspace != null)
        {
            problems.setProblems(workspace.getFolders(), workspace.getProblems(), game.getProblems());
        }
    }

    /**
     * Tells the window that something changed, to update its menus.
     */
    void fireChanged()
    {
        changed.run();
    }

    /**
     * Returns the attachment to a running game.
     *
     * @return The controls of the attachment.
     */
    GameControls getGame()
    {
        return game;
    }

    /**
     * Returns the workspace.
     *
     * @return The workspace, {@code null} before a project is opened.
     */
    Workspace getWorkspace()
    {
        return workspace;
    }

    /**
     * Returns the editor's state.
     *
     * @return The state.
     */
    EditorState getState()
    {
        return state;
    }

    /**
     * Returns the dialogs.
     *
     * @return The dialogs.
     */
    Dialogs getDialogs()
    {
        return dialogs;
    }

    /**
     * Returns the file tree.
     *
     * @return The tree.
     */
    ProjectTree getTree()
    {
        return tree;
    }

    /**
     * Returns the tabs.
     *
     * @return The tabs.
     */
    DocumentTabs getTabs()
    {
        return tabs;
    }

    /**
     * Returns the problems.
     *
     * @return The problems.
     */
    ProblemsPanel getProblems()
    {
        return problems;
    }

    /**
     * Returns the content of the window.
     *
     * @return The split of the tree and the center.
     */
    JComponent getContent()
    {
        return content;
    }

    /**
     * Closes the document of a file after the question on its changes.
     *
     * @param file An opened file shown.
     */
    private void closeDocument(File file)
    {
        final Answer answer = workspace.isChanged(file) ? dialogs.askSave(file.getName()) : Answer.DISCARD;
        if (answer == Answer.DISCARD)
        {
            workspace.close(file);
        }
        else if (answer == Answer.SAVE)
        {
            tabs.select(file);
            if (save())
            {
                workspace.close(file);
            }
        }
    }

    /**
     * Returns the content of the tab of an opened document: its inspector, beside the view of its preview for a format
     * of the table of {@link TabContents} (a particle file, ADR-0366; a sprite sheet file, ADR-0374; an object file,
     * ADR-0375; a level file, ADR-0389), started by the timer of the views; the inspector alone, the refusal shown, if
     * the preview cannot be created.
     *
     * @param file The opened file.
     * @param inspector The inspector of its document.
     * @return The content.
     */
    private JComponent createContent(File file, JComponent inspector)
    {
        JComponent shown = inspector;
        if (TabContents.hasPreview(workspace.getDocument(file)))
        {
            try
            {
                final PreviewTab tab = TabContents.createPreview(inspector,
                                                                 workspace,
                                                                 file,
                                                                 inspectorDialogs.apply(inspector),
                                                                 clock,
                                                                 state);
                views.add(tab.getView());
                views.start();
                shown = tab.getComponent();
            }
            catch (final IllegalArgumentException exception)
            {
                dialogs.showError(exception);
            }
        }
        return shown;
    }

    /**
     * Shows the dividers at the positions of the editor's state.
     */
    private void restoreLayout()
    {
        if (state.isTreeShown())
        {
            content.setDividerLocation(state.getTreeDivider());
        }
        if (state.isProblemsShown())
        {
            center.setDividerLocation(state.getProblemsDivider());
        }
    }

    /**
     * Shows the files and the problems of the project again.
     */
    private void refreshProject()
    {
        tree.setFiles(workspace.getFolders(), workspace.getFiles());
        refreshProblems();
    }

    /**
     * Returns the file of the document shown.
     *
     * @return The file, {@code null} if no tab is shown or the tab shown is not a document.
     */
    private File getDocumentShown()
    {
        final File shown = tabs.getShown();
        return shown != null && workspace.getDocument(shown) != null ? shown : null;
    }

    /**
     * Returns the title of the tab of a document.
     *
     * @param file An opened file.
     * @return Its name, marked when its document is changed.
     */
    private String getTitle(File file)
    {
        return workspace.isChanged(file) ? DocumentTabs.CHANGED + file.getName() : file.getName();
    }

    /**
     * Updates the tab of a document when it is shown.
     *
     * @param file The file of the document.
     */
    private void updateTab(File file)
    {
        if (tabs.contains(file))
        {
            final JComponent shown = tabs.getContent(file);
            TabContents.refreshInspector(shown);
            TabContents.reload(shown, workspace.getDocument(file));
            tabs.update(file, getTitle(file), shown);
        }
    }

    /**
     * Tells the tabs of the other files the change of a file, such as the sheet of the sprite of an object tab
     * (ADR-0375).
     *
     * @param file The file changed, opened again or closed.
     */
    private void followTabs(File file)
    {
        final EditDocument document = workspace.getDocument(file);
        final List<File> files = tabs.getFiles();
        for (int i = 0; i < files.size(); i++)
        {
            if (!files.get(i).equals(file))
            {
                TabContents.follow(tabs.getContent(files.get(i)), file, document);
            }
        }
    }

    /**
     * Removes the tab of a file, if any, after closing what its content holds open.
     *
     * @param file The file.
     */
    private void removeTab(File file)
    {
        if (tabs.contains(file))
        {
            TabContents.close(tabs.getContent(file), views);
            tabs.remove(file);
        }
    }

    @Override
    public void notifyWorkspaceChanged(WorkspaceChange change, File file)
    {
        switch (change)
        {
            case PROBLEM -> refreshProject();
            case SAVED -> updateTab(file);
            case CHANGED, RELOADED ->
            {
                updateTab(file);
                followTabs(file);
            }
            case CLOSED ->
            {
                removeTab(file);
                followTabs(file);
            }
            default ->
            {
                // OPENED: the tab is added by openFile; CONFLICT: asked by checkDisk
            }
        }
        if (follower != null)
        {
            follower.notifyWorkspaceChanged(change, file);
        }
        changed.run();
    }
}
