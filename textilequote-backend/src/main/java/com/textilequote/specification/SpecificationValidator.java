package com.textilequote.specification;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.textilequote.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Validates and normalises specification values against the category's field definitions.
 * Values are stored as normalised strings (e.g. decimals without trailing zeros, booleans as
 * "true"/"false") so they can be compared, displayed and copied into quotations consistently.
 */
@Component
public class SpecificationValidator {

    public static final int TEXT_MAX = 500;
    public static final int TEXTAREA_MAX = 4000;

    private final ObjectMapper objectMapper;

    public SpecificationValidator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<String> options(SpecificationField field) {
        if (field.getOptionsJson() == null || field.getOptionsJson().isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(field.getOptionsJson(), new TypeReference<>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    public String optionsJson(List<String> options) {
        if (options == null || options.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(options.stream().map(String::trim).filter(s -> !s.isEmpty())
                    .distinct().toList());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * @param fields all fields of the category (active and inactive)
     * @param input  values keyed by field key, as entered by the user
     * @return normalised values keyed by field id (only active fields with a value)
     */
    public Map<Long, String> validate(List<SpecificationField> fields, Map<String, String> input) {
        Map<String, SpecificationField> byKey = fields.stream()
                .collect(Collectors.toMap(SpecificationField::getFieldKey, Function.identity()));
        Map<String, String> values = input == null ? Map.of() : input;
        for (String key : values.keySet()) {
            SpecificationField f = byKey.get(key);
            if (f == null) {
                throw BusinessException.field("specifications." + key, "Unknown specification field: " + key);
            }
        }
        Map<Long, String> result = new LinkedHashMap<>();
        for (SpecificationField f : fields) {
            if (!f.isActive()) {
                continue;
            }
            String raw = values.get(f.getFieldKey());
            if (raw == null || raw.isBlank()) {
                raw = f.getDefaultValue();
            }
            if (raw == null || raw.isBlank()) {
                if (f.isRequired()) {
                    throw BusinessException.field("specifications." + f.getFieldKey(), f.getLabel() + " is required");
                }
                continue;
            }
            result.put(f.getId(), normalize(f, raw.trim()));
        }
        return result;
    }

    public String normalize(SpecificationField f, String raw) {
        String path = "specifications." + f.getFieldKey();
        return switch (f.getFieldType()) {
            case TEXT -> {
                if (raw.length() > TEXT_MAX) {
                    throw BusinessException.field(path, f.getLabel() + " must be at most " + TEXT_MAX + " characters");
                }
                yield raw;
            }
            case TEXTAREA -> {
                if (raw.length() > TEXTAREA_MAX) {
                    throw BusinessException.field(path, f.getLabel() + " must be at most " + TEXTAREA_MAX + " characters");
                }
                yield raw;
            }
            case NUMBER -> {
                try {
                    yield Long.toString(Long.parseLong(raw.replace(",", "")));
                } catch (NumberFormatException e) {
                    throw BusinessException.field(path, f.getLabel() + " must be a whole number");
                }
            }
            case DECIMAL -> {
                try {
                    BigDecimal d = new BigDecimal(raw.replace(",", ""));
                    yield d.stripTrailingZeros().toPlainString();
                } catch (NumberFormatException e) {
                    throw BusinessException.field(path, f.getLabel() + " must be a number");
                }
            }
            case BOOLEAN -> {
                String v = raw.toLowerCase(Locale.ROOT);
                if (Set.of("true", "yes", "1").contains(v)) {
                    yield "true";
                }
                if (Set.of("false", "no", "0").contains(v)) {
                    yield "false";
                }
                throw BusinessException.field(path, f.getLabel() + " must be yes or no");
            }
            case DROPDOWN -> {
                List<String> options = options(f);
                yield options.stream().filter(o -> o.equalsIgnoreCase(raw)).findFirst()
                        .orElseThrow(() -> BusinessException.field(path,
                                f.getLabel() + " must be one of: " + String.join(", ", options)));
            }
        };
    }

    /** Human-readable value for documents: booleans as Yes/No, unit appended. */
    public static String display(SpecificationField.Type type, String value, String unit) {
        if (value == null) {
            return "";
        }
        String v = type == SpecificationField.Type.BOOLEAN ? ("true".equals(value) ? "Yes" : "No") : value;
        return unit == null || unit.isBlank() || type == SpecificationField.Type.BOOLEAN ? v : v + " " + unit;
    }
}
