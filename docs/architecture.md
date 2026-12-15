# MitaSchedule — Architecture Design

Single source of truth for package layout, domain contracts, database schema, and vertical-slice implementation order.

## 1. Project Inspection

| Item | Current value |
|---|---|
| Namespace / applicationId | `com.mita.schedule` |
| Java package root | `com.mita.schedule` |
| compileSdk / targetSdk / minSdk | 35 / 35 / **24** |
| Java source/target | **11** (must become 17 per `AGENTS.md`) |
| AGP / Gradle catalog | AGP 8.9.0, `gradle/libs.versions.toml` |
| Existing deps | appcompat 1.8.0, material 1.14.0, activity 1.13.0, constraintlayout 2.2.2, junit 4.13.2, espresso 3.7.0 |
| Missing deps | Room, Lifecycle ViewModel/LiveData, RecyclerView (direct), Fragment (direct), core, core-library desugaring |
| Existing code | `MainActivity` (EdgeToEdge + "Hello World"), `activity_main.xml`, `ExampleUnitTest`; no `Application` class, no `domain/`, `data/`, `ui/` packages |
| Theme | `Theme.Material3.DayNight.NoActionBar` — compatible with `MaterialDatePicker` / `MaterialTimePicker` |
| DI | none; no Hilt plugin, no kapt |

Key implications:
- **Java 17 bump required**: `compileOptions` currently 11.
- **minSdk 24 < 26** ⇒ `java.time` is not native on API 24–25 ⇒ enable **core library desugaring** (`com.android.tools:desugar_jdk_libs`).
- No Room ⇒ add `annotationProcessor` (Java-only project; no kapt/KSP).
- All proposed libraries are Apache 2.0 (free OSS, license-compliant): Room 2.7.2, Lifecycle 2.9.1, Core 1.16.0, RecyclerView 1.4.0, Fragment 1.8.6, desugar_jdk_libs 2.1.5 (use latest stable patch at implementation time).

**DI decision: manual `AppContainer`** (composition root), not Hilt. Hilt would add a Gradle plugin + kapt pipeline for a 2-screen Java app; manual constructor injection fully satisfies DIP and keeps `assembleDebug` fast and deterministic.

### Gradle changes (Slice 0)

`gradle/libs.versions.toml` additions:

```toml
[versions]
room = "2.7.2"
lifecycle = "2.9.1"
core = "1.16.0"
recyclerview = "1.4.0"
fragment = "1.8.6"
desugarJdkLibs = "2.1.5"

[libraries]
androidx-core = { group = "androidx.core", name = "core", version.ref = "core" }
androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
androidx-room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
androidx-lifecycle-viewmodel = { group = "androidx.lifecycle", name = "lifecycle-viewmodel", version.ref = "lifecycle" }
androidx-lifecycle-livedata = { group = "androidx.lifecycle", name = "lifecycle-livedata", version.ref = "lifecycle" }
androidx-recyclerview = { group = "androidx.recyclerview", name = "recyclerview", version.ref = "recyclerview" }
androidx-fragment = { group = "androidx.fragment", name = "fragment", version.ref = "fragment" }
desugar-jdk-libs = { group = "com.android.tools", name = "desugar_jdk_libs", version.ref = "desugarJdkLibs" }
```

`app/build.gradle.kts`:

```kotlin
android {
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    defaultConfig {
        javaCompileOptions {
            annotationProcessorOptions {
                arguments += mapOf("room.schemaLocation" to "$projectDir/schemas")
            }
        }
    }
}
dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.room.runtime)
    annotationProcessor(libs.androidx.room.compiler)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.livedata)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.fragment)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
}
```

## 2. Package & Class Layout

