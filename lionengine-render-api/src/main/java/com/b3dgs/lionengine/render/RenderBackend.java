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
package com.b3dgs.lionengine.render;

import java.util.List;

import com.b3dgs.lionengine.Checks;

/**
 * Render backend: presents the render commands of a frame on the logical frame, then the logical frame on the output
 * surface (ADR-0006, ADR-0026, ADR-0033, ADR-0040, ADR-0046, ADR-0047, ADR-0056, ADR-0131, ADR-0479, REQ-SPRITE-004,
 * REQ-SPRITE-010, REQ-FILTER-002, REQ-FILTER-003, REQ-FILTER-005).
 *
 * <p>
 * The application creates the backend for its platform ({@code render-awt} for {@code platform-awt}), attaches it to
 * the platform before starting it, and gives its {@link TextureStore} to the modules that create textures. The
 * platform asks the backend which output filters it implements and reports the others as skipped in its effective
 * result. In the render callback of the loop, the game clears a {@link CommandBuffer}, writes the frame into it, then
 * calls {@link #present(CommandBuffer)}; it may then read the frame it presented with
 * {@link #capture(FrameSource, int[])}, for a screenshot. Every backend applies the tint
 * ({@link CommandBuffer#tint(int)}) and the opacity ({@link CommandBuffer#alpha(float)}) of the entries, at each frame
 * (ADR-0479).
 * </p>
 *
 * <p>
 * Implementations: {@code render-awt}, {@code render-opengl}, and the recording backend of {@code test-support}.
 * Thread: the runtime thread, which is the render thread of the platform.
 * </p>
 *
 * @since 11.0.0
 */
public interface RenderBackend
{
    /**
     * Returns the textures of this backend.
     *
     * @return The texture store (never {@code null}).
     */
    TextureStore getTextureStore();

    /**
     * Tells whether this backend implements an output filter. {@link OutputFilter#NONE} is always implemented.
     *
     * @param filter The filter (never {@code null}).
     * @return {@code true} if the backend applies the filter.
     * @throws IllegalArgumentException If {@code filter} is {@code null}.
     */
    boolean isSupported(OutputFilter filter);

    /**
     * Registers a custom output filter, on the runtime thread (ADR-0033, ADR-0064, REQ-FILTER-003). The platform reads
     * the capabilities each time it resolves the chain, so the filter is applied from the next request or resize;
     * registering at startup, before the platform starts, makes it part of the first resolution. A registered filter
     * stays registered while the backend lives. {@link #isSupported(OutputFilter)} then answers {@code true} only if
     * the filter has the implementation this backend runs (its {@link CpuFilter} on a CPU backend, its fragment shader
     * or its passes on a GPU backend, ADR-0135); otherwise it is skipped, or falls back to {@link OutputFilter#NONE}
     * if it scales, and this is reported. A GPU backend reads the shaders here and compiles them at the first use of
     * the filter or at {@link #prepare(OutputFilter)}, which tells whether the graphics driver accepts them.
     *
     * @param filter The custom filter (never {@code null}, with a custom identifier).
     * @throws IllegalArgumentException If {@code filter} or its identifier is {@code null}, the identifier is a
     *             standard one, a filter with the same identifier is already registered, or its parameters or its
     *             passes are refused ({@link FilterValues#FilterValues(List)}, {@link FilterPass#check(CustomFilter)}),
     *             the filter has neither a fragment shader, nor passes, nor a {@link CpuFilter} (ADR-0460),
     *             or, on a GPU backend, one of its shader files is larger than 1 MiB (ADR-0163); nothing is registered
     *             then.
     */
    void register(CustomFilter filter);

    /**
     * Registers the rules of {@link OutputFilter#HQ2X} and {@link OutputFilter#HQ3X}, on the runtime thread (ADR-0567,
     * REQ-FILTER-001): {@code backend.registerHqx(new HqxTable())} with the optional module {@code render-hqx}. Before,
     * {@link #isSupported(OutputFilter)} answers {@code false} for both, and a request falls back to
     * {@link OutputFilter#BILINEAR}, which is reported. As a custom filter, they are applied from the next request or
     * resize, and part of the first resolution when registered before the platform starts.
     *
     * @param rules The rules (never {@code null}).
     * @throws IllegalArgumentException If {@code rules} is {@code null}, or rules are already registered.
     */
    void registerHqx(HqxRules rules);

