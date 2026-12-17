# Changelog

All notable changes to MiCuadre are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html). The version lives in
`version.properties`; the Android `versionCode` is derived from it as `major*10000 + minor*100 + patch`.

## [Unreleased]

## [1.5.0] - 2026-12-16

### Added
- Export and restore a backup (Settings › Copia de seguridad) through the system file picker, with an
  optional password (PBKDF2 + AES-GCM). Holds shifts, trips, platforms, deductions, shift expenses and
  the theme. Exporting never overwrites a file and reads back what it wrote. Restoring replaces all
  data in one transaction, after storing a verified copy of the current data, and can be undone.
- Exporting, restoring and undoing are refused while a shift is active, paused shifts included.
- Only intact MiCuadre copies are accepted: a checksum detects edited or damaged files, and files that
  are not JSON are filtered out.
- Tapping the version in Settings shows the author and the repository link.

### Fixed
- Reinstalling MiCuadre no longer restarts the trip ids, so FlowTa does not drop the first new trips
  as duplicates.

### Notes
- Restored trips are never sent to FlowTa, and incomes already waiting stay in the queue. Trips
  recorded after a restore get ids never used before, so FlowTa cannot drop them as duplicates.

## [1.4.2] - 2026-12-10

### Fixed
- Ending a paused shift now updates the home screen right away. Before, the "Terminar turno" button
  and the "Sigues en turno" message stayed until the app was reopened, because ending a paused
  shift keeps the state Disconnected and the home only re-read the open session on state changes.
  The home now observes the open session in Room.
- Ending a paused shift no longer loses the shift expenses or the "Turno cerrado" summary. The
  freshly started service could stop itself while the end of the shift was still being saved.
- The home no longer shows a connected shift with no trips for a moment while a shift starts or
  ends.

## [1.4.1] - 2026-11-30

### Fixed
- The Settings screen now scrolls. Since the Integrations section was added, the content outgrew
  short screens and the History row was squeezed into an empty white bar, hiding the About section.

### Changed
- The History row in Settings shows a clock icon to signal that it opens the history screen.

## [1.4.0] - 2026-11-02

### Added
- Optional "Send income to FlowTa" setting (Settings › Integraciones). Each finished trip is sent to
  FlowTa as an income, routed to the account the user picked for cash or for transfer trips. Trips
  wait in a local queue (Room v6, `pending_flowta_income`) when FlowTa is unavailable and are sent
  in the background with WorkManager; FlowTa deduplicates resends. A "Reconnect FlowTa" action
  appears when FlowTa no longer has the connection.

### Known limitations
- A trip finished exactly when the app process is killed, after the trip is saved but before it is
  queued, is not sent to FlowTa.
- A trip that FlowTa rejects as invalid is dropped from the queue and only logged.
- MiCuadre and FlowTa must be signed with the same key (both debug or both release).

## [1.3.0] - 2026-10-26

### Added
- Android backup: the rides, shifts and settings are included in Google's automatic backup and in
  the transfer to a new phone. A ride in progress is restored with its original start time.
- Release builds are signed with the upload key when its values are set in `local.properties` or
  environment variables; without them the release APK is built unsigned.
- GitHub Actions CI runs the unit tests and the debug and release builds on every push and pull
  request.

## [1.2.0] - 2026-10-25

### Added
- Settings › Historial: the totals of past shifts, kept on the phone. The year screen shows the
  year total, net and shift count, and each month with shifts (the current one marked "en curso").
  A month shows its total, expenses, net and shifts, and each Monday-to-Sunday week. A shift counts
  on the day it started. The screens refresh when the day, month or time zone changes.

## [1.1.0] - 2026-10-23

### Changed
- All user-facing text now uses neutral Spanish (tú forms) instead of regional voseo, for example
  "Toca Iniciar...", "Intenta de nuevo", "Sigues en turno. Conéctate...". A unit test guards
  `strings.xml` against voseo forms.

