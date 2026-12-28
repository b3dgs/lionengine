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
package com.b3dgs.lionengine.composition;

import com.b3dgs.lionengine.Checks;
import com.b3dgs.lionengine.Log;
import com.b3dgs.lionengine.RegistryIds;
import com.b3dgs.lionengine.platform.DisplayRequest;
import com.b3dgs.lionengine.platform.LogicalSize;
import com.b3dgs.lionengine.platform.ScreenMode;
import com.b3dgs.lionengine.platform.WindowIcon;
import com.b3dgs.lionengine.resources.FileStorageProvider;
import com.b3dgs.lionengine.resources.Resources;
import com.b3dgs.lionengine.resources.SaveStore;
import com.b3dgs.lionengine.runtime.LoopConfig;

/**
 * The options a game gives the launcher of its front-end, written once for all of them: its window, its logical frame,
 * its display, its loop, the capacity of its command buffer, its gamepads, its saves, the files of its shaders and its
 * log (ADR-0487, ADR-0490, ADR-0542).
 *
 * <p>
 * A game starts from {@link #of(String, int, int)} and changes what it needs with the {@code with} methods, which
 * return a copy with one value changed:
 * </p>
 *
 * <pre>
 * LaunchOptions.of("My game", 320, 180).withStorage("my-game").withIcon(icon)
 * </pre>
 *
 * <p>
 * Every option applies on every front-end but three. The title and the icon need a window: Android takes both from the
 * manifest of the application, iOS from its property list, and the launch then logs that they are not shown, at
 * {@code INFO}. The files of the shaders need a renderer that runs shaders: the AWT one does not use them, and a custom
 * filter without a version for the CPU is skipped there and reported in the effective result, as always. The gamepads
 * are left out on the desktop only: Android and iOS have their own, always there, and ignore the option. The display
 * request is best effort, as always: what the platform applied is its effective result ({@code platform-api}). The name
 * of the saves is the name of a folder of the user on the desktop; on Android and iOS, the saves go to the private
 * folder of the application, which is already that of the game. Immutable and thread-safe.
 * </p>
 *
 * @param title The title of the window, possibly empty.
 * @param icon The icon of the window, {@code null} for the engine icon ({@link WindowIcon#getEngineIcon()}).
 * @param size The size of the logical frame, in logical pixels.
 * @param display The first display request.
 * @param loop The loop configuration, which holds the update rate.
 * @param commandCapacity The number of entries the command buffer of the frame holds before it grows.
 * @param gamepads {@code true} to open the gamepads, {@code false} to run a desktop game without them.
 * @param storage The name of the saves of the game, {@code null} to keep them in memory for the session.
 * @param readLimit The largest size of a save, in bytes.
 * @param shaders The resources that hold the shader files of the custom output filters of the game, given to the
 *            renderer; without any file for a game that has none.
 * @param log The log of the game, of its platform and of its loop.
 * @since 11.0.0
 */