    /**
     * Makes ready what this backend needs to run a filter, and tells whether the filter can run on the current context
     * (ADR-0479, REQ-FILTER-003), on the runtime thread. A settings menu calls it before it requests a filter the game
     * cannot be sure of, such as an imported shader preset on an unknown graphics driver: a GPU backend compiles the
     * shaders of a filter at its first use, where a shader the driver refuses ends the loop with an
     * {@link IllegalStateException}; here it answers {@code false}, and the menu keeps the filters of the player.
     *
     * <p>
     * A GPU backend compiles and links every shader of the filter now, unless they already are, so the first frame
     * that shows it has nothing left to compile; the call may take as long as a loading. The answer is about the
     * shaders and the current context: the render targets of the passes, whose size follows the window, are made with
     * the frame. Without a current context nothing is compiled, and the answer is the one of
     * {@link #isSupported(OutputFilter)}. A CPU backend has nothing to make ready and always gives that answer.
     * Nothing else changes: neither the filters in effect, nor the parameters, nor what the next present shows; a
     * filter refused stays registered, {@link #isSupported(OutputFilter)} still answers {@code true} for it, and it
     * can be prepared again.
     * </p>
     *
     * <p>
     * The answer is yes or no, all a player needs. The error of the graphics driver, which an author of shaders needs,
     * is written once to the log of the platform by a GPU backend, with the filter and the stage refused (ADR-0490); a
     * CPU backend has no shader and writes nothing.
     * </p>
     *
     * @param filter The filter, standard or registered (never {@code null}).
     * @return {@code true} if the filter can be requested; {@code false} if this backend does not implement it or its
     *         graphics driver refuses one of its shaders.
     * @throws IllegalArgumentException If {@code filter} is {@code null}.
     */
    boolean prepare(OutputFilter filter);

    /**
     * Returns the parameters a filter declares (ADR-0131, REQ-FILTER-005): those of the standard CRT
     * ({@link FilterParameter#standard(OutputFilter)}), whether this backend implements it or not, and those of a
     * custom filter registered on this backend with the same identifier and kind, whatever its implementations.
     *
     * @param filter The filter (never {@code null}).
     * @return The parameters, in their declaration order, empty for a filter without parameters or not registered
     *         (unmodifiable, never {@code null}).
     * @throws IllegalArgumentException If {@code filter} is {@code null}.
     */
    List<FilterParameter> getParameters(OutputFilter filter);

    /**
     * Sets the value of a parameter of a filter, on the runtime thread, at any time (ADR-0131, REQ-FILTER-005). The
     * value is kept while the backend lives and is used from the next presented frame, whenever the filter is in the
     * effective chain: as a {@code uniform float} of the parameter name by a GPU backend, through
     * {@link CpuFilter#setParameter(String, float)} by a CPU backend.
     *
     * @param filter The filter declaring the parameter, as {@link #getParameters(OutputFilter)} gives them (never
     *            {@code null}).
     * @param name The name of the parameter.
     * @param value The value, within the range of the parameter.
     * @throws IllegalArgumentException If {@code filter} is {@code null}, does not declare a parameter of that name on
     *             this backend, or the value is {@code NaN} or outside the range; nothing changes then.
     */
    void setParameter(OutputFilter filter, String name, float value);

    /**
     * Returns the current value of a parameter of a filter: its default until it is set.
     *
     * @param filter The filter declaring the parameter (never {@code null}).
     * @param name The name of the parameter.
     * @return The value.
     * @throws IllegalArgumentException If {@code filter} is {@code null} or does not declare a parameter of that name
     *             on this backend.
     */
    float getParameter(OutputFilter filter, String name);

