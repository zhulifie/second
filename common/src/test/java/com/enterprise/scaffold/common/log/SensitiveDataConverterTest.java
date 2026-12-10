package com.enterprise.scaffold.common.log;

import ch.qos.logback.classic.spi.LoggingEvent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SensitiveDataConverterTest {
    @Test
    public void maskSensitive() {
        SensitiveDataConverter converter = new SensitiveDataConverter();
        LoggingEvent event = new LoggingEvent();
        event.setMessage("password=Admin@123 mobile=13812345678 email=abc@example.com");
        String out = converter.convert(event);
        assertFalse(out.contains("Admin@123"));
        assertTrue(out.contains("******"));
        assertTrue(out.contains("138****5678") || out.contains("****"));
    }
}
