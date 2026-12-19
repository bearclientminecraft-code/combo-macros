package dev.blossom.aura;

import static org.junit.jupiter.api.Assertions.*;

import dev.blossom.aura.commands.*;
import dev.blossom.aura.config.*;
import java.nio.file.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

class CommandSystemTest {
  @TempDir Path temp;

  static class Host implements CommandSystem.Host {
    RotationConfig c = new RotationConfig();
    String last = "";
    boolean on, gui, capture;
    String key = "r";

    public RotationConfig config() {
      return c;
    }

    public void apply(RotationConfig c) {
      this.c = c;
    }

    public void message(String text) {
      last = text;
    }

    public void toggle() {
      on = !on;
    }

    public void openGui() {
      gui = true;
    }

    public void captureBind() {
      capture = true;
    }

    public String binding() {
      return key;
    }

    public void bind(String name) {
      key = name;
    }

    public void persist() {}
  }

  @Test
  void commandsWorkAndPersist() throws Exception {
    var h = new Host();
    var f = new ConfigManager(temp);
    var c = new CommandSystem(h, f);
    c.execute(".yaw speed 12");
    assertEquals(12, h.c.active().yaw.speed);
    c.execute(".pitch smooth 0.3");
    assertEquals(.3, h.c.active().pitch.smoothFactor);
    c.execute(".rotation bezier");
    assertEquals(Algorithm.BEZIER, h.c.algorithm);
    c.execute(".yaw bend 25");
    assertEquals(25, h.c.active().yaw.get("bend"));
    c.execute(".multipoint count 27");
    assertEquals(27, h.c.multipoint.count);
    c.execute(".multipoint interval 17");
    assertEquals(17, h.c.multipoint.regenerationInterval);
    c.execute(".multipoint distribution custom");
    assertEquals("CUSTOM", h.c.multipoint.distribution.name());
    c.execute(".save \"My profile\"");
    c.execute(".rotation smooth");
    c.execute(".load \"My profile\"");
    assertEquals(Algorithm.BEZIER, h.c.algorithm);
    assertEquals(27, h.c.multipoint.count);
    c.execute(".list");
    assertTrue(h.last.contains("My profile"));
    c.execute(".export \"Rotation for client\"");
    Path exported = temp.resolve("exports").resolve("Rotation for client.json");
    assertTrue(Files.isRegularFile(exported));
    RotationConfig imported = new JsonConfigSerializer().read(Files.readString(exported));
    assertEquals("Rotation for client", imported.name);
    assertEquals(Algorithm.BEZIER, imported.algorithm);
    assertEquals(27, imported.multipoint.count);
    assertEquals(java.util.List.of(".export \"Rotation for client\""), c.complete(".export Rotation"));
    assertEquals(java.util.List.of(".load \"My profile\""), c.complete(".load "));
    assertTrue(c.complete(".multipoint distribution g").contains(".multipoint distribution grid"));
    c.execute(".delete \"My profile\"");
    assertTrue(f.list().isEmpty());
    c.execute(".aura");
    assertTrue(h.on);
    c.execute(".gui");
    assertTrue(h.gui);
    c.execute(".bind aura");
    assertTrue(h.capture);
    c.execute(".bind aura g");
    assertEquals("g", h.key);
  }

  @Test
  void invalidCommandsDoNotMutate() throws Exception {
    var h = new Host();
    var c = new CommandSystem(h, new ConfigManager(temp));
    String before = new JsonConfigSerializer().write(h.c);
    for (String bad :
        java.util.List.of(
            ".yaw speed -1",
            ".pitch factor NaN",
            ".multipoint count 1.5",
            ".multipoint preview yes",
            ".rotation missing",
            ".save",
            ".export",
            ".load missing",
            ".delete missing",
            ".unknown",
            ".bind xyz",
            ".yaw response",
            ".range 200")) {
      c.execute(bad);
      assertTrue(h.last.startsWith("Ошибка:"), bad);
      assertEquals(before, new JsonConfigSerializer().write(h.c), bad);
    }
  }

  @Test
  void helpAndReset() throws Exception {
    var h = new Host();
    var c = new CommandSystem(h, new ConfigManager(temp));
    c.execute(".yaw speed 20");
    c.execute(".yaw reset");
    assertEquals(10, h.c.active().yaw.speed);
    c.execute(".help");
    assertTrue(h.last.contains(".multipoint"));
    assertFalse(c.complete(".ya").isEmpty());
  }

  @Test
  void partialProfileCompletionAddsQuotes() throws Exception {
    var h = new Host();
    var f = new ConfigManager(temp);
    f.save("Smooth Rotation", h.c);
    var c = new CommandSystem(h, f);
    assertEquals(java.util.List.of(".load \"Smooth Rotation\""), c.complete(".load Smo"));
  }
}
