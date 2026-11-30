# Conectar un proyecto de Firebase propio

Es opcional. Sin `app/google-services.json` la app compila y funciona en el teléfono: la cuenta y la copia en la nube
se muestran como no disponibles, el asistente ofrece solo sus respuestas locales, el QR del carnet lleva un resumen en
texto y las campañas salen del archivo incluido en la app. Todo lo de esta guía cabe en el plan gratuito **Spark**.

## ¿Por qué no está `google-services.json` en el repositorio?

El repositorio es público y ese archivo conecta la app con el proyecto de Firebase del equipo: la cuota gratuita del
asistente, la base de datos y la autenticación. Por la misma razón no se publica `web/config.js`. Ambos están en
`.gitignore`. Puedes crear tu propio proyecto con los pasos siguientes; el equipo también puede compartir su archivo
en privado.

## App

1. En [Firebase Console](https://console.firebase.google.com/) crea un proyecto y agrega una app Android con el
   paquete `com.petsalud.app`. Descarga `google-services.json` y colócalo en `app/`.
2. **Authentication** > Método de acceso: habilita **Correo/contraseña** y **Anónimo**. La sesión anónima solo se usa
   para publicar un carnet cuando no hay cuenta; no aparece como cuenta iniciada.
3. **Inicio con Google** (opcional):
   1. En la raíz del proyecto ejecuta `./gradlew signingReport` y copia el SHA-1 de `debug`.
   2. Configuración del proyecto > tu app Android > Agregar huella digital.
   3. Authentication > Método de acceso: habilita **Google**.
   4. Vuelve a descargar `google-services.json` y reemplázalo. Sin este paso el botón de Google no aparece.
4. **Firestore Database** (modo producción) > Reglas: pega el contenido de [`firestore.rules`](firestore.rules) y
   publica.
5. **AI Logic** con **Gemini Developer API** (para el asistente).
6. **App Check** (necesario para el asistente):
   1. Instala la versión de depuración y abre el asistente.
   2. Ejecuta `adb logcat | grep DebugAppCheckProvider` y copia el token de depuración.
   3. App Check > Apps > menú de la app > **Administrar tokens de depuración**: agrégalo.

   El token es secreto: no lo subas ni lo compartas. Cada instalación nueva genera otro.
7. **Campañas** (opcional): crea la colección `campanas` con documentos como los de
   [`campanas-plantilla.json`](campanas-plantilla.json), con datos reales y su fuente. Solo las que tengan
   `verificada: true` generan avisos; sube `actualizadoEn` cuando cambies una.

## Página del carnet (QR)

El QR del carnet abre `https://<tu-proyecto>.web.app/c/<id>`.

8. Configuración del proyecto > Tus apps > **Agregar app** > Web. Copia la configuración del SDK.
9. En `firebase/web/`, copia `config.ejemplo.js` como `config.js` y escribe esos datos.
10. Desde la carpeta `firebase/`, con la [CLI de Firebase](https://firebase.google.com/docs/cli) y tu sesión iniciada:

    ```
    firebase deploy --only hosting,firestore:rules --project <tu-proyecto>
    ```

11. Prueba: comparte un carnet desde la app, escanea el QR con otra cámara y pulsa **Descargar PDF** (abre la
    impresión del navegador; elige "Guardar como PDF").

## Opcional: mapa de Google

La app usa MapLibre sin clave. Si prefieres Google Maps (pide tarjeta), usa **otro** proyecto de Google Cloud,
habilita *Maps SDK for Android*, crea una clave restringida al paquete `com.petsalud.app` y a tu SHA-1, y escribe
`MAPS_API_KEY=...` en `local.properties` (no se publica).

## Notas

- Las fotos y los comprobantes no se sincronizan.
- El asistente usa el nivel gratuito de Gemini: Google puede usar lo enviado para mejorar sus productos. No escribas
  datos personales.
- Para restringir el abuso de las claves, en Google Cloud limita la clave de Android al paquete y SHA, y la clave web
  a los dominios de tu página.
- La versión *release* usa Play Integrity para App Check (hay que registrar la app con su SHA-256); no está probada.
