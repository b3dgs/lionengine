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
 * Crimson Fell, a medieval duel on a moor under snowy peaks: two soldiers, the crimson and the azure, fight with a
 * sword, an axe, a greatsword or a greataxe, behind a wooden shield or in heavy plate, each blow and each guard paid
 * with endurance.
 *
 * <p>
 * This package holds the rules, played without a window, a sound or an input device. A
 * {@link com.b3dgs.lionengine.showcase.fell.Duel} is a match of rounds between two
 * {@link com.b3dgs.lionengine.showcase.fell.Soldier}s: each step it takes one
 * {@link com.b3dgs.lionengine.showcase.fell.Intent} per side, filled by a player or by a
 * {@link com.b3dgs.lionengine.showcase.fell.Cpu}, and lists what happened as
 * {@link com.b3dgs.lionengine.showcase.fell.DuelEvent}s, and what they did of a
 * {@link com.b3dgs.lionengine.showcase.fell.Combo} or of a counterattack as
 * {@link com.b3dgs.lionengine.showcase.fell.Feat}s. Every number is in
 * {@link com.b3dgs.lionengine.showcase.fell.Tuning} and in the weapons, the armor and the difficulties. The sub-package
 * {@code app} holds what plays them on a machine: the scenes and the launcher, and under it one package per subject
 * for the drawing, the sounds, the input and the settings (ADR-0456, ADR-0504).
 * </p>
 */
package com.b3dgs.lionengine.showcase.fell;
