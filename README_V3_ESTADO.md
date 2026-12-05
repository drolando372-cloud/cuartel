# CUARTEL V3 — Estado de integración

Fecha de corte: 5 de diciembre de 2026.

## Estado actual

**Alpha 4 candidata de código — no certificada como APK.** Se recuperó la base de V2 y se integraron en el árbol de trabajo la evaluación M1, la sesión guiada M2, el primer motor M3, el cálculo/registro nutricional M4 y analítica inicial M5.

| Área | Estado de código | Validación real disponible |
|---|---|---|
| M0 Auditoría y arquitectura | Documentado | Fuente V2 y paquetes candidatos inspeccionados |
| M1 Evaluación por patrones | Integrado | Motor Kotlin aislado verificado; falta flujo completo Android |
| M2 Entrenador de sesión | Integrado | Motor Kotlin aislado verificado; falta Compose/APK/dispositivo |
| M3 Progresión y recuperación | Primera versión integrada | Smoke tests de reglas puros; falta JUnit/Android y uso prolongado |
| M4 Nutrición y diario | Primera versión integrada | Cálculo Kotlin aislado; registro UI y persistencia no probados en teléfono |
| M5 Historial y calendario | Analítica inicial integrada | Motor puro verificado; no es todavía analítica longitudinal completa |
| M6 Cámara asistida | No implementado | No hay permiso, captura, estimación de pose ni conteo automático |
| M7 Identidad visual | Ajuste inicial integrado | Revisión visual pendiente en dispositivo y tamaños distintos |
| M8 Certificación | Pendiente | CI, APK, instalación directa y prueba física aún no comprobadas |

## Base técnica

- Kotlin + Jetpack Compose, operación offline.
- `applicationId`: `com.cuartel.app`.
- `compileSdk 34`, `minSdk 24`, `targetSdk 34`.
- Java 17, Android Gradle Plugin 8.5.2, Kotlin 1.9.24 y Gradle 8.9 en CI.
- Almacenamiento local actual: `SharedPreferences`. No afirmar propiedades transaccionales ni migraciones Room.
- El workflow `.github/workflows/build.yml` ejecuta `testDebugUnitTest assembleDebug` y publica `app-debug.apk` como artefacto.

## Cambios relevantes de Alpha 4

- Progresión individual por ejercicio; exige dos sesiones consecutivas completas, técnica limpia, RIR de al menos 3 y recuperación adecuada para subir un único escalón.
- Dos sesiones difíciles pueden sugerir reducir una variable; dolor exige revisión; fatiga o recuperación insuficiente bloquean la progresión.
- Frecuencia inicial configurable de 2 o 3 días, independiente de una clasificación global de fuerza.
- Rutinas de cuerpo completo; dos días usan una sesión global y tres días alternan tres rutinas. Se sustituyó el remo bajo la cama por remo con mochila y los step-ups sobre silla por zancada atrás asistida.
- Nutrición con estimación Mifflin-St Jeor, actividad diaria separada de fuerza y proteína de referencia de 1,6 g/kg dentro de rango 1,4–2,0 g/kg.
- La app no recorta automáticamente las calorías en días de descanso.
- Registro manual de alimentos y menús requiere confirmación explícita del consumo.
- Historial local por serie: fecha, sesión, ejercicio, reps objetivo/real, técnica, RIR y dolor; límite de 1.500 eventos.
- Panel de rendimiento inicial: volumen limpio de siete días, totales por ejercicio, sesiones, series y alertas de dolor. Los intentos parciales se cuentan como sesiones registradas; solo las misiones completadas se suman a la adherencia semanal.
- Se conserva el esquema de preferencias V2 y se añaden claves nuevas; no se migran datos a Room.

## Verificación que sí se ejecutó en este entorno

- Compilación Kotlin de los motores puros de evaluación, sesión, progresión, nutrición y analítica.
- Smoke tests manuales del motor puro para progresión tras dos sesiones, bloqueo por recuperación baja, nutrición, analítica y calendario.
- Revisión estática de nombres de ejercicios y rutinas.

## Lo que no se ha verificado

- No se ejecutó `gradle testDebugUnitTest assembleDebug` en Android SDK.
- No se generó APK Alpha 4 en este entorno; no se debe instalar sobre V2 todavía.
- Las pruebas JUnit están definidas, pero no se declara que hayan pasado en el runner Android.
- Falta abrir el APK directamente desde Android, validar instalación/actualización y revisar cada flujo en el Motorola/teléfono de destino.
- Falta confirmar persistencia tras cierre, migración de datos V2, rendimiento y diseño responsive.
- La cámara está deliberadamente ausente en esta candidata.

## Regla de entrega

No reemplazar el APK instalado ni llamar “estable” a Alpha 4 hasta que GitHub Actions pase las pruebas/build, se descargue el APK resultante y se complete la prueba en dispositivo. El usuario debe abrir el APK desde Android; no depender de instalarlo desde Termux.
