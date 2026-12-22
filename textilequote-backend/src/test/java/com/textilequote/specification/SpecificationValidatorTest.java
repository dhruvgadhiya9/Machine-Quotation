package com.textilequote.specification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.textilequote.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SpecificationValidatorTest {

    final SpecificationValidator validator = new SpecificationValidator(new ObjectMapper());

    SpecificationField field(long id, String key, SpecificationField.Type type, boolean required, List<String> options) {
        SpecificationField f = new SpecificationField();
        org.springframework.test.util.ReflectionTestUtils.setField(f, "id", id);
        f.setFieldKey(key);
        f.setLabel(key);
        f.setFieldType(type);
        f.setRequired(required);
        f.setOptionsJson(validator.optionsJson(options));
        return f;
    }

    @Test
    void normalisesValuesByType() {
        var fields = List.of(field(1, "diameter", SpecificationField.Type.DECIMAL, true, null),
                field(2, "feeders", SpecificationField.Type.NUMBER, false, null),
                field(3, "lycra", SpecificationField.Type.BOOLEAN, false, null),
                field(4, "fabric", SpecificationField.Type.DROPDOWN, false, List.of("Rib", "Interlock")));
        Map<Long, String> out = validator.validate(fields,
                Map.of("diameter", "34.50", "feeders", "1,020", "lycra", "Yes", "fabric", "rib"));
        assertThat(out).containsEntry(1L, "34.5").containsEntry(2L, "1020").containsEntry(3L, "true")
                .containsEntry(4L, "Rib");
    }

    @Test
    void rejectsUnknownMissingAndInvalidValues() {
        var fields = List.of(field(1, "diameter", SpecificationField.Type.DECIMAL, true, null));
        assertThatThrownBy(() -> validator.validate(fields, Map.of())).isInstanceOf(BusinessException.class)
                .hasMessageContaining("required");
        assertThatThrownBy(() -> validator.validate(fields, Map.of("diameter", "1", "colour", "red")))
                .hasMessageContaining("Unknown");
        assertThatThrownBy(() -> validator.validate(fields, Map.of("diameter", "abc")))
                .hasMessageContaining("number");
    }

    @Test
    void inactiveFieldsAreIgnoredAndDefaultsApplied() {
        SpecificationField inactive = field(1, "old", SpecificationField.Type.TEXT, true, null);
        inactive.setActive(false);
        SpecificationField withDefault = field(2, "unit_count", SpecificationField.Type.NUMBER, true, null);
        withDefault.setDefaultValue("1");
        assertThat(validator.validate(List.of(inactive, withDefault), Map.of())).containsOnlyKeys(2L);
        assertThat(SpecificationValidator.display(SpecificationField.Type.BOOLEAN, "true", "x")).isEqualTo("Yes");
        assertThat(SpecificationValidator.display(SpecificationField.Type.DECIMAL, "34", "inch")).isEqualTo("34 inch");
    }
}
