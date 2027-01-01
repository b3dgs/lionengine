import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Runs the hardware test from a computer: {@code pc} tests this computer, {@code phone} an Android phone plugged in by
 * USB. The results end in one file to send back. No engine class is used here.
 */
public final class Runner
{
    private static final String ENGINE = "com.b3dgs.lionengine.";
    private static final String TOOLS = "https://dl.google.com/android/repository/platform-tools-latest-";
    private static final boolean WINDOWS = System.getProperty("os.name").startsWith("Windows");
    private static final boolean MAC = System.getProperty("os.name").startsWith("Mac");

    private final Path home;
    private final Path results;
    private final Path summary;
    /** Start of a line of the tests of a phone. */
    private static final String STATUS = "INSTRUMENTATION_STATUS: ";
    /** Tests which may stop the others before the runner gives up. */
    private static final int STOPS = 6;
    /** Time without a word after which a test is taken as blocked; the longest, the nine games measured, takes 6 minutes. */
    private static final int SILENCE_MINUTES = 12;

    private String adb;

    private Runner(Path home, String name) throws IOException
    {
        this.home = home;
        results = home.resolve("results-" + name);
        if (Files.isDirectory(results))
        {
            try (Stream<Path> old = Files.list(results))
            {
                for (final Path file : old.toList())
                {
                    Files.delete(file);
                }
            }
        }
        Files.createDirectories(results);
        summary = results.resolve("summary.txt");
    }

    public static void main(String[] args) throws Exception
    {
        final Runner runner = new Runner(Path.of(args[1]).toAbsolutePath().normalize(), args[0]);
        if ("phone".equals(args[0]))
        {
            runner.phone();
        }
        else if ("pages".equals(args[0]))
        {
            runner.pages();
            runner.pack("pages");
        }
        else if ("confirm".equals(args[0]))
        {
            runner.confirmGains();
        }
        else
        {
            runner.pc(args.length > 2);
        }
    }

