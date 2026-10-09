package com.urbansync.util;

import org.junit.jupiter.api.Test;

import java.io.StringWriter;
import java.time.Instant;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CsvWriterTest {

    @Test
    void quotesFieldsThatNeedIt() {
        assertEquals("plain", CsvWriter.escape("plain"));
        assertEquals("\"a,b\"", CsvWriter.escape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", CsvWriter.escape("say \"hi\""));
        assertEquals("\"two\nlines\"", CsvWriter.escape("two\nlines"));
        assertEquals("", CsvWriter.escape(null));
    }

    @Test
    void neutralisesSpreadsheetFormulas() {
        assertEquals("\"'=HYPERLINK(\"\"x\"\")\"", CsvWriter.escape("=HYPERLINK(\"x\")"));
        assertEquals("'+1", CsvWriter.escape("+1"));
        assertEquals("'-2+3", CsvWriter.escape("-2+3"));
        assertEquals("'@SUM(A1)", CsvWriter.escape("@SUM(A1)"));
        assertEquals("-5", CsvWriter.escape(-5), "real numbers are not altered");
    }

    @Test
    void formatsTimestampsAndWritesRows() {
        StringWriter out = new StringWriter();
        new CsvWriter(out).writeRow(Arrays.asList("INC-00001", Instant.parse("2026-02-03T04:05:06Z"), 3, null));
        assertEquals("INC-00001,2026-02-03 04:05:06 UTC,3,\r\n", out.toString());
    }
}