```
com.mita.schedule
├─ MitaScheduleApplication.java          Application: build AppContainer, notification channel, startup refresh
├─ MainActivity.java                     Single activity: bottom nav, POST_NOTIFICATIONS launcher
├─ di/
│  ├─ AppContainer.java                  Composition root (all wiring; DIP)
│  └─ ViewModelFactory.java              ViewModelProvider.Factory for DailyScheduleViewModel + CalendarViewModel
├─ domain/                               Pure Java. No android.*, no Room, no LiveData.
│  ├─ common/
│  │  ├─ Cancellable.java                One-method unsubscribe handle (ISP)
│  │  ├─ DataListener.java               One-method observer (ISP)
│  │  └─ TitleRules.java                 Shared title trim/length invariants (models + validator)
│  ├─ model/
│  │  ├─ DailyEvent.java                 Immutable recurring template
│  │  ├─ DateOverrideEvent.java          Immutable date-specific busy event
│  │  ├─ EffectiveEvent.java             Resolved interval with provenance (DAILY/OVERRIDE)
│  │  ├─ DaySchedule.java                Effective events for one LocalDate
│  │  ├─ TimeRange.java                  Half-open [start, end) value object
│  │  └─ Reminder.java                   Alarm payload: stable id, trigger LocalDateTime, title, times
│  ├─ repository/
│  │  ├─ DailyEventReader.java           Read contract (ISP)
│  │  ├─ DailyEventWriter.java           Write contract (ISP)
│  │  ├─ DateOverrideReader.java
│  │  └─ DateOverrideWriter.java
│  ├─ scheduler/
│  │  ├─ AlarmScheduler.java             Platform-agnostic alarm contract
│  │  ├─ ScheduledAlarmRegistry.java     Persisted set of scheduled reminder ids
│  │  └─ ScheduleRefresher.java          Non-blocking "recompute alarms" entry point
│  ├─ resolver/
│  │  ├─ OverlapPolicy.java              OCP seam: interval subtraction strategy
│  │  ├─ UnionSubtractPolicy.java        Default policy: subtract union of blockers
│  │  └─ EffectiveScheduleResolver.java  Pure merge algorithm for one date
│  ├─ validation/
│  │  ├─ ValidationException.java        Reason enum (TITLE_REQUIRED, INVALID_TIME_RANGE)
│  │  └─ EventValidator.java             Title/time invariants
│  └─ usecase/
│     ├─ daily/
│     │  ├─ CreateDailyEventUseCase.java
│     │  ├─ UpdateDailyEventUseCase.java
│     │  ├─ DeleteDailyEventUseCase.java
│     │  ├─ SetDailyEventEnabledUseCase.java
│     │  └─ ObserveDailyEventsUseCase.java
│     ├─ override/
│     │  ├─ CreateDateOverrideUseCase.java
│     │  ├─ UpdateDateOverrideUseCase.java
│     │  └─ DeleteDateOverrideUseCase.java
│     ├─ schedule/
│     │  ├─ GetEffectiveDayUseCase.java
│     │  ├─ GetEffectiveRangeUseCase.java
│     │  └─ ObserveEffectiveDayUseCase.java
│     └─ notification/
│        └─ RescheduleNotificationsUseCase.java
├─ data/                                 Room + Android platform implementations.
│  ├─ executors/AppExecutors.java        io pool, main executor, single-thread alarm executor
│  ├─ db/
│  │  ├─ AppDatabase.java                @Database v1, exportSchema = true
│  │  ├─ converter/TimeConverters.java   LocalTime <-> second-of-day, LocalDate <-> ISO string
│  │  ├─ dao/DailyEventDao.java
│  │  ├─ dao/DateOverrideDao.java
│  │  ├─ entity/DailyEventEntity.java
│  │  └─ entity/DateOverrideEntity.java
│  ├─ mapper/DailyEventMapper.java
│  ├─ mapper/DateOverrideMapper.java
│  ├─ repository/RoomDailyEventRepository.java   implements DailyEventReader + DailyEventWriter
│  ├─ repository/RoomDateOverrideRepository.java implements DateOverrideReader + DateOverrideWriter
│  └─ notification/
│     ├─ NotificationChannels.java        Creates channel "event_start" (idempotent)
│     ├─ NotificationPublisher.java       Builds/posts notifications, permission-guarded
│     ├─ AlarmManagerScheduler.java       AlarmManager impl of AlarmScheduler
│     ├─ ReminderIds.java                 Stable 31-bit hash + PendingIntent data URI helpers
│     ├─ ScheduledAlarmRegistryImpl.java  SharedPreferences-backed registry
│     ├─ ScheduleRefresherImpl.java       Serializes + coalesces refresh executions
│     ├─ AlarmReceiver.java               Posts notification, re-verifies, extends horizon
│     ├─ SystemEventReceiver.java         BOOT_COMPLETED, TIME_SET, TIMEZONE_CHANGED, MY_PACKAGE_REPLACED
│     └─ ExactAlarmPermissionReceiver.java ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
└─ ui/
   ├─ common/
   │  ├─ UiEvent.java                    One-shot event wrapper for LiveData
   │  ├─ TimeFormatter.java              LocalTime range formatting (locale-aware)
   │  ├─ NotificationPermissionCoordinator.java  POST_NOTIFICATIONS check/request
   │  └─ ExactAlarmPermissionPrompter.java       Snackbar + Settings deep link
   ├─ daily/
   │  ├─ DailyScheduleFragment.java
   │  ├─ DailyEventAdapter.java          ListAdapter + DiffUtil
   │  ├─ DailyEventEditDialogFragment.java
   │  └─ DailyScheduleViewModel.java
   └─ calendar/
      ├─ CalendarFragment.java
      ├─ EffectiveEventAdapter.java      ListAdapter + DiffUtil
      ├─ DateOverrideEditDialogFragment.java
      └─ CalendarViewModel.java
```

SOLID mapping:

| Principle | Where |
|---|---|
| SRP | `EffectiveScheduleResolver` only merges one date; `AlarmScheduler` only talks to AlarmManager; each use case performs exactly one business action (validate + persist + invalidate reminders); adapters only bind; ViewModels only expose state |
| OCP | `OverlapPolicy` — new overlap semantics (e.g., "override drops whole recurring slot") = new implementation, resolver untouched; `AlarmScheduler` — WorkManager/foreground impl can replace AlarmManager; new event sources can feed the resolver without modifying it |
| LSP | `Room*Repository` honors `CompletableFuture` contract (never throws synchronously); `UnionSubtractPolicy` guarantees slices ⊆ base and disjoint from blockers |
| ISP | Reader/Writer repositories split; `DataListener` / `Cancellable` single-method; `AlarmScheduler` vs `ScheduledAlarmRegistry` vs `ScheduleRefresher` are separate |
| DIP | Use cases and ViewModels depend only on `domain` interfaces; `data` implements them; wiring only in `AppContainer` |

Test tree:

```
app/src/test/java/com/mita/schedule/
├─ domain/model/DomainModelsTest.java
├─ domain/model/ReminderTest.java
├─ domain/resolver/EffectiveScheduleResolverTest.java
├─ domain/resolver/UnionSubtractPolicyTest.java
├─ domain/validation/EventValidatorTest.java
├─ domain/usecase/daily/CreateDailyEventUseCaseTest.java
├─ domain/usecase/notification/RescheduleNotificationsUseCaseTest.java
├─ data/db/converter/TimeConvertersTest.java
└─ data/mapper/MappersTest.java
```

## 3. Design Details

### 3.1 Domain models (pure Java, immutable, `@NonNull` annotated)

