# Cómo seguir con Hazumi en otra PC

Guía para retomar el proyecto en cualquier computadora: preparar el entorno, instalar en el teléfono y en el Galaxy Watch, probar con el reloj y qué hacer después.

> **Hazumi (弾み)** es una app Android + Wear OS que guía entrenamientos de saltar la cuerda: bloques con descansos, voz (japonés + inglés británico o español), calorías personalizadas, ritmo cardiaco y pasos/saltos desde el Galaxy Watch, y pasos con el podómetro del teléfono.
> Dispositivos de prueba: **Nothing Phone (3)** y **Samsung Galaxy Watch6 Classic**.

---

## 1. Dónde está cada cosa

| Qué | Dónde |
|---|---|
| Código | GitHub: `juaninlml/app-seguimiento-ejercicio`, rama `main` |
| Plan, fórmulas y fases | [`docs/PLAN_DESARROLLO.md`](PLAN_DESARROLLO.md) |
| Esta guía | `docs/CONTINUAR.md` |
| App del teléfono | módulo `app/` |
| App del reloj | módulo `wear/` |

Versión actual: **0.3.0**. Lo que ya funciona y lo que falta están en las secciones 5 y 6.

---

## 2. Preparar la PC nueva (Windows)

Todo en PowerShell. Solo se hace una vez.

### 2.1 Programas

```powershell
winget install --id EclipseAdoptium.Temurin.17.JDK -e
```

```powershell
winget install --id Google.AndroidStudio -e
```

```powershell
winget install --id Git.Git -e
```

Abre **Android Studio** una vez y completa el asistente: instala el Android SDK en la ruta por defecto, `%LOCALAPPDATA%\Android\Sdk`.

### 2.2 Paquetes del SDK

El proyecto compila contra **Android 37.2**. En Android Studio ve a *Settings → Languages & Frameworks → Android SDK* e instala:

- **SDK Platforms:** Android API 37.2 (y 37.0 si aparece)
- **SDK Tools:** Android SDK Build-Tools 37.0.0, Android SDK Platform-Tools, Android SDK Command-line Tools (latest)

O desde la terminal, si ya tienes `cmdline-tools`:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\cmdline-tools\latest\bin\sdkmanager.bat" "platform-tools" "platforms;android-37.2" "build-tools;37.0.0"
```

### 2.3 Variables de entorno (usuario)

```powershell
[Environment]::SetEnvironmentVariable("JAVA_HOME", (Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory | Where-Object Name -like "jdk-17*" | Select-Object -First 1).FullName, "User")
```

```powershell
[Environment]::SetEnvironmentVariable("ANDROID_HOME", "$env:LOCALAPPDATA\Android\Sdk", "User")
```

```powershell
[Environment]::SetEnvironmentVariable("Path", [Environment]::GetEnvironmentVariable("Path","User") + ";$env:LOCALAPPDATA\Android\Sdk\platform-tools", "User")
```

Cierra y vuelve a abrir la terminal para que tomen efecto.

### 2.4 Bajar el proyecto

```powershell
git clone https://github.com/juaninlml/app-seguimiento-ejercicio.git
```

```powershell
cd app-seguimiento-ejercicio
```

`local.properties` (la ruta al SDK) no se sube a GitHub. Android Studio lo crea solo al abrir el proyecto; si compilas solo por terminal, créalo así:

```powershell
"sdk.dir=$($env:LOCALAPPDATA -replace '\\','/')/Android/Sdk" | Out-File -Encoding ascii local.properties
```

### 2.5 Comprobar que compila

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :wear:assembleDebug
```

Debe terminar en `BUILD SUCCESSFUL` con 17 pruebas en verde. La primera vez tarda porque descarga Gradle 9.9.4 y las dependencias.

**Versiones clave** (no subirlas sin necesidad): Gradle 9.9.4 · Android Gradle Plugin 9.5.3 · Kotlin 2.5.0 · JDK 17 · compileSdk 37.2 · minSdk 29 (teléfono) / 30 (reloj).

---

## 3. Instalar en el teléfono

1. En el Nothing Phone: *Ajustes → Acerca del teléfono →* toca 7 veces *Número de compilación*. Luego *Sistema → Opciones de desarrollador →* activa **Depuración USB**.
2. Conecta el cable USB (de datos, no solo de carga) y acepta la huella RSA en el teléfono.
3. Comprueba que aparece y luego instala:

