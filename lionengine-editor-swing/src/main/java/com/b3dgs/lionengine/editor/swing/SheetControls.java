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

import javax.swing.JComboBox;
import javax.swing.JComponent;

import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.SheetPreview;

/**
 * The controls of the preview of a sprite sheet file (object-editors.md, "The sheet tab" and "The tabs", ADR-0374):
 * those of every view ({@link ViewControls}: play and pause, one step, the time scale, the zoom, the background color),
 * with the mode of the view (the whole sheet or the selected animation) between the time scale and the zoom. Their
 * values are the editor's own state for the life of the tab, never written in the sheet file. Thread: the Swing event
 * thread.
 */
final class SheetControls
{
    /** The name of the mode combo box. */
    static final String NAME_MODE = "mode";
    /** The labels of the modes, in the order of {@link #MODES}. */
    private static final String[] LABELS =
    {
        "Sheet", "Animation"
    };
    /** The modes. */
    private static final SheetPreview.Mode[] MODES =
    {
        SheetPreview.Mode.SHEET, SheetPreview.Mode.ANIMATION
    };

    /** The controls of the view. */
    private final ViewControls controls;
    /** The scene of the preview. */
    private final SheetPreview preview;
    /** The mode. */
    private final JComboBox<String> mode = new JComboBox<>(LABELS);

    /**
     * Creates the controls of a preview.
     *
     * @param view The loop of the view (never {@code null}).
     * @param preview The scene of the preview, run by the view (never {@code null}).
     * @param dialogs The questions, for the background color (never {@code null}).
     */
    SheetControls(EngineView view, SheetPreview preview, InspectorDialogs dialogs)
    {
        super();
        this.preview = preview;
        controls = new ViewControls(view, dialogs, preview::setZoom, preview::getBackground, preview::setBackground);
        controls.getComponent().setName(SheetTab.NAME_CONTROLS);
        mode.setName(NAME_MODE);
        mode.setToolTipText("Mode of the view");
        controls.add(mode);
    }

    /**
     * Binds the actions of the controls.
     *
     * @return The controls.
     */
    SheetControls bind()
    {
        controls.bind();
        mode.addActionListener(event -> preview.setMode(MODES[mode.getSelectedIndex()]));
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
