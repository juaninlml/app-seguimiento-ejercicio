# Plan de desarrollo — Hazumi (弾み)

App Android + Wear OS que guía un entrenamiento de **saltar la cuerda**: tú eliges la duración, te avisa por voz cuándo descansar y calcula las calorías quemadas según tu perfil. (Antes se llamaba SaltaCuerda; el código y el `applicationId` conservan ese nombre.)

Dispositivos de prueba: Nothing Phone (3) y Samsung Galaxy Watch6 Classic (Wear OS).

> Para retomar el proyecto en otra PC o instalar en el reloj, ver [`CONTINUAR.md`](CONTINUAR.md).

---

## 1. Estado actual — v0.3 ✅ (teléfono probado; reloj sin probar)

### Teléfono
| Función | Detalle |
|---|---|
| Identidad | Nombre **Hazumi (弾み)**, logo ensō (cuerda + sol bermellón sobre índigo), ícono adaptable con capa monocromática para íconos temáticos. |
| Diseño | Inspirado en Samsung Health: fondo con degradado y brillo, tarjetas translúcidas, barra inferior flotante (Inicio / Historial / Perfil) y botón redondo para empezar. |
| Tema | Claro / oscuro / sistema y **colores del teléfono** (Material You, Android 12+). Los colores de cada métrica se mantienen fijos. |
| Inicio | Tarjeta para empezar, calorías de la semana (puntos por día), anillos de actividad de hoy, medidor de FC por zonas, pasos, estado del reloj y racha. |
| Historial | Resumen del mes, últimos 7 días y sesiones agrupadas por día. |
| Configurar | Duraciones rápidas (5–30 min), tiempo de salto, cada cuánto descansar, duración del descanso, intensidad y resumen estimado. |
| Entrenamiento | Anillo de progreso, tiempo restante, "luego: …", FC, calorías, saltos/pasos (reloj o teléfono), tiempo total. Vibra al cambiar de fase; Atrás pausa; al pulsar detener se pausa mientras decides. |
| Pasos | Del reloj si está conectado; si no, del podómetro del teléfono (permiso *Actividad física*). Los pasos durante pausas no cuentan. |
| Resumen | Calorías (indicando si se usó FC), tiempos, bloques, FC media/máxima, pasos o saltos. Se guarda en `historial.json`. |
| Voz | **日本語 + English (UK)** (por defecto) o **español**, elegible en Perfil con botón de prueba. Usa el texto a voz de Google del teléfono. |

### Reloj (Galaxy Watch, módulo `wear/`)
- Al abrir la app: pide permisos y activa el sensor (calentamiento de Health Services), así el teléfono ya muestra tu FC antes de empezar.
- Cuando el teléfono empieza: inicia un ejercicio de tipo `JUMP_ROPE` con FC, pasos totales y repeticiones (saltos) si el reloj las ofrece. FC cada ~5 s incluso con la pantalla apagada.
- Muestra fase, cuenta regresiva, FC y pasos; vibra al empezar a saltar y al descansar.
- Si no se usa en 15 min, apaga el sensor.

### Protocolo reloj ⇄ teléfono
Wearable `MessageClient`, rutas en `WearProtocol.kt` (copia idéntica en ambos módulos): `start`, `pause`, `resume`, `stop`, `phase`, `ping` (teléfono → reloj) y `status`, `metrics` (reloj → teléfono). El teléfono encuentra el reloj por la capacidad `saltacuerda_watch`.

### Avisos de voz
Con la voz **日本語 + English**, cada aviso dice un ánimo corto en japonés y luego la indicación en inglés británico (frases en `domain/Coach.kt`): 準備はいい？ "Get ready…", いくよ！ "Off you go! Block one of 8.", あと少し！ "One minute until your rest.", 休憩！ "Rest for one minute…", 準備して！ "Ten seconds.", お疲れ様でした！ "…Brilliant work!".

Con la voz en **español**:

| Momento | Aviso |
|---|---|
| Inicio | "Prepárate…" + 10 s y cuenta 3-2-1 |
| Cada bloque | "¡A saltar! Bloque 2 de 4." |
| 1 min antes del descanso | "Queda un minuto para el descanso." (bloques de 2 min o más) |
| Descanso | "Descanso de 1 minuto. Llevas 78 calorías. Sigue el bloque 3 de 4." |
| Fin del descanso | "Diez segundos." + cuenta 3-2-1 |
| Final | "¡Entrenamiento terminado! Quemaste 307 calorías." |

---

## 2. Cálculo de calorías

Código en `app/src/main/java/com/saltacuerda/app/domain/Calories.kt`, con pruebas unitarias.

**MET para saltar la cuerda** (Compendium of Physical Activities, 2011):

| Intensidad | Ritmo | MET |
|---|---|---|
| Suave | menos de 100 saltos/min | 8.8 |
| Moderada | 100–120 saltos/min | 11.8 |
| Rápida | 120–160 saltos/min | 12.3 |
| Descanso (de pie) | — | 1.5 |

**Fórmula personalizada:**

