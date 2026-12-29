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
package com.b3dgs.lionengine.examples.network;

/**
 * Outcome of {@link SecureSessionExample}.
 *
 * @param fingerprint The fingerprint the host shows to its players.
 * @param friend {@code true} if the player who has the fingerprint joined.
 * @param shown The fingerprint shown to the player who had never met the host, at the first join.
 * @param refused {@code true} if this first join was refused.
 * @param accepted {@code true} if the player joined once the fingerprint was accepted.
 * @param players The players of the server at the end.
 *
 * @since 11.0.0
 */
public record SecureSessionResult(String fingerprint,
                                  boolean friend,
                                  String shown,
                                  boolean refused,
                                  boolean accepted,
                                  int players)
{
    // Values only.
}
