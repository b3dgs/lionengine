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

import java.awt.BorderLayout;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;

import com.b3dgs.lionengine.editor.ObjectSprite;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.ObjectPreview;

/**
 * The controls of the preview of an object file (object-editors.md, "The object tab" and "The tabs", ADR-0375): those
 * of every view ({@link ViewControls}: play and pause, one step, the time scale, the zoom, the background color), with
 * the toggles of the shapes and of the sprite between the time scale and the zoom; and, below the list of the traits,
 * the sprite drawn and the button choosing it, disabled when the launcher gives it. The toggles are the editor's own
 * state for the life of the tab, never written in the object file. Thread: the Swing event thread.
 */
final class ObjectControls
{
    /** The name of the toggle of the shapes. */
    static final String NAME_SHAPES = "shapes";
    /** The name of the toggle of the sprite. */
    static final String NAME_SPRITE = "sprite";
    /** The name of the button choosing the sprite. */
    static final String NAME_CHOOSE = "chooseSprite";
    /** The name of the label of the sprite drawn. */
    static final String NAME_SPRITE_SHOWN = "spriteShown";
    /** The text of the label without sprite. */
    static final String NO_SPRITE = "Sprite: none";
    /** The text of the label before the sheet and the animation of the sprite. */
    static final String SPRITE = "Sprite: ";

    /** The controls of the view. */
    private final ViewControls controls;
    /** The scene of the preview. */
    private final ObjectPreview preview;
    /** Chooses the sprite. */
    private final Runnable chooser;
    /** The toggle of the shapes. */
    private final JToggleButton shapes = Widgets.toggle(NAME_SHAPES,
                                                         EditorIcon.SIDES,
                                                         "Show the collision shapes",
                                                         true);
    /** The toggle of the sprite. */
    private final JToggleButton spriteToggle = Widgets.toggle(NAME_SPRITE,
                                                               EditorIcon.SPRITE,
                                                               "Show the sprite",
                                                               true);
    /** The button choosing the sprite. */
    private final JButton choose = Widgets.action(NAME_CHOOSE,
                                                  EditorIcon.SPRITE,
                                                  "Choose sprite",
                                                  "Choose the sprite");
    /** The label of the sprite drawn. */
    private final JLabel shown = new JLabel(NO_SPRITE);
    /** The sprite drawn and the button choosing it. */
    private final JPanel sprites = new JPanel(new BorderLayout());

    /**
     * Creates the controls of a preview.
     *
     * @param view The loop of the view (never {@code null}).
     * @param preview The scene of the preview, run by the view (never {@code null}).
     * @param dialogs The questions, for the background color (never {@code null}).
     * @param chooser Chooses the sprite (never {@code null}).
     * @param given {@code true} when the launcher gives the sprite: the button is disabled.
     */
    ObjectControls(EngineView view, ObjectPreview preview, InspectorDialogs dialogs, Runnable chooser, boolean given)
    {
        super();
        this.preview = preview;
        this.chooser = chooser;
        controls = new ViewControls(view, dialogs, preview::setZoom, preview::getBackground, preview::setBackground);
        controls.getComponent().setName(ParticleTab.NAME_CONTROLS);
        choose.setEnabled(!given);
        choose.setToolTipText(given ? "Sprite given by the game" : "Choose the sheet and the animation of the sprite");
        shown.setName(NAME_SPRITE_SHOWN);
        controls.add(shapes);
        controls.add(spriteToggle);
        sprites.add(shown, BorderLayout.CENTER);
        sprites.add(choose, BorderLayout.SOUTH);
    }

    /**
     * Binds the actions of the controls.
     *
     * @return The controls.
     */
    ObjectControls bind()
    {
        controls.bind();
        shapes.addActionListener(event -> preview.setShapesVisible(shapes.isSelected()));
        spriteToggle.addActionListener(event -> preview.setSpriteVisible(spriteToggle.isSelected()));
        choose.addActionListener(event -> chooser.run());
        return this;
    }

    /**
     * Shows the sprite drawn.
     *
     * @param drawn The sprite, {@code null} if none.
     */
    void showSprite(ObjectSprite drawn)
    {
        shown.setText(drawn == null ? NO_SPRITE : SPRITE + drawn.sheet().path() + ", " + drawn.animation());
    }

    /**
     * Returns the controls every view shares.
     *
     * @return The controls.
     */
    ViewControls getShared()
    {
        return controls;
    }

    /**
     * Returns the bar of the controls.
     *
     * @return The bar.
     */
    JComponent getComponent()
    {
        return controls.getComponent();
    }

    /**
     * Creates the side of the view: a list above the sprite drawn and the button choosing it.
     *
     * @param list The list, the traits of the object.
     * @return The side.
     */
    JComponent createSide(JComponent list)
    {
        final JPanel side = new JPanel(new BorderLayout());
        side.add(list, BorderLayout.CENTER);
        side.add(sprites, BorderLayout.SOUTH);
        return side;
    }
}
