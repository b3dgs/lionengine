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
package com.b3dgs.lionengine.edit.live;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import com.b3dgs.lionengine.JsonObject;
import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;
import com.b3dgs.lionengine.edit.FieldPath;
import com.b3dgs.lionengine.edit.JsonValues;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.ui.Choice;
import com.b3dgs.lionengine.ui.Label;
import com.b3dgs.lionengine.ui.Slider;
import com.b3dgs.lionengine.ui.Stepper;
import com.b3dgs.lionengine.ui.Toggle;
import com.b3dgs.lionengine.ui.Widget;

/**
 * The widget of a value of a page of the inspector, built from the schema of its parameter, and the operation of its
 * change (ADR-0335 decision 3, ADR-0354).
 *
 * <p>
 * The widget by the type of the parameter: an {@code INTEGER} or a {@code LONG} with a minimum and a maximum in the
 * {@code int} range, a {@link Slider} of the declared step ({@code 1} without one); a {@code REAL} with a minimum and a
 * maximum, a {@link Slider} over the whole steps of the declared step ({@value #REAL_DIVISIONS}th of the range without
 * one), its value text the real; a number without both bounds (or a {@code LONG} outside the {@code int} range), a
 * {@link Stepper} of the declared step ({@code 1} for an integer, {@value #REAL_STEP} for a real without one), clamped
 * to the bound it has; a {@code BOOLEAN}, a {@link Toggle}; a {@code CHOICE}, a {@link Choice} of its values; any other
 * type, and a number whose minimum is not below its maximum, a {@link Label} showing the value, not changed.
 * </p>
 *
 * <p>
 * The value is a member of the object of the file or of a trait, or a member or an item below one ({@link FieldPath}:
 * {@code speed.min}, the parameter being then the member of the group or the element of the range or the list). It is
 * read through its path ({@link #refresh(JsonObject)}, at each new revision of the document) and written by one group
 * of one operation per change ({@link #change(JsonObject)}), the rule of a field of {@code edit} ({@link FieldPath},
 * ADR-0360): a {@code replace} of its pointer when it is written, an {@code add} of the first level not written
 * otherwise, labeled by the name of the row. A real is written rounded to the decimals of its step. Runtime
 * thread only; a refresh and a change allocate (the value text), at the rate of the changes.
 * </p>
 */
final class ParameterWidget
{
    /** Value text of a toggle off. */
    static final String OFF = "OFF";
    /** Value text of a toggle on. */
    static final String ON = "ON";
    /** Number of steps of a real slider without declared step. */
    static final int REAL_DIVISIONS = 100;
    /** Step of a real stepper without declared step. */
    static final double REAL_STEP = 0.1;

    /** Kind of an integer slider. */
    private static final int SLIDER = 0;
    /** Kind of a real slider over whole steps. */
    private static final int REAL_SLIDER = 1;
    /** Kind of a stepper. */
    private static final int STEPPER = 2;
    /** Kind of a toggle. */
    private static final int TOGGLE = 3;
    /** Kind of a choice. */
    private static final int CHOICE = 4;
    /** Kind of a label, not changed. */
    private static final int LABEL = 5;
    /** Value text of an object. */
    private static final String OBJECT_TEXT = "{...}";
    /** Value text of an array. */
    private static final String ARRAY_TEXT = "[...]";
    /** The largest {@code int}, as a decimal. */
    private static final BigDecimal INT_MAX = BigDecimal.valueOf(Integer.MAX_VALUE);
    /** The smallest {@code int}, as a decimal. */
    private static final BigDecimal INT_MIN = BigDecimal.valueOf(Integer.MIN_VALUE);

    /**
     * Returns a number as a decimal.
     *
     * @param number The number, of the value type of its parameter.
     * @return The decimal, {@code null} for {@code null} or a real not finite.
     */
    private static BigDecimal decimal(Object number)
    {
        final BigDecimal decimal;
        if (number instanceof Double real)
        {
            decimal = Double.isFinite(real.doubleValue()) ? BigDecimal.valueOf(real.doubleValue()) : null;
        }
        else
        {
            decimal = number instanceof Number integer ? BigDecimal.valueOf(integer.longValue()) : null;
        }
        return decimal;
    }