```java
public final class DailyEvent {
    private final long id;              // 0 = unsaved draft
    private final String title;
    private final LocalTime startTime;
    private final LocalTime endTime;
    private final boolean enabled;
    // ctor: requireNonNull title/start/end; title non-blank after trim;
    //       endTime.isAfter(startTime) or IllegalArgumentException (last-line guard)
    public static DailyEvent draft(String title, LocalTime start, LocalTime end, boolean enabled);
    public DailyEvent withId(long id);
    public DailyEvent withEnabled(boolean enabled);
    // getters, equals/hashCode (all fields), toString
}

public final class DateOverrideEvent {
    private final long id;              // 0 = unsaved draft
    private final LocalDate date;
    private final String title;
    private final LocalTime startTime;
    private final LocalTime endTime;
    public static DateOverrideEvent draft(LocalDate date, String title, LocalTime start, LocalTime end);
    public DateOverrideEvent withId(long id);
}

public final class TimeRange {          // half-open [start, end)
    public TimeRange(LocalTime start, LocalTime end); // throws if !end.isAfter(start)
    public LocalTime getStart();
    public LocalTime getEnd();
    public boolean overlaps(TimeRange other); // strict: start < other.end && other.start < end
}

public enum EffectiveSource { DAILY, OVERRIDE }

public final class EffectiveEvent {
    private final LocalDate date;
    private final String title;
    private final LocalTime startTime;
    private final LocalTime endTime;
    private final EffectiveSource source;
    private final long sourceId;        // DailyEvent.id or DateOverrideEvent.id
    public LocalDateTime startDateTime(); // LocalDateTime.of(date, startTime)
}

public final class DaySchedule {
    private final LocalDate date;
    private final List<EffectiveEvent> events; // unmodifiable, sorted
    public boolean isEmpty();
}

public final class Reminder {
    private final String reminderId;    // "daily:<rowId>:<yyyy-MM-dd>" | "override:<rowId>:<yyyy-MM-dd>"
    private final LocalDateTime triggerAt;
    private final String title;
    private final LocalTime startTime;
    private final LocalTime endTime;
    public static Reminder from(EffectiveEvent event);
}
```

`ValidationException` carries a `Reason` enum so UI maps it to a string resource:

```java
public final class ValidationException extends RuntimeException {
    public enum Reason { TITLE_REQUIRED, INVALID_TIME_RANGE }
    public Reason getReason();
}

public final class EventValidator {
    public static void requireValidTitle(@Nullable String title);        // non-null, trim non-empty, <=120 chars
    public static void requireValidTimeRange(@Nullable LocalTime s, @Nullable LocalTime e); // end.isAfter(start)
}
```

`TitleRules` (`domain/common`) owns the 120-character limit and trim normalization shared by the model constructors and `EventValidator`.

### 3.2 Repository interfaces

```java
public interface DailyEventReader {
    @NonNull CompletableFuture<List<DailyEvent>> getAll();
    @NonNull CompletableFuture<List<DailyEvent>> getEnabled();
    @NonNull Cancellable observeAll(@NonNull DataListener<List<DailyEvent>> listener);
}

public interface DailyEventWriter {
    @NonNull CompletableFuture<DailyEvent> create(@NonNull DailyEvent draft); // resolves assigned id
    @NonNull CompletableFuture<Void> update(@NonNull DailyEvent event);
    @NonNull CompletableFuture<Void> delete(long id);
    @NonNull CompletableFuture<Void> setEnabled(long id, boolean enabled);
}

public interface DateOverrideReader {
    @NonNull CompletableFuture<List<DateOverrideEvent>> getForDate(@NonNull LocalDate date);
    @NonNull CompletableFuture<List<DateOverrideEvent>> getBetween(@NonNull LocalDate startInclusive,
                                                                   @NonNull LocalDate endInclusive);
    @NonNull Cancellable observeForDate(@NonNull LocalDate date,
                                        @NonNull DataListener<List<DateOverrideEvent>> listener);
}

public interface DateOverrideWriter {
    @NonNull CompletableFuture<DateOverrideEvent> create(@NonNull DateOverrideEvent draft);
    @NonNull CompletableFuture<Void> update(@NonNull DateOverrideEvent event);
    @NonNull CompletableFuture<Void> delete(long id);
}

public interface Cancellable { void cancel(); }
public interface DataListener<T> { void onData(@NonNull T value); }
```

### 3.3 Scheduler interfaces (domain)

```java
public interface AlarmScheduler {
    void schedule(@NonNull Reminder reminder);          // idempotent per reminderId
    void cancel(@NonNull String reminderId);
    void cancelAll(@NonNull Collection<String> reminderIds); // unknown ids ignored
    boolean canScheduleExactAlarms();
}

public interface ScheduledAlarmRegistry {               // survives process death
    @NonNull Set<String> getScheduledReminderIds();     // defensive copy
    void save(@NonNull Set<String> reminderIds);
    void clear();
}

public interface ScheduleRefresher {
    void refreshAsync();                                // non-blocking, safe from main/receiver threads
}
```

### 3.4 Use cases (signatures + behavior)

```java
public final class CreateDailyEventUseCase {
    public CreateDailyEventUseCase(DailyEventWriter writer, ScheduleRefresher refresher);
    public CompletableFuture<DailyEvent> execute(String title, LocalTime start, LocalTime end);
    // validate -> writer.create -> on success refresher.refreshAsync(); future completes with saved event
}
public final class UpdateDailyEventUseCase { /* execute(long id, title, start, end, enabled) */ }
public final class DeleteDailyEventUseCase { /* execute(long id) */ }
public final class SetDailyEventEnabledUseCase { /* execute(long id, boolean enabled) */ }
public final class ObserveDailyEventsUseCase { /* Cancellable execute(DataListener<List<DailyEvent>>) */ }

public final class CreateDateOverrideUseCase { /* execute(LocalDate date, title, start, end) */ }
public final class UpdateDateOverrideUseCase { /* execute(long id, LocalDate date, title, start, end) */ }
public final class DeleteDateOverrideUseCase { /* execute(long id) */ }

public final class GetEffectiveDayUseCase {
    public CompletableFuture<DaySchedule> execute(LocalDate date);
    // getEnabled() + getForDate(date) -> resolver.resolve
}
public final class GetEffectiveRangeUseCase {
    public CompletableFuture<Map<LocalDate, DaySchedule>> execute(LocalDate fromInclusive, LocalDate toInclusive);
}
public final class ObserveEffectiveDayUseCase {
    public Cancellable execute(LocalDate date, DataListener<DaySchedule> listener);
    // subscribes to both readers, recomputes on either emission (pure, cheap)
}

public final class RescheduleNotificationsUseCase {
    public static final int DAILY_HORIZON_DAYS = 30;
    public static final int OVERRIDE_HORIZON_DAYS = 365;
    public RescheduleNotificationsUseCase(DailyEventReader dailyReader, DateOverrideReader overrideReader,
                                          EffectiveScheduleResolver resolver, AlarmScheduler scheduler,
                                          ScheduledAlarmRegistry registry, Supplier<Clock> clockSupplier);
    public CompletableFuture<Void> execute();
}
```

