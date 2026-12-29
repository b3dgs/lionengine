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
import com.b3dgs.lionengine.edit.JsonPointer;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.PagesPreview;

/**
 * The tab of a file of interface pages (desktop-editor.md, "The page editor", ADR-0594): the page shown as a game
 * draws it, its widgets selected, moved and resized with the mouse, the pages and the widgets listed, and the inspector
 * of the widget selected, or of the file.
 */
final class PagesTab implements PreviewTab
{
    /** Name of the tab. */
    static final String NAME = "interfacePages";

    /**
     * Opens the tab of a file.
     *
     * @param inspector The inspector of the file.
     * @param workspace The workspace the document is opened in.
     * @param file The file.
     * @param dialogs The questions to the user.
     * @param clock The clock of the view.
     * @return The tab.
     */
    static PagesTab open(JComponent inspector, Workspace workspace, File file, InspectorDialogs dialogs, Clock clock)
    {
        final PagesTab tab = new PagesTab(inspector, PreviewViews.open(workspace, file, clock), workspace, file);
        tab.bind(dialogs);
        return tab;
    }

    /**
     * Returns the page tab of a content.
     *
     * @param content The content of a tab.
     * @return The tab, {@code null} if it is another one.
     */
    static PagesTab of(JComponent content)
    {
        return TabContents.getTab(content) instanceof final PagesTab pages ? pages : null;
    }

    /** The view. */
    private final ViewPanel view;
    /** The scene. */
    private final PagesPreview preview;
    /** The selection and the changes. */
    private final PageCanvas canvas;
    /** The lists. */
    private final PagesLists lists;
    /** The controls. */
    private final PagesControls controls;
    /** What is drawn over the view. */
    private final PagesOverlay overlay;
    /** The inspectors. */
    private final WidgetInspector widget;
    /** The layout. */
    private final PreviewPane pane;

    /**
     * Creates the tab.
     *
     * @param inspector The inspector of the file.
     * @param view The view.
     * @param workspace The workspace the document is opened in.
     * @param file The file.
     */
    private PagesTab(JComponent inspector, ViewPanel view, Workspace workspace, File file)
    {
        super();

        this.view = view;
        preview = (PagesPreview) view.getView().getScene();
        canvas = new PageCanvas(preview, workspace, file, this::refuse, this::show);
        lists = new PagesLists(preview, canvas);
        controls = new PagesControls(canvas);
        overlay = new PagesOverlay(preview, canvas);
        widget = new WidgetInspector(inspector, workspace, file);
        pane = new PreviewPane(NAME, widget.getComponent(), inspector, view, overlay.over(view));
        pane.withControls(controls.getComponent()).withList(lists.getComponent());
    }

    @Override
    public boolean reload(EditDocument document)
    {
        final boolean reloaded = preview.reload(document);
        canvas.follow();
        show();
        return reloaded;
    }

    @Override
    public PreviewPane getPane()
    {
        return pane;
    }

    /**
     * Returns the scene.
     *
     * @return The scene.
     */
    PagesPreview getPreview()
    {
        return preview;
    }

    /**
     * Returns the selection and the changes.
     *
     * @return The canvas.
     */
    PageCanvas getCanvas()
    {
        return canvas;
    }

    /**
     * Returns what is drawn over the view.
     *
     * @return The overlay.
     */
    PagesOverlay getOverlay()
    {
        return overlay;
    }

    /**
     * Returns the inspectors.
     *
     * @return The inspectors.
     */
    WidgetInspector getWidgetInspector()
    {
        return widget;
    }

    /**
     * Binds the lists, the controls, the mouse and the keys.
     *
     * @param dialogs The questions to the user.
     */
    private void bind(InspectorDialogs dialogs)
    {
        final ViewControls background = new ViewControls(view.getView(),
                                                         dialogs,
                                                         null,
                                                         preview::getBackground,
                                                         preview::setBackground);
        lists.bind();
        controls.bind(overlay, background::chooseBackground);
        PageMouse.bind(view, canvas);
    }

    /**
     * Shows the page and the selection as they are.
     */
    private void show()
    {
        final JsonPointer pointer = canvas.getPointer();
        pane.getRefusal().showPreview(preview.getRefusal());
        lists.show();
        controls.show();
        widget.show(pointer,
                    pointer == null ? null : preview.getWidgets().get(canvas.getSelection()).getId());
    }

    /**
     * Shows why a change is refused.
     *
     * @param message The reason.
     */
    private void refuse(String message)
    {
        pane.getRefusal().show(RefusalLine.NOT_APPLIED + message);
    }
}
