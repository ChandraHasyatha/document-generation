package com.growfin.document_generation.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalFileDocumentStorageTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void storesAndReplacesPdfAtStableDocumentKey() throws IOException {
        LocalFileDocumentStorage storage = new LocalFileDocumentStorage(temporaryDirectory.toString());

        String key = storage.store(71L, new byte[] {1, 2, 3});
        String repeatedKey = storage.store(71L, new byte[] {4, 5});

        assertThat(key).isEqualTo("documents/71.pdf");
        assertThat(repeatedKey).isEqualTo(key);
        assertThat(Files.readAllBytes(temporaryDirectory.resolve(key))).containsExactly(4, 5);
        assertThat(storage.read(key)).containsExactly(4, 5);

        storage.delete(key);
        assertThat(Files.exists(temporaryDirectory.resolve(key))).isFalse();
    }
}
