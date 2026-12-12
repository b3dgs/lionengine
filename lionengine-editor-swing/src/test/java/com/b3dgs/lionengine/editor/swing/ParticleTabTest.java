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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.b3dgs.lionengine.JsonReader;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.view.EngineView;
import com.b3dgs.lionengine.editor.view.ParticlePreview;

/**
 * Test the tab of a particle file without display (desktop-editor.md "The particle editor", decisions 14 and 17,
 * ADR-0366): the inspector beside the view of the preview, a change of rate in the inspector seen by the emitter at
 * the next step and undone, a refused definition shown and the emitter unchanged, the controls, the drag of the
 * emitter, the view closed with its tab.
 */
final class ParticleTabTest
{
    /** Duration of one display frame at 60 Hz, in nanoseconds. */
    private static final long FRAME_NANOS = 16_666_667L;
    /** Rate of the dust file, in particles per second. */
    private static final double RATE = 8.0;
    /** Rate after the change in the inspector, in particles per second. */
    private static final double NEW_RATE = 32.0;
    /** A background color chosen, opaque. */
    private static final int BLUE = 0xFF203040;
    /** A particle file whose last frame is beyond the first. */
    private static final String FRAMED = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "frames": {"first": 0, "last": 2}
        }
        """;

    /** The dialogs of the shell. */
    private final FakeDialogs dialogs = new FakeDialogs();
    /** The dialogs of the inspectors and of the controls. */
    private final FakeInspectorDialogs questions = new FakeInspectorDialogs();
    /** The shell. */
    private final EditorShell shell = new EditorShell(Projects.engine(), new EditorState(), dialogs);
    /** Time of the clock of the views, in nanoseconds. */
    private long nanos;

    /**
     * Closes the views.
     */
    @AfterEach
    void close()
    {
        shell.closeViews();
    }

    /**
     * Opens the dust file of a copy of the examples in the shell.
     *
     * @param temp The folder of the copy.
     * @return The dust file.
     * @throws IOException If a file cannot be copied.
     */
    private File open(Path temp) throws IOException
    {
        final File dust = Projects.copyExamples(temp);
        shell.setClock(() -> nanos);
        shell.setInspectorDialogs(component -> questions);
        shell.openProject(List.of(temp.toFile()));
        shell.openFile(dust);
        return dust;
    }

    /**
     * Runs frames of 60 Hz on a view.
     *
     * @param tab The tab.
     * @param frames The number of frames.
     */
    private void run(ParticleTab tab, int frames)
    {
        for (int i = 0; i < frames; i++)
        {
            tab.getView().iterate();
            nanos += FRAME_NANOS;
        }
    }

    /**
     * Returns the rate of the emitter of a tab.
     *
     * @param tab The tab.
     * @return The rate, in particles per second.
     */
    private static double getRate(ParticleTab tab)
    {
        return tab.getPreview().getEmitter().getDefinition().getRate();
    }

    /**
     * Test the tab: the inspector beside the view of the preview, iterated by the timer of the shell, the particles
     * drawn in the frame captured; a change of the rate in the inspector seen by the emitter at the next step, and
     * undone by the shell.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testPreview(@TempDir Path temp) throws IOException
    {
        final File dust = open(temp);
        final JComponent content = shell.getTabs().getContent(dust);
        final ParticleTab tab = ParticleTab.of(content);

        assertNotNull(tab);
        assertEquals(ParticleTab.NAME_PARTICLES, content.getName());
        assertTrue(((JSplitPane) content).getDividerLocation() > 0, "The inspector must have a width");
        assertNotNull(TabContents.getInspector(content));
        assertNotNull(KindsFile.find(content, ParticleTab.NAME_VIEW));
        assertEquals(1, shell.getViews().size());
        assertTrue(shell.getViews().isRunning());
        assertFalse(tab.getRefusal().isVisible());

        run(tab, 61);
        final long steps = tab.getView().getView().getSteps();
        assertTrue(steps >= 59L, String.valueOf(steps));
        assertTrue(tab.getPreview().getEmitter().getCount() > 0);
        assertNotEquals(0xFF000000, tab.getView().getFrame().getRGB(EditorRegistry.DEFAULT_LOGICAL_WIDTH / 2,
                                                                    EditorRegistry.DEFAULT_LOGICAL_HEIGHT / 2));

        ((JSpinner) KindsFile.find(content, "/rate")).setValue(Double.valueOf(NEW_RATE));
        assertEquals(NEW_RATE, getRate(tab));
        final int count = tab.getPreview().getEmitter().getCount();
        tab.getView().getView().step();
        assertTrue(tab.getPreview().getEmitter().getCount() >= count);
        assertEquals("*dust.json", shell.getTabs().getTitle(dust));

        shell.undo();
        assertEquals(RATE, getRate(tab));
        shell.redo();
        assertEquals(NEW_RATE, getRate(tab));
    }

    /**
     * Test a definition the reloader refuses (another last frame): the document keeps the change, the emitter is
     * unchanged, the refusal is shown below the view until the undo.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testRefused(@TempDir Path temp) throws IOException
    {
        final File dust = open(temp);
        final ParticleTab tab = ParticleTab.of(shell.getTabs().getContent(dust));
        final OperationGroup frames = new OperationGroup(List.of(Operation.add("/frames",
                                                                               new JsonReader().read("{\"last\": 1}",
                                                                                                     "frames")),
                                                                 Operation.replace("/rate", (long) NEW_RATE)),
                                                         "frames");

        shell.getWorkspace().apply(dust, frames);

        assertTrue(tab.getRefusal().isVisible());
        assertTrue(tab.getRefusal().getText().startsWith(ParticleTab.REFUSED + "Frames differ"),
                   tab.getRefusal().getText());
        assertEquals(RATE, getRate(tab));
        assertEquals(1L, shell.getWorkspace().getDocument(dust).getRoot().get("frames").asObject().get("last").asLong());

        shell.undo();
        assertFalse(tab.getRefusal().isVisible());
        assertEquals("", tab.getRefusal().getText());
    }

    /**
     * Test the controls: play and pause, one step, the time scale, restart, a burst, the zoom, the background, and the
     * drag of the emitter in the view.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testControls(@TempDir Path temp) throws IOException
    {
        final File dust = open(temp);
        final JComponent content = shell.getTabs().getContent(dust);
        final ParticleTab tab = ParticleTab.of(content);
        final EngineView view = tab.getView().getView();
        final ParticlePreview preview = tab.getPreview();
        final JButton play = (JButton) KindsFile.find(content, ParticleControls.NAME_PLAY);

        assertEquals(ParticleControls.TEXT_PAUSE, play.getText());
        play.doClick();
        assertTrue(view.isPaused());
        assertEquals(ParticleControls.TEXT_PLAY, play.getText());
        play.doClick();
        assertFalse(view.isPaused());
        ((JButton) KindsFile.find(content, ParticleControls.NAME_STEP)).doClick();
        assertTrue(view.isPaused());
        assertEquals(1L, view.getSteps());
        assertEquals(ParticleControls.TEXT_PLAY, play.getText());

        ((JComboBox<?>) KindsFile.find(content, ParticleControls.NAME_SCALE)).setSelectedIndex(2);
        assertEquals(EngineView.SCALE_QUARTER, view.getTimeScale());

        ((JButton) KindsFile.find(content, ParticleControls.NAME_BURST)).doClick();
        assertTrue(preview.getEmitter().getCount() >= ParticlePreview.BURST_PARTICLES);
        ((JButton) KindsFile.find(content, ParticleControls.NAME_RESTART)).doClick();
        assertEquals(0, preview.getEmitter().getCount());

        ((JSpinner) KindsFile.find(content, ParticleControls.NAME_ZOOM)).setValue(Integer.valueOf(2));
        assertEquals(2, preview.getZoom());

        final JButton background = (JButton) KindsFile.find(content, ParticleControls.NAME_BACKGROUND);
        background.doClick();
        assertEquals(ParticlePreview.NO_BACKGROUND, preview.getBackground());
        questions.setColor(Integer.valueOf(BLUE));
        background.doClick();
        assertEquals(BLUE & 0xFFFFFF, preview.getBackground());
        background.doClick();
        assertEquals(List.of("color ff000000 false", "color ff000000 false", "color ff203040 false"),
                     questions.getQuestions());

        tab.getView().setSize(EditorRegistry.DEFAULT_LOGICAL_WIDTH, EditorRegistry.DEFAULT_LOGICAL_HEIGHT);
        tab.drag(EditorRegistry.DEFAULT_LOGICAL_WIDTH / 2 + 64, EditorRegistry.DEFAULT_LOGICAL_HEIGHT / 2 + 32);
        assertEquals(2.0, preview.getEmitter().getX());
        assertEquals(-1.0, preview.getEmitter().getY());
        tab.getView().setSize(EditorRegistry.DEFAULT_LOGICAL_WIDTH * 2 + 2, EditorRegistry.DEFAULT_LOGICAL_HEIGHT * 2);
        assertEquals(1.0, tab.getView().toFrameX(3));
        assertEquals(0.5, tab.getView().toFrameY(1));
    }

    /**
     * Test the views closed with their tab and with the project, the timer stopped.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied.
     */
    @Test
    void testClose(@TempDir Path temp) throws IOException
    {
        final File dust = open(temp);
        final ParticleTab tab = ParticleTab.of(shell.getTabs().getContent(dust));

        shell.close(dust);

        assertFalse(shell.getTabs().contains(dust));
        assertEquals(0, shell.getViews().size());
        assertFalse(shell.getViews().isRunning());
        assertFalse(tab.getView().getView().isActive());

        shell.openFile(dust);
        final ParticleTab again = ParticleTab.of(shell.getTabs().getContent(dust));
        assertNotNull(again);
        shell.openProject(List.of(temp.toFile()));
        assertFalse(again.getView().getView().isActive());
        assertEquals(0, shell.getViews().size());
        assertNull(ParticleTab.of(new JButton()));
    }

    /**
     * Test a particle file whose definition asks for a frame beyond the first: the error is shown, the tab holds the
     * inspector alone, no view is left open.
     *
     * @param temp The copy of the project.
     * @throws IOException If a file cannot be copied or written.
     */
    @Test
    void testNoPreview(@TempDir Path temp) throws IOException
    {
        Projects.copyExamples(temp);
        final Path framed = temp.resolve("particles/framed.json");
        Files.writeString(framed, FRAMED, StandardCharsets.UTF_8);
        shell.setInspectorDialogs(component -> questions);
        shell.openProject(List.of(temp.toFile()));
        final File file = framed.toAbsolutePath().normalize().toFile();

        shell.openFile(file);

        final JComponent content = shell.getTabs().getContent(file);
        assertNull(ParticleTab.of(content));
        assertSame(content, TabContents.getInspector(content).getComponent());
        assertEquals(0, shell.getViews().size());
        assertEquals(List.of("error Last frame not a cell of the image: 2"), dialogs.getCalls());
    }
}