### Fixed
- A ride in progress is no longer lost when Android closes the app: it is saved when it starts, the
  service restores it with its original start time, and a paused shift stays paused (database v5).
- Settings › Deducciones: the show/hide switch of a deduction is announced by TalkBack with the
  deduction name and its state ("Mostrar Combustible al terminar el turno", Visible / Oculta).
- Expense and negative amounts share one formatter, so they always use the "−" (U+2212) sign.

## [1.0.0] - 2026-10-21

### Added
- Custom deductions (fuel, app fee, food…) managed in Settings › Deducciones: create, rename,
  show or hide, delete, and an optional usual amount (whole pesos) used to prefill.
- "Gastos del turno" sheet after confirming the end of a shift: one optional amount per visible
  deduction, live total and net; "Omitir" ends the shift without amounts. With no visible
  deductions the shift ends as before.
- The shift summary shows the net ("Te quedó") with the gross, each deduction and the total.
- The week/month earnings sheet adds a "Gastos y neto" card, bars split into net and expenses,
  and a net-per-day tile. Home week/month tiles keep showing the gross.

### Changed
- Database v4: `deductions` and `session_deductions` tables (real migration from v3; existing
  data untouched). Hidden or deleted deductions keep their past amounts and names.
- The earnings sheet header (title and Semana/Mes tabs) stays fixed while the content scrolls.

### Fixed
- Settings › Plataformas: a double tap on a dialog's confirm button no longer runs the action twice,
  and a result never lands on a dialog the user already closed.

## [0.4.1] - 2026-10-20

### Changed
- "Por hora" appears only after one full connected hour (was one minute), so an early ride no
  longer reads as an absurd hourly rate.

## [0.4.0] - 2026-10-20

### Added
- Floating bubble over other apps while a shift is active: draggable, snaps to the edge, and opens
  a panel with Start trip, Finish trip, Cancel trip and Open app. Enabled from Settings; requires
  the "Display over other apps" permission (with a fallback when the system page is missing).
- Cancel an in-progress trip, with confirmation; it is discarded and never counted.
- Confirmation dialog before ending a shift.

### Changed
- README translated to Spanish and updated with the new features and screenshots.
- The app name is spelled "MiCuadre" everywhere, and the Home header shows only the name.

### Fixed
- A database failure while cancelling a trip no longer crashes the app.
- A cancel received while the service is restoring its state is no longer dropped.

## [0.3.0] - 2026-10-19

### Added
- User-defined platforms managed from Settings: create, rename, show or hide in the finish-trip
  sheet, and delete (past trips keep their platform name and totals).

### Changed
- New app icon: a white wallet with coins on black, as an adaptive vector icon with a monochrome
  layer for themed icons (Android 13+). Legacy per-density bitmaps removed (minSdk 29).
- Database v3: platforms live in their own table; free-text "Otra" labels were migrated into
  platforms and removed from the finish-trip sheet.

## [0.2.0] - 2026-10-18

### Added
- Home shows the shift total and a summary of today, where "today" starts at the shift start day.
- Week and month earnings on Home, with a detail sheet and per-day / per-week bars.
- Single version source (`version.properties`) with a derived `versionCode`, and an "Acerca de"
  section in Settings that shows the installed version (debug builds also show the build type).

### Fixed
- Summaries roll over correctly at midnight and when the time zone or clock changes.
- "Por hora" no longer extrapolates a huge rate from less than one connected minute.

## [0.1.0] - 2026-10-17

### Added
- Premium Material 3 theme: light and dark color schemes, shapes, and Sora / Manrope typography.
- Redesigned Home, on-trip, finish-trip and shift summary screens.
- Settings screen with theme mode selection (system, light, dark, scheduled).
- Shift summary counts only real connected time, using persisted intervals.

### Fixed
- Shift timestamps are persisted as wall-clock time through an injectable clock.
- Invalid finish-trip input is surfaced and keeps the trip open.
- The shift service starts only after the notification permission result.
- Shift summary renders inside the activity and handles shifts across midnight.
