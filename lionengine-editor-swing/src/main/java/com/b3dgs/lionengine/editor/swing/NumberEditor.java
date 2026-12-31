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
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.editor.inspector.InspectorRow;

/**
 * The component of a number (an {@code INTEGER}, a {@code LONG}, a {@code REAL}, a range written as one number):
 * a spinner of the step of its row, bounded by its minimum and maximum, its text with the decimals of the step; with
 * both bounds, a slider over the whole steps of the range beside it. A value typed is posted when confirmed or left;
 * a spinner arrow held ({@link SpinnerGesture}) and a slider dragged are one gesture, one undo step (desktop-editor.md,
 * "Widgets by kind").
 */
final class NumberEditor
{
    /** The suffix of the name of the slider. */
    static final String SLIDER = "#slider";
    /** The digit of the pattern of the text of the spinner. */
    private static final String ZERO = "0";
    /** The decimals always written. */
    private static final int DECIMALS = 2;
    /** The columns of the text of the spinner. */
    private static final int COLUMNS = 6;

    /**
     * Creates the component of a number row.
     *
     * @param panel The inspector.
     * @param row The row.
     * @return The component: the spinner, named by the key of the row, and its slider.
     */
    static JComponent create(InspectorPanel panel, InspectorRow row)
    {
        final NumberEditor editor = new NumberEditor(panel, row);
        editor.spinner.addChangeListener(event -> editor.onSpinner());
        SpinnerGesture.install(editor.spinner, panel);
        if (editor.track != null)
        {
            editor.track.addChangeListener(event -> editor.onSlider());
        }
        return editor.component;
    }

    /**
     * Returns the parameter of the number of a row.
     *
     * @param row The row.
     * @return The element of a range, the parameter otherwise.
     */
    private static Parameter<?> number(InspectorRow row)
    {
        final Parameter<?> parameter = row.getParameter();
        return parameter.getType() == Parameter.Type.RANGE ? parameter.getElement() : parameter;
    }

    /**
     * Returns the value shown by a row.
     *
     * @param row The row.
     * @return The value written, else its default (infinite when it is), else its minimum, else {@code 0}.
     */
    private static Number valueOf(InspectorRow row)
    {
        final JsonValue value = row.getValue();
        final Number shown;
        if (value != null && value.getKind() == JsonValue.Kind.LONG)
        {
            shown = Long.valueOf(value.asLong());
        }
        else if (value != null && value.getKind() == JsonValue.Kind.DOUBLE)
        {
            shown = Double.valueOf(value.asDouble());
        }
        else if (row.getDefault() instanceof final Number number)
        {
            shown = number;
        }
        else
        {
            shown = row.getMin() == null ? Long.valueOf(0L) : row.getMin();
        }
        return shown;
    }

    /**
     * Returns the position of the slider of a value.
     *
     * @param value The value.
     * @param min The minimum of the slider.
     * @param step The step.
     * @param count The maximum of the slider.
     * @return The whole steps from the minimum, within the slider.
     */
    private static int position(BigDecimal value, BigDecimal min, BigDecimal step, int count)
    {
        final BigDecimal steps = value.subtract(min).divide(step, 0, RoundingMode.HALF_UP);
        return (int) Math.clamp(steps.longValue(), 0L, count);
    }

    /**
     * Returns a number as a decimal.
     *
     * @param number The number, {@code null} for none.
     * @return The decimal, {@code 0} for {@code null} or a value that is not finite.
     */
    private static BigDecimal decimal(Number number)
    {
        final BigDecimal decimal;
        if (number == null || !Double.isFinite(number.doubleValue()))
        {
            decimal = BigDecimal.ZERO;
        }
        else if (number instanceof Double || number instanceof Float)
        {
            decimal = BigDecimal.valueOf(number.doubleValue());
        }
        else
        {
            decimal = BigDecimal.valueOf(number.longValue());
        }
        return decimal;
    }

    /** The inspector. */
    private final InspectorPanel panel;
    /** The row. */
    private final InspectorRow row;
    /** Whether the number is a real. */
    private final boolean real;
    /** The step. */
    private final BigDecimal step;
    /** The minimum of the slider, {@code null} without slider. */
    private final BigDecimal min;
    /** The spinner. */
    private final JSpinner spinner;
    /** The slider, {@code null} without both bounds. */
    private final JSlider track;
    /** The component. */
    private final JPanel component = new JPanel(new BorderLayout());
    /** The value last shown or posted. */
    private Number last;
    /** Whether a component is being updated by the other one. */
    private boolean updating;

