# MiCuadre

**Sabe exactamente cuánto ganaste en cada turno.** MiCuadre es una app Android para conductores de
plataformas y taxi (InDriver, DiDi o cualquier otra). Registras cada carrera con un par de toques y
la app muestra al instante cuánto llevas en el turno, en el día, en la semana y en el mes,
separado en efectivo y transferencia.

![MiCuadre: total del turno, ganancias de la semana y del mes](docs/images/cover.png)

## Cómo instalar

MiCuadre se distribuye desde las [releases de GitHub](https://github.com/J4x0-o2/Mi_Cuadre_App/releases/latest).
Requiere Android 10 o superior.

**Con Obtainium (recomendado).** [Obtainium](https://github.com/ImranR98/Obtainium) instala apps
desde GitHub y te avisa de cada versión nueva.

1. Instala Obtainium desde su [página de releases](https://github.com/ImranR98/Obtainium/releases/latest).
2. En Obtainium, agrega una app con la URL `https://github.com/J4x0-o2/Mi_Cuadre_App`.
3. Instálala. Si Android lo pide, permite que Obtainium instale apps.

**Directo.** Descarga el archivo `MiCuadre-<versión>.apk` de la
[última release](https://github.com/J4x0-o2/Mi_Cuadre_App/releases/latest), ábrelo y permite la
instalación desde esa fuente cuando Android lo pida. Así no recibes avisos de versiones nuevas.

Todas las versiones se firman con el mismo certificado, cuya huella SHA-256 está en las notas de cada
release. Android rechaza una actualización firmada con otro certificado.

## Novedades en 1.5.0

- **Copias de seguridad.** En *Ajustes › Copia de seguridad* guardas todos tus datos en un archivo
  donde tú elijas (el teléfono, Drive u otra nube), con contraseña opcional, y los restauras cuando
  quieras. Antes de reemplazar tus datos, la app guarda una copia comprobada de los actuales, así que
  puedes deshacer la restauración. Solo funciona sin un turno activo.
- **Acerca de.** Al tocar *Versión* ves quién hizo MiCuadre y el enlace a su código.

## Novedades en 1.4.2

- **Terminar un turno pausado funciona a la primera.** Si te desconectabas y luego terminabas el
  turno, el botón *Terminar turno* seguía en pantalla hasta reabrir la app, y a veces se perdían los
  gastos del turno y el resumen. Ahora el turno se cierra, se guardan los gastos y aparece
  *Turno cerrado* al instante.

## Novedades en 1.4.1

- **Historial visible en Ajustes.** La pantalla de Ajustes ahora se desplaza, así que la tarjeta
  *Historial* ya no aparece como una barra vacía en pantallas cortas. Además lleva un ícono de reloj
  y una flecha que indican que al tocarla se abre el historial.

## Novedades en 1.4.0

- **Envío a FlowTa.** Si usas [FlowTa](https://github.com/J4x0-o2/FlowTa) para tus finanzas, activa
  *Ajustes › Integraciones › Enviar ingresos a FlowTa* y cada carrera que termines se registra allí
  como ingreso, en la cuenta que elijas para efectivo o para transferencia. Si FlowTa no está
  disponible, las carreras esperan y se envían después, sin duplicarse.

## Novedades en 1.3.0

- **Tus datos viajan contigo.** Las carreras, los turnos y los ajustes entran en el respaldo
  automático de Google y pasan al teléfono nuevo cuando lo configuras. Si había una carrera en curso,
  vuelve con su hora de inicio original.

## Novedades en 1.2.0

- **Historial.** En *Ajustes › Historial* ves el total, el neto y los turnos de cada año y de cada
  mes. Al abrir un mes, ves el detalle por semana (lunes a domingo). Todo queda guardado en el
  teléfono.

## Novedades en 1.1.0

- **Tus carreras ya no se pierden.** Si Android cierra la app en medio de una carrera, al volver
  sigue ahí con su hora de inicio original. Un turno en pausa sigue en pausa.
- **Español neutro.** Todos los textos de la app usan un español que se entiende en cualquier país.
- **Accesibilidad.** TalkBack anuncia el nombre y el estado de cada deducción en *Ajustes ›
  Deducciones*.

## Novedades en 1.0.0

- **Deducciones personalizadas.** En *Ajustes › Deducciones* creas tus gastos (combustible, tarifa
  de la app, alimentación…) con un valor habitual opcional.
- **Gastos del turno.** Al terminar un turno, una hoja te pregunta cuánto gastaste en cada
  deducción, con el total y el neto en vivo. Puedes omitirla.
- **Lo que te quedó.** El resumen del turno muestra lo ganado, cada gasto y el neto.
- **Gastos y neto en semana y mes.** La hoja de ganancias suma el detalle de gastos, barras que
  separan neto y gastos, y el neto por día. Los botones de inicio siguen mostrando el bruto.

## Por qué existe

Los conductores que trabajan con varias apps suelen hacer *el cuadre* al final del día de memoria,
con capturas de pantalla o en un cuaderno. Eso es lento, propenso a errores y esconde los números
que importan: cuánto ganas por hora, qué días rinden y cuánto efectivo deberías tener en el
bolsillo.

MiCuadre lo reemplaza con un registro que construyes mientras manejas. Funciona sin internet y
todos los datos se quedan en tu teléfono.

| Objetivo | Cómo lo logra la app |
|----------|----------------------|
| Registrar nunca debe frenarte | Inicias y terminas carreras desde la notificación o la burbuja flotante, sin abrir la app |
| Conocer tus números siempre | Totales en vivo del turno, el día, la semana y el mes |
| Saber dónde está la plata | Cada carrera guarda si fue en efectivo o transferencia; los totales muestran ambos |
| Servir a cualquier conductor | Defines tus propias plataformas en Ajustes |

## Qué hace

- **Turnos.** Te conectas cuando empiezas a trabajar, pausas (desconectas) y retomas cuando lo
  necesites. Al terminar el turno, con confirmación, ves su resumen. El tiempo conectado no cuenta
  las pausas.
- **Carreras.** Inicias una carrera y la terminas indicando la plataforma, el monto y el medio de
  pago. La última plataforma y el último medio de pago quedan preseleccionados. Si la iniciaste por
  error, la cancelas y no se registra.
- **Deducciones.** En *Ajustes › Deducciones* creas tus propios gastos (combustible, tarifa de la
  app, alimentación…), con un valor habitual opcional. Al terminar un turno la app te pregunta
  cuánto gastaste en cada uno (puedes omitirlo) y el resumen del turno muestra lo que ganaste, cada
  gasto y lo que **te quedó**. Ocultar o eliminar una deducción nunca cambia tus turnos pasados.
- **Burbuja flotante.** Opcional, se activa en *Ajustes › Burbuja flotante* y requiere el permiso
  "Mostrar sobre otras apps". Solo aparece mientras hay un turno activo y desaparece al terminarlo.
- **Resumen en inicio.**
  - *Conectado:* total del turno, tiempo conectado, cantidad de carreras y las carreras del turno.
  - *Desconectado:* resumen del día con todos los turnos, incluida la ganancia por hora.
- **Semana y mes.** Los botones de inicio muestran lo ganado (bruto). Al abrirlos, una hoja
  muestra el total, efectivo frente a transferencia, un gráfico de barras (por día en la semana, por
  semana en el mes), días trabajados y el promedio por día trabajado. Si registraste gastos, suma
  una tarjeta **Gastos y neto** con el detalle por deducción, barras que separan neto y gastos, y el
  neto por día.
- **Historial.** En *Ajustes › Historial* recorres tus años: el total, el neto y los turnos de
  cada año y de cada mes, y al abrir un mes, el detalle por semana (lunes a domingo). Todo sale de
  los datos guardados en el teléfono; nunca se borra nada.
- **Tus plataformas.** En *Ajustes › Plataformas* creas, renombras, muestras u ocultas y eliminas
  plataformas. Eliminar una nunca cambia tu historial: las carreras pasadas conservan su nombre y
  sus totales.
- **Copia de seguridad.** En *Ajustes › Copia de seguridad* exportas o restauras turnos, carreras,
  plataformas, deducciones, gastos y tema. Necesitas haber terminado el turno; uno en pausa también
  cuenta como activo. Restaurar reemplaza todo lo que hay, y *Deshacer la última restauración* lo
  trae de vuelta. Si olvidas la contraseña de una copia, no se puede recuperar. Las carreras
  restauradas no se envían a FlowTa: las dos apps cuentan juntas solo las que termines después.
- **Tema.** Sistema, claro, oscuro o automático por horario (oscuro de 18:00 a 06:00).
- **Envío a FlowTa.** Opcional, en *Ajustes › Integraciones*. Si usas
  [FlowTa](https://github.com/J4x0-o2/FlowTa) para tus finanzas, cada carrera que termines se
  registra allí como ingreso. Al activarlo, FlowTa te pide el tipo de ingreso y una cuenta para las
  carreras en efectivo y otra para las de transferencia. Si FlowTa no está disponible, las carreras
  esperan en una cola y se envían después; reenviar una carrera nunca la duplica. Si desconectas
  MiCuadre desde FlowTa, Ajustes muestra *Reconectar FlowTa*. Las carreras terminadas antes de
  activarlo no se envían.

## Cómo se cuentan los números

| Regla | Por qué |
|-------|---------|
| Un turno cuenta completo para el día en que **empezó** | Un turno nocturno de 20:00 a 02:00 es un día de trabajo, no dos |
| La semana va de lunes a hoy; el mes, del día 1 a hoy | Coincide con calendarios, cuentas y metas |
| "Por hora" aparece solo después de una hora completa conectado | Evita tarifas absurdas extrapoladas de pocos minutos |
| Una carrera debe terminarse o cancelarse antes de desconectarte | Ninguna carrera queda registrada a medias |
| Una carrera cancelada no suma | Solo cuenta lo que realmente cobraste |
| Los gastos de un turno cuentan para el día en que **empezó** el turno, igual que sus carreras | El neto de cada día y semana coincide con lo que ganaste ese día |
| Neto = lo ganado − los gastos del período; puede ser negativo | Muestra la realidad, aunque un día cueste más de lo que dejó |

## Capturas

| Resumen de hoy | En turno | Semana |
|---|---|---|
| ![Hoy](docs/images/today.png) | ![En turno](docs/images/shift.png) | ![Semana](docs/images/week.png) |

| Terminar carrera | Cancelar carrera | Terminar turno |
|---|---|---|
| ![Terminar carrera](docs/images/finish-trip.png) | ![Cancelar carrera](docs/images/cancel-trip.png) | ![Terminar turno](docs/images/end-shift-confirm.png) |

| Burbuja flotante | Panel de la burbuja | Ajustes |
|---|---|---|
| ![Burbuja](docs/images/bubble.png) | ![Panel de la burbuja](docs/images/bubble-panel.png) | ![Ajustes](docs/images/settings.png) |

| Mes | Plataformas | Modo oscuro |
|---|---|---|
| ![Mes](docs/images/month.png) | ![Plataformas](docs/images/platforms.png) | ![Modo oscuro](docs/images/home-dark.png) |

| Deducciones | Nueva deducción | Gastos del turno |
|---|---|---|
| ![Deducciones](docs/images/deductions.png) | ![Nueva deducción](docs/images/deduction-dialog.png) | ![Gastos del turno](docs/images/shift-expenses.png) |

| Te quedó | Neto semanal | Neto mensual |
|---|---|---|
| ![Resumen del turno con neto](docs/images/summary-net.png) | ![Semana con gastos y neto](docs/images/period-net-week.png) | ![Mes con gastos y neto](docs/images/period-net-month.png) |

Las capturas usan datos de demostración.

## Inicio rápido (desarrolladores)

**Requisitos:** Android Studio (versión estable reciente), JDK 17 o superior (sirve el JDK incluido
en Android Studio) y un dispositivo o emulador con Android 10 (API 29) o superior.

1. Clona el repositorio y abre la carpeta del proyecto en Android Studio.
2. Ejecuta la configuración `app` en un dispositivo o emulador.
3. Corre las pruebas:

```bash
./gradlew testDebugUnitTest   # pruebas unitarias, de Room y de Robolectric
./gradlew assembleDebug       # APK de depuración en app/build/outputs/apk/debug/
```

La versión de depuración se instala como una app aparte (`com.micuadre.app.debug`), así que nunca
toca los datos de una instalación de producción.

### Build de release

`./gradlew assembleRelease` genera el APK de producción, reducido con R8. Se firma con la clave de
subida si estos cuatro valores existen en `local.properties` (que git ignora) o como variables de
entorno:

```properties
MICUADRE_KEYSTORE_FILE=/ruta/fuera/del/repo/micuadre-upload.jks
MICUADRE_KEYSTORE_PASSWORD=...
MICUADRE_KEY_ALIAS=upload
MICUADRE_KEY_PASSWORD=...
```

Sin ellos el APK sale sin firmar (`app-release-unsigned.apk`); con solo algunos, el build falla y
dice cuáles faltan. El keystore nunca va dentro del repositorio.

**FlowTa y la firma.** MiCuadre y FlowTa se comunican con un permiso de nivel `signature`
(`com.j4x.flowta.permission.RECORD_INCOME`) que ambas apps declaran, así que deben estar firmadas
con la misma llave: las dos de depuración o las dos de release. Si mezclas una de depuración con
una de release, Android rechaza instalar la segunda (`INSTALL_FAILED_DUPLICATE_PERMISSION`).
El contrato de la integración (v1) está en el repositorio de FlowTa,
`odd/tasks/micuadre-integration.md`.

GitHub Actions (`.github/workflows/ci.yml`) corre las pruebas unitarias y los builds de depuración y
de release en cada push y pull request.

## Stack técnico

| Área | Elección |
|------|----------|
| Lenguaje | Kotlin 2.0 |
| UI | Jetpack Compose con Material 3 (tema propio, fuentes Sora y Manrope) |
| Inyección de dependencias | Hilt |
| Almacenamiento | Room (turnos, carreras, intervalos conectados, plataformas, deducciones y sus montos por turno) y DataStore (preferencias) |
| Trabajo en segundo plano | Un servicio en primer plano con acciones en la notificación, una ventana superpuesta (burbuja) y WorkManager para enviar carreras a FlowTa |
| Asincronía | Kotlin Coroutines y Flow |
| Pruebas | JUnit 4, Robolectric, `MigrationTestHelper` de Room (unas 850 pruebas) |
| Build | Gradle Kotlin DSL con catálogo de versiones; `minSdk 29`, `targetSdk 35` |

## Arquitectura

El código sigue una arquitectura por capas (clean): la UI depende del dominio y el dominio no sabe
nada del almacenamiento de Android.

```text
app/src/main/kotlin/com/micuadre/app/
├── domain/        Reglas de negocio: modelos, interfaces de repositorio, casos de uso
├── data/          Entidades de Room, DAOs, migraciones e implementaciones de repositorio
├── presentation/  ViewModels, coordinadores, modelos de UI y pantallas Compose
├── service/       Servicio del turno en primer plano, notificación y su máquina de estados
├── overlay/       Burbuja flotante: ventana, panel, arrastre y permiso
├── flowta/        Integración con FlowTa: cliente del provider, cola de envío y worker
├── ui/theme/      Colores, tipografía y tema
├── di/            Módulos de Hilt
└── util/          Utilidades de formato, versión y tiempo
```

Decisiones clave:

- **Las migraciones de base de datos son reales y están probadas.** Cada versión del esquema (hoy
  v6) trae una `Migration` y una prueba con `MigrationTestHelper` que la ejecuta sobre datos
  existentes.
- **El tiempo se inyecta.** Un `Clock` y la zona horaria los provee Hilt, así que los límites de
  día, semana y mes, el cambio de medianoche y los cambios de zona horaria tienen pruebas unitarias.
- **La lógica vive fuera de los composables.** Las pantallas solo pintan modelos de UI puros,
  cubiertos con pruebas JVM simples. La burbuja sigue la misma regla: posición, arrastre, visibilidad
  y acciones del panel son lógica pura con pruebas.

## Versionado

La app sigue [Semantic Versioning](https://semver.org). La versión vive en un solo archivo,
`version.properties`, y el `versionCode` de Android se deriva de ella como
`major × 10000 + minor × 100 + patch`. La versión instalada se ve en *Ajustes › Acerca de*. Cada
versión se etiqueta en git (`v1.0.0`) y los cambios se listan en [CHANGELOG.md](CHANGELOG.md).

## Hoja de ruta

- Sincronización opcional de las carreras con Google Sheets.

## Estado del proyecto

MiCuadre está en desarrollo activo (versión actual **1.5.0**). Su autor la usa primero como
herramienta diaria de conductor, con el objetivo de abrirla a cualquier conductor de plataformas.
