# CUARTEL V3 — Alpha 4 candidata

Fecha: 2026-12-05. Esta entrega amplía Alpha 3 sin afirmar certificación Android.

## Integrado en código

### M1 — Evaluación
- Se conserva la evaluación por patrones y el registro de síntomas separado.
- La evaluación no cambia una categoría general de fuerza ni la frecuencia semanal.

### M2 — Sesión
- Se conserva la confirmación antes de cada serie, el registro manual de repeticiones, técnica, RIR y dolor.
- Cada serie confirmada añade un evento persistente con fecha, sesión, ejercicio, objetivo, repeticiones reales, técnica, RIR y dolor.

### M3 — Progresión, recuperación y calendario
- Nuevo `TrainingProgressionEngine` por ejercicio.
- Progresar requiere dos sesiones consecutivas con objetivo completo, técnica limpia, RIR >= 3 y recuperación suficiente.
- Una única sesión no dispara progresión. El sistema puede mantener, progresar un solo escalón, reducir dificultad tras dos sesiones difíciles, recomendar descanso o exigir revisión.
- No acorta descansos como mecanismo automático de dificultad.
- Se incorpora autoevaluación de preparación, molestias musculares y fatiga en Inicio.
- La programación puede guardar la fecha y rutina de la próxima misión para mostrarla en Inicio como recordatorio; no se presenta como un algoritmo de reprogramación automática completo.
- Una sesión detenida por dolor o por límite de tiempo conserva las series confirmadas, pero no se marca como misión semanal completada.
- La frecuencia se elige como 2 o 3 días/semana y no depende de la etiqueta de fuerza. Dos días usan una rutina de cuerpo completo; tres días alternan tres variantes también de cuerpo completo. El remo bajo una cama se sustituyó por remo con mochila apoyado; los step-ups sobre silla por zancada atrás asistida.

### M4 — Nutrición
- El cálculo ya no impone 2 g/kg a todos. Usa 1,6 g/kg como referencia inicial dentro de un intervalo de 1,4–2,0 g/kg.
- La estimación energética usa actividad diaria declarada, separada del nivel de fuerza.
- No se reduce automáticamente la energía en días de descanso.
- El registro manual exige seleccionar alimento, ajustar cantidad y confirmar consumo real. Los menús siguen siendo propuestas y requieren confirmación.
- Los rangos del estimador son para adultos; no es prescripción clínica.
- Los alimentos ya registrados aparecen con su cantidad del día y un aviso antes de añadir más; el usuario debe confirmar únicamente porciones adicionales reales. El modelo actual todavía no realiza deduplicación automática entre un menú confirmado y una entrada manual coincidente.

### M5 — Historial y analítica
- Persistencia local de eventos por serie, con límite de 1.500 eventos para evitar crecimiento ilimitado de preferencias.
- Resumen de sesiones (incluye sesiones con alertas de dolor), series, repeticiones limpias, volumen intentado y alertas de dolor.
- Visualización de volumen limpio de siete días y totales por ejercicio.
- Los datos autoinformados no se presentan como mediciones de cámara.

### M7 — Identidad visual
- Se oscurece el fondo y se refuerza el contraste negro/verde militar/naranja.
- Se conserva legibilidad y jerarquía; se agregan ilustraciones animadas para remo con mochila, zancada atrás asistida, dead bug y pájaros inclinados, sin afirmar que estén sincronizadas con el cronómetro.

### M8 — Pruebas y CI
- Se añaden pruebas unitarias para progresión, recuperación, calendario, nutrición y analítica.
- GitHub Actions conserva `testDebugUnitTest` y `assembleDebug`; el artefacto pasa a llamarse Alpha 4 candidata.

## No integrado / no certificado

- M6 Cámara: no se incluye captura, pose estimation, conteo automático ni permiso de cámara. La guía informa de esta limitación. No se simula una función inexistente.
- No se pudo compilar el APK Android en este entorno: no hay Gradle/Android SDK instalado. La validación Compose, JUnit en Android, APK e instalación física siguen pendientes de GitHub Actions y teléfono.
- No se han probado en un dispositivo migraciones, rendimiento, persistencia tras reinstalación ni el flujo completo de todas las pantallas.
- El almacenamiento sigue basado en SharedPreferences; no es todavía una base transaccional con migraciones Room. No se afirma que la persistencia sea de nivel productivo.

## Próximas pruebas obligatorias

1. GitHub Actions debe ejecutar `testDebugUnitTest assembleDebug` y producir `app-debug.apk`.
2. Instalar abriendo el APK directamente desde Android, sin depender de Termux.
3. Completar evaluación M1 y repetirla; verificar lectura de resultados antiguos.
4. Realizar dos sesiones sólidas del mismo ejercicio y comprobar que solo entonces aparece una recomendación de progresión.
5. Probar dolor y recuperación baja; no debe subir la dificultad.
6. Confirmar alimentos individuales y menús; deshacer registros y comprobar totales.
7. Cerrar y abrir la app; revisar historial, perfil, plan por ejercicio y comidas.
8. Revisar visualmente las cinco pestañas y la rutina D de cuerpo completo.

## Criterio de etiqueta

Alpha 4 es **candidata de integración de código**. No es APK compilada, no está instalada y no está certificada hasta completar CI y pruebas reales.


---

# Anexo R1 — Remediación posterior a la prueba de uso

Los cambios de este anexo pertenecen a la candidata `3.0-alpha4-r1-candidate`; no estaban en la primera Alpha4. Ver `CUARTEL_V3_ALPHA4_R1_REMEDIACION.md` para criterios y límites.

- Ejecución de serie continua con conteo de ciclos guiados, corrección de reps al final y sin confirmación manual repetida.
- GIF 3D local original para flexiones inclinadas (85 frames interpolados, 10–20 ms por frame), sincronizado con el temporizador.
- Instrucciones por variante para flexiones, flexiones pike, zancada atrás y goblet squat.
- Descanso base según ejercicio, ajuste por esfuerzo y opción de continuar al recuperar control.
- Catálogo alimentario ampliado a 82 items; 13 menús; búsqueda y diario editable con cantidades/macros.
- Explicaciones del calendario y de las repeticiones limpias, controles de recuperación más claros y reinicio completo confirmado.

No equivale a certificación: compilación de Android, JUnit en CI e instalación/prueba real siguen pendientes.
