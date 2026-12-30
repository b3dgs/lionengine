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
package com.b3dgs.lionengine.platform.lwjgl;

import java.awt.AWTException;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Robot;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

import com.b3dgs.lionengine.PlatformRequirement;

/**
 * An AWT robot in a JVM of its own, which posts keys, mouse buttons and cursor moves to the display for the tests of a
 * GLFW window.
 *
 * <p>
 * On macOS, AWT and GLFW cannot share a JVM: GLFW hangs once AWT started (ADR-0167, ADR-0572). The test only sends
 * commands to the other JVM, and each call returns once the robot has posted its event. The constants of
 * {@code java.awt.event.KeyEvent} and {@code InputEvent} are written in the class files at the compilation, so that a
 * test that uses them starts nothing of AWT. macOS asks for the Accessibility permission of the program that runs the
 * tests.
 * </p>
 */
public final class DisplayRobot implements AutoCloseable
{
    /** Command and answer of a robot that is ready, and answer to an action done. */
    private static final String DONE = "done";
    /** Delay of the robot after each action, in milliseconds. */
    private static final int DELAY = 10;

    /**
     * Starts the robot; skips the test where it cannot start, or fails it when the platform tests are required.
     *
     * @return The robot, ready.
     * @throws IOException If the JVM cannot be started.
     */
    public static DisplayRobot start() throws IOException
    {
        final DisplayRobot robot = new DisplayRobot();
        final String answer = robot.input.readLine();
        if (answer == null)
        {
            robot.close();
        }
        PlatformRequirement.require(answer != null, "No display for the robot");
        final String[] sizes = answer.split(" ");
        robot.centerX = Integer.parseInt(sizes[0]);
        robot.centerY = Integer.parseInt(sizes[1]);
        return robot;
    }

    /**
     * Runs the robot in its JVM: writes the center of the default screen, then obeys each line until the end of the
     * input.
     *
     * @param args Not used.
     * @throws AWTException If the robot cannot be created.
     * @throws IOException If the input cannot be read.
     */
    public static void main(String[] args) throws AWTException, IOException
    {
        final Robot robot = new Robot();
        robot.setAutoDelay(DELAY);
        final Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment()
                                                    .getDefaultScreenDevice()
                                                    .getDefaultConfiguration()
                                                    .getBounds();
        final PrintStream output = System.out;
        output.println(screen.x + screen.width / 2 + " " + (screen.y + screen.height / 2));
        final BufferedReader commands = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for (String line = commands.readLine(); line != null; line = commands.readLine())
        {
            final String[] words = line.split(" ");
            final int value = Integer.parseInt(words[1]);
            switch (words[0])
            {
                case "keyPress" -> robot.keyPress(value);
                case "keyRelease" -> robot.keyRelease(value);
                case "mousePress" -> robot.mousePress(value);
                case "mouseRelease" -> robot.mouseRelease(value);
                default -> robot.mouseMove(value, Integer.parseInt(words[2]));
            }
            output.println(DONE);
        }
        System.exit(0);
    }

    /** JVM of the robot. */
    private final Process process;
    /** Its commands. */
    private final PrintStream output;
    /** Its answers. */
    private final BufferedReader input;
    /** Horizontal center of the default screen, in screen coordinates. */
    private int centerX;
    /** Vertical center of the default screen, in screen coordinates. */
    private int centerY;

    /**
     * Starts the JVM.
     *
     * @throws IOException If the JVM cannot be started.
     */
    private DisplayRobot() throws IOException
    {
        super();
        final Path classes;
        try
        {
            classes = Path.of(DisplayRobot.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        }
        catch (final URISyntaxException exception)
        {
            throw new IOException(exception);
        }
        // UIElement: on macOS, the robot takes neither a place in the Dock nor the focus of the window under test.
        // uiScale: on Windows, the robot moves in device pixels as GLFW does, whatever the scaling of the display.
        process = new ProcessBuilder(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                                             "-Dapple.awt.UIElement=true",
                                             "-Dsun.java2d.uiScale=1",
                                             "-cp",
                                             classes.toString(),
                                             DisplayRobot.class.getName())).redirectError(ProcessBuilder.Redirect.DISCARD)
                                                                           .start();
        output = new PrintStream(process.getOutputStream(), true, StandardCharsets.UTF_8);
        input = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
    }

    /**
     * Returns the horizontal center of the default screen.
     *
     * @return The center, in screen coordinates.
     */
    public int getCenterX()
    {
        return centerX;
    }

    /**
     * Returns the vertical center of the default screen.
     *
     * @return The center, in screen coordinates.
     */
    public int getCenterY()
    {
        return centerY;
    }

    /**
     * Presses a key.
     *
     * @param key The key code of {@code KeyEvent}.
     */
    public void keyPress(int key)
    {
        send("keyPress " + key);
    }

    /**
     * Releases a key.
     *
     * @param key The key code of {@code KeyEvent}.
     */
    public void keyRelease(int key)
    {
        send("keyRelease " + key);
    }

    /**
     * Presses mouse buttons.
     *
     * @param buttons The button masks of {@code InputEvent}.
     */
    public void mousePress(int buttons)
    {
        send("mousePress " + buttons);
    }

    /**
     * Releases mouse buttons.
     *
     * @param buttons The button masks of {@code InputEvent}.
     */
    public void mouseRelease(int buttons)
    {
        send("mouseRelease " + buttons);
    }

    /**
     * Moves the cursor.
     *
     * @param x The horizontal position, in screen coordinates.
     * @param y The vertical position, in screen coordinates.
     */
    public void mouseMove(int x, int y)
    {
        send("mouseMove " + x + ' ' + y);
    }

    /**
     * Sends a command and waits for its answer.
     *
     * @param command The command.
     * @throws IllegalStateException If the robot ended.
     */
    private void send(String command)
    {
        output.println(command);
        try
        {
            if (!DONE.equals(input.readLine()))
            {
                throw new IllegalStateException("The robot ended at: " + command);
            }
        }
        catch (final IOException exception)
        {
            throw new IllegalStateException(command, exception);
        }
    }

    /**
     * Ends the JVM of the robot.
     */
    @Override
    public void close()
    {
        output.close();
        process.destroy();
    }
}
