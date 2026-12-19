package dev.blossom.aura.client;

import dev.blossom.aura.commands.*;
import dev.blossom.aura.config.*;
import dev.blossom.aura.gui.*;
import java.io.IOException;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class BlossomAura implements ClientModInitializer, CommandSystem.Host {
  public static BlossomAura INSTANCE;
  private RotationConfig config = new RotationConfig();
  private ConfigManager files;
  private CommandSystem commands;
  public final AuraModule aura = new AuraModule();
  public KeyBinding toggleKey, guiKey;
  private Runnable pending;
  private String startupError;

  public RotationConfig config() {
    return config;
  }

  public ConfigManager files() {
    return files;
  }

  public CommandSystem commands() {
    return commands;
  }

  @Override
  public void onInitializeClient() {
    INSTANCE = this;
    var mc = MinecraftClient.getInstance();
    int key = GLFW.GLFW_KEY_R;
    try {
      files = new ConfigManager(mc.runDirectory.toPath().resolve("BlossomAura"));
      try {
        var session = files.loadSession();
        config = session.config();
        key = session.keyCode();
      } catch (Exception e) {
        startupError = e.getMessage();
      }
    } catch (IOException e) {
      throw new IllegalStateException("Не удаётся открыть BlossomAura", e);
    }
    var category = KeyBinding.Category.create(Identifier.of("blossomaura", "laboratory"));
    toggleKey =
        KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.blossomaura.toggle", InputUtil.Type.KEYSYM, key, category));
    guiKey =
        KeyBindingHelper.registerKeyBinding(
            new KeyBinding(
                "key.blossomaura.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
    commands = new CommandSystem(this, files);
    ClientSendMessageEvents.ALLOW_CHAT.register(
        text -> {
          if (!text.startsWith(".")) return true;
          commands.execute(text);
          return false;
        });
    ClientTickEvents.END_CLIENT_TICK.register(
        client -> {
          if (startupError != null && client.player != null) {
            message(
                startupError
                    + "; используются значения по умолчанию. Исходный файл не изменён до"
                    + " сохранения.");
            startupError = null;
          }
          while (toggleKey.wasPressed()) if (client.currentScreen == null) toggle();
          while (guiKey.wasPressed()) if (client.currentScreen == null) openGui();
          if (pending != null) {
            var p = pending;
            pending = null;
            p.run();
          }
          // Rotation and combat run inside sendMovementPackets, after physics and before
          // networking.
        });
    ClientLifecycleEvents.CLIENT_STOPPING.register(client -> persist());
    HudElementRegistry.addLast(
        Identifier.of("blossomaura", "telemetry"), (draw, tick) -> AuraRenderer.hud(draw, this));
    WorldRenderEvents.AFTER_ENTITIES.register(context -> AuraRenderer.world(context, this));
  }

  public void apply(RotationConfig c) {
    c.validate();
    config = c;
    aura.reset();
  }

  public void message(String text) {
    var mc = MinecraftClient.getInstance();
    if (mc.player != null)
      mc.inGameHud.getChatHud().addMessage(Text.literal("[BlossomAura] " + text));
  }

  public void toggle() {
    if (aura.enabled) {
      aura.disable();
    } else {
      aura.enabled = true;
      aura.reset();
    }
    message(
        aura.enabled
            ? "Aura включена; атаки: " + (config.attackEnabled ? "ON" : "OFF")
            : "Aura выключена; плавный возврат камеры");
  }

  public void openGui() {
    pending = () -> MinecraftClient.getInstance().setScreen(new BlossomAuraScreen(this));
  }

  public void captureBind() {
    pending = () -> MinecraftClient.getInstance().setScreen(new BindScreen(this));
  }

  public String binding() {
    return "Aura: " + toggleKey.getBoundKeyLocalizedText().getString();
  }

  public void setKey(int key) {
    toggleKey.setBoundKey(InputUtil.Type.KEYSYM.createFromCode(key));
    KeyBinding.updateKeysByCode();
    MinecraftClient.getInstance().options.write();
    persist();
    message(binding());
  }

  public void bind(String name) {
    String id = name.toLowerCase(java.util.Locale.ROOT);
    if (!id.startsWith("key.keyboard.")) id = "key.keyboard." + id;
    var k = InputUtil.fromTranslationKey(id);
    if (k.getCode() < -1 || k.getCode() > GLFW.GLFW_KEY_LAST)
      throw new IllegalArgumentException("Неизвестная клавиша: " + name);
    setKey(k.getCode());
  }

  public void persist() {
    try {
      files.saveSession(
          config, InputUtil.fromTranslationKey(toggleKey.getBoundKeyTranslationKey()).getCode());
    } catch (Exception e) {
      message("Не удалось сохранить: " + e.getMessage());
    }
  }
}
