package dev.blossom.aura.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class ConfigManager {
  private final Path directory;
  private final JsonConfigSerializer serializer = new JsonConfigSerializer();

  public record Session(RotationConfig config, int keyCode) {}

  public ConfigManager(Path directory) throws IOException {
    this.directory = directory;
    Files.createDirectories(directory);
  }

  private Path path(String name) {
    RotationConfig.validName(name);
    String file;
    try {
      file =
          HexFormat.of()
              .formatHex(
                  java.security.MessageDigest.getInstance("SHA-256")
                      .digest(name.getBytes(StandardCharsets.UTF_8)));
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new AssertionError(e);
    }
    return directory.resolve(file + ".json");
  }

  private void atomic(Path file, String text) throws IOException {
    Path temp = Files.createTempFile(directory, "write-", ".tmp");
    try {
      Files.writeString(temp, text, StandardCharsets.UTF_8);
      try {
        Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException e) {
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      Files.deleteIfExists(temp);
    }
  }

  public void save(String name, RotationConfig config) throws IOException {
    var copy = serializer.copy(config);
    copy.name = name;
    atomic(path(name), serializer.write(copy));
  }

  public RotationConfig load(String name) throws IOException {
    Path p = path(name);
    if (!Files.isRegularFile(p)) throw new IllegalArgumentException("Профиль не найден: " + name);
    return serializer.read(Files.readString(p));
  }

  /**
   * Exports a portable, plain JSON rotation configuration for importing into another client.
   * Exports are kept separate from local profiles and never overwrite a local profile.
   */
  public Path export(String name, RotationConfig config) throws IOException {
    RotationConfig.validName(name);
    RotationConfig copy = serializer.copy(config);
    copy.name = name;
    Path exportDirectory = directory.resolve("exports");
    Files.createDirectories(exportDirectory);
    String fileName = name.trim().replaceAll("[^A-Za-z0-9._ -]", "_")
        .replaceAll("[ .]+$", "");
    if (fileName.isBlank() || fileName.equals(".") || fileName.equals(".."))
      throw new IllegalArgumentException("Имя экспорта содержит недопустимые символы");
    if (fileName.length() > 80) fileName = fileName.substring(0, 80);
    Path destination = exportDirectory.resolve(fileName + ".json").normalize();
    if (!destination.getParent().equals(exportDirectory.normalize()))
      throw new IllegalArgumentException("Недопустимое имя файла экспорта");
    atomic(destination, serializer.write(copy));
    return destination;
  }

  public List<String> listExports() throws IOException {
    Path exportDirectory = directory.resolve("exports");
    if (!Files.isDirectory(exportDirectory)) return List.of();
    try (var stream = Files.list(exportDirectory)) {
      var names = new ArrayList<String>();
      for (Path path : stream.filter(p -> p.getFileName().toString().endsWith(".json")).toList()) {
        try {
          names.add(serializer.read(Files.readString(path)).name);
        } catch (IllegalArgumentException e) {
          throw new IOException("Повреждён экспорт " + path.getFileName() + ": " + e.getMessage(), e);
        }
      }
      names.sort(String.CASE_INSENSITIVE_ORDER);
      return List.copyOf(names);
    }
  }

  public void delete(String name) throws IOException {
    if (!Files.deleteIfExists(path(name)))
      throw new IllegalArgumentException("Профиль не найден: " + name);
  }

  public List<String> list() throws IOException {
    var names = new ArrayList<String>();
    try (var files = Files.list(directory)) {
      for (Path p :
          files
              .filter(
                  p ->
                      p.toString().endsWith(".json")
                          && !p.getFileName().toString().equals("settings.json"))
              .toList()) {
        try {
          names.add(serializer.read(Files.readString(p)).name);
        } catch (IllegalArgumentException e) {
          throw new IOException("Повреждён профиль " + p.getFileName() + ": " + e.getMessage(), e);
        }
      }
    }
    names.sort(String.CASE_INSENSITIVE_ORDER);
    return names;
  }

  public void saveSession(RotationConfig c, int key) throws IOException {
    var g = new com.google.gson.GsonBuilder().setPrettyPrinting().create();
    var o = new com.google.gson.JsonObject();
    o.addProperty("keyCode", key);
    o.add("config", com.google.gson.JsonParser.parseString(serializer.write(c)));
    atomic(directory.resolve("settings.json"), g.toJson(o));
  }

  public Session loadSession() throws IOException {
    Path p = directory.resolve("settings.json");
    if (!Files.exists(p)) return new Session(new RotationConfig(), 82);
    try {
      var o = com.google.gson.JsonParser.parseString(Files.readString(p)).getAsJsonObject();
      int key = o.get("keyCode").getAsInt();
      if (key < -1 || key > 348) throw new IllegalArgumentException("Неверный keyCode");
      return new Session(serializer.read(o.get("config").toString()), key);
    } catch (RuntimeException e) {
      throw new IllegalArgumentException("Повреждён settings.json: " + e.getMessage(), e);
    }
  }
}
