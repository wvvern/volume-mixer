package dev.volumemixer.core.config;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigCodecTest {
    private static final String EXAMPLE = "{\n"
            + "  \"enabled\": true,\n"
            + "  \"levels\": {\n"
            + "    \"*\": { \"volume\": 80, \"muted\": false },\n"
            + "    \"create:*\": { \"volume\": 100, \"muted\": true },\n"
            + "    \"entity.zombie.*\": { \"volume\": 40, \"muted\": false },\n"
            + "    \"entity.zombie.hurt\": { \"volume\": 100, \"muted\": false }\n"
            + "  },\n"
            + "  \"keys\": { \"settings\": \"F10\", \"toggle\": \"NONE\" }\n"
            + "}\n";

    private static Config example() {
        Map<String, Level> own = new HashMap<String, Level>();
        own.put("entity.zombie.hurt", Level.FULL);
        own.put("entity.zombie.*", new Level(40, false));
        own.put("create:*", new Level(100, true));
        own.put("*", new Level(80, false));
        return Config.defaults().withLevels(new Levels(own));
    }

    private static Config withLevel(String key, Level level) {
        return Config.defaults().withLevels(new Levels(Collections.singletonMap(key, level)));
    }

    private static void assertError(String expected, String json) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ConfigCodec.decode(json), json);
        assertEquals(expected, e.getMessage(), json);
    }

    @Test
    void theExampleFileReadsAndWritesAsItIs() {
        assertEquals(example(), ConfigCodec.decode(EXAMPLE));
        assertEquals(EXAMPLE, ConfigCodec.encode(example()));
    }

    @Test
    void theDefaultsWriteEveryKeyInOrder() {
        assertEquals("{\n"
                + "  \"enabled\": true,\n"
                + "  \"levels\": {},\n"
                + "  \"keys\": { \"settings\": \"F10\", \"toggle\": \"NONE\" }\n"
                + "}\n", ConfigCodec.encode(Config.defaults()));
    }

    @Test
    void everyConfigRoundTrips() {
        Config[] configs = {Config.defaults(), example(), new Config(false, example().levels, "RIGHT_ALT", "KP_5"),
            withLevel("fireworks.largeBlast", new Level(0, true)), withLevel("odd \"name\" \\ \u00e9", new Level(1, false))};
        for (Config c : configs) {
            String json = ConfigCodec.encode(c);
            assertEquals(c, ConfigCodec.decode(json), json);
            assertEquals(c.hashCode(), ConfigCodec.decode(json).hashCode(), json);
            assertEquals(json, ConfigCodec.encode(ConfigCodec.decode(json)));
            for (char ch : json.toCharArray()) assertTrue(ch == '\n' || ch >= 0x20 && ch < 0x7F, json);
        }
    }

    @Test
    void aMissingKeyTakesItsDefault() {
        assertEquals(Config.defaults(), ConfigCodec.decode("{}"));
        assertEquals(Config.defaults().withEnabled(false), ConfigCodec.decode("{ \"enabled\": false }"));
        assertEquals(new Config(true, Levels.NONE, "F10", "F7"), ConfigCodec.decode("{ \"keys\": { \"toggle\": \"F7\" } }"));
        assertEquals(withLevel("ambient.*", new Level(100, true)), ConfigCodec.decode("{ \"levels\": { \"ambient.*\": { \"muted\": true } } }"));
        assertEquals(withLevel("ambient.*", new Level(5, false)), ConfigCodec.decode("{ \"levels\": { \"ambient.*\": { \"volume\": 5 } } }"));
    }

    @Test
    void anUnknownKeyIsIgnored() {
        assertEquals(withLevel("a", new Level(3, false)), ConfigCodec.decode("{ \"version\": 3,"
                + " \"levels\": { \"a\": { \"volume\": 3, \"pitch\": 2 } }, \"keys\": { \"reload\": \"F5\" }, \"extra\": { \"a\": [1, null] } }"));
    }

    @Test
    void handEditedFilesRead() {
        Config c = ConfigCodec.decode("// my sounds\n{\n  \"enabled\": false, // off for now\n  \"levels\": { \"a\": { \"volume\": 3, }, },\n}\n");
        assertEquals(withLevel("a", new Level(3, false)).withEnabled(false), c);
    }

    @Test
    void aByteOrderMarkBeforeTheTextIsSkipped() {
        assertEquals(Config.defaults().withEnabled(false), ConfigCodec.decode("\uFEFF{ \"enabled\": false }"));
        assertError("JSON error at line 1, column 14: expected true", "\uFEFF{ \"enabled\": tru }");
        assertError("JSON error at line 1, column 21: unexpected text after the end", "{ \"enabled\": false }\uFEFF");
    }

    @Test
    void bracketsNestMoreThanAnyConfigNeedsAndNotWithoutEnd() {
        StringBuilder open = new StringBuilder("{ \"extra\": ");
        StringBuilder close = new StringBuilder(" }");
        for (int levels = 2; levels <= 64; levels++) {
            open.append('[');
            close.insert(0, ']');
        }
        assertEquals(Config.defaults(), ConfigCodec.decode(open.toString() + close));
        assertError("JSON error at line 1, column 75: more than 64 levels of brackets", open + "[]" + close);
        StringBuilder endless = new StringBuilder();
        for (int i = 0; i < 100000; i++) endless.append(i % 2 == 0 ? "[" : "{\"a\":");
        assertThrows(IllegalArgumentException.class, () -> ConfigCodec.decode(endless.toString()));
    }

    @Test
    void aWrongValueNamesItsPlace() {
        assertError("config: expected an object", "[]");
        assertError("enabled: expected true or false", "{ \"enabled\": 1 }");
        assertError("enabled: expected true or false", "{ \"enabled\": null }");
        assertError("levels: expected an object", "{ \"levels\": [] }");
        assertError("levels.a.b: expected an object", "{ \"levels\": { \"a.b\": 50 } }");
        assertError("levels.a.*.volume: expected a number", "{ \"levels\": { \"a.*\": { \"volume\": \"50%\" } } }");
        assertError("levels.a.muted: expected true or false", "{ \"levels\": { \"a\": { \"muted\": 1 } } }");
        for (String volume : new String[]{"-1", "101", "0.5", "1e999"}) {
            assertError("levels.a.volume: expected a whole number from 0 to 100", "{ \"levels\": { \"a\": { \"volume\": " + volume + " } } }");
        }
        assertError("keys: expected an object", "{ \"keys\": [] }");
        assertError("keys.settings: expected a string", "{ \"keys\": { \"settings\": 66 } }");
    }

    @Test
    void aNameThatIsNoSoundAndNoGroupIsAnError() {
        for (String key : new String[]{"", "*.step", "entity.*.step", "entity*", "minecraft:*", "minecraft:ambient.cave"}) {
            assertError("levels." + key + ": expected a sound such as \"entity.zombie.hurt\" or a group such as \"entity.zombie.*\", \"create:*\""
                    + " or \"*\", without \"minecraft:\"", "{ \"levels\": { \"" + key + "\": {} } }");
        }
    }

    @Test
    void anUnknownKeyNameIsAnError() {
        assertError("keys.settings: unknown key \"F13\"", "{ \"keys\": { \"settings\": \"F13\" } }");
        assertError("keys.toggle: unknown key \"\"", "{ \"keys\": { \"toggle\": \"\" } }");
        assertEquals(new Config(true, Levels.NONE, " f9 ", "none"),
                ConfigCodec.decode("{ \"keys\": { \"settings\": \" f9 \", \"toggle\": \"none\" } }"));
    }

    @Test
    void textThatIsNotJsonIsAnError() {
        String[] bad = {"", "{", "{ \"enabled\": tru }", "{ \"enabled\": true } x", "{ \"levels\": { \"a: {} } }",
            "{ \"extra\": [\"\\u12G4\"] }", "{ \"levels\": { \"a\": { \"volume\": 1.2.3 } } }", "{ enabled: true }"};
        for (String json : bad) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> ConfigCodec.decode(json), json);
            assertTrue(e.getMessage().startsWith("JSON error at line 1, column "), e.getMessage());
        }
        assertError("JSON error at line 3, column 3: expected ',' or '}'", "{\n  \"enabled\": true\n  \"levels\": {}\n}");
    }

    @Test
    void escapesInANameAreRead() {
        assertEquals(withLevel("a\"b\\c/d\u00e9\t", new Level(1, false)),
                ConfigCodec.decode("{ \"levels\": { \"a\\\"b\\\\c\\/d\\u00e9\\t\": { \"volume\": 1 } } }"));
    }
}
