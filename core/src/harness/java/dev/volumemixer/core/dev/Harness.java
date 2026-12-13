package dev.volumemixer.core.dev;

import dev.volumemixer.core.DevHooks;
import dev.volumemixer.core.DevMode;
import dev.volumemixer.core.VolumeMixer;
import dev.volumemixer.core.dev.HarnessQueue.Command;
import dev.volumemixer.core.dev.HarnessQueue.Outcome;
import dev.volumemixer.core.ui.ScreenInput;
import dev.volumemixer.core.ui.ScriptedInput;
import dev.volumemixer.core.ui.UiCommand;
import dev.volumemixer.settingsui.harness.MenuCommands;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

public final class Harness implements DevHooks {
    public interface FramePixels {
        // argb: the pixels as 0xAARRGGBB in rows from the top.
        void accept(int width, int height, int[] argb);
    }

    // Fewer seconds than EXIT_SECONDS of tools/harness/session.py, which stops a game that still runs that long after its quit line.
    static final int QUIT_TICKS = 200;
    // Counted by FrameMixin at the start of each frame, before its ticks.
    static final String FRAME = "frame";
    private static final String EXPECT_USAGE = "expect open|closed|heard <id>|volume <id> <percent>|silent <id>";
    private static final String[] HOST_CLASSES = {
        "dev.volumemixer.modern.harness.ModernHarnessHost", "dev.volumemixer.legacy.harness.LegacyHarnessHost"
    };

    private final File dir;
    private final VolumeMixer mod;
    private final HarnessHost host;
    private final HookRuns hookRuns;
    private final HarnessQueue queue = new HarnessQueue();
    private final UiScript ui = new UiScript();
    private final HarnessFrameCommands frames;
    private final HarnessKeyCommands keys;
    private final HarnessSoundCommands sounds;
    private final Map<String, Function<Command, Outcome>> verbs = new HashMap<>();

    Harness(File dir, VolumeMixer mod, HarnessHost host, HookRuns hookRuns) {
        this.dir = dir;
        this.mod = mod;
        this.host = host;
        this.hookRuns = hookRuns;
        this.frames = new HarnessFrameCommands(host, dir);
        this.keys = new HarnessKeyCommands(host);
        this.sounds = new HarnessSoundCommands(mod, host);
        addVerbs();
    }

    public static Harness start(VolumeMixer mod, File folder) {
        File dir = folder.getAbsoluteFile();
        dir.mkdirs();
        HarnessLog.open(dir);
        mod.platform().info("Test harness enabled in " + dir);
        return new Harness(dir, mod, hostOfThisBuild(), HookRuns.GAME);
    }

    private static HarnessHost hostOfThisBuild() {
        for (String name : HOST_CLASSES) {
            try {
                return (HarnessHost) Class.forName(name).getConstructor().newInstance();
            } catch (ClassNotFoundException otherGameFamily) {
                continue;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("cannot create " + name, e);
            }
        }
        throw new IllegalStateException("no harness host in this build");
    }

    public static boolean skipMouseGrab() {
        DevMode.hookRan("mouseGrab");
        return DevMode.enabled();
    }

    public static boolean skipMouseRelease() {
        return DevMode.enabled();
    }

    @Override
    public ScreenInput screenInput() {
        return new ScriptedInput(ui);
    }

    @Override
    public void tick() {
        host.quiet();
        takeCommandFile();
        if (host.loading()) return;
        ui.tick(host);
        queue.advance(host.inWorld(), hookRuns.runsOf(FRAME), this::run);
    }