    /**
     * Registers a shader for the materials of the entries (ADR-0581, REQ-SPRITE-020), on the runtime thread, once, at
     * startup. It stays registered while the backend lives. A GPU backend reads its file here, and compiles it at its
     * first use or at {@link #prepareShader(CustomShader)}.
     *
     * <p>
     * Implemented by {@code render-awt}, {@code render-opengl} and the recording backend of {@code test-support}. This
     * default, kept by a backend that runs no shader, only checks its argument: the entries are drawn without it.
     * </p>
     *
     * @param shader The shader (never {@code null}).
     * @throws IllegalArgumentException If the shader is refused ({@link ShaderRegistry#check(CustomShader)}), or, on a
     *             GPU backend, its file is larger than 1 MiB; nothing is registered.
     * @throws com.b3dgs.lionengine.resources.ResourceException If the file of the shader cannot be read, on a GPU
     *             backend; nothing is registered.
     */
    default void registerShader(CustomShader shader)
    {
        Checks.notNull(shader, ShaderRegistry.NAME);
    }

    /**
     * Makes a shader ready to draw and tells whether the entries are drawn with it, on the runtime thread (ADR-0581,
     * REQ-SPRITE-020). A GPU backend compiles it now unless it already is, so that the first entry that uses it has
     * nothing left to compile; without a current context nothing is compiled, and the answer is whether the shader is
     * registered with a fragment shader. The error of a driver that refuses it is written once to the log of the
     * platform.
     *
     * @param shader The shader (never {@code null}).
     * @return {@code true} if the entries are drawn with the shader; {@code false}, this default, if they are drawn
     *         without it: not registered, no implementation for this backend, or refused by the graphics driver.
     * @throws IllegalArgumentException If {@code shader} is {@code null}.
     */
    default boolean prepareShader(CustomShader shader)
    {
        Checks.notNull(shader, ShaderRegistry.NAME);
        return false;
    }

    /**
     * Draws commands into a texture made by {@link TextureStore#createTarget(int, int)}, in place of what it held
     * (ADR-0583, REQ-SPRITE-022): the texture starts transparent, then takes the entries by ascending layer, then
     * submission order. Done at once, on the runtime thread, while loading or before {@link #present(CommandBuffer)}
     * in the same render callback; the texture then keeps its pixels, and is drawn as any other: a scene drawn once
     * and shown many times, a mirror, a minimap, the shape of a shadow.
     *
     * <p>
     * The entries are drawn as in a frame, but on a transparent picture whose opacity they build: a
     * {@link BlendMode#NORMAL} entry covers, an {@link BlendMode#ADDITIVE} entry adds its color and its opacity, a
     * {@link BlendMode#MULTIPLY} entry darkens what is there and keeps its opacity. Their normal maps are not used. An
     * entry may draw the texture itself: it reads what it held before the call.
     * </p>
     *
     * <p>
     * A GPU backend draws nothing without a current context or into a texture larger than the context can hold, and the
     * pixels are lost with the context: {@link #isDrawn(int)} tells when to draw again. Implemented by
     * {@code render-awt}, {@code render-opengl} and the recording backend of {@code test-support}; this default
     * refuses. The draw calls are not in {@link #getDrawCalls()}.
     * </p>
     *
     * @param target The handle of the texture.
     * @param commands The commands, read and not modified: a buffer whose logical size is the size of the texture, with
     *            neither stage, guard band, raster nor line table (never {@code null}).
     * @throws IllegalArgumentException If {@code target} is not the handle of a living texture made to be drawn into,
     *             or the commands are refused ({@link TargetCommands#check(CommandBuffer, int, int)}); nothing is
     *             drawn.
     * @throws UnsupportedOperationException If the backend draws into no texture (this default).
     */
    default void draw(int target, CommandBuffer commands)
    {
        throw new UnsupportedOperationException(TargetCommands.ERROR_UNSUPPORTED + this);
    }

    /**
     * Draws commands into a texture over what it holds, as {@link #draw(int, CommandBuffer)} otherwise: tracks left on
     * the ground, a trail, a wall that keeps its marks. A texture never drawn is transparent.
     *
     * @param target The handle of the texture.
     * @param commands The commands, as for {@link #draw(int, CommandBuffer)}.
     * @throws IllegalArgumentException As {@link #draw(int, CommandBuffer)}.
     * @throws UnsupportedOperationException If the backend draws into no texture (this default).
     */
    default void drawOver(int target, CommandBuffer commands)
    {
        throw new UnsupportedOperationException(TargetCommands.ERROR_UNSUPPORTED + this);
    }

