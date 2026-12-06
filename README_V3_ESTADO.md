# CUARTEL V3 — Estado de integración

Fecha de corte: 5 de diciembre de 2026.

## Estado actual

**Alpha4 R1.2 — candidata de desarrollo; compilación Android y certificación física pendientes.** Conserva la integridad de datos de R1.1 y añade la misión inicial de adaptación, una portada centrada en la sesión, calendario consciente de la última fecha real, búsqueda global de alimentos y escenas de animación por variante funcional.

| Área | Estado R1.2 | Lo que todavía debe verificarse |
|---|---|---|
| M1 Evaluación | Se conserva la evaluación previa | Recorrido inicial completo y repetición de evaluación sin pérdida del historial |
| M2 Entrenador | Ciclos de tempo continuos y ahora sincronizados con la animación; instrucciones específicas en variantes principales | Revisión física de cada escena, postura y recorrido |
| M3 Progresión/recuperación | Primera sesión de adaptación, volumen inicial conservador y bloqueo de sesiones demasiado próximas por fecha real | Validar reprogramación y recuperación en el teléfono |
| M4 Nutrición | Búsqueda global independizada de la categoría; menús y diario se conservan | Verificar resultados, porciones y deduplicación entre menú/manual |
| M5 Historial | Registro append-only, migración desde preferencias antiguas, eventos idempotentes y estado de cierre | Prueba prolongada de almacenamiento en dispositivo y revisión de analítica real |
| M6 Cámara | No implementada | No hay cámara, análisis de pose ni detección automática |
| M7 Identidad visual | Inicio reorganizado por misión; catálogo de 14 escenas 2D con variantes de apoyo/postura | Mejorar anatomía visual y revisar cada variante en dispositivo; aún no es 3D |
| M8 Certificación | Motores y persistencia probados en compilación Kotlin aislada | GitHub Actions, APK, instalación y matriz física pendientes |

## Cambios R1.2

- Consulta `docs/CUARTEL_V3_ALPHA4_R1_2_IMPLEMENTACION.md` para el inventario de 14 ejercicios, las reglas de variantes y el comportamiento de Inicio, adaptación, calendario y nutrición.
- Changelog: `docs/CHANGELOG_R1_2.md`.

## Cambios R1.1

### Persistencia del historial
- `training_history` y `session_lifecycle` pasan a archivos locales append-only en el almacenamiento privado de la aplicación.
- Se elimina el recorte silencioso a las últimas 1.500 líneas.
- En el primer arranque, los registros antiguos que permanecen en `SharedPreferences` se copian al archivo correspondiente y se retira la copia antigua solo después de escribirla.
- Se conserva el formato anterior de 8 campos para lectura histórica; los registros nuevos incorporan índice de serie e identificador idempotente.
- Las escrituras sincronizan el descriptor del archivo (`fsync`).
- El reinicio total elimina los dos archivos de historial además de limpiar `SharedPreferences`.

### Registro de series y progresión
- La serie no se cierra automáticamente al alcanzar el objetivo inicial; el usuario decide cuándo terminarla, sin que la app le exija continuar.
- El contador temporal y la corrección manual permiten registrar hasta 1.000 repeticiones reales por serie.
- Una serie con más repeticiones que las previstas queda registrada tal como se informó.
- Superar el objetivo no activa progresión automática: la progresión exige series comparables con el número objetivo exacto, técnica limpia y margen suficiente.
- El guardado cambia a estado `saving` antes de escribir y cada serie usa un identificador único; una repetición accidental de la misma operación no añade otro evento.
- El resumen calcula el total desde los eventos guardados de la sesión, no desde el objetivo planeado.

### Estado de cada sesión
- `COMPLETED`: misión terminada.
- `PARTIAL`: hay registros guardados, pero no se completó la misión.
- `STOPPED_PAIN`: la sesión se detuvo después de registrar dolor; conserva la serie y la alerta, no marca el día como misión completada y bloquea nuevas sesiones durante el resto del día.
- `STOPPED_TIMEOUT`: se detuvo por el límite de duración.
- `CANCELLED`: no hubo ninguna serie guardada.
- La analítica distingue sesiones completas, parciales y detenidas. Las detenidas por dolor o tiempo también cuentan como parciales, y se identifican como subconjunto. Las sesiones antiguas sin marcador de cierre quedan como no clasificadas; no se inventa retroactivamente su estado.

## Verificación ejecutada en este entorno

- `kotlinc` compiló los motores puros modificados (`AppendOnlyLog`, `AnalyticsEngine`, `SessionEngine`, `TrainingSystem` y `GuidedTempoEngine`).
- Prueba de humo Kotlin: se conservaron 1.605+ registros, se rechazó un ID de serie duplicado, se hizo round-trip de repeticiones extra y se clasificaron sesiones completas/parciales/detenidas.
- La prueba de progresión confirmó que las repeticiones extra no activan progresión automática.
- `Data.kt` compiló con dobles mínimos de `Context`, `SharedPreferences` y `Color`.
- Prueba integrada del almacenamiento con dobles Android: migración de historial antiguo sin salto final, conservación de más de 1.500 filas, lectura tras recrear `Store` y eliminación de archivos en el reinicio total.
- Se agregaron pruebas JUnit para estos comportamientos y regresiones.
- R1.2: los motores puros compilaron con `kotlinc`; 51 pruebas de dominio existentes/actualizadas se ejecutaron mediante un runner Kotlin de compatibilidad: 51 PASS. Este runner no sustituye la ejecución oficial con Gradle/JUnit.
- R1.2: 7 comprobaciones smoke de geometría animada PASS; catálogo base 14/14; se añadieron 6 pruebas JUnit de variantes para Actions.
- R1.2: 133 comprobaciones exhaustivas del calendario PASS (rotación, orden de rutinas y separación mínima); se incorporaron 7 casos JUnit. La integración oficial sigue pendiente de Actions.

**No se ejecutó `gradle testDebugUnitTest assembleDebug`**: este entorno no tiene Gradle instalado, Gradle Wrapper ni Android SDK. Por tanto no se certifica compilación Compose ni se declara el APK como probado.

## Límites conservados

- El contador usa ciclos de tempo autoinformados; no detecta el cuerpo ni verifica biomecánica.
- Si una sesión se detiene por dolor, la app guarda una alerta diaria y bloquea el inicio de otra sesión hasta el día siguiente.
- No se implementaron voz, cámara ni una reprogramación adaptativa completa basada en fatiga y disponibilidad. R1.2 sí reprograma una sesión adelantada: persiste desplazamiento y rotación al guardar una serie real, y revierte el cambio si aparece dolor en la sesión. No se introduce Room porque R1 no contenía una base de datos Room que migrar.
- No se ha resuelto la deduplicación de comida entre un menú confirmado y un registro manual coincidente.
- Las escenas se mantienen esquemáticas en 2D y todavía requieren una revisión física completa; no se afirma que todas las posturas hayan sido certificadas.

## Criterio de entrega

R1.2 es una **candidata de código** sobre la base R1.1. No reemplazar la versión instalada ni llamarla estable hasta que GitHub Actions pase `testDebugUnitTest` y `assembleDebug`, se instale el APK descargado y se complete la matriz de pruebas en el dispositivo.
