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
 * Debug overlay (ADR-0215): what a developer looks at while the game runs, drawn as render commands over the logical
 * frame. {@link com.b3dgs.lionengine.debug.FrameStats} keeps the frame times and simulation steps of the last frames;
 * {@link com.b3dgs.lionengine.debug.LogConsole} is a log sink keeping the last messages; the
 * {@link com.b3dgs.lionengine.debug.DebugOverlay} draws them in a panel with a graph of the frame times, the entries
 * and draw calls of the frame, the heap in use and, when the game gives an
 * {@link com.b3dgs.lionengine.debug.AllocationCounter}, the bytes allocated per frame;
 * {@link com.b3dgs.lionengine.debug.CollisionBoxes} outlines the collision boxes and circles of the objects of a world
 * through the view of a camera, and {@link com.b3dgs.lionengine.debug.BodyOutlines} the shapes of their rigid bodies
 * (ADR-0377). Optional: a game includes it in its development builds, and no engine module depends on it. Runtime
 * thread, except the log console, which any thread may log to; drawing allocates nothing.
 */
package com.b3dgs.lionengine.debug;
