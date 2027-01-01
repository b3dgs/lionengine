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

import javax.swing.JLabel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

/**
 * The length typed of a text and its bounds (ADR-0340 decision 2), counted in characters (code points), updated at
 * each keystroke.
 */
final class LengthLabel implements DocumentListener
{
    /** The suffix of the name of the label. */
    static final String LENGTH = "#length";

    /**
     * Shows the length of a text field.
     *
     * @param field The field, named.
     * @param min The minimum length, {@code 0} if none.
     * @param max The maximum length, {@link Integer#MAX_VALUE} if none.
     * @return The label, named by the field and {@link #LENGTH}.
     */
    static JLabel create(JTextComponent field, int min, int max)
    {
        final LengthLabel length = new LengthLabel(field, min, max);
        field.getDocument().addDocumentListener(length);
        length.update();
        return length.label;
    }

    /**
     * Returns the text of a length and its bounds.
     *
     * @param length The length.
     * @param min The minimum length, {@code 0} if none.
     * @param max The maximum length, {@link Integer#MAX_VALUE} if none.
     * @return The length, then its minimum and maximum when given.
     */
    static String getText(int length, int min, int max)
    {
        final StringBuilder text = new StringBuilder().append(length);
        if (min > 0)
        {
            text.append(", min ").append(min);
        }
        if (max < Integer.MAX_VALUE)
        {
            text.append(", max ").append(max);
        }
        return text.toString();
    }

    /** The field. */
    private final JTextComponent field;
    /** The minimum length. */
    private final int min;
    /** The maximum length. */
    private final int max;
    /** The label. */
    private final JLabel label = new JLabel();

    /**
     * Creates the length of a field.
     *
     * @param field The field.
     * @param min The minimum length.
     * @param max The maximum length.
     */
    private LengthLabel(JTextComponent field, int min, int max)
    {
        super();
        this.field = field;
        this.min = min;
        this.max = max;
        label.setName(field.getName() + LENGTH);
    }

    /**
     * Shows the length of the text, nothing when it has no maximum and is long enough.
     */
    private void update()
    {
        final String text = field.getText();
        final int length = text.codePointCount(0, text.length());
        final boolean told = max < Integer.MAX_VALUE || length < min;
        label.setText(told ? getText(length, min, max) : "");
    }

    @Override
    public void insertUpdate(DocumentEvent event)
    {
        update();
    }

    @Override
    public void removeUpdate(DocumentEvent event)
    {
        update();
    }

    @Override
    public void changedUpdate(DocumentEvent event)
    {
        update();
    }
}
