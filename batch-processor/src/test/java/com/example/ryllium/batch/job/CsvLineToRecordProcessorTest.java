package com.example.ryllium.batch.job;

import com.example.ryllium.common.dto.DataRecordDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CsvLineToRecordProcessor}.
 */
class CsvLineToRecordProcessorTest {

    private static final String TEST_JOB_ID = "test-job-123";
    private CsvLineToRecordProcessor processor;

    @BeforeEach
    void setUp() {
        processor = new CsvLineToRecordProcessor(TEST_JOB_ID);
    }

    @Test
    @DisplayName("should process simple CSV line into record")
    void process_SimpleCsvLine_ReturnsRecord() {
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
    void process_MultipleLines_IncrementsLineNumber() {
        DataRecordDto first = processor.process("a,b,c");
        DataRecordDto second = processor.process("d,e,f");
        DataRecordDto third = processor.process("g,h,i");

        // Line numbers start at 2 (assuming header is line 1)
        assertThat(first.lineNumber()).isEqualTo(2);
        assertThat(second.lineNumber()).isEqualTo(3);
        assertThat(third.lineNumber()).isEqualTo(4);
    }

    @Test
    @DisplayName("should handle empty values in CSV")
    void process_EmptyValues_PreservesEmpty() {
        String line = "value1,,value3";

        DataRecordDto result = processor.process(line);

        assertThat(result.fields()).containsEntry("col1", "value1");
        assertThat(result.fields()).containsEntry("col2", "");
        assertThat(result.fields()).containsEntry("col3", "value3");
    }

    @Test
    @DisplayName("should handle trailing comma")
    void process_TrailingComma_PreservesEmptyLast() {
        String line = "value1,value2,";

        DataRecordDto result = processor.process(line);

        assertThat(result.fields()).hasSize(3);
        assertThat(result.fields()).containsEntry("col3", "");
    }

    @Test
    @DisplayName("should handle single value line")
    void process_SingleValue_ReturnsOneField() {
        String line = "onlyvalue";

        DataRecordDto result = processor.process(line);

        assertThat(result.fields()).hasSize(1);
        assertThat(result.fields()).containsEntry("col1", "onlyvalue");
    }

    @ParameterizedTest
    @DisplayName("should handle various column counts")
    @ValueSource(strings = {"a", "a,b", "a,b,c", "a,b,c,d,e,f,g,h,i,j"})
    void process_VariousColumnCounts_HandlesCorrectly(String line) {
        DataRecordDto result = processor.process(line);

        int expectedColumns = line.split(",", -1).length;
        assertThat(result.fields()).hasSize(expectedColumns);
    }

    @Test
    @DisplayName("should handle line with spaces")
    void process_LineWithSpaces_PreservesSpaces() {
        String line = " value1 , value2 , value3 ";

        DataRecordDto result = processor.process(line);

        assertThat(result.fields()).containsEntry("col1", " value1 ");
        assertThat(result.fields()).containsEntry("col2", " value2 ");
        assertThat(result.fields()).containsEntry("col3", " value3 ");
    }

    @Test
    @DisplayName("should handle numeric values")
    void process_NumericValues_StoresAsStrings() {
        String line = "123,45.67,1000000";

        DataRecordDto result = processor.process(line);

        assertThat(result.fields()).containsEntry("col1", "123");
        assertThat(result.fields()).containsEntry("col2", "45.67");
        assertThat(result.fields()).containsEntry("col3", "1000000");
    }

    @Test
    @DisplayName("should maintain field order in LinkedHashMap")
    void process_MultipleFields_MaintainsOrder() {
        String line = "first,second,third,fourth,fifth";

        DataRecordDto result = processor.process(line);

        String[] keys = result.fields().keySet().toArray(new String[0]);
        assertThat(keys).containsExactly("col1", "col2", "col3", "col4", "col5");
    }

    @ParameterizedTest
    @DisplayName("should handle special characters")
    @CsvSource({
            "'hello world', 'hello world'",
            "'hello\"world', 'hello\"world'",
            "'hello\tworld', 'hello\tworld'"
    })
    void process_SpecialCharacters_PreservesCharacters(String input, String expected) {
        DataRecordDto result = processor.process(input);

        assertThat(result.fields()).containsEntry("col1", expected);
    }

    @Test
    @DisplayName("should use provided jobId for all records")
    void process_DifferentJobIds_UsesCorrectJobId() {
        String customJobId = "custom-job-456";
        CsvLineToRecordProcessor customProcessor = new CsvLineToRecordProcessor(customJobId);

        DataRecordDto result = customProcessor.process("data");

        assertThat(result.jobId()).isEqualTo(customJobId);
    }
}

