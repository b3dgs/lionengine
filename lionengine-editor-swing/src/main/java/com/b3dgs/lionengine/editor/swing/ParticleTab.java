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

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.ParticlePreview;
import com.b3dgs.lionengine.runtime.Clock;

/**
 * The tab of a particle file (desktop-editor.md "The particle editor", decisions 14 and 17, ADR-0366): its inspector,
 * and beside it a view of the engine running the {@link ParticlePreview} of the document, under the bar of its
 * {@link ParticleControls}, above the refusal of the last reload.
 *
 * <p>
 * After each group, undo or redo applied to the document, {@link #reload(EditDocument)} gives the new definition to
 * the emitter; a definition the reloader refuses leaves the emitter as it was and its message is shown below the view
 * until a reload is accepted. Dragging the mouse in the view moves the emitter to the point of the logical frame under
 * the pointer. The view is iterated by the {@link ViewTimer} of the shell while the tab is shown, and closed with the
 * tab. Thread: the Swing event thread.
 * </p>
 */
final class ParticleTab implements PreviewTab
{
    /** The name of the content of the tab. */
    static final String NAME_PARTICLES = "particles";
    /** The name of the view. */
    static final String NAME_VIEW = "view";
    /** The name of the bar of the controls. */
    static final String NAME_CONTROLS = "controls";
    /** The name of the label of the refusal. */
    static final String NAME_REFUSAL = "refusal";
    /** The text before the message of a refusal. */
    static final String REFUSED = "Not shown by the preview: ";

    /**
     * Creates the tab of a particle document over the view of its preview.
     *
     * @param inspector The inspector of the document.
     * @param view The view, whose scene is the {@link ParticlePreview} of the document.
     * @param dialogs The questions of the controls.
     * @return The tab.
     */
    static ParticleTab create(JComponent inspector, ViewPanel view, InspectorDialogs dialogs)
    {
        final ParticleTab tab = new ParticleTab(inspector, view, dialogs);
        final MouseAdapter drag = new MouseAdapter()
        {
            @Override
            public void mousePressed(MouseEvent event)
            {
                tab.drag(event.getX(), event.getY());
            }

            @Override
            public void mouseDragged(MouseEvent event)
            {
                tab.drag(event.getX(), event.getY());
            }
        };
        view.addMouseListener(drag);
        view.addMouseMotionListener(drag);
        return tab;
    }

    /**
     * Creates the tab of a particle document: its inspector beside the view of its {@link ParticlePreview}
     * ({@link PreviewViews#particles(Workspace, File, Clock)}).
     *
     * @param inspector The inspector of the document.
     * @param workspace The workspace.
     * @param file The file of the particle document, opened.
     * @param dialogs The questions of the controls.
     * @param clock The clock of the loop of the view.
     * @return The tab, named {@link #NAME_PARTICLES}.
     * @throws IllegalArgumentException If the preview cannot be created (a definition that asks for a frame beyond the
     *             first); nothing is left open then.
     */
    static ParticleTab open(JComponent inspector, Workspace workspace, File file, InspectorDialogs dialogs, Clock clock)
    {
        return create(inspector, PreviewViews.particles(workspace, file, clock), dialogs);
    }

    /**
     * Returns the particle tab of a content of a tab.
     *
     * @param content The content.
     * @return The particle tab, {@code null} if the content is not one.
     */
    static ParticleTab of(JComponent content)
    {
        return TabContents.getTab(content) instanceof final ParticleTab particles ? particles : null;
    }

    /** The inspector. */
    private final JComponent inspector;
    /** The view. */
    private final ViewPanel view;
    /** The scene of the view. */
    private final ParticlePreview preview;
    /** The controls. */
    private final ParticleControls controls;
    /** The label of the refusal. */
    private final JLabel refusal = new JLabel();
    /** The content: the inspector and the preview. */
    private final JSplitPane split;

    /**
     * Creates the tab.
     *
     * @param inspector The inspector of the document.
     * @param view The view of the preview.
     * @param dialogs The questions of the controls.
     */
    private ParticleTab(JComponent inspector, ViewPanel view, InspectorDialogs dialogs)
    {
        this.inspector = inspector;
        this.view = view;
        preview = (ParticlePreview) view.getView().getScene();
        controls = new ParticleControls(view.getView(), preview, dialogs).bind();
        view.setName(NAME_VIEW);
        refusal.setName(NAME_REFUSAL);
        refusal.setVisible(false);
        split = TabContents.createSplit(inspector, controls.getComponent(), null, view, refusal);
        split.setName(NAME_PARTICLES);
    }

    /**
     * Gives the definition of the document as it is now to the emitter; shows the refusal, or hides the last one.
     *
     * @param document The document of the particle file.
     * @return {@code true} if the emitter took it.
     */
    @Override
    public boolean reload(EditDocument document)
    {
        final boolean reloaded = preview.reload(document);
        refusal.setText(reloaded ? "" : REFUSED + preview.getRefusal());
        refusal.setVisible(!reloaded);
        return reloaded;
    }

    /**
     * Moves the emitter to the point of the logical frame under a point of the view.
     *
     * @param x The horizontal position in the view, in AWT units.
     * @param y The vertical position in the view, in AWT units.
     */
    void drag(int x, int y)
    {
        preview.setPosition(preview.toMetersX(view.toFrameX(x)), preview.toMetersY(view.toFrameY(y)));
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
     * @return The split of the inspector and the preview, named {@link #NAME_PARTICLES}.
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
    ParticlePreview getPreview()
    {
        return preview;
    }

    /**
     * Returns the controls.
     *
     * @return The controls.
     */
    ParticleControls getControls()
    {
        return controls;
    }

    /**
     * Returns the label of the refusal.
     *
     * @return The label, shown while the last reload is refused.
     */
    JLabel getRefusal()
    {
        return refusal;
    }
}