`Supplier<Clock>` (not `Clock`) is injected so `TIMEZONE_CHANGED` refreshes use the **new** zone (`Clock.systemDefaultZone()` captures the zone at construction). Tests inject `() -> Clock.fixed(...)`.

### 3.5 Room schema

Entities (public fields for Room; no-arg constructor implied):

```java
@Entity(tableName = "daily_events")
public class DailyEventEntity {
    @PrimaryKey(autoGenerate = true) public long id;
    @NonNull public String title;
    @NonNull @ColumnInfo(name = "start_time") public LocalTime startTime;  // INTEGER seconds-of-day
    @NonNull @ColumnInfo(name = "end_time")   public LocalTime endTime;
    public boolean enabled;
}

@Entity(tableName = "date_overrides", indices = @Index(value = "date"))
public class DateOverrideEntity {
    @PrimaryKey(autoGenerate = true) public long id;
    @NonNull public LocalDate date;                                       // TEXT ISO yyyy-MM-dd
    @NonNull public String title;
    @NonNull @ColumnInfo(name = "start_time") public LocalTime startTime;
    @NonNull @ColumnInfo(name = "end_time")   public LocalTime endTime;
}
```

Effective SQLite schema:

```sql
CREATE TABLE IF NOT EXISTS daily_events (
  id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
  title TEXT NOT NULL,
  start_time INTEGER NOT NULL,   -- LocalTime.toSecondOfDay(), lossless
  end_time INTEGER NOT NULL,
  enabled INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS date_overrides (
  id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
  date TEXT NOT NULL,            -- LocalDate.toString(), lexicographically sortable
  title TEXT NOT NULL,
  start_time INTEGER NOT NULL,
  end_time INTEGER NOT NULL
);
CREATE INDEX IF NOT EXISTS index_date_overrides_date ON date_overrides(date);
```

`CHECK (end_time > start_time)` cannot be declared via Room annotations; enforce at use-case + domain constructor. (Optional future migration can add it via raw SQL.)

Converters:

```java
public final class TimeConverters {
    @TypeConverter public static Integer fromLocalTime(@Nullable LocalTime t) { return t == null ? null : t.toSecondOfDay(); }
    @TypeConverter public static LocalTime toLocalTime(@Nullable Integer s)   { return s == null ? null : LocalTime.ofSecondOfDay(s); }
    @TypeConverter public static String fromLocalDate(@Nullable LocalDate d)  { return d == null ? null : d.toString(); }
    @TypeConverter public static LocalDate toLocalDate(@Nullable String iso)  { return iso == null ? null : LocalDate.parse(iso); }
}
```

DAOs:

```java
@Dao
public interface DailyEventDao {
    @Query("SELECT * FROM daily_events ORDER BY start_time ASC, end_time ASC, id ASC")
    LiveData<List<DailyEventEntity>> observeAll();

    @Query("SELECT * FROM daily_events WHERE enabled = 1 ORDER BY start_time ASC, end_time ASC, id ASC")
    List<DailyEventEntity> getEnabledNow();

    @Query("SELECT * FROM daily_events ORDER BY start_time ASC, end_time ASC, id ASC")
    List<DailyEventEntity> getAllNow();

    @Insert long insert(DailyEventEntity entity);
    @Update void update(DailyEventEntity entity);
    @Query("UPDATE daily_events SET enabled = :enabled WHERE id = :id") void setEnabled(long id, boolean enabled);
    @Query("DELETE FROM daily_events WHERE id = :id") void deleteById(long id);
}

@Dao
public interface DateOverrideDao {
    @Query("SELECT * FROM date_overrides WHERE date = :isoDate ORDER BY start_time ASC, end_time ASC, id ASC")
    LiveData<List<DateOverrideEntity>> observeForDate(String isoDate);

    @Query("SELECT * FROM date_overrides WHERE date = :isoDate ORDER BY start_time ASC, end_time ASC, id ASC")
    List<DateOverrideEntity> getForDateNow(String isoDate);

    @Query("SELECT * FROM date_overrides WHERE date BETWEEN :startIso AND :endIso ORDER BY date ASC, start_time ASC, end_time ASC, id ASC")
    List<DateOverrideEntity> getBetweenNow(String startIso, String endIso);

    @Insert long insert(DateOverrideEntity entity);
    @Update void update(DateOverrideEntity entity);
    @Query("DELETE FROM date_overrides WHERE id = :id") void deleteById(long id);
}
```

`AppDatabase`: `@Database(entities = {...}, version = 1, exportSchema = true)`, `@TypeConverters(TimeConverters.class)`, built with `Room.databaseBuilder(context, AppDatabase.class, "mita-schedule.db")`.

Repository impl sketch (async + observation bridge):

