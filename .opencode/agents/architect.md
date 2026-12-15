@architect Design the architecture for a native Android schedule application in Java 17 (SOLID + Clean Architecture + MVVM + Room + XML/ViewBinding) strictly following `AGENTS.md`.

Additional Constraint:
- Use strictly free, open-source libraries (e.g., Apache 2.0, MIT, BSD). Do NOT propose paid SDKs, commercial libraries, or dependencies requiring paid licenses.

Functional Requirements:
1. Daily Recurring Schedule (Template):
    - Users can create, edit, delete, and toggle daily recurring schedule events (`title`, `startTime`, `endTime`, `isEnabled`).
2. Calendar & Date-Specific Override Events:
    - Users can select a specific date from a calendar and add a date-specific event (`date`, `title`, `startTime`, `endTime`) representing busy/override time on that day.
    - Override / Precedence Rule: For any given `LocalDate`, the effective daily schedule merges enabled daily recurring events and date-specific events. Date-specific events take priority and override/trim overlapping intervals of recurring events ONLY on that specific date (leaving non-overlapping time slices of the recurring event intact, and leaving all other days unaffected).
3. Event Start Notifications:
    - Whenever an event in the effective schedule reaches its `startTime`, the user must receive a local Android notification (handling Android 13+ `POST_NOTIFICATIONS` permission, exact/inexact alarm scheduling, and automatic rescheduling whenever recurring rules or date-specific events change or on device reboot).

Deliverables (DO NOT create or edit any source files yet):
1. Inspect the existing project structure, package name, and `app/build.gradle.kts` dependencies.
2. Propose the exact package and class layout across `domain/`, `data/`, and `ui/` adhering strictly to SOLID principles (especially SRP, OCP, and DIP) and the free-library constraint.
3. Define the pure Java domain models, repository & scheduler interfaces, Room `@Entity`/`@Dao` schemas, the interval-splitting/override resolution algorithm, and the notification scheduling mechanism.
4. Detail key edge cases (full vs. partial overlap of a recurring slot by one or multiple date overrides, adjacent intervals like 10:00–11:00 and 11:00–12:00, invalid `endTime <= startTime`, empty days, off-main-thread execution).
5. Provide a step-by-step vertical-slice implementation checklist for the coding agent.