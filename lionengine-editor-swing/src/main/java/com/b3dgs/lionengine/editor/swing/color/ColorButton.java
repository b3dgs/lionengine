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
package com.b3dgs.lionengine.editor.swing.color;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Insets;
import java.util.List;
import java.util.function.IntSupplier;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;

/**
 * The button of a color: it shows the color, a press opens its editor under it.
 * 
 * @since 11.0.0
 */
// CHECKSTYLE OFF: ClassDataAbstractionCoupling
public final class ColorButton
// CHECKSTYLE ON: ClassDataAbstractionCoupling
{
    /** Width of the editor. */
    private static final int WIDTH = 300;
    /** Side of the color. */
    private static final int SIDE = 16;
    /** Space around the editor. */
    private static final int GAP = 8;

    /** The button. */
    private final JButton button = new JButton();
    /** The color. */
    private final IntSupplier color;
    /** The editor. */
    private final ColorPicker picker;
    /** {@code true} for components of 4 bits. */
    private final boolean limited;

    /**
     * Create a button.
     * 
     * @param name What the color is.
     * @param color Gives the color, {@code 0xRRGGBB}.
     * @param limited {@code true} to give components of 4 bits only.
     * @param change Takes the color changed.
     * @since 11.0.0
     */
    public ColorButton(String name, IntSupplier color, boolean limited, ColorPicker.Listener change)
    {
        super();
        this.color = color;
        this.limited = limited;
        picker = new ColorPicker(change);
        final JPopupMenu popup = new JPopupMenu();
        final JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        panel.add(picker.getComponent());
        panel.setPreferredSize(new Dimension(WIDTH, panel.getPreferredSize().height));
        popup.add(panel);
        button.setName(name);
        button.setMargin(new Insets(2, 2, 2, 2));
        button.getAccessibleContext().setAccessibleName(name);
        button.addActionListener(event -> popup.show(button, 0, button.getHeight()));
        refresh();
    }

    /**
     * Get the component.
     * 
     * @return The button.
     * @since 11.0.0
     */
    public JComponent getComponent()
    {
        return button;
    }

    /**
     * Show the color again.
     * 
     * @since 11.0.0
     */
    public void refresh()
    {
        final int shown = color.getAsInt();
        button.setIcon(new ColorSquare(SIDE, shown, false));
        button.setText(ColorDigits.format(shown));
        button.setToolTipText(ColorDigits.format(shown));
        picker.show(shown, limited, List.of());
    }
}