    /**
     * Tells whether a decimal is a whole number in the {@code int} range.
     *
     * @param value The decimal.
     * @return {@code true} if it fits an {@code int}.
     */
    private static boolean fitsInt(BigDecimal value)
    {
        return value.compareTo(INT_MIN) >= 0 && value.compareTo(INT_MAX) <= 0;
    }

    /**
     * Returns the step of a number parameter.
     *
     * @param parameter The parameter.
     * @param range The range of a bounded real slider, {@code null} otherwise.
     * @return The declared step, or {@code range / 100}, or {@code 1} for an integer, {@value #REAL_STEP} for a real.
     */
    private static BigDecimal stepOf(Parameter<?> parameter, BigDecimal range)
    {
        final BigDecimal declared = decimal(parameter.getStep());
        final BigDecimal step;
        if (declared != null)
        {
            step = declared;
        }
        else if (range != null)
        {
            step = range.divide(BigDecimal.valueOf(REAL_DIVISIONS));
        }
        else
        {
            step = parameter.getType() == Parameter.Type.REAL ? BigDecimal.valueOf(REAL_STEP) : BigDecimal.ONE;
        }
        return step;
    }

    /**
     * Returns the kind of the widget of a number parameter with both bounds.
     *
     * @param parameter The parameter.
     * @param min The minimum.
     * @param max The maximum, above the minimum.
     * @return The kind.
     */
    private static int boundedKind(Parameter<?> parameter, BigDecimal min, BigDecimal max)
    {
        final int kind;
        if (parameter.getType() == Parameter.Type.REAL)
        {
            final BigDecimal range = max.subtract(min);
            final BigDecimal divisions = range.divide(stepOf(parameter, range), 0, RoundingMode.FLOOR);
            kind = divisions.signum() > 0 && fitsInt(divisions) ? REAL_SLIDER : STEPPER;
        }
        else
        {
            final boolean fits = fitsInt(min) && fitsInt(max) && fitsInt(stepOf(parameter, null));
            kind = fits ? SLIDER : STEPPER;
        }
        return kind;
    }

    /**
     * Returns the kind of the widget of a parameter.
     *
     * @param parameter The parameter.
     * @return The kind.
     */
    private static int kindOf(Parameter<?> parameter)
    {
        final Parameter.Type type = parameter.getType();
        final int kind;
        if (FieldPath.isNumber(type))
        {
            final BigDecimal min = decimal(parameter.getMin());
            final BigDecimal max = decimal(parameter.getMax());
            if (min == null || max == null)
            {
                kind = STEPPER;
            }
            else
            {
                kind = min.compareTo(max) < 0 ? boundedKind(parameter, min, max) : LABEL;
            }
        }
        else if (type == Parameter.Type.BOOLEAN)
        {
            kind = TOGGLE;
        }
        else
        {
            kind = type == Parameter.Type.CHOICE ? CHOICE : LABEL;
        }
        return kind;
    }

    /**
     * Returns the text of a value shown by a label.
     *
     * @param value The value.
     * @return Its text: a string, a number, a boolean, {@value #OBJECT_TEXT}, {@value #ARRAY_TEXT} or {@code null}.
     */
    private static String describe(JsonValue value)
    {
        return switch (value.getKind())
        {
            case STRING -> value.asString();
            case LONG -> Long.toString(value.asLong());
            case DOUBLE -> Double.toString(value.asDouble());
            case BOOLEAN -> Boolean.toString(value.asBoolean());
            case OBJECT -> OBJECT_TEXT;
            case ARRAY -> ARRAY_TEXT;
            default -> "null";
        };
    }

    /**
     * Returns the text of a decimal.
     *
     * @param value The decimal.
     * @return The plain text without trailing zeros.
     */
    private static String text(BigDecimal value)
    {
        return value.stripTrailingZeros().toPlainString();
    }

    /** The parameter of the value. */
    private final Parameter<?> parameter;
    /** The place of the value in the document. */
    private final FieldPath path;
    /** The registry id of the trait of the parameter, {@code null} for a parameter of the file. */
    private final String trait;
    /** The kind of the widget. */
    private final int kind;
    /** The step of a number. */
    private final BigDecimal step;
    /** The minimum of a real slider, {@code null} otherwise. */
    private final BigDecimal min;
    /** The widget. */
    private final Widget widget;