```java
public final class RoomDailyEventRepository implements DailyEventReader, DailyEventWriter {
    private final DailyEventDao dao; private final AppExecutors executors;

    public CompletableFuture<List<DailyEvent>> getAll() {
        return CompletableFuture.supplyAsync(() -> map(dao.getAllNow()), executors.io());
    }
    public Cancellable observeAll(DataListener<List<DailyEvent>> listener) {
        LiveData<List<DailyEventEntity>> live = dao.observeAll();
        Observer<List<DailyEventEntity>> observer = list -> listener.onData(map(list));
        executors.main().execute(() -> live.observeForever(observer)); // observeForever is main-thread only
        return () -> executors.main().execute(() -> live.removeObserver(observer));
    }
    // create: supplyAsync(insert -> draft.withId(id)); update/delete/setEnabled: supplyAsync(runnable)
}
```

### 3.6 Override resolution algorithm

Contract of `EffectiveScheduleResolver.resolve(date, dailyEvents, overrides)`:

- Considers only `enabled` daily events (defensive filter) and overrides whose `date` equals the argument.
- Overrides **never merge with each other**: each remains its own `EffectiveEvent` (own title/provenance).
- For trimming, the **union** of override intervals is subtracted from each recurring interval (half-open `[start, end)`).
- Output is sorted deterministically: `startTime`, `endTime`, `source` (OVERRIDE first), `title`, `sourceId`.
- Guarantees: daily slices never overlap any override; slices are non-zero-length; slices lie within their source interval.

Pseudocode:

```
resolve(date, daily, overrides):
    applicable = overrides where date == override.date, sorted by (start, end, id)
    blockers   = union(applicable)                    // merged, sorted, adjacent merged
    result     = []
    for d in daily where d.enabled:
        for slice in policy.subtract([d.start, d.end), blockers):
            result += EffectiveEvent(date, d.title, slice, DAILY, d.id)
    for o in applicable:
        result += EffectiveEvent(date, o.title, [o.start, o.end), OVERRIDE, o.id)
    sort(result, start, end, source, title, sourceId)
    return DaySchedule(date, result)

union(sorted):
    merged = []
    for r in sorted:
        if merged not empty:
            last = merged.last
            if r.start <= last.end:                   // overlap OR adjacency
                merged.last = [last.start, max(last.end, r.end)]
                continue
        merged += r
    return merged

subtract(base, blockers):                             // UnionSubtractPolicy
    slices = []; cursor = base.start
    for b in blockers:
        if b.end <= cursor: continue                  // b ends at/before cursor
        if b.start >= base.end: break                 // b starts at/after base end
        if b.start > cursor: slices += [cursor, b.start]
        cursor = max(cursor, b.end)
        if cursor >= base.end: return slices
    if cursor < base.end: slices += [cursor, base.end]
    return slices
```

Java implementation uses strict `LocalTime` comparisons: `isAfter`, `isBefore`, `isBefore` negation — never `compareTo` with equality except where explicitly shown.

Worked example (daily `Work 09:00–17:00`, overrides `Lunch 12:00–13:00`, `Call 10:00–11:00`):
`09–10 Work`, `10–11 Call`, `11–12 Work`, `12–13 Lunch`, `13–17 Work`. Editing `Work` to `09:00–10:00` while `Call 10:00–11:00` exists produces just `Work 09–10` and `Call 10–11` (no zero-length slice at 10:00).

Policy note: overlapping **recurring** templates are allowed and kept as separate events (both notify independently). No merge is applied to them.

### 3.7 Notification scheduling mechanism

**Alarm API choice:** `AlarmManager.setExactAndAllowWhileIdle(RTC_WAKEUP, triggerAt, pendingIntent)` when exact alarms are permitted; otherwise `setWindow(RTC_WAKEUP, triggerAt, 10 * 60_000L, pendingIntent)` (inexact fallback; `setWindow` needs no special permission). `setAlarmClock` is rejected: it renders an alarm-clock status icon and implies alarm semantics, and still requires exact-alarm access.

**PendingIntent identity:** constant request code `0`, unique `Intent` identity via `setData(Uri.parse("mita://reminder/" + Uri.encode(reminderId)))`, plus `FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE`. The data URI guarantees distinct PendingIntents even if request codes collide; extras (title, range, date ISO, expected start second) do not affect equality.

**Reminder ids:** `daily:<rowId>:<yyyy-MM-dd>` / `override:<rowId>:<yyyy-MM-dd>`; stable across edits of the same row/day, so cancel-before-schedule is safe. Notification id = 31-bit FNV-1a hash of `reminderId` (collisions only replace a notification; acceptable).

**Exact-alarm permission matrix:**
- API 24–30: `setExactAndAllowWhileIdle` available; no special permission.
- API 31–32: manifest `SCHEDULE_EXACT_ALARM`, granted by default; still call `canScheduleExactAlarms()`.
- API 33+/target 35: on Android 14+ exact access is **denied by default**; declare `SCHEDULE_EXACT_ALARM`, check `alarmManager.canScheduleExactAlarms()`, deep-link to `Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM` with `Uri.parse("package:" + pkg)`, and fall back to the inexact window. `USE_EXACT_ALARM` is intentionally not used (Play policy restricted).
- Catch `SecurityException` around the exact call (permission revoked between check and call) → fall back to `setWindow`.

**Notification:** channel `event_start`, `IMPORTANCE_HIGH`, created idempotently in `MitaScheduleApplication.onCreate()`. `NotificationCompat.Builder` with event title, formatted time range, `CATEGORY_EVENT`, `PRIORITY_HIGH`, `setAutoCancel(true)`, content `PendingIntent` to `MainActivity`. Posting is guarded by `POST_NOTIFICATIONS` (API 33+) and `NotificationManagerCompat.areNotificationsEnabled()`; if denied, alarms still fire but the post is skipped.

**Reschedule pipeline** — every trigger funnels into `ScheduleRefresher.refreshAsync()`:

