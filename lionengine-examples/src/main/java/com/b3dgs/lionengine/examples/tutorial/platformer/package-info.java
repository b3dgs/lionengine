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
 * A small platform game in the spirit of Fox Hop, the second game of the tutorial website (ADR-0350 decision 12): a fox
 * runs and jumps through a level made in Tiled, takes the coins, avoids two hedgehogs and reaches its den.
 *
 * <p>
 * Each class has one role, explained by a page of the website: {@link PlatformerAssets} loads the Tiled level, the
 * images and the parallax background, {@link PlatformerSounds} the sounds; {@link LevelWorld} holds the world of the
 * entity component system and its standard systems; {@link Fox} is the hero and its traits, moved by
 * {@link FoxControl}; {@link Hedgehogs} walk along their {@link Patrol}; {@link Coins} count the coins taken;
 * {@link Area} answers the overlap questions; {@link Level} plays the rules of each step; {@link PlatformerCamera}
 * follows the fox; {@link LevelView} draws; {@link Platformer} wires everything in a {@code composition} world scene;
 * {@link PlatformerDesktop} opens the window. The images and the sounds are copies of those of Fox Hop, packaged next
 * to the classes.
 * </p>
 */
package com.b3dgs.lionengine.examples.tutorial.platformer;
