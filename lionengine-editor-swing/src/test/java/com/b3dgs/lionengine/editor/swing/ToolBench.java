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
package com.b3dgs.lionengine.editor.swing;

import java.awt.Component;
import java.awt.Container;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.b3dgs.lionengine.DefinitionException;
import com.b3dgs.lionengine.edit.EditDocument;
import com.b3dgs.lionengine.edit.OperationGroup;
import com.b3dgs.lionengine.editor.EditorRegistry;
import com.b3dgs.lionengine.editor.LevelPen;
import com.b3dgs.lionengine.editor.LevelShown;
import com.b3dgs.lionengine.editor.Workspace;
import com.b3dgs.lionengine.editor.view.level.LevelEdit;
import com.b3dgs.lionengine.level.Level;
import com.b3dgs.lionengine.level.LevelLoader;

/**
 * The tab of a level without a window: it gives a tool the documents of a project, changed in memory only, and presses
 * the mouse on it.
 */
public final class ToolBench implements GameToolContext
{
    /** How far a press finds something, tiles. */
    private static final double NEAR = 0.25;

    /** The project. */
    private final Workspace workspace;
    /** The level. */
    private final File file;
    /** The documents changed, the last one last. */
    private final List<File> changed = new ArrayList<>();
    /** Why changes were refused. */
    private final List<String> refusals = new ArrayList<>();
    /** The last message, {@code null} for none. */
    private String message;
    /** The tool, {@code null} until it is given. */
    private GameTool tool;
    /** {@code true} while the properties are asked for. */
    private boolean properties;
    /** What the last drawing did. */
    private final List<String> drawn = new ArrayList<>();

    /**
     * Open a level.
     * 
     * @param workspace The project.
     * @param file The level.
     * @throws IOException If the level cannot be read.
     */
    private ToolBench(Workspace workspace, File file) throws IOException
    {
        super();
        this.workspace = workspace;
        this.file = file;
        workspace.open(file);
    }

    /**
     * Open a level of a folder, with the formats of the engine.
     * 
     * @param folder The data folder.
     * @param level The key of the level.
     * @param pixelsPerMeter The pixels of a tile.
     * @return The tab.
     * @throws IOException If the level cannot be read.
     */
    public static ToolBench open(Path folder, String level, double pixelsPerMeter) throws IOException
    {
        final EditorRegistry registry = Projects.engine();
        registry.setPixelsPerMeter(pixelsPerMeter);
        return new ToolBench(new Workspace(registry, List.of(folder.toFile())), new File(folder.toFile(), level));
    }

    /**
     * Find a component by its name.
     * 
     * @param <T> Its type.
     * @param parent Where to find it.
     * @param type Its type.
     * @param name Its name.
     * @return The component, {@code null} if there is none.
     */
    public static <T extends Component> T find(Container parent, Class<T> type, String name)
    {
        T found = null;
        for (final Component component : parent.getComponents())
        {
            if (found == null && type.isInstance(component) && name.equals(component.getName()))
            {
                found = type.cast(component);
            }
            else if (found == null && component instanceof final Container container)
            {
                found = find(container, type, name);
            }
        }
        return found;
    }

    /**
     * Find the components of a type.
     * 
     * @param <T> The type.
     * @param parent Where to find them.
     * @param type The type.
     * @return The components.
     */
    public static <T extends Component> List<T> findAll(Container parent, Class<T> type)
    {
        final List<T> found = new ArrayList<>();
        for (final Component component : parent.getComponents())
        {
            if (type.isInstance(component))
            {
                found.add(type.cast(component));
            }
            if (component instanceof final Container container)
            {
                found.addAll(findAll(container, type));
            }
        }
        return found;
    }

    /**
     * Show a tool.
     * 
     * @param shown The tool.
     */
    public void show(GameTool shown)
    {
        tool = shown;
        tool.update();
    }

