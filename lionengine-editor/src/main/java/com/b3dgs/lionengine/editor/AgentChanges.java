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
package com.b3dgs.lionengine.editor;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.JsonArray;
import com.b3dgs.lionengine.JsonWriter;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.graphics.PixelBuffer;
import com.b3dgs.lionengine.graphics.PngEncoder;

/**
 * The changes of the agent server (editor-agents.md decision 4, ADR-0416): a group of operations applied to the
 * document of a file, undone and redone through the {@link Workspace}, with the checks of the engine reader of its
 * format and in the journal of the session, as a person's changes; the picture of the edited state; the save, the only
 * way a change reaches the disk. A refused change changes nothing and throws, the tools answering a result marked as
 * an error.
 */
final class AgentChanges
{
    /** Member of the path. */
    private static final String PATH = AgentQueries.PATH;
    /** Member of the problem of a file. */
    private static final String PROBLEM = "problem";
    /** Member of whether a document is changed. */
    private static final String CHANGED = "changed";

    /** The workspace. */
    private final Workspace workspace;

    /**
     * Creates the changes of a workspace.
     *
     * @param workspace The workspace of the project.
     */
    AgentChanges(Workspace workspace)
    {
        this.workspace = workspace;
    }

    /**
     * Applies a group to the document of a file, opened at its first use.
     *
     * @param file The data file.
     * @param operations The operations of the group, RFC 6902 objects, at least one.
     * @param label The label of the group, {@code null} for none.
     * @return The result: the file, the label and the count of the operations applied, whether the document is changed.
     * @throws IOException If the file cannot be read.
     * @throws com.b3dgs.lionengine.DefinitionException If an operation is not valid, or the document refuses the group,
     *             naming its field; nothing changes.
     * @throws IllegalArgumentException If there is no operation.
     */
    ToolResult apply(File file, JsonArray operations, String label) throws IOException
    {
        final List<Operation> group = new ArrayList<>();
        final int count = operations == null ? 0 : operations.size();
        for (int i = 0; i < count; i++)
        {
            group.add(Operation.read(operations.get(i)));
        }
        workspace.open(file);
        workspace.apply(file, new OperationGroup(group, label));
        return changed(file, label, group.size());
    }

    /**
     * Undoes the last group of the document of a file.
     *
     * @param file The data file.
     * @return The result: the group undone, whether the document is changed.
     * @throws IllegalStateException If the file is not opened or has nothing to undo.
     */
    ToolResult undo(File file)
    {
        final OperationGroup undone = workspace.undo(file);
        return changed(file, undone.getLabel(), undone.size());
    }

    /**
     * Redoes the last group undone of the document of a file.
     *
     * @param file The data file.
     * @return The result: the group redone, whether the document is changed.
     * @throws IllegalStateException If the file is not opened or has nothing to redo.
     */
    ToolResult redo(File file)
    {
        final OperationGroup redone = workspace.redo(file);
        return changed(file, redone.getLabel(), redone.size());
    }

    /**
     * Draws the picture of a file in its edited state, as the command {@code render} draws it.
     *
     * @param file The data file.
     * @param width The width in pixels, {@code 0} for the default size.
     * @param height The height in pixels, {@code 0} for the default size.
     * @param steps The fixed steps of the view before the frame.
     * @return The PNG image.
     * @throws IOException If the file cannot be read.
     * @throws IllegalArgumentException If the format has no picture or the launcher gives no pictures.
     */
    ToolResult render(File file, int width, int height, int steps) throws IOException
    {
        final String refusal = DocumentPicture.getRefusal(workspace.getRegistry(), workspace.open(file).getFormat());
        if (refusal != null)
        {
            throw new IllegalArgumentException(refusal);
        }
        final int[] size = DocumentPicture.getSize(workspace, file, width, height);
        final PixelBuffer picture = DocumentPicture.draw(workspace, file, size[0], size[1], steps);
        final ByteArrayOutputStream png = new ByteArrayOutputStream();
        new PngEncoder().encode(picture, png);
        return ToolResult.image(png.toByteArray());
    }

    /**
     * Opens the document of a file again from the disk, its edits dropped.
     *
     * @param file The data file.
     * @return The result: the file, whether it is still opened, its problem when the disk version is refused.
     * @throws IOException If the file cannot be read.
     * @throws IllegalStateException If the file is not opened.
     */
    ToolResult reload(File file) throws IOException
    {
        final boolean opened = workspace.reload(file) != null;
        final ProjectFile data = workspace.getFile(file);
        final String path = AgentFiles.path(workspace, file);
        final JsonWriter writer = JsonWriter.compact();
        writer.beginObject().name(PATH).value(path).name("opened").value(opened).name(PROBLEM);
        if (data.hasProblem())
        {
            writer.value(Diagnostics.line(path, data.problem()));
        }
        else
        {
            writer.nullValue();
        }
        writer.endObject();
        return ToolResult.text(AgentMessage.text(writer));
    }

