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
 * Atari ST and Amiga music decoding on the sc68 emulator, on the desktop and on Android:
 * {@link com.b3dgs.lionengine.audio.codec.sc68.Sc68Decoder} decodes SC68 and SNDH files,
 * {@link com.b3dgs.lionengine.audio.codec.sc68.SonicArrangerDecoder} Sonic Arranger modules, entirely or by streaming,
 * for the long sounds and the short sounds of {@code audio-api} (ADR-0355, REQ-AUDIO-002).
 *
 * <p>
 * The only module allowed to use the sc68 binding ({@code com.b3dgs.sc68}); no sc68 type appears in its public API.
 * Shared code (Java 21, dexed on Android, ADR-0044); the native library comes from the natives JARs or the AAR of
 * {@code com.b3dgs:sc68}, added by the game. The game registers the decoders explicitly (ADR-0020).
 * </p>
 */
package com.b3dgs.lionengine.audio.codec.sc68;