    private void say(String text) throws IOException
    {
        System.out.println(text);
        Files.writeString(summary, text + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    /** Reads a result whatever its encoding: a system may write its messages in another one than UTF-8. */
    private String read(String log) throws IOException
    {
        return new String(Files.readAllBytes(results.resolve(log)), StandardCharsets.UTF_8);
    }

    /** Runs a command, its output in a file of the results; -1 when it takes too long. */
    private int run(String log, int minutes, List<String> command) throws IOException, InterruptedException
    {
        final ProcessBuilder builder = new ProcessBuilder(command).directory(home.toFile()).redirectErrorStream(true);
        builder.redirectOutput(ProcessBuilder.Redirect.appendTo(results.resolve(log).toFile()));
        final Process process = builder.start();
        if (!process.waitFor(minutes, TimeUnit.MINUTES))
        {
            process.destroyForcibly().waitFor();
            return -1;
        }
        return process.exitValue();
    }

    // The computer

    private List<String> java(boolean window, String... rest)
    {
        final List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", WINDOWS ? "java.exe" : "java").toString());
        command.add("-Djdk.util.jar.version=21");
        command.add("--enable-native-access=ALL-UNNAMED");
        command.add("--sun-misc-unsafe-memory-access=allow");
        if (MAC && window)
        {
            command.add("-XstartOnFirstThread");
        }
        command.addAll(List.of(rest));
        return command;
    }

    private void tests(String title, String log, String tag, boolean window, String... jars)
        throws IOException, InterruptedException
    {
        System.out.println("... " + title);
        final String path = String.join(File.pathSeparator, "tests/*", "junit/*", "lib/*");
        final List<String> command = java(window,
                                          "-XX:-DoEscapeAnalysis",
                                          "-Dlionengine.platform.required=true",
                                          "-Dfile.encoding=UTF-8",
                                          "-Dstdout.encoding=UTF-8",
                                          "-Dstderr.encoding=UTF-8",
                                          "-cp",
                                          path,
                                          "org.junit.platform.console.ConsoleLauncher",
                                          "execute",
                                          "--include-tag",
                                          tag,
                                          "--details",
                                          "tree",
                                          "--disable-banner",
                                          "--disable-ansi-colors");
        for (final String jar : jars)
        {
            command.add("--scan-classpath");
            command.add("tests/" + jar + "-tests.jar");
        }
        final int status = run(log, 6, command);
        final String text = read(log);
        final String passed = count(text, "tests successful");
        final String failed = count(text, "tests failed");
        final boolean good = status == 0 && "0".equals(failed);
        final String verdict = "0".equals(passed) && good ? "NOT CHECKED, " : good ? "OK, " : "PROBLEM (status " + status + "), ";
        say(title + ": " + verdict + passed + " passed, " + failed + " failed");
    }

    private static String count(String text, String what)
    {
        final Matcher matcher = Pattern.compile("(\\d+) " + what).matcher(text);
        if (matcher.find())
        {
            return matcher.group(1);
        }
        return "?";
    }

    private void pc(boolean automaticOnly) throws IOException, InterruptedException
    {
        say("Computer: " + System.getProperty("os.name") + " " + System.getProperty("os.version") + " "
            + System.getProperty("os.arch") + ", Java " + System.getProperty("java.version"));
        System.out.println();
        System.out.println("STEP 1 of 2. Automatic checks, about 3 minutes. Windows open and close by themselves.");
        System.out.println("Please leave the mouse and the keyboard alone until step 2.");
        tests("Drawing, window and input", "tests-window.txt", "platform", true, "platform-lwjgl", "launcher-lwjgl", "input-glfw");
        tests("Same picture as the reference", "tests-picture.txt", "lwjgl", true, "examples");
        tests("Sound output and delay", "tests-sound.txt", "audio-device", false, "audio-javasound");
        if (!automaticOnly)
        {
            System.out.println();
            System.out.println("STEP 2 of 2. The test program opens. Follow its pages, then press Finish.");
            pages();
        }
        pack("computer");
    }

    private void pages() throws IOException, InterruptedException
    {
        final int status = run("program.log", 60,
                               java(true, "-cp", "testkit.jar" + File.pathSeparator + "lib/*",
                                    ENGINE + "testkit.TestKitDesktop", results.resolve("program.txt").toString()));
        say("Test program: " + (status == 0 ? "ended normally" : "PROBLEM (status " + status + ")"));
        if (Files.exists(results.resolve("program.txt")))
        {
            say(read("program.txt"));
        }
    }

    // The phone

    private String output(String... arguments) throws IOException, InterruptedException
    {
        final List<String> command = new ArrayList<>();
        command.add(adb);
        command.addAll(List.of(arguments));
        final Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        process.getOutputStream().close();
        try (InputStream input = process.getInputStream())
        {
            final String text = new String(input.readAllBytes(), StandardCharsets.UTF_8).replace("\r", "");
            process.waitFor();
            return text;
        }
    }

    private void findAdb() throws IOException
    {
        final String given = System.getenv("ADB");
        final Path local = home.resolve("platform-tools").resolve(WINDOWS ? "adb.exe" : "adb");
        if (given != null)
        {
            adb = given;
            return;
        }
        if (!Files.exists(local))
        {
            System.out.println("Downloading the USB tool of Android from Google, once (8 to 15 MB)...");
            final String system = WINDOWS ? "windows" : MAC ? "darwin" : "linux";
            try (InputStream input = URI.create(TOOLS + system + ".zip").toURL().openStream();
                 ZipInputStream zip = new ZipInputStream(input))
            {
                for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry())
                {
                    final Path target = home.resolve(entry.getName()).normalize();
                    if (!entry.isDirectory() && target.startsWith(home.resolve("platform-tools")))
                    {
                        Files.createDirectories(target.getParent());
                        Files.copy(zip, target, StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
            local.toFile().setExecutable(true);
        }
        adb = local.toString();
    }

    private void waitPhone() throws IOException, InterruptedException
    {
        String told = "";
        while (true)
        {
            final List<String> phones = output("devices").lines().skip(1).filter(line -> line.contains("\t")).toList();
            final String advice;
            if (phones.stream().anyMatch(line -> line.endsWith("unauthorized")))
            {
                advice = "The phone asks \"Allow USB debugging?\": accept it on its screen.";
            }
            else if (phones.isEmpty())
            {
                advice = "No phone found yet. Turn USB debugging on, plug the cable in, and unlock the phone (see README).";
            }
            else if (phones.size() > 1)
            {
                advice = "More than one phone is plugged in: leave only one.";
            }
            else if (phones.get(0).endsWith("\tdevice"))
            {
                return;
            }
            else
            {
                advice = "The phone is not ready: unlock it, or unplug and plug it again.";
            }
            if (!advice.equals(told))
            {
                System.out.println(advice);
                told = advice;
            }
            Thread.sleep(2000);
        }
    }

    /** Asks a question in the window; no answer is a no. */
    private static boolean confirm(String question) throws IOException
    {
        System.out.print(question + " Type y then Enter, or only Enter for no: ");
        System.out.flush();
        final int answer = System.in.read();
        int rest = answer;
        while (rest != '\n' && rest != -1)
        {
            rest = System.in.read();
        }
        return answer == 'y' || answer == 'Y' || answer == 'o' || answer == 'O';
    }

    private boolean install(String apk) throws IOException, InterruptedException
    {
        System.out.println("... installing " + apk + " (accept on the phone if it asks)");
        String text = output("install", "-r", "-t", home.resolve("phone").resolve(apk).toString());
        final Matcher other = Pattern.compile("INSTALL_FAILED_UPDATE_INCOMPATIBLE.*[Pp]ackage (\\S+) signatures").matcher(text);
        if (other.find() && confirm("The phone has " + other.group(1) + " from another source. Remove it, with its saved"
                                    + " games, to test this one?"))
        {
            output("uninstall", other.group(1));
            text = output("install", "-r", "-t", home.resolve("phone").resolve(apk).toString());
        }
        final boolean good = text.contains("Success");
        if (!good)
        {
            say("Install of " + apk + ": PROBLEM " + text.strip());
        }
        return good;
    }

    /** Runs the tests of a module; when a test stops them, runs the classes left, so that one fault costs one class. */
    private void instrument(String title, String module, String log, String... options)
        throws IOException, InterruptedException
    {
        System.out.println("... " + title);
        final String name = ENGINE + module;
        final Set<String> seen = new LinkedHashSet<>();
        final List<String> stops = new ArrayList<>();
        final long began = System.nanoTime();
        boolean ended = false;
        while (!ended && stops.size() < STOPS && System.nanoTime() - began < TimeUnit.MINUTES.toNanos(50))
        {
            final List<String> command = new ArrayList<>(List.of(adb, "shell", "am", "instrument", "-w", "-r"));
            command.addAll(List.of(options));
            if (!seen.isEmpty())
            {
                command.addAll(List.of("-e", "notClass", String.join(",", seen)));
            }
            command.add(name + ".test/androidx.test.runner.AndroidJUnitRunner");
            final int before = Files.exists(results.resolve(log)) ? read(log).length() : 0;
            runAlive(log, command);
            final String text = read(log).substring(before);
            ended = text.contains("INSTRUMENTATION_CODE: -1");
            String last = "the start";
            for (final String line : text.lines().toList())
            {
                if (line.startsWith(STATUS + "class="))
                {
                    last = line.substring((STATUS + "class=").length());
                    seen.add(last);
                }
                else if (line.startsWith(STATUS + "test="))
                {
                    last = last.replaceAll("#.*", "") + "#" + line.substring((STATUS + "test=").length());
                }
            }
            if (!ended)
            {
                stops.add(last.substring(last.lastIndexOf('.') + 1));
                output("shell", "am", "force-stop", name);
                output("shell", "am", "force-stop", name + ".test");
                if (seen.isEmpty())
                {
                    break;
                }
            }
        }
        final String text = read(log);
        final long passed = text.lines().filter("INSTRUMENTATION_STATUS_CODE: 0"::equals).count();
        final long failed = text.lines().filter(line -> line.matches("INSTRUMENTATION_STATUS_CODE: -[12]")).count();
        say(title + ": " + (failed == 0 && stops.isEmpty() ? "OK, " : "PROBLEM, ") + passed + " passed, " + failed
            + " failed" + (stops.isEmpty() ? "" : ", stopped in " + String.join(", ", stops))
            + (ended ? "" : ", not finished"));
    }

    /** Runs a command until its end, or until it has written nothing for some minutes. */
    private void runAlive(String log, List<String> command) throws IOException, InterruptedException
    {
        final Path file = results.resolve(log);
        final ProcessBuilder builder = new ProcessBuilder(command).directory(home.toFile()).redirectErrorStream(true);
        builder.redirectOutput(ProcessBuilder.Redirect.appendTo(file.toFile()));
        final Process process = builder.start();
        process.getOutputStream().close();
        long size = -1L;
        long changed = System.nanoTime();
        while (!process.waitFor(2, TimeUnit.SECONDS))
        {
            final long now = Files.size(file);
            if (now != size)
            {
                size = now;
                changed = System.nanoTime();
            }
            else if (System.nanoTime() - changed > TimeUnit.MINUTES.toNanos(SILENCE_MINUTES))
            {
                process.destroyForcibly().waitFor();
            }
        }
    }

    private void phone() throws IOException, InterruptedException
    {
        findAdb();
        waitPhone();
        say("Phone: " + output("shell", "getprop", "ro.product.manufacturer").strip() + " "
            + output("shell", "getprop", "ro.product.model").strip() + ", Android "
            + output("shell", "getprop", "ro.build.version.release").strip() + ", "
            + output("shell", "getprop", "ro.product.cpu.abi").strip() + ", screen "
            + output("shell", "wm", "size").strip().replace("\n", ", "));
        System.out.println();
        System.out.println("STEP 1 of 2. Automatic checks, about 10 minutes. The phone opens games by itself.");
        System.out.println("Leave it unlocked and plugged in, and do not touch it until step 2.");
        output("shell", "svc", "power", "stayon", "usb");
        output("shell", "input", "keyevent", "KEYCODE_WAKEUP");
        output("logcat", "-c");
        final boolean program = install("LionEngine-test.apk");
        // Everything first: a question comes while somebody is there.
        final boolean engine = install("verification.apk") && install("verification-tests.apk");
        final boolean games = install("LionEngine-games.apk") && install("games-tests.apk");
        if (engine)
        {
            instrument("Drawing, input, files and sound", "android.verification", "tests-engine.txt",
                       "-e", "benchmark", "true", "-e", "audioLatency", "true");
        }
        collect("log-engine.txt");
        if (games)
        {
            instrument("Nine games", "showcase.android", "tests-games.txt", "-e", "benchmark", "true");
        }
        collect("log-games.txt");
        for (final String line : measures())
        {
            say(line);
        }
        Files.writeString(results.resolve("display.txt"), keep(output("shell", "dumpsys", "display"), "utout"));
        for (final String module : List.of("android.verification", "android.verification.test", "showcase.android.test"))
        {
            output("uninstall", ENGINE + module);
        }
        if (program)
        {
            byHand();
        }
        output("shell", "svc", "power", "stayon", "false");
        pack("phone");
    }

    /** The two measures of the faster sound and of the slow images of Windfall Ridge: this computer, then the phone. */
    private void confirmGains() throws IOException, InterruptedException
    {
        say("Computer: " + System.getProperty("os.name") + " " + System.getProperty("os.version"));
        System.out.println("STEP 1 of 2. The sound of this computer, less than a minute.");
        tests("Sound output and delay", "tests-sound.txt", "audio-device", false, "audio-javasound");
        for (final String line : read("tests-sound.txt").lines().filter(line -> line.contains("latency, request"))
                                                       .map(line -> line.substring(line.indexOf("Java Sound"))).distinct().toList())
        {
            say("  " + line);
        }
        // Already a result to send, in case the phone stays away.
        zip("confirm");
        System.out.println();
        System.out.println("STEP 2 of 2. The phone, about 4 minutes. It opens the game Windfall Ridge by itself, 3 times.");
        System.out.println("Leave it unlocked and plugged in, and do not touch it.");
        findAdb();
        waitPhone();
        say("Phone: " + output("shell", "getprop", "ro.product.model").strip() + ", Android "
            + output("shell", "getprop", "ro.build.version.release").strip());
        output("shell", "svc", "power", "stayon", "usb");
        output("shell", "input", "keyevent", "KEYCODE_WAKEUP");
        output("logcat", "-c");
        if (install("LionEngine-games.apk") && install("games-tests.apk"))
        {
            instrument("Windfall Ridge, 3 times", "showcase.android", "tests-games.txt", "-e", "benchmark", "true",
                       "-e", "ridge", "3", "-e", "class",
                       ENGINE + "showcase.android.ShowcaseActivityTest#testFrameBenchmark");
            collect("log-games.txt");
            for (final String line : measures())
            {
                say(line);
            }
            output("uninstall", ENGINE + "showcase.android.test");
        }
        output("shell", "svc", "power", "stayon", "false");
        pack("confirm");
    }

    private void byHand() throws IOException, InterruptedException
    {
        System.out.println();
        System.out.println("STEP 2 of 2. The test program is open on the phone. Follow its pages to the results.");
        output("logcat", "-c");
        output("shell", "am", "force-stop", ENGINE + "testkit");
        output("shell", "am", "start", "-n", ENGINE + "testkit/.TestKitActivity");
        final long end = System.nanoTime() + TimeUnit.MINUTES.toNanos(60);
        String text = "";
        while (System.nanoTime() < end && !text.contains("Touch and gamepad:"))
        {
            Thread.sleep(2000);
            text = output("logcat", "-d", "-v", "raw", "-s", "testkit:I");
        }
        Thread.sleep(1500);
        say(text.lines().filter(line -> !line.startsWith("---")).reduce("", (all, line) -> all + line + "\n"));
        run("results-page.png", 1, List.of(adb, "exec-out", "screencap", "-p"));
        collect("log-program.txt");
    }

    private void collect(String log) throws IOException, InterruptedException
    {
        Files.writeString(results.resolve(log),
                          output("logcat", "-d", "-v", "time", "-s", "lionengine:V", "testkit:V", "TestRunner:I",
                                 "AndroidRuntime:E", "DEBUG:F", "ActivityManager:E", "Watchdog:W"));
        output("logcat", "-c");
    }

    /** The lines of the logs that hold a measure. */
    private List<String> measures() throws IOException
    {
        final List<String> lines = new ArrayList<>();
        for (final String log : List.of("log-engine.txt", "log-games.txt"))
        {
            if (!Files.exists(results.resolve(log)))
            {
                continue;
            }
            for (final String line : Files.readAllLines(results.resolve(log)))
            {
                final String text = line.substring(line.indexOf("): ") + 3);
                if (line.contains("): ") && (text.contains("edian") || text.startsWith("| ")))
                {
                    lines.add("  " + text);
                }
            }
        }
        return lines;
    }

    private static String keep(String text, String word)
    {
        return text.lines().filter(line -> line.contains(word)).map(String::strip).distinct()
                   .reduce("", (all, line) -> all + line + "\n");
    }

    private void pack(String what) throws IOException
    {
        final Path file = zip(what);
        System.out.println();
        System.out.println("Done. Please send this file:");
        System.out.println(file);
    }

    private Path zip(String what) throws IOException
    {
        final Path file = home.resolve("SEND-THIS-" + what + ".zip");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file));
             Stream<Path> list = Files.list(results))
        {
            for (final Path one : list.sorted().toList())
            {
                zip.putNextEntry(new ZipEntry(one.getFileName().toString()));
                Files.copy(one, zip);
                zip.closeEntry();
            }
        }
        return file;
    }
}
