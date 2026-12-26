import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MilkSlipPricer {

    public static void main(String[] args) {
        String filePath = args.length > 0 ? args[0] : "starter/data/golden_cases.csv";
        Path path = Path.of(filePath);

        if (!Files.exists(path)) {
            System.err.println("File not found: " + path.toAbsolutePath());
            System.err.println("Usage: java MilkSlipPricer [path/to/golden_cases.csv]");
            return;
        }

        List<String[]> acceptedRows = new ArrayList<>();
        List<String[]> refusedRows = new ArrayList<>();
        Map<String, Integer> col = new HashMap<>();

        try (BufferedReader reader = Files.newBufferedReader(path)) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                System.err.println("CSV file is empty.");
                return;
            }

            List<String> headers = parseCsvLine(headerLine);
            for (int i = 0; i < headers.size(); i++) {
                col.put(headers.get(i).trim().toLowerCase(), i);
            }

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                List<String> fields = parseCsvLine(line);
                String[] row = fields.toArray(new String[0]);
                String status = get(row, col, "status").toUpperCase();

                if ("ACCEPTED".equals(status)) {
                    acceptedRows.add(row);
                } else {
                    refusedRows.add(row);
                }
            }
        } catch (IOException e) {
            System.err.println("Error reading CSV: " + e.getMessage());
            return;
        }

        System.out.println("=== ACCEPTED SLIPS (" + acceptedRows.size() + ") ===");
        System.out.printf("%-6s | %-10s | %-10s | %-10s | %-10s | %s%n",
                "ID", "Litres", "Rate", "Computed", "Expected", "Result");
        System.out.println("---------------------------------------------------------------------");

        BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        int okCount = 0;

        for (String[] row : acceptedRows) {
            String id = getFirstAvailable(row, col, "id", "case_id", "slip_id");
            String litresRaw = getFirstAvailable(row, col, "litres", "liters", "quantity", "qty");
            String rateRaw = getFirstAvailable(row, col, "expected_rate", "rate");
            String expectedRaw = get(row, col, "expected_amount");

            // Round litres to 1 decimal, multiply by rate, round amount to 2 decimals (HALF_UP)
            BigDecimal litres = new BigDecimal(litresRaw).setScale(1, RoundingMode.HALF_UP);
            BigDecimal rate = new BigDecimal(rateRaw);
            BigDecimal computed = litres.multiply(rate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal expected = new BigDecimal(expectedRaw).setScale(2, RoundingMode.HALF_UP);

            boolean match = computed.compareTo(expected) == 0;
            String verdict = match ? "OK" : "WRONG";
            if (match) {
                okCount++;
            }

            total = total.add(computed);

            System.out.printf("%-6s | %-10s | %-10s | %-10s | %-10s | %s%n",
                    id, litres.toPlainString(), rate.toPlainString(),
                    computed.toPlainString(), expected.toPlainString(), verdict);
        }

        System.out.println("---------------------------------------------------------------------");
        System.out.println("Accepted count : " + acceptedRows.size());
        System.out.println("OK count       : " + okCount + " / " + acceptedRows.size());
        System.out.println("TOTAL AMOUNT   : " + total.toPlainString());
        System.out.println();

        System.out.println("=== REFUSED SLIPS (" + refusedRows.size() + ") ===");
        System.out.printf("%-6s | %-12s | %s%n", "ID", "Status", "Why");
        System.out.println("---------------------------------------------------------------------");

        for (String[] row : refusedRows) {
            String id = getFirstAvailable(row, col, "id", "case_id", "slip_id");
            String status = get(row, col, "status");
            String why = get(row, col, "why");
            System.out.printf("%-6s | %-12s | %s%n", id, status, why);
        }
    }

    private static String get(String[] row, Map<String, Integer> col, String name) {
        Integer idx = col.get(name.toLowerCase());
        if (idx == null || idx >= row.length) {
            return "";
        }
        return row[idx].trim();
    }

    private static String getFirstAvailable(String[] row, Map<String, Integer> col, String... names) {
        for (String name : names) {
            if (col.containsKey(name.toLowerCase())) {
                return get(row, col, name);
            }
        }
        return "";
    }

    // Handles quoted CSV fields containing commas
    private static List<String> parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                result.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        result.add(current.toString());
        return result;
    }
}
