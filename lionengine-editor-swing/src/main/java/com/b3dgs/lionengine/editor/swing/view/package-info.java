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
 * The views of the engine in the desktop editor (desktop-editor.md batch 5, ADR-0364): the editor platform, which
 * gives the {@code AwtSurface} of {@code platform-awt} over a canvas never shown so that {@code AwtRenderBackend}
 * draws the logical frame only; the view component, which copies the logical frame after each present and paints it
 * scaled by a whole factor; the timer that iterates the views shown, on the Swing event thread.
 */
package com.b3dgs.lionengine.editor.swing.view;
