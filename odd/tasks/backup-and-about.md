# Backup export/import + About author (1.5.0)

Objective: users export and restore their MiCuadre data from a file saved wherever they choose, and see the author and repository in Settings.
Branch: `feat/backup-and-about` (from main at 1.4.2). Delivery: ask-on-risk. Test runner: `sh gradlew testDebugUnitTest`.

## Specs

- **S1 — Export.** Storage Access Framework; the user picks the place. Optional password (encrypted file, warning that a forgotten password makes it unrecoverable). Holds shifts, trips, connected intervals, platforms, deductions, shift expenses and the theme. Never writes over an existing file and reads back what it wrote.
- **S2 — Restore.** Validates the file, shows its date and contents, asks for confirmation, then REPLACES current data in one transaction. A verified copy of current data is stored first, restored rows are compared before committing, an interrupted restore is settled on the next launch, and "Deshacer la última restauración" brings the replaced data back.
- **S7 — Only intact copies, only JSON.** User: "una firma de que verifique que es el real sacado de la misma aplicación" and "que simplemente acepten los JSON". The content carries a SHA-256 checksum (GCM when encrypted), so edited or damaged copies are rejected; it is not proof of origin, because the code is public. The picker only offers JSON (and files of unknown type, as some providers label them), and a file that does not start as JSON is rejected before loading it.
- **S3 — No active shift.** User: "cuando se quiera hacer una exportación o una restauración, sea únicamente cuando no haya un turno activo". A paused shift is active. Applies to undo too.
- **S4 — Independent from FlowTa.** User: "los datos anteriores de una restauración de mi cuadre no deberían de aparecer en flota, para evitar conflictos" and "que empiece a contar los datos en ambas aplicaciones una vez se utiliza". Restored trips are never queued for FlowTa and the income queue is not part of the copy. Incomes already queued on this phone stay queued. Trips recorded after a restore get ids never used before, because FlowTa drops a repeated trip id as a duplicate.
- **S5 — About.** Tapping "Versión" reveals "Hecho por J4x" and the link `github.com/J4x0-o2/Mi_Cuadre_App`, as in FlowTa.
- **S6 — Scope.** User: "Esa sería lo único que tocaríamos en mi cuadre, el resto, dejarlo como está". No app lock. The bubble and FlowTa settings are neither exported nor changed.

## Design

- Port of FlowTa's backup engine: versioned JSON (`micuadre-backup`, version 1), PBKDF2 + AES-GCM. Rejected: raw SQLite copy (swaps the database under a running app); shared library (more upkeep than benefit for two apps).
- No Room schema change. After a restore the trips id sequence moves to at least the current epoch seconds.

## Tasks

- T1 — S1-S4 engine, with tests: inline, done (BackupRestoreTest 14, DocumentBackupFilesTest 7).
- T2 — S1-S3 UI, with ViewModel tests: inline, done (BackupViewModelTest 11; emulator).
- T3 — S5 About: inline, done (emulator).
- T4 — README, CHANGELOG, version 1.5.0, emulator checks: inline, done. Push, PR and release are the user's decision.

## Log

- L1 (2026-12-16, user, verbatim): "Claude vamos a realizar unas mejoras hechas en flowta a Micuade, estas nuevas caracteristicas son sobre los backups y el estilo de la version, donde muestra mi nombre junto a el link del repo"
- L2 (2026-12-16, user, verbatim, on the proposed design): "Sí, es decir, el bloqueo de huellas simplemente es para flowta. Lo único que yo quiero necesito es que el tema de restaurar, de guardar las copias de seguridad y que cuando se quiera hacer una exportación o una restauración, sea únicamente cuando no haya un turno activo, ¿listo? Y el tema pues del acerca de. Esa sería lo único que tocaríamos en mi cuadre, el resto, dejarlo como está. pienso que los datos sean independientes a flota, es decir, en caso de que se tengan datos en flota y luego se sale mi cuadre y se restauren, esos datos simplemente sean de mi cuadre, que empiece a contar los datos en ambas aplicaciones una vez se utiliza, porque los datos anteriores de una restauración de mi cuadre no deberían de aparecer en flota, para evitar conflictos."
- L3 (2026-12-16): 888 unit tests green. Removing the id skip or the shift check makes their tests fail. Emulator (API 36, minified release build signed with the debug key): active and paused shifts block both options; encrypted export, wrong and right password, restore and undo went 42,000 -> 12,000 -> 42,000. With FlowTa connected: trips 1-3 sent (6,000), MiCuadre reinstalled, copy with only trip 1 restored, FlowTa stayed at 6,000, and a new 5,000 trip took it to 11,000. Not tested: real phone, Drive as target, API 29.
- L4 (2026-12-16): Known and out of scope: reinstalling without restoring still restarts trip ids at 1, so FlowTa drops the first trips as duplicates.
- L5 (2026-12-16): Independent verifier: S1-S6 met, no blockers. Native review of main..6fb1558 (risk, resilience, reliability) approved. Non-blocking follow-ups: a damaged file with a huge trip id restores and then blocks new trips, even after undo (R1-001); reading from a stalled cloud provider cannot be cancelled (R4-001); picking a file just under 50 MB may exhaust memory (R4-002); an empty document may stay behind when its check fails (R4-003); the retry after `DataChangedException` has no use case test (R3-001); a backup made in the milliseconds between ending a shift and saving its expenses misses those expenses.
- L6 (2026-12-16, user, verbatim): "claro, por el tema de la archivo añado podemos implementar algo, o sea, una verificación de que si... no que raro que pase la verdad, o sea, yo principalmente pienso que no es como tan importante porque como se van a hacer datos propios del usuario, a menos que el usuario mismo edite sus datos de una manera errónea y los quiere implementar, pues ya es cosa de él, el caso es que lo único sería es que la permita copiar la seguridad desde que el archivo sea el propio, o sea, como una firma de que verifique que es el real sacado de la misma aplicación.además por el tema de los archivos que sean equivocados que simplemente acepten los JSON, hacer ese filtro que no se te anima en nada, que no sea diferente al JSON". The shift-end window was accepted as it is.
- L7 (2026-12-16): S7 done, closes R1-001 for edited files and R4-002 for files that are not JSON. Both new tests failed first; full suite green. Emulator (API 36, minified): a video cannot be picked, an edited copy is rejected, the intact one restores.
- L8 (2026-12-16, user, verbatim): "Está bien, no creo que eso pase porque si ya envió cada una de las carreras ya va a terminar un turno pero de todas maneras no es tan mal poner esa mejora en caso tal que pase pero es difícil que llegase a pasar"
- L9 (2026-12-16): Closes L4. The trip id counter moves forward every time the database opens, which covers a clean reinstall and data brought back by Android's own backup (TripIdsTest, failed first).
- L10 (2026-12-16): Emulator with FlowTa connected: after reinstalling 1.4.2, a new 3,000 trip never reached FlowTa (2,000 stayed); after reinstalling 1.5.0, a new 5,000 trip did (7,000). Updating from the published 1.4.2 keeps the data.
