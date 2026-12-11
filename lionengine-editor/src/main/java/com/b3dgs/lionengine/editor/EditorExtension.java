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
package com.b3dgs.lionengine.editor;

/**
 * What a module or a game adds to the editor, by explicit registration (ADR-0334 decision 5): no plugin loader, no
 * {@code ServiceLoader}, no class loading by name (ADR-0020).
 *
 * <p>
 * The editor ships the extension of the engine modules ({@link EngineExtension}); a game writes its own launcher, a
 * {@code main} of a few lines, that gives its extensions to {@link EditorLauncher#launch(String[],
 * java.io.PrintStream, java.io.PrintStream, EditorExtension...)} after the one of the engine. An extension registers
 * the trait factories of the game, with the same registration code as its game {@code main}, and the readers of its
 * own formats.
 * </p>
 *
 * <p>
 * Called once, on the thread that launches the editor, before any command runs.
 * </p>
 *
 * @since 11.0.0
 */
@FunctionalInterface
public interface EditorExtension
{
    /**
     * Registers what this extension adds to the editor.
     *
     * @param registry The editor registry to fill (never {@code null}).
     */
    void register(EditorRegistry registry);
}
