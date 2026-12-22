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
import java.awt.Dimension;
import java.io.File;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.text.BadLocationException;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.ecs.ObjectDefinition;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.editor.ProjectFile;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.inspector.InspectorModel;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.graphics.SheetLoader;
import com.b3dgs.lionengine.graphics.ThemeLoader;
import com.b3dgs.lionengine.level.LevelReader;
import com.b3dgs.lionengine.runtime.Clock;

/**
 * The contents of the tabs of the documents: the inspector of a document, the tab of a document whose format has a
 * preview (its inspector beside the view of its preview: a particle file, ADR-0366; a sprite sheet file, ADR-0374; an
 * object definition file, ADR-0375; a level file, ADR-0389; a theme file, ADR-0441), and a file shown read-only as
 * text.
 *
 * <p>
 * The inspector of a document is an {@link InspectorPanel} over the {@link InspectorModel} of the document
 * (desktop-editor.md batch 6, ADR-0365): the format and version of the document, the {@code basic} filter, then the
 * components of the rows of the schema of its format ({@code format} and {@code version} left out, as in the in-game
 * editor). It stays the content of its tab: a new revision of the document shows its rows again
 * ({@link #refreshInspector(JComponent)}).
 * </p>
 *
 * <p>
 * The tabs with a preview are chosen by the format of their document in one table (object-editors.md "Reuse of phase
 * E3"): {@value ParticleLoader#FORMAT} gives a {@link ParticleTab}, {@value SheetLoader#FORMAT} a {@link SheetTab},
 * {@value ObjectDefinition#FORMAT} an {@link ObjectTab}, {@value LevelReader#FORMAT} a {@link LevelTab},
 * {@value ThemeLoader#FORMAT} a {@link LevelThemeTab}.
 * </p>
 */
final class TabContents
{
    /** The name of the inspector of a document. */
    static final String INSPECTOR = InspectorPanel.INSPECTOR;
    /** The name of a file shown as text. */
    static final String TEXT = "text";
    /** The width of the inspector beside the view when a tab with a preview opens, in AWT units. */
    private static final int INSPECTOR_WIDTH = 420;
    /** The share of a growth of a tab with a preview that goes to the inspector. */
    private static final double RESIZE_WEIGHT = 0.3;
    /** The client property holding the tab with a preview on its content. */
    private static final String TAB = "lionengine.editor.preview";
    /** The tabs with a preview, by format of their document. */
    private static final Map<String, TabFactory> TABS = createTabs();

    /**
     * Creates the table of the tabs with a preview.
     *
     * @return The factories of the tabs, by format of their document.
     */
    private static Map<String, TabFactory> createTabs()
    {
        final TabFactory particles = (inspector, workspace, file, dialogs, clock, state) ->
                ParticleTab.open(inspector, workspace, file, dialogs, clock);
        final TabFactory sheet = (inspector, workspace, file, dialogs, clock, state) ->
                SheetTab.open(inspector, workspace, file, dialogs, clock);
        final TabFactory level = LevelTab::open;
        final TabFactory theme = (inspector, workspace, file, dialogs, clock, state) ->
                LevelThemeTab.open(inspector, workspace, file, dialogs, clock);
        return Map.of(ParticleLoader.FORMAT,
                      particles,
                      SheetLoader.FORMAT,
                      sheet,
                      ObjectDefinition.FORMAT,
                      ObjectTab::open,
                      LevelReader.FORMAT,
                      level,
                      ThemeLoader.FORMAT,
                      theme);
    }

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
     * Returns the formats of the table of the tabs: those with a view ({@code PreviewScenes}).
     *
     * @return The formats.
     */
    static Set<String> getFormats()
    {
        return TABS.keySet();
    }

    /**
     * Tells whether a document has a tab with a preview.
     *
     * @param document The document, {@code null} for none.
     * @return {@code true} for a format of the table of the tabs: {@value ParticleLoader#FORMAT},
     *         {@value SheetLoader#FORMAT}, {@value ObjectDefinition#FORMAT}, {@value LevelReader#FORMAT},
     *         {@value ThemeLoader#FORMAT}.
     */
    static boolean hasPreview(EditDocument document)
    {
        return document != null && TABS.containsKey(document.getFormat());
    }

    /**
     * Creates the tab of a document whose format has a preview, from the table of the tabs: its inspector beside the
     * view of its preview, started on a clock.
     *
     * @param inspector The inspector of the document.
     * @param workspace The workspace, giving the document, the registry and the resources of the file.
     * @param file The file of a document opened in the workspace, of a format with a preview
     *            ({@link #hasPreview(EditDocument)}).
     * @param dialogs The questions of the controls.
     * @param clock The clock of the loop of the view, {@code System::nanoTime} in the editor.
     * @param state The editor's state: the sprite chosen for an object file.
     * @return The tab, found again from its content by {@link #getTab(JComponent)}.
     * @throws IllegalArgumentException If the file is not opened or its format has no preview, or the preview cannot be
     *             created (a particle definition that asks for a frame beyond the first, a sheet whose image cannot
     *             be read, a level whose tileset file is missing); nothing is left open then.
     */
    static PreviewTab createPreview(JComponent inspector,
                                    Workspace workspace,
                                    File file,
                                    InspectorDialogs dialogs,
                                    Clock clock,
                                    EditorState state)
    {
        final EditDocument document = workspace.getDocument(file);
        final TabFactory factory = document == null ? null : TABS.get(document.getFormat());
        if (factory == null)
        {
            throw new IllegalArgumentException("No preview for " + file);
        }
        final PreviewTab tab = factory.create(inspector, workspace, file, dialogs, clock, state);
        tab.getComponent().putClientProperty(TAB, tab);
        return tab;
    }

