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

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.SheetPreview;
import com.b3dgs.lionengine.resources.ResourceException;
import com.b3dgs.lionengine.runtime.Clock;

/**
 * The tab of a sprite sheet file (object-editors.md "The sprite sheet editor", decisions 7, 11 and 14, ADR-0374): its
 * inspector, and beside it the list of the animations of the sheet ({@link AnimationList}) and a view of the engine
 * running the {@link SheetPreview} of the document, with the {@link SheetOverlay} of its cells over it, under the bar
 * of its {@link SheetControls}, above the refusal of the last reload or click.
 *
 * <p>
 * The list selects the animation the view plays and whose frames the overlay marks. In the sheet mode, a click on a
 * cell appends its index to the frames of the selected animation, and a click with the modifier of the system (the
 * menu shortcut key of the toolkit: Ctrl, Command on macOS) removes its last occurrence, each as one group applied
 * through the workspace ({@link SheetFrames}), so it is checked by the reader of the format and undone as one; a group
 * the document refuses changes nothing and its message is shown below the view. After each group, undo or redo
 * applied to the document, {@link #reload(EditDocument)} gives the preview the document and shows its animations
 * again. The view is iterated by the {@link ViewTimer} of the shell while the tab is shown, and closed with the tab.
 * Thread: the Swing event thread.
 * </p>
 */
final class SheetTab implements PreviewTab
{
    /** The name of the content of the tab. */
    static final String NAME_SHEET = "sheet";
    /** The name of the view. */
    static final String NAME_VIEW = "view";
    /** The name of the bar of the controls. */
    static final String NAME_CONTROLS = "controls";

    /**
     * Creates the tab of a sprite sheet document: its inspector beside the view of its {@link SheetPreview}
     * ({@link PreviewViews#sheet(Workspace, File, Clock)}).
     *
     * @param inspector The inspector of the document.
     * @param workspace The workspace, which applies the groups of the clicks on the cells.
     * @param file The file of the sheet document, opened.
     * @param dialogs The questions of the controls.
     * @param clock The clock of the loop of the view.
     * @return The tab, named {@link #NAME_SHEET}.
     * @throws IllegalArgumentException If the preview cannot be created (the reader refuses the sheet, its image
     *             cannot be read or decoded), with the message of the refusal; nothing is left open then.
     */
    static SheetTab open(JComponent inspector, Workspace workspace, File file, InspectorDialogs dialogs, Clock clock)
    {
        final SheetTab tab = new SheetTab(inspector,
                                          PreviewViews.open(workspace, file, clock),
                                          workspace,
                                          file,
                                          dialogs);
        tab.bind();
        return tab;
    }

    /**
     * Returns the sheet tab of a content of a tab.
     *
     * @param content The content.
     * @return The sheet tab, {@code null} if the content is not one.
     */
    static SheetTab of(JComponent content)
    {
        return TabContents.getTab(content) instanceof final SheetTab sheet ? sheet : null;
    }

    /** The inspector. */
    private final JComponent inspector;
    /** The view. */
    private final ViewPanel view;
    /** The scene of the view. */
    private final SheetPreview preview;
    /** The workspace, which applies the groups of the clicks. */
    private final Workspace workspace;
    /** The file of the document. */
    private final File file;
    /** The controls. */
    private final SheetControls controls;
    /** The overlay of the cells. */
    private final SheetOverlay overlay;
    /** The list of the animations. */
    private final AnimationList animations;
    /** The line of the refusal. */
    private final RefusalLine refusal = new RefusalLine(RefusalLine.NAME);
    /** The content: the inspector and the preview. */
    private final JSplitPane split;

    /**
     * Creates the tab.
     *
     * @param inspector The inspector of the document.
     * @param view The view of the preview.
     * @param workspace The workspace.
     * @param file The file of the document.
     * @param dialogs The questions of the controls.
     */
    private SheetTab(JComponent inspector, ViewPanel view, Workspace workspace, File file, InspectorDialogs dialogs)
    {
        this.inspector = inspector;
        this.view = view;
        this.workspace = workspace;
        this.file = file;
        preview = (SheetPreview) view.getView().getScene();
        controls = new SheetControls(view.getView(), preview, dialogs).bind();
        overlay = new SheetOverlay(preview);
        animations = new AnimationList(preview).bind();
        view.setName(NAME_VIEW);
        split = TabContents.createSplit(inspector,
                                        controls.getComponent(),
                                        animations.getComponent(),
                                        overlay.over(view),
                                        refusal.getLabel());
        split.setName(NAME_SHEET);
    }

