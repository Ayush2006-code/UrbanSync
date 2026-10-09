package com.urbansync.util;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * RFC 4180 CSV writer with protection against spreadsheet formula injection:
 * cells that start with {@code = + - @}, tab or carriage return are prefixed with an
 * apostrophe so Excel or Sheets will not evaluate them.
 */
public final class CsvWriter {

    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC);

    private final Writer out;

    public CsvWriter(Writer out) {
        this.out = out;
    }

    public void writeRow(List<?> cells) {
        try {
            for (int i = 0; i < cells.size(); i++) {
                if (i > 0) {
                    out.write(',');
                }
                out.write(escape(cells.get(i)));
            }
            out.write("\r\n");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String escape(Object value) {
        if (value == null) {
            return "";
        }
        String text;
        if (value instanceof Instant instant) {
            text = TIMESTAMP.format(instant);
        } else if (value instanceof Enum<?> e) {
            text = e.name();
        } else {
            text = String.valueOf(value);
        }
        boolean isNumber = value instanceof Number;
        if (!isNumber && !text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        if (text.indexOf(',') >= 0 || text.indexOf('"') >= 0 || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0
                || text.startsWith(" ") || text.endsWith(" ")) {
            text = '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }
}
