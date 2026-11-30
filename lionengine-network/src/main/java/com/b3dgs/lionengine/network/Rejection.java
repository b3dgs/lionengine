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
 * A refused connect request, kept so that the same request receives the same answer again (REQ-NET-005, ADR-0039
 * section 4, ADR-0103).
 *
 * @param nonce The nonce of the refused request.
 * @param reason The reason of the refusal.
 * @param text The text of the refusal, empty when none.
 * @param time The time of the refusal, in nanoseconds.
 */
record Rejection(long nonce, RejectReason reason, String text, long time)
{
}