```
kcal/min = (MET − 1) × 3.5 × peso_kg / 200   ← gasto de la actividad
         + TMB / 1440                         ← tu metabolismo basal por minuto
TMB (Mifflin-St Jeor) = 10·peso + 6.25·altura − 5·edad + (5 hombre | −161 mujer)
```

La fórmula MET clásica supone el mismo metabolismo en reposo para todos. Al separar la parte de la actividad y sumar tu basal real, la edad, la altura y el sexo también influyen.

Ejemplo: hombre de 30 años, 75 kg, 175 cm, intensidad moderada → ≈ 15.4 kcal/min → 20 min ≈ 307 kcal (+ ≈ 6 kcal de 3 descansos de 1 min).

**Con el reloj:** si llega un ritmo cardiaco reciente (menos de 12 s) entre 90 y 200 lpm, se usa Keytel et al. (2005), que refleja tu esfuerzo real:

```
Hombre: kcal/min = (−55.0969 + 0.6309·FC + 0.1988·peso + 0.2017·edad) / 4.184
Mujer:  kcal/min = (−20.4022 + 0.4472·FC − 0.1263·peso + 0.0740·edad) / 4.184
```

Si no hay FC o está fuera de rango, se usa el MET de la fase (`SessionMeter.kt`).

---

## 3. Estructura del proyecto

```
app/src/main/java/com/saltacuerda/app/
  MainActivity.kt          # navegación entre pantallas y tema (Material 3, colores del sistema)
  domain/
    Calories.kt            # TMB, MET, kcal
    WorkoutPlan.kt         # bloques, descansos y avisos de voz (lógica pura)
  data/SettingsRepository.kt   # perfil y última configuración
  audio/VoiceCoach.kt      # texto a voz + control del volumen de la música
  ui/                      # pantallas: perfil, configuración, entrenamiento, resumen
  domain/SessionMeter.kt   # calorías por FC (Keytel) o MET, FC media y máxima
  data/HistoryRepository.kt
  watch/                   # WatchLink (Data Layer) y WearProtocol
app/src/test/              # pruebas unitarias (17)
wear/src/main/java/com/saltacuerda/app/wear/
  WatchActivity.kt         # pantalla del reloj y permisos
  ExerciseService.kt       # Health Services: FC, pasos, saltos; mensajes con el teléfono
```

Versiones: Gradle 9.9.4, Android Gradle Plugin 9.5.3, Kotlin 2.5.0, Compose BOM 2026.12.00, compileSdk 37.2, minSdk 29.

### Comandos
```
gradlew.bat :app:testDebugUnitTest     # pruebas
gradlew.bat :app:assembleDebug         # APK en app/build/outputs/apk/debug/
gradlew.bat :app:installDebug          # instalar en el teléfono conectado
gradlew.bat :wear:installDebug         # instalar en el reloj (adb por Wi-Fi)
```

---

## 4. Próximas fases

### Siguiente — Robustez
- Servicio en primer plano en el teléfono: que el entrenamiento y la voz sigan con la pantalla apagada o en otra app.
- Iniciar el entrenamiento desde el reloj.
- Ajustes de voz (avisos cada minuto, velocidad) e ícono propio.
- Guardar en Health Connect para que aparezca en Samsung Health.

### Conteo de saltos propio
Samsung Health cuenta mal porque estima los saltos desde la muñeca, que gira la cuerda, no salta. Fallan especialmente con el ritmo irregular, los dobles saltos y las pausas cortas. Opciones a evaluar:

| Método | Cómo | Pros / contras |
|---|---|---|
| Acelerómetro del reloj | Detectar picos de la rotación de la muñeca (una vuelta = un salto) | Sin hardware extra; hay que calibrarlo con conteos reales. |
| Micrófono del teléfono | Detectar el golpe de la cuerda en el suelo | Muy preciso en suelo duro; no funciona en pasto o con música fuerte. |
| Acelerómetro del teléfono | Teléfono en el bolsillo, detectar el impacto vertical de cada salto | Mide el salto real; necesita bolsillo ajustado. |

Con el conteo se podría detectar la intensidad real (saltos/min) en lugar de elegirla a mano.

### Publicación
- Política de privacidad, ícono, capturas y ficha en Google Play.
- Monetización (ver la conversación sobre freemium): planes de entrenamiento guiados, retos e historial avanzado como funciones de pago.

---

## 5. Riesgos

| Riesgo | Mitigación |
|---|---|
| Nothing OS cierra la app en segundo plano | La pantalla se mantiene encendida; falta el servicio en primer plano. |
| Samsung Health u otra app ya tiene un ejercicio activo en el reloj | Health Services solo admite uno a la vez; el reloj muestra el error. |
| Pasos desde la muñeca ≠ saltos | Se muestran los saltos (repeticiones) si el reloj los da; si no, los pasos. |
| El teléfono no tiene voz en español instalada | Revisar *Ajustes → Sistema → Idiomas → Salida de texto a voz* e instalar el paquete de español. |
| Precisión de calorías | Fórmula documentada y con pruebas; en la Fase 3, ritmo cardiaco real. |
