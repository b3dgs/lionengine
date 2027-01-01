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

import java.util.EnumSet;
import java.util.Set;

import com.b3dgs.lionengine.editor.FormatData;
import com.b3dgs.lionengine.editor.FormatKind;
import com.b3dgs.lionengine.editor.ProjectFile;

/**
 * What the project panel shows of the data files (desktop-editor.md, "The project panel", ADR-0630): the files of the
 * kinds that are not hidden, whose path or format holds every word of the text searched. A file with a problem is
 * shown whatever its kind.
 */
final class ProjectFilter
{
    /** The kinds hidden. */
    private final Set<FormatKind> hidden = EnumSet.noneOf(FormatKind.class);
    /** The words searched. */
    private final SearchWords words = new SearchWords();

    /**
     * Creates a filter that hides nothing.
     */
    ProjectFilter()
    {
        super();
    }

    /**
     * Sets the kinds hidden.
     *
     * @param kinds The kinds.
     */
    void setHidden(Set<FormatKind> kinds)
    {
        hidden.clear();
        hidden.addAll(kinds);
    }

    /**
     * Tells whether a kind is hidden.
     *
     * @param kind The kind.
     * @return {@code true} if hidden.
     */
    boolean isHidden(FormatKind kind)
    {
        return hidden.contains(kind);
    }

    /**
     * Returns the words searched.
     *
     * @return The words.
     */
    SearchWords getWords()
    {
        return words;
    }

    /**
     * Tells whether a file is shown.
     *
     * @param file The file.
     * @param path Its path, as the project shows it.
     * @param formats The names and the kinds of the formats.
     * @return {@code true} if shown.
     */
    boolean accepts(ProjectFile file, String path, FormatData formats)
    {
        final boolean kind = file.hasProblem() || !hidden.contains(formats.getKind(file.format()));
        return kind && words.matches(path + " " + formats.getLabel(file.format()));
    }
}
