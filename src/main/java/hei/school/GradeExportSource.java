package hei.school;

import java.util.List;

/**
 * Client-specific view of submissions, used by the registrar's export.
 */
public interface GradeExportSource {

    List<GradeExportRow> findAllForExport();
}
