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
import com.b3dgs.lionengine.edit.Operation;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.graphics.ParticleLoader;
import com.b3dgs.lionengine.resources.ResourceKey;

/**
 * Opens a particle file written by hand as an edit document, changes it by one group of operations and saves it
 * (REQ-EDIT-007, REQ-EDIT-001, ADR-0332, ADR-0343).
 *
 * <p>
 * The file is read from its bytes with its resource key and its format. The gesture, dragging the slider of the drag
 * from 4 to 6, is one {@link OperationGroup}: a {@code test} of the old value, then a {@code replace}; a front-end
 * builds such groups and never changes the content another way. The saved form is the canonical one, the bytes the
 * {@code JsonWriter} of {@code core} writes: one member or element per line, the members in their order, a real number
 * as {@code 1.5} where the file had {@code 1.50}, an integer kept an integer; the engine reads the same values from
 * it. Headless; {@link #main()} logs the hashes, the revision and the saved file.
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
    /** Pointer of the drag. */
    private static final String DRAG = "/drag";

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
        return new OperationGroup(List.of(Operation.test(DRAG, OLD_DRAG), Operation.replace(DRAG, NEW_DRAG)), "drag");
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
        final EditDocument document = EditDocument.open(file, DUST, ParticleLoader.FORMAT);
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
        final String before = EditDocument.open(file, DUST, ParticleLoader.FORMAT).getHash();
        final EditDocument document = edit(file);
        log.log(LogLevel.INFO, "Hash of the file opened: " + before);
        log.log(LogLevel.INFO, "Hash after the gesture: " + document.getHash());
        log.log(LogLevel.INFO, "Revision:", document.getRevision());
        log.log(LogLevel.INFO, new String(document.toBytes(), StandardCharsets.UTF_8));
    }
}
