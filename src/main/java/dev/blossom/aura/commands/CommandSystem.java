package dev.blossom.aura.commands;

import dev.blossom.aura.config.*;
import dev.blossom.aura.multipoint.*;
import java.io.IOException;
import java.util.*;

public final class CommandSystem {
  public interface Host {
    RotationConfig config();

    void apply(RotationConfig config);

    void message(String text);

    void toggle();

    void openGui();

    void captureBind();

    String binding();

    void bind(String name);

    void persist();
  }

  private final Host host;
  private final ConfigManager files;
  private final JsonConfigSerializer json = new JsonConfigSerializer();

  public CommandSystem(Host host, ConfigManager files) {
    this.host = host;
    this.files = files;
  }

  public static final String HELP =
      ".aura | .gui | .bind aura [show|KEY] | .save/.load/.delete/.export \"name\" | .list | .rotation"
          + " TYPE|info | .yaw/.pitch [speed|smooth|factor|maxStep|MODEL_PARAM value|reset] |"
          + " .multipoint"
          + " count|horizontal|vertical|interval|distribution|selection|preview|bias|seed value |"
          + " .range 1..64 | .aura attack on|off | .combat range|cooldown|tolerance|weapon value"
          + " | .crit off|only|smart | .crit autojump on|off | .silent on|off | .help";

  public void execute(String input) {
    try {
      List<String> a = CommandLexer.parse(input);
      if (a.isEmpty()) return;
      String cmd = a.getFirst().toLowerCase(Locale.ROOT);
      var c = json.copy(host.config());
      switch (cmd) {
        case ".help" -> {
          arity(a, 1);
          host.message(HELP);
          return;
        }
        case ".aura" -> {
          if (a.size() == 1) {
            host.toggle();
            return;
          }
          arity(a, 3);
          if (!a.get(1).equalsIgnoreCase("attack"))
            throw new IllegalArgumentException(".aura attack on|off");
          c.attackEnabled = onOff(a.get(2));
        }
        case ".gui" -> {
          arity(a, 1);
          host.openGui();
          return;
        }
        case ".bind" -> {
          if (a.size() < 2 || a.size() > 3 || !a.get(1).equalsIgnoreCase("aura"))
            throw new IllegalArgumentException(".bind aura [show|KEY]");
          if (a.size() == 2) host.captureBind();
          else if (a.get(2).equalsIgnoreCase("show")) host.message(host.binding());
          else host.bind(a.get(2));
          return;
        }
        case ".save" -> {
          arity(a, 2);
          files.save(a.get(1), c);
          host.message("Сохранено: " + a.get(1));
          return;
        }
        case ".load" -> {
          arity(a, 2);
          c = files.load(a.get(1));
        }
        case ".export" -> {
          arity(a, 2);
          var destination = files.export(a.get(1), c);
          host.message("Экспортировано: " + destination.toAbsolutePath());
          return;
        }
        case ".delete" -> {
          arity(a, 2);
          files.delete(a.get(1));
          host.message("Удалено: " + a.get(1));
          return;
        }
        case ".list" -> {
          arity(a, 1);
          var names = files.list();
          host.message(names.isEmpty() ? "Профилей пока нет" : String.join(", ", names));
          return;
        }
        case ".rotation" -> {
          arity(a, 2);
          if (a.get(1).equalsIgnoreCase("info")) {
            host.message(json.write(c));
            return;
          }
          c.algorithm = enumValue(Algorithm.class, a.get(1));
        }
        case ".yaw", ".pitch" -> {
          boolean pitch = cmd.equals(".pitch");
          var axis = pitch ? c.active().pitch : c.active().yaw;
          if (a.size() == 1) {
            host.message(
                (pitch ? "Pitch" : "Yaw")
                    + ": speed="
                    + axis.speed
                    + ", smooth="
                    + axis.smoothFactor
                    + ", factor="
                    + axis.factor
                    + ", maxStep="
                    + axis.maxStep
                    + ", "
                    + axis.parameters);
            return;
          }
          if (a.size() == 2 && a.get(1).equalsIgnoreCase("reset")) {
            if (pitch) c.active().pitch = AxisSettings.defaults(c.algorithm, true);
            else c.active().yaw = AxisSettings.defaults(c.algorithm, false);
          } else {
            arity(a, 3);
            axis.set(a.get(1), number(a.get(2)), c.algorithm);
          }
        }
        case ".multipoint" -> {
          var m = c.multipoint;
          if (a.size() == 1) {
            host.message(
                "MultiPoint: count="
                    + m.count
                    + ", horizontal="
                    + m.horizontal
                    + ", vertical="
                    + m.vertical
                    + ", interval="
                    + m.regenerationInterval
                    + ", "
                    + m.distribution
                    + ", "
                    + m.selection
                    + ", preview="
                    + m.preview
                    + ", bias="
                    + m.bias
                    + ", seed="
                    + m.seed);
            return;
          }
          arity(a, 3);
          String value = a.get(2);
          switch (a.get(1).toLowerCase(Locale.ROOT)) {
            case "count" -> m.count = integer(value);
            case "horizontal" -> m.horizontal = integer(value);
            case "vertical" -> m.vertical = integer(value);
            case "interval" -> m.regenerationInterval = integer(value);
            case "distribution" -> m.distribution = enumValue(PointDistribution.class, value);
            case "selection" -> m.selection = enumValue(PointSelection.class, value);
            case "preview" -> {
              if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false"))
                throw new IllegalArgumentException("preview: true|false");
              m.preview = Boolean.parseBoolean(value);
            }
            case "bias" -> m.bias = number(value);
            case "seed" -> m.seed = Long.parseLong(value);
            default -> throw new IllegalArgumentException("Неизвестный параметр MultiPoint");
          }
        }
        case ".combat" -> {
          arity(a, 3);
          switch (a.get(1).toLowerCase(Locale.ROOT)) {
            case "range" -> c.attackRange = number(a.get(2));
            case "cooldown" -> c.cooldownThreshold = number(a.get(2));
            case "tolerance" -> c.aimTolerance = number(a.get(2));
            case "weapon" -> c.weaponFilter = enumValue(WeaponFilter.class, a.get(2));
            default ->
                throw new IllegalArgumentException(".combat range|cooldown|tolerance|weapon value");
          }
        }
        case ".crit" -> {
          if (a.size() == 3 && a.get(1).equalsIgnoreCase("autojump")) c.autoJump = onOff(a.get(2));
          else {
            arity(a, 2);
            c.criticalMode = enumValue(CriticalMode.class, a.get(1));
          }
        }
        case ".silent" -> {
          arity(a, 2);
          c.silentAim = onOff(a.get(1));
        }
        case ".range" -> {
          arity(a, 2);
          c.range = number(a.get(1));
        }
        default -> throw new IllegalArgumentException("Неизвестная команда. .help");
      }
      c.validate();
      host.apply(c);
      host.persist();
      host.message("Применено: " + c.algorithm);
    } catch (IOException | IllegalArgumentException e) {
      host.message("Ошибка: " + e.getMessage());
    }
  }

