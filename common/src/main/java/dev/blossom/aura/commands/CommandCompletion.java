package dev.blossom.aura.commands;

import dev.blossom.aura.config.*;
import dev.blossom.aura.multipoint.*;
import java.util.*;
import java.util.function.Predicate;

/**
 * Minecraft-free completion model. Offsets are UTF-16 indices in the original input, including '.'.
 * Replaces the whole token at the caret, not the rest of the line. Incomplete quotes are
 * intentional.
 */
public final class CommandCompletion {
  private CommandCompletion() {}

  public enum Color {
    LITERAL,
    ARGUMENT,
    ALTERNATE,
    ERROR
  }

  public record Span(int start, int end, Color color) {}

  public record Candidate(String text, String usage) {}

  public record Result(
      int start, int end, List<Candidate> candidates, String usage, List<Span> highlights) {
    public Result {
      candidates = List.copyOf(candidates);
      highlights = List.copyOf(highlights);
    }
  }

  public static Result suggest(
      String input, int cursor, RotationConfig config, Collection<String> profiles) {
    int caret = Math.max(0, Math.min(cursor, input.length()));
    if (!input.startsWith(".") || caret < 1)
      return new Result(caret, caret, List.of(), "", List.of());
    Node root = grammar(config, profiles);
    List<Token> before = tokens(input.substring(0, caret));
    Token active = before.get(before.size() - 1);
    Node parent = root;
    for (int i = 0; i < before.size() - 1 && parent != null; i++)
      parent = parent.next(before.get(i).value);
    int end = caret;
    for (Token token : tokens(input))
      if (token.start == active.start) {
        end = token.end;
        break;
      }
    List<Candidate> candidates = new ArrayList<>();
    String usage = parent == null ? "Неизвестный аргумент — .help" : parent.usage;
    if (parent != null) {
      String query = active.value.toLowerCase(Locale.ROOT);
      for (var entry : parent.children.entrySet())
        if (entry.getKey().toLowerCase(Locale.ROOT).startsWith(query))
          candidates.add(new Candidate(entry.getKey(), entry.getValue().usage));
      if (parent.argument != null) {
        for (String value : parent.argument.values)
          if (value.toLowerCase(Locale.ROOT).startsWith(query))
            candidates.add(
                new Candidate(
                    parent.argument.quoted ? CommandLexer.quote(value) : value,
                    parent.argument.usage));
        usage = parent.argument.usage;
      }
      Node exact =
          parent.children.entrySet().stream()
              .filter(entry -> entry.getKey().equalsIgnoreCase(active.value))
              .map(Map.Entry::getValue)
              .findFirst()
              .orElse(null);
      if (exact != null) usage = exact.usage;
    }
    candidates.sort(Comparator.comparing(Candidate::text, String.CASE_INSENSITIVE_ORDER));
    return new Result(active.start, end, candidates, usage, highlight(input, root));
  }

  private record Token(int start, int end, String value, boolean closed) {}

  /** Like CommandLexer, but tolerates unfinished quotes/escapes while editing. */
  private static List<Token> tokens(String input) {
    List<Token> out = new ArrayList<>();
    StringBuilder value = new StringBuilder();
    int start = 1;
    boolean quoted = false, escaped = false, started = false, valid = true;
    for (int i = 1; i < input.length(); i++) {
      char ch = input.charAt(i);
      if (!started && !Character.isWhitespace(ch)) {
        start = i;
        started = true;
      }
      if (escaped) {
        if (ch != '"' && ch != '\\') valid = false;
        value.append(ch);
        escaped = false;
      } else if (ch == '\\') {
        escaped = true;
      } else if (ch == '"') {
        quoted = !quoted;
      } else if (Character.isWhitespace(ch) && !quoted) {
        if (started) out.add(new Token(start, i, value.toString(), valid));
        started = false;
        value.setLength(0);
        valid = true;
        start = i + 1;
      } else value.append(ch);
    }
    out.add(
        new Token(
            started ? start : input.length(),
            input.length(),
            value.toString(),
            valid && !quoted && !escaped));
    return out;
  }

