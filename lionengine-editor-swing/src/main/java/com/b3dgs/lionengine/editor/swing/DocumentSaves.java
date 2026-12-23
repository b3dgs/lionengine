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
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.editor.BrokenFile;
import com.b3dgs.lionengine.editor.Problem;
import com.b3dgs.lionengine.editor.SaveCheck;
import com.b3dgs.lionengine.editor.SaveConflictException;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.resources.ResourceException;

/**
 * Saves the documents of the {@link EditorShell}, the user asked which version to keep when a file changed on the disk
 * (desktop-editor.md, "The window", ADR-0363), and offers to save the other changed files a file just saved needs
 * (ADR-0495), then those whose files on the disk it broke (ADR-0496). The Swing event thread makes every call.
 */
final class DocumentSaves
{
    /**
     * Saves documents in order; a failure is shown and stops. Once they are all written, those left with a problem that
     * comes from other changed documents are told at once, with the offer to save these: accepted, they are saved the
     * same way; declined, nothing more is written. Then the changed documents whose files on the disk the save broke
     * are told, with the same offer.
     *
     * @param workspace The workspace of the documents, not read without file.
     * @param dialogs The questions and the errors.
     * @param files The files of the documents.
     * @return {@code true} if every document is saved, whatever the answers to the offers.
     */
    static boolean save(Workspace workspace, Dialogs dialogs, List<File> files)
    {
        return files.isEmpty() || saveAll(workspace, dialogs, files);
    }

    /**
     * Opens a changed file again when the answer is yes.
     *
     * @param workspace The workspace of the document.
     * @param dialogs The questions.
     * @param file The file changed on the disk.
     * @return {@code true} if the version of the disk was taken.
     * @throws IOException If the file cannot be read.
     */
    static boolean reload(Workspace workspace, Dialogs dialogs, File file) throws IOException
    {
        final boolean taken = dialogs.askReload(file.getName());
        if (taken)
        {
            workspace.reload(file);
        }
        return taken;
    }

    /**
     * Saves documents in order, then makes the offers that follow.
     *
     * @param workspace The workspace of the documents.
     * @param dialogs The questions and the errors.
     * @param files The files of the documents, at least one.
     * @return {@code true} if every document is saved, whatever the answers to the offers.
     */
    private static boolean saveAll(Workspace workspace, Dialogs dialogs, List<File> files)
    {
        boolean saved = true;
        try
        {
            final SaveCheck check = new SaveCheck(workspace, files);
            final List<File> written = new ArrayList<>();
            for (final File file : files)
            {
                if (write(workspace, dialogs, file))
                {
                    written.add(file);
                }
                else
                {
                    saved = false;
                }
            }
            if (!written.isEmpty())
            {
                offer(workspace, dialogs, written, check);
            }
        }
        catch (final IOException | DefinitionException | ResourceException exception)
        {
            saved = false;
            dialogs.showError(exception);
        }
        return saved;
    }

    /**
     * Offers to save the changed documents that files just saved need: one offer per file left with a problem that
     * comes from them. Then tells the changed documents whose files on the disk they broke, not saved since; one the
     * first offers named is not asked again for itself.
     *
     * @param workspace The workspace of the documents.
     * @param dialogs The questions and the errors.
     * @param written The files saved, at least one.
     * @param check The check of their save.
     */
    private static void offer(Workspace workspace, Dialogs dialogs, List<File> written, SaveCheck check)
    {
        final boolean broken = !check.findBroken().isEmpty();
        final Set<File> offered = new HashSet<>();
        for (final File file : written)
        {
            final Problem problem = workspace.getFile(file).problem();
            if (problem != null)
            {
                final List<File> causes = workspace.findUnsavedCauses(file);
                offered.addAll(causes);
                if (!causes.isEmpty() && dialogs.askSaveOthers(describe(file, causes, problem)))
                {
                    save(workspace, dialogs, causes);
                }
            }
        }
        if (broken)
        {
            final List<BrokenFile> left = check.findBroken();
            left.removeIf(file -> offered.contains(file.problem().file()));
            offerBroken(workspace, dialogs, written, left);
        }
    }

