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
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.WorkspaceProgress;
import com.b3dgs.lionengine.network.ServerInfo;

/**
 * Dialogs answered by a test, which records the questions and the messages.
 */
final class FakeDialogs implements Dialogs
{
    /** The questions and messages, in order. */
    private final List<String> calls = new ArrayList<>();
    /** The answer to the questions on saving. */
    private Answer save = Answer.CANCEL;
    /** The answer to the questions on reloading. */
    private boolean reload;
    /** The answer to the offers to save the other files. */
    private boolean saveOthers;
    /** The folders chosen. */
    private List<File> folders = List.of();
    /** How far the last project opened went. */
    private String progress;
    /** The journal chosen. */
    private File journal;
    /** The source of an import chosen. */
    private File source;
    /** The folder of an import chosen. */
    private File folder;
    /** The address of the attach dialog, {@code null} to cancel. */
    private GameAddress attach;
    /** The games found given to the last attach dialog. */
    private List<ServerInfo> found = List.of();
    /** {@code true} to send the project's version of every different document. */
    private boolean send;
    /** The files chosen, in the order asked; a question beyond them cancelled. */
    private final List<File> chosen = new ArrayList<>();
    /** The texts typed, in the order asked; a question beyond them cancelled. */
    private final List<String> texts = new ArrayList<>();

    /**
     * Creates the dialogs, cancelling every question.
     */
    FakeDialogs()
    {
        super();
    }

    /**
     * Sets the answer to the questions on saving.
     *
     * @param save The answer.
     */
    void setSave(Answer save)
    {
        this.save = save;
    }

    /**
     * Gets how far the last project opened went.
     *
     * @return The files checked over those found.
     */
    String getProgress()
    {
        return progress;
    }

    /**
     * Sets the answer to the questions on reloading.
     *
     * @param reload The answer.
     */
    void setReload(boolean reload)
    {
        this.reload = reload;
    }

    /**
     * Sets the answer to the offers to save the other files.
     *
     * @param saveOthers The answer.
     */
    void setSaveOthers(boolean saveOthers)
    {
        this.saveOthers = saveOthers;
    }

    /**
     * Sets the folders chosen.
     *
     * @param folders The folders.
     */
    void setFolders(List<File> folders)
    {
        this.folders = folders;
    }

    /**
     * Sets the journal chosen.
     *
     * @param journal The file, {@code null} to cancel.
     */
    void setJournal(File journal)
    {
        this.journal = journal;
    }

    /**
     * Sets the source and the folder of an import chosen.
     *
     * @param source The source, {@code null} to cancel.
     * @param folder The folder, {@code null} to cancel.
     */
    void setImport(File source, File folder)
    {
        this.source = source;
        this.folder = folder;
    }

    /**
     * Sets the files chosen by {@link #chooseFile(String, String, File)}.
     *
     * @param files The files, in the order asked.
     */
    void setFiles(File... files)
    {
        chosen.clear();
        chosen.addAll(Arrays.asList(files));
    }

    /**
     * Sets the texts typed.
     *
     * @param typed The texts, in the order asked.
     */
    void setTexts(String... typed)
    {
        texts.clear();
        texts.addAll(Arrays.asList(typed));
    }

    /**
     * Sets the answer of the attach dialog.
     *
     * @param attach The address, {@code null} to cancel.
     */
    void setAttach(GameAddress attach)
    {
        this.attach = attach;
    }

    /**
     * Returns the games found given to the last attach dialog.
     *
     * @return The games found.
     */
    List<ServerInfo> getFound()
    {
        return found;
    }

    /**
     * Sets the answer of the dialog of the different documents.
     *
     * @param send {@code true} to send every different document, {@code false} to leave them.
     */
    void setSend(boolean send)
    {
        this.send = send;
    }

    /**
     * Returns the questions and messages.
     *
     * @return The calls, as {@code kind text}.
     */
    List<String> getCalls()
    {
        return calls;
    }

    @Override
    public Answer askSave(String name)
    {
        calls.add("save " + name);
        return save;
    }

    @Override
    public boolean askReload(String name)
    {
        calls.add("reload " + name);
        return reload;
    }

    @Override
    public boolean askSaveOthers(String question)
    {
        calls.add("others " + question);
        return saveOthers;
    }

    @Override
    public void showError(Exception error)
    {
        calls.add("error " + error.getMessage());
    }

    @Override
    public Workspace load(Function<WorkspaceProgress, Workspace> opening)
    {
        return opening.apply((done, total) -> progress = done + "/" + total);
    }

    @Override
    public List<File> chooseFolders()
    {
        calls.add("folders");
        return folders;
    }

    @Override
    public File chooseJournal()
    {
        calls.add("journal");
        return journal;
    }

    @Override
    public File chooseImport()
    {
        calls.add("import");
        return source;
    }

    @Override
    public File chooseFile(String title, String extension, File offered)
    {
        calls.add("file " + extension);
        return chosen.isEmpty() ? null : chosen.remove(0);
    }

    @Override
    public File chooseImportFolder(File offered)
    {
        calls.add("importFolder " + offered.getName());
        return folder;
    }

    @Override
    public String askText(String question, String text)
    {
        calls.add("text " + question + " " + text);
        return texts.isEmpty() ? null : texts.remove(0);
    }

    @Override
    public void showReport(String text)
    {
        calls.add("report " + text);
    }

    @Override
    public void showAbout(String text)
    {
        calls.add("about");
    }

    @Override
    public void showKeys(String text)
    {
        calls.add("keys " + text);
    }

    @Override
    public GameAddress askAttach(GameAddress offered, List<ServerInfo> found)
    {
        calls.add("attach " + offered.port() + " " + found.size());
        this.found = found;
        return attach;
    }

    @Override
    public List<File> chooseDifferent(List<File> different, List<String> leftOut)
    {
        calls.add("different " + different.size() + " " + leftOut);
        return send ? different : List.of();
    }
}
