package com.textilequote.specification;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class SpecificationDtos {

    private SpecificationDtos() {
    }

    public record FieldRequest(
            @NotBlank @Size(max = 120) String label,
            /* Optional on create (derived from the label); immutable afterwards. */
            @Size(max = 60) @Pattern(regexp = "^$|^[a-z][a-z0-9_]*$", message = "lowercase letters, digits and _")
            String fieldKey,
            @NotNull SpecificationField.Type fieldType,
            @Size(max = 30) String unit,
            boolean required,
            @Size(max = 500) String defaultValue,
            List<@NotBlank @Size(max = 100) String> options,
            Integer displayOrder,
            Boolean showInPdf,
            Boolean active) {
    }

    public record FieldResponse(Long id, Long categoryId, String fieldKey, String label,
                                SpecificationField.Type fieldType, String unit, boolean required, String defaultValue,
                                List<String> options, int displayOrder, boolean showInPdf, boolean active) {
    }

    public record OrderRequest(@NotEmpty List<@NotNull Long> fieldIds) {
    }

    public record DeleteResult(boolean deleted, boolean deactivated, String message) {
    }
}
