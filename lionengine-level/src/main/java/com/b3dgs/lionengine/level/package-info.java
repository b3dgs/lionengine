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
 * The level format of the engine, {@code lionengine.level} (ADR-0333, ADR-0380, REQ-EDIT-008), and what a game makes of
 * a level: the model, its files and its tile maps.
 *
 * <p>
 * The model is a {@link com.b3dgs.lionengine.level.Level}: a plain immutable record of its size, its tile layers and
 * object layers, with their objects, shapes, entries, checkpoints and exits (REQ-EDIT-014), its properties and the keys
 * of the resources it names. It holds no image, no tile map and no object. {@link
 * com.b3dgs.lionengine.level.LevelReader} checks the whole file and reports each error with the file, the line, the
 * column and the JSON path; {@link com.b3dgs.lionengine.level.LevelWriter} writes a model in the one layout of the
 * {@code JsonWriter} of {@code core}.
 * </p>
 *
 * <p>
 * {@link com.b3dgs.lionengine.level.LevelMaps} creates the tile maps of a level over its tileset files, in the {@link
 * com.b3dgs.lionengine.tilemap.MapLayers} that the loaders of {@code tilemap} give too, at once, and
 * {@link com.b3dgs.lionengine.level.LevelPreload} a little at a time while another level is played, the files read on a
 * loading worker (REQ-SCENE-009). The objects of the model are created by {@code composition}.
 * </p>
 *
 * <p>
 * The package also holds the blocks file, {@code lionengine.blocks} (REQ-MAP-025, ADR-0434, ADR-0462): the named {@link
 * com.b3dgs.lionengine.level.TileBlocks} of a level designer, whose rows are written in the encoding of the rows of a
 * tile layer. Headless.
 * </p>
 */
package com.b3dgs.lionengine.level;
