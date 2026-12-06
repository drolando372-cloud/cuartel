# Integración de CUARTEL V3 Alpha 4 R1.2 en Termux

Esta entrega se integra sobre la rama `alpha4-r1.1-remediacion`, no sobre `main`. Antes de copiar, el usuario debe comprobar que `~/cuartel` está limpio y confirmar que está en la rama R1.1.

```bash
cd ~/cuartel
git status
git branch --show-current
```

Debe mostrar `alpha4-r1.1-remediacion` y un árbol limpio. Después:

```bash
# Crear una rama de trabajo independiente desde R1.1
git switch -c alpha4-r1.2-inicio-animaciones

# Crear un respaldo local antes de integrar
tar -czf ~/cuartel_r1_1_backup_pre_r1_2.tar.gz --exclude=.git -C ~/cuartel .

# Extraer el ZIP descargado a una carpeta temporal
mkdir -p ~/cuartel_r1_2_import
unzip -o /sdcard/Download/CUARTEL_V3_ALPHA4_R1_2_SOURCE.zip -d ~/cuartel_r1_2_import
SRC=~/cuartel_r1_2_import

# Copiar únicamente los archivos modificados o nuevos
cp -a "$SRC/.github/workflows/build.yml" .github/workflows/
cp -a "$SRC/README_V3_ESTADO.md" .
cp -a "$SRC/app/build.gradle.kts" app/
cp -a "$SRC/app/src/main/java/com/cuartel/app/Anim.kt" app/src/main/java/com/cuartel/app/
cp -a "$SRC/app/src/main/java/com/cuartel/app/Data.kt" app/src/main/java/com/cuartel/app/
cp -a "$SRC/app/src/main/java/com/cuartel/app/MainActivity.kt" app/src/main/java/com/cuartel/app/
cp -a "$SRC/app/src/main/java/com/cuartel/app/domain/TrainingSystem.kt" app/src/main/java/com/cuartel/app/domain/
mkdir -p app/src/test/java/com/cuartel/app/domain
cp -a "$SRC/app/src/test/java/com/cuartel/app/domain/TrainingCalendarEngineTest.kt" app/src/test/java/com/cuartel/app/domain/
mkdir -p app/src/test/java/com/cuartel/app
cp -a "$SRC/app/src/test/java/com/cuartel/app/AnimationVariantTest.kt" app/src/test/java/com/cuartel/app/
cp -a "$SRC/docs/CHANGELOG_R1_2.md" docs/
cp -a "$SRC/docs/CUARTEL_V3_ALPHA4_R1_2_IMPLEMENTACION.md" docs/
cp -a "$SRC/docs/INTEGRACION_R1_2_TERMUX.md" docs/

# Revisar antes de registrar
git status --short
git diff --check

git add -A
git commit -m "CUARTEL V3 Alpha 4 R1.2 Inicio y animaciones"
git push -u origin alpha4-r1.2-inicio-animaciones
```

El push activa GitHub Actions. Verificar que termine `testDebugUnitTest` y `assembleDebug`; descargar el artefacto `Cuartel-V3-Alpha4-R1.2-APK` solo si Actions termina correctamente. No reemplazar la APK estable ni mezclar con `main` hasta completar la prueba física.