```
Triggers:
  daily/override create|update|delete|toggle  (mutating use cases, on success)
  BOOT_COMPLETED                              (SystemEventReceiver)
  TIME_SET / TIMEZONE_CHANGED                 (SystemEventReceiver)
  MY_PACKAGE_REPLACED                         (SystemEventReceiver; app update cancels alarms)
  SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED (ExactAlarmPermissionReceiver; upgrade to exact)
  AlarmReceiver fire                          (rolling top-up of the horizon)
  MitaScheduleApplication.onCreate()          (app start)

ScheduleRefresherImpl.refreshAsync():
  synchronized chaining: tail = tail.handle(->null).thenCompose(v -> useCase.execute())
  => full executions are serialized; no interleaved cancel/schedule pairs

RescheduleNotificationsUseCase.execute():
  clock = clockSupplier.get(); now = ZonedDateTime.now(clock); today = now.toLocalDate()
  dailyEnd = today + 30 days; overrideEnd = today + 365 days
  combine(dailyReader.getEnabled(), overrideReader.getBetween(today, overrideEnd)):
    scheduler.cancelAll(registry.getScheduledReminderIds()); registry.clear()
    overridesByDate = group(overrides)
    for date in [today .. dailyEnd]:            resolve(daily, overridesByDate.get(date))
    for date in (dailyEnd .. overrideEnd]:      if overridesByDate contains date -> resolve(empty, overrides)
    for event in day.events:
        trigger = ZonedDateTime.of(event.startDateTime(), now.getZone())
        if !trigger.toInstant().isAfter(now.toInstant()): continue   // past trigger skipped
        scheduler.schedule(Reminder.from(event)); collect reminderId
    registry.save(collected)
```

The 365-day override window guarantees distant overrides are scheduled even if the app is not opened; the daily 30-day window is continuously topped up by alarm firings. Practical AlarmManager cap is ~500 alarms (log a warning if exceeded). Alternative for very long horizons: daily WorkManager top-up (not required now).

**Receivers (all `android:exported="false"`, system broadcasts still delivered):**

```xml
<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED"/>
<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM"/>

<application android:name=".MitaScheduleApplication" ...>
    <receiver android:name=".data.notification.AlarmReceiver" android:exported="false"/>
    <receiver android:name=".data.notification.SystemEventReceiver" android:exported="false">
        <intent-filter>
            <action android:name="android.intent.action.BOOT_COMPLETED"/>
            <action android:name="android.intent.action.TIME_SET"/>
            <action android:name="android.intent.action.TIMEZONE_CHANGED"/>
            <action android:name="android.intent.action.MY_PACKAGE_REPLACED"/>
        </intent-filter>
    </receiver>
    <receiver android:name=".data.notification.ExactAlarmPermissionReceiver" android:exported="false">
        <intent-filter>
            <action android:name="android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"/>
        </intent-filter>
    </receiver>
</application>
```

`AlarmReceiver` uses `goAsync()` + `executors.io()`: it re-resolves the effective schedule for the intent's date and verifies the reminder id and expected start second still exist (staleness guard against edit/delete races). If found → `NotificationPublisher.publish(currentData)`; if not → skip; finally `refresher.refreshAsync()` and `pendingResult.finish()`.

**POST_NOTIFICATIONS flow (API 33+):** `MainActivity` registers `ActivityResultContracts.RequestPermission` as a field initializer and launches it once when the app opens with the permission missing; denial shows a dismissible Snackbar with a link to app notification settings. Alarms are never blocked by notification permission.

### 3.8 DI and threading

`AppContainer` (constructed once in `Application.onCreate`) owns:

```java
AppExecutors          // io: fixed pool (2-4); main: Handler(Looper.getMainLooper())::post;
                      // alarm: single-thread executor for refresh serialization (used by refresher chaining)
AppDatabase, DAOs, mappers
RoomDailyEventRepository, RoomDateOverrideRepository
UnionSubtractPolicy, EffectiveScheduleResolver
Clock::systemDefaultZone (Supplier<Clock>)
AlarmManagerScheduler, ScheduledAlarmRegistryImpl, NotificationPublisher
RescheduleNotificationsUseCase, ScheduleRefresherImpl
All use cases + ViewModelFactory
```

Threading rules:

- Room reads/writes only via `CompletableFuture.supplyAsync(..., executors.io())`.
- Domain resolver is pure, synchronous, unit-testable; never touches executors.
- `LiveData` bridging: `observeForever`/`removeObserver` on `executors.main()`; ViewModels use `postValue` (safe from any thread).
- AlarmManager calls are thread-safe; invoked on IO/refresh threads, never on main.
- Receivers use `goAsync()` with a 10 s budget; DB verification + notification on IO, refresh fired asynchronously.
- `ScheduleRefresherImpl` chains executions on `CompletableFuture` to serialize cancel/schedule; `refreshAsync()` returns immediately.

### 3.9 UI layer

Single-activity navigation: `MainActivity` hosts a `FragmentContainerView` + `BottomNavigationView` (`nav_daily`, `nav_calendar`), manual fragment transactions (no Navigation Component dependency).

Layouts:

| File | Key views/IDs |
|---|---|
| `res/layout/activity_main.xml` (replaces Hello World) | `fragment_container`, `bottom_nav` |
| `res/menu/menu_bottom_nav.xml` | `nav_daily`, `nav_calendar` |
| `res/layout/fragment_daily_schedule.xml` | `recycler_daily`, `fab_add_daily`, `empty_view` |
| `res/layout/item_daily_event.xml` | `text_title`, `text_time_range`, `switch_enabled` |
| `res/layout/dialog_edit_daily_event.xml` | `input_title`, `button_start_time`, `button_end_time`, `text_error` |
| `res/layout/fragment_calendar.xml` | `button_pick_date`, `text_selected_date`, `recycler_effective`, `fab_add_override`, `empty_view` |
| `res/layout/item_effective_event.xml` | `text_title`, `text_time_range`, `chip_source` |
| `res/layout/dialog_edit_date_override.xml` | `input_title`, `button_start_time`, `button_end_time`, `text_error` |
| `res/drawable/ic_notification.xml` | white vector small icon |

