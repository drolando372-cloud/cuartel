# CUARTEL V3 — Estado de integración

Fecha de corte: 5 de diciembre de 2026.

## Estado actual

**Alpha4 R1.1 — candidata de remediación; compilación Android y certificación física pendientes.** Esta revisión consolida la integridad del historial, el registro de repeticiones reales, la clasificación de cierres de sesión y la protección frente al doble guardado.

| Área | Estado R1.1 | Lo que todavía debe verificarse |
|---|---|---|
| M1 Evaluación | Se conserva la evaluación previa | Recorrido inicial completo y repetición de evaluación sin pérdida del historial |
| M2 Entrenador | Ciclos de tempo continuos; serie finalizada por el usuario; reps reales por encima del objetivo admitidas | Compilación Compose y prueba física de todas las variantes |
| M3 Progresión/recuperación | Las reps extra se conservan, pero no activan progresión; se mantiene la evaluación conservadora | Validación longitudinal en teléfono y verificación de cada transición |
| M4 Nutrición | Catálogo, menús y diario R1 se conservan | Verificación de porciones y deduplicación entre menú y registro manual siguen pendientes |
| M5 Historial | Registro append-only, migración desde preferencias antiguas, eventos idempotentes y estado de cierre | Prueba prolongada de almacenamiento en dispositivo y revisión de analítica real |
| M6 Cámara | No implementada | No hay cámara, análisis de pose ni detección automática |
| M7 Identidad visual | Se conserva el estado R1 | Rediseño visual integral y biblioteca 3D de todos los ejercicios pendientes |
| M8 Certificación | Motores y persistencia probados en compilación Kotlin aislada | GitHub Actions, APK, instalación y matriz física pendientes |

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
- 44 pruebas de dominio se ejecutaron en un runner Kotlin aislado: 44 PASS. Este runner comprueba las funciones de prueba, pero no sustituye la ejecución oficial con Gradle/JUnit.

**No se ejecutó `gradle testDebugUnitTest assembleDebug`**: este entorno no tiene Gradle instalado, Gradle Wrapper ni Android SDK. Por tanto no se certifica compilación Compose ni se declara el APK como probado.

## Límites conservados

- El contador usa ciclos de tempo autoinformados; no detecta el cuerpo ni verifica biomecánica.
- Si una sesión se detiene por dolor, la app guarda una alerta diaria y bloquea el inicio de otra sesión hasta el día siguiente.
- No se implementaron voz, cámara, reprogramación automática completa ni migración Room. R1 no tenía Room ni una base de datos Room que migrar; R1.1 mantiene el modelo de persistencia compatible y mueve únicamente los dos historiales a archivos locales.
- No se ha resuelto la deduplicación de comida entre un menú confirmado y un registro manual coincidente.
- La animación 3D original sigue limitada a flexiones inclinadas; no se duplica ese GIF en otros ejercicios.

## Criterio de entrega

R1.1 es una **candidata de código**. No reemplazar la versión instalada ni llamarla estable hasta que GitHub Actions pase `testDebugUnitTest` y `assembleDebug`, se instale el APK descargado y se complete la matriz de pruebas en el dispositivo.
