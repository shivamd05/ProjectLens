package com.projectlense.api.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public final class AllocationDtos {
    private AllocationDtos() {}
    public record AllocationRequest(
            @NotBlank @Size(max = 50) String rollNumber,
            @NotBlank @Size(max = 255) String studentName,
            @NotBlank @Size(max = 10) String division,
            @NotBlank @Size(max = 100) String branch,
            @NotBlank @Size(max = 20) String academicYear,
            @NotNull @Positive Integer groupNumber,
            @NotBlank @Size(max = 255) String facultyGuideName,
            String facultyGuideId,
            String studentUserId) {}
    public record ImportRequest(@NotEmpty List<AllocationRequest> records) {}
}
