package com.example.ryllium.batch.job;

import com.example.ryllium.common.dto.DataRecordDto;
import com.example.ryllium.common.exception.BatchJobException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CsvLineToRecordProcessor}.
 * Tests CSV parsing, validation, and error handling.
 */
class CsvLineToRecordProcessorTest {

    private static final String TEST_JOB_ID = "test-job-123";
    private CsvLineToRecordProcessor processor;

    @BeforeEach
    void setUp() {
        processor = new CsvLineToRecordProcessor(TEST_JOB_ID);
    }

    @Nested
    @DisplayName("Valid CSV Processing")
    class ValidCsvProcessing {

        @Test
        @DisplayName("should process simple CSV line into record")
        void process_SimpleCsvLine_ReturnsRecord() throws Exception {
            String line = "value1,value2,value3";

            DataRecordDto result = processor.process(line);

            assertThat(result).isNotNull();
            assertThat(result.jobId()).isEqualTo(TEST_JOB_ID);
            assertThat(result.fields()).containsEntry("col1", "value1");
            assertThat(result.fields()).containsEntry("col2", "value2");
            assertThat(result.fields()).containsEntry("col3", "value3");
        }

        @Test
        @DisplayName("should increment line numbers for each processed line")
        void process_MultipleLines_IncrementsLineNumber() throws Exception {
            DataRecordDto first = processor.process("a,b,c");
            DataRecordDto second = processor.process("d,e,f");
            DataRecordDto third = processor.process("g,h,i");

            // Line numbers start at 2 (assuming header is line 1)
            assertThat(first.lineNumber()).isEqualTo(2);
            assertThat(second.lineNumber()).isEqualTo(3);
            assertThat(third.lineNumber()).isEqualTo(4);
        }

        @Test
        @DisplayName("should handle empty field values")
        void process_EmptyFields_PreservesEmptyValues() throws Exception {
            String line = "value1,,value3,";

            DataRecordDto result = processor.process(line);

            assertThat(result.fields()).containsEntry("col1", "value1");
            assertThat(result.fields()).containsEntry("col2", "");
            assertThat(result.fields()).containsEntry("col3", "value3");
            assertThat(result.fields()).containsEntry("col4", "");
        }

        @Test
        @DisplayName("should parse CSV line with quoted fields")
        void process_QuotedFields_ParsesCorrectly() throws Exception {
            String line = "1,\"Smith, John\",\"123 Main St, Apt 4\",test@example.com";

            DataRecordDto result = processor.process(line);

            assertThat(result.fields().get("col2")).isEqualTo("Smith, John");
            assertThat(result.fields().get("col3")).isEqualTo("123 Main St, Apt 4");
        }

        @Test
        @DisplayName("should parse CSV line with escaped quotes")
        void process_EscapedQuotes_ParsesCorrectly() throws Exception {
            String line = "1,\"He said \"\"Hello\"\"\",value";

            DataRecordDto result = processor.process(line);

            assertThat(result.fields().get("col2")).isEqualTo("He said \"Hello\"");
        }

        @Test
        @DisplayName("should trim whitespace from values")
        void process_WhitespaceValues_TrimsCorrectly() throws Exception {
            String line = " 1 , Alice , Johnson ";

            DataRecordDto result = processor.process(line);

            assertThat(result.fields().get("col1")).isEqualTo("1");
            assertThat(result.fields().get("col2")).isEqualTo("Alice");
            assertThat(result.fields().get("col3")).isEqualTo("Johnson");
        }

        @Test
        @DisplayName("should handle unicode characters")
        void process_UnicodeCharacters_PreservesCorrectly() throws Exception {
            String line = "1,日本語,Ελληνικά,العربية";

            DataRecordDto result = processor.process(line);

            assertThat(result.fields().get("col2")).isEqualTo("日本語");
            assertThat(result.fields().get("col3")).isEqualTo("Ελληνικά");
            assertThat(result.fields().get("col4")).isEqualTo("العربية");
        }
    }

    @Nested
    @DisplayName("Empty/Null Line Handling")
    class EmptyLineHandling {

