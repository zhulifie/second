package com.enterprise.scaffold.common.log;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

import java.util.regex.Pattern;

/**
 * 日志敏感字段脱敏。在 logback pattern 中用 %msg 替换为 %sensitiveMsg。
 */
public class SensitiveDataConverter extends MessageConverter {
    private static final Pattern PASSWORD = Pattern.compile("(?i)(password|pwd|passwd)\\s*[:=]\\s*[^,\\s}\"']+");
    private static final Pattern TOKEN = Pattern.compile("(?i)(token|authorization|bearer)\\s*[:=]\\s*[^,\\s}\"']+");
    private static final Pattern MOBILE = Pattern.compile("(?<!\\d)(1[3-9]\\d)\\d{4}(\\d{4})(?!\\d)");
    private static final Pattern EMAIL = Pattern.compile("([A-Za-z0-9._%+-]{1,3})[A-Za-z0-9._%+-]*(@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})");
    private static final Pattern ID_CARD = Pattern.compile("(?<!\\d)(\\d{6})\\d{8}(\\d{3}[0-9Xx])(?!\\d)");

    @Override
    public String convert(ILoggingEvent event) {
        String message = super.convert(event);
        if (message == null || message.isEmpty()) {
            return message;
        }
        String masked = PASSWORD.matcher(message).replaceAll("$1=******");
        masked = TOKEN.matcher(masked).replaceAll("$1=******");
        masked = MOBILE.matcher(masked).replaceAll("$1****$2");
        masked = EMAIL.matcher(masked).replaceAll("$1***$2");
        masked = ID_CARD.matcher(masked).replaceAll("$1********$2");
        return masked;
    }
}
