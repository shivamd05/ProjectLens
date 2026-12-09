package com.projectlense.api.notification;

public enum NotificationCategory {
    GROUP_ALLOCATION, GUIDE_ALLOCATION, PROJECT_TITLE, APPROVAL, REVIEW_SCHEDULE, REVIEW_MARKS,
    PROJECT_SUBMISSION, AI_EVALUATION, FACULTY_FEEDBACK, DEADLINE, FINAL_RESULT, ANNOUNCEMENT,
    DATA_IMPORT, SYSTEM, SECURITY, ERROR;

    public boolean essential() {
        return switch (this) {
            case GROUP_ALLOCATION, GUIDE_ALLOCATION, PROJECT_TITLE, APPROVAL, REVIEW_MARKS,
                    FINAL_RESULT, DEADLINE, SECURITY, ERROR -> true;
            default -> false;
        };
    }
}
