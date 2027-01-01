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

import javax.swing.JButton;
import javax.swing.JComponent;

import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.ParticlePreview;

/**
 * The controls of the preview of a particle file (desktop-editor.md, "The particle editor", ADR-0366): those of every
 * view ({@link ViewControls}: play and pause, one step, the time scale, the zoom, the background color), with restart
 * and a burst between the time scale and the zoom. Their values are the editor's own state, never written in the
 * particle file. Thread: the Swing event thread.
 */
final class ParticleControls
{
    /** The name of the restart button. */
    static final String NAME_RESTART = "restart";
    /** The name of the burst button. */
    static final String NAME_BURST = "burst";

    /** The controls of the view. */
    private final ViewControls controls;
    /** The scene of the preview. */
    private final ParticlePreview preview;
    /** The restart button. */
    private final JButton restart = Widgets.button(NAME_RESTART, EditorIcon.RESTART, "Restart");
    /** The burst button. */
    private final JButton burst = Widgets.button(NAME_BURST, EditorIcon.BURST, "Burst");

    /**
     * Creates the controls of a preview.
     *
     * @param view The loop of the view (never {@code null}).
     * @param preview The scene of the preview, run by the view (never {@code null}).
     * @param dialogs The questions, for the background color (never {@code null}).
     */
    ParticleControls(EngineView view, ParticlePreview preview, InspectorDialogs dialogs)
    {
        super();
        this.preview = preview;
        controls = new ViewControls(view, dialogs, preview::setZoom, preview::getBackground, preview::setBackground);
        controls.getComponent().setName(ParticleTab.NAME_CONTROLS);
        controls.add(restart);
        controls.add(burst);
    }

    /**
     * Binds the actions of the controls.
     *
     * @return The controls.
     */
    ParticleControls bind()
    {
        controls.bind();
        restart.addActionListener(event -> preview.restart());
        burst.addActionListener(event -> preview.burst());
        return this;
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
}
