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
 * The gestures of a level (REQ-EDIT-006, ADR-0389, ADR-0480), without a toolkit:
 * {@link com.b3dgs.lionengine.editor.view.level.LevelTools} gives each press of the pointer to the tool selected, over
 * the {@link com.b3dgs.lionengine.editor.view.LevelPreview} that shows the level, and each gesture is one group of the
 * level document. A front end gives the pointer in meters, its palettes
 * ({@link com.b3dgs.lionengine.editor.view.level.LevelChoices}) and its questions
 * ({@link com.b3dgs.lionengine.editor.view.level.LevelPrompt}), and draws the gesture in progress. The level tab of the
 * desktop editor is one.
 */
package com.b3dgs.lionengine.editor.view.level;
