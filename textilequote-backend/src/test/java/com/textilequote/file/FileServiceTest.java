package com.textilequote.file;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FileServiceTest {

    @Test
    void sniffsContentTypesFromMagicBytes() {
        assertThat(FileService.sniffContentType(new byte[]{(byte) 0x89, 'P', 'N', 'G', 1, 1, 1, 1})).isEqualTo("image/png");
        assertThat(FileService.sniffContentType(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0})).isEqualTo("image/jpeg");
        assertThat(FileService.sniffContentType("%PDF-1.7 ...".getBytes())).isEqualTo("application/pdf");
        assertThat(FileService.sniffContentType("RIFF1234WEBPVP8 ".getBytes())).isEqualTo("image/webp");
        assertThat(FileService.sniffContentType("<html><script>".getBytes())).isNull();
    }

    @Test
    void sanitizesFileNames() {
        assertThat(FileService.sanitizeName("../../etc/passwd")).isEqualTo("passwd");
        assertThat(FileService.sanitizeName("C:\\Users\\me\\brochure (v2).pdf")).isEqualTo("brochure (v2).pdf");
        assertThat(FileService.sanitizeName("<script>.png")).isEqualTo("_script_.png");
        assertThat(FileService.sanitizeName(null)).isEqualTo("file");
        assertThat(FileService.extensionOf("Photo.JPEG")).isEqualTo("jpeg");
    }
}