```powershell
adb devices
```

```powershell
.\gradlew.bat :app:installDebug
```

> Si en la otra PC instalas una versión firmada con otra clave de depuración, Android rechazará la actualización (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`). En ese caso desinstala primero con `adb uninstall com.saltacuerda.app`. **Se borran el perfil y el historial guardados en el teléfono.**

---

## 4. Instalar en el Galaxy Watch6 Classic

El reloj no tiene puerto USB: se instala por Wi-Fi. **El reloj y la PC deben estar en la misma red Wi-Fi.**

### 4.1 Activar la depuración en el reloj (una vez)

1. *Ajustes → Información del reloj → Software →* toca 7 veces **Versión de software**.
2. *Ajustes → Opciones de desarrollador →* activa **Depuración ADB** y **Depuración inalámbrica** (si pregunta, permite la red actual).

### 4.2 Vincular la PC con el reloj (una vez por PC)

1. En el reloj: *Depuración inalámbrica → Vincular dispositivo nuevo*. Aparece una **IP:puerto** y un **código de 6 dígitos**.
2. En la PC (escribe tú el código cuando lo pida):

```powershell
adb pair 192.168.1.XX:PUERTO_DE_VINCULACION
```

### 4.3 Conectar e instalar (cada vez)

1. En la pantalla principal de *Depuración inalámbrica* aparece otra IP:puerto (distinta a la de vinculación; cambia al reiniciar).

```powershell
adb connect 192.168.1.XX:PUERTO
```

```powershell
adb devices
```

2. Con el teléfono y el reloj conectados a la vez, indica el destino. El ID del reloj es el `IP:puerto` que muestra `adb devices`:

```powershell
$env:ANDROID_SERIAL = "192.168.1.XX:PUERTO"; .\gradlew.bat :wear:installDebug; Remove-Item Env:ANDROID_SERIAL
```

3. Abre **Hazumi** en el reloj y **acepta los permisos**: sensores corporales / ritmo cardiaco, actividad física y notificaciones.

> El reloj debe estar vinculado al teléfono por la app **Galaxy Wearable**. Las dos apps usan el mismo `applicationId` (`com.saltacuerda.app`) y la misma clave de depuración, porque así se encuentran por el Data Layer. Instala ambas **desde la misma PC**.

### 4.4 Si algo falla

| Síntoma | Qué hacer |
|---|---|
| `adb connect` no responde | Revisa que estén en la misma red; desactiva y vuelve a activar *Depuración inalámbrica*; la IP:puerto cambia. |
| `more than one device/emulator` | Usa `$env:ANDROID_SERIAL` como en 4.3, o `adb -s IP:PUERTO ...`. |
| El teléfono dice "Sin reloj" | Abre Hazumi en el reloj, toca la tarjeta **Reloj** en Inicio para refrescar, revisa Galaxy Wearable. |
| No llega el ritmo cardiaco | Permisos del reloj (*Ajustes → Aplicaciones → Hazumi → Permisos*); el reloj bien ajustado a la muñeca. |
| Batería del reloj | Apaga *Depuración inalámbrica* al terminar: gasta batería. |

Logs útiles mientras pruebas:

```powershell
adb -s 192.168.1.XX:PUERTO logcat -s SaltaCuerdaWatch
```

```powershell
adb logcat -b crash
```

---

## 5. Lista de prueba con el reloj (lo que falta verificar)

La app del reloj **compila pero nunca se ha probado en el Galaxy Watch**. Orden sugerido:

- [ ] Instalar en el reloj, abrirla y aceptar permisos sin errores.
- [ ] En el teléfono, la tarjeta **Reloj** pasa a "Conectado".
- [ ] Al pulsar **Empezar** en el teléfono, el reloj muestra la fase ("Prepárate" → "Salta") y vibra al cambiar.
- [ ] El **ritmo cardiaco** aparece en vivo en el teléfono (mosaico ♥ y medidor) a los pocos segundos.
- [ ] **Saltos** del reloj (si Health Services entrega `REP_COUNT_TOTAL` para cuerda) o, si no, **pasos** del reloj.
- [ ] **Pausa / continuar / terminar** desde el teléfono se reflejan en el reloj.
- [ ] El **resumen** muestra FC media / máxima y saltos o pasos, y el método de calorías dice cuánto se calculó con FC (fórmula de Keytel).
- [ ] Probar con el **teléfono en el bolsillo y sin reloj**: los pasos los cuenta el teléfono (requiere aceptar *Actividad física*).
- [ ] Voz: los avisos japonés + inglés se oyen bien con música; *Perfil → Probar voz*.
- [ ] Comparar el conteo de saltos del reloj con la realidad (contar 100 saltos a mano) y anotarlo en el plan.

Anota lo que falle; con eso se decide la siguiente fase.

---

## 6. Mapa rápido del código

```
app/src/main/java/com/saltacuerda/app/
├── MainActivity.kt          Navegación (pestañas Inicio/Historial/Perfil, configurar, entrenamiento, resumen)
├── audio/VoiceCoach.kt      Texto a voz multi-idioma (cola de frases, cambia idioma entre frases)
├── data/
│   ├── SettingsRepository   Perfil, última configuración, preferencias (voz, tema, colores dinámicos)
│   └── HistoryRepository    Historial en historial.json
├── domain/                  Lógica pura (con pruebas unitarias)
│   ├── Calories.kt          MET + Mifflin-St Jeor; Keytel con FC
│   ├── WorkoutPlan.kt       Segmentos, avisos (Cue) y textos en español
│   ├── Coach.kt             Frases japonés + inglés británico / español por aviso
│   └── SessionMeter.kt      Acumula calorías y FC durante la sesión
├── sensors/PhoneStepCounter Podómetro del teléfono
├── watch/                   Enlace con el reloj (Data Layer) — WearProtocol.kt
└── ui/                      Pantallas Compose, tema (Theme.kt), gráficas (Charts.kt), barra y logo (Navigation.kt)

wear/src/main/java/com/saltacuerda/app/wear/
├── ExerciseService.kt       Health Services: FC, pasos, saltos; recibe órdenes del teléfono
├── WatchActivity.kt         Pantalla del reloj y permisos
└── WearProtocol.kt          ⚠ Copia de watch/WearProtocol.kt del teléfono
```

### Reglas para no romper nada

1. **`WearProtocol.kt` debe ser idéntico** en `app/` y `wear/` (solo cambia el `package`). Si cambias un mensaje, cámbialo en los dos.
2. **No cambies el `applicationId`** (`com.saltacuerda.app`) en ninguno de los dos módulos: el teléfono y el reloj dejarían de encontrarse y se perderían los datos guardados. El nombre visible ("Hazumi") está en `res/values/strings.xml`.
3. Los paquetes de Kotlin siguen llamándose `saltacuerda`; renombrarlos no aporta nada.
4. Antes de instalar, corre las pruebas: `.\gradlew.bat :app:testDebugUnitTest`.
5. Al publicar una versión nueva, sube `versionCode` y `versionName` en `app/build.gradle.kts` y `wear/build.gradle.kts`.

---

## 7. Ideas siguientes (por prioridad)

1. **Probar con el reloj** (sección 5) y corregir lo que salga.
2. **Servicio en primer plano en el teléfono**: ahora el entrenamiento necesita la pantalla encendida y la app abierta; con un servicio seguiría con la pantalla apagada y con notificación de controles.
3. **Empezar / pausar desde el reloj** (hoy solo desde el teléfono).
4. **Conteo de saltos propio** con el acelerómetro del reloj, si el de Samsung / Health Services sigue fallando (detalles en el plan).
5. **Voz de personaje** con VOICEVOX (clips pregrabados, revisar la licencia de cada personaje) o una voz original.
6. **Metas configurables** (300 kcal / 20 min / 2000 pasos están fijas en `ui/Stats.kt`).
7. **Health Connect** para exportar entrenamientos a Samsung Health / Google Fit.
8. **Publicación en Google Play**: clave de firma propia, política de privacidad, ficha y capturas.

---

## 8. Seguir con Claude Code en la otra PC

1. Instala Claude Code (app de escritorio o CLI) y abre la carpeta del proyecto clonado.
2. El archivo `CLAUDE.md` de la raíz le da el contexto básico automáticamente.
3. Primer mensaje sugerido: *"Lee docs/CONTINUAR.md y docs/PLAN_DESARROLLO.md; hoy tengo el reloj, ayúdame a instalar la app en el Galaxy Watch y a probar la lista de la sección 5."*

Antes de cambiar de PC, sube siempre los cambios:

```powershell
git add -A; git commit -m "Describe el cambio"; git push
```

Y al llegar a la otra:

```powershell
git pull
```