        @ParameterizedTest
        @NullAndEmptySource
        @ValueSource(strings = {"   ", "\t", "\n"})
        @DisplayName("should skip null, empty, and blank lines")
        void process_EmptyLines_ReturnsNull(String line) throws Exception {
            DataRecordDto result = processor.process(line);

            assertThat(result).isNull();
        }
    }

    @Nested
    @DisplayName("Binary Data Detection - Error Propagation")
    class BinaryDataDetection {

        @Test
        @DisplayName("should throw BatchJobException for null bytes")
        void process_NullBytes_ThrowsBatchJobException() {
            String lineWithNull = "1,Alice\u0000Smith,test@example.com";

            assertThatThrownBy(() -> processor.process(lineWithNull))
                    .isInstanceOf(BatchJobException.class)
                    .hasMessageContaining("binary or control characters")
                    .hasMessageContaining("line 2");
        }

        @Test
        @DisplayName("should throw BatchJobException for control characters")
        void process_ControlCharacters_ThrowsBatchJobException() {
            String lineWithControl = "1,Alice\u0007Smith,test@example.com"; // Bell character

            assertThatThrownBy(() -> processor.process(lineWithControl))
                    .isInstanceOf(BatchJobException.class)
                    .hasMessageContaining("binary or control characters");
        }

        @ParameterizedTest
        @ValueSource(chars = {'\u0000', '\u0001', '\u0002', '\u0007', '\u001F'})
        @DisplayName("should detect various control characters")
        void process_VariousControlChars_ThrowsBatchJobException(char controlChar) {
            String line = "1,Alice" + controlChar + "Smith,test@example.com";

            assertThatThrownBy(() -> processor.process(line))
                    .isInstanceOf(BatchJobException.class)
                    .hasMessageContaining("binary or control characters");
        }

        @Test
        @DisplayName("should use CSV_PARSE_ERROR code for binary data")
        void process_BinaryData_UsesCsvParseErrorCode() {
            String line = "1,\u0000binary,test";

            assertThatThrownBy(() -> processor.process(line))
                    .isInstanceOf(BatchJobException.class)
                    .satisfies(ex -> {
                        BatchJobException bex = (BatchJobException) ex;
                        assertThat(bex.getErrorCodeName()).isEqualTo("CSV_PARSE_ERROR");
                    });
        }

        @Test
        @DisplayName("should include jobId in exception")
        void process_BinaryData_IncludesJobIdInException() {
            String line = "1,\u0000binary,test";

            assertThatThrownBy(() -> processor.process(line))
                    .isInstanceOf(BatchJobException.class)
                    .satisfies(ex -> {
                        BatchJobException bex = (BatchJobException) ex;
                        assertThat(bex.getJobId()).isEqualTo(TEST_JOB_ID);
                    });
        }

        @Test
        @DisplayName("should allow tab characters as valid whitespace")
        void process_TabCharacters_Allowed() throws Exception {
            String lineWithTab = "1,Alice\tSmith,test@example.com";

            DataRecordDto result = processor.process(lineWithTab);

            assertThat(result).isNotNull();
            assertThat(result.fields().get("col2")).isEqualTo("Alice\tSmith");
        }
    }

    @Nested
    @DisplayName("Unclosed Quote Detection - Error Propagation")
    class UnclosedQuoteDetection {

        @Test
        @DisplayName("should throw BatchJobException for unclosed quote")
        void process_UnclosedQuote_ThrowsBatchJobException() {
            String lineWithUnclosedQuote = "1,\"Alice Smith,test@example.com";

            assertThatThrownBy(() -> processor.process(lineWithUnclosedQuote))
                    .isInstanceOf(BatchJobException.class)
                    .hasMessageContaining("Unclosed quote")
                    .hasMessageContaining("CSV format is invalid");
        }

        @Test
        @DisplayName("should throw for quote at end without closing")
        void process_QuoteAtEnd_ThrowsBatchJobException() {
            String line = "1,Alice,\"unterminated";

            assertThatThrownBy(() -> processor.process(line))
                    .isInstanceOf(BatchJobException.class)
                    .hasMessageContaining("Unclosed quote");
        }