    /**
     * Creates the widget of a value.
     *
     * @param id The id of the widget, unique in the screen.
     * @param path The place of the value: a member, or a member or an item below a member.
     * @param trait The registry id of its trait, {@code null} for a value of the file.
     */
    ParameterWidget(String id, FieldPath path, String trait)
    {
        this(id, path, trait, path.getName());
    }

    /**
     * Creates the widget of a value with a label of its own.
     *
     * @param id The id of the widget, unique in the screen.
     * @param path The place of the value: a member, or a member or an item below a member.
     * @param trait The registry id of its trait, {@code null} for a value of the file.
     * @param label The label of the widget, such as a text of the strings of the game for a player.
     */
    ParameterWidget(String id, FieldPath path, String trait, String label)
    {
        this.path = path;
        this.trait = trait;
        parameter = path.getParameter();
        kind = kindOf(parameter);
        final BigDecimal low = decimal(parameter.getMin());
        if (kind == REAL_SLIDER)
        {
            min = low;
            step = stepOf(parameter, decimal(parameter.getMax()).subtract(low));
        }
        else
        {
            min = null;
            step = stepOf(parameter, null);
        }
        widget = createWidget(id, low, label);
    }

    /**
     * Returns the widget.
     *
     * @return The widget, to add to the page.
     */
    Widget getWidget()
    {
        return widget;
    }

    /**
     * Returns the registry id of the trait.
     *
     * @return The registry id, {@code null} for a parameter of the file.
     */
    String getTrait()
    {
        return trait;
    }

    /**
     * Returns the name of the row.
     *
     * @return The name of the member, followed by the names of the levels below it, joined by {@code .}.
     */
    String getName()
    {
        return path.getName();
    }

    /**
     * Returns the pointer of the value.
     *
     * @return The pointer.
     */
    String getPointer()
    {
        return path.getPointer();
    }

    /**
     * Tells whether the widget changes the value.
     *
     * @return {@code false} for a label.
     */
    boolean isEditable()
    {
        return kind != LABEL;
    }

    /**
     * Shows the value in the widget; the listener is not told. Allocates nothing but the value text of a number.
     *
     * @param parent The object of the file or of the trait, {@code null} if absent (the default is shown).
     */
    void refresh(JsonObject parent)
    {
        final JsonValue value = path.read(parent);
        switch (kind)
        {
            case SLIDER -> ((Slider) widget).setValue(number(value).intValue());
            case REAL_SLIDER -> showReal(number(value));
            case STEPPER -> refreshStepper(value);
            case TOGGLE -> ((Toggle) widget).setOn(value == null ? Boolean.TRUE.equals(path.getDefault())
                                                                : value.asBoolean());
            case CHOICE -> showChoice(value == null ? (String) path.getDefault() : value.asString());
            default -> showLabel(value);
        }
    }

    /**
     * Returns the group of the value the widget shows after a change, and writes the value text of a real: the group
     * of {@link FieldPath#change(JsonObject, JsonValue)}, one operation labeled by the name of the row.
     *
     * @param parent The object of the file or of the trait, {@code null} if absent.
     * @return The group.
     * @throws IllegalStateException If the widget is a label.
     */
    OperationGroup change(JsonObject parent)
    {
        final JsonValue value = switch (kind)
        {
            case SLIDER -> JsonValues.of((long) ((Slider) widget).getValue());
            case REAL_SLIDER -> real(min.add(step.multiply(BigDecimal.valueOf(((Slider) widget).getValue()))));
            case STEPPER -> changeStepper();
            case TOGGLE -> JsonValues.of(((Toggle) widget).isOn());
            case CHOICE -> JsonValues.of(parameter.getChoices().get(((Choice) widget).getIndex()));
            default -> throw new IllegalStateException("Not editable: " + getName());
        };
        return path.change(parent, value);
    }