  private static List<Span> highlight(String input, Node root) {
    List<Span> spans = new ArrayList<>();
    Node parent = root;
    boolean failed = false;
    int argument = 0;
    for (Token token : tokens(input)) {
      if (token.start == token.end) continue;
      Node next = parent == null ? null : parent.next(token.value);
      boolean partial =
          token.end == input.length()
              && parent != null
              && parent.children.keySet().stream()
                  .anyMatch(
                      k ->
                          k.toLowerCase(Locale.ROOT)
                              .startsWith(token.value.toLowerCase(Locale.ROOT)));
      boolean valid = !failed && (next != null || partial);
      Color color = Color.LITERAL;
      if (!valid) color = Color.ERROR;
      else if (parent != null && next == parent.argument)
        color = argument++ % 2 == 0 ? Color.ARGUMENT : Color.ALTERNATE;
      // An unfinished string can still have profile suggestions, but is not executable yet.
      if (!token.closed && !partial) color = Color.ERROR;
      spans.add(new Span(token.start, token.end, color));
      failed |= !valid;
      parent = next;
    }
    return spans;
  }

  private static final class Node {
    final String usage;
    final Map<String, Node> children = new LinkedHashMap<>();
    Node argument;
    List<String> values = List.of();
    Predicate<String> valid = s -> true;
    boolean quoted;
    boolean caseSensitive;

    Node(String usage) {
      this.usage = usage;
    }

    Node literal(String word, String hint) {
      Node child = new Node(hint);
      children.put(word, child);
      return child;
    }

    Node next(String value) {
      Node literal =
          children.entrySet().stream()
              .filter(
                  e ->
                      e.getValue().caseSensitive
                          ? e.getKey().equals(value)
                          : e.getKey().equalsIgnoreCase(value))
              .map(Map.Entry::getValue)
              .findFirst()
              .orElse(null);
      return literal != null
          ? literal
          : argument != null && argument.valid.test(value) ? argument : null;
    }

    void choices(String hint, Collection<String> options) {
      argument = new Node(hint);
      argument.values = List.copyOf(options);
      argument.valid = s -> options.stream().anyMatch(v -> v.equalsIgnoreCase(s));
    }

    void number(String hint, double current, double min, double max, boolean integer) {
      argument = new Node(hint);
      argument.values = List.of(integer ? Long.toString((long) current) : Double.toString(current));
      argument.valid =
          s -> {
            try {
              double value = integer ? Long.parseLong(s) : Double.parseDouble(s);
              return Double.isFinite(value) && value >= min && value <= max;
            } catch (NumberFormatException e) {
              return false;
            }
          };
    }
  }

  private static List<String> names(Enum<?>[] values) {
    return Arrays.stream(values).map(v -> v.name().toLowerCase(Locale.ROOT)).toList();
  }

  private static void onOff(Node node, String usage) {
    node.choices(usage, List.of("on", "off"));
  }