    /**
     * Saves the document of a file, or every changed document, then writes the journal of the session when asked. A
     * file written that has a problem is named with it and with the changed files not saved it comes from (ADR-0495),
     * then each other changed file that the save broke on the disk, with the files to save to repair it (ADR-0496).
     *
     * @param file The data file, {@code null} for every changed document.
     * @param journal The journal file, {@code null} for none.
     * @return The result: the files written, the journal written or {@code null}, the problems of the files written
     *         and of the files broken if any.
     * @throws IOException If a file cannot be written.
     * @throws IllegalStateException If the file is not opened.
     * @throws com.b3dgs.lionengine.DefinitionException If the reader of a format refuses the bytes of its document; the
     *             file is unchanged.
     */
    ToolResult save(File file, File journal) throws IOException
    {
        final List<File> saved = file == null ? findChanged() : List.of(file);
        final SaveCheck check = new SaveCheck(workspace, saved);
        for (final File changed : saved)
        {
            workspace.save(changed);
        }
        if (journal != null)
        {
            workspace.writeJournal(journal);
        }
        final JsonWriter writer = JsonWriter.compact();
        writer.beginObject().name("saved").beginArray();
        for (final File written : saved)
        {
            writer.value(AgentFiles.path(workspace, written));
        }
        writer.endArray().name("journal");
        if (journal == null)
        {
            writer.nullValue();
        }
        else
        {
            writer.value(journal.getPath());
        }
        writeProblems(writer, saved, check.findBroken());
        writer.endObject();
        return ToolResult.text(AgentMessage.text(writer));
    }

    /**
     * Finds the changed documents.
     *
     * @return Their files, in opening order.
     */
    private List<File> findChanged()
    {
        final List<File> changed = new ArrayList<>();
        for (final File opened : workspace.getOpened())
        {
            if (workspace.isChanged(opened))
            {
                changed.add(opened);
            }
        }
        return changed;
    }

    /**
     * Writes the member of the problems the save leaves on the disk; nothing without problem.
     *
     * @param writer The writer, in the object of the result.
     * @param saved The files saved.
     * @param broken The other files the save broke.
     */
    private void writeProblems(JsonWriter writer, List<File> saved, List<BrokenFile> broken)
    {
        final List<BrokenFile> problems = new ArrayList<>();
        for (final File file : saved)
        {
            final ProjectFile data = workspace.getFile(file);
            if (data.hasProblem())
            {
                problems.add(new BrokenFile(data.problem(), workspace.findUnsavedCauses(file)));
            }
        }
        problems.addAll(broken);
        if (!problems.isEmpty())
        {
            writer.name(AgentQueries.PROBLEMS).beginArray();
            for (final BrokenFile problem : problems)
            {
                writeProblem(writer, problem);
            }
            writer.endArray();
        }
    }

    /**
     * Writes the problem of a file the engine refuses on the disk.
     *
     * @param writer The writer, in the array of the problems.
     * @param refused The file, its problem and the files to save.
     */
    private void writeProblem(JsonWriter writer, BrokenFile refused)
    {
        final String path = AgentFiles.path(workspace, refused.problem().file());
        writer.beginObject().name(PATH).value(path).name(PROBLEM).value(Diagnostics.line(path, refused.problem()));
        writer.name("unsaved").beginArray();
        for (final File file : refused.unsaved())
        {
            writer.value(AgentFiles.path(workspace, file));
        }
        writer.endArray().endObject();
    }

    /**
     * Describes a group applied.
     *
     * @param file The file.
     * @param label The label of the group, {@code null} for none.
     * @param operations The count of its operations: those given for a group applied, those of the journal (with
     *            their tests) for a group undone or redone.
     * @return The result.
     */
    private ToolResult changed(File file, String label, int operations)
    {
        final JsonWriter writer = JsonWriter.compact();
        writer.beginObject().name(PATH).value(AgentFiles.path(workspace, file)).name("label");
        if (label == null)
        {
            writer.nullValue();
        }
        else
        {
            writer.value(label);
        }
        writer.name("operations").value(operations).name(CHANGED).value(workspace.isChanged(file)).endObject();
        return ToolResult.text(AgentMessage.text(writer));
    }
}
