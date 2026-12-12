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
import javax.swing.JLabel;
import javax.swing.JSplitPane;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;
import com.b3dgs.lionengine.editor.view.ObjectPreview;
import com.b3dgs.lionengine.runtime.Clock;

/**
 * The tab of an object definition file (object-editors.md "The object definition editor", decisions 8, 13 and 14,
 * ADR-0375): its inspector, and beside it the list of its traits ({@link TraitList}) above the sprite drawn and the
 * button choosing it, and a view of the engine running the {@link ObjectPreview} of the document (its sprite, its
 * collision shapes), under the bar of its {@link ObjectControls}, above the refusal of the last reload or of the
 * sprite.
 *
 * <p>
 * Adding and removing a trait are groups applied through the workspace by the list. After each group, undo or redo
 * applied to the document, {@link #reload(EditDocument)} gives the preview the document, which creates its object
 * again, and shows the traits again. The sprite is the one the launcher gives for the file, else the one chosen in the
 * tab and kept in the editor's state ({@link SpriteChoice}); a change of its sheet file in the workspace is followed
 * ({@link #follow(File, EditDocument)}). The view is iterated by the {@link ViewTimer} of the shell while the tab is
 * shown, and closed with the tab. Thread: the Swing event thread.
 * </p>
 */
final class ObjectTab implements PreviewTab
{
    /** The name of the content of the tab. */
    static final String NAME_OBJECT = "object";
    /** The text before the message of a refusal of the preview. */
    static final String REFUSED = ParticleTab.REFUSED;
    /** The text before the message of a sprite not drawn. */
    static final String SPRITE_REFUSED = "Sprite not shown: ";

    /**
     * Creates the tab of an object document: its inspector beside the view of its {@link ObjectPreview}
     * ({@link PreviewViews#object(Workspace, File, Clock)}), its sprite chosen restored from the editor's state.
     *
     * @param inspector The inspector of the document.
     * @param workspace The workspace, which applies the groups of the list of the traits.
     * @param file The file of the object document, opened.
     * @param dialogs The questions of the controls, of the list and of the choice of the sprite.
     * @param clock The clock of the loop of the view.
     * @param state The editor's state, which keeps the sprite chosen.
     * @return The tab, named {@link #NAME_OBJECT}.
     * @throws IllegalArgumentException If the preview cannot be created (the reader refuses the object), with the
     *             message of the refusal; nothing is left open then.
     */
    static ObjectTab open(JComponent inspector,
                          Workspace workspace,
                          File file,
                          InspectorDialogs dialogs,
                          Clock clock,
                          EditorState state)
    {
        final ViewPanel view = PreviewViews.object(workspace, file, clock);
        final ObjectPreview preview = (ObjectPreview) view.getView().getScene();
        final SpriteChoice sprite = new SpriteChoice(workspace, file, preview, state, dialogs);
        final TraitList traits = new TraitList(new InspectorModel(workspace, file), dialogs);
        final ObjectTab tab = new ObjectTab(inspector, view, traits, sprite, dialogs);
        sprite.restore();
        tab.showRefusal();
        return tab;
    }

    /**
     * Returns the object tab of a content of a tab.
     *
     * @param content The content.
     * @return The object tab, {@code null} if the content is not one.
     */
    static ObjectTab of(JComponent content)
    {
        return TabContents.getTab(content) instanceof final ObjectTab object ? object : null;
    }

    /** The inspector. */
    private final JComponent inspector;
    /** The view. */
    private final ViewPanel view;
    /** The scene of the view. */
    private final ObjectPreview preview;
    /** The list of the traits. */
    private final TraitList traits;
    /** The sprite. */
    private final SpriteChoice sprite;
    /** The controls. */
    private final ObjectControls controls;
    /** The label of the refusal. */
    private final JLabel refusal = new JLabel();
    /** The content: the inspector and the preview. */
    private final JSplitPane split;

    /**
     * Creates the tab.
     *
     * @param inspector The inspector of the document.
     * @param view The view of the preview.
     * @param traits The list of the traits.
     * @param sprite The sprite.
     * @param dialogs The questions of the controls.
     */
    private ObjectTab(JComponent inspector,
                      ViewPanel view,
                      TraitList traits,
                      SpriteChoice sprite,
                      InspectorDialogs dialogs)
    {
        this.inspector = inspector;
        this.view = view;
        this.traits = traits.bind();
        this.sprite = sprite;
        preview = (ObjectPreview) view.getView().getScene();
        controls = new ObjectControls(view.getView(), preview, dialogs, this::chooseSprite, sprite.isGiven()).bind();
        view.setName(ParticleTab.NAME_VIEW);
        refusal.setName(ParticleTab.NAME_REFUSAL);
        refusal.setVisible(false);
        split = TabContents.createSplit(inspector,
                                        controls.getComponent(),
                                        controls.createSide(traits.getComponent()),
                                        view,
                                        refusal);
        split.setName(NAME_OBJECT);
    }

    /**
     * Asks the sprite of the object (the sheet, then the animation) and shows its refusal, if any.
     *
     * @return {@code true} if the sprite chosen is drawn.
     */
    boolean chooseSprite()
    {
        final boolean chosen = sprite.choose();
        showRefusal();
        return chosen;
    }

    /**
     * Gives the preview the document as it is now, which creates the object again, and shows the traits again; shows
     * the refusal, or hides the last one.
     *
     * @param document The document of the object file.
     * @return {@code true} if the preview follows the document.
     */
    @Override
    public boolean reload(EditDocument document)
    {
        final boolean reloaded = preview.reload(document);
        traits.show();
        showRefusal();
        return reloaded;
    }

    /**
     * Follows a change of another file of the workspace: the sheet of the sprite read again when it is that file.
     *
     * @param file The file changed, opened again or closed.
     * @param document Its document, {@code null} once closed.
     * @return {@code true} if the file is the sheet of the sprite.
     */
    @Override
    public boolean follow(File file, EditDocument document)
    {
        final boolean followed = sprite.follow(file, document);
        showRefusal();
        return followed;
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
     * @return The split of the inspector and the preview, named {@link #NAME_OBJECT}.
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
    ObjectPreview getPreview()
    {
        return preview;
    }

    /**
     * Returns the list of the traits.
     *
     * @return The list.
     */
    TraitList getTraits()
    {
        return traits;
    }

    /**
     * Returns the sprite.
     *
     * @return The sprite given or chosen.
     */
    SpriteChoice getSprite()
    {
        return sprite;
    }

    /**
     * Returns the label of the refusal.
     *
     * @return The label, shown while the last reload is refused or the sprite is not drawn.
     */
    JLabel getRefusal()
    {
        return refusal;
    }

    /**
     * Shows the refusal of the last reload, else of the sprite, below the view, or hides the label; shows the sprite
     * drawn.
     */
    private void showRefusal()
    {
        final String reload = preview.getRefusal();
        final String image = sprite.getRefusal();
        final String message;
        if (reload != null)
        {
            message = REFUSED + reload;
        }
        else if (image != null)
        {
            message = SPRITE_REFUSED + image;
        }
        else
        {
            message = null;
        }
        refusal.setText(message == null ? "" : message);
        refusal.setVisible(message != null);
        controls.showSprite(preview.getObjectSprite());
    }
}
