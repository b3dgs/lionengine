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

import java.awt.Component;
import java.awt.EventQueue;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.JButton;
import javax.swing.JSpinner;

/**
 * The gesture of a spinner arrow held (desktop-editor.md, "Widgets by kind"): a press on an arrow of the spinner holds
 * the gesture of the inspector, so that the values of its repeats are merged into one undo step, and the release ends
 * it. Installed on the arrows of the look and feel, and again when the look and feel changes them (a theme changed).
 * The release ends the gesture after the events of the release, so that the value an arrow posts on its release joins
 * it.
 */
final class SpinnerGesture extends MouseAdapter
{
    /** The client property of a spinner holding its gesture. */
    static final String GESTURE = "lionengine.gesture";
    /** The property of the user interface of a component. */
    private static final String UI = "UI";

    /**
     * Installs the gesture on the arrows of a spinner.
     *
     * @param spinner The spinner.
     * @param panel The inspector.
     */
    static void install(JSpinner spinner, InspectorPanel panel)
    {
        final SpinnerGesture gesture = new SpinnerGesture(panel);
        spinner.putClientProperty(GESTURE, gesture);
        gesture.attach(spinner);
        spinner.addPropertyChangeListener(UI, event -> gesture.attach(spinner));
    }

    /** The inspector. */
    private final InspectorPanel panel;

    /**
     * Creates the gesture of an inspector.
     *
     * @param panel The inspector.
     */
    private SpinnerGesture(InspectorPanel panel)
    {
        super();
        this.panel = panel;
    }

    /**
     * Holds the gesture.
     */
    void press()
    {
        panel.hold();
    }

    /**
     * Ends the gesture.
     */
    void release()
    {
        panel.release();
    }

    @Override
    public void mousePressed(MouseEvent event)
    {
        press();
    }

    /**
     * Ends the gesture once the release is dispatched: the arrow may still post its last value on this release, its
     * listeners called in any order (a theme changed installs them again).
     *
     * @param event The release.
     */
    @Override
    public void mouseReleased(MouseEvent event)
    {
        EventQueue.invokeLater(this::release);
    }

    /**
     * Listens to the arrows of a spinner, once each.
     *
     * @param spinner The spinner.
     */
    private void attach(JSpinner spinner)
    {
        for (final Component child : spinner.getComponents())
        {
            if (child instanceof final JButton arrow)
            {
                arrow.removeMouseListener(this);
                arrow.addMouseListener(this);
            }
        }
    }
}
