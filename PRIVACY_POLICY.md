# Privacy Policy — Kaiboard

**Last updated:** December 19, 2026
**Package:** `es.halfam.kaiboard.android` / `es.halfam.kaiboard.ios`
**Developer:** Halfam

## Summary

Kaiboard is an offline, privacy-first custom keyboard. **We do not collect, store, transmit, or share any personal data or keystrokes.**

## 1. No Internet Access & No Data Collection

- On Android, Kaiboard **does not request the `INTERNET` permission**. It cannot send anything over the network.
- On iOS, Kaiboard sets `RequestsOpenAccess` to `false`.
- Kaiboard contains no analytics, no crash-reporting SDKs, no trackers, and no advertising SDKs.

## 2. Keystrokes & Sensitive Fields

- Characters you type are passed directly to the active text field via the operating system's standard input APIs (`InputConnection` on Android, `UITextDocumentProxy` on iOS).
- Kaiboard does not log, record, or build a dictionary/history of what you type.
- On Android, Kaiboard automatically activates **Secure Mode** in password, PIN, and private/incognito fields (`IME_FLAG_NO_PERSONALIZED_LEARNING`), forcing full cryptographically secure randomization (`SecureRandom`) and suppressing per-letter color identifiers.

## 3. Clipboard (Android)

- When you open the clipboard panel, Kaiboard reads recent clipboard entries from the system `ClipboardManager` **in memory (RAM) only**.
- Clipboard contents are never written to disk, never sent anywhere, and are cleared when the service stops or when you tap **Clear**.
- Items flagged by Android as sensitive (`EXTRA_IS_SENSITIVE`) are masked in the UI.

## 4. Local Preferences

- Your settings (randomization mode, shuffle pattern, theme, per-letter colors, number row, and accessibility toggles) are stored locally on your device using `SharedPreferences` (`MODE_PRIVATE`, `allowBackup="false"`) on Android and `UserDefaults` on iOS.
- Deleting the app permanently removes all local preferences.

## 5. Voice Typing (Android)

- Tapping the microphone button hands control over to the system's enabled voice typing keyboard (such as Google Voice Typing). Kaiboard does not request microphone permission and does not process audio.

## 6. Children's Privacy

Kaiboard does not collect personal information from anyone, including children.

## 7. Contact

If you have questions about this privacy policy, contact the developer via the support email listed on the Google Play / App Store page.

---

# Política de Privacidad — Kaiboard (ES)

**Última actualización:** 19 de diciembre de 2026
**Paquete:** `es.halfam.kaiboard.android` / `es.halfam.kaiboard.ios`
**Desarrollador:** Halfam

## Resumen

Kaiboard es un teclado personalizado offline orientado a la privacidad. **No recopilamos, almacenamos, transmitimos ni compartimos ningún dato personal ni ninguna pulsación.**

## 1. Sin acceso a Internet y sin recopilación de datos

- En Android, Kaiboard **no solicita el permiso `INTERNET`**. Es técnicamente incapaz de enviar datos por red.
- En iOS, Kaiboard mantiene `RequestsOpenAccess` en `false`.
- No incluye analíticas, rastreadores, SDKs de reportes de fallos ni publicidad.

## 2. Pulsaciones y campos sensibles

- Los caracteres que escribís se envían directamente al campo de texto activo mediante las APIs estándar del sistema (`InputConnection` en Android, `UITextDocumentProxy` en iOS).
- Kaiboard no registra ni guarda historial de lo que escribís.
- En Android, activa automáticamente el **Modo seguro** en campos de contraseña, PIN e incógnito (`IME_FLAG_NO_PERSONALIZED_LEARNING`), forzando mezcla aleatoria criptográficamente segura (`SecureRandom`) y ocultando los colores por letra.

## 3. Portapapeles (Android)

- El panel de portapapeles mantiene los recortes recientes únicamente en **memoria RAM**.
- Nunca se guarda en disco, se vacía al cerrar el servicio o al tocar **Limpiar**, y oculta el contenido marcado como sensible (`EXTRA_IS_SENSITIVE`).

## 4. Preferencias locales

- La configuración (modo, patrón, tema, colores por letra, fila numérica y accesibilidad) se guarda localmente con `SharedPreferences` (`MODE_PRIVATE`, `allowBackup="false"`) en Android y `UserDefaults` en iOS.
- Al desinstalar la app se eliminan todos los datos locales.

## 5. Dictado por voz (Android)

- El botón de micrófono delega directamente al teclado de voz del sistema habilitado (por ejemplo, dictado por voz de Google). Kaiboard no pide permiso de micrófono ni procesa audio.

## 6. Contacto

Para consultas sobre esta política, contactá al desarrollador a través del correo de soporte publicado en Google Play / App Store.
