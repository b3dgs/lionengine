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

import java.io.File;
import java.io.IOException;

/**
 * A save refused by a {@link Workspace}: the file of the document was changed on the disk since it was read or written,
 * by another program or another person, and the save would drop that change (ADR-0469).
 *
 * <p>
 * The file and the document are unchanged. The content of the disk counts as seen from then on, as after a
 * {@link WorkspaceChange#CONFLICT}: the caller asks once, then either takes the content of the disk
 * ({@link Workspace#reload(File)}) or saves again to write over it.
 * </p>
 *
 * @since 11.0.0
 */
@SuppressWarnings("serial")
public final class SaveConflictException extends IOException
{
    /** The file changed on the disk. */
    private final File file;

    /**
     * Creates the refusal of a save.
     *
     * @param file The file changed on the disk (never {@code null}).
     */
    public SaveConflictException(File file)
    {
        super("Not saved, the file was changed on the disk since it was read: " + file);

        this.file = file;
    }

    /**
     * Returns the file changed on the disk.
     *
     * @return The file, absolute and normalized.
     */
    public File getFile()
    {
        return file;
    }
}