  private static Node grammar(RotationConfig c, Collection<String> profiles) {
    Node root = new Node(".<команда> — .help");
    root.literal("help", ".help");
    root.literal("gui", ".gui");
    root.literal("list", ".list");
    onOff(
        root.literal("aura", ".aura [attack on|off]").literal("attack", ".aura attack <on|off>"),
        ".aura attack <on|off>");
    onOff(root.literal("silent", ".silent <on|off>"), ".silent <on|off>");
    Node crit = root.literal("crit", ".crit <off|only|smart|autojump>");
    for (String mode : names(CriticalMode.values())) crit.literal(mode, ".crit " + mode);
    onOff(crit.literal("autojump", ".crit autojump <on|off>"), ".crit autojump <on|off>");
    Node rotation =
        root.literal("rotation", ".rotation <smooth|adaptive|sinusoidal|bezier|hybrid|info>");
    rotation.choices(rotation.usage, names(Algorithm.values()));
    rotation.literal("info", ".rotation info");
    root.literal("range", ".range <число 1..64>")
        .number(".range <число 1..64>", c.range, 1, 64, false);
    Node combat = root.literal("combat", ".combat <range|cooldown|tolerance|weapon> <значение>");
    combat
        .literal("range", ".combat range <число 0.1..6>")
        .number(".combat range <число 0.1..6>", c.attackRange, .1, 6, false);
    combat
        .literal("cooldown", ".combat cooldown <число 0..1>")
        .number(".combat cooldown <число 0..1>", c.cooldownThreshold, 0, 1, false);
    combat
        .literal("tolerance", ".combat tolerance <градусы 0.1..45>")
        .number(".combat tolerance <градусы 0.1..45>", c.aimTolerance, .1, 45, false);
    combat
        .literal("weapon", ".combat weapon <any|sword|axe|mace>")
        .choices(".combat weapon <any|sword|axe|mace>", names(WeaponFilter.values()));
    Node bind =
        root.literal("bind", ".bind aura [show|KEY]").literal("aura", ".bind aura [show|KEY]");
    bind.choices(
        ".bind aura <клавиша GLFW: g, f6, left.alt; unknown = снять>",
        List.of("show", "r", "g", "f6", "left.alt", "space", "unknown"));
    bind.argument.valid = s -> !s.isBlank();
    for (String command : List.of("save", "load", "delete", "export")) {
      String usage = "." + command + " <\"имя профиля\">";
      Node node = root.literal(command, usage);
      node.argument = new Node(usage);
      node.argument.values = List.copyOf(profiles);
      node.argument.quoted = true;
      node.argument.valid =
          s -> {
            try {
              RotationConfig.validName(s);
              return true;
            } catch (IllegalArgumentException e) {
              return false;
            }
          };
    }
    for (String axisName : List.of("yaw", "pitch")) {
      String prefix = "." + axisName + " ";
      Node axis =
          root.literal(axisName, "." + axisName + " [параметр <число>|reset] — " + c.algorithm);
      AxisSettings settings = axisName.equals("yaw") ? c.active().yaw : c.active().pitch;
      axis.literal("reset", prefix + "reset");
      axisNumber(axis, prefix, "speed", settings.speed, .001, 360);
      axisNumber(axis, prefix, "smooth", settings.smoothFactor, 0, 1);
      axisNumber(axis, prefix, "smoothFactor", settings.smoothFactor, 0, 1);
      axisNumber(axis, prefix, "factor", settings.factor, .001, 20);
      axisNumber(axis, prefix, "maxStep", settings.maxStep, .001, 180);
      ModelSpec.parameters(c.algorithm)
          .forEach(
              (key, spec) ->
                  axisNumber(axis, prefix, key, settings.get(key), spec.min(), spec.max()));
    }
    Node mp = root.literal("multipoint", ".multipoint [параметр <значение>]");
    var m = c.multipoint;
    mpNumber(mp, "count", m.count, 1, 512, true);
    mpNumber(mp, "horizontal", m.horizontal, 1, 32, true);
    mpNumber(mp, "vertical", m.vertical, 1, 32, true);
    mpNumber(mp, "interval", m.regenerationInterval, 1, 1200, true);
    mpNumber(mp, "bias", m.bias, .1, 10, false);
    String seedUsage = ".multipoint seed <целое signed long>";
    Node seed = mp.literal("seed", seedUsage);
    seed.number(seedUsage, m.seed, Long.MIN_VALUE, Long.MAX_VALUE, true);
    seed.argument.values = List.of(Long.toString(m.seed));
    mp.literal("distribution", ".multipoint distribution <grid|uniform|custom>")
        .choices(
            ".multipoint distribution <grid|uniform|custom>", names(PointDistribution.values()));
    mp.literal("selection", ".multipoint selection <angle|nearest|cycle>")
        .choices(".multipoint selection <angle|nearest|cycle>", names(PointSelection.values()));
    mp.literal("preview", ".multipoint preview <true|false>")
        .choices(".multipoint preview <true|false>", List.of("true", "false"));
    return root;
  }

  private static void axisNumber(
      Node axis, String prefix, String key, double value, double min, double max) {
    String usage = prefix + key + " <число " + min + ".." + max + ">";
    Node parameter = axis.literal(key, usage);
    // AxisSettings.set (unlike commands/enums/reset) requires the canonical parameter spelling.
    parameter.caseSensitive = true;
    parameter.number(usage, value, min, max, false);
  }

  private static void mpNumber(
      Node mp, String key, double value, double min, double max, boolean integer) {
    String usage =
        ".multipoint " + key + " <" + (integer ? "целое " : "число ") + min + ".." + max + ">";
    mp.literal(key, usage).number(usage, value, min, max, integer);
  }
}
