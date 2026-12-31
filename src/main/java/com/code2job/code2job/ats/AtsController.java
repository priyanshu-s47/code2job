package com.code2job.code2job.ats;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AtsController {

    public record AtsRequest(
            @NotBlank(message = "Add your resume first.") @Size(max = 20_000, message = "That resume is too long. Keep it under 20,000 characters.") String resume,
            @NotBlank(message = "Paste the job description.") @Size(max = 20_000, message = "That job description is too long. Keep it under 20,000 characters.") String jobDescription) {
    }

    private final AtsService service;

    public AtsController(AtsService service) {
        this.service = service;
    }

    @PostMapping("/api/ats/analyze")
    public AtsService.Report analyze(@Valid @RequestBody AtsRequest request) {
        return service.compare(request.resume(), request.jobDescription());
    }
}
