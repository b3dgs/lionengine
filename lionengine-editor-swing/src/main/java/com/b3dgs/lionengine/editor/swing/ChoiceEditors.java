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
import java.util.List;

import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;

/**
 * The components of the values chosen (desktop-editor.md, "Widgets by kind"): a {@code BOOLEAN} (a check box), a
 * {@code CHOICE} (a combo box of its values), a {@code UNION} (a combo box of its forms, a change of form one
 * {@code replace}), a group of alternatives (radio buttons, a change one group), and the label of a value only shown (a
 * registered object without schema, an inspector of an extension not bound).
 */
final class ChoiceEditors
{
    /** The separator of the name of a radio button and its index. */
    static final String INDEX = "#";

    /**
     * Creates the component of a value chosen.
     *
     * @param panel The inspector.
     * @param row The row, of kind {@code BOOLEAN}, {@code CHOICE}, {@code UNION} or {@code ALTERNATIVES}.
     * @return The component, named by the key of the row.
     */
    static JComponent create(InspectorPanel panel, InspectorRow row)
    {
        return switch (row.getKind())
        {
            case BOOLEAN -> createBoolean(panel, row);
            case CHOICE -> createChoice(panel, row);
            case UNION -> createUnion(panel, row);
            default -> createAlternatives(panel, row);
        };
    }

    /**
     * Creates the label of a value only shown.
     *
     * @param row The row.
     * @param tooltip The tooltip.
     * @return The label, named by the key of the row.
     */
    static JComponent createLabel(InspectorRow row, String tooltip)
    {
        final JLabel label = new JLabel(TextEditors.getText(row));
        label.setName(InspectorPanel.key(row));
        label.setToolTipText(tooltip);
        return label;
    }

    /**
     * Creates the check box of a boolean.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return The check box.
     */
    private static JComponent createBoolean(InspectorPanel panel, InspectorRow row)
    {
        final JsonValue value = row.getValue();
        final boolean selected = value == null ? Boolean.TRUE.equals(row.getDefault()) : value.asBoolean();
        final JCheckBox box = new JCheckBox();
        box.setName(InspectorPanel.key(row));
        box.setSelected(selected);
        box.addActionListener(event -> panel.postValue(row, Boolean.valueOf(box.isSelected())));
        return box;
    }

    /**
     * Creates the combo box of a choice.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return The combo box.
     */
    private static JComponent createChoice(InspectorPanel panel, InspectorRow row)
    {
        final String shown = TextEditors.getText(row);
        final JComboBox<String> box = createCombo(row, row.getChoices());
        box.setSelectedItem(shown);
        box.addActionListener(event ->
        {
            final Object selected = box.getSelectedItem();
            if (selected != null && !selected.equals(shown))
            {
                panel.postValue(row, selected.toString());
            }
        });
        return box;
    }

    /**
     * Creates the combo box of the forms of a union.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return The combo box.
     */
    private static JComponent createUnion(InspectorPanel panel, InspectorRow row)
    {
        final JComboBox<String> box = createCombo(row, row.getChoices());
        box.setSelectedIndex(row.getForm());
        box.addActionListener(event ->
        {
            final int form = box.getSelectedIndex();
            if (form >= 0 && form != row.getForm())
            {
                panel.post(row, model -> model.setForm(row, form, panel.getDialogs()));
            }
        });
        return box;
    }

    /**
     * Creates the radio buttons of a group of alternatives.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return The panel of the buttons, each named by the key of the row, {@link #INDEX} and its index.
     */
    private static JComponent createAlternatives(InspectorPanel panel, InspectorRow row)
    {
        final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.setName(InspectorPanel.key(row));
        final ButtonGroup group = new ButtonGroup();
        final List<String> choices = row.getChoices();
        for (int i = 0; i < choices.size(); i++)
        {
            final int alternative = i;
            final JRadioButton button = new JRadioButton(choices.get(i), i == row.getForm());
            button.setName(InspectorPanel.key(row) + INDEX + i);
            button.addActionListener(event ->
            {
                if (alternative != row.getForm())
                {
                    panel.post(row, model -> model.setAlternative(row, alternative, panel.getDialogs()));
                }
            });
            group.add(button);
            buttons.add(button);
        }
        return buttons;
    }

    /**
     * Creates a combo box of values.
     *
     * @param row The row.
     * @param values The values.
     * @return The combo box, named by the key of the row.
     */
    private static JComboBox<String> createCombo(InspectorRow row, List<String> values)
    {
        final JComboBox<String> box = new JComboBox<>(values.toArray(String[]::new));
        box.setName(InspectorPanel.key(row));
        return box;
    }

    /**
     * Private constructor.
     */
    private ChoiceEditors()
    {
        throw new UnsupportedOperationException();
    }
}