        @Test
        @DisplayName("should accept properly quoted strings")
        void process_ProperlyQuoted_ReturnsRecord() throws Exception {
            String line = "1,\"properly quoted\",value";

            DataRecordDto result = processor.process(line);

            assertThat(result).isNotNull();
        }
    }

    @Nested
    @DisplayName("Column Count Validation - Error Propagation")
    class ColumnCountValidation {

        @Test
        @DisplayName("should throw BatchJobException for too few columns")
        void process_TooFewColumns_ThrowsBatchJobException() throws Exception {
            // First line sets expected column count
            processor.process("a,b,c,d,e");

            // Second line has fewer columns
            assertThatThrownBy(() -> processor.process("a,b,c"))
                    .isInstanceOf(BatchJobException.class)
                    .hasMessageContaining("Column count mismatch")
                    .hasMessageContaining("expected 5 columns but found 3");
        }

        @Test
        @DisplayName("should throw BatchJobException for too many columns")
        void process_TooManyColumns_ThrowsBatchJobException() throws Exception {
            processor.process("a,b,c");

            assertThatThrownBy(() -> processor.process("a,b,c,d,e,f"))
                    .isInstanceOf(BatchJobException.class)
                    .hasMessageContaining("expected 3 columns but found 6");
        }

        @Test
        @DisplayName("should accept consistent column counts")
        void process_ConsistentColumnCounts_ReturnsRecords() throws Exception {
            processor.process("a,b,c");
            DataRecordDto result = processor.process("d,e,f");

            assertThat(result).isNotNull();
            assertThat(result.fields()).hasSize(3);
        }

        @Test
        @DisplayName("should report correct line number in column mismatch error")
        void process_ColumnMismatch_ReportsCorrectLineNumber() throws Exception {
            processor.process("a,b,c");
            processor.process("d,e,f"); // Line 3
            processor.process("g,h,i"); // Line 4

            assertThatThrownBy(() -> processor.process("j,k")) // Line 5 - mismatch
                    .isInstanceOf(BatchJobException.class)
                    .hasMessageContaining("line 5");
        }
    }

    @Nested
    @DisplayName("Error Message Quality")
    class ErrorMessageQuality {

        @Test
        @DisplayName("error message should be actionable for binary data")
        void binaryDataError_MessageIsActionable() {
            String line = "1,\u0000data,test";

            assertThatThrownBy(() -> processor.process(line))
                    .hasMessageContaining("file may be corrupted or wrong format");
        }

        @Test
        @DisplayName("error message should include expected vs actual for column mismatch")
        void columnMismatchError_IncludesExpectedVsActual() throws Exception {
            processor.process("a,b,c,d");

            assertThatThrownBy(() -> processor.process("a,b"))
                    .hasMessageContaining("expected 4 columns")
                    .hasMessageContaining("found 2");
        }
    }

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        @DisplayName("should handle single column CSV")
        void process_SingleColumn_ReturnsRecord() throws Exception {
            DataRecordDto result = processor.process("singlevalue");

            assertThat(result.fields()).hasSize(1);
            assertThat(result.fields().get("col1")).isEqualTo("singlevalue");
        }

        @Test
        @DisplayName("should handle very long lines")
        void process_VeryLongLine_ReturnsRecord() throws Exception {
            String longValue = "x".repeat(10000);
            String line = "1," + longValue + ",end";

            DataRecordDto result = processor.process(line);

            assertThat(result.fields().get("col2")).isEqualTo(longValue);
        }

        @Test
        @DisplayName("should handle commas inside quoted fields")
        void process_CommasInQuotedFields_ParsesCorrectly() throws Exception {
            String line = "1,\"a,b,c\",\"d,e\"";

            DataRecordDto result = processor.process(line);

            assertThat(result.fields()).hasSize(3);
            assertThat(result.fields().get("col2")).isEqualTo("a,b,c");
            assertThat(result.fields().get("col3")).isEqualTo("d,e");
        }
    }
}

