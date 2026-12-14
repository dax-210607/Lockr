package service;

import MODEL.LedgerEntry;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;

public class CsvExporter {

    public static String exportLedgerToCsv(List<LedgerEntry> entries, String fileName) throws IOException {
        try (PrintWriter out = new PrintWriter(new FileWriter(fileName))) {
            out.println("Entry_ID,Timestamp,Action,Contract_ID,User_ID,Amount,Fee,Description");
            for (LedgerEntry e : entries) {
                String timestamp = e.getTimestamp() != null ? e.getTimestamp().toString() : "";
                String contractId = e.getContractId() > 0 ? String.valueOf(e.getContractId()) : "";
                String userId = e.getUserId() > 0 ? String.valueOf(e.getUserId()) : "";
                out.printf("%d,%s,%s,%s,%s,%.2f,%.2f,%s%n",
                        e.getEntryId(),
                        escapeCsv(timestamp),
                        escapeCsv(e.getAction()),
                        contractId,
                        userId,
                        e.getAmount(),
                        e.getFee(),
                        escapeCsv(e.getDescription()));
            }
        }
        return fileName;
    }

    private static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
