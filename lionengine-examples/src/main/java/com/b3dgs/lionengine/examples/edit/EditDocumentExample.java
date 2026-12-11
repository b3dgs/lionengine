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
package com.b3dgs.lionengine.examples.edit;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.LogLevel;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.EditFormat;
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.ResourceKey;
import com.b3dgs.lionengine.resources.Resources;

/**
 * Opens a particle file written by hand as an edit document, changes it by one group of operations, checked by the
 * engine's particle reader, undoes it and saves it (REQ-EDIT-007, REQ-EDIT-001, ADR-0332, ADR-0343, ADR-0344).
 *
 * <p>
 * The file is read from its bytes with its resource key, its edit format ({@link #PARTICLES}: the format name, the
 * schema and the check of {@link ParticleLoader}) and the resources of the game. The gesture, dragging the slider of
 * the drag from 4 to 6, is one {@link OperationGroup}: a {@code test} of the old value, then a {@code replace}; a
 * front-end builds such groups and never changes the content another way. Before the document takes the change,
 * {@link ParticleLoader#load(Resources, ResourceKey)} reads it through the resources, which serve the new bytes under
 * the key of the file first: a drag below zero is refused by the reader, naming the field and the parameter, and
 * changes nothing. Undo applies the inverse of the gesture, checked the same way. The saved form is the canonical one,
 * the bytes the {@code JsonWriter} of {@code core} writes: one member or element per line, the members in their order,
 * a real number as {@code 1.5} where the file had {@code 1.50}, an integer kept an integer; the engine reads the same
 * values from it. Headless; {@link #main()} logs the hashes, the revision, the refusal and the saved file.
 * </p>
 *
 * @since 11.0.0
 */
public final class EditDocumentExample
{
    /** Key of the particle file. */
    public static final ResourceKey DUST = new ResourceKey("particles/dust.json");
    /** The particle file, as written by hand. */
    public static final String DUST_FILE = """
        {
          "format": "lionengine.particles",
          "version": 1,
          "comment": "Dust raised by the feet",
          "rate": 8,
          "speed": [0.5, 1.50],
          "life": [0.4, 0.8],
          "gravity": [0, 2],
          "drag": 4,
          "opacity": {"start": 0.6, "end": 0}
        }
        """;
    /** Drag before the gesture. */
    public static final long OLD_DRAG = 4L;
    /** Drag after the gesture. */
    public static final long NEW_DRAG = 6L;
    /** Drag below zero, which the particle reader refuses. */
    public static final long NEGATIVE_DRAG = -1L;
    /** Edit format of the particle files: checked by the engine's particle reader, through the resources. */
    public static final EditFormat PARTICLES = new EditFormat(ParticleLoader.FORMAT,
                                                              ParticleLoader.getSchema(),
                                                              (root, resources, key) -> ParticleLoader.load(resources,
                                                                                                            key));
    /** Pointer of the drag. */
    private static final String DRAG = "/drag";
    /** Label of the drag gestures. */
    private static final String LABEL = "drag";
    /** Start of the log line of the revision. */
    private static final String REVISION = "Revision:";

    /**
     * Private constructor.
     */
    private EditDocumentExample()
    {
        throw new UnsupportedOperationException();
    }

    /**
     * Returns the group of the gesture: the drag tested at its old value, then replaced.
     *
     * @return The group, labeled {@code drag}.
     */
    public static OperationGroup dragGesture()
    {
        return new OperationGroup(List.of(Operation.test(DRAG, OLD_DRAG), Operation.replace(DRAG, NEW_DRAG)), LABEL);
    }

    /**
     * Returns the group of a drag below zero, which the particle reader refuses.
     *
     * @return The group, labeled {@code drag}.
     */
    public static OperationGroup negativeDrag()
    {
        return new OperationGroup(List.of(Operation.replace(DRAG, NEGATIVE_DRAG)), LABEL);
    }

    /**
     * Opens the particle file with the resources of a game that has no other file.
     *
     * @param file The bytes of the particle file, in UTF-8.
     * @return The document, at revision 0.
     * @throws DefinitionException If the file is not a particle file the engine reads.
     */
    public static EditDocument open(byte[] file)
    {
        return EditDocument.open(file, DUST, PARTICLES, new Resources());
    }

    /**
     * Opens the particle file and applies the gesture.
     *
     * @param file The bytes of the particle file, in UTF-8.
     * @return The document, at revision 1; its canonical bytes are the file to save.
     * @throws DefinitionException If the file is not a particle file, or the drag is not {@link #OLD_DRAG}.
     */
    public static EditDocument edit(byte[] file)
    {
        final EditDocument document = open(file);
        document.apply(dragGesture());
        return document;
    }

    /**
     * Runs the example: opens {@link #DUST_FILE}, applies the gesture and logs the saved file.
     */
    // CHECKSTYLE IGNORE LINE: UncommentedMain
    public static void main()
    {
        final Log log = new Log();
        log.setLevel(LogLevel.INFO);

        final byte[] file = DUST_FILE.getBytes(StandardCharsets.UTF_8);
        final String before = open(file).getHash();
        final EditDocument document = edit(file);
        log.log(LogLevel.INFO, "Hash of the file opened: " + before);
        log.log(LogLevel.INFO, "Hash after the gesture: " + document.getHash());
        log.log(LogLevel.INFO, REVISION, document.getRevision());
        log.log(LogLevel.INFO, new String(document.toBytes(), StandardCharsets.UTF_8));
        try
        {
            document.apply(negativeDrag());
        }
        catch (final DefinitionException exception)
        {
            log.log(LogLevel.INFO, "Refused by the particle reader: " + exception.getMessage());
        }
        document.undo();
        log.log(LogLevel.INFO, "Hash after the undo: " + document.getHash());
        log.log(LogLevel.INFO, REVISION, document.getRevision());
    }
}