    /**
     * Posts the group of a click on a point of the view, in the sheet mode: the cell under it appended to the frames of
     * the selected animation, or its last occurrence removed; nothing in the animation mode, out of the cells or
     * without an animation.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     * @param remove {@code true} to remove the last occurrence of the cell, {@code false} to append it.
     * @return {@code true} if a group was applied to the document.
     */
    boolean click(int x, int y, boolean remove)
    {
        final String animation = preview.getSelectedAnimation();
        final int cell = preview.getCellAt(view.toFrameX(x), view.toFrameY(y));
        OperationGroup group = null;
        if (preview.getMode() == SheetPreview.Mode.SHEET && animation != null && cell != SheetPreview.NO_CELL)
        {
            final EditDocument document = workspace.getDocument(file);
            group = remove ? SheetFrames.remove(document, animation, cell)
                           : SheetFrames.append(document, animation, cell);
        }
        return group != null && apply(group);
    }

    /**
     * Gives the preview the document as it is now and shows its animations again; shows the refusal, or hides the
     * last one.
     *
     * @param document The document of the sheet file.
     * @return {@code true} if the preview follows the document.
     */
    @Override
    public boolean reload(EditDocument document)
    {
        final boolean reloaded = preview.reload(document);
        refusal.showPreview(reloaded ? null : preview.getRefusal());
        animations.show();
        return reloaded;
    }

    /**
     * Closes the view: its loop, its scene and its platform.
     */
    @Override
    public void close()
    {
        view.close();
    }

    /**
     * Returns the content of the tab.
     *
     * @return The split of the inspector and the preview, named {@link #NAME_SHEET}.
     */
    @Override
    public JComponent getComponent()
    {
        return split;
    }

    /**
     * Returns the inspector.
     *
     * @return The inspector of the document.
     */
    @Override
    public JComponent getInspector()
    {
        return inspector;
    }

    /**
     * Returns the view.
     *
     * @return The view of the preview.
     */
    @Override
    public ViewPanel getView()
    {
        return view;
    }

    /**
     * Returns the scene of the preview.
     *
     * @return The preview.
     */
    SheetPreview getPreview()
    {
        return preview;
    }

    /**
     * Returns the overlay of the cells.
     *
     * @return The overlay.
     */
    SheetOverlay getOverlay()
    {
        return overlay;
    }

    /**
     * Returns the list of the animations.
     *
     * @return The list.
     */
    AnimationList getAnimations()
    {
        return animations;
    }

    /**
     * Returns the label of the refusal.
     *
     * @return The label, shown while the last reload or the last click is refused.
     */
    JLabel getRefusal()
    {
        return refusal.getLabel();
    }

    /**
     * Binds the clicks of the view.
     */
    private void bind()
    {
        view.addMouseListener(new MouseAdapter()
        {
            @Override
            public void mouseClicked(MouseEvent event)
            {
                if (SwingUtilities.isLeftMouseButton(event))
                {
                    click(event.getX(), event.getY(), ShortcutKey.isHeld(event.getModifiersEx()));
                }
            }
        });
    }

    /**
     * Applies the group of a click through the workspace; a refusal is shown below the view.
     *
     * @param group The group.
     * @return {@code true} if the document took it.
     */
    private boolean apply(OperationGroup group)
    {
        boolean applied = false;
        try
        {
            workspace.apply(file, group);
            applied = true;
        }
        catch (final DefinitionException | ResourceException exception)
        {
            refuse(exception);
        }
        return applied;
    }

    /**
     * Shows below the view the refusal of a group of a click, until the next reload.
     *
     * @param refused The refusal of the document.
     */
    private void refuse(RuntimeException refused)
    {
        refusal.show(RefusalLine.NOT_APPLIED + refused.getMessage());
    }
}