    /**
     * Creates the component of a number row, its listeners not added.
     *
     * @param panel The inspector.
     * @param row The row.
     */
    private NumberEditor(InspectorPanel panel, InspectorRow row)
    {
        this.panel = panel;
        this.row = row;
        real = number(row).getType() == Parameter.Type.REAL;
        step = row.getStep() == null ? BigDecimal.ONE : row.getStep();
        final Number initial = valueOf(row);
        final boolean finite = Double.isFinite(initial.doubleValue());
        final BigDecimal value = decimal(initial);
        last = finite ? box(value) : Double.valueOf(initial.doubleValue());
        spinner = new JSpinner(createModel(last, finite));
        spinner.setName(InspectorPanel.key(row));
        format();
        final Number low = row.getMin();
        final Number high = row.getMax();
        final int count = steps(low, high);
        if (count > 0)
        {
            min = decimal(low);
            track = new JSlider(0, count, position(value, min, step, count));
            track.setName(InspectorPanel.key(row) + SLIDER);
            component.add(spinner, BorderLayout.LINE_START);
            component.add(track, BorderLayout.CENTER);
        }
        else
        {
            min = null;
            track = null;
            component.add(spinner, BorderLayout.CENTER);
        }
    }

    /**
     * Posts the value of the spinner, the slider updated.
     */
    private void onSpinner()
    {
        if (!updating)
        {
            final Number value = (Number) spinner.getValue();
            if (track != null)
            {
                updating = true;
                track.setValue(position(decimal(value), min, step, track.getMaximum()));
                updating = false;
            }
            post(value);
        }
    }

    /**
     * Posts the value of the slider, the spinner updated: a drag is a held gesture, its end released.
     */
    private void onSlider()
    {
        if (!updating)
        {
            final Number value = box(min.add(step.multiply(BigDecimal.valueOf(track.getValue()))));
            updating = true;
            spinner.setValue(value);
            updating = false;
            final boolean adjusting = track.getValueIsAdjusting();
            if (adjusting && !panel.isHeld())
            {
                panel.hold();
            }
            post(value);
            if (!adjusting)
            {
                panel.release();
            }
        }
    }

    /**
     * Posts a value when it differs from the last one.
     *
     * @param value The value.
     */
    private void post(Number value)
    {
        if (!value.equals(last))
        {
            last = value;
            panel.postValue(row, value);
        }
    }

    /**
     * Creates the model of the spinner.
     *
     * @param value The value shown, as the spinner holds it.
     * @param finite {@code false} for an infinite default, shown without bounds.
     * @return The model, without bounds when the value is outside them.
     */
    private SpinnerNumberModel createModel(Number value, boolean finite)
    {
        final Number low = row.getMin();
        final Number high = row.getMax();
        final BigDecimal shown = decimal(value);
        final boolean above = low == null || decimal(low).compareTo(shown) <= 0;
        final boolean below = high == null || decimal(high).compareTo(shown) >= 0;
        final boolean inside = finite && above && below;
        final Comparable<?> minimum = inside && low != null ? (Comparable<?>) box(decimal(low)) : null;
        final Comparable<?> maximum = inside && high != null ? (Comparable<?>) box(decimal(high)) : null;
        return new SpinnerNumberModel(value, minimum, maximum, box(step));
    }

    /**
     * Sets the text of the spinner: the decimals of the step, a dot as separator, no grouping.
     */
    private void format()
    {
        final JSpinner.NumberEditor editor = new JSpinner.NumberEditor(spinner, pattern());
        editor.getFormat().setDecimalFormatSymbols(DecimalFormatSymbols.getInstance(Locale.ROOT));
        editor.getTextField().setColumns(COLUMNS);
        spinner.setEditor(editor);
        editor.getTextField().setValue(spinner.getValue());
    }

    /**
     * Returns the pattern of the text of the spinner.
     *
     * @return {@code 0} for an integer or a step without decimals, else {@code 0.} and a digit per decimal, those after
     *         {@link #DECIMALS} left out while they are zero.
     */
    private String pattern()
    {
        final int decimals = real ? Math.max(0, step.stripTrailingZeros().scale()) : 0;
        final int kept = Math.min(decimals, DECIMALS);
        return decimals == 0 ? ZERO : ZERO + "." + ZERO.repeat(kept) + "#".repeat(decimals - kept);
    }

    /**
     * Returns the number of whole steps between the bounds.
     *
     * @param low The minimum, {@code null} if none.
     * @param high The maximum, {@code null} if none.
     * @return The number of steps, {@code 0} without both finite bounds or when it does not fit an {@code int}.
     */
    private int steps(Number low, Number high)
    {
        int count = 0;
        final boolean bounded = low != null && high != null;
        if (bounded && Double.isFinite(low.doubleValue()) && Double.isFinite(high.doubleValue()))
        {
            final BigDecimal steps = decimal(high).subtract(decimal(low)).divide(step, 0, RoundingMode.FLOOR);
            if (steps.signum() > 0 && steps.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) <= 0)
            {
                count = steps.intValue();
            }
        }
        return count;
    }

    /**
     * Returns a decimal as the spinner holds it.
     *
     * @param value The decimal.
     * @return A {@link Double} for a real, a {@link Long} otherwise.
     */
    private Number box(BigDecimal value)
    {
        final Number boxed;
        if (real)
        {
            boxed = Double.valueOf(value.doubleValue());
        }
        else
        {
            boxed = Long.valueOf(value.longValue());
        }
        return boxed;
    }
}
