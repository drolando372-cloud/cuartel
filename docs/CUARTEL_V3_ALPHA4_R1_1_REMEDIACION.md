# CUARTEL V3 Alpha4 R1.1 — Remediación de integridad

## Alcance

Continuar la remediación sobre R1 sin sustituir el proyecto original ni introducir una base de datos Room que no existe en esta rama. Los cambios se concentran en persistencia, series, cierre de sesión y analítica.

## Decisiones funcionales

1. Una sesión detenida por dolor conserva los registros y la alerta, se clasifica como `STOPPED_PAIN`, nunca se marca como misión completada y bloquea otra sesión durante el resto del día.
2. Las sesiones completas, parciales y detenidas se conservan con un registro de ciclo de vida independiente de los eventos de serie. Una sesión detenida también cuenta como parcial, y aparece como subconjunto detenido.
3. Las repeticiones reales pueden superar el objetivo inicial. El objetivo no cierra automáticamente la serie.
4. Superar el objetivo no provoca progresión automática. El motor solo sugiere progresión si cada serie coincide exactamente con la prescripción y cumple técnica/margen/recuperación.
5. Cada serie nueva tiene un identificador estable dentro de la sesión. El guardado bloquea el botón durante la escritura y el historial rechaza un identificador repetido.
6. El historial no se trunca a una cantidad fija de eventos.
7. El reinicio total elimina historial de entrenamiento, ciclo de vida y preferencias locales, únicamente por la ruta de reinicio ya protegida por confirmación.

## Persistencia y compatibilidad

- Nuevo `AppendOnlyLog`: escritura en archivo privado, `fsync`, lectura completa, reemplazo, borrado y append idempotente.
- `Store` migra `training_history` y `session_lifecycle` desde preferencias antiguas al primer uso. La línea de migración se separa correctamente incluso si el texto antiguo no terminaba en salto de línea.
- `AnalyticsEngine.decode` mantiene compatibilidad con filas históricas de 8 campos y lee el formato nuevo de 10 campos.
- Los marcadores de ciclo de vida se escriben en un archivo separado y no alteran las filas antiguas.
- Reiniciar CUARTEL borra los archivos de historial y las preferencias.

## Cambios de entrenador

- El contador puede continuar después de alcanzar el objetivo previsto, hasta que el usuario termine la serie.
- La revisión permite corregir las repeticiones hasta un límite defensivo de 1.000.
- El guardado usa `sessionId + exerciseIndex + setIndex` como identificador del evento.
- Las claves de resumen por ejercicio también son únicas por sesión y ejercicio; ya no se sobrescriben al repetir el mismo ejercicio el mismo día.
- El resumen suma los eventos persistidos de la sesión.

## Pruebas añadidas

- Retención de más de 1.500 filas.
- Append idempotente por identificador.
- Separación entre filas de historial migradas y nuevas aunque el legado no tenga salto final.
- Lectura del formato antiguo y nuevo del historial.
- Repeticiones extra sin progresión automática.
- Clasificación de sesión completa, parcial y detenida por dolor.
- Tempo que sigue contando después del objetivo inicial.

## Resultado de validación

Se ejecutaron 44 pruebas de dominio en un runner Kotlin aislado: 44 PASS. Este resultado no sustituye la ejecución oficial de Gradle/JUnit.

Los motores y `Data.kt` compilaron con Kotlin aislado; las pruebas de humo cubrieron persistencia, migración, idempotencia, analítica y progresión. La compilación Android/Compose completa queda pendiente de GitHub Actions porque el entorno local de esta ejecución no dispone de Gradle ni Android SDK.
