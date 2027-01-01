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
 * The desktop editor on Swing and FlatLaf (ADR-0334, ADR-0363): the window over the {@code Workspace} of the module
 * {@code editor}, and its launcher, {@link com.b3dgs.lionengine.editor.swing.SwingLauncher}, which runs a command of
 * the command line when given one. Desktop only; no engine module depends on it. The documents, the inspector model,
 * the views of the engine and their platform are headless, in {@code editor}, and so are the gestures of the level tab,
 * in {@code editor.view.level} (ADR-0480); the components are here.
 *
 * <p>
 * Where to look, by feature:
 * </p>
 * <ul>
 * <li>the window: {@code EditorWindow}, {@code EditorShell} (what the menus and the keys do), {@code EditorMenus},
 * {@code EditorToolBar}, {@code StatusBar}, {@code WelcomePage}, {@code QuickOpen}, {@code ShellLayout},
 * {@code DocumentTabs}, {@code ProblemsPanel}, {@code EditorState}, {@code Themes};</li>
 * <li>the project panel: {@code ProjectPanel}, its tree {@code ProjectTree} ({@code TreeNodes}, {@code TreeEntry},
 * {@code TreeCells}), its filter {@code ProjectFilter} and {@code KindsMenu}, the names in {@code FileNames};</li>
 * <li>the icons and the pictures: {@code EditorIcon}, {@code IconShape}, {@code PictureIcon}, {@code ColorIcon},
 * {@code Thumbnails} and {@code IconCells}; what the components share: {@code Widgets}, {@code Panes};</li>
 * <li>a tab: {@code TabContents} chooses it by the format, {@code PreviewViews} opens its view ({@code ViewPanel},
 * {@code ViewTimer}, {@code ViewControls}), {@code PreviewPane} lays out what the tabs share, {@code RefusalLine} tells
 * what was refused; {@code ParticleTab}, {@code SheetTab}, {@code ObjectTab}, {@code LevelTab} and
 * {@code LevelThemeTab}; {@code GameTab} for a view the game registered;</li>
 * <li>the level tab: {@code LevelCanvas} gives the pointer to the {@code LevelTools} of {@code editor.view.level},
 * {@code ToolStrip} the icons of the tools, {@code LevelPalettes} holds the palettes they read, {@code
 * DefinitionPictures} the pictures of the objects, {@code BrushAssistant} helps the brush, {@code LevelOverlay} is
 * what is drawn over the view, {@code LevelSides} the palettes and the inspectors, {@code LayerList} the layers;</li>
 * <li>the tools of a game in the level tab: {@code GameTool}, {@code GameToolFactory}, {@code GameToolContext} and
 * {@code GameToolPress} are public; {@code GameTools} holds those of a tab, {@code LevelToolContext} is their context,
 * {@code TabFiles} the files they change and {@code TabHistory} the undo over them, {@code PenTiles} the tiles of the
 * pen;</li>
 * <li>the ready tools a game gives to its launcher: the packages {@code ground} and {@code checkpoint}, over
 * {@code GroundSurface}; what the tools and the inspectors of a game are made of: {@code Form}, {@code FormNumber} and
 * the package {@code color};</li>
 * <li>the inspector: {@code InspectorPanel}, its lines in {@code RowsPanel}, {@code RowLayout}, {@code RowText} and
 * {@code RowFolds}, one component per kind of row in {@code RowEditors},
 * {@code NumberEditor}, {@code TextEditors}, {@code ChoiceEditors} and {@code StructureEditors};
 * {@code ObjectInspector} puts the position of a placed object over the same panel;</li>
 * <li>a running game: {@code GameControls}, {@code GameDialogs}; the stage map: {@code StageMapPanel},
 * {@code StageMapView}; the imports: {@code LevelImports}, {@code PictureImports}.</li>
 * </ul>
 */
package com.b3dgs.lionengine.editor.swing;
