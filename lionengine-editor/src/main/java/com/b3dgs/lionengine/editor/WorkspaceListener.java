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

/**
 * Receives the changes of a {@link Workspace} (ADR-0361).
 *
 * <p>
 * Called on the thread that drives the workspace, during the call that made the change and after it was made; a
 * listener reads the workspace from there. It may add a listener or remove one, itself included (ADR-0469): the change
 * being delivered still goes to the listeners there were when it was made, and to no other.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface WorkspaceListener
{
    /**
     * Notifies a change of the workspace.
     *
     * @param change The change (never {@code null}).
     * @param file The data file concerned, absolute and normalized, as {@link ProjectFile#file()} gives it (never
     *            {@code null}); a folder of the project for {@link WorkspaceChange#FILES}.
     */
    void notifyWorkspaceChanged(WorkspaceChange change, File file);
}
