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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javax.swing.JDialog;
import javax.swing.JOptionPane;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.b3dgs.lionengine.PlatformRequirement;

/**
 * Test the offers to save the other changed files in their real dialog (tag {@code platform}, ADR-0495, ADR-0496):
 * shown at the save, their two answers.
 */
@Tag("platform")
final class DocumentSavesWindowTest
{
    /** The time a task of the event thread or the dialog may take, in seconds. */
    private static final long TIMEOUT_SECONDS = 30L;

    /**
     * Returns the option pane of the dialog shown. Called on the event thread.
     *
     * @return The pane, {@code null} if no dialog is shown.
     */
    private static JOptionPane findShown()
    {
        JOptionPane pane = null;
        for (final Window window : Window.getWindows())
        {
            if (pane == null && window instanceof final JDialog dialog && dialog.isShowing())
            {
                pane = EditorShellTest.find(dialog.getContentPane(), JOptionPane.class);
            }
        }
        return pane;
    }

    /**
     * Waits for the dialog, which the event thread shows.
     *
     * @return The option pane of the dialog, {@code null} if none is shown in time.
     * @throws Exception If the event thread fails.
     */
    private static JOptionPane await() throws Exception
    {
        final long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        JOptionPane pane = null;
        while (pane == null && System.nanoTime() < end)
        {
            final FutureTask<JOptionPane> look = new FutureTask<>(DocumentSavesWindowTest::findShown);
            EventQueue.invokeLater(look);
            pane = look.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (pane == null)
            {
                Thread.onSpinWait();
            }
        }
        return pane;
    }

    /**
     * Saves the document shown and answers the offer that follows.
     *
     * @param open Opens the project, called on the event thread.
     * @param option The option chosen in the dialog.
     * @param end The end of the offer.
     * @throws Exception If the window fails.
     */
    private static void answer(Callable<EditorShell> open, int option, String end) throws Exception
    {
        final FutureTask<EditorShell> opened = new FutureTask<>(open);
        EventQueue.invokeLater(opened);
        final EditorShell shell = opened.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        final FutureTask<Boolean> save = new FutureTask<>(() -> Boolean.valueOf(shell.save()));
        EventQueue.invokeLater(save);

        final JOptionPane pane = await();
        assertNotNull(pane, "the offer is shown");
        final String text = pane.getMessage().toString();
        EventQueue.invokeLater(() -> pane.setValue(Integer.valueOf(option)));

        assertTrue(save.get(TIMEOUT_SECONDS, TimeUnit.SECONDS).booleanValue());
        assertTrue(text.endsWith(end), text);
        final FutureTask<Boolean> changes = new FutureTask<>(() ->
        {
            shell.closeViews();
            return Boolean.valueOf(shell.hasChanges());
        });
        EventQueue.invokeLater(changes);
        assertEquals(Boolean.valueOf(option == JOptionPane.NO_OPTION),
                     changes.get(TIMEOUT_SECONDS, TimeUnit.SECONDS));
    }

    /**
     * Requires a display.
     */
    @BeforeEach
    void require()
    {
        PlatformRequirement.require(!GraphicsEnvironment.isHeadless(), "No display for the dialogs of the editor");
    }

    /**
     * Test the dialog of the offer: its text, then its answer, the tileset saved for a yes and left changed for a no.
     *
     * @param option The option chosen in the dialog.
     * @param temp The folder of the project.
     * @throws Exception If the window fails.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        JOptionPane.YES_OPTION, JOptionPane.NO_OPTION
    })
    void testOffer(int option, @TempDir Path temp) throws Exception
    {
        answer(() -> DocumentSavesTest.openPainted(temp, new SwingDialogs(null)),
               option,
               "Save the changes of tiles.json?");
    }

    /**
     * Test the dialog of the offer for a level the save of its tileset broke on the disk: its text, then its answer,
     * the level saved for a yes and left changed for a no.
     *
     * @param option The option chosen in the dialog.
     * @param temp The folder of the project.
     * @throws Exception If the window fails.
     */
    @ParameterizedTest
    @ValueSource(ints =
    {
        JOptionPane.YES_OPTION, JOptionPane.NO_OPTION
    })
    void testOfferBroken(int option, @TempDir Path temp) throws Exception
    {
        answer(() -> DocumentSavesBrokenTest.openReduced(temp, new SwingDialogs(null)),
               option,
               "Save the changes of meadow.json?");
    }
}
