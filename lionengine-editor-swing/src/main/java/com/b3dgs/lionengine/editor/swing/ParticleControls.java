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

import java.awt.FlowLayout;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.ParticlePreview;

/**
 * The controls of the preview of a particle file (desktop-editor.md decision 14, ADR-0366): play and pause, one step,
 * the time scale (1, 1/2, 1/4), restart, a burst, the whole zoom and the background color. Their values are the
 * editor's own state, never written in the particle file. Thread: the Swing event thread.
 */
final class ParticleControls
{
    /** The name of the play and pause button. */
    static final String NAME_PLAY = "play";
    /** The name of the one step button. */
    static final String NAME_STEP = "step";
    /** The name of the time scale combo box. */
    static final String NAME_SCALE = "scale";
    /** The name of the restart button. */
    static final String NAME_RESTART = "restart";
    /** The name of the burst button. */
    static final String NAME_BURST = "burst";
    /** The name of the zoom spinner. */
    static final String NAME_ZOOM = "zoom";
    /** The name of the background button. */
    static final String NAME_BACKGROUND = "background";
    /** The text of the play button while paused. */
    static final String TEXT_PLAY = "Play";
    /** The text of the play button while running. */
    static final String TEXT_PAUSE = "Pause";
    /** The labels of the time scales, in the order of {@link #SCALES}. */
    private static final String[] LABELS =
    {
        "1", "1/2", "1/4"
    };
    /** The time scales. */
    private static final double[] SCALES =
    {
        EngineView.SCALE_NORMAL, EngineView.SCALE_HALF, EngineView.SCALE_QUARTER
    };
    /** Opaque bits of a color. */
    private static final int OPAQUE = 0xFF000000;
    /** The color bits of a color. */
    private static final int RGB = 0xFFFFFF;

    /**
     * Creates a button of the bar.
     *
     * @param name The name of the button.
     * @param text The text of the button.
     * @return The button.
     */
    private static JButton button(String name, String text)
    {
        final JButton button = new JButton(text);
        button.setName(name);
        return button;
    }

    /** The loop of the view. */
    private final EngineView view;
    /** The scene of the preview. */
    private final ParticlePreview preview;
    /** The questions: the background color. */
    private final InspectorDialogs dialogs;
    /** The bar of the controls. */
    private final JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));
    /** The play and pause button. */
    private final JButton play = new JButton(TEXT_PAUSE);
    /** The time scale. */
    private final JComboBox<String> scale = new JComboBox<>(LABELS);
    /** The zoom. */
    private final JSpinner zoom = new JSpinner(new SpinnerNumberModel(ParticlePreview.MIN_ZOOM,
                                                                      ParticlePreview.MIN_ZOOM,
                                                                      ParticlePreview.MAX_ZOOM,
                                                                      1));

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
        this.view = view;
        this.preview = preview;
        this.dialogs = dialogs;
        bar.setName(ParticleTab.NAME_CONTROLS);
        play.setName(NAME_PLAY);
        scale.setName(NAME_SCALE);
        scale.setToolTipText("Time scale");
        zoom.setName(NAME_ZOOM);
        zoom.setToolTipText("Zoom");
        bar.add(play);
        bar.add(button(NAME_STEP, "Step"));
        bar.add(scale);
        bar.add(button(NAME_RESTART, "Restart"));
        bar.add(button(NAME_BURST, "Burst"));
        bar.add(zoom);
        bar.add(button(NAME_BACKGROUND, "Background"));
    }

    /**
     * Binds the actions of the controls.
     *
     * @return The controls.
     */
    ParticleControls bind()
    {
        play.addActionListener(event -> togglePlay());
        ((JButton) find(NAME_STEP)).addActionListener(event -> step());
        scale.addActionListener(event -> view.setTimeScale(SCALES[scale.getSelectedIndex()]));
        ((JButton) find(NAME_RESTART)).addActionListener(event -> preview.restart());
        ((JButton) find(NAME_BURST)).addActionListener(event -> preview.burst());
        zoom.addChangeListener(event -> preview.setZoom(((Number) zoom.getValue()).intValue()));
        ((JButton) find(NAME_BACKGROUND)).addActionListener(event -> chooseBackground());
        return this;
    }

    /**
     * Returns the bar of the controls.
     *
     * @return The bar.
     */
    JComponent getComponent()
    {
        return bar;
    }

    /**
     * Pauses a running view, resumes a paused one.
     */
    void togglePlay()
    {
        if (view.isPaused())
        {
            view.play();
        }
        else
        {
            view.pause();
        }
        updatePlay();
    }

    /**
     * Runs one step of the view, pausing it first.
     */
    void step()
    {
        view.step();
        updatePlay();
    }

    /**
     * Asks the background color and gives it to the preview; nothing if cancelled.
     */
    void chooseBackground()
    {
        final int background = preview.getBackground();
        final int shown = background == ParticlePreview.NO_BACKGROUND ? OPAQUE : OPAQUE | background;
        final Integer chosen = dialogs.chooseColor(shown, false);
        if (chosen != null)
        {
            preview.setBackground(chosen.intValue() & RGB);
        }
    }

    /**
     * Shows the text of the play button for the state of the view.
     */
    private void updatePlay()
    {
        play.setText(view.isPaused() ? TEXT_PLAY : TEXT_PAUSE);
    }

    /**
     * Returns a control of the bar by its name.
     *
     * @param name The name.
     * @return The control.
     */
    private JComponent find(String name)
    {
        JComponent found = null;
        for (int i = 0; i < bar.getComponentCount() && found == null; i++)
        {
            if (name.equals(bar.getComponent(i).getName()))
            {
                found = (JComponent) bar.getComponent(i);
            }
        }
        return found;
    }
}
