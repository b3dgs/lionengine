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
import javax.swing.JSlider;

import com.b3dgs.lionengine.editor.view.EngineView;

/**
 * The controls of the preview of a level theme (REQ-RASTER-007, ADR-0441): those of every view ({@link ViewControls}:
 * play and pause, one step, the time scale; no zoom and no background, the preview draws the logical frame as a game
 * does), then the buttons that choose the level the theme is drawn over, choose the second theme of the fade and open
 * the generator, and the slider of the fade. Their values are the editor's own state for the life of the tab, never
 * written in the theme file; {@link LevelThemeTab} binds the actions. Thread: the Swing event thread.
 */
final class LevelThemeControls
{
    /** The name of the button that chooses the level. */
    static final String NAME_LEVEL = "level";
    /** The name of the button that chooses the second theme. */
    static final String NAME_SECOND = "second";
    /** The name of the button of the generator. */
    static final String NAME_GENERATE = "generate";
    /** The name of the slider of the fade. */
    static final String NAME_FADE = "fade";
    /** The most of the slider of the fade, in percent: the second theme alone. */
    static final int FADE_MAX = 100;

    /** The controls of the view. */
    private final ViewControls controls;
    /** The button that chooses the level. */
    private final JButton level = Widgets.action(NAME_LEVEL,
                                                 EditorIcon.LEVEL,
                                                 "Level...",
                                                 "Level the theme is drawn over");
    /** The button that chooses the second theme. */
    private final JButton second = Widgets.action(NAME_SECOND,
                                                  EditorIcon.SCENERY,
                                                  "Second theme...",
                                                  "Second theme of the fade");
    /** The button of the generator. */
    private final JButton generate = Widgets.action(NAME_GENERATE,
                                                    EditorIcon.BURST,
                                                    "Generate...",
                                                    "Generate the theme from key colors");
    /** The slider of the fade, from the theme of the file to the second theme. */
    private final JSlider fade = new JSlider(0, FADE_MAX, 0);

    /**
     * Creates the controls of a preview.
     *
     * @param view The loop of the view (never {@code null}).
     * @param dialogs The questions of the controls (never {@code null}).
     */
    LevelThemeControls(EngineView view, InspectorDialogs dialogs)
    {
        super();

        controls = new ViewControls(view, dialogs, null, null, null);
        controls.getComponent().setName(LevelThemeTab.NAME_CONTROLS);
        fade.setName(NAME_FADE);
        fade.setToolTipText("Fade from the theme of the file (left) to the second theme (right)");
        fade.setEnabled(false);
        controls.add(level);
        controls.add(second);
        controls.add(fade);
        controls.add(generate);
    }

    /**
     * Binds the actions of the controls of the view.
     *
     * @return The controls.
     */
    LevelThemeControls bind()
    {
        controls.bind();
        return this;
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
     * Returns the button that chooses the level.
     *
     * @return The button.
     */
    JButton getLevel()
    {
        return level;
    }

    /**
     * Returns the button that chooses the second theme.
     *
     * @return The button.
     */
    JButton getSecond()
    {
        return second;
    }

    /**
     * Returns the button of the generator.
     *
     * @return The button.
     */
    JButton getGenerate()
    {
        return generate;
    }

    /**
     * Returns the slider of the fade.
     *
     * @return The slider, from {@code 0} to {@value #FADE_MAX}, enabled while a second theme is chosen.
     */
    JSlider getFade()
    {
        return fade;
    }
}
