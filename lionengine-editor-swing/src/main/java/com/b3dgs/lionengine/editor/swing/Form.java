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
import java.awt.Color;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

/**
 * A form: titled sections of rows, each a label and the editor of a value. An editor reads its value when it is added
 * and at each {@link #refresh()}, without telling a change, so that a form follows the undo of the editor while the
 * focus stays where it is. Every label names its editor for the screen readers, its tool tip says what it does. Swing
 * event thread only.
 * 
 * @since 11.0.0
 */
// CHECKSTYLE OFF: ClassDataAbstractionCoupling
public final class Form
// CHECKSTYLE ON: ClassDataAbstractionCoupling
{
    /** Space around a row. */
    private static final int GAP = 3;
    /** Space before a section. */
    private static final int SECTION = 10;
    /** Space around the form. */
    private static final int MARGIN = 8;
    /** Columns of the field of a number. */
    private static final int DIGITS = 6;
    /** Color of a text that only helps. */
    private static final String QUIET = "Label.disabledForeground";
    /** Step of the scroll bar. */
    private static final int SCROLL = 16;
    /** Width of a text that wraps, in the unit of the look and feel. */
    private static final int WRAP = 210;

    /** The rows. */
    private final JPanel rows = new JPanel(new GridBagLayout());
    /** The form, which scrolls. */
    private final JComponent component;
    /** What shows each value again. */
    private final List<Runnable> refreshes = new ArrayList<>();
    /** The next row. */
    private int row;
    /** {@code true} while the values are shown, not changed by the user. */
    private boolean showing;

    /**
     * Create an empty form.
     * 
     * @since 11.0.0
     */
    public Form()
    {
        super();
        rows.setBorder(BorderFactory.createEmptyBorder(MARGIN, MARGIN, MARGIN, MARGIN));
        final JPanel top = new JPanel(new BorderLayout());
        top.add(rows, BorderLayout.NORTH);
        final JScrollPane scroll = new JScrollPane(top);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(SCROLL);
        component = scroll;
    }

    /**
     * Get the component of the form.
     * 
     * @return The component.
     * @since 11.0.0
     */
    public JComponent getComponent()
    {
        return component;
    }

    /**
     * Get the panel that holds the rows.
     * 
     * @return The panel.
     * @since 11.0.0
     */
    public JComponent getRows()
    {
        return rows;
    }

    /**
     * Remove every row.
     * 
     * @since 11.0.0
     */
    public void clear()
    {
        rows.removeAll();
        refreshes.clear();
        row = 0;
        rows.revalidate();
        rows.repaint();
    }

    /**
     * Show the values again.
     * 
     * @since 11.0.0
     */
    public void refresh()
    {
        final boolean before = showing;
        showing = true;
        try
        {
            refreshes.forEach(Runnable::run);
        }
        finally
        {
            showing = before;
        }
    }

    /**
     * Show something more each time the values are shown again.
     * 
     * @param refresh Shows it.
     * @since 11.0.0
     */
    public void onRefresh(Runnable refresh)
    {
        refreshes.add(refresh);
    }

    /**
     * Add the title of the form.
     * 
     * @param icon The picture, {@code null} for none.
     * @param title The title.
     * @param about What it is, empty for nothing.
     * @since 11.0.0
     */
    public void addTitle(Icon icon, String title, String about)
    {
        final JLabel label = new JLabel(title, icon, SwingConstants.LEADING);
        label.setFont(label.getFont().deriveFont(Font.BOLD, (float) (label.getFont().getSize2D() + 2.0)));
        label.setIconTextGap(MARGIN);
        addWide(label, 0);
        if (!about.isEmpty())
        {
            addNote(about);
        }
    }

    /**
     * Add the title of a section.
     * 
     * @param title The title.
     * @since 11.0.0
     */
    public void addSection(String title)
    {
        final JLabel label = new JLabel(title);
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        label.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, getColor("Component.borderColor")));
        addWide(label, SECTION);
    }

    /**
     * Add a text over the whole width.
     * 
     * @param text The text.
     * @since 11.0.0
     */
    public void addNote(String text)
    {
        final JLabel label = new JLabel("<html><div style='width:" + WRAP + "px'>" + escape(text) + "</div></html>");
        label.setForeground(getColor(QUIET));
        addWide(label, 0);
    }

    /**
     * Add a button over the whole width.
     * 
     * @param icon The icon.
     * @param text The text.
     * @param tip The tool tip.
     * @param action What it does.
     * @return The button.
     * @since 11.0.0
     */
    public JButton addButton(Icon icon, String text, String tip, Runnable action)
    {
        final JButton button = new JButton(text, icon);
        button.setToolTipText(tip);
        button.addActionListener(event -> action.run());
        addWide(button, 0);
        return button;
    }

    /**
     * Add a number.
     * 
     * @param label The label.
     * @param number What the number is.
     * @param value Gives the value.
     * @param change Takes the value changed by the user.
     * @return The editor.
     * @since 11.0.0
     */
    public JSpinner addNumber(String label, FormNumber number, DoubleSupplier value, DoubleConsumer change)
    {
        final JSpinner spinner = new JSpinner(new SpinnerNumberModel(number.clamp(value.getAsDouble()),
                                                                     number.min(),
                                                                     number.max(),
                                                                     number.step()));
        final JSpinner.NumberEditor editor = new JSpinner.NumberEditor(spinner, number.getPattern());
        editor.getTextField().setColumns(DIGITS);
        spinner.setEditor(editor);
        addRow(label, number.tip(), spinner, number.unit());
        refreshes.add(() -> spinner.setValue(Double.valueOf(number.clamp(value.getAsDouble()))));
        spinner.addChangeListener(event ->
        {
            if (!showing)
            {
                change.accept(((Number) spinner.getValue()).doubleValue());
            }
        });
        return spinner;
    }

    /**
     * Add a choice.
     * 
     * @param label The label.
     * @param tip The tool tip.
     * @param choices The names of the choices.
     * @param value Gives the index of the choice, below 0 for none.
     * @param change Takes the index chosen by the user.
     * @return The editor.
     * @since 11.0.0
     */
    public JComboBox<String> addChoice(String label,
                                       String tip,
                                       List<String> choices,
                                       IntSupplier value,
                                       IntConsumer change)
    {
        final JComboBox<String> box = new JComboBox<>(choices.toArray(String[]::new));
        box.setSelectedIndex(value.getAsInt() < choices.size() ? value.getAsInt() : -1);
        addRow(label, tip, box, "");
        refreshes.add(() -> box.setSelectedIndex(value.getAsInt() < choices.size() ? value.getAsInt() : -1));
        box.addActionListener(event ->
        {
            if (!showing && box.getSelectedIndex() >= 0)
            {
                change.accept(box.getSelectedIndex());
            }
        });
        return box;
    }

    /**
     * Add a box to tick.
     * 
     * @param label The label.
     * @param tip The tool tip.
     * @param value Gives the value.
     * @param change Takes the value changed by the user.
     * @return The editor.
     * @since 11.0.0
     */
    public JCheckBox addCheck(String label, String tip, BooleanSupplier value, Consumer<Boolean> change)
    {
        final JCheckBox box = new JCheckBox(label, value.getAsBoolean());
        box.setToolTipText(tip.isEmpty() ? null : tip);
        addWide(box, 0);
        refreshes.add(() -> box.setSelected(value.getAsBoolean()));
        box.addActionListener(event -> change.accept(Boolean.valueOf(box.isSelected())));
        return box;
    }

    /**
     * Add a row of a label and an editor.
     * 
     * @param label The label.
     * @param tip The tool tip, empty for none.
     * @param editor The editor.
     * @param unit The unit after the editor, empty for none.
     * @since 11.0.0
     */
    public void addRow(String label, String tip, JComponent editor, String unit)
    {
        final JLabel name = new JLabel(label);
        name.setLabelFor(editor);
        name.setToolTipText(tip.isEmpty() ? null : tip);
        editor.setToolTipText(tip.isEmpty() ? null : tip);
        editor.setName(label);
        editor.getAccessibleContext().setAccessibleName(unit.isEmpty() ? label : label + ", " + unit);
        final GridBagConstraints place = new GridBagConstraints();
        place.gridy = row;
        place.insets = new Insets(GAP, 0, GAP, MARGIN);
        place.anchor = GridBagConstraints.LINE_START;
        rows.add(name, place);
        place.fill = GridBagConstraints.HORIZONTAL;
        place.weightx = 1.0;
        place.gridwidth = unit.isEmpty() ? 2 : 1;
        place.insets = new Insets(GAP, 0, GAP, unit.isEmpty() ? 0 : GAP);
        rows.add(editor, place);
        if (!unit.isEmpty())
        {
            place.weightx = 0.0;
            place.insets = new Insets(GAP, 0, GAP, 0);
            final JLabel after = new JLabel(unit);
            after.setForeground(getColor(QUIET));
            rows.add(after, place);
        }
        row++;
    }

    /**
     * Add a component over the whole width.
     * 
     * @param wide The component.
     * @param before The space before it.
     * @since 11.0.0
     */
    public void addWide(JComponent wide, int before)
    {
        final GridBagConstraints place = new GridBagConstraints();
        place.gridy = row;
        place.gridwidth = GridBagConstraints.REMAINDER;
        place.fill = GridBagConstraints.HORIZONTAL;
        place.weightx = 1.0;
        place.insets = new Insets(before + GAP, 0, GAP, 0);
        rows.add(wide, place);
        row++;
    }

    /**
     * Get a color of the look and feel.
     * 
     * @param key Its key.
     * @return The color, grey when it has none.
     */
    private static Color getColor(String key)
    {
        final Color color = UIManager.getColor(key);
        return color == null ? Color.GRAY : color;
    }

    /**
     * Escape a text shown as HTML.
     * 
     * @param text The text.
     * @return The text, without tag.
     */
    private static String escape(String text)
    {
        return text.replace("&", "&amp;").replace("<", "&lt;");
    }
}
