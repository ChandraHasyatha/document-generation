package com.growfin.document_generation.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

    @Test
    void rejectsInvalidIdsContentAndTraversalKeys() {
        LocalFileDocumentStorage storage = new LocalFileDocumentStorage(temporaryDirectory.toString());
        assertThatThrownBy(() -> storage.store(null, new byte[] {1})).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.store(-1L, new byte[] {1})).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.store(3L, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.store(3L, new byte[0])).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.read(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.read(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.read("../outside.pdf")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.delete("../outside.pdf")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void mapsMissingObjectsAndFilesystemWriteFailures() throws IOException {
        LocalFileDocumentStorage storage = new LocalFileDocumentStorage(temporaryDirectory.toString());
        assertThatThrownBy(() -> storage.read("documents/404.pdf")).isInstanceOf(DocumentObjectNotFoundException.class);
        Files.writeString(temporaryDirectory.resolve("documents"), "block directory creation");
        assertThatThrownBy(() -> storage.store(404L, new byte[] {1, 2}))
                .isInstanceOf(DocumentStorageException.class)
                .hasMessageContaining("Could not store PDF");
    }

    @Test
    void wrapsReadAndDeleteFailuresForNonFilePaths() throws IOException {
        Path documents = Files.createDirectory(temporaryDirectory.resolve("documents"));
        Files.writeString(documents.resolve("child"), "cannot delete non-empty directory");
        LocalFileDocumentStorage storage = new LocalFileDocumentStorage(temporaryDirectory.toString());
        assertThatThrownBy(() -> storage.read("documents")).isInstanceOf(DocumentStorageException.class);
        assertThatThrownBy(() -> storage.delete("documents")).isInstanceOf(DocumentStorageException.class);
    }
}
