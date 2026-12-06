package service;

/**
 * Helper for building standardized audit log notes.
 */
public class AuditNoteBuilder {

    private AuditNoteBuilder() {
    }

    public static String buildNote(String action, int contractId, String detail) {
        String safeAction = action != null ? action.trim() : "UNKNOWN";
        String safeDetail = detail != null ? detail.trim() : "";
        return "[" + safeAction + "] Contract #" + contractId + (safeDetail.isEmpty() ? "" : " - " + safeDetail);
    }
}