    /**
     * Offers, in one question, to save the changed documents that repair the files a save broke; the files that no save
     * repairs are told in one message.
     *
     * @param workspace The workspace of the documents.
     * @param dialogs The questions and the errors.
     * @param written The files saved, at least one.
     * @param broken The files broken, nothing shown if empty.
     */
    private static void offerBroken(Workspace workspace, Dialogs dialogs, List<File> written, List<BrokenFile> broken)
    {
        final List<BrokenFile> repaired = new ArrayList<>();
        final List<BrokenFile> refused = new ArrayList<>();
        final Set<File> unsaved = new LinkedHashSet<>();
        for (final BrokenFile file : broken)
        {
            if (file.unsaved().isEmpty())
            {
                refused.add(file);
            }
            else
            {
                repaired.add(file);
                unsaved.addAll(file.unsaved());
            }
        }
        if (!refused.isEmpty())
        {
            dialogs.showError(new IOException(describe(written, refused)
                                              + ", and saving the changed files would not change that:\n"
                                              + list(refused)));
        }
        if (!repaired.isEmpty()
            && dialogs.askSaveOthers(ask(describe(written, repaired), unsaved, list(repaired))))
        {
            save(workspace, dialogs, List.copyOf(unsaved));
        }
    }

    /**
     * Describes the files a save broke.
     *
     * @param written The files saved, at least one.
     * @param broken The files broken, at least one.
     * @return The start of the question or of the message.
     */
    private static String describe(List<File> written, List<BrokenFile> broken)
    {
        final List<File> files = new ArrayList<>();
        for (final BrokenFile file : broken)
        {
            files.add(file.problem().file());
        }
        final String names = join(written);
        final String saved = written.size() == 1 ? "file " + names + " is" : "files " + names + " are";
        return "The " + saved + " saved, but the engine now refuses " + join(files) + " on the disk";
    }

    /**
     * Lists the problems of the files a save broke.
     *
     * @param broken The files broken.
     * @return A line per file: its name, its problem.
     */
    private static String list(List<BrokenFile> broken)
    {
        final List<String> lines = new ArrayList<>();
        for (final BrokenFile file : broken)
        {
            lines.add(file.problem().file().getName() + ": " + file.problem().message());
        }
        return String.join("\n", lines);
    }

    /**
     * Joins the names of files.
     *
     * @param files The files.
     * @return Their names, separated by commas.
     */
    private static String join(Collection<File> files)
    {
        final List<String> names = new ArrayList<>();
        for (final File file : files)
        {
            names.add(file.getName());
        }
        return String.join(", ", names);
    }

    /**
     * Describes the offer of a file.
     *
     * @param file The file saved.
     * @param causes The files of the changed documents the problem comes from.
     * @param problem The problem of the file.
     * @return The question: the file, the files it needs, its problem.
     */
    private static String describe(File file, List<File> causes, Problem problem)
    {
        return ask("The file " + file.getName() + " is saved, but the engine refuses it", causes, problem.message());
    }

    /**
     * Writes an offer.
     *
     * @param refused What the engine refuses.
     * @param unsaved The files of the changed documents offered.
     * @param problems The problems, a line each.
     * @return The question.
     */
    private static String ask(String refused, Collection<File> unsaved, String problems)
    {
        final String names = join(unsaved);
        return refused + " until the changes of " + names + " are saved too:\n" + problems + "\nSave the changes of "
               + names + "?";
    }

    /**
     * Saves a document; when its file changed on the disk since, the user is asked which version to keep.
     *
     * @param workspace The workspace of the document.
     * @param dialogs The questions.
     * @param file The file of the document.
     * @return {@code true} if saved, {@code false} if the version of the disk was taken.
     * @throws IOException If the file cannot be read or written.
     */
    private static boolean write(Workspace workspace, Dialogs dialogs, File file) throws IOException
    {
        boolean saved = true;
        try
        {
            workspace.save(file);
        }
        catch (final SaveConflictException exception)
        {
            saved = settle(workspace, dialogs, file, exception);
        }
        return saved;
    }

    /**
     * Settles a conflict: takes the version of the disk, or saves the document over it.
     *
     * @param workspace The workspace of the document.
     * @param dialogs The questions.
     * @param file The file of the document.
     * @param conflict The conflict, naming the file changed on the disk.
     * @return {@code true} if saved, {@code false} if the version of the disk was taken.
     * @throws IOException If the file cannot be read or written.
     */
    private static boolean settle(Workspace workspace, Dialogs dialogs, File file, SaveConflictException conflict)
        throws IOException
    {
        final boolean taken = reload(workspace, dialogs, conflict.getFile());
        if (!taken)
        {
            workspace.save(file);
        }
        return !taken;
    }

    /**
     * Private constructor.
     */
    private DocumentSaves()
    {
        throw new UnsupportedOperationException();
    }
}
