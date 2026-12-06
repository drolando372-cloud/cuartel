# Changelog — CUARTEL V3 Alpha4 R1.1

- Reemplaza el historial de entrenamiento limitado a 1.500 líneas por registro local append-only.
- Migra registros históricos desde SharedPreferences sin alterar su formato original.
- Incorpora ciclo de vida de sesión: completa, parcial, detenida por dolor, detenida por tiempo o cancelada.
- Registra repeticiones reales por encima del objetivo inicial y evita progresión automática por superar el objetivo.
- Evita el cierre automático de una serie al llegar a las repeticiones previstas.
- Añade bloqueo de guardado e identificadores idempotentes por serie.
- Evita sobrescribir los registros de un mismo ejercicio cuando se repite en la misma fecha.
- Refresca la analítica al entrar con los snapshots actuales de historial y ciclo de vida.
- El reinicio total limpia también los archivos de historial.
- Incrementa `versionCode` a 8 y `versionName` a `3.0-alpha4-r1.1-candidate`.
