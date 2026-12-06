# CUARTEL V3 Alpha4 R1 — Remediación derivada de la prueba de uso

## Motivo
La prueba real mostró que la sesión exigía un toque por repetición, la animación de flexiones no correspondía a la variante inicial, el descanso era un valor universal, el diario no mostraba el consumo completo y el reinicio total no existía. Esta revisión ataca esos defectos sin desechar los motores M1–M5.

## Criterios de aceptación para la siguiente prueba de teléfono

1. En flexiones inclinadas, la animación debe mostrar manos sobre una superficie elevada y estable, y las instrucciones deben coincidir con esa variante.
2. Al iniciar serie, el ritmo debe avanzar en ciclos 2-1-2 continuos. No debe aparecer un botón de confirmación en cada repetición.
3. Al tocar “Terminar serie”, el usuario debe ver el total de ciclos contados y poder corregirlo antes de guardar.
4. La pantalla de registro debe permitir indicar técnica mantenida, deteriorada o perdida, RIR y dolor.
5. Al registrar dolor, la sesión debe detenerse y guardar la serie como registro parcial.
6. La recuperación debe mostrar un tiempo orientativo por ejercicio y añadir margen tras una serie cerca del fallo o con técnica deteriorada; el usuario debe poder continuar cuando esté preparado.
7. En un día libre debe explicarse la siguiente sesión y advertirse antes de entrenar fuera del calendario.
8. El diario debe mostrar cada alimento consumido, cantidades y macros; debe permitir corregir o eliminar cantidades.
9. La búsqueda debe encontrar alimentos por nombre dentro de la categoría elegida.
10. “Repetir evaluación física” conserva el historial; “Reiniciar CUARTEL desde cero” borra el estado local solo después de confirmación.
11. La gráfica debe explicar “repeticiones limpias” sin llamarlo volumen muscular.

## Nutrición

- 82 alimentos únicos en cinco categorías; se diferencian preparaciones como carne de res asada, carne de res guisada, carne molida asada y carne molida guisada.
- 16 propuestas: 7 para días de entrenamiento, 5 para recuperación y 4 alternativas económicas. Las cifras de costo no son precios garantizados; se eliminó la promesa fija de “menos de 2 USD”.
- El diario muestra cantidad, porción, energía y proteína, con corrección mediante +/− y eliminación.

## Recursos visuales

- `app/src/main/assets/animations/flexiones_inclinadas.gif`: recurso local original, 85 fotogramas interpolados; 10–20 ms por fotograma, loop infinito.
- Durante la serie, el tiempo del GIF se dirige por el progreso del ciclo guiado (descenso, pausa y subida). En briefing se reproduce en bucle.
- Aún se requiere generar y revisar una animación 3D específica para cada ejercicio y variante. No duplicar el GIF de flexiones en otros movimientos.

## Verificación

- Dominio Kotlin y motor de tempo guiado: PASS en pruebas de humo aisladas.
- `Data.kt`: compilación de sintaxis con dobles mínimos de Android/Compose: PASS.
- Android/Compose: pendiente de GitHub Actions.
- Dispositivo: pendiente de instalación y recorrido guiado.

## Limitaciones conscientes

No hay análisis de cámara, conteo biomecánico, voz, reprogramación automática ni migración Room en R1. El contador usa ciclos de temporizador y permite corrección manual; la pantalla debe describirlo así.
