# Hazumi (弾み) — contexto para Claude

App Android (Kotlin + Jetpack Compose) con app para Wear OS que guía entrenamientos de saltar la cuerda. El usuario habla español; responde en español.

- Lee primero `docs/CONTINUAR.md` (entorno, instalación en teléfono y Galaxy Watch, lista de pruebas, ideas siguientes) y `docs/PLAN_DESARROLLO.md` (funciones, fórmulas de calorías, protocolo reloj ⇄ teléfono).
- Dispositivos: Nothing Phone (3) (USB) y Samsung Galaxy Watch6 Classic (ADB por Wi-Fi; el usuario escribe el código de vinculación).
- Compilar y probar: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :wear:assembleDebug`.
- `app/.../watch/WearProtocol.kt` y `wear/.../WearProtocol.kt` deben ser idénticos salvo el `package`.
- No cambiar el `applicationId` `com.saltacuerda.app` (compartido por teléfono y reloj). El nombre visible está en `res/values/strings.xml`.
- Capturas del teléfono: `adb exec-out screencap -p > archivo.png` desde bash (en PowerShell el PNG se corrompe).
