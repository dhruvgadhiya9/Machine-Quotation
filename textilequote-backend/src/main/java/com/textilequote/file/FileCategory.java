package com.textilequote.file;

import java.util.Set;

/** Allowed upload categories with their accepted types and size limits. */
public enum FileCategory {
    MACHINE_IMAGE(Kind.IMAGE, 10),
    MACHINE_DOCUMENT(Kind.PDF, 25),
    ACCESSORY_IMAGE(Kind.IMAGE, 10),
    COMPANY_LOGO(Kind.IMAGE, 5),
    SIGNATURE(Kind.IMAGE, 5),
    SEAL(Kind.IMAGE, 5),
    QUOTATION_PDF(Kind.PDF, 50);

    public enum Kind {
        IMAGE(Set.of("image/jpeg", "image/png", "image/webp"), Set.of("jpg", "jpeg", "png", "webp")),
        PDF(Set.of("application/pdf"), Set.of("pdf"));

        final Set<String> mimeTypes;
        final Set<String> extensions;

        Kind(Set<String> mimeTypes, Set<String> extensions) {
            this.mimeTypes = mimeTypes;
            this.extensions = extensions;
        }
    }

    private final Kind kind;
    private final long maxBytes;

    FileCategory(Kind kind, int maxMegabytes) {
        this.kind = kind;
        this.maxBytes = maxMegabytes * 1024L * 1024L;
    }

    public Kind kind() {
        return kind;
    }

    public long maxBytes() {
        return maxBytes;
    }

    /** Categories that may be uploaded directly through the generic upload endpoint. */
    public boolean userUploadable() {
        return this != QUOTATION_PDF;
    }
}