    /**
     * Creates the widget of the kind.
     *
     * @param id The id.
     * @param low The minimum of a number, {@code null} if none.
     * @param name The label of the widget.
     * @return The widget.
     */
    private Widget createWidget(String id, BigDecimal low, String name)
    {
        final BigDecimal high = decimal(parameter.getMax());
        return switch (kind)
        {
            case SLIDER -> new Slider(id, name, low.intValue(), high.intValue(), step.intValue());
            case REAL_SLIDER -> new Slider(id, name, 0, high.subtract(low).divide(step, 0, RoundingMode.FLOOR)
                                                            .intValue());
            case STEPPER -> new Stepper(id,
                                        name,
                                        low == null ? Stepper.NO_MIN : low.doubleValue(),
                                        high == null ? Stepper.NO_MAX : high.doubleValue(),
                                        step.doubleValue());
            case TOGGLE -> new Toggle(id, name, OFF, ON);
            case CHOICE -> new Choice(id, name, parameter.getChoices().toArray(new String[0]));
            default -> new Label(id, name);
        };
    }

    /**
     * Returns the value of a number member.
     *
     * @param value The member, {@code null} if absent.
     * @return The value, the default if absent, {@code 0} without default.
     */
    private BigDecimal number(JsonValue value)
    {
        final BigDecimal number;
        if (value == null)
        {
            final BigDecimal fallback = decimal(path.getDefault());
            number = fallback == null ? BigDecimal.ZERO : fallback;
        }
        else if (parameter.getType() == Parameter.Type.REAL)
        {
            number = BigDecimal.valueOf(value.asDouble());
        }
        else
        {
            number = BigDecimal.valueOf(value.asLong());
        }
        return number;
    }

    /**
     * Shows a real on its slider: the nearest whole step, the real as value text.
     *
     * @param value The real.
     */
    private void showReal(BigDecimal value)
    {
        final Slider slider = (Slider) widget;
        final BigDecimal index = value.subtract(min).divide(step, 0, RoundingMode.HALF_UP);
        slider.setValue(fitsInt(index) ? index.intValue() : index.signum() * Integer.MAX_VALUE);
        slider.setValueText(text(value));
    }

    /**
     * Shows the member of a stepper; an absent member whose default is an infinite real (no limit) shows it as it is.
     *
     * @param value The member, {@code null} if absent.
     */
    private void refreshStepper(JsonValue value)
    {
        final Object fallback = path.getDefault();
        if (value == null && fallback instanceof Double real && Double.isInfinite(real.doubleValue()))
        {
            widget.setValueText(String.valueOf(real));
            ((Stepper) widget).setValue(real.doubleValue());
        }
        else
        {
            showStepper(number(value));
        }
    }

    /**
     * Shows a number on its stepper, with its value text.
     *
     * @param value The number.
     */
    private void showStepper(BigDecimal value)
    {
        widget.setValueText(text(value));
        ((Stepper) widget).setValue(value.doubleValue());
    }

    /**
     * Shows the value of a choice.
     *
     * @param value The value, {@code null} if none.
     */
    private void showChoice(String value)
    {
        final List<String> choices = parameter.getChoices();
        final int index = value == null ? -1 : choices.indexOf(value);
        if (index >= 0)
        {
            ((Choice) widget).setIndex(index);
        }
    }

    /**
     * Shows the value of a label.
     *
     * @param value The member, {@code null} if absent (its default is shown, or nothing).
     */
    private void showLabel(JsonValue value)
    {
        final String text;
        if (value == null)
        {
            final Object fallback = path.getDefault();
            text = fallback == null ? "" : String.valueOf(fallback);
        }
        else
        {
            text = describe(value);
        }
        widget.setValueText(text);
    }

    /**
     * Returns the value of a changed stepper, rounded to the decimals of its step and shown.
     *
     * @return The value, a real or an integer as the parameter declares.
     */
    private JsonValue changeStepper()
    {
        final Stepper stepper = (Stepper) widget;
        final BigDecimal value = FieldPath.round(BigDecimal.valueOf(stepper.getValue()), step);
        stepper.setValue(value.doubleValue());
        final JsonValue changed;
        if (parameter.getType() == Parameter.Type.REAL)
        {
            changed = real(value);
        }
        else
        {
            widget.setValueText(text(value));
            changed = JsonValues.of(value.longValue());
        }
        return changed;
    }

    /**
     * Returns a real and writes its value text.
     *
     * @param value The value.
     * @return The real.
     */
    private JsonValue real(BigDecimal value)
    {
        widget.setValueText(text(value));
        return JsonValues.of(value.doubleValue());
    }
}
