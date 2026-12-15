package dev.volumemixer.core.config;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigCodecTest {
    private static final String EXAMPLE = "{\n"
            + "  \"enabled\": true,\n"
            + "  \"levels\": {\n"
            + "    \"*\": { \"volume\": 80 },\n"
            + "    \"create:*\": { \"volume\": 100, \"muted\": true },\n"
            + "    \"entity.zombie.*\": { \"volume\": 40 },\n"
            + "    \"entity.zombie.hurt\": { \"volume\": 100 }\n"
            + "  },\n"
            + "  \"keys\": { \"toggle\": \"NONE\" }\n"
            + "}\n";

    private static final String KEY_HINT = "expected a sound such as \"entity.zombie.hurt\" or a group such as \"entity.zombie.*\","
            + " \"create:*\" or \"*\", without \"minecraft:\"";

    private static Config example() {
        Map<String, Level> own = new HashMap<String, Level>();
        own.put("entity.zombie.hurt", Level.FULL);
        own.put("entity.zombie.*", new Level(40, false));
        own.put("create:*", new Level(100, true));
        own.put("*", new Level(80, false));
        return Config.defaults().withLevels(TestLevels.of(own));
    }

    private static Config withLevel(String key, Level level) {
        return Config.defaults().withLevels(TestLevels.of(Collections.singletonMap(key, level)));
    }

    private static Config decode(String json) {
        List<String> problems = new ArrayList<String>();
        Config config = ConfigCodec.decode(json, problems::add);
        assertEquals(Collections.emptyList(), problems, json);
        return config;
    }

    private static Config assertProblems(String json, String... expected) {
        List<String> problems = new ArrayList<String>();
        Config config = ConfigCodec.decode(json, problems::add);
        assertEquals(Arrays.asList(expected), problems, json);
        assertEquals(config, ConfigCodec.decode(ConfigCodec.encode(config), ignored -> {}), "nothing is lost in a save");
        return config;
    }

    private static void assertSaved(Config config, String... parts) {
        String json = ConfigCodec.encode(config);
        for (String part : parts) assertTrue(json.contains(part), part + " is not in " + json);
    }

    private static void assertNotSaved(Config config, String... parts) {
        String json = ConfigCodec.encode(config);
        for (String part : parts) assertFalse(json.contains(part), part + " is in " + json);
    }

    private static void assertError(String expected, String json) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> decode(json), json);
        assertEquals(expected, e.getMessage(), json);
    }

    @Test
    void theExampleFileReadsAndWritesAsItIs() {
        assertEquals(example(), decode(EXAMPLE));
        assertEquals(EXAMPLE, ConfigCodec.encode(example()));
    }

    // The first release reads the keys of sets as sounds that its game does not have: it keeps them and still knows format 1.
    @Test
    void aSetIsAKeyAsAnyOther() {
        String json = "{\n  \"enabled\": true,\n  \"levels\": {\n"
                + "    \"#footsteps\": { \"volume\": 100, \"muted\": true },\n"
                + "    \"#page.items\": { \"volume\": 50 },\n"
                + "    \"#set.of.a.later.version\": { \"volume\": 100, \"muted\": true },\n"
                + "    \"step.cloth\": {\n      \"volume\": 100,\n      \"exceptionTo\": [\"#footsteps\"]\n    }\n"
                + "  },\n  \"keys\": { \"toggle\": \"NONE\" }\n}\n";
        Config config = decode(json);
        assertEquals(json, ConfigCodec.encode(config));
        assertEquals(1, config.format());
        assertEquals(0f, config.levels.of("step.sand").gain());
        assertEquals(1f, config.levels.of("step.cloth").gain());
    }

    @Test
    void anExceptionCountsForItsMuteAlone() {
        Config config = decode("{ \"levels\": { \"#footsteps\": { \"muted\": true }, \"step.cloth\": { \"volume\": 40 },"
                + " \"step.sand\": { \"volume\": 30, \"exceptionTo\": [\"#footsteps\"] }, \"step.wood\": { \"exceptionTo\": [\"#footsteps\"] } } }");
        assertEquals(new Level(40, true), config.levels.of("step.cloth"));
        assertEquals(new Level(30, false), config.levels.of("step.sand"));
        assertEquals(Level.FULL, config.levels.of("step.wood"));
        assertEquals(new Level(100, true), config.levels.of("step.stone"));
        assertSaved(config, "\"#footsteps\": { \"muted\": true }", "\"exceptionTo\": [\"#footsteps\"]");
        assertEquals(config, decode(ConfigCodec.encode(config)));
        Map<String, Entry> all = config.levels.entries();
        all.put("*", Entry.NOTHING.withMuted(true));
        assertTrue(config.levels.withEntries(all).of("step.sand").muted);
        assertEquals(Collections.singleton("step.cloth"), decode("{ \"levels\": { \"step.cloth\": { \"volume\": 1 },"
                + " \"step.wood\": { \"exceptionTo\": [\"#footsteps\"] } } }").levels.keys(), "without its mute it is none");
        assertProblems("{ \"levels\": { \"a\": { \"exceptionTo\": 1 } } }", "levels.a.exceptionTo: expected a list");
        assertProblems("{ \"levels\": { \"a\": { \"exceptionTo\": [1] } } }", "levels.a.exceptionTo: expected a list of names");
    }

    @Test
    void aFileOfTheFirstReleaseSoundsTheSame() {
        Config config = decode("{ \"levels\": { \"*\": { \"volume\": 100, \"muted\": true }, \"block.*\": { \"volume\": 50, \"muted\": false },"
                + " \"block.anvil.*\": { \"volume\": 100, \"muted\": true }, \"block.anvil.use\": { \"volume\": 20, \"muted\": false } } }");
        assertEquals(new Level(50, false), config.levels.of("block.sand.break"));
        assertEquals(new Level(20, false), config.levels.of("block.anvil.use"));
        assertTrue(config.levels.of("block.anvil.land").muted);
        assertTrue(config.levels.of("music.menu").muted);
        assertEquals(config, decode(ConfigCodec.encode(config)));
    }

    @Test
    void theDefaultsWriteEveryKeyInOrder() {
        assertEquals("{\n"
                + "  \"enabled\": true,\n"
                + "  \"levels\": {},\n"
                + "  \"keys\": { \"toggle\": \"NONE\" }\n"
                + "}\n", ConfigCodec.encode(Config.defaults()));
    }

    @Test
    void everyConfigRoundTrips() {
        Config[] configs = {Config.defaults(), example(), new Config(false, example().levels, "KP_5"),
            withLevel("fireworks.largeBlast", new Level(0, true)), withLevel("odd \"name\" \\ \u00e9", new Level(1, false))};
        for (Config c : configs) {
            String json = ConfigCodec.encode(c);
            assertEquals(c, decode(json), json);
            assertEquals(c.hashCode(), decode(json).hashCode(), json);
            assertEquals(json, ConfigCodec.encode(decode(json)));
            for (char ch : json.toCharArray()) assertTrue(ch == '\n' || ch >= 0x20 && ch < 0x7F, json);
        }
    }

    @Test
    void aMissingKeyTakesItsDefault() {
        assertEquals(Config.defaults(), decode("{}"));
        assertEquals(Config.defaults().withEnabled(false), decode("{ \"enabled\": false }"));
        assertEquals(new Config(true, Levels.NONE, "F7"), decode("{ \"keys\": { \"toggle\": \"F7\" } }"));
        assertEquals(new Level(100, true), decode("{ \"levels\": { \"ambient.*\": { \"muted\": true } } }").levels.of("ambient.cave"));
        assertEquals(withLevel("ambient.*", new Level(5, false)), decode("{ \"levels\": { \"ambient.*\": { \"volume\": 5 } } }"));
    }

    private static Config change(Config config, String key, UnaryOperator<Level> change) {
        return config.withLevels(TestLevels.with(config.levels, Collections.singleton(key), change));
    }

    @Test
    void whatThisVersionDoesNotUnderstandStaysThroughEdits() {
        Config read = assertProblems("{ \"duck\": { \"a\": [1, { \"b\": null }], \"big\": 12345678901234567890.50 }, \"levels\": {"
                + " \"no.such.sound\": { \"volume\": 150, \"muted\": true, \"pitch\": 2 }, \"a.*.b\": { \"volume\": 5 }, \"c\": 50 },"
                + " \"keys\": { \"toggle\": \"F7\", \"reload\": \"F5\" } }",
                "duck: unknown setting", "keys.reload: unknown setting", "levels.no.such.sound.pitch: unknown setting",
                "levels.no.such.sound.volume: expected a whole number from 0 to 100", "levels.a.*.b: " + KEY_HINT, "levels.c: expected an object");
        assertEquals("F7", read.toggleKey);
        assertEquals(Collections.singleton("no.such.sound"), read.levels.keys());
        Config edited = change(read.withEnabled(false), "no.such.sound", level -> level.withMuted(false));
        assertSaved(edited, "\"enabled\": false",
                "\"duck\": {\n    \"a\": [\n      1,\n      { \"b\": null }\n    ],\n    \"big\": 12345678901234567890.50",
                "\"no.such.sound\": { \"volume\": 150, \"pitch\": 2 }", "\"a.*.b\": { \"volume\": 5 }", "\"c\": 50",
                "{ \"toggle\": \"F7\", \"reload\": \"F5\" }");
        Config full = change(change(edited, "no.such.sound", level -> level.withVolume(40)), "no.such.sound", level -> level.withVolume(100));
        assertSaved(full, "\"no.such.sound\": { \"volume\": 100, \"pitch\": 2 }");
        assertSaved(full.withLevels(TestLevels.without(full.levels, Collections.singleton("no.such.sound"))), "\"no.such.sound\": { \"pitch\": 2 }");
    }

    @Test
    void aMissingVolumeIsAFullOneUnlessTheEntryHasMore() {
        String group = "\"entity.zombie.*\": { \"volume\": 40 }";
        assertEquals(new Level(100, false), decode("{ \"levels\": { " + group + ", \"entity.zombie.hurt\": {} } }").levels.of("entity.zombie.hurt"));
        Config withMore = ConfigCodec.decode("{ \"levels\": { " + group + ", \"entity.zombie.hurt\": { \"pitch\": 2 } } }", ignored -> { });
        assertEquals(new Level(40, false), withMore.levels.of("entity.zombie.hurt"));
    }

    @Test
    void aSettingThatThePlayerChangesLosesItsOldValueForGood() {
        Config read = ConfigCodec.decode("{ \"enabled\": 1,"
                + " \"levels\": { \"c\": 50, \"d\": { \"volume\": 150 }, \"e.*\": { \"pitch\": 2 } } }", ignored -> {});
        Config edited = change(read.withEnabled(false).withEnabled(true), "d", level -> level.withVolume(5));
        edited = change(edited.withLevels(TestLevels.without(edited.levels, Collections.singleton("d"))), "c", level -> level.withMuted(true));
        // "e.*" has no volume of its own, only what this version does not understand.
        assertEquals(Collections.singleton("c"), edited.levels.keys());
        assertSaved(edited, "\"e.*\": { \"pitch\": 2 }");
        assertNotSaved(edited, "\"enabled\": 1", "150", "\"c\": 50");
        assertNotSaved(change(edited, "e.f", level -> level.withVolume(7)), "\"e.f\": { \"volume\": 7, \"muted\": false, \"pitch\"");
        Config noObject = ConfigCodec.decode("{ \"levels\": [1] }", ignored -> {});
        assertSaved(noObject.withEnabled(false), "\"levels\": [1]");
        assertEquals(withLevel("a", new Level(3, false)), change(noObject, "a", level -> level.withVolume(3)));
    }

    @Test
    void aNewerFormatStaysAndTheOwnOneIsLeftOut() {
        Config newer = assertProblems("{ \"format\": 3 }",
                "format: a newer version of the mod wrote this file, and this version knows format 1");
        assertEquals(3, newer.format());
        assertSaved(newer.withEnabled(false), "\"format\": 3");
        assertEquals(Config.defaults(), decode("{ \"format\": 1 }"));
        assertEquals(1, assertProblems("{ \"format\": \"x\" }", "format: expected a number").format());
        assertEquals(1, Config.defaults().format());
        assertNotSaved(Config.defaults(), "format");
    }

    @Test
    void handEditedFilesRead() {
        Config c = decode("// my sounds\n{\n  \"enabled\": false, // off for now\n  \"levels\": { \"a\": { \"volume\": 3, }, },\n}\n");
        assertEquals(withLevel("a", new Level(3, false)).withEnabled(false), c);
    }

    @Test
    void aByteOrderMarkBeforeTheTextIsSkipped() {
        assertEquals(Config.defaults().withEnabled(false), decode("\uFEFF{ \"enabled\": false }"));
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
        ConfigCodec.decode(open.toString() + close, ignored -> {});
        assertError("JSON error at line 1, column 75: more than 64 levels of brackets", open + "[]" + close);
        StringBuilder endless = new StringBuilder();
        for (int i = 0; i < 100000; i++) endless.append(i % 2 == 0 ? "[" : "{\"a\":");
        assertThrows(IllegalArgumentException.class, () -> decode(endless.toString()));
    }

    @Test
    void aWrongValueNamesItsPlace() {
        assertError("config: expected an object", "[]");
        assertProblems("{ \"enabled\": 1 }", "enabled: expected true or false");
        assertProblems("{ \"enabled\": null }", "enabled: expected true or false");
        assertProblems("{ \"levels\": [] }", "levels: expected an object");
        assertProblems("{ \"levels\": { \"a.b\": 50 } }", "levels.a.b: expected an object");
        assertProblems("{ \"levels\": { \"a.*\": { \"volume\": \"50%\" } } }", "levels.a.*.volume: expected a number");
        assertProblems("{ \"levels\": { \"a\": { \"muted\": 1 } } }", "levels.a.muted: expected true or false");
        for (String volume : new String[]{"-1", "101", "0.5", "1e999"}) {
            assertProblems("{ \"levels\": { \"a\": { \"volume\": " + volume + " } } }", "levels.a.volume: expected a whole number from 0 to 100");
        }
        assertProblems("{ \"keys\": [] }", "keys: expected an object");
        assertProblems("{ \"keys\": { \"toggle\": 66 } }", "keys.toggle: expected a string");
    }

    @Test
    void aNameThatIsNoSoundAndNoGroupNamesItsPlace() {
        for (String key : new String[]{"", "*.step", "entity.*.step", "entity*", "minecraft:*", "minecraft:ambient.cave"}) {
            assertProblems("{ \"levels\": { \"" + key + "\": {} } }", "levels." + key + ": " + KEY_HINT);
        }
    }

    @Test
    void anUnknownKeyNameNamesItsPlace() {
        assertProblems("{ \"keys\": { \"toggle\": \"\" } }", "keys.toggle: unknown key \"\"");
        assertEquals(new Config(true, Levels.NONE, "none"), decode("{ \"keys\": { \"toggle\": \"none\" } }"));
        assertEquals(new Config(true, Levels.NONE, "key.keyboard.world.1"), decode("{ \"keys\": { \"toggle\": \"key.keyboard.world.1\" } }"));
    }

    @Test
    void theMenuKeyOfTheFirstReleaseIsReadAndNotWritten() {
        Config config = decode("{ \"keys\": { \"settings\": \" k \", \"toggle\": \"F7\" } }");
        assertEquals("key.keyboard.k", config.oldMenuKey);
        assertEquals(Config.defaults().withToggleKey("F7"), config.withoutOldMenuKey());
        assertNotSaved(config, "settings");
        for (String usual : new String[]{"\"F10\"", "\"NONE\"", "\"F13\"", "66"}) {
            assertEquals(Config.defaults(), decode("{ \"keys\": { \"settings\": " + usual + " } }"), usual);
        }
        Config other = ConfigCodec.decode("{ \"keys\": { \"settings\": \"K\", \"reload\": \"F5\" } }", ignored -> {});
        assertNotSaved(other, "settings");
        assertSaved(other, "reload");
    }

    @Test
    void aToggleKeyFromTheMenuIsSavedAlsoOverKeysThatAreNoObject() {
        Config read = assertProblems("{ \"keys\": \"F10\" }", "keys: expected an object");
        assertEquals("J", decode(ConfigCodec.encode(read.withToggleKey("J"))).toggleKey);
        Config other = ConfigCodec.decode("{ \"keys\": { \"toggle\": \"F7\", \"reload\": \"F5\" } }", ignored -> {});
        assertSaved(other.withToggleKey("J"), "\"toggle\": \"J\"", "reload");
    }

    @Test
    void textThatIsNotJsonIsAnError() {
        String[] bad = {"", "{", "{ \"enabled\": tru }", "{ \"enabled\": true } x", "{ \"levels\": { \"a: {} } }",
            "{ \"extra\": [\"\\u12G4\"] }", "{ \"levels\": { \"a\": { \"volume\": 1.2.3 } } }", "{ enabled: true }"};
        for (String json : bad) {
            IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> decode(json), json);
            assertTrue(e.getMessage().startsWith("JSON error at line 1, column "), e.getMessage());
        }
        assertError("JSON error at line 3, column 3: expected ',' or '}'", "{\n  \"enabled\": true\n  \"levels\": {}\n}");
    }

    @Test
    void escapesInANameAreRead() {
        assertEquals(withLevel("a\"b\\c/d\u00e9\t", new Level(1, false)),
                decode("{ \"levels\": { \"a\\\"b\\\\c\\/d\\u00e9\\t\": { \"volume\": 1 } } }"));
    }
}