public record LaunchOptions(String title,
                            WindowIcon icon,
                            LogicalSize size,
                            DisplayRequest display,
                            LoopConfig loop,
                            int commandCapacity,
                            boolean gamepads,
                            String storage,
                            int readLimit,
                            Resources shaders,
                            Log log)
{
    /** Default capacity of the command buffer of the frame, in entries: 1,024. */
    public static final int DEFAULT_COMMAND_CAPACITY = 1024;

    /**
     * Creates the usual options: the engine icon, a window of the size of the logical frame
     * ({@link DisplayRequest#of(ScreenMode)} with {@link ScreenMode#WINDOWED}), {@link LoopConfig#DEFAULT}, a command
     * buffer of {@link #DEFAULT_COMMAND_CAPACITY} entries, the gamepads, no saves, no shader file and a new
     * {@link Log}.
     *
     * @param title The title of the window, possibly empty (never {@code null}).
     * @param width The width of the logical frame, in logical pixels (positive).
     * @param height The height of the logical frame, in logical pixels (positive).
     * @return The options.
     * @throws IllegalArgumentException If {@code title} is {@code null} or a size is not positive.
     */
    public static LaunchOptions of(String title, int width, int height)
    {
        return new LaunchOptions(title,
                                 null,
                                 new LogicalSize(width, height),
                                 DisplayRequest.of(ScreenMode.WINDOWED),
                                 LoopConfig.DEFAULT,
                                 DEFAULT_COMMAND_CAPACITY,
                                 true,
                                 null,
                                 SaveStore.DEFAULT_READ_LIMIT,
                                 new Resources(),
                                 new Log());
    }

    /**
     * Checks the name of the saves, the same rule as {@link FileStorageProvider#forUserData(String)} on every
     * front-end, so that a wrong name is seen wherever the game runs.
     *
     * @param storage The name, {@code null} for none.
     * @throws IllegalArgumentException If the name is not valid.
     */
    private static void checkStorage(String storage)
    {
        if (storage != null
            && (!RegistryIds.isValidName(storage) || storage.length() > FileStorageProvider.MAX_GAME_ID_LENGTH))
        {
            throw new IllegalArgumentException("Invalid name of the saves: " + storage);
        }
    }

    /**
     * Checks the read limit of the saves, the same rule as {@link SaveStore}, so that a wrong limit is seen where the
     * options are written.
     *
     * @param readLimit The limit, in bytes.
     * @throws IllegalArgumentException If the limit is out of range.
     */
    private static void checkReadLimit(int readLimit)
    {
        if (readLimit < 1 || readLimit > SaveStore.MAX_READ_LIMIT)
        {
            throw new IllegalArgumentException("Read limit of the saves out of range: " + readLimit);
        }
    }

    /**
     * Creates options.
     *
     * @param title The title of the window, possibly empty (never {@code null}).
     * @param icon The icon of the window, {@code null} for the engine icon.
     * @param size The size of the logical frame, in logical pixels (never {@code null}).
     * @param display The first display request (never {@code null}).
     * @param loop The loop configuration (never {@code null}).
     * @param commandCapacity The number of entries the command buffer of the frame holds before it grows (positive).
     * @param gamepads {@code true} to open the gamepads, {@code false} to run a desktop game without them.
     * @param storage The name of the saves of the game, {@code null} for none: a lower case letter, then lower case
     *            letters, digits, {@code _} and {@code -}, at most {@link FileStorageProvider#MAX_GAME_ID_LENGTH}
     *            characters.
     * @param readLimit The largest size of a save, in bytes, from 1 to {@link SaveStore#MAX_READ_LIMIT}.
     * @param shaders The resources holding the shader files (never {@code null}, possibly without any file).
     * @param log The log (never {@code null}).
     * @throws IllegalArgumentException If a non-nullable argument is {@code null}, the command capacity is not
     *             positive, the name of the saves is not valid or the read limit is out of range.
     */
    public LaunchOptions
    {
        Checks.notNull(title, "Title");
        Checks.notNull(size, "Logical size");
        Checks.notNull(display, "Display request");
        Checks.notNull(loop, "Loop configuration");
        Checks.notNull(shaders, "Shader resources");
        Checks.notNull(log, "Log");
        Checks.positive(commandCapacity, "Command capacity");
        checkStorage(storage);
        checkReadLimit(readLimit);
    }

    /**
     * Returns these options with another icon.
     *
     * @param image The icon of the window, {@code null} for the engine icon.
     * @return The changed copy.
     */
    public LaunchOptions withIcon(WindowIcon image)
    {
        return new LaunchOptions(title,
                                 image,
                                 size,
                                 display,
                                 loop,
                                 commandCapacity,
                                 gamepads,
                                 storage,
                                 readLimit,
                                 shaders,
                                 log);
    }

    /**
     * Returns these options with another first display request.
     *
     * @param request The request (never {@code null}).
     * @return The changed copy.
     * @throws IllegalArgumentException If {@code request} is {@code null}.
     */
    public LaunchOptions withDisplay(DisplayRequest request)
    {
        return new LaunchOptions(title,
                                 icon,
                                 size,
                                 request,
                                 loop,
                                 commandCapacity,
                                 gamepads,
                                 storage,
                                 readLimit,
                                 shaders,
                                 log);
    }

    /**
     * Returns these options with another loop configuration, for example to cap the frame rate.
     *
     * @param config The configuration (never {@code null}).
     * @return The changed copy.
     * @throws IllegalArgumentException If {@code config} is {@code null}.
     */
    public LaunchOptions withLoop(LoopConfig config)
    {
        return new LaunchOptions(title,
                                 icon,
                                 size,
                                 display,
                                 config,
                                 commandCapacity,
                                 gamepads,
                                 storage,
                                 readLimit,
                                 shaders,
                                 log);
    }

    /**
     * Returns these options with another update rate, the rest of the loop configuration kept
     * ({@link LoopConfig#withUpdateRate(int)}).
     *
     * @param rate The number of fixed steps per second, in Hz.
     * @return The changed copy.
     * @throws IllegalArgumentException If the loop refuses the rate.
     */
    public LaunchOptions withUpdateRate(int rate)
    {
        return withLoop(loop.withUpdateRate(rate));
    }

    /**
     * Returns these options with another capacity of the command buffer of the frame
     * ({@link GameWiring#getCommands()}). The buffer doubles its capacity when a frame holds more entries, then keeps
     * it: a game whose busiest frame is known gives its count here, so that no frame allocates (ADR-0542).
     *
     * @param capacity The number of entries the buffer holds before it grows (positive).
     * @return The changed copy.
     * @throws IllegalArgumentException If {@code capacity} is not positive.
     */
    public LaunchOptions withCommandCapacity(int capacity)
    {
        return new LaunchOptions(title,
                                 icon,
                                 size,
                                 display,
                                 loop,
                                 capacity,
                                 gamepads,
                                 storage,
                                 readLimit,
                                 shaders,
                                 log);
    }

    /**
     * Returns these options with or without the gamepads. Without them, a launcher of the desktop opens no gamepad and
     * loads no gamepad library, whose natives make a Java 25 runtime print warnings: the game sees no gamepad slot, as
     * on a machine without that library, and a game in the AWT window may leave that library out of its package
     * (ADR-0542). On Android the option is ignored: the gamepads are those of the system.
     *
     * @param enabled {@code true} to open the gamepads, the default, {@code false} to run without them.
     * @return The changed copy.
     */
    public LaunchOptions withGamepads(boolean enabled)
    {
        return new LaunchOptions(title,
                                 icon,
                                 size,
                                 display,
                                 loop,
                                 commandCapacity,
                                 enabled,
                                 storage,
                                 readLimit,
                                 shaders,
                                 log);
    }

    /**
     * Returns these options with the saves of the game kept under a name, each at most
     * {@link SaveStore#DEFAULT_READ_LIMIT} bytes long.
     *
     * @param name The name, for example {@code my-game}; {@code null} to keep the saves in memory for the session.
     * @return The changed copy.
     * @throws IllegalArgumentException If the name is not valid.
     */
    public LaunchOptions withStorage(String name)
    {
        return withStorage(name, SaveStore.DEFAULT_READ_LIMIT);
    }

    /**
     * Returns these options with the saves of the game kept under a name, for saves that may be longer than the default
     * read limit.
     *
     * @param name The name, for example {@code my-game}; {@code null} to keep the saves in memory for the session.
     * @param limit The largest size of a save, in bytes, from 1 to {@link SaveStore#MAX_READ_LIMIT}.
     * @return The changed copy.
     * @throws IllegalArgumentException If the name is not valid or the limit is out of range.
     */
    public LaunchOptions withStorage(String name, int limit)
    {
        return new LaunchOptions(title,
                                 icon,
                                 size,
                                 display,
                                 loop,
                                 commandCapacity,
                                 gamepads,
                                 name,
                                 limit,
                                 shaders,
                                 log);
    }

    /**
     * Returns these options with the resources of the shader files of the game: the launcher gives them to the renderer
     * it creates, so that the game registers its custom output filters
     * ({@link com.b3dgs.lionengine.render.RenderBackend#register(com.b3dgs.lionengine.render.CustomFilter)}) in its
     * factory, where their shaders are read (ADR-0490). A front-end whose renderer runs no shader ignores them. They
     * stay those of the game, which may read other files through them.
     *
     * @param resources The resources holding the shader files (never {@code null}).
     * @return The changed copy.
     * @throws IllegalArgumentException If {@code resources} is {@code null}.
     */
    public LaunchOptions withShaders(Resources resources)
    {
        return new LaunchOptions(title,
                                 icon,
                                 size,
                                 display,
                                 loop,
                                 commandCapacity,
                                 gamepads,
                                 storage,
                                 readLimit,
                                 resources,
                                 log);
    }

    /**
     * Returns these options with another log.
     *
     * @param target The log (never {@code null}).
     * @return The changed copy.
     * @throws IllegalArgumentException If {@code target} is {@code null}.
     */
    public LaunchOptions withLog(Log target)
    {
        return new LaunchOptions(title,
                                 icon,
                                 size,
                                 display,
                                 loop,
                                 commandCapacity,
                                 gamepads,
                                 storage,
                                 readLimit,
                                 shaders,
                                 target);
    }
}
