import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.*;
import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

public class PriceLoader {
    public static void main(String[] args) throws Exception {
        String url = System.getenv().getOrDefault(
                "DB_URL", "jdbc:postgresql://localhost:5432/marketdata");
        String user = System.getenv().getOrDefault("DB_USER", "postgres");
        String password = System.getenv("DB_PASSWORD");

        if (password == null || password.isBlank()) {
            throw new IllegalStateException(
                    "Set DB_PASSWORD in IntelliJ's Run Configuration first.");
        }

        try (Connection conn = DriverManager.getConnection(url, user, password);
             DirectoryStream<Path> files =
                     Files.newDirectoryStream(Path.of("data"), "*.csv")) {
            for (Path file : files) {
                String symbol = file.getFileName().toString()
                        .replace(".csv", "").toUpperCase();
                loadFile(conn, symbol, file);
            }
        }
    }

    static Map<String, Integer> headerIndex(String headerLine) {
        Map<String, Integer> columns = new HashMap<>();
        String[] names = headerLine.replace("\uFEFF", "").split(",");
        for (int i = 0; i < names.length; i++) {
            columns.put(names[i].replace("\"", "").trim().toLowerCase(), i);
        }
        return columns;
    }

    static void loadFile(Connection conn, String symbol, Path file)
            throws IOException, SQLException {
        List<String> lines = Files.readAllLines(file);
        Map<String, Integer> columns = headerIndex(lines.get(0));

        int date = idx(columns, "date");
        int open = idx(columns, "open");
        int high = idx(columns, "high");
        int low = idx(columns, "low");
        int close = idx(columns, "close", "close/last");
        int volume = idx(columns, "volume");

        String sql = """
                INSERT INTO prices
                    (symbol, trade_date, open_price, high_price, low_price, close_price, volume)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (symbol, trade_date) DO NOTHING
                """;

        int loaded = 0;
        int skipped = 0;

        try (PreparedStatement statement = conn.prepareStatement(sql)) {
            for (String line : lines.subList(1, lines.size())) {
                if (line.isBlank()) continue;

                String[] values = line.split(",", -1);
                try {
                    statement.setString(1, symbol);
                    statement.setDate(2,
                            java.sql.Date.valueOf(parseDate(values[date])));
                    statement.setBigDecimal(3, money(values[open]));
                    statement.setBigDecimal(4, money(values[high]));
                    statement.setBigDecimal(5, money(values[low]));
                    statement.setBigDecimal(6, money(values[close]));
                    statement.setLong(7, Long.parseLong(
                            values[volume].replace("\"", "")
                                    .replace(",", "").trim()));
                    statement.addBatch();
                    loaded++;
                } catch (RuntimeException e) {
                    skipped++;
                    System.out.println("Skipping row: " + line);
                }
            }
            statement.executeBatch();
        }

        System.out.println(symbol + ": " + loaded + " rows loaded, "
                + skipped + " skipped");
    }

    static int idx(Map<String, Integer> columns, String... names) {
        for (String name : names) {
            if (columns.containsKey(name)) return columns.get(name);
        }
        throw new IllegalArgumentException(
                "CSV is missing a column: " + String.join(" or ", names));
    }

    static BigDecimal money(String value) {
        return new BigDecimal(value.replace("$", "").replace("\"", "")
                .replace(",", "").trim());
    }

    static LocalDate parseDate(String value) {
        String date = value.replace("\"", "").trim();
        try {
            return LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            return LocalDate.parse(date,
                    DateTimeFormatter.ofPattern("MM/dd/uuuu"));
        }
    }
}

