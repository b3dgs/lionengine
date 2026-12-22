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
package com.b3dgs.lionengine.ecs;

/**
 * A {@link GameSystem} that knows its place in the step: the slot of its order among the systems of a world
 * (REQ-ECS-008, ADR-0034, ADR-0463).
 *
 * <p>
 * The standard systems implement it, so a game adds one with {@link World#addSystem(SlottedSystem)}, without naming its
 * slot a second time: {@code world.addSystem(new MovementSystem(world));}. A game system that is always run at the same
 * place may implement it too. {@link World#addSystem(GameSystem, int)} still gives any system, this one included, a
 * slot chosen by the game; a system without a slot of its own, such as a lambda, is added that way.
 * </p>
 *
 * @since 11.0.0
 */
public interface SlottedSystem extends GameSystem
{
    /**
     * Returns the slot of the system, read once, when it is added to a world.
     *
     * @return The ordering slot, lower first, always the same for one system.
     */
    int getSlot();
}
