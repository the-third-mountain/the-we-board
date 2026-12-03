package org.weboard.ime.data;

import android.content.ContentResolver;
import android.content.Intent;
import android.net.Uri;

import org.weboard.core.DictionaryParser;
import org.weboard.core.ParseResult;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** UTF-8 dictionary files opened through Android's document picker. */
public final class DictionaryDocuments {
    private DictionaryDocuments() { }

    public static Intent open() {
        return new Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"text/plain", "text/*", "application/octet-stream"});
    }

    public static Intent create() {
        return new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TITLE, "weboard-dictionary.txt");
    }

    public static ParseResult read(ContentResolver resolver, Uri uri) throws IOException {
        try (InputStream input = resolver.openInputStream(uri)) {
            return DictionaryParser.parse(DictionaryRepository.readUtf8(input));
        }
    }

    public static void write(ContentResolver resolver, Uri uri, String text) throws IOException {
        try (OutputStream output = resolver.openOutputStream(uri, "wt")) {
            if (output == null) throw new IOException("The chosen file could not be opened for writing.");
            output.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }
}