    /**
     * Press, drag then release the mouse.
     * 
     * @param free {@code true} with the control key.
     * @param places The places: left then bottom, tiles.
     */
    public void drag(boolean free, double... places)
    {
        tool.press(new GameToolPress(places[0], places[1], NEAR, 1, free));
        for (int i = 2; i < places.length; i += 2)
        {
            tool.drag(new GameToolPress(places[i], places[i + 1], NEAR, 1, free));
            draw();
        }
        tool.release(new GameToolPress(places[places.length - 2], places[places.length - 1], NEAR, 1, free));
    }

    /**
     * Click with the mouse.
     * 
     * @param x The place.
     * @param y The place.
     */
    public void click(double x, double y)
    {
        tool.move(new GameToolPress(x, y, NEAR, 0, false));
        draw();
        drag(false, x, y);
    }

    /**
     * Draw the tool.
     * 
     * @return What it draws: the name of each call.
     */
    public List<String> draw()
    {
        drawn.clear();
        final LevelPen pen = (LevelPen) Proxy.newProxyInstance(ToolBench.class.getClassLoader(),
                                                               new Class<?>[]
                                                               {
                                                                   LevelPen.class
                                                               },
                                                               (proxy, method, arguments) ->
                                                               {
                                                                   drawn.add(method.getName());
                                                                   return null;
                                                               });
        tool.draw(new LevelShown(workspace.getKey(file), workspace.getEditedResources(file), getLevel(), null), pen);
        return List.copyOf(drawn);
    }

    /**
     * Undo the last change.
     */
    public void undo()
    {
        workspace.undo(changed.remove(changed.size() - 1));
        tool.update();
    }

    /**
     * Get the number of changes.
     * 
     * @return The changes done and not undone.
     */
    public int getChanges()
    {
        return changed.size();
    }

    /**
     * Get the last message.
     * 
     * @return The message, {@code null} for none.
     */
    public String getMessage()
    {
        return message;
    }

    /**
     * Get why changes were refused: a tool offers only what the game takes.
     * 
     * @return The reasons, empty if each change was taken.
     */
    public List<String> getRefusals()
    {
        return List.copyOf(refusals);
    }

    /**
     * Tell whether the properties are shown.
     * 
     * @return {@code true} if the tool asked for them.
     */
    public boolean hasProperties()
    {
        return properties;
    }

    @Override
    public Workspace getWorkspace()
    {
        return workspace;
    }

    @Override
    public File getFile()
    {
        return file;
    }

    @Override
    public Level getLevel()
    {
        return new LevelLoader(workspace.getEditedResources(file)).load(workspace.getKey(file));
    }

    @Override
    public int getLayer()
    {
        return 0;
    }

    @Override
    public long getSeed()
    {
        return 1L;
    }

    @Override
    public boolean apply(LevelEdit edit)
    {
        return finish(file, edit.apply(workspace, file));
    }

    @Override
    public EditDocument open(File other)
    {
        try
        {
            final EditDocument document = workspace.getDocument(other);
            return document == null ? workspace.open(other) : document;
        }
        catch (final IOException exception)
        {
            throw new UncheckedIOException(exception);
        }
    }

    @Override
    public boolean apply(File other, OperationGroup group)
    {
        String refused = null;
        try
        {
            open(other);
            workspace.apply(other, group);
        }
        catch (final DefinitionException | IllegalArgumentException exception)
        {
            refused = exception.getMessage();
        }
        return finish(other, refused);
    }

    /**
     * Finish a change.
     * 
     * @param other The document.
     * @param refused Why it was refused, {@code null} if it was not.
     * @return {@code true} if it was accepted.
     */
    private boolean finish(File other, String refused)
    {
        message = refused;
        if (refused == null)
        {
            changed.add(other);
            tool.update();
        }
        else
        {
            refusals.add(refused);
        }
        return refused == null;
    }

    @Override
    public void showProperties(boolean shown)
    {
        properties = shown;
    }

    @Override
    public void center(double x, double y)
    {
        // No window.
    }

    @Override
    public void tell(String text)
    {
        message = text;
    }

    @Override
    public void repaint()
    {
        // No window.
    }
}
