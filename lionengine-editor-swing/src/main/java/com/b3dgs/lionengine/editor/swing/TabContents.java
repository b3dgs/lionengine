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

import java.io.File;
import java.util.Map;
import java.util.function.Function;

import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.text.BadLocationException;

import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;

/**
 * The contents of the tabs of the documents: the inspector of a document, and a file shown read-only as text.
 *
 * <p>
 * The inspector of a document is an {@link InspectorPanel} over the {@link InspectorModel} of the document
 * (desktop-editor.md batch 6, ADR-0365): the format and version of the document, the {@code basic} filter, then the
 * components of the rows of the schema of its format ({@code format} and {@code version} left out, as in the in-game
 * editor). It stays the content of its tab: a new revision of the document shows its rows again
 * ({@link #refreshInspector(JComponent)}).
 * </p>
 */
final class TabContents
{
    /** The name of the inspector of a document. */
    static final String INSPECTOR = InspectorPanel.INSPECTOR;
    /** The name of a file shown as text. */
    static final String TEXT = "text";

    /**
     * Creates the inspector of a document opened in a workspace, at its current revision.
     *
     * @param workspace The workspace.
     * @param file The file of an opened document.
     * @param inspectors The components of the extensions, by inspector name (kept).
     * @param dialogs The questions of the inspector, created over its component.
     * @return The inspector, named {@link #INSPECTOR}.
     */
    static JComponent createInspector(Workspace workspace,
                                      File file,
                                      Map<String, CustomInspector> inspectors,
                                      Function<JComponent, InspectorDialogs> dialogs)
    {
        final InspectorModel model = new InspectorModel(workspace, file);
        final EditDocument document = workspace.getDocument(file);
        final String title = document.getFormat() + ", version " + document.getVersion();
        return InspectorPanel.create(model, inspectors, dialogs, title).getComponent();
    }

    /**
     * Shows the rows of an inspector again when its document has a new revision.
     *
     * @param content The content of a tab.
     * @return {@code true} if the content is an inspector whose rows were shown again.
     */
    static boolean refreshInspector(JComponent content)
    {
        final InspectorPanel inspector = InspectorPanel.of(content);
        return inspector != null && inspector.refresh();
    }

    /**
     * Creates the view of a file shown read-only as text, its caret at the start of a line.
     *
     * @param text The content of the file.
     * @param line The line, from {@code 1}; the first line when outside the text.
     * @return The view.
     */
    static JComponent createText(String text, int line)
    {
        final JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setName(TEXT);
        try
        {
            area.setCaretPosition(area.getLineStartOffset(Math.clamp(line - 1L, 0, area.getLineCount() - 1)));
        }
        catch (final BadLocationException exception)
        {
            throw new IllegalStateException(exception);
        }
        return new JScrollPane(area);
    }

    /**
     * Private constructor.
     */
    private TabContents()
    {
        throw new UnsupportedOperationException();
    }
}
