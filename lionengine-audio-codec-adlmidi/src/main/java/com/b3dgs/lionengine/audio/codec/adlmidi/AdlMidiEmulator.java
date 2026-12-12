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
package com.b3dgs.lionengine.audio.codec.adlmidi;

/**
 * The emulator of the OPL3 sound chip (Yamaha YMF262) an {@link AdlMidiDecoder} plays its music on (ADR-0369).
 *
 * <p>
 * The three emulators play the same notes for the same length; they differ in accuracy and cost. Their instances are
 * independent: the sources of every emulator decode in parallel.
 * </p>
 *
 * @since 11.0.0
 */
public enum AdlMidiEmulator
{
    /** Nuked OPL3: the most accurate emulation, the default; about 3.4 % of a desktop core at 44,100 Hz. */
    NUKED,
    /** DOSBox OPL3: the lightest, less accurate; about 0.13 % of a desktop core at 44,100 Hz, for slow devices. */
    DOSBOX,
    /**
     * Opal, the emulator of Reality AdLib Tracker: between the two others; about 1.3 % of a desktop core at
     * 44,100 Hz.
     */
    OPAL;
}
