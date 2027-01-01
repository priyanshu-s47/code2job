package com.code2job.code2job.resume;

import com.code2job.code2job.resume.Section.Custom;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/resume")
public class ResumeController {

    public record DraftRequest(
            @NotBlank(message = "Write a few lines about yourself first.") @Size(max = 20_000, message = "Keep your notes under 20,000 characters.") String notes,
            @Size(max = 200, message = "Keep the role short.") String targetRole) {
    }

    public record ImproveRequest(
            @NotBlank(message = "There is no text to improve yet.") @Size(max = 3000, message = "Keep the text under 3,000 characters.") String text,
            @Size(max = 200, message = "Keep the role short.") String targetRole) {
    }

    public record ExportRequest(
            @NotNull(message = "The resume is missing.") @Valid Resume resume,
            @Size(max = 10, message = "Keep it to 10 extra sections.") List<@Valid Custom> custom,
            @NotNull(message = "Choose a template.") @Valid Design design) {

        public ExportRequest {
            custom = custom == null ? List.of() : custom;
        }
    }

    private final ResumeService service;
    private final PdfExporter pdf;
    private final WordExporter word;

    public ResumeController(ResumeService service, PdfExporter pdf, WordExporter word) {
        this.service = service;
        this.pdf = pdf;
        this.word = word;
    }

    @PostMapping("/draft")
    public ResumeService.Draft draft(@Valid @RequestBody DraftRequest request) {
        return service.draft(request.notes(), request.targetRole());
    }

    @PostMapping("/improve")
    public ResumeService.Suggestions improve(@Valid @RequestBody ImproveRequest request) {
        return service.improve(request.text(), request.targetRole());
    }

    @PostMapping("/read-file")
    public Map<String, String> readFile(@RequestParam MultipartFile file) throws IOException {
        return Map.of("text", FileText.read(file.getOriginalFilename(), file.getBytes()));
    }

    @PostMapping("/pdf")
    public ResponseEntity<byte[]> pdf(@Valid @RequestBody ExportRequest request) {
        Resume resume = named(request.resume());
        return download(pdf.export(resume, request.custom(), request.design()).file(), resume, "pdf", "application/pdf");
    }

    @PostMapping("/docx")
    public ResponseEntity<byte[]> word(@Valid @RequestBody ExportRequest request) {
        Resume resume = named(request.resume());
        return download(word.export(resume, request.custom(), request.design()), resume, "docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document");
    }

    private static Resume named(Resume resume) {
        Resume clean = resume.clean();
        if (clean.fullName().isEmpty()) {
            throw new IllegalArgumentException("Add your name before you download.");
        }
        return clean;
    }

    private static ResponseEntity<byte[]> download(byte[] file, Resume resume, String extension, String type) {
        String name = resume.fullName().replaceAll("[^\\p{L}\\p{M}\\p{N}]+", "-") + "-Resume." + extension;
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(type))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(name, java.nio.charset.StandardCharsets.UTF_8).build().toString())
                .body(file);
    }
}
