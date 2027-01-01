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
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.KeyboardFocusManager;
import java.awt.Rectangle;

import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

/**
 * The panel of the rows of an inspector: as wide as the pane that scrolls it, so that no field is cut at its edge, and
 * able to give the focus back to the field that had it, by its name, after the rows were built again.
 */
@SuppressWarnings("serial")
final class RowsPanel extends JPanel implements Scrollable
{
    /** What a notch of the wheel scrolls, in pixels at scale 1. */
    private static final int UNIT = 16;

    /**
     * Returns the name of the nearest named component.
     *
     * @param component The component, {@code null} for none.
     * @return Its name, or that of the first ancestor that has one, {@code null} if none.
     */
    private static String getName(Component component)
    {
        Component named = component;
        while (named != null && (named.getName() == null || named.getName().startsWith("Spinner.")))
        {
            named = named.getParent();
        }
        return named == null ? null : named.getName();
    }

    /**
     * Finds a component by its name.
     *
     * @param container Where to look.
     * @param name The name.
     * @return The component, {@code null} if none.
     */
    private static Component find(Container container, String name)
    {
        Component found = null;
        for (int i = 0; i < container.getComponentCount() && found == null; i++)
        {
            final Component child = container.getComponent(i);
            if (name.equals(child.getName()))
            {
                found = child;
            }
            else if (child instanceof final Container inner)
            {
                found = find(inner, name);
            }
        }
        return found;
    }

    /** The component that receives the focus while the one before it posts its value, {@code null} for none. */
    private transient Component next;

    /**
     * Creates an empty panel.
     */
    RowsPanel()
    {
        super(new GridBagLayout());
    }

    /**
     * Sets the component that receives the focus.
     *
     * @param next The component, {@code null} for none.
     */
    void setNext(Component next)
    {
        this.next = next;
    }

    /**
     * Returns the name of the component that has the focus or receives it.
     *
     * @return The name, {@code null} when it is not one of the panel.
     */
    String getFocused()
    {
        final Component owner = next == null
                ? KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner()
                : next;
        return owner != null && SwingUtilities.isDescendingFrom(owner, this) ? getName(owner) : null;
    }

    /**
     * Gives the focus to a component.
     *
     * @param name The name of the component, {@code null} for none.
     */
    void focus(String name)
    {
        final Component component = name == null ? null : find(this, name);
        if (component instanceof final JSpinner spinner
            && spinner.getEditor() instanceof final JSpinner.DefaultEditor editor)
        {
            editor.getTextField().requestFocusInWindow();
        }
        else if (component != null)
        {
            component.requestFocusInWindow();
        }
    }

    @Override
    public Dimension getPreferredScrollableViewportSize()
    {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction)
    {
        return UIScale.scale(UNIT);
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction)
    {
        return visible.height;
    }

    @Override
    public boolean getScrollableTracksViewportWidth()
    {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight()
    {
        return false;
    }
}
