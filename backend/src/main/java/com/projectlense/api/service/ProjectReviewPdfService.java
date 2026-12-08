package com.projectlense.api.service;

import com.projectlense.api.entity.UserEntity;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;

@Service
public class ProjectReviewPdfService {
    private final ProjectReviewService reviews;
    private final ProjectAccessService access;
    public ProjectReviewPdfService(ProjectReviewService reviews, ProjectAccessService access) {
        this.reviews = reviews; this.access = access;
    }

    @SuppressWarnings("unchecked")
    public byte[] render(String projectId, Integer recordId, UserEntity user) {
        access.requireFacultyGuideOrAdmin(projectId, user);
        Map<String, Object> review = reviews.list(projectId, user).stream()
                .filter(item -> recordId.equals(item.get("recordId"))).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review sheet not found"));
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth()));
            document.addPage(page);
            try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                PDType1Font normal = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
                PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
                float y = 560;
                y = line(stream, bold, 14, 45, y, "D. Y. Patil College of Engineering, Akurdi, Pune-44");
                y = line(stream, normal, 11, 45, y, "Computer Engineering Department");
                y = line(stream, normal, 10, 45, y, "Academic Year " + review.get("academicYear") + " (Semester-" + review.get("semester") + ")");
                y = line(stream, bold, 12, 45, y - 6, "B.E PROJECT REVIEW EVALUATION SHEET - " + review.get("name"));
                y = line(stream, normal, 10, 45, y - 5, "Group: " + review.get("groupNumber") + "   Division: " + review.get("division")
                        + "   Guide: " + review.get("guideName") + "   Status: " + review.get("status"));
                y = line(stream, normal, 10, 45, y, "Project: " + review.get("projectTitle"));
                y = line(stream, normal, 10, 45, y, "Review date: " + review.get("reviewDate"));
                y = line(stream, bold, 10, 45, y - 8, "GROUP MEMBERS");
                int index = 1;
                for (Map<String, Object> member : (List<Map<String, Object>>) review.get("groupMembers")) {
                    y = line(stream, normal, 9, 55, y, index++ + ".  " + member.get("rollNumber") + "  " + member.get("studentName"));
                }
                y = line(stream, bold, 10, 45, y - 8, "EVALUATION CRITERIA                         MAX       AWARDED");
                index = 1;
                for (Map<String, Object> criterion : (List<Map<String, Object>>) review.get("criteria")) {
                    String name = String.valueOf(criterion.get("label"));
                    y = line(stream, normal, 9, 55, y, String.format("%d. %-76s %5s      %5s", index++, name,
                            criterion.get("maximumMarks"), criterion.get("awardedMarks") == null ? "-" : criterion.get("awardedMarks")));
                }
                y = line(stream, bold, 10, 45, y - 4, "TOTAL: " + review.get("marksObtained") + " / " + review.get("maxMarks"));
                if (review.get("synopsisSubmitted") != null) y = line(stream, normal, 9, 45, y, "Synopsis submitted: " + (Boolean.TRUE.equals(review.get("synopsisSubmitted")) ? "Yes" : "No"));
                if (review.get("fieldVisitDone") != null) y = line(stream, normal, 9, 45, y, "Field visit done: " + (Boolean.TRUE.equals(review.get("fieldVisitDone")) ? "Yes" : "No"));
                if (review.get("researchPapersReviewed") != null) y = line(stream, normal, 9, 45, y, "Research papers reviewed: " + review.get("researchPapersReviewed"));
                String feedback = String.valueOf(review.get("feedback") == null ? "" : review.get("feedback"));
                if (!feedback.isBlank()) y = line(stream, normal, 9, 45, y - 4, "Faculty feedback: " + feedback.substring(0, Math.min(110, feedback.length())));
                line(stream, normal, 9, 45, Math.min(y - 36, 75), "Faculty guide signature: ____________________     Panel member signature: ____________________");
            }
            document.save(bytes);
            return bytes.toByteArray();
        } catch (IOException e) { throw new IllegalStateException("Could not generate review sheet", e); }
    }

    private static float line(PDPageContentStream stream, PDType1Font font, int size,
            float x, float y, String text) throws IOException {
        if (y < 35) throw new IOException("Review sheet exceeds one page");
        stream.beginText(); stream.setFont(font, size); stream.newLineAtOffset(x, y);
        stream.showText(text.replaceAll("[^\\x20-\\x7E]", "?")); stream.endText();
        return y - (size + 5);
    }
}
