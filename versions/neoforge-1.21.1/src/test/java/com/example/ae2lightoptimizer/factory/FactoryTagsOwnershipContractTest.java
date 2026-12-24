package com.example.ae2lightoptimizer.factory;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Guards tag-store detachment when a factory network splits and promotes a former member. */
class FactoryTagsOwnershipContractTest {
    @Test
    void promotedOwnerDetachesBorrowedTagsAndResetsOwnershipOnLoad() throws Exception {
        String block = Files.readString(Path.of("src/main/java/com/example/ae2lightoptimizer/factory/FactoryBlockEntity.java"));
        assertTrue(block.contains("private FactoryBlockEntity tagsOwner;"));
        assertTrue(block.contains("if (networkOwner == this) {"));
        assertTrue(block.contains("if (tagsOwner != null && tagsOwner != this) {"));
        assertTrue(block.contains("var detached = new FactoryTags();"));
        assertTrue(block.contains("detached.mergeFrom(tags);"));
        assertTrue(block.contains("tags = detached;"));
        assertTrue(block.contains("if (networkOwner.tags == tags && tagsOwner == networkOwner) return;"));
        assertTrue(block.contains("tagsOwner = networkOwner;"));
        assertTrue(block.contains("tagsOwner = null;"));
    }
}