  private static void arity(List<String> a, int size) {
    if (a.size() != size) throw new IllegalArgumentException("Неверное число аргументов. .help");
  }

  public static boolean onOff(String s) {
    if (s.equalsIgnoreCase("on")) return true;
    if (s.equalsIgnoreCase("off")) return false;
    throw new IllegalArgumentException("on|off");
  }

  public static double number(String s) {
    try {
      double x = Double.parseDouble(s);
      if (!Double.isFinite(x)) throw new NumberFormatException();
      return x;
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("Ожидалось конечное число: " + s);
    }
  }

  public static int integer(String s) {
    try {
      return Integer.parseInt(s);
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("Ожидалось целое: " + s);
    }
  }

  private static <E extends Enum<E>> E enumValue(Class<E> type, String value) {
    try {
      return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("Режим: " + Arrays.toString(type.getEnumConstants()));
    }
  }

  /** Cursor-aware popup data; the core never imports game or Brigadier classes. */
  public CommandCompletion.Result suggest(String input, int cursor) {
    List<String> profiles = List.of();
    if (input.matches("(?is)^\\.(save|load|delete|export)\\s.*")) {
      try {
        profiles = input.matches("(?is)^\\.export\\s.*") ? files.listExports() : files.list();
      } catch (IOException ignored) {
        // A missing/unreadable directory must not break chat; execution reports I/O errors.
      }
    }
    return CommandCompletion.suggest(input, cursor, host.config(), profiles);
  }

  /** Compatibility helper for callers that want fully completed lines. */
  public List<String> complete(String input) {
    var result = suggest(input, input.length());
    return result.candidates().stream()
        .map(
            candidate ->
                input.substring(0, result.start())
                    + candidate.text()
                    + input.substring(result.end()))
        .toList();
  }
}
