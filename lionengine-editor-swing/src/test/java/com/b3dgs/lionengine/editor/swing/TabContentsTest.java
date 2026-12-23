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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

import javax.swing.JComponent;
import javax.swing.JSpinner;
import javax.swing.JTextArea;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.PreviewScenes;
import com.formdev.flatlaf.FlatClientProperties;

/**
 * Test the {@link TabContents}: the inspector of a document and a file shown as text; and the {@link DocumentTabs}
 * closed by their close button.
 */
final class TabContentsTest
{
    /** The client property of the close button of a tab. */
    private static final String CALLBACK = FlatClientProperties.TABBED_PANE_TAB_CLOSE_CALLBACK;

    /**
     * Test the inspector of a document: its format and version, the components of its parameters, the format and
     * version members left out; shown again at a new revision of the document.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied or read.
     */
    @Test
    void testInspector(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        final Workspace workspace = new Workspace(Projects.engine(), List.of(temp.toFile()));
        workspace.open(dust);

        final JComponent inspector = TabContents.createInspector(workspace,
                                                                 dust,
                                                                 Map.of(),
                                                                 component -> new FakeInspectorDialogs());
        final String labels = EditorShellTest.getLabels(inspector);

        assertEquals(TabContents.INSPECTOR, inspector.getName());
        assertTrue(labels.startsWith("lionengine.particles, version 1\n"));
        assertEquals(8.0, ((Number) ((JSpinner) KindsFile.find(inspector, "/rate")).getValue()).doubleValue());
        assertNull(KindsFile.find(inspector, "/format"));
        assertFalse(TabContents.refreshInspector(inspector));

        workspace.apply(dust, Projects.drag(Projects.NEW_DRAG));

        assertTrue(TabContents.refreshInspector(inspector));
        assertEquals(6.0, ((Number) ((JSpinner) KindsFile.find(inspector, "/drag")).getValue()).doubleValue());
        assertFalse(TabContents.refreshInspector(new JTextArea()));
    }

    /**
     * Test the table of the tabs with a preview: the particle, sheet and object formats have one, no document none; a
     * content that is not such a tab has none; a file not opened has no preview created.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied or read.
     */
    @Test
    void testPreviewFormats(@TempDir Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        final Workspace workspace = new Workspace(Projects.engine(), List.of(temp.toFile()));

        final EditorRegistry registry = workspace.getRegistry();
        assertTrue(TabContents.hasPreview(registry, workspace.open(dust)));
        assertTrue(TabContents.hasPreview(registry, workspace.open(Projects.getFile(temp, "hero.json"))));
        assertTrue(TabContents.hasPreview(registry, workspace.open(Projects.getFile(temp, "objects/hero.json"))));
        assertFalse(TabContents.hasPreview(registry, null));
        assertNull(TabContents.getTab(new JTextArea()));
        assertTrue(TabContents.reload(new JTextArea(), workspace.getDocument(dust)));
        final File ball = Projects.getFile(temp, "objects/ball.json");
        final JTextArea inspector = new JTextArea();
        final FakeInspectorDialogs questions = new FakeInspectorDialogs();
        final EditorState state = new EditorState();
        assertThrows(IllegalArgumentException.class,
                     () -> TabContents.createPreview(inspector, workspace, ball, questions, () -> 0L, state));
    }

    /**
     * Test a file shown as text, its caret at the start of a line, the first line when outside the text.
     */
    @Test
    void testCreateText()
    {
        final JTextArea first = EditorShellTest.find(TabContents.createText("a\nb\nc", 0), JTextArea.class);
        final JTextArea last = EditorShellTest.find(TabContents.createText("a\nb\nc", 3), JTextArea.class);

        assertEquals(0, first.getCaretPosition());
        assertEquals(4, last.getCaretPosition());
        assertEquals(TabContents.TEXT, last.getName());
        assertFalse(last.isEditable());
    }

    /**
     * Test the tabs: added, updated, removed, and closed by the close button of FlatLaf, which asks to close their
     * file.
     */
    @Test
    void testTabs()
    {
        final List<File> closed = new ArrayList<>();
        final DocumentTabs tabs = new DocumentTabs(closed::add);
        final File a = new File("a.json");
        final File b = new File("b.json");
        tabs.add(a, "a", "a.json", new JTextArea());
        tabs.add(b, "b", "b.json", new JTextArea());
        tabs.update(a, "*a", new JTextArea());
        tabs.select(a);

        @SuppressWarnings("unchecked")
        final BiConsumer<Object, Integer> close = (BiConsumer<Object, Integer>) tabs.getComponent()
                                                                                .getClientProperty(CALLBACK);
        close.accept(tabs.getComponent(), Integer.valueOf(1));

        assertEquals(List.of(b), closed);
        assertEquals("*a", tabs.getTitle(a));
        assertEquals(a, tabs.getShown());
        tabs.remove(a);
        tabs.remove(a);
        assertEquals(List.of(b), tabs.getFiles());
        tabs.clear();
        assertNull(tabs.getShown());
    }

    /**
     * Test the tabs against the views: a format has a tab with a preview when the engine has a view of it, which the
     * command {@code render} draws too (ADR-0469).
     */
    @Test
    void testTabOfEachView()
    {
        final EditorRegistry registry = Projects.engine();
        final List<String> viewed = registry.getFormats()
                                            .stream()
                                            .filter(format -> PreviewScenes.has(registry, format))
                                            .toList();

        assertEquals(Set.copyOf(viewed), TabContents.getFormats());
    }
}
