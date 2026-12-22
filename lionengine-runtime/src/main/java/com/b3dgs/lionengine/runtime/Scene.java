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
package com.b3dgs.lionengine.runtime;

/**
 * Lifecycle contract of a scene: one screen of the game, such as a menu or a level (ADR-0021, ADR-0031, ADR-0036,
 * REQ-SCENE-001).
 *
 * <p>
 * The scene manager calls, in this order: {@link #enter()} once before the first update; {@link #update(double)} once
 * per fixed step while the scene is on top of the stack; {@link #render(double, double)} once per presentation while
 * the scene is in the stack, bottom to top; {@link #exit()} once when it leaves the stack.
 * </p>
 *
 * <p>
 * {@link #exit()} is called exactly once for each call of {@link #enter()}, also when that {@link #enter()} threw
 * (ADR-0458): what a scene acquires in {@link #enter()} is released in {@link #exit()}, and only there. An instance
 * that left the stack may be entered again, so {@link #enter()} starts a new life of the scene each time.
 * </p>
 *
 * <p>
 * A scene knows no world, camera, graphics or audio type through this contract; it composes them itself, or uses the
 * optional {@code composition} module. Thread: runtime thread only.
 * </p>
 *
 * @since 11.0.0
 */
public interface Scene
{
    /**
     * Called once before the first update: acquire resources and start asynchronous loads. If it throws, the scene is
     * not added to the stack and {@link #exit()} is called, to release what was acquired before the failure.
     */
    void enter();

    /**
     * Runs one fixed simulation step while the scene is on top of the stack.
     *
     * @param stepSeconds The constant step duration in seconds.
     */
    void update(double stepSeconds);

    /**
     * Renders the scene; must not change simulation state.
     *
     * @param alpha The presentation factor in {@code [0, 1)}.
     * @param unscaledDeltaSeconds The real time elapsed since the previous render, in seconds, for presentation-only
     *            state.
     */
    void render(double alpha, double unscaledDeltaSeconds);

    /**
     * Called once for each call of {@link #enter()}, when the scene leaves the stack or when {@link #enter()} threw:
     * stop the sounds and the loads, then release the acquired resources. After a failed {@link #enter()}, only what
     * was acquired before the failure exists: check the rest for {@code null}.
     */
    void exit();
}
