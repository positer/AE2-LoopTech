package com.example.ae2lightoptimizer.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

final class FactoryMessagesContractTest {
    @Test
    void newlyLocalizedFactoryErrorsExistInBothLanguages() throws Exception {
        String zh = Files.readString(Path.of("src/main/resources/assets/ae2lpt/lang/zh_cn.json"));
        String en = Files.readString(Path.of("src/main/resources/assets/ae2lpt/lang/en_us.json"));
        for (String key : List.of(
                "gui.ae2lpt.factory.error.channel_nest",
                "gui.ae2lpt.factory.error.unknown_face_empty",
                "gui.ae2lpt.factory.error.interact_syntax",
                "gui.ae2lpt.factory.error.invalid_held_key",
                "gui.ae2lpt.factory.error.item_tag_format",
                "gui.ae2lpt.factory.error.parameter_empty_recipe",
                "gui.ae2lpt.factory.error.parameter_unbound",
                "gui.ae2lpt.factory.error.parameter_no_materials",
                "gui.ae2lpt.factory.error.using_syntax",
                "gui.ae2lpt.factory.error.invalid_tag_expr",
                "gui.ae2lpt.factory.error.missing_tag",
                "gui.ae2lpt.factory.error.invalid_saved_tag",
                "gui.ae2lpt.factory.error.sfm_quoted_amp",
                "gui.ae2lpt.factory.error.sfm_single_dest")) {
            assertTrue(zh.contains("\"" + key + "\""), "Missing zh_cn key: " + key);
            assertTrue(en.contains("\"" + key + "\""), "Missing en_us key: " + key);
        }
        String messages = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/client/FactoryMessages.java"));
        assertTrue(messages.contains("channel cannot nest"));
        assertTrue(messages.contains("Unknown face: <empty>"));
        assertTrue(messages.contains("SFM quoted labels cannot contain &: "));
        assertTrue(messages.contains("public static boolean isError("));

        String screen = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/client/FactoryEditorScreen.java"));
        assertTrue(screen.contains("FactoryMessages.isError(menu.displayStatus())"));
        assertTrue(screen.contains("GLFW.GLFW_KEY_S"));
        int start = messages.indexOf("public static boolean isError(");
        int end = messages.indexOf("public static Component status(", start);
        assertTrue(start >= 0 && end > start);
        String isErrorBody = messages.substring(start, end);
        assertTrue(isErrorBody.contains("message.startsWith(\"Line \")"));
        for (String err : List.of(
                "Provider unavailable", "Encode a recipe first", "Invalid recipe",
                "Provider is full", "Provider rejected pattern",
                "Insert a Loop Factory Pattern",
                "This terminal accepts recipe-free patterns only",
                "Unbound")) {
            assertTrue(isErrorBody.contains("\"" + err + "\""), "Missing error status: " + err);
        }
        assertFalse(isErrorBody.contains("\"Saved\""));
        assertFalse(isErrorBody.contains("\"Uploaded\""));
    }
}
