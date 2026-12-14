package hei.school;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class CsvExportTest {

    @Mock
    private GradeExport gradeExport;

    @InjectMocks
    private CsvExport csvExport;

    @Test
    void export_returnsCsvAttachmentWithTheExpectedHeaders() {
        when(gradeExport.toCsv()).thenReturn("reference;etudiant\n");

        ResponseEntity<String> response = csvExport.export();

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType().toString()).contains("text/csv");
        assertThat(response.getHeaders().getContentDisposition().getFilename())
                .isEqualTo("notes-kilasy.csv");
        assertThat(response.getBody()).isEqualTo("reference;etudiant\n");
    }
}