    /**
     * Tells whether a texture holds what was drawn into it. A game that draws a texture once asks it at each frame and
     * draws it again when the answer is {@code false}, as after a phone took the graphics context away.
     *
     * @param target The handle of the texture.
     * @return {@code true} if the texture was drawn since it was created and since the graphics context was last lost;
     *         {@code false} otherwise, and for any other handle.
     */
    default boolean isDrawn(int target)
    {
        return false;
    }

    /**
     * Presents a frame: draws the entries of the buffer on a cleared logical frame by ascending layer, then submission
     * order, each clipped to its viewport and offset by it, then scales the logical frame to the output surface with
     * the presentation geometry and the filters of the platform. The logical frame has the current logical size of the
     * platform: after a switch of that size between two scenes, the backend sizes its frame, its filters and its
     * captures again at this present, keeping its registered filters and their parameters (ADR-0451). The buffer is
     * read, never modified.
     *
     * @param commands The render commands of the frame (never {@code null}).
     * @throws IllegalArgumentException If {@code commands} is {@code null}.
     */
    void present(CommandBuffer commands);

    /**
     * Reads the frame presented last into an array, on the runtime thread, after {@link #present(CommandBuffer)} and
     * before the next one, in the same render callback (ADR-0199, REQ-FE-004): the back buffer of a GPU backend is
     * undefined once the platform swaps it, so a capture cannot wait for a later frame. The engine never captures by
     * itself; a GPU capture waits for the GPU to finish the frame, so a game captures on a request, not every frame.
     *
     * <p>
     * The pixels are written as {@code 0xAARRGGBB} with the alpha always {@code 0xFF} (the frame is opaque), row-major
     * from the top-left corner, the stride equal to the width of the source: the layout of the textures
     * ({@link TextureStore#create(int, int, int[])}), so a capture is given as it is to a texture or to an image. The
     * width and height are, for {@link FrameSource#LOGICAL}, the logical size of the platform at the last present
     * (a switch of that size since then, ADR-0451, applies from the next present), and for
     * {@link FrameSource#SURFACE}, the surface size of the platform at the last present; the values after the last
     * pixel are left unchanged. A capture changes nothing of the frame, of the filters, of their parameters or of what
     * the next present shows. After the first capture of a source at a size, a capture allocates nothing
     * (REQ-PERF-001).
     * </p>
     *
     * <p>
     * Implemented by {@code render-awt} and {@code render-opengl}. This default, kept by a backend that draws no pixel
     * (the recording backend of {@code test-support}), throws {@link UnsupportedOperationException}.
     * </p>
     *
     * @param source The source to read (never {@code null}).
     * @param target The array the pixels are written to, of at least width times height values of the source (never
     *            {@code null}); owned by the caller.
     * @throws IllegalArgumentException If {@code source} or {@code target} is {@code null}, or {@code target} is
     *             shorter than the source; nothing is written then.
     * @throws IllegalStateException If no frame was presented yet, or the last present drew nothing because the context
     *             of a GPU backend was lost and not yet recovered (ADR-0114); nothing is written then.
     * @throws UnsupportedOperationException If the backend draws no pixel (this default).
     */
    default void capture(FrameSource source, int[] target)
    {
        throw new UnsupportedOperationException("This render backend draws no pixel to capture: " + this);
    }

    /**
     * Returns the number of draw calls the backend made for the entries of the last present, for a debug overlay
     * (ADR-0215, REQ-DEBUG-002): the batches a GPU backend submits (one per change of texture, blend mode or viewport,
     * or when its batch is full), one per entry drawn for a CPU backend. An entry whose texture is not alive draws
     * nothing and counts nothing; the presentation of the logical frame on the surface (scaling, bars, filters) is not
     * counted. {@code 0} before the first present and after a present that drew nothing, for example while the context
     * of a GPU backend is lost (ADR-0114).
     *
     * <p>
     * Implemented by {@code render-awt} and {@code render-opengl}. This default, kept by a backend that draws nothing
     * (the recording backend of {@code test-support}), returns {@code -1}: not counted. Runtime thread; allocates
     * nothing.
     * </p>
     *
     * @return The draw calls of the last present, positive or zero, or {@code -1} when the backend does not count them.
     * @since 11.0.0
     */
    default int getDrawCalls()
    {
        return -1;
    }
}
