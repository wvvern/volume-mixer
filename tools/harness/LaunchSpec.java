import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.lang.management.ManagementFactory;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class LaunchSpec {
    static final String PREFIX = "VOLUMEMIXER_LAUNCH_";
    static final String FILE = PREFIX + "SPEC";
    static final String MAIN = PREFIX + "MAIN";
    static final String INHERITED = PREFIX + "INHERITED_";

    private LaunchSpec() {
    }

    public static void main(String[] args) throws IOException, URISyntaxException {
        Path own = Paths.get(LaunchSpec.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath();
        List<String> classPath = new ArrayList<>();
        for (String entry : System.getProperty("java.class.path").split(File.pathSeparator)) {
            if (!Paths.get(entry).toAbsolutePath().equals(own)) classPath.add(entry);
        }
        try (Writer out = new OutputStreamWriter(Files.newOutputStream(Paths.get(System.getenv(FILE))), StandardCharsets.UTF_8)) {
            out.write("{\"java\": ");
            string(out, Paths.get(System.getProperty("java.home"), "bin", "java").toString());
            out.write(", \"jvm_args\": ");
            strings(out, ManagementFactory.getRuntimeMXBean().getInputArguments());
            out.write(", \"class_path\": ");
            strings(out, classPath);
            out.write(", \"main\": ");
            string(out, System.getenv(MAIN));
            out.write(", \"args\": ");
            strings(out, Arrays.asList(args));
            out.write(", \"cwd\": ");
            string(out, System.getProperty("user.dir"));
            out.write(", \"added_environment\": {");
            String separator = "";
            for (Map.Entry<String, String> variable : addedEnvironment(System.getenv()).entrySet()) {
                out.write(separator);
                string(out, variable.getKey());
                out.write(": ");
                string(out, variable.getValue());
                separator = ", ";
            }
            out.write("}}\n");
        }
    }

    private static Map<String, String> addedEnvironment(Map<String, String> environment) {
        Map<String, String> added = new TreeMap<>();
        for (Map.Entry<String, String> variable : environment.entrySet()) {
            String name = variable.getKey();
            String value = variable.getValue();
            if (!name.startsWith(PREFIX) && !value.equals(environment.get(INHERITED + name))) added.put(name, value);
        }
        return added;
    }

    private static void strings(Writer out, List<String> values) throws IOException {
        out.write('[');
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) out.write(", ");
            string(out, values.get(i));
        }
        out.write(']');
    }

    private static void string(Writer out, String value) throws IOException {
        out.write('"');
        for (char c : value.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.write('\\');
                out.write(c);
            } else if (c < 0x20) {
                out.write(String.format("\\u%04x", (int) c));
            } else {
                out.write(c);
            }
        }
        out.write('"');
    }
}
