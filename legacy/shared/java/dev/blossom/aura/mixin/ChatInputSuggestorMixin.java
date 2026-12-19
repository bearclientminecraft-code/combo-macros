package dev.blossom.aura.mixin;

import dev.blossom.aura.compat.LegacyText;
import dev.blossom.aura.compat.LegacyUi;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import dev.blossom.aura.client.BlossomAura;
import dev.blossom.aura.commands.CommandCompletion;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.screen.*;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.command.CommandSource;
import net.minecraft.text.*;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

/** Supplies local results; vanilla owns the popup, narration, mouse, arrows and Tab cycling. */
@Mixin(ChatInputSuggestor.class)
public abstract class ChatInputSuggestorMixin {
  @Shadow @Final private MinecraftClient client;
  @Shadow @Final private Screen owner;
  @Shadow @Final private TextFieldWidget textField;
  @Shadow @Final private TextRenderer textRenderer;
  @Shadow @Final private List<OrderedText> messages;
  @Shadow @Final private int maxSuggestionSize;
  @Shadow private ParseResults<CommandSource> parse;
  @Shadow private CompletableFuture<Suggestions> pendingSuggestions;
  @Shadow private ChatInputSuggestor.SuggestionWindow window;
  @Shadow private boolean windowActive;
  @Shadow private boolean completingSuggestions;
  @Shadow private int x;
  @Shadow private int width;

  @Shadow
  public abstract void show(boolean narrateFirstSuggestion);

  @Unique private CommandCompletion.Result blossomResult;

  @Unique
  private boolean blossomLocal() {
    return owner instanceof ChatScreen
        && textField.getText().startsWith(".")
        && BlossomAura.INSTANCE != null
        && BlossomAura.INSTANCE.commands() != null;
  }

  @Inject(method = "refresh()V", at = @At("HEAD"), cancellable = true)
  private void blossomRefresh(CallbackInfo ci) {
    if (!blossomLocal()) {
      blossomResult = null;
      return;
    }
    ci.cancel();
    // Never send '.' to the server dispatcher, and never reuse an earlier slash parse.
    parse = null;
    blossomResult =
        BlossomAura.INSTANCE.commands().suggest(textField.getText(), textField.getCursor());
    messages.clear();
    String hint = textRenderer.trimToWidth(blossomResult.usage(), Math.max(1, owner.width - 8));
    OrderedText usage = blossomUsage(hint);
    messages.add(usage);
    x = LegacyUi.x(textField);
    width = textRenderer.getWidth(usage);
    // Vanilla setText calls refresh during acceptance. Keep the original window/results so
    // repeated Tab / Shift+Tab cycles the same list rather than collapsing to one match.
    if (completingSuggestions) return;
    textField.setSuggestion(null);
    window = null;
    StringRange range = StringRange.between(blossomResult.start(), blossomResult.end());
    List<Suggestion> options =
        blossomResult.candidates().stream()
            .map(
                candidate ->
                    new Suggestion(range, candidate.text(), LegacyText.of(candidate.usage())))
            .toList();
    pendingSuggestions = CompletableFuture.completedFuture(new Suggestions(range, options));
    if (windowActive && client.options.getAutoSuggestions().getValue()) show(false);
  }

  // A server completion future from a previous '/' input can finish after the prefix changes.
  @Inject(method = "showCommandSuggestions()V", at = @At("HEAD"), cancellable = true)
  private void blossomIgnoreStaleServerCompletion(CallbackInfo ci) {
    if (blossomLocal()) ci.cancel();
  }

  @Inject(
      method = "provideRenderText(Ljava/lang/String;I)Lnet/minecraft/text/OrderedText;",
      at = @At("HEAD"),
      cancellable = true)
  private void blossomHighlight(
      String original, int firstCharacterIndex, CallbackInfoReturnable<OrderedText> cir) {
    if (!blossomLocal() || blossomResult == null) return;
    List<OrderedText> parts = new ArrayList<>();
    int position = 0;
    for (CommandCompletion.Span span : blossomResult.highlights()) {
      int start = Math.max(0, Math.min(span.start() - firstCharacterIndex, original.length()));
      int end = Math.max(0, Math.min(span.end() - firstCharacterIndex, original.length()));
      if (end <= start) continue;
      parts.add(
          OrderedText.styledForwardsVisitedString(
              original.substring(position, start), Style.EMPTY.withColor(Formatting.GRAY)));
      Formatting color =
          switch (span.color()) {
            case LITERAL -> Formatting.GRAY;
            case ARGUMENT -> Formatting.AQUA;
            case ALTERNATE -> Formatting.YELLOW;
            case ERROR -> Formatting.RED;
          };
      parts.add(
          OrderedText.styledForwardsVisitedString(
              original.substring(start, end), Style.EMPTY.withColor(color)));
      position = end;
    }
    parts.add(
        OrderedText.styledForwardsVisitedString(
            original.substring(position), Style.EMPTY.withColor(Formatting.GRAY)));
    cir.setReturnValue(OrderedText.concat(parts));
  }

  /** Vanilla hides messages while a popup is open; keep one contextual usage line above it. */
  @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;II)V", at = @At("TAIL"))
  private void blossomRenderUsage(MatrixStack context, int mouseX, int mouseY, CallbackInfo ci) {
    if (!blossomLocal() || blossomResult == null || window == null || pendingSuggestions == null)
      return;
    int rows = Math.min(maxSuggestionSize, pendingSuggestions.join().getList().size());
    int y = owner.height - 28 - rows * 12;
    if (y < 0 || messages.isEmpty()) return;
    context.push();
    context.translate(0, 0, 400);
    net.minecraft.client.gui.DrawableHelper.fill(context, x - 1, y, x + width + 1, y + 12, 0xD0000000);
    textRenderer.drawWithShadow(context, messages.get(0), (float) x, (float) (y + 2), -1);
    context.pop();
  }

  @Unique
  private static OrderedText blossomUsage(String usage) {
    List<OrderedText> parts = new ArrayList<>();
    boolean argument = false;
    for (int i = 0; i < usage.length(); i++) {
      char ch = usage.charAt(i);
      if (ch == '<') argument = true;
      parts.add(
          OrderedText.styledForwardsVisitedString(
              String.valueOf(ch),
              Style.EMPTY.withColor(argument ? Formatting.AQUA : Formatting.GRAY)));
      if (ch == '>') argument = false;
    }
    return OrderedText.concat(parts);
  }
}
