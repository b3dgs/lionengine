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
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Dimension;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.BorderFactory;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;

import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.WorkspaceProgress;

/**
 * Opens a project away from the Swing event thread while a bar over the window follows its files (desktop-editor.md,
 * "The window"). The call waits for the project as a modal dialog does: the window is drawn, its actions wait. A
 * project opened at once shows no bar.
 */
final class ProjectLoading extends SwingWorker<Workspace, int[]>
{
    /** The logger. */
    private static final Logger LOG = Logger.getLogger(ProjectLoading.class.getName());
    /** How long a project opens before the bar is shown, in milliseconds. */
    private static final long SHOWN_AFTER = 200L;
    /** The space around the bar, in AWT units. */
    private static final int GAP = 12;
    /** The width of the bar, in AWT units. */
    private static final int WIDTH = 360;

    /** Opens the project. */
    private final Function<WorkspaceProgress, Workspace> opening;
    /** What is read now. */
    private final JLabel text = new JLabel("Looking for the files of the project...");
    /** The bar. */
    private final JProgressBar bar = new JProgressBar();
    /** The dialog, {@code null} before it is shown. */
    private JDialog dialog;

    /**
     * Creates the work.
     *
     * @param opening Opens the project.
     */
    ProjectLoading(Function<WorkspaceProgress, Workspace> opening)
    {
        super();
        this.opening = opening;
        bar.setIndeterminate(true);
        bar.getAccessibleContext().setAccessibleName("Files of the project read");
    }

    /**
     * Opens the project, the bar shown over a window after a moment.
     *
     * @param parent The window.
     * @return The project.
     * @throws IllegalArgumentException If a folder cannot be opened.
     */
    Workspace load(Component parent)
    {
        execute();
        try
        {
            get(SHOWN_AFTER, TimeUnit.MILLISECONDS);
        }
        catch (final TimeoutException exception)
        {
            LOG.log(Level.FINE, "The project takes some time", exception);
            show(parent);
        }
        catch (final InterruptedException | ExecutionException exception)
        {
            throw refuse(exception);
        }
        return take();
    }

    /**
     * Shows the bar until the project is opened.
     *
     * @param parent The window.
     */
    private void show(Component parent)
    {
        final JPanel content = new JPanel(new BorderLayout(GAP, GAP));
        content.setBorder(BorderFactory.createEmptyBorder(GAP, GAP, GAP, GAP));
        content.add(text, BorderLayout.NORTH);
        content.add(bar, BorderLayout.CENTER);
        bar.setPreferredSize(new Dimension(WIDTH, bar.getPreferredSize().height));
        dialog = new JDialog(SwingUtilities.getWindowAncestor(parent),
                             "Opening the project",
                             Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        dialog.setContentPane(content);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    /**
     * Gets the project, opened by now.
     *
     * @return The project.
     */
    private Workspace take()
    {
        try
        {
            return get();
        }
        catch (final InterruptedException | ExecutionException exception)
        {
            throw refuse(exception);
        }
    }

    /**
     * Gets what to throw when the project is not opened.
     *
     * @param exception Why.
     * @return The refusal of the workspace itself when it is one.
     */
    private static RuntimeException refuse(Exception exception)
    {
        if (exception instanceof InterruptedException)
        {
            Thread.currentThread().interrupt();
        }
        return exception.getCause() instanceof final RuntimeException cause ? cause
                                                                            : new IllegalStateException(exception);
    }

    @Override
    protected Workspace doInBackground()
    {
        return opening.apply((done, total) -> publish(new int[]
        {
            done, total
        }));
    }

    @Override
    protected void process(List<int[]> steps)
    {
        final int[] last = steps.getLast();
        bar.setIndeterminate(false);
        bar.setMaximum(last[1]);
        bar.setValue(last[0]);
        text.setText("File " + last[0] + " of " + last[1]);
    }

    @Override
    protected void done()
    {
        if (dialog != null)
        {
            dialog.dispose();
        }
    }
}
