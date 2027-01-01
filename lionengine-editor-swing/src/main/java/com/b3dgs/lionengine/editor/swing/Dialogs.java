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
import java.util.List;
import java.util.function.Function;

import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.WorkspaceProgress;
import com.b3dgs.lionengine.network.ServerInfo;

/**
 * The questions and messages of the window, apart from it so that the shell is tested without a display (ADR-0363):
 * {@link SwingDialogs} shows them with the dialogs of Swing, a test answers them itself.
 */
interface Dialogs
{
    /**
     * Asks whether to save changes before they are dropped.
     *
     * @param name What is changed: a file name, or the changed documents.
     * @return The answer.
     */
    Answer askSave(String name);

    /**
     * Asks whether to open again a file changed on the disk while its document is changed, its changes dropped.
     *
     * @param name The file name.
     * @return {@code true} to open it again, {@code false} to keep the document.
     */
    boolean askReload(String name);

    /**
     * Offers to save the changed files a file just saved needs (ADR-0495), or those whose files on the disk it broke
     * (ADR-0496): asked after the save, which stays done.
     *
     * @param question The question, naming the file saved, the problem and the files offered.
     * @return {@code true} to save them, {@code false} to leave them changed.
     */
    boolean askSaveOthers(String question);

    /**
     * Shows an error.
     *
     * @param error The error, its message shown.
     */
    void showError(Exception error);

    /**
     * Opens a project, its progress shown when it takes time.
     *
     * @param opening Opens the project, telling its progress.
     * @return The project.
     * @throws IllegalArgumentException If a folder cannot be opened.
     */
    Workspace load(Function<WorkspaceProgress, Workspace> opening);

    /**
     * Asks for the folders of a project.
     *
     * @return The folders chosen, empty when cancelled.
     */
    List<File> chooseFolders();

    /**
     * Asks for the file to write the journal of the session to.
     *
     * @return The file, {@code null} when cancelled.
     */
    File chooseJournal();

    /**
     * Asks for a Tiled map or an LDtk project to import into a level (level-format.md, "Import of Tiled and LDtk",
     * ADR-0391).
     *
     * @return The file, {@code null} when cancelled.
     */
    File chooseImport();

    /**
     * Asks for a file of one extension: the picture and the tileset of a level imported from a picture (ADR-0438).
     *
     * @param title The title of the question.
     * @param extension The extension of the files offered, without its dot ({@code png}, {@code json}).
     * @param folder The folder offered first, {@code null} for the default one.
     * @return The file, {@code null} when cancelled.
     */
    File chooseFile(String title, String extension, File folder);

    /**
     * Asks for the folder receiving the files of an imported level.
     *
     * @param folder The folder offered first.
     * @return The folder, {@code null} when cancelled.
     */
    File chooseImportFolder(File folder);

    /**
     * Asks a text: the identifier of an LDtk level, the tile size of an imported level.
     *
     * @param question The question.
     * @param text The text offered first.
     * @return The text typed, {@code null} when cancelled.
     */
    String askText(String question, String text);

    /**
     * Shows the report of an import: what it wrote and the lines left to review.
     *
     * @param text The report, one line per line.
     */
    void showReport(String text);

    /**
     * Shows the text of the about box.
     *
     * @param text The text.
     */
    void showAbout(String text);

    /**
     * Shows the keys of the window.
     *
     * @param text The keys, one per line.
     */
    void showKeys(String text);

    /**
     * Asks where to attach to a game: its address, port, way and pairing code, among the games found by a search
     * (editor-attachment.md, "In the window", ADR-0404).
     *
     * @param offered The address offered first.
     * @param found The games found by the search, empty when none or not searched.
     * @return The address, {@code null} when cancelled.
     */
    GameAddress askAttach(GameAddress offered, List<ServerInfo> found);

    /**
     * Asks which documents that differ from the game's get the project's version sent, and lists the keys of the game
     * with no file in the project (editor-attachment.md, "Documents on attach", ADR-0404).
     *
     * @param different The files whose document differs from the game's.
     * @param leftOut The keys of the game with no file.
     * @return The files to send, empty to leave them all.
     */
    List<File> chooseDifferent(List<File> different, List<String> leftOut);
}
