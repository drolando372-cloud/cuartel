# Changelog — CUARTEL V3 Alpha 4 R1.2

- Añade una misión obligatoria de adaptación inicial inmediatamente después de la primera evaluación física.
- La primera misión usa temporalmente un máximo de 2 series, 4–6 repeticiones y 120 segundos de descanso orientativo; la prescripción normal no se sobrescribe.
- Registra la fecha de entrenamiento al guardar la primera serie, también en sesiones parciales o detenidas.
- El calendario impide iniciar otra sesión antes de que transcurran dos fechas naturales desde el último entrenamiento registrado. Si se acepta una sesión en día libre, el reajuste se confirma al guardar la primera serie; persiste desplazamiento de días y rotación A/B/C, no cambia si se cancela antes de guardar y revierte el ajuste si aparece dolor durante la sesión.
- Los perfiles antiguos evaluados pero sin ningún entrenamiento registrado reciben la misión inicial de adaptación tras actualizar.
- Rediseña Inicio alrededor de la orden del día, una acción principal, el primer ejercicio, la preparación y los últimos siete días.
- Añade un historial semanal real: ya no muestra el total histórico como si fuera el total de esta semana.
- La búsqueda de alimentos pasa a ser global cuando se escribe una consulta; la categoría solo filtra cuando el buscador está vacío.
- Hace que las animaciones sigan el ciclo BAJA/PAUSA/SUBE de la sesión y que los ejercicios de estabilidad usen las indicaciones EXTIENDE/PAUSA/REGRESA.
- Añade escenas específicas para variantes que cambian apoyo o postura: flexiones inclinadas/suelo/pies elevados, flexiones pike, fondos, flexiones declinadas, zancada asistida y dead bug. Las variantes que solo cambian el tempo o la carga reutilizan la misma mecánica.
- Corrige la variante inicial de dead bug para que represente una extensión de pierna y no una postura estática.
- Corrige la orientación del ciclo animado en step-ups, remos, curl, press militar y pájaros inclinados.
- Reutiliza la misma demostración en variantes cuya diferencia es únicamente la carga, evitando animaciones redundantes.
- Aumenta `versionCode` a 9 y establece `versionName` `3.0-alpha4-r1.2-candidate`.

## Límites de esta candidata

- La figura animada continúa siendo una ilustración esquemática 2D; no es una demostración biomecánica ni detección automática del cuerpo.
- Las 14 escenas base cubren los 14 ejercicios del catálogo. Las variantes con diferencias reales de apoyo/postura cuentan con geometría propia; las diferencias solo de carga o tempo comparten la misma mecánica, según el criterio funcional aprobado.
- Las variantes y sus movimientos deben pasar una revisión visual completa en un teléfono Android antes de certificar la candidata.
- La compilación Android/Compose oficial queda pendiente de GitHub Actions; esta ejecución no dispone de Gradle ni Android SDK.
