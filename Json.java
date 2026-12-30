package kakuro;

import java.util.*;

/** Very small JSON reader and writer, so the project needs no libraries. */
public class Json {
    private final String text;
    private int pos, depth;

    private Json(String text) { this.text = text; }

    public static Object parse(String text) {
        Json json = new Json(text);
        Object value = json.value();
        json.skipSpaces();
        if (json.pos != text.length()) throw json.error();
        return value;
    }

    private IllegalArgumentException error() {
        return new IllegalArgumentException("Invalid JSON near position " + pos);
    }

    private void skipSpaces() {
        while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++;
    }

    private char peek() {
        skipSpaces();
        if (pos >= text.length()) throw error();
        return text.charAt(pos);
    }

    private boolean take(char c) {
        if (peek() != c) return false;
        pos++;
        return true;
    }

    private void expect(char c) {
        if (!take(c)) throw error();
    }

    private Object value() {
        char c = peek();
        if (c == '{' || c == '[') {
            if (++depth > 10) throw error();
            Object result = c == '{' ? object() : array();
            depth--;
            return result;
        }
        if (c == '"') return string();
        for (String word : new String[] {"true", "false", "null"}) {
            if (text.startsWith(word, pos)) {
                pos += word.length();
                return word.equals("null") ? null : (Object) word.equals("true");
            }
        }
        int start = pos;
        while (pos < text.length() && "+-.eE0123456789".indexOf(text.charAt(pos)) >= 0) pos++;
        try {
            return Double.parseDouble(text.substring(start, pos));
        } catch (NumberFormatException e) {
            throw error();
        }
    }

    private Map<String, Object> object() {
        Map<String, Object> map = new LinkedHashMap<>();
        expect('{');
        if (take('}')) return map;
        do {
            if (peek() != '"') throw error();
            String key = string();
            expect(':');
            map.put(key, value());
        } while (take(','));
        expect('}');
        return map;
    }

    private List<Object> array() {
        List<Object> list = new ArrayList<>();
        expect('[');
        if (take(']')) return list;
        do list.add(value()); while (take(','));
        expect(']');
        return list;
    }

    // The app only sends simple words, so escapes are kept as the next character
    private String string() {
        StringBuilder out = new StringBuilder();
        pos++;
        while (pos < text.length() && text.charAt(pos) != '"') {
            if (text.charAt(pos) == '\\') pos++;
            if (pos < text.length()) out.append(text.charAt(pos++));
        }
        expect('"');
        return out.toString();
    }

    public static String write(Object value) {
        StringBuilder out = new StringBuilder();
        write(value, out);
        return out.toString();
    }

    private static void write(Object value, StringBuilder out) {
        if (value instanceof Map<?, ?> map) {
            out.append('{');
            String comma = "";
            for (var entry : map.entrySet()) {
                out.append(comma);
                write(entry.getKey().toString(), out);
                out.append(':');
                write(entry.getValue(), out);
                comma = ",";
            }
            out.append('}');
        } else if (value instanceof List<?> list) {
            out.append('[');
            for (int i = 0; i < list.size(); i++) {
                if (i > 0) out.append(',');
                write(list.get(i), out);
            }
            out.append(']');
        } else if (value instanceof String s) {
            out.append('"');
            for (char c : s.toCharArray()) {
                if (c == '"' || c == '\\') out.append('\\').append(c);
                else if (c < 32) out.append(' ');
                else out.append(c);
            }
            out.append('"');
        } else {
            out.append(value);
        }
    }
}
