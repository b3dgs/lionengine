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
package com.b3dgs.lionengine.audio.codec.adplug;

/**
 * The emulator of the OPL sound chip (Yamaha YM3812 and YMF262) an {@link AdPlugDecoder} plays its music on (ADR-0360).
 *
 * @since 11.0.0
 */
public enum AdPlugEmulator
{
    /**
     * Nuked OPL3: the most accurate emulation, the default; about 2 % of a desktop core at 44,100 Hz. Its instances are
     * independent.
     */
    NUKED,
    /**
     * Woody OPL of DOSBox: about three times lighter than {@link #NUKED}, for slow devices. It keeps its state in
     * globals: it runs at the OPL rate, 49,716 Hz, resampled to the rate of the decoder, and its sources decode one at
     * a time, each read holding a lock shared by all of them.
     */
    WOODY;
}
