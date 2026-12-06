# CUARTEL V3 Alpha 4 R1.2 — Implementación funcional inicial

## Base conservada

R1.2 parte de `CUARTEL_V3_R1_1_SOURCE.zip`, rama `alpha4-r1.1-remediacion`, commit `bb3c38d`. Se conservan `AppendOnlyLog`, los dos registros append-only, la migración desde preferencias antiguas, los identificadores idempotentes de serie y el ciclo de vida de sesión. No se introduce Room.

## 1. Animaciones y variantes

Se verificó que los 14 nombres de `EXS` tienen una escena en `ANIMS`:

1. Flexiones
2. Fondos de tríceps
3. Flexiones pike
4. Flexiones declinadas
5. Sentadilla búlgara
6. Goblet squat
7. Peso muerto rumano
8. Remo unilateral
9. Remo con mochila
10. Zancada atrás asistida
11. Curl de bíceps
12. Press militar
13. Pájaros inclinados
14. Dead bug

Las variantes se resuelven según su diferencia funcional:

- Flexiones: apoyo alto/inclinado (GIF existente), suelo y pies elevados.
- Fondos: pies en el suelo, pies elevados y una pierna levantada.
- Pike: pies en el suelo, pies en apoyo elevado y pies contra pared.
- Flexiones declinadas: cama/apoyo bajo frente a silla; los niveles 1 y 2 comparten la misma escena porque el nivel 2 solo cambia el tempo de bajada.
- Zancada atrás asistida: mano en pared, versión sin apoyo y versión con carga.
- Dead bug: extremidades por separado, brazo/pierna contrarios y palanca más larga.
- Sentadilla búlgara, goblet squat, peso muerto rumano, remos, curl, press militar y pájaros reutilizan la misma mecánica cuando el cambio es solo de carga.

El progreso visual ahora se vincula al ciclo guiado: la escena recorre la fase excéntrica, mantiene la pausa y regresa durante la fase concéntrica. Se corrigió la dirección en ejercicios cuyo gesto principal era empujar, remar o flexionar el codo. Dead bug cambia sus señales a “EXTIENDE / PAUSA / REGRESA”.

Las instrucciones escritas se ajustaron para fondos, flexiones declinadas, flexiones inclinadas y dead bug para que describan la variante seleccionada y las condiciones de apoyo. El fondo o apoyo debe ser estable; se advierte explícitamente que no se use una silla que se deslice.

## 2. Primera sesión de adaptación

La primera finalización del flujo de evaluación crea `initial_adaptation_pending=1`. Repetir la evaluación desde un perfil ya configurado no reinicia esta bandera. También se migra un perfil antiguo ya evaluado pero sin historial, fecha ni misión completada para que reciba esa primera sesión al actualizar.

Mientras está pendiente, la app muestra “PRIMERA MISIÓN · ADAPTACIÓN”, ofrece la rutina correspondiente a la frecuencia elegida y aplica un ajuste temporal sin sobrescribir la progresión normal:

- máximo de 2 series;
- 4–6 repeticiones por serie;
- al menos 120 segundos de descanso orientativo.

La bandera se elimina solo al completar la misión. Una sesión parcial no se declara completada y conserva pendiente la adaptación para otra fecha elegible.

## 3. Calendario y recuperación

Al guardar cada serie, el almacenamiento registra `last_training_session_date`. La fecha también queda registrada si la sesión se detiene o termina parcialmente.

El calendario considera no elegible una nueva sesión antes de dos fechas naturales desde la última sesión guardada. Después busca la siguiente fecha que coincida con el patrón de 2 o 3 días. Si se acepta entrenar en un día libre, el cambio no se aplica al pulsar el botón: queda pendiente y se confirma al guardar la primera serie real. En ese momento se calcula una fecha elegible, se persiste el desplazamiento semanal y, para la rutina de tres días, la rotación necesaria para mantener el orden A/B/C. Si se cancela antes de guardar, no se altera el calendario. Si aparece dolor en cualquier serie, se restaura el calendario anterior y se mantiene el registro de la sesión detenida. La sesión real queda fechada para que el siguiente día respete la recuperación.

El motor conserva la progresión por ejercicio de R1.1: una sesión extra, más días entrenados o superar el objetivo de repeticiones no sube el nivel automáticamente.

## 4. Inicio

Se redujo la apariencia de formulario. Inicio presenta primero la orden del día y su acción principal; después muestra el primer ejercicio y su variante, el control de preparación, un calendario de los últimos siete días y una explicación breve de cómo progresa el usuario.

El contador “misiones completas” ahora se limita a los últimos siete días, no al conjunto histórico completo.

## 5. Nutrición

Si el campo de búsqueda contiene texto, la búsqueda examina todo el catálogo aunque permanezca seleccionada otra categoría. Las categorías siguen funcionando como filtro cuando no hay una consulta escrita. Se añade la opción “Todas”.

## Pruebas y certificación

- Pruebas de dominio: 51 métodos de prueba de los archivos de test ejecutados en un runner Kotlin de compatibilidad: 51 PASS. No equivale al test runner oficial de Gradle/JUnit.
- Calendario: 133 comprobaciones exhaustivas PASS de rotación, orden A/B/C y separación mínima entre sesiones; 7 casos JUnit añadidos para Actions.
- Animación: 7 comprobaciones smoke PASS de escenas/variantes y cobertura 14/14 de nombres de `EXS`; 6 casos JUnit añadidos para Actions.
- Integridad de persistencia de R1.1: conservada sin cambios funcionales deliberados.
- `git diff --check`: validado contra la fuente R1.1 al preparar el paquete final.
- Gradle/JUnit Android y compilación Compose: pendientes de GitHub Actions.
- Matriz de prueba visual en el Motorola: pendiente; en particular, validar la postura de cada variante, el apoyo y la dirección de cada fase.

R1.2 es una candidata de desarrollo, no una versión certificada. No sustituir la APK instalada hasta pasar Actions y la prueba física.
