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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JSpinner;

import org.junit.jupiter.api.Test;

/**
 * Test a form and its numbers.
 */
final class FormTest
{
    /** What the user changed. */
    private final List<Object> changes = new ArrayList<>();
    /** The value shown. */
    private int value = 2;

    /**
     * Test that the editors tell the changes of the user, and none when the values are shown again.
     */
    @Test
    void testChanges()
    {
        final Form form = new Form();
        final FormNumber number = FormNumber.whole(0, 9, "px", "The size");
        final JSpinner spinner = form.addNumber("Size", number, () -> value, changes::add);
        final JComboBox<String> box = form.addChoice("Kind", "", List.of("a", "b", "c"), () -> value, changes::add);
        final JCheckBox check = form.addCheck("Shown", "", () -> value > 5, changes::add);
        assertEquals(2.0, spinner.getValue());
        assertEquals(2, box.getSelectedIndex());

        value = 8;
        form.refresh();
        assertEquals(8.0, spinner.getValue());
        assertEquals(-1, box.getSelectedIndex());
        assertTrue(check.isSelected());
        assertEquals(List.of(), changes);

        spinner.setValue(Double.valueOf(4.0));
        box.setSelectedIndex(1);
        check.doClick();
        assertEquals(List.of(4.0, 1, false), changes);
    }

    /**
     * Test that a label names its editor for the screen readers, and that a form is emptied.
     */
    @Test
    void testLabels()
    {
        final Form form = new Form();
        form.addTitle(null, "Title", "About it");
        form.addSection("Section");
        final JSpinner spinner = form.addNumber("Size", FormNumber.whole(0, 9, "", ""), () -> value, changes::add);
        form.addButton(null, "Do", "Does it", () -> changes.add("done")).doClick();
        assertEquals(List.of("done"), changes);
        assertSame(spinner,
                   ToolBench.findAll(form.getRows(), JLabel.class)
                            .stream()
                            .filter(label -> "Size".equals(label.getText()))
                            .findFirst()
                            .orElseThrow()
                            .getLabelFor());

        form.clear();
        assertEquals(0, form.getRows().getComponentCount());
        assertEquals(9.0, FormNumber.whole(0, 9, "", "").clamp(12.0));
    }
}
