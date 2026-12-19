package dev.blossom.aura;

import static org.junit.jupiter.api.Assertions.*;

import dev.blossom.aura.commands.*;
import dev.blossom.aura.config.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

class CommandCompletionTest {
  @TempDir Path temp;
  final RotationConfig config = new RotationConfig();

  private CommandCompletion.Result suggest(String input) {
    return CommandCompletion.suggest(input, input.length(), config, List.of());
  }

  private List<String> texts(CommandCompletion.Result result) {
    return result.candidates().stream().map(CommandCompletion.Candidate::text).toList();
  }

  private String apply(String input, CommandCompletion.Result result, String candidate) {
    assertTrue(texts(result).contains(candidate), () -> texts(result).toString());
    return input.substring(0, result.start()) + candidate + input.substring(result.end());
  }

  @Test
  void dotListsEveryCommandWithoutDuplicatingPrefix() {
    var result = suggest(".");
    assertEquals(1, result.start());
    assertEquals(1, result.end());
    assertEquals(
        Set.of(
            "help",
            "aura",
            "gui",
            "bind",
            "save",
            "load",
            "delete",
            "list",
            "rotation",
            "yaw",
            "pitch",
            "multipoint",
            "range",
            "combat",
            "crit",
            "silent"),
        new HashSet<>(texts(result)));
    assertEquals(".aura", apply(".", result, "aura"));
    assertTrue(result.candidates().stream().allMatch(c -> !c.usage().isBlank()));
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = ';',
      ignoreLeadingAndTrailingWhitespace = false,
      value = {
        ".au;aura",
        ".AUR;aura",
        ".aura ;attack",
        ".aura attack ;on",
        ".aura attack o;off",
        ".combat ;weapon",
        ".combat weapon ;axe",
        ".crit ;autojump",
        ".crit ;smart",
        ".crit autojump ;off",
        ".silent ;on",
        ".rotation ;sinusoidal",
        ".rotation i;info",
        ".bind ;aura",
        ".bind aura ;left.alt",
        ".yaw ;maxStep",
        ".pitch ;reset",
        ".yaw speed ;10.0",
        ".pitch speed ;8.0",
        ".range ;6.0",
        ".combat cooldown ;0.9",
        ".multipoint ;horizontal",
        ".multipoint distribution ;uniform",
        ".multipoint selection ;nearest",
        ".multipoint preview ;false",
        ".multipoint seed ;42"
      })
  void contextualTokenSuggestions(String input, String expected) {
    assertTrue(texts(suggest(input)).contains(expected), input);
  }

  @ParameterizedTest
  @EnumSource(Algorithm.class)
  void activeModelParametersAndValuesFollowConfig(Algorithm algorithm) {
    config.algorithm = algorithm;
    for (String axis : List.of("yaw", "pitch")) {
      for (var entry : ModelSpec.parameters(algorithm).entrySet()) {
        String key = entry.getKey();
        assertTrue(texts(suggest("." + axis + " ")).contains(key));
        var result = suggest("." + axis + " " + key + " ");
        assertEquals(List.of(Double.toString(entry.getValue().defaultValue())), texts(result));
        assertTrue(result.usage().contains(key));
        assertTrue(result.usage().contains(".."));
      }
    }
    assertFalse(
        texts(suggest(".yaw ")).contains(algorithm == Algorithm.BEZIER ? "response" : "control1"));
  }

  @Test
  void profileNamesAreQuotedEscapedAndMatchDecodedPrefix() {
    var names = List.of("Smooth Rotation", "A \"quote\" \\ profile", "花 профиль");
    for (String name : names) {
      String input = ".load " + CommandLexer.quote(name).substring(0, 4);
      var result = CommandCompletion.suggest(input, input.length(), config, names);
      String completed = apply(input, result, CommandLexer.quote(name));
      assertEquals(List.of(".load", name), CommandLexer.parse(completed));
    }
    String input = ".delete \"A \\\"q";
    var result = CommandCompletion.suggest(input, input.length(), config, names);
    assertEquals(
        List.of(".delete", names.get(1)),
        CommandLexer.parse(apply(input, result, CommandLexer.quote(names.get(1)))));
  }

  @Test
  void replacesWholeTokenInMiddleAndPreservesSuffix() {
    String input = ".combat weaponn axe";
    var result = CommandCompletion.suggest(input, ".combat wea".length(), config, List.of());
    assertEquals(8, result.start());
    assertEquals(15, result.end());
    assertEquals(".combat weapon axe", apply(input, result, "weapon"));
    input = ".load \"花 профxxx\"";
    result =
        CommandCompletion.suggest(input, ".load \"花 про".length(), config, List.of("花 профиль"));
    assertEquals(".load \"花 профиль\"", apply(input, result, "\"花 профиль\""));
  }