    /**
     * Returns the tab with a preview of the content of a tab.
     *
     * @param content The content of a tab.
     * @return The tab, {@code null} if the content is not the one of a tab with a preview.
     */
    static PreviewTab getTab(JComponent content)
    {
        final Object tab = content.getClientProperty(TAB);
        return tab instanceof final PreviewTab preview ? preview : null;
    }

    /**
     * Shows the rows of an inspector again when its document has a new revision.
     *
     * @param content The content of a tab: an inspector, or a tab with a preview holding one.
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
     * @param content The content of a tab: an inspector, or a tab with a preview holding one.
     * @return The inspector, {@code null} if the content holds none.
     */
    static InspectorPanel getInspector(JComponent content)
    {
        final PreviewTab tab = getTab(content);
        return InspectorPanel.of(tab == null ? content : tab.getInspector());
    }

    /**
     * Gives the preview of a tab the document as it is now; nothing for a content without a preview.
     *
     * @param content The content of a tab.
     * @param document The document of the tab.
     * @return {@code false} if the content is a tab whose preview refused the document.
     */
    static boolean reload(JComponent content, EditDocument document)
    {
        final PreviewTab tab = getTab(content);
        return tab == null || tab.reload(document);
    }

    /**
     * Tells the preview of a tab the change of another file of the workspace; nothing for a content without a preview.
     *
     * @param content The content of a tab.
     * @param file The file changed, opened again or closed.
     * @param document Its document, {@code null} once closed.
     * @return {@code true} if the content is a tab whose preview reads that file.
     */
    static boolean follow(JComponent content, File file, EditDocument document)
    {
        final PreviewTab tab = getTab(content);
        return tab != null && tab.follow(file, document);
    }

    /**
     * Closes what the content of a tab holds open: the view of a tab with a preview, removed from the timer, the timer
     * stopped once it has no view.
     *
     * @param content The content of a tab.
     * @param timer The timer of the views.
     */
    static void close(JComponent content, ViewTimer timer)
    {
        final PreviewTab tab = getTab(content);
        if (tab != null)
        {
            timer.remove(tab.getView());
            tab.close();
            if (timer.size() == 0)
            {
                timer.stop();
            }
        }
    }

    /**
     * Creates the content of a tab with a preview: the inspector on the left; on the right the bar of the controls
     * above the view, the list of the preview at its left if any, and the label of the refusal below it.
     *
     * @param inspector The inspector of the document.
     * @param controls The bar of the controls.
     * @param list The list beside the view, {@code null} for none.
     * @param view The view, with its overlay if any.
     * @param refusal The label of the refusal.
     * @return The split of the inspector and the preview.
     */
    static JSplitPane createSplit(JComponent inspector,
                                  JComponent controls,
                                  JComponent list,
                                  JComponent view,
                                  JComponent refusal)
    {
        final JPanel side = new JPanel(new BorderLayout());
        side.add(controls, BorderLayout.NORTH);
        if (list != null)
        {
            side.add(list, BorderLayout.WEST);
        }
        side.add(view, BorderLayout.CENTER);
        side.add(refusal, BorderLayout.SOUTH);
        final JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, inspector, side);
        split.setResizeWeight(RESIZE_WEIGHT);
        split.setDividerLocation(INSPECTOR_WIDTH);
        return split;
    }

    /**
     * Fixes the preferred width of a component, its preferred height left to its layout.
     *
     * @param component The component.
     * @param width The width, in AWT units.
     * @return The component.
     */
    static JComponent fixWidth(JComponent component, int width)
    {
        component.setPreferredSize(new Dimension(width, 0));
        return component;
    }

    /**
     * Returns the line of the first problem of a file.
     *
     * @param data A data file, {@code null} if the workspace holds none.
     * @return The line, {@code 1} when unknown.
     */
    static int getLine(ProjectFile data)
    {
        final int line = data != null && data.hasProblem() ? data.problem().line() : DefinitionException.UNKNOWN;
        return Math.max(1, line);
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

    /**
     * Creates the tab of a document of a format with a preview.
     */
    @FunctionalInterface
    private interface TabFactory
    {
        /**
         * Creates the tab of a document.
         *
         * @param inspector The inspector of the document.
         * @param workspace The workspace.
         * @param file The file of the document, opened.
         * @param dialogs The questions of the controls.
         * @param clock The clock of the loop of the view.
         * @param state The editor's state.
         * @return The tab.
         * @throws IllegalArgumentException If the preview cannot be created; nothing is left open then.
         */
        PreviewTab create(JComponent inspector,
                          Workspace workspace,
                          File file,
                          InspectorDialogs dialogs,
                          Clock clock,
                          EditorState state);
    }
}