    private void takeCommandFile() {
        File commands = new File(dir, "commands.txt"), taken = new File(dir, "commands.taken");
        if (!commands.isFile()) return;
        taken.delete();
        // The rename fails while the writer still holds the file, and then the next tick tries again.
        if (!commands.renameTo(taken)) return;
        try {
            queue.addAll(Files.readAllLines(taken.toPath(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            HarnessLog.fail("cannot read commands: " + e);
        }
    }

    private Outcome run(Command command) {
        Function<Command, Outcome> verb = verbs.get(command.verb);
        if (verb == null) throw new IllegalArgumentException("unknown command: " + command.verb);
        return verb.apply(command);
    }

    private void addVerbs() {
        verb("wait", arg -> queue.waitTicks(Integer.parseInt(arg)));
        verb("world", host::openWorld);
        verb("waitworld", arg -> queue.waitWorld());
        verb("run", host::runCommand);
        verb("settings", this::settings);
        verbs.put("expect", this::expect);
        verb("ui", arg -> ui.add(UiCommand.parse(arg)));
        verb("type", keys::type);
        verb("key", keys::tap);
        verb("mousedown", arg -> mouse(arg, true));
        verb("mouseup", arg -> mouse(arg, false));
        verb("mod", arg -> mod.apply(mod.config().withEnabled(onOff(arg))));
        verb("level", sounds::level);
        verb("screenshot", frames::screenshot);
        verb("hooks", arg -> HarnessLog.log(hookRuns.line()));
        verbs.put("quit", this::quit);
        MenuCommands menu = new MenuCommands(host.menu(), host::mouseButton, HarnessLog::log, frames::screenshot);
        verbs.put("menu", command -> menu.run(command.arg) ? Outcome.DONE : Outcome.RETRY);
    }

    private void verb(String name, Consumer<String> action) {
        verbs.put(name, command -> {
            action.accept(command.arg);
            return Outcome.DONE;
        });
    }

    private void mouse(String arg, boolean down) {
        String[] xy = arg.split("\\s+");
        if (xy.length != 2) throw new IllegalArgumentException("mousedown|mouseup <gui x> <gui y>");
        host.mouseButton(Integer.parseInt(xy[0]), Integer.parseInt(xy[1]), down);
    }

    private static boolean onOff(String arg) {
        if (!arg.equals("on") && !arg.equals("off")) throw new IllegalArgumentException("on|off, not: " + arg);
        return arg.equals("on");
    }

    private void settings(String arg) {
        if (arg.equals("open")) mod.platform().openSettings();
        else if (arg.equals("close")) host.closeScreen();
        else throw new IllegalArgumentException("settings open|close");
    }

    private Outcome expect(Command command) {
        String[] words = command.arg.split(" +");
        switch (words[0] + " " + (words.length - 1)) {
            case "open 0":
                expectSettings(true);
                return Outcome.DONE;
            case "closed 0":
                expectSettings(false);
                return Outcome.DONE;
            case "heard 1":
                sounds.expectHeard(words[1]);
                return Outcome.DONE;
            case "volume 2":
                return sounds.expectGain(words[1], Integer.parseInt(words[2]), command.retries());
            case "silent 1":
                return sounds.expectGain(words[1], 0, command.retries());
            default:
                throw new IllegalArgumentException(EXPECT_USAGE);
        }
    }

    private void expectSettings(boolean wantOpen) {
        boolean open = host.settingsOpen();
        if (open == wantOpen) HarnessLog.log("PASS the settings screen is " + openOrClosed(open));
        else HarnessLog.fail("the settings screen is " + openOrClosed(open) + ", expected " + openOrClosed(wantOpen));
    }

    private static String openOrClosed(boolean open) {
        return open ? "open" : "closed";
    }

    private Outcome quit(Command command) {
        int framesWithoutResult = frames.framesWithoutResult(), uiCommandsLeft = ui.commandsLeft();
        if (framesWithoutResult + uiCommandsLeft > 0 && command.retries() < QUIT_TICKS) return Outcome.RETRY;
        if (framesWithoutResult > 0) HarnessLog.fail("quit: " + framesWithoutResult + " screenshots still have no result");
        if (uiCommandsLeft > 0) HarnessLog.fail("quit: " + uiCommandsLeft + " ui commands never ran");
        host.quit();
        return Outcome.DONE;
    }
}
