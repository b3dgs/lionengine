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

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

import com.b3dgs.lionengine.editor.view.EngineView;

/**
 * The controls every view of the editor shares (desktop-editor.md, "Views of the engine", object-editors.md, "The
 * tabs", ADR-0366, ADR-0374): play and pause, one step, the time scale (1, 1/2, 1/4), the whole zoom from
 * {@value #MIN_ZOOM} to {@value #MAX_ZOOM} and the background color; a tab adds the controls of its own preview between
 * the time scale and the zoom ({@link #add(JComponent)}). A preview without a background of its own (a level, whose
 * backgrounds are those of its file, ADR-0389) has no background button. Their values are the editor's own state for
 * the life of the tab, never written in a game file. The bar wraps its controls onto more rows when the window is too
 * narrow for one ({@link WrapLayout}). Thread: the Swing event thread.
 */
final class ViewControls
{
    /** The name of the play and pause button. */
    static final String NAME_PLAY = "play";
    /** The name of the one step button. */
    static final String NAME_STEP = "step";
    /** The name of the time scale combo box. */
    static final String NAME_SCALE = "scale";
    /** The name of the zoom spinner. */
    static final String NAME_ZOOM = "zoom";
    /** The name of the background button. */
    static final String NAME_BACKGROUND = "background";
    /** What the play button does while paused. */
    static final String TEXT_PLAY = "Play";
    /** What the play button does while running. */
    static final String TEXT_PAUSE = "Pause";
    /** The smallest zoom of the previews. */
    static final int MIN_ZOOM = 1;
    /** The largest zoom of the previews. */
    static final int MAX_ZOOM = 8;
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

    /** The loop of the view. */
    private final EngineView view;
    /** The questions: the background color. */
    private final InspectorDialogs dialogs;
    /** Gives the background of the preview, {@code 0xRRGGBB}, or a negative value for none. */
    private final IntSupplier background;
    /** Sets the background of the preview, {@code 0xRRGGBB}. */
    private final IntConsumer setBackground;
    /** Sets the zoom of the preview. */
    private final IntConsumer setZoom;
    /** The bar of the controls, wrapped onto more rows in a narrow window. */
    private final JPanel bar = new JPanel(new WrapLayout());
    /** The play and pause button. */
    private final JButton play = Widgets.button(NAME_PLAY, EditorIcon.PAUSE, TEXT_PAUSE);
    /** The one step button. */
    private final JButton step = Widgets.button(NAME_STEP, EditorIcon.STEP, "One step");
    /** The background button. */
    private final JButton color = Widgets.button(NAME_BACKGROUND,
                                                 EditorIcon.BACKGROUND,
                                                 "Color of the background");
    /** The time scale. */
    private final JComboBox<String> scale = new JComboBox<>(LABELS);
    /** The zoom. */
    private final JSpinner zoom = new JSpinner(new SpinnerNumberModel(MIN_ZOOM, MIN_ZOOM, MAX_ZOOM, 1));
    /** The controls after those added by a tab: the zoom and the background, when there are ones. */
    private final int lastControls;

    /**
     * Creates the controls of a view; {@link #bind()} binds their actions.
     *
     * @param view The loop of the view (never {@code null}).
     * @param dialogs The questions, for the background color (never {@code null}).
     * @param setZoom Sets the zoom of the preview, from {@value #MIN_ZOOM} to {@value #MAX_ZOOM}; {@code null} for a
     *            preview without zoom (the preview of a theme, which draws the logical frame as it is): no zoom
     *            spinner.
     * @param background Gives the background of the preview, {@code 0xRRGGBB}, or a negative value for none, the
     *            {@code NO_BACKGROUND} of the previews; {@code null} for a preview without background: no background
     *            button.
     * @param setBackground Sets the background of the preview, {@code 0xRRGGBB}; {@code null} with {@code background}.
     */
    ViewControls(EngineView view,
                 InspectorDialogs dialogs,
                 IntConsumer setZoom,
                 IntSupplier background,
                 IntConsumer setBackground)
    {
        super();
        this.view = view;
        this.dialogs = dialogs;
        this.background = background;
        this.setBackground = setBackground;
        this.setZoom = setZoom;
        scale.setName(NAME_SCALE);
        scale.setToolTipText("Speed of the time");
        zoom.setName(NAME_ZOOM);
        zoom.setToolTipText("Zoom");
        bar.add(play);
        bar.add(step);
        bar.add(scale);
        int last = 0;
        if (setZoom != null)
        {
            bar.add(new JLabel(EditorIcon.ZOOM_IN));
            bar.add(zoom);
            last += 2;
        }
        if (background != null)
        {
            bar.add(color);
            last++;
        }
        lastControls = last;
    }

    /**
     * Binds the actions of the controls.
     *
     * @return The controls.
     */
    ViewControls bind()
    {
        play.addActionListener(event -> togglePlay());
        step.addActionListener(event -> step());
        scale.addActionListener(event -> view.setTimeScale(SCALES[scale.getSelectedIndex()]));
        if (setZoom != null)
        {
            zoom.addChangeListener(event -> setZoom.accept(((Number) zoom.getValue()).intValue()));
        }
        color.addActionListener(event -> chooseBackground());
        return this;
    }

    /**
     * Adds a control of the preview to the bar, after the time scale and the controls added before, before the zoom.
     *
     * @param control The control.
     */
    void add(JComponent control)
    {
        bar.add(control, bar.getComponentCount() - lastControls);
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
     * Changes the zoom, kept within its bounds; nothing for a preview without zoom.
     *
     * @param delta What is added to the zoom.
     */
    void zoom(int delta)
    {
        if (setZoom != null)
        {
            final int next = ((Number) zoom.getValue()).intValue() + delta;
            zoom.setValue(Integer.valueOf(Math.clamp(next, MIN_ZOOM, MAX_ZOOM)));
        }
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
        final int current = background.getAsInt();
        final int shown = current < 0 ? OPAQUE : OPAQUE | current;
        final Integer chosen = dialogs.chooseColor(shown, false);
        if (chosen != null)
        {
            setBackground.accept(chosen.intValue() & RGB);
        }
    }

    /**
     * Shows the play button for the state of the view.
     */
    private void updatePlay()
    {
        final boolean paused = view.isPaused();
        play.setIcon(paused ? EditorIcon.PLAY : EditorIcon.PAUSE);
        Widgets.describe(play, paused ? TEXT_PLAY : TEXT_PAUSE);
    }
}