  @Test
  void whitespaceAndCaseDoNotLoseReplacementOffsets() {
    String input = ".COMBAT   WEAPON \ta";
    var result = suggest(input);
    assertEquals(input.length() - 1, result.start());
    assertEquals(".COMBAT   WEAPON \taxe", apply(input, result, "axe"));
    assertEquals("range", texts(suggest(".combat\t")).get(1));
  }

  @Test
  void usageRemainsWithoutSuggestionsAndHighlightsArgumentsAndErrors() {
    var result = suggest(".combat range 2.35");
    assertTrue(result.candidates().isEmpty());
    assertTrue(result.usage().contains("0.1..6"));
    assertEquals(CommandCompletion.Color.ARGUMENT, result.highlights().getLast().color());
    result = suggest(".combat range 90");
    assertEquals(CommandCompletion.Color.ERROR, result.highlights().getLast().color());
    assertEquals(
        CommandCompletion.Color.ERROR, suggest(".unknown").highlights().getFirst().color());
    assertEquals(
        CommandCompletion.Color.ERROR, suggest(".silent on extra").highlights().getLast().color());
    assertEquals(
        CommandCompletion.Color.ERROR,
        suggest(".multipoint count 1.5").highlights().getLast().color());
  }

  @Test
  void incompleteOrInvalidInputNeverThrowsOrInventsCommands() {
    for (String input :
        List.of(
            ".",
            ".load \"",
            ".load \"abc\\",
            ".load \"a\\q",
            ".yaw bad ",
            ".yaw speed NaN",
            ".yaw speed -",
            ".silent invalid ",
            ".aura attack on ",
            ".unknown ",
            ".help extra",
            ".load \"x\" ")) assertDoesNotThrow(() -> suggest(input), input);
    assertTrue(suggest(".unknown ").candidates().isEmpty());
    assertTrue(suggest(".help ").candidates().isEmpty());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "/", "/give @p", "hello", "hello .a", " .a"})
  void vanillaCommandsAndNormalChatHaveNoLocalSuggestions(String input) {
    var result = suggest(input);
    assertTrue(result.candidates().isEmpty());
    assertTrue(result.highlights().isEmpty());
    assertEquals("", result.usage());
  }

  @Test
  void savedNamesRefreshAfterSaveAndDeleteAndLegacyCompleteUsesSameModel() throws Exception {
    var files = new ConfigManager(temp);
    var host = new CommandSystemTest.Host();
    var commands = new CommandSystem(host, files);
    assertTrue(commands.suggest(".load ", 6).candidates().isEmpty());
    commands.execute(".save \"My profile\"");
    assertEquals(List.of("\"My profile\""), texts(commands.suggest(".load ", 6)));
    assertEquals(List.of(".load \"My profile\""), commands.complete(".load M"));
    commands.execute(".delete \"My profile\"");
    assertTrue(commands.complete(".load ").isEmpty());
    commands.execute(".rotation bezier");
    assertTrue(texts(commands.suggest(".yaw ", 5)).contains("bend"));
    assertFalse(texts(commands.suggest(".yaw ", 5)).contains("response"));
  }

  @Test
  void exactLongSeedDoesNotRoundThroughDouble() {
    config.multipoint.seed = Long.MAX_VALUE;
    assertEquals(List.of(Long.toString(Long.MAX_VALUE)), texts(suggest(".multipoint seed ")));
    assertEquals(
        CommandCompletion.Color.ARGUMENT,
        suggest(".multipoint seed " + Long.MIN_VALUE).highlights().getLast().color());
    assertEquals(
        CommandCompletion.Color.ERROR,
        suggest(".multipoint seed 9223372036854775808").highlights().getLast().color());
  }

  @Test
  void parameterCaseMatchesExecutionWhileTabOffersCanonicalSpelling() {
    assertTrue(texts(suggest(".yaw RES")).contains("response"));
    assertTrue(suggest(".yaw RESPONSE ").candidates().isEmpty());
    assertEquals(
        CommandCompletion.Color.ERROR, suggest(".yaw RESPONSE ").highlights().getLast().color());
    assertFalse(suggest(".yaw response ").candidates().isEmpty());
    assertTrue(texts(suggest(".COMBAT WEAPON A")).contains("axe"));
  }

  @Test
  void suggestionsAreImmutableAndDoNotMutateConfiguration() {
    String before = new JsonConfigSerializer().write(config);
    var result = suggest(".yaw ");
    assertThrows(UnsupportedOperationException.class, () -> result.candidates().clear());
    assertThrows(UnsupportedOperationException.class, () -> result.highlights().clear());
    assertEquals(before, new JsonConfigSerializer().write(config));
  }
}
