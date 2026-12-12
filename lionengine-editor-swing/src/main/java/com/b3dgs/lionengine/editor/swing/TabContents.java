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

import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;
import com.b3dgs.lionengine.editor.view.ParticlePreview;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.runtime.Clock;

/**
 * The contents of the tabs of the documents: the inspector of a document, the tab of a particle file (its inspector
 * beside the view of its preview, ADR-0366), and a file shown read-only as text.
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
     * Creates the tab of a particle document: its inspector beside the view of its preview, started on a clock.
     *
     * @param inspector The inspector of the document.
     * @param document The document of the particle file, opened.
     * @param registry The registry, giving the logical frame size of the game.
     * @param dialogs The questions of the controls.
     * @param clock The clock of the loop of the view, {@code System::nanoTime} in the editor.
     * @return The tab, named {@link ParticleTab#NAME_PARTICLES}.
     * @throws IllegalArgumentException If the preview cannot be created (a definition that asks for a frame beyond the
     *             first); nothing is left open then.
     */
    static ParticleTab createParticles(JComponent inspector,
                                       EditDocument document,
                                       EditorRegistry registry,
                                       InspectorDialogs dialogs,
                                       Clock clock)
    {
        final int width = registry.getLogicalWidth();
        final int height = registry.getLogicalHeight();
        final ViewPanel view = new ViewPanel(registry,
                                             backend -> new ParticlePreview(document,
                                                                            backend.getTextureStore(),
                                                                            width,
                                                                            height),
                                             clock,
                                             new Log());
        return ParticleTab.create(inspector, view, dialogs);
    }

    /**
     * Tells whether a document has the tab of a particle file.
     *
     * @param document The document, {@code null} for none.
     * @return {@code true} for the format {@value ParticleLoader#FORMAT}.
     */
    static boolean isParticles(EditDocument document)
    {
        return document != null && ParticleLoader.FORMAT.equals(document.getFormat());
    }

    /**
     * Shows the rows of an inspector again when its document has a new revision.
     *
     * @param content The content of a tab: an inspector, or the tab of a particle file holding one.
     * @return {@code true} if the content is or holds an inspector whose rows were shown again.
     */
    static boolean refreshInspector(JComponent content)
    {
        final InspectorPanel inspector = getInspector(content);
        return inspector != null && inspector.refresh();
    }

    /**
     * Returns the inspector of the content of a tab.
     *
     * @param content The content of a tab: an inspector, or the tab of a particle file holding one.
     * @return The inspector, {@code null} if the content holds none.
     */
    static InspectorPanel getInspector(JComponent content)
    {
        final ParticleTab particles = ParticleTab.of(content);
        return InspectorPanel.of(particles == null ? content : particles.getInspector());
    }

    /**
     * Gives the preview of the tab of a particle file the document as it is now; nothing for another content.
     *
     * @param content The content of a tab.
     * @param document The document of the tab.
     * @return {@code false} if the content is the tab of a particle file whose preview refused the document.
     */
    static boolean reload(JComponent content, EditDocument document)
    {
        final ParticleTab particles = ParticleTab.of(content);
        return particles == null || particles.reload(document);
    }

    /**
     * Closes what the content of a tab holds open: the view of the tab of a particle file, removed from the timer.
     *
     * @param content The content of a tab.
     * @param timer The timer of the views.
     */
    static void close(JComponent content, ViewTimer timer)
    {
        final ParticleTab particles = ParticleTab.of(content);
        if (particles != null)
        {
            timer.remove(particles.getView());
            particles.close();
            if (timer.size() == 0)
            {
                timer.stop();
            }
        }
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
