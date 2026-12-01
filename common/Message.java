package common;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * One protocol line:  TYPE|arg1|arg2|...
 * Every argument is URL-encoded, so spaces, '|' and special characters are safe.
 */
public class Message {
    private final String type;
    private final List<String> args;

    public Message(String type, String... args) {
        this.type = type;
        this.args = new ArrayList<>(Arrays.asList(args));
    }

    public Message(String type, List<String> args) {
        this.type = type;
        this.args = new ArrayList<>(args);
    }

    public String getType() { return type; }
    public List<String> getArgs() { return args; }
    public String arg(int i) { return i < args.size() ? args.get(i) : ""; }
    public boolean isOk() { return Protocol.OK.equals(type); }

    public String encode() {
        StringBuilder sb = new StringBuilder(type);
        for (String a : args) sb.append('|').append(URLEncoder.encode(a, StandardCharsets.UTF_8));
        return sb.toString();
    }

    public static Message decode(String line) {
        String[] parts = line.split("\\|", -1);
        List<String> a = new ArrayList<>();
        for (int i = 1; i < parts.length; i++) a.add(URLDecoder.decode(parts[i], StandardCharsets.UTF_8));
        return new Message(parts[0], a);
    }
}
