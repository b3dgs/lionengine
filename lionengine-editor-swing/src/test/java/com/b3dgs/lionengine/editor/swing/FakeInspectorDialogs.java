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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.b3dgs.lionengine.JsonValue;
import com.b3dgs.lionengine.Parameter;

/**
 * The questions of the inspector answered by a test: the answers are set before, the questions recorded.
 */
final class FakeInspectorDialogs implements InspectorDialogs
{
    /** The questions asked. */
    private final List<String> questions = new ArrayList<>();
    /** The value answered to a prompt, {@code null} to cancel. */
    private JsonValue value;
    /** The values chosen in the next lists, before {@link #chosen}; {@code null} to cancel. */
    private final List<String> answers = new ArrayList<>();
    /** The value chosen in a list, {@code null} to cancel; the first value offered when {@link #first}. */
    private String chosen;
    /** Whether the first value offered is chosen. */
    private boolean first;
    /** The text typed, {@code null} to cancel. */
    private String text;
    /** The texts typed next, in order, before {@link #text}. */
    private final List<String> texts = new ArrayList<>();
    /** The color chosen, {@code null} to cancel. */
    private Integer color;

    /**
     * Creates the dialogs, every question cancelled.
     */
    FakeInspectorDialogs()
    {
        super();
    }

    /**
     * Sets the value answered to a prompt.
     *
     * @param value The value, {@code null} to cancel.
     */
    void setValue(JsonValue value)
    {
        this.value = value;
    }

    /**
     * Sets the value chosen in a list.
     *
     * @param chosen The value, {@code null} to choose the first value offered.
     */
    void setChosen(String chosen)
    {
        this.chosen = chosen;
        first = chosen == null;
    }

    /**
     * Sets the values chosen in the next lists, one per list, before the value of {@link #setChosen(String)}.
     *
     * @param values The values, in order; {@code null} to cancel a list.
     */
    void setAnswers(String... values)
    {
        answers.clear();
        answers.addAll(Arrays.asList(values));
    }

    /**
     * Sets the text typed.
     *
     * @param text The text, {@code null} to cancel.
     */
    void setText(String text)
    {
        this.text = text;
    }

    /**
     * Sets the texts typed by the next questions, in order; the text of {@link #setText(String)} after them.
     *
     * @param values The texts.
     */
    void setTexts(String... values)
    {
        texts.clear();
        texts.addAll(Arrays.asList(values));
    }

    /**
     * Sets the color chosen.
     *
     * @param color The color, {@code null} to cancel.
     */
    void setColor(Integer color)
    {
        this.color = color;
    }

    /**
     * Returns the questions asked.
     *
     * @return The questions, in order.
     */
    List<String> getQuestions()
    {
        return questions;
    }

    @Override
    public JsonValue ask(String pointer, Parameter<?> parameter)
    {
        questions.add("ask " + pointer);
        return value;
    }

    @Override
    public String choose(String title, List<String> values)
    {
        questions.add("choose " + values);
        final String answer;
        if (answers.isEmpty())
        {
            answer = first ? values.get(0) : chosen;
        }
        else
        {
            answer = answers.remove(0);
        }
        return answer;
    }

    @Override
    public String askText(String title, String typed)
    {
        questions.add("text " + typed);
        return texts.isEmpty() ? text : texts.remove(0);
    }

    @Override
    public Integer chooseColor(int argb, boolean alpha)
    {
        questions.add("color " + Integer.toHexString(argb) + " " + alpha);
        return color;
    }
}
