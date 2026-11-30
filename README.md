# PetSalud

App Android para llevar la cartilla de vacunación de perros y gatos: qué se aplicó, qué toca y dónde vacunar.

| Inicio | Carnet | Calendario | Mapa |
|:---:|:---:|:---:|:---:|
| <img src="docs/capturas/inicio.png" width="200" alt="Inicio"> | <img src="docs/capturas/carnet.png" width="200" alt="Carnet digital"> | <img src="docs/capturas/calendario.png" width="200" alt="Calendario"> | <img src="docs/capturas/mapa.png" width="200" alt="Mapa de veterinarias"> |

| Asistente | Ajustes | Carnet en la web |
|:---:|:---:|:---:|
| <img src="docs/capturas/asistente.png" width="200" alt="Asistente"> | <img src="docs/capturas/ajustes.png" width="200" alt="Ajustes"> | <img src="docs/capturas/carnet-web.png" width="200" alt="Página web del carnet"> |

## Qué hace

| Historia | Cubre |
|---|---|
| HU-01 Registrar una mascota | Perro o gato, fecha de nacimiento o edad aproximada, sexo y foto; raza, peso, microchip y notas opcionales |
| HU-02 Consultar perfil | Datos y foto, resumen del esquema y acceso a la cartilla |
| HU-03 Cartilla según especie | Esquema separado para perro y gato, con estados, fuentes, versión y fecha de consulta |
| HU-04 Registrar vacuna aplicada | Fecha, dosis, lugar, lote, observaciones y comprobante |
| HU-05 Próximas dosis y refuerzos | Fechas orientativas calculadas; cuando no hay datos suficientes, "Consulta con tu veterinario" |
| HU-06 Campañas cercanas | Puntos de vacunación gratuita con fuente oficial, filtrados por especie y distancia |
| HU-07 Veterinarias cercanas | Mapa, búsqueda por colonia o código postal, indicaciones, llamada y mensaje |
| HU-08 Recordatorios | Por mascota, con anticipación y hora configurables; la notificación abre la cartilla |
| HU-09 Aviso de campañas | Opcional, con radio configurable y sin repetir campañas sin cambios |
| HU-10 Historial | Ordenado por fecha, con correcciones registradas y carnet en PDF o imagen |
| HU-11 Varias mascotas | Cada una con su cartilla, historial y recordatorios |
| HU-12 Datos y privacidad | Edición, control de permisos y eliminación de la cuenta |

Además: calendario de seguimientos y citas, carnet con código QR, asistente con IA (opcional), widget y accesos
directos.

## Tecnologías y arquitectura

- Kotlin, Jetpack Compose y Material 3; Navigation Compose, ViewModel y StateFlow.
- Room (base de datos, esquema versión 4), DataStore (preferencias) y WorkManager (avisos).
- Firebase, opcional: Authentication, Cloud Firestore, AI Logic, App Check y Hosting.
- MapLibre con teselas de OpenFreeMap; búsqueda de lugares con Overpass y Nominatim.
- ZXing (QR) y Glance (widget).

El código está en `app/src/main/java/com/petsalud/app`:

| Capa | Contenido |
|---|---|
| `domain/` | Reglas en Kotlin puro: catálogo, motor de vacunas, agenda, validaciones, sincronización |
| `data/` | Room, preferencias, mapas y, en `data/nube/`, Firebase detrás de interfaces |
| `ui/` y `navegacion/` | Tema, componentes, pantallas y ViewModels |
| `avisos/` y `widget/` | Notificaciones y widget |

## Cómo compilarlo

1. Clona el repositorio.
2. Ábrelo con una versión reciente de Android Studio (el proyecto usa Android Gradle Plugin 9.5 y compila con el
   SDK 37) y espera a que sincronice.
3. Pulsa **Run** con un teléfono o emulador con Android 10 (API 29) o posterior.

Funciona **sin Firebase**, en modo local: los datos se guardan en el teléfono, la cuenta aparece como no disponible y
el QR del carnet lleva un resumen en texto.

### ¿Por qué no está `google-services.json`?

Este repositorio es público y ese archivo conecta la app con el proyecto de Firebase del equipo: la cuota del
asistente con IA, la base de datos y la autenticación. Para activar esas funciones:

1. Crea un proyecto en Firebase y agrega una app Android con el paquete `com.petsalud.app`.
2. Descarga su `google-services.json` y colócalo en `app/`.
3. Activa los servicios que quieras usar siguiendo [`firebase/LEEME.md`](firebase/LEEME.md).

El equipo también puede compartir su archivo en privado.

## Pruebas

```
./gradlew testDebugUnitTest            # 237 pruebas en la JVM
./gradlew connectedDebugAndroidTest    # 30 pruebas instrumentadas (emulador o teléfono)
```

## Privacidad y seguridad

- Sin cuenta, las mascotas y su historial se quedan en el teléfono.
- Con cuenta se copian a Firestore las mascotas y las vacunas registradas; cada usuario solo puede leer y escribir lo
  suyo ([`firebase/firestore.rules`](firebase/firestore.rules)). Las fotos y los comprobantes no se suben.
- El asistente recibe lo que escribes y, de cada mascota, su identificador interno, nombre, especie, edad y estado de
  vacunas; no recibe los datos del dueño.
- La ubicación se usa para buscar lugares cercanos y avisar de campañas; esas búsquedas consultan servicios de
  OpenStreetMap con las coordenadas o el texto buscado.
- Compartir el QR publica un carnet en la web con un enlace aleatorio, que no se puede listar y caduca a los 30 días.
  Quien tenga el enlace puede verlo. Las notas nunca se publican y los datos del dueño solo si activas incluirlos.
  Se puede retirar desde la app.
- Eliminar la cuenta borra su copia en la nube y los carnets publicados con ella desde ese teléfono (los demás
  caducan solos). Los datos del teléfono se conservan.

## Créditos y fuentes

- Datos de mapas: © colaboradores de [OpenStreetMap](https://www.openstreetmap.org/copyright) (ODbL). Teselas de
  [OpenFreeMap](https://openfreemap.org/); consultas con [Overpass API](https://overpass-api.de/) y
  [Nominatim](https://nominatim.org/).
- Tipografías Fredoka y Figtree, SIL Open Font License 1.1 ([texto](app/fuentes_OFL.txt)).
- Catálogo de vacunas: *WSAVA 2024 Guidelines for the Vaccination of Dogs and Cats*; NOM-011-SSA2-2011 (prevención y
  control de la rabia); *AAHA Canine Vaccination Guidelines 2022* (actualización 2024, consultada solo por su
  resumen).
- Campañas: páginas oficiales del Gobierno de la Ciudad de México (AGATAN, Jefatura de Gobierno y alcaldía Venustiano
  Carranza); cada punto indica su fuente.

**Aviso:** PetSalud es una herramienta de organización y recordatorio. No sustituye al médico veterinario: las fechas
son orientativas y deben confirmarse con él.

## Autores

- Torres Espinosa Ingrid Joselyn
- Villagómez Pérez Emiliano

Proyecto de Programación Móvil, IPN UPIICSA.

## Documentación

- [Historias de usuario](docs/PetSalud_Historias_de_Usuario.pdf)
- [Mockups (beta)](docs/PetSalud_Mockups_beta.pdf)
