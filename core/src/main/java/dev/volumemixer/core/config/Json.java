package dev.volumemixer.core.config;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public final class Json {
    private static final String HEX_DIGITS = "0123456789ABCDEF";
    private static final String BYTE_ORDER_MARK = "\uFEFF";
    private static final int MAX_DEPTH = 64;

    private final String text;
    private int at;
    private int depth;

    private Json(String text) {
        this.text = text;
    }

    public static Map<?, ?> resource(Class<?> owner, String name) {
        try (InputStream in = owner.getResourceAsStream(name)) {
            if (in == null) throw new IllegalStateException(name + " is missing in the jar");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] part = new byte[1 << 13];
            for (int length = in.read(part); length >= 0; length = in.read(part)) bytes.write(part, 0, length);
            return (Map<?, ?>) parse(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Object parse(String text) {
        Json json = new Json(text.startsWith(BYTE_ORDER_MARK) ? text.substring(1) : text);
        json.skipBlanksAndComments();
        Object value = json.value();
        json.skipBlanksAndComments();
        if (json.at != json.text.length()) throw json.error("unexpected text after the end");
        return value;
    }

    static void write(StringBuilder out, Object value, String indent) {
        if (value instanceof String) {
            quote(out, (String) value);
        } else if (value instanceof Map) {
            Map<?, ?> entries = (Map<?, ?>) value;
            writeItems(out, '{', entries.keySet().iterator(), entries.values(), '}', indent);
        } else if (value instanceof List) {
            writeItems(out, '[', null, (List<?>) value, ']', indent);
        } else {
            out.append(value);
        }
    }

    private static void writeItems(StringBuilder out, char open, Iterator<?> keys, Collection<?> values, char close, String indent) {
        out.append(open);
        if (values.isEmpty()) {
            out.append(close);
            return;
        }
        boolean oneLine = values.stream().noneMatch(value -> value instanceof Map || value instanceof List);
        String inner = indent + "  ";
        String pad = keys == null ? "" : " ";
        String lead = oneLine ? pad : "\n" + inner;
        String between = oneLine ? ", " : ",\n" + inner;
        String trail = oneLine ? pad : "\n" + indent;
        out.append(lead);
        boolean first = true;
        for (Object value : values) {
            if (!first) out.append(between);
            first = false;
            if (keys != null) {
                quote(out, (String) keys.next());
                out.append(": ");
            }
            write(out, value, inner);
        }
        out.append(trail).append(close);
    }

    private static void quote(StringBuilder out, String value) {
        out.append('"');
        for (int k = 0; k < value.length(); k++) {
            char c = value.charAt(k);
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c >= 0x20 && c < 0x7F) {
                out.append(c);
            } else {
                out.append("\\u");
                for (int shift = 12; shift >= 0; shift -= 4) out.append(HEX_DIGITS.charAt(c >> shift & 0xF));
            }
        }
        out.append('"');
    }

    private Object value() {
        char c = peek();
        switch (c) {
            case '{': return nested(this::object);
            case '[': return nested(this::array);
            case '"': return string();
            case 't': literal("true"); return Boolean.TRUE;
            case 'f': literal("false"); return Boolean.FALSE;
            case 'n': literal("null"); return null;
            default:
                if (c == '-' || (c >= '0' && c <= '9')) return number();
                throw error("unexpected character '" + c + "'");
        }
    }

    private <T> T nested(Supplier<T> container) {
        if (depth == MAX_DEPTH) throw error("more than " + MAX_DEPTH + " levels of brackets");
        depth++;
        T value = container.get();
        depth--;
        return value;
    }

    private Map<String, Object> object() {
        Map<String, Object> entries = new LinkedHashMap<String, Object>();
        at++;
        skipBlanksAndComments();
        while (peek() != '}') {
            if (peek() != '"') throw error("expected a quoted key");
            String key = string();
            skipBlanksAndComments();
            if (peek() != ':') throw error("expected ':'");
            at++;
            skipBlanksAndComments();
            entries.put(key, value());
            skipCommaBefore('}');
        }
        at++;
        return entries;
    }

    private List<Object> array() {
        List<Object> items = new ArrayList<Object>();
        at++;
        skipBlanksAndComments();
        while (peek() != ']') {
            items.add(value());
            skipCommaBefore(']');
        }
        at++;
        return items;
    }

    private void skipCommaBefore(char close) {
        skipBlanksAndComments();
        if (peek() == ',') {
            at++;
            skipBlanksAndComments();
        } else if (peek() != close) {
            throw error("expected ',' or '" + close + "'");
        }
    }

    private String string() {
        StringBuilder value = new StringBuilder();
        at++;
        while (true) {
            if (at >= text.length()) throw error("unterminated string");
            char c = text.charAt(at++);
            if (c == '"') return value.toString();
            if (c != '\\') {
                value.append(c);
                continue;
            }
            if (at >= text.length()) throw error("unterminated escape");
            char escaped = text.charAt(at++);
            switch (escaped) {
                case 'n': value.append('\n'); break;
                case 't': value.append('\t'); break;
                case 'r': value.append('\r'); break;
                case 'b': value.append('\b'); break;
                case 'f': value.append('\f'); break;
                case 'u': value.append(unicodeEscape()); break;
                default: value.append(escaped);
            }
        }
    }

    private char unicodeEscape() {
        if (at + 4 > text.length()) throw error("bad unicode escape");
        int value = 0;
        for (int k = 0; k < 4; k++) {
            int digit = Character.digit(text.charAt(at + k), 16);
            if (digit < 0) throw error("bad unicode escape");
            value = value * 16 + digit;
        }
        at += 4;
        return (char) value;
    }

    private BigDecimal number() {
        int start = at;
        while (at < text.length() && "+-0123456789.eE".indexOf(text.charAt(at)) >= 0) at++;
        try {
            return new BigDecimal(text.substring(start, at));
        } catch (NumberFormatException e) {
            at = start;
            throw error("bad number");
        }
    }

    private void literal(String word) {
        if (!text.startsWith(word, at)) throw error("expected " + word);
        at += word.length();
    }

    private char peek() {
        if (at >= text.length()) throw error("unexpected end of the text");
        return text.charAt(at);
    }

    private void skipBlanksAndComments() {
        while (at < text.length()) {
            char c = text.charAt(at);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r') {
                at++;
            } else if (text.startsWith("//", at)) {
                while (at < text.length() && text.charAt(at) != '\n') at++;
            } else {
                break;
            }
        }
    }

    private IllegalArgumentException error(String message) {
        int line = 1, column = 1;
        for (int k = 0; k < at && k < text.length(); k++) {
            if (text.charAt(k) == '\n') {
                line++;
                column = 1;
            } else {
                column++;
            }
        }
        return new IllegalArgumentException("JSON error at line " + line + ", column " + column + ": " + message);
    }
}
