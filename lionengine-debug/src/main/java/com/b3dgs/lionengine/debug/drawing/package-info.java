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
 * Debug drawings over the world (ADR-0477): each a {@link com.b3dgs.lionengine.debug.drawing.WorldDrawing}, created
 * with the shapes that draw it, drawn through the view of a camera, its families switched and colored apart. {@link
 * com.b3dgs.lionengine.debug.drawing.CollisionBoxes} outlines the collision boxes and circles of the objects of a
 * world, {@link com.b3dgs.lionengine.debug.drawing.BodyOutlines} the shapes of their rigid bodies (ADR-0377), {@link
 * com.b3dgs.lionengine.debug.drawing.TileCollisionDrawing} what the collision sees of a tile map and {@link
 * com.b3dgs.lionengine.debug.drawing.LevelMarkersDrawing} the markers of a level (ADR-0431). Runtime thread; drawing
 * allocates nothing.
 */
package com.b3dgs.lionengine.debug.drawing;
