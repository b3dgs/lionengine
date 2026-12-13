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
 * The level format of the engine, {@code lionengine.level} (ADR-0333, ADR-0380, REQ-EDIT-008): the model of a level,
 * a plain immutable record of its size, its tile layers and object layers, its shapes, its properties and the keys of
 * the resources it names; its reader, which checks the whole file and reports each error with the file, the line, the
 * column and the JSON path; and its writer, which writes a model in the one layout of the {@code JsonWriter} of
 * {@code core}. Headless: a level holds no image, no tile map and no object; a game creates them from the model.
 */
package com.b3dgs.lionengine.level;
