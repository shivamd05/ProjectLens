# Database

Create the MySQL database with:

```sql
CREATE DATABASE projectlens CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

The canonical schema migrations are the Flyway scripts in `backend/src/main/resources/db/migration/`. They stay with the Spring Boot application because Flyway loads them from the backend classpath at startup. Keep future schema changes as new versioned migrations in that directory; do not edit migrations that have already been applied to a database.

No separate `schema.sql` is maintained, to avoid creating a second schema source of truth. Connection settings belong in the ignored `backend/.env` file, based on `backend/.env.example`.

## Student and group allocation, 2026-2027

`allocation_2026_2027_review.csv` is a review copy extracted from the official six-page group list. It contains 196 students in 50 groups across divisions A, B and C, with 11 distinct guide names. Rows 133, 191 and 192 contain only `BECO2627` in the PDF roll-number column; their division and full roll number remain blank and those rows must be verified by an administrator. The names, groups and guides remain as printed.

Start the backend to apply `V5__student_group_allocation.sql` through Flyway. In the Admin portal, open **Student & Group Allocation**, upload the review CSV, inspect the preview, then confirm valid rows. The three flagged rows are excluded until corrected. No allocation data is inserted by the migration. Existing student accounts are linked manually through the allocation edit form because user registration does not collect a verified roll number. Faculty accounts with an exact matching name are linked automatically on creation of an allocation; an admin can select a faculty account when editing.

To regenerate the review CSV from the original PDF, install `pypdf` and run `python database/extract_allocation_preview.py "path/to/total groups.pdf"` from the repository root. Always compare the output with the PDF before confirming import.
