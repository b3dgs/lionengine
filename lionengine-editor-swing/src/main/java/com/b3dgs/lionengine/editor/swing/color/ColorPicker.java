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
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.UIManager;

/**
 * The editor of a color: a slider for each component, of 256 steps or of 16, its digits, and the
 * colors in use, to take one again. It tells each move of a slider, so that the view follows it.
 * 
 * @since 11.0.0
 */
// CHECKSTYLE OFF: ClassDataAbstractionCoupling
public final class ColorPicker
// CHECKSTYLE ON: ClassDataAbstractionCoupling
{
    /** The names of the components. */
    private static final List<String> NAMES = List.of("Red", "Green", "Blue");
    /** The bits of a component. */
    private static final int BITS = 8;
    /** The mask of a component. */
    private static final int COMPONENT_MASK = 0xFF;
    /** The steps of a component of 4 bits. */
    private static final int STEPS = 15;
    /** A step of a component of 4 bits. */
    private static final int STEP = 17;
    /** Side of the square that shows the color. */
    private static final int SAMPLE_SIDE = 48;
    /** Side of a color in use. */
    private static final int SMALL = 18;
    /** Space between the parts. */
    private static final int GAP = 4;
    /** Columns of the digits. */
    private static final int DIGIT_COLUMNS = 6;

    /** Takes the color. */
    private final Listener listener;
    /** The panel. */
    private final JPanel component = new JPanel(new BorderLayout(GAP, GAP));
    /** The sliders. */
    private final JSlider[] sliders = new JSlider[NAMES.size()];
    /** The digits. */
    private final JTextField digits = new JTextField(DIGIT_COLUMNS);
    /** The square that shows the color. */
    private final Swatch shade = new Swatch(SAMPLE_SIDE);
    /** The buttons of the colors in use. */
    private final JPanel used = new JPanel(new FlowLayout(FlowLayout.LEADING, 2, 2));
    /** The colors in use shown. */
    private List<Integer> colors = List.of();
    /** The color. */
    private int color;
    /** {@code true} for components of 4 bits. */
    private boolean limited;
    /** {@code true} while a color is shown, not changed by the user. */
    private boolean showing;

    /**
     * Create a picker.
     * 
     * @param listener Takes the color.
     * @since 11.0.0
     */
    public ColorPicker(Listener listener)
    {
        super();
        this.listener = listener;
        final JPanel rows = new JPanel(new GridBagLayout());
        final GridBagConstraints place = new GridBagConstraints();
        place.fill = GridBagConstraints.HORIZONTAL;
        for (int i = 0; i < sliders.length; i++)
        {
            final JSlider slider = new JSlider(0, COMPONENT_MASK);
            slider.setName(NAMES.get(i));
            slider.getAccessibleContext().setAccessibleName(NAMES.get(i));
            slider.setPreferredSize(new Dimension(1, slider.getPreferredSize().height));
            slider.addChangeListener(event -> slide(slider));
            sliders[i] = slider;
            final JLabel label = new JLabel(NAMES.get(i));
            label.setLabelFor(slider);
            place.gridy = i;
            place.weightx = 0.0;
            place.insets = new Insets(0, 0, 0, GAP);
            rows.add(label, place);
            place.weightx = 1.0;
            rows.add(slider, place);
        }
        digits.setName("digits");
        digits.setToolTipText("The color in hexadecimal: 3 digits or 6");
        digits.getAccessibleContext().setAccessibleName("Color in hexadecimal");
        digits.addActionListener(event -> type());
        final JPanel side = new JPanel(new BorderLayout(GAP, GAP));
        side.add(shade, BorderLayout.CENTER);
        side.add(digits, BorderLayout.SOUTH);
        component.add(side, BorderLayout.LINE_START);
        component.add(rows, BorderLayout.CENTER);
        component.add(used, BorderLayout.SOUTH);
    }

    /**
     * Get the component of the picker.
     * 
     * @return The component.
     * @since 11.0.0
     */
    public JComponent getComponent()
    {
        return component;
    }

    /**
     * Show a color.
     * 
     * @param shown The color, {@code 0xRRGGBB}.
     * @param limit {@code true} to give components of 4 bits only.
     * @param inUse The colors in use, to take one again.
     * @since 11.0.0
     */
    public void show(int shown, boolean limit, List<Integer> inUse)
    {
        final int before = color;
        color = shown;
        shade.setBackground(new Color(shown));
        showing = true;
        for (int i = 0; i < sliders.length; i++)
        {
            final int value = shown >> (sliders.length - 1 - i) * BITS & COMPONENT_MASK;
            if (limit != limited || sliders[i].getMaximum() == 0)
            {
                sliders[i].setMaximum(limit ? STEPS : COMPONENT_MASK);
            }
            final int step = limit ? (int) Math.round(value / (double) STEP) : value;
            if (!sliders[i].getValueIsAdjusting() || before != shown)
            {
                sliders[i].setValue(step);
            }
        }
        showing = false;
        limited = limit;
        digits.setText(ColorDigits.format(shown));
        if (!colors.equals(inUse))
        {
            colors = inUse;
            used.removeAll();
            for (final Integer one : inUse)
            {
                used.add(create(one.intValue()));
            }
            used.revalidate();
        }
    }

    /**
     * Create the button of a color in use.
     * 
     * @param one The color.
     * @return The button.
     */
    private JButton create(int one)
    {
        final JButton button = new JButton(new ColorSquare(SMALL - GAP, one, false));
        button.setPreferredSize(new Dimension(SMALL, SMALL));
        button.setMargin(new Insets(0, 0, 0, 0));
        button.setToolTipText("Take " + ColorDigits.format(one));
        button.getAccessibleContext().setAccessibleName("Take the color " + ColorDigits.format(one));
        button.addActionListener(event -> listener.change(one, false));
        return button;
    }

    /**
     * Take the move of a slider.
     * 
     * @param slider The slider.
     */
    private void slide(JSlider slider)
    {
        if (!showing)
        {
            int next = 0;
            for (final JSlider one : sliders)
            {
                next = next << BITS | (limited ? one.getValue() * STEP : one.getValue());
            }
            if (next != color || !slider.getValueIsAdjusting())
            {
                listener.change(next, slider.getValueIsAdjusting());
            }
        }
    }

    /**
     * Take the digits typed.
     */
    private void type()
    {
        try
        {
            final int typed = ColorDigits.parse(digits.getText().trim());
            listener.change(limited ? ColorDigits.limit(typed) : typed, false);
        }
        catch (final IllegalArgumentException exception)
        {
            System.getLogger(ColorPicker.class.getName()).log(System.Logger.Level.DEBUG, "Not a color", exception);
            digits.setText(ColorDigits.format(color));
        }
    }

    /**
     * Takes the color chosen.
     * 
     * @since 11.0.0
     */
    @FunctionalInterface
    public interface Listener
    {
        /**
         * Take a color.
         * 
         * @param color The color, {@code 0xRRGGBB}.
         * @param held {@code true} while a slider is dragged.
         * @since 11.0.0
         */
        void change(int color, boolean held);
    }

    /**
     * A square of a color.
     */
    @SuppressWarnings("serial")
    private static final class Swatch extends JPanel
    {
        /**
         * Create a square.
         * 
         * @param side Its side.
         */
        Swatch(int side)
        {
            super();
            setPreferredSize(new Dimension(side, side));
            setBorder(BorderFactory.createLineBorder(UIManager.getColor("Component.borderColor")));
        }

        @Override
        protected void paintComponent(Graphics g)
        {
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }
}
