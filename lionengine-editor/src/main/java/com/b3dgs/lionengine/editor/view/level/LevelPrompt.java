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
package com.b3dgs.lionengine.editor.view.level;

import java.util.List;

/**
 * What the gestures of a level ask the user (ADR-0480): the name of a new shape or place, the file and the sides of a
 * block cut. The desktop editor shows a dialog; a test gives the answer. Thread: the one of the view.
 *
 * @since 11.0.0
 */
public interface LevelPrompt
{
    /**
     * Asks a choice among values.
     *
     * @param title The question (never {@code null}).
     * @param values The values offered, in their order (never {@code null}).
     * @return The value chosen, {@code null} to cancel: nothing is changed.
     */
    String choose(String title, List<String> values);

    /**
     * Asks a text.
     *
     * @param title The question (never {@code null}).
     * @param text The text offered first (never {@code null}).
     * @return The text, {@code null} to cancel: nothing is changed.
     */
    String askText(String title, String text);
}