Screens:

- **DailyScheduleFragment**: `RecyclerView` of `DailyEvent` (`DailyEventAdapter` extends `ListAdapter` with DiffUtil on id+fields). FAB → `DailyEventEditDialogFragment`; row click → edit dialog with delete action; `MaterialSwitch` toggles `SetDailyEventEnabledUseCase`. Switch binding pattern: clear listener → `setChecked` → attach listener (prevents feedback loops). Empty state when list is empty. Shows Snackbar via `ExactAlarmPermissionPrompter` when `!alarmScheduler.canScheduleExactAlarms()`.
- **DailyScheduleViewModel**: `LiveData<List<DailyEvent>>` fed by `ObserveDailyEventsUseCase` (`postValue`), `LiveData<UiEvent<String>>` messages mapped from `ValidationException.Reason`; actions call use cases and attach `whenCompleteAsync(..., mainExecutor)`.
- **DailyEventEditDialogFragment**: Material `TextInputEditText` + two `MaterialTimePicker` buttons; validates locally (title, `end.isAfter(start)`) and maps use-case `ValidationException` to inline `text_error`; shares the parent fragment's ViewModel via `new ViewModelProvider(requireParentFragment(), factory)`.
- **CalendarFragment**: `MaterialButton` opens `MaterialDatePicker.Builder.singleDatePicker()`; **UTC conversion is mandatory**: selection → `Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()`, and initial selection → `date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()` (avoids the off-by-one-day bug). Below the date, `RecyclerView` of `EffectiveEvent` with source chip (`Daily` / `Override`); trimmed slices appear with the recurring title. FAB → `DateOverrideEditDialogFragment(date)`; override rows clickable → edit/delete.
- **CalendarViewModel**: `MutableLiveData<LocalDate> selectedDate` (default `LocalDate.now(clock)`), `MutableLiveData<DaySchedule>` fed by `ObserveEffectiveDayUseCase`; resubscribes (cancels previous `Cancellable`) when the date changes; `onCleared()` cancels.
- **MainActivity**: bottom-nav switching, POST_NOTIFICATIONS launcher, `MitaScheduleApplication.getContainer().getViewModelFactory()` for fragment ViewModels.

Adapters use static `DiffUtil.ItemCallback` with stable ids; no business logic in adapters. All strings, content descriptions, and empty-state labels go to `res/values/strings.xml`.

## 4. Edge Cases

| # | Scenario | Expected behavior |
|---|---|---|
| 1 | Daily `09:00–12:00`, override `10:00–11:00` | `09–10` daily slice, `10–11` override, `11–12` daily slice (3 events) |
| 2 | Full containment: daily `09:00–10:00`, override `08:00–11:00` | Recurring event removed; only override |
| 3 | Left partial: daily `09:00–12:00`, override `08:00–10:00` | `10–12` daily slice + override |
| 4 | Right partial: daily `09:00–12:00`, override `11:00–13:00` | `09–11` daily slice + override |
| 5 | Multiple overrides: daily `09:00–17:00`, overrides `10–11`, `12–13` | `09–10`, `11–12`, `13–17` daily slices + both overrides |
| 6 | Overlapping overrides `10–12` + `11–13`, daily `09–14` | Trim uses union `10–13` → `09–10`, `13–14`; both overrides output separately (overrides may overlap each other by policy) |
| 7 | Adjacent recurring `10:00–11:00` and `11:00–12:00` | Two separate events; never merged |
| 8 | Override exactly `10–11` vs daily `10–11` | Daily removed entirely; override only |
| 9 | Override touching boundary (`11–12` vs daily `10–11`) | Daily untouched (no zero-length slice) |
| 10 | `endTime == startTime` or `endTime < startTime` | `ValidationException(INVALID_TIME_RANGE)` before persistence; model constructor `IllegalArgumentException` as final guard; DB unchanged |
| 11 | Empty day (no enabled daily events, no overrides) | `DaySchedule(date, [])`; no alarms; empty-state UI |
| 12 | Disabled daily event | Excluded from effective schedule and notifications |
| 13 | "All-day" override `00:00–23:59` | All daily events fully covered (no surviving slice after 23:59); note: `24:00`/overnight intervals are not representable — events must satisfy `end > start` within one day |
| 14 | DST spring-forward gap (`02:30` nonexistent) | `LocalDateTime.atZone` shifts forward by the gap; fall-back overlap uses the earlier offset; wall-clock times are stored, so recurring semantics stay correct |
| 15 | Timezone change | `TIMEZONE_CHANGED` receiver → full reschedule with the new zone (`Supplier<Clock>` ensures fresh zone) |
| 16 | Device reboot | `BOOT_COMPLETED` → registry-based cancel + full reschedule (alarms do not survive reboot) |
| 17 | Manual clock change | `TIME_SET` → recompute epoch triggers |
| 18 | App update | `MY_PACKAGE_REPLACED` → reschedule (update cancels alarms) |
| 19 | Exact-alarm permission denied (Android 14+) | Inexact `setWindow` fallback (10 min window); Snackbar deep link to grant access; permission grant broadcast upgrades to exact |
| 20 | POST_NOTIFICATIONS denied | Alarms still scheduled and fire; notification post skipped; UI banner/settings link |
| 21 | Event edited/deleted between scheduling and firing | Mutating use cases refresh; registry cancel-before-schedule removes stale alarms; `AlarmReceiver` re-verifies id + start second and skips if stale |
| 22 | Trigger time already in the past | Skipped (strict `trigger.isAfter(now)`); old alarm id canceled by refresh |
| 23 | Process death / app killed | OS retains alarms; manifest receivers restore after reboot |
| 24 | User force-stops app | Platform cancels alarms and blocks broadcasts until next launch; `Application.onCreate` refresh restores |
| 25 | Overlapping recurring templates | Both kept independently; both trimmed by overrides; both notify |
| 26 | Duplicate titles | Allowed; identity is row id |
| 27 | >500 alarms (30-day horizon × many events) | Log warning; horizon/count policy is a single constant to tune |
| 28 | Off-main-thread | Room on IO pool; resolver pure; LiveData `postValue`; receivers `goAsync`; refresh serialized via chained futures; no blocking on main |

