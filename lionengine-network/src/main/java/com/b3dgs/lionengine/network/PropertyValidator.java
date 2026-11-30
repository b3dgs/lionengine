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
package com.b3dgs.lionengine.network;

/**
 * Accepts or refuses the property changes that players request (REQ-NET-008, ADR-0039 section 6, ADR-0108).
 *
 * <p>
 * Called by {@link NetworkServer#update()} on the runtime thread, for a request of
 * {@link NetworkClient#requestProperty(String, String)} whose key and value are valid, that would change the
 * property, and that leaves the player at most {@value PlayerInfo#MAX_PROPERTIES} properties. Without a validator every
 * such request is accepted. The properties the server sets itself are not validated.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface PropertyValidator
{
    /**
     * Accepts or refuses a property change.
     *
     * @param player The player who requested it, with its current properties.
     * @param key The key.
     * @param value The value requested, or {@code null} for a removal.
     * @return {@code null} to accept the change, applied and sent to every player; otherwise the refusal text sent to
     *         the player (empty for none, at most 128 characters).
     */
    String validate(PlayerInfo player, String key, String value);
}
