package com.example.ryllium.batch.job;

import com.example.ryllium.common.dto.DataRecordDto;
import com.example.ryllium.common.exception.BatchJobException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.item.ItemProcessor;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

/**
 * Converts a CSV line to a generic DataRecordDto with validation.
 * 
 * <p>Validates:
 * <ul>
 *   <li>CSV format (proper quoting, no binary data)</li>
 *   <li>Column count consistency</li>
 *   <li>No null bytes or control characters</li>
 * </ul>
 */
@Slf4j
public class CsvLineToRecordProcessor implements ItemProcessor<String, DataRecordDto> {

    private static final Pattern BINARY_PATTERN = Pattern.compile("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]");
    private static final Pattern UNCLOSED_QUOTE_PATTERN = Pattern.compile("^[^\"]*\"[^\"]*$");
    
    private final String jobId;
    private final AtomicInteger lineCounter = new AtomicInteger(1);
    private volatile int expectedColumnCount = -1;

    public CsvLineToRecordProcessor(String jobId) {
        this.jobId = jobId;
    }

    @Override
    public DataRecordDto process(String line) throws Exception {
        int currentLine = lineCounter.incrementAndGet();
        
        // Validate line is not null or empty
        if (line == null || line.isBlank()) {
            log.warn("jobId={} line={}: Empty line skipped", jobId, currentLine);
            return null; // Skip empty lines
        }
        
        // Check for binary/control characters
        if (BINARY_PATTERN.matcher(line).find()) {
            throw BatchJobException.csvParseError(jobId, currentLine, 
                    "Line contains binary or control characters - file may be corrupted or wrong format");
        }
        
        // Check for unclosed quotes (simple heuristic)
        if (hasUnclosedQuote(line)) {
            throw BatchJobException.csvParseError(jobId, currentLine,
                    "Unclosed quote detected - CSV format is invalid");
        }
        
        // Parse the line
        String[] tokens = parseCsvLine(line);
        
        // Validate column count consistency
        if (expectedColumnCount < 0) {
            expectedColumnCount = tokens.length;
            log.debug("jobId={}: First data row has {} columns", jobId, expectedColumnCount);
        } else if (tokens.length != expectedColumnCount) {
            throw BatchJobException.csvParseError(jobId, currentLine,
                    String.format("Column count mismatch: expected %d columns but found %d", 
                            expectedColumnCount, tokens.length));
        }
        
        // Build the record
        Map<String, String> fields = new LinkedHashMap<>();
        for (int i = 0; i < tokens.length; i++) {
            String value = tokens[i].trim();
            // Remove surrounding quotes if present
            if (value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
                value = value.substring(1, value.length() - 1);
            }
            fields.put("col" + (i + 1), value);
        }
        
        return new DataRecordDto(jobId, currentLine, fields);
    }
    
    /**
     * Simple check for unclosed quotes.
     */
    private boolean hasUnclosedQuote(String line) {
        boolean inQuote = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                // Check for escaped quote
                if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    i++; // Skip escaped quote
                } else {
                    inQuote = !inQuote;
                }
            }
        }
        return inQuote; // If still in quote at end, it's unclosed
    }
    
    /**
     * Parse CSV line respecting quoted fields.
     */
    private String[] parseCsvLine(String line) {
        java.util.List<String> tokens = new java.util.ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuote = false;
        
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            
            if (c == '"') {
                if (inQuote && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++; // Skip escaped quote
                } else {
                    inQuote = !inQuote;
                    current.append(c);
                }
            } else if (c == ',' && !inQuote) {
                tokens.add(current.toString());
                current = new StringBuilder();
            } else {
                current.append(c);
            }
        }
        tokens.add(current.toString());
        
        return tokens.toArray(new String[0]);
    }
}