## 5. Vertical-Slice Implementation Checklist

Each slice must compile and keep tests green. Files are relative to `app/src/main/java/com/mita/schedule/` unless noted.

**Slice 0 — Build setup**
- Edit `gradle/libs.versions.toml`, `app/build.gradle.kts` (Java 17, desugaring, Room via `annotationProcessor`, schema export, deps).
- Verify: `.\gradlew.bat assembleDebug`, `.\gradlew.bat testDebugUnitTest`.

**Slice 1 — Domain core + resolver (pure, no Android)**
- Create: `domain/common/Cancellable.java`, `domain/common/DataListener.java`, `domain/model/{TimeRange,DailyEvent,DateOverrideEvent,EffectiveEvent,DaySchedule,Reminder}.java`, `domain/validation/{ValidationException,EventValidator}.java`, `domain/resolver/{OverlapPolicy,UnionSubtractPolicy,EffectiveScheduleResolver}.java`.
- Tests: `EffectiveScheduleResolverTest` (cases 1–9, 11–13, 25), `UnionSubtractPolicyTest`, `EventValidatorTest` (case 10).
- Verify: `.\gradlew.bat testDebugUnitTest`.

**Slice 2 — Data persistence**
- Create: `data/executors/AppExecutors.java`, `data/db/entity/*`, `data/db/converter/TimeConverters.java`, `data/db/dao/*`, `data/db/AppDatabase.java`, `data/mapper/*`, `data/repository/RoomDailyEventRepository.java`, `data/repository/RoomDateOverrideRepository.java`.
- Tests: `TimeConvertersTest` (second-of-day round-trip, ISO date round-trip), `MappersTest` (entity↔domain, draft id=0).
- Verify: `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug` (Room codegen + schema export to `app/schemas/`).

**Slice 3 — Use cases + DI + Application**
- Create: all `domain/usecase/**` classes, `domain/repository/**` interfaces (if not already in Slice 1), `domain/scheduler/{AlarmScheduler,ScheduledAlarmRegistry,ScheduleRefresher}.java`, `di/AppContainer.java`, `MitaScheduleApplication.java`; register `android:name=".MitaScheduleApplication"` in `AndroidManifest.xml`.
- Tests: `CreateDailyEventUseCaseTest` (validation rejects, refresh invoked on success, not on failure), `RescheduleNotificationsUseCaseTest` (fixed clock, fake readers/scheduler/registry: cancel-before-schedule, past triggers skipped, daily horizon 30 vs override horizon 365, stable ids).
- Verify: `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat assembleDebug`.

**Slice 4 — Daily schedule vertical slice**
- Create/replace: `MainActivity.java` (bottom nav, permission launcher), `res/layout/activity_main.xml`, `res/menu/menu_bottom_nav.xml`, `res/layout/{fragment_daily_schedule,item_daily_event,dialog_edit_daily_event}.xml`, `ui/daily/{DailyScheduleFragment,DailyEventAdapter,DailyEventEditDialogFragment,DailyScheduleViewModel}.java`, `ui/common/{UiEvent,TimeFormatter,NotificationPermissionCoordinator,ExactAlarmPermissionPrompter}.java`, `di/ViewModelFactory.java`; add strings.
- Verify: `.\gradlew.bat assembleDebug`; manual smoke: create/edit/delete/toggle persists across restart.

**Slice 5 — Calendar + overrides vertical slice**
- Create: `res/layout/{fragment_calendar,item_effective_event,dialog_edit_date_override}.xml`, `ui/calendar/{CalendarFragment,EffectiveEventAdapter,DateOverrideEditDialogFragment,CalendarViewModel}.java`; wire calendar tab.
- Verify: `.\gradlew.bat assembleDebug`; manual smoke: select date (UTC conversion correct), add override, verify trimmed recurring slices only on that date, other dates unchanged.

**Slice 6 — Notification scheduling**
- Create: `data/notification/{NotificationChannels,NotificationPublisher,ReminderIds,AlarmManagerScheduler,ScheduledAlarmRegistryImpl,ScheduleRefresherImpl,AlarmReceiver,SystemEventReceiver,ExactAlarmPermissionReceiver}.java`, `res/drawable/ic_notification.xml`; add manifest permissions/receivers; wire `AlarmScheduler`/registry/refresher into `AppContainer`.
- Verify: `.\gradlew.bat assembleDebug`; manual: event starting in ~2 min fires a notification; kill app and confirm; toggle/delete cancels.

**Slice 7 — Rescheduling wiring + permission flows**
- Wire `ScheduleRefresher.refreshAsync()` in mutating use cases (already injected), `Application.onCreate`, all receivers; exact-alarm Snackbar action; POST_NOTIFICATIONS launcher behavior.
- Verify: `.\gradlew.bat assembleDebug`; manual: change event → alarms rescheduled; reboot emulator → alarms restored; change device timezone → notifications follow local time; revoke exact permission → inexact fallback still fires.

**Slice 8 — Polish and final verification**
- Strings/a11y (content descriptions, switch labels), empty states, error mapping, optional `SavedStateHandle` for selected date, final edge-case tests (adjacent intervals, overlapping overrides, DST conversion unit tests via fixed zone).
- Mandatory: `.\gradlew.bat testDebugUnitTest` and `.\gradlew.bat assembleDebug` — both must pass before declaring completion.

Out of scope (explicitly not designed now): overnight events, weekly/monthly recurrence, snooze, notification grouping, WorkManager top-up, per-day templates.
