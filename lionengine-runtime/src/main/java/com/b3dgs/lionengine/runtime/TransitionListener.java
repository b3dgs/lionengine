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
 * Observes the transitions of a {@link SceneFlow} when they apply, on the runtime thread (ADR-0036, REQ-SCENE-008).
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface TransitionListener
{
    /**
     * Called once a transition is applied: the scenes it leaves are left and its target is entered.
     *
     * @param fromId The id of the scene on top when the trigger was fired, {@code null} if the game entered that scene
     *            itself.
     * @param trigger The trigger name.
     * @param toId The id of the target scene, {@code null} for a pop and an exit.
     */
    void onTransition(String fromId, String trigger, String toId);
}
