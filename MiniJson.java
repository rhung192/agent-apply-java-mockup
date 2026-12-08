import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tiny JSON parser (Java has no built-in one).
 * parse() returns: Map<String,Object> for objects, List<Object> for arrays,
 * String, Double, Boolean, or null.
 */
public class MiniJson {
    private final String s;
    private int pos = 0;

    private MiniJson(String s) {
        this.s = s;
    }

    public static Object parse(String json) {
        return new MiniJson(json).readValue();
    }

    private void skipWhitespace() {
        while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
            pos++;
        }
    }

    private Object readValue() {
        skipWhitespace();
        char c = s.charAt(pos);
        if (c == '{') return readObject();
        if (c == '[') return readArray();
        if (c == '"') return readString();
        if (s.startsWith("true", pos))  { pos += 4; return Boolean.TRUE; }
        if (s.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
        if (s.startsWith("null", pos))  { pos += 4; return null; }
        return readNumber();
    }

    private Map<String, Object> readObject() {
        Map<String, Object> map = new HashMap<>();
        pos++;   // {
        skipWhitespace();
        if (s.charAt(pos) == '}') { pos++; return map; }
        while (true) {
            skipWhitespace();
            String key = readString();
            skipWhitespace();
            pos++;   // :
            map.put(key, readValue());
            skipWhitespace();
            if (s.charAt(pos++) == '}') return map;   // otherwise it was a comma
        }
    }

    private List<Object> readArray() {
        List<Object> list = new ArrayList<>();
        pos++;   // [
        skipWhitespace();
        if (s.charAt(pos) == ']') { pos++; return list; }
        while (true) {
            list.add(readValue());
            skipWhitespace();
            if (s.charAt(pos++) == ']') return list;   // otherwise it was a comma
        }
    }

    private String readString() {
        StringBuilder sb = new StringBuilder();
        pos++;   // opening quote
        while (s.charAt(pos) != '"') {
            char c = s.charAt(pos++);
            if (c == '\\') {
                char e = s.charAt(pos++);
                switch (e) {
                    case 'n': sb.append('\n'); break;
                    case 't': sb.append('\t'); break;
                    case 'r': sb.append('\r'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'u':
                        sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                        pos += 4;
                        break;
                    default: sb.append(e);   // \" \\ \/
                }
            } else {
                sb.append(c);
            }
        }
        pos++;   // closing quote
        return sb.toString();
    }

    private Double readNumber() {
        int start = pos;
        while (pos < s.length() && "+-0123456789.eE".indexOf(s.charAt(pos)) >= 0) {
            pos++;
        }
        return Double.valueOf(s.substring(start, pos));
    }
}
