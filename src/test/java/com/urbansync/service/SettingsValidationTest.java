package com.urbansync.service;

import com.urbansync.exception.ValidationException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SettingsValidationTest {

    @Test
    void numericSettingsAreRangeChecked() {
        SettingsService.Rule ratio = SettingsService.RULES.get("traffic_alert_ratio");
        assertEquals("0.9", SettingsService.validate(ratio, " 0.9 "));
        assertThrows(ValidationException.class, () -> SettingsService.validate(ratio, "1.5"));
        assertThrows(ValidationException.class, () -> SettingsService.validate(ratio, "abc"));
    }

    @Test
    void integerSettingsRejectFractions() {
        SettingsService.Rule days = SettingsService.RULES.get("complaint_overdue_days");
        assertEquals("10", SettingsService.validate(days, "10"));
        assertThrows(ValidationException.class, () -> SettingsService.validate(days, "2.5"));
        assertThrows(ValidationException.class, () -> SettingsService.validate(days, "0"));
    }

    @Test
    void textSettingsAreLengthLimited() {
        SettingsService.Rule name = SettingsService.RULES.get("city_name");
        assertEquals("New Name", SettingsService.validate(name, "New Name"));
        assertThrows(ValidationException.class, () -> SettingsService.validate(name, "x".repeat(81)));
        assertThrows(ValidationException.class, () -> SettingsService.validate(name, "  "));
    }
}
