# ProjectLens notifications

Student, Faculty, and Admin portals share an inbox, header bell, and notification preferences. The bell opens recent notifications and links to the full inbox. The inbox supports search, category, priority and date filters, pagination, read/unread status, and archive/restore. Archived items remain in MySQL. They are excluded from the unread count until restored.

## Events

| Workflow | Notifications |
| --- | --- |
| Accounts and groups | Student registration, faculty signup and decisions, group assignment and changes, roster updates, guide assignment and reassignment, student membership requests and decisions |
| Projects and reviews | Title submission, faculty draft save, published/updated marks, feedback, all required reviews completed |
| Files and AI | PDF or ZIP submission and replacement, eligibility, evaluation started/completed/failed, moderation, recommendation rejected, result published/updated |
| Administration | Import summaries and issues, rubric creation and updates, draft/scheduled/published announcements |

Review notifications go to the members authorized for the project even if they registered separately. Students receive group review marks only once published. AI progress messages contain no unapproved AI marks. The existing student portal approval gate still controls access to the student inbox.

## Storage and delivery

- `V11__notifications.sql` adds the outbox (`notification_events`), individual deliveries (`notifications`), and category preferences (`notification_preferences`). Deliveries reference a recipient account, an optional sender account, and their originating outbox event. A unique event/recipient pair protects against duplicate delivery. Group numbers use the existing integer allocation type. Project and group references can remain in historical notifications after the original record is removed.
- `V12__notification_announcements.sql` adds announcement drafts and publishing state, plus an audience table that links selected accounts to announcements. Division, year, and group audiences are resolved from current allocations when the announcement is published.
- Java services enqueue events in the business transaction. The worker inserts deliveries in a separate transaction and retries failed deliveries with backoff. It sends a refresh signal to the affected accounts after delivery commits. MySQL is the source of truth for inbox data and unread counts.
- The browser authenticates the event stream with its existing authorization header, reconnects after a drop, and reloads the inbox from the API. Periodic refresh covers stream interruptions and multiple backend instances.

## API

All inbox calls operate on the authenticated account. Requesting another user's notification ID returns 404.

| Endpoint | Purpose |
| --- | --- |
| `GET /api/notifications` | List items using zero-based `page`, `size` (1–100), `status` (`ALL`, `UNREAD`, `ARCHIVED`), optional `category`, `priority`, `query`, `from` and `to` (inclusive ISO dates in the academic timezone) |
| `GET /api/notifications/unread-count` | Get active unread count |
| `GET /api/notifications/{id}` | Get an owned notification |
| `PATCH /api/notifications/{id}/{action}` | Change one item with `read`, `unread`, `archive`, or `restore` |
| `PATCH /api/notifications/read-all` | Mark the active inbox as read |
| `GET /api/notifications/preferences` | Get category defaults and saved preferences |
| `PUT /api/notifications/preferences` | Save one category using `category`, `inAppEnabled`, and `reminderEnabled` |
| `GET /api/notifications/stream` | Authenticated server-sent refresh events |
| `GET /api/admin/announcements`, `GET /api/admin/announcements/accounts` | Browse announcements or find recipient accounts |
| `POST /api/admin/announcements`, `PUT /api/admin/announcements/{id}` | Create or edit a draft |
| `POST /api/admin/announcements/{id}/publish`, `POST /api/admin/announcements/{id}/unschedule` | Publish now, schedule a future release, or return a scheduled announcement to draft |

## Configuration and current workflow boundaries

| Spring property | Default |
| --- | --- |
| `projectlense.notifications.processing-delay-ms` | `2000` |
| `projectlense.notifications.processing-initial-delay-ms` | `2000` |
| `projectlense.notifications.announcement-scheduler-enabled` | `true` |
| `projectlense.notifications.announcement-scheduler-delay-ms` | `30000` |
| `projectlense.notifications.timezone` | `Asia/Kolkata` |
| `projectlense.notifications.reminder-cron` | `0 0 * * * *` |
| `projectlense.notifications.reminder-days` | `7,3,1,0` |

Provide a `NotificationDeadlineSource` Spring bean when a workflow stores its due dates. Return only actions still pending, with the current due date and authorized recipient IDs. The scheduler emits a single delivery per recipient, due date, and interval, plus one missed-deadline alert. Optional reminders use the category preferences, and missed deadlines use the required Deadline category. The current project has no persisted academic deadline or review schedule workflow, so no reminder is emitted automatically from those modules yet. Administrators can publish dated deadline announcements.

Separate project title approval/revision and faculty submission acceptance/resubmission-request workflows do not exist in the current app. The notification system reports actual title submissions and replacement uploads. Optional email is disabled. Existing AI scoring and final approval remain in their current workflow.

## Run and verify

1. Run MySQL and start the Spring Boot backend with the usual project settings. Flyway applies V11 and V12.
2. Run the frontend and sign in. Open the bell or **Notifications** in the sidebar.
3. From **Admin → Announcements**, save a draft and publish it to a selected account. Confirm it arrives only in that account, the badge updates without refreshing, and archive/restore updates the unread count.
4. On a project with approved group members, save a draft review and submit it. Confirm the members receive the published marks, then read the alert as one member and verify the second member's alert stays unread.

## Changed files

New files in `backend/src/main/java/com/projectlense/api/notification/`

- Inbox and delivery: `Notification.java`, `NotificationRepository.java`, `NotificationController.java`, `NotificationService.java`, `NotificationDtos.java`, `NotificationStream.java`, `NotificationCategory.java`, `NotificationPriority.java`, `NotificationType.java`
- Queue and preferences: `NotificationEvent.java`, `NotificationEventRepository.java`, `NotificationEventProcessor.java`, `NotificationPreference.java`, `NotificationPreferenceRepository.java`
- Announcements and reminders: `Announcement.java`, `AnnouncementController.java`, `AnnouncementRepository.java`, `AnnouncementService.java`, `NotificationDeadlineSource.java`, `NotificationReminderScheduler.java`

New frontend files are `contexts/NotificationContext.jsx`, `components/notifications/{NotificationBell.jsx,NotificationItem.jsx,notificationDisplay.js,useNotificationList.js}`, `pages/shared/{NotificationCenter.jsx,NotificationPreferences.jsx}` and `pages/admin/Announcements.jsx`. The two SQL migrations are listed above.

Existing files updated

- Backend configuration: `SecurityConfig.java`, `WebConfig.java`
- Backend queries: `AiEvaluationRepository.java`, `ProjectSubmissionRepository.java`
- Workflow events: `AuthService.java`, `FacultyAccountRequestService.java`, `StudentGroupAllocationService.java`, `StudentGroupApprovalService.java`, `ProjectLifecycleService.java`, `ProjectReviewService.java`, `ProjectSubmissionService.java`, `AiEvaluationPersistenceService.java`, `AiEvaluationWorkflowService.java`, `ImportService.java`, `RubricService.java`
- Verification: `ProjectApiIntegrationTest.java`
- Frontend integration: `App.jsx`, `DashboardLayout.jsx`, `StudentApprovalGate.jsx`, `navigation.js`, `api.js`
