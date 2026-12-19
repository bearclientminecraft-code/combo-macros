package dev.blossom.aura.commands;

import java.util.*;

public final class CommandLexer {
  public static List<String> parse(String text) {
    var out = new ArrayList<String>();
    var word = new StringBuilder();
    boolean quoted = false, escaped = false, started = false;
    for (char ch : text.toCharArray()) {
      if (escaped) {
        if (ch != '"' && ch != '\\')
          throw new IllegalArgumentException(
              "Допустимы только экранирования кавычек и обратной косой черты");
        word.append(ch);
        escaped = false;
        started = true;
      } else if (ch == '\\') {
        escaped = true;
        started = true;
      } else if (ch == '"') {
        quoted = !quoted;
        started = true;
      } else if (Character.isWhitespace(ch) && !quoted) {
        if (started) {
          out.add(word.toString());
          word.setLength(0);
          started = false;
        }
      } else {
        word.append(ch);
        started = true;
      }
    }
    if (escaped || quoted) throw new IllegalArgumentException("Закройте кавычки/экранирование");
    if (started) out.add(word.toString());
    return out;
  }

  public static String quote(String name) {
    return "\"" + name.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
  }
}
