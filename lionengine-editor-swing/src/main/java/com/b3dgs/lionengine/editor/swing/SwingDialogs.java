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

import java.awt.Component;
import java.awt.Dimension;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.filechooser.FileNameExtensionFilter;

import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.WorkspaceProgress;
import com.b3dgs.lionengine.network.ServerInfo;

/**
 * The questions and messages of the window shown with the dialogs of Swing, modal over the window.
 */
final class SwingDialogs implements Dialogs
{
    /** The title of the dialogs. */
    private static final String TITLE = "LionEngine Editor";
    /** The options of the question before changes are dropped, in the order of {@link Answer}. */
    private static final String[] SAVE_OPTIONS =
    {
        "Save", "Discard", "Cancel"
    };

    /** The width of the report of an import, in AWT units. */
    private static final int REPORT_WIDTH = 640;
    /** The height of the report of an import, in AWT units. */
    private static final int REPORT_HEIGHT = 320;

    /** The window. */
    private final Component parent;

    /**
     * Creates the dialogs of a window.
     *
     * @param parent The window (never {@code null}).
     */
    SwingDialogs(Component parent)
    {
        super();
        this.parent = parent;
    }

    @Override
    public Answer askSave(String name)
    {
        final int option = JOptionPane.showOptionDialog(parent,
                                                        "Save the changes of " + name + "?",
                                                        TITLE,
                                                        JOptionPane.YES_NO_CANCEL_OPTION,
                                                        JOptionPane.WARNING_MESSAGE,
                                                        null,
                                                        SAVE_OPTIONS,
                                                        SAVE_OPTIONS[0]);
        return switch (option)
        {
            case JOptionPane.YES_OPTION -> Answer.SAVE;
            case JOptionPane.NO_OPTION -> Answer.DISCARD;
            default -> Answer.CANCEL;
        };
    }

    @Override
    public boolean askReload(String name)
    {
        final int option = JOptionPane.showConfirmDialog(parent,
                                                         "The file " + name + " changed on the disk while its "
                                                                 + "document is changed. Open it again and drop "
                                                                 + "the changes?",
                                                         TITLE,
                                                         JOptionPane.YES_NO_OPTION,
                                                         JOptionPane.QUESTION_MESSAGE);
        return option == JOptionPane.YES_OPTION;
    }

    @Override
    public boolean askSaveOthers(String question)
    {
        final int option = JOptionPane.showConfirmDialog(parent,
                                                         question,
                                                         TITLE,
                                                         JOptionPane.YES_NO_OPTION,
                                                         JOptionPane.WARNING_MESSAGE);
        return option == JOptionPane.YES_OPTION;
    }

    @Override
    public void showError(Exception error)
    {
        JOptionPane.showMessageDialog(parent, error.getMessage(), TITLE, JOptionPane.ERROR_MESSAGE);
    }

    @Override
    public Workspace load(Function<WorkspaceProgress, Workspace> opening)
    {
        return new ProjectLoading(opening).load(parent);
    }

    @Override
    public List<File> chooseFolders()
    {
        final JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Open the folders of a project");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setMultiSelectionEnabled(true);
        final List<File> folders;
        if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION)
        {
            folders = Arrays.asList(chooser.getSelectedFiles());
        }
        else
        {
            folders = List.of();
        }
        return folders;
    }

    @Override
    public File chooseJournal()
    {
        final JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export the journal of the session");
        chooser.setFileFilter(new FileNameExtensionFilter("Journal (*.json)", "json"));
        File file = null;
        if (chooser.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION)
        {
            file = chooser.getSelectedFile();
        }
        return file;
    }

    @Override
    public File chooseImport()
    {
        final JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Import a level");
        chooser.setFileFilter(new FileNameExtensionFilter("Tiled map or LDtk project (*.tmj, *.ldtk)", "tmj", "ldtk"));
        File file = null;
        if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION)
        {
            file = chooser.getSelectedFile();
        }
        return file;
    }

    @Override
    public File chooseFile(String title, String extension, File folder)
    {
        final JFileChooser chooser = new JFileChooser(folder);
        chooser.setDialogTitle(title);
        chooser.setFileFilter(new FileNameExtensionFilter("*." + extension, extension));
        File file = null;
        if (chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION)
        {
            file = chooser.getSelectedFile();
        }
        return file;
    }

    @Override
    public File chooseImportFolder(File folder)
    {
        final JFileChooser chooser = new JFileChooser(folder);
        chooser.setDialogTitle("Folder receiving the level and its tilesets");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        File chosen = null;
        if (chooser.showDialog(parent, "Import") == JFileChooser.APPROVE_OPTION)
        {
            chosen = chooser.getSelectedFile();
        }
        return chosen;
    }

    @Override
    public String askText(String question, String text)
    {
        final Object typed = JOptionPane.showInputDialog(parent,
                                                         question,
                                                         TITLE,
                                                         JOptionPane.QUESTION_MESSAGE,
                                                         null,
                                                         null,
                                                         text);
        return typed == null ? null : typed.toString();
    }

    @Override
    public void showReport(String text)
    {
        final JTextArea area = new JTextArea(text);
        area.setEditable(false);
        final JScrollPane scroll = new JScrollPane(area);
        scroll.setPreferredSize(new Dimension(REPORT_WIDTH, REPORT_HEIGHT));
        JOptionPane.showMessageDialog(parent, scroll, TITLE, JOptionPane.INFORMATION_MESSAGE);
    }

    @Override
    public void showAbout(String text)
    {
        JOptionPane.showMessageDialog(parent, text, TITLE, JOptionPane.INFORMATION_MESSAGE);
    }

    @Override
    public void showKeys(String text)
    {
        JOptionPane.showMessageDialog(parent, text, "Keyboard shortcuts", JOptionPane.PLAIN_MESSAGE);
    }

    @Override
    public GameAddress askAttach(GameAddress offered, List<ServerInfo> found)
    {
        return GameDialogs.askAttach(parent, offered, found);
    }

    @Override
    public List<File> chooseDifferent(List<File> different, List<String> leftOut)
    {
        return GameDialogs.chooseDifferent(parent, different, leftOut);
    }
}
