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
/**
 * The inspector model of the desktop editor (desktop-editor.md, "Inspector model", ADR-0362): the rows of a document
 * generated from the schema of its format and of its traits, their values at a revision, and the operation groups of a
 * change, of a structural edit and of a gesture, posted through the {@link com.b3dgs.lionengine.editor.Workspace}.
 * Headless: the components of the desktop editor only show the rows.
 */
package com.b3dgs.lionengine.editor.inspector;
