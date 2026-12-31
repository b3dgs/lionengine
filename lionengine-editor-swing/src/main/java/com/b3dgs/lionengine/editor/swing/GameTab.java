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

import javax.swing.JComponent;

import com.b3dgs.lionengine.Clock;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.GamePreview;

/**
 * The tab of a document of a format of the game that has a view registered
 * ({@code EditorRegistry.addPreview}, ADR-0480): the inspector beside the view, with the controls every view has (play,
 * step, time scale). The view is created again when the document changes, and when another file does, which it may
 * read. Thread: the Swing event thread.
 */
final class GameTab implements PreviewTab
{
    /** The name of the content. */
    static final String NAME_GAME = "game";

    /**
     * Opens the tab of a document.
     *
     * @param inspector The inspector of the document (never {@code null}).
     * @param workspace The workspace (never {@code null}).
     * @param file The file of the document, opened (never {@code null}).
     * @param dialogs The questions of the controls (never {@code null}).
     * @param clock The clock of the view (never {@code null}).
     * @return The tab.
     * @throws IllegalArgumentException If the view refuses the document.
     */
    static GameTab open(JComponent inspector, Workspace workspace, File file, InspectorDialogs dialogs, Clock clock)
    {
        return new GameTab(inspector, PreviewViews.open(workspace, file, clock), dialogs, workspace.getDocument(file));
    }

    /** The view of the game. */
    private final GamePreview preview;
    /** The content of the tab. */
    private final PreviewPane pane;
    /** The document. */
    private EditDocument document;

    /**
     * Creates the tab.
     *
     * @param inspector The inspector of the document.
     * @param view The view, its scene a {@link GamePreview}.
     * @param dialogs The questions of the controls.
     * @param document The document.
     */
    private GameTab(JComponent inspector, ViewPanel view, InspectorDialogs dialogs, EditDocument document)
    {
        super();

        this.document = document;
        preview = (GamePreview) view.getView().getScene();
        final ViewControls controls = new ViewControls(view.getView(), dialogs, null, null, null).bind();
        pane = new PreviewPane(NAME_GAME, inspector, view).withControls(controls.getComponent())
                                                          .withZoom(controls);
    }

    @Override
    public boolean reload(EditDocument changed)
    {
        document = changed;
        final boolean reloaded = preview.reload(changed);
        pane.getRefusal().showPreview(preview.getRefusal());
        return reloaded;
    }

    @Override
    public boolean follow(File file, EditDocument changed)
    {
        return reload(document);
    }

    @Override
    public PreviewPane getPane()
    {
        return pane;
    }
}
