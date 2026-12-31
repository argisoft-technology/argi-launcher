# Argi Launcher

Lanzador de Android accesible para personas mayores, baja visión y personas ciegas que usan
lector de pantalla. Primera entrega de Argi App Suite.

- Paquete: `com.argisofttechnology.argilauncher`
- Versión: 1.7.4 (versionCode 12)
- Mínimo: Android 6.0, API 23
- Objetivo: Android 16, API 36
- Desarrollador: Argi Soft Technology

Todos los derechos reservados. Este código no es de código abierto ni software libre: ver
[LICENSE](LICENSE).

## Qué incluye esta entrega

- Asistente de primera configuración: botones por fila, tamaño de texto y contraste, con
  anuncio en voz alta de cada cambio y una vista previa.
- Pantalla de inicio con varias páginas, cada una con nombre. Cada página lleva botones reales
  de aplicaciones (hasta 12 en total, contando los de navegación), con el nombre de la app como
  etiqueta.
- Navegación entre páginas con botones, nunca con gestos: la primera página puede terminar con
  «Ir a <nombre>»; toda página que no es la primera empieza con «Volver a <nombre>» y, si hay
  más de dos, también ofrece «Ir a <nombre>» al final.
- Pantallas: crear, renombrar, ordenar, borrar y abrir desde Ajustes. Al borrar una página, sus
  aplicaciones pasan a la anterior. La primera página no se borra.
- Las aplicaciones de Argi Suite (paquete `com.argisofttechnology.…`) se colocan solas en la
  primera página, al principio, sin diálogos ni permisos: al abrir el lanzador se sincronizan
  las que ya estén instaladas, y al volver al inicio se coloca la que se acabe de instalar. Si
  el usuario quita una a propósito, no vuelve.
- Sección de las demás apps de la suite en el inicio: Argi Phone, Argi SMS y Argi Notifications,
  cada una con su nombre, lo que hace y su enlace de descarga. Cuando ya están todas instaladas,
  la sección desaparece. Mientras una app no tenga enlace de descarga, sale como próxima y sin
  botón; y si no tiene nombre de paquete configurado, se sigue ofreciendo, que es mejor que
  esconder una app que el cliente necesita.
- Ninguna página puede quedar inalcanzable: si no tiene botón de paso, se llega a ella desde
  Ajustes, en Pantallas del inicio, y el sistema lo dice al crearla o al quitar el botón.
- Lista completa de aplicaciones en vertical, con búsqueda por letra o nombre, sin acentos
  y sin distinguir mayúsculas.
- Ajustes: tamaño de texto, contraste, botones por fila, orden y visibilidad de las apps.
- Botón para volver al inicio del sistema, en Ajustes.
- Acciones por pulsación larga (y como acciones propias del lector de pantalla) para quitar
  una app del inicio u ocultarla.

Fuera de esta entrega, por decisión del 18 de diciembre: teléfono, SMS, notificaciones,
widgets, iconos, carpetas, gestos, SOS y ayuda remota.

## Cómo compilar

### Qué hay que instalar

- JDK 17. Es la versión que pide el proyecto; el que trae Android Studio sirve.
- SDK de Android 36 (Android 16), con las herramientas de compilación 36.0.0.
- NDK 27.0.12077973. Hace falta porque el módulo de licencias lleva código C++.
- CMake 3.22.1, que es la versión que pide `argi-security/build.gradle.kts`.
- Gradle no hay que instalarlo: el proyecto trae el wrapper y se baja Gradle 8.13 solo.

El SDK, el NDK y el CMake se instalan desde el SDK Manager de Android Studio. El NDK y el CMake
están en la pestaña SDK Tools, marcando «Show Package Details» para poder elegir la versión
exacta.

### Con Android Studio

Abrir la carpeta del proyecto y esperar a que sincronice Gradle. Android Studio avisa si falta el
NDK o el CMake y ofrece instalarlos.

### Por línea de comandos

En Linux o macOS, con `JAVA_HOME` y `ANDROID_HOME` apuntando al JDK 17 y al SDK:

```
JAVA_HOME=/ruta/al/jdk17 ANDROID_HOME=/ruta/al/android-sdk ./gradlew assembleDebug
```

En Windows es `gradlew.bat assembleDebug`, con esas dos variables de entorno puestas igual.

Si no defines `ANDROID_HOME`, Gradle busca la ruta en `local.properties`, un archivo de cada
máquina que no va al repositorio.

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`. La primera compilación tarda más
porque compila el código nativo para dos arquitecturas, armeabi-v7a y arm64-v8a.

Para instalarlo en el teléfono, con la depuración USB activada:

```
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

El APK de depuración va firmado con la clave de depuración, así que se instala sin más, pero no
sirve para publicar. `./gradlew assembleRelease` deja un APK sin firmar en
`app/build/outputs/apk/release/app-release-unsigned.apk`, para firmarlo con la clave propia.

### Si la app se bloquea al arrancar con un aviso de firma

La app comprueba su propia firma. En una compilación de depuración se compara con la huella de
`argi.signature.sha256.debug`, que es la de la clave de depuración de Argi. En otra máquina esa
clave es distinta, así que la comprobación falla y la app se bloquea. Para probar en el teléfono
desde otro equipo, poner la huella de la clave de depuración de ese equipo en
`argi.signature.sha256.debug`; se lee con:

```
apksigner verify --print-certs app/build/outputs/apk/debug/app-debug.apk
```

## Cómo se construye la accesibilidad

La regla que gobierna el proyecto: se construye para el árbol de accesibilidad, no para un
lector concreto. En Android todos los lectores leen el mismo árbol, así que la app no sabe
ni necesita saber qué lector está activo.

- Todo control es un control real: `Button`, `RadioButton`, `EditText`, `RecyclerView`. Nada
  interactivo está dibujado sobre un lienzo.
- Los botones del inicio son un solo nodo: nombre de la app como etiqueta, papel de botón y
  posición en la cuadrícula (`CollectionItemInfo`), para que el lector diga «3 de 12».
- La página declara su índice dentro de la colección de páginas y el contenedor declara cuántas
  hay, además del anuncio al abrir: «Música, página 2 de 3. Nueve botones.»
- El orden de recorrido coincide con el orden visual y se define el foco al volver al inicio.
- Los cambios de ajuste se anuncian (`announceForAccessibility`) y los contadores de la lista
  usan región viva.
- Ninguna información depende solo del color: siempre hay texto.
- Contraste de texto: 18,1 a 1 en el tema claro, 15,5 en el oscuro y 19,6 en alto contraste.
- Objetivos táctiles de 64 dp como mínimo, y el texto escala con el ajuste de la app y con la
  escala de fuente del sistema.
- Sin servicio de accesibilidad: un lanzador no lo necesita y Google Play lo revisa aparte.

## Licencias de uso

La 1.7.3 lleva montado el sistema de licencias de Argi App Suite. Vive en el módulo
`argi-security` y en el código nativo de `argi-native`, que es C++ y se compila con el NDK.

- Al terminar la configuración de la app hay diez minutos de margen. A los dos minutos del final,
  la app lo avisa en voz alta. Cumplido el plazo, el inicio entero se convierte en la pantalla de
  bloqueo, con un solo botón: «Ver licencia».
- Dentro de la pantalla de licencia están los dos botones para pedir por WhatsApp, el código de
  solicitud de este teléfono, el campo para pegar la clave y activarla, y el botón de volver.
- La duración de la prueba no está en el proyecto: la decide quien emite el código de prueba.
  `argi.trial.minutes` es solo el máximo que se acepta (90 días) y el margen interno del registro.
- Al arrancar, la app comprueba tres cosas: que el APK esté firmado con el certificado de Argi,
  que el registro guardado de la licencia sea auténtico y si hay una activación válida.
- Los valores (huella de la firma, llave pública, pimienta, tope de la prueba, precio y
  contactos) se leen de `argi-license.properties`, en la raíz del proyecto. La compilación los
  convierte en constantes de Kotlin y en el encabezado C++ `argi-native/generated/argi_config.h`.

Los estados posibles están en `LicenseManager.State`: margen, prueba, activa, sin código todavía,
vencida, registro manipulado, firma que no coincide, compilación sin llave pública y librería
nativa que no carga. Los cuatro últimos, la prueba vencida y la falta de código bloquean la app.

El margen se abre también cuando la app arranca ya configurada y sin licencia, no solo al
terminar la configuración: si no, una instalación que llega sin registro se bloqueaba de golpe.

## Copia de seguridad

La carpeta `argi`, que es donde viven el registro de la prueba, el del margen y el de la licencia,
queda fuera de la copia de seguridad y de la transferencia entre teléfonos, tanto en Android 11
o anterior (`res/xml/backup_rules.xml`) como en Android 12 o posterior
(`res/xml/data_extraction_rules.xml`). Un registro de licencia restaurado en otro teléfono no
sirve de nada, porque va atado al código de este, y en una instalación nueva solo conseguiría
arrancar con el margen ya gastado. Lo demás (páginas, estilo y si la configuración está hecha)
sí se copia, para que el cliente no tenga que configurarlo otra vez.

El módulo `argi-guard` es la otra mitad, la que usan las demás apps de la suite. Como el lanzador
es el único que lleva la cuenta, una app satélite le pregunta a él. Si el lanzador no responde,
la satélite aguanta una hora desde la última respuesta buena, para no castigar al cliente por un
cierre a la fuerza o por el sistema matando el proceso. Si la última respuesta fue que no había
derecho, se bloquea aunque después el lanzador no conteste. Las satélites tienen el mismo margen
de diez minutos y se bloquean solas cuando se acaba.

## Idiomas y derecha a izquierda

- Todas las cadenas visibles y anunciadas están en `res/values/strings.xml` (inglés, idioma
  base) y `res/values-es/strings.xml` (español). No hay texto incrustado en el código.
- Para añadir un idioma: crear `res/values-<código>/strings.xml` con las mismas claves. Los
  idiomas previstos son portugués, francés, alemán, italiano, ruso, árabe, chino simplificado
  y japonés.
- Los plurales usan `<plurals>`, no cadenas sueltas, porque cada idioma tiene sus propias
  formas.
- El diseño está preparado para derecha a izquierda: `supportsRtl`, márgenes con `start` y
  `end`, gravedades `START`, y ningún supuesto de lectura de izquierda a derecha.

## Estructura

```
app/src/main/java/com/argisofttechnology/argilauncher/
  App.kt               Arranque y preferencias
  Prefs.kt             Ajustes guardados
  Palette.kt           Los tres juegos de color
  Ui.kt                Botones, títulos y fondos con foco visible
  BaseActivity.kt      Fondo, márgenes del sistema y anuncios
  HomeRole.kt          Rol de pantalla de inicio (RoleManager y CATEGORY_HOME)
  AppRepository.kt     Lista de apps con LauncherApps
  MainActivity.kt      Pantalla de inicio
  HomeTileView.kt      Botón de app con semántica de cuadrícula
  HomeAdapter.kt
  AllAppsActivity.kt   Lista completa con búsqueda
  AppRowView.kt        Fila de app
  AppListAdapter.kt
  SettingsActivity.kt  Ajustes
  ManageAppsActivity.kt Orden y visibilidad
  ManagePagesActivity.kt Pantallas del inicio
  CreatePageActivity.kt  Crear pantalla
  HomePage.kt          Modelo de páginas y reglas de capacidad
  ArgiHome.kt          Colocación automática de las apps de Argi Suite
  NavTileView.kt       Botón de navegación entre páginas
  SetupActivity.kt     Asistente inicial
  WhatsAppLink.kt      Enlaces de WhatsApp de la pantalla de licencia
  SuiteApps.kt         Sección de las apps de la suite en el inicio
  ContactActivity.kt   Los dos caminos para pedir por WhatsApp
app/src/test/java/...  Pruebas de humo, de accesibilidad y de licencia
argi-security/src/main/java/com/argisofttechnology/argisecurity/
  LicenseManager.kt    Estado de la licencia, traducido para la pantalla
  LicenseCode.kt       Código de solicitud del teléfono y claves de activación
  LicenseStore.kt      Guardado del estado de la licencia
  SignatureCheck.kt    Comprueba que el APK esté firmado con el certificado de Argi
  NativeCore.kt        Puente con el código nativo
  LicenciaContentProvider.kt  Estado de la licencia para las demás apps de la suite
argi-native/
  src/argi_core.cpp    Núcleo de la licencia
  src/argi_crypto.cpp  Ed25519 y utilidades
  src/tweetnacl.c      TweetNaCl, de dominio público
  include/             Encabezados
  generated/argi_config.h  Lo genera argi-config.gradle.kts; no se edita a mano
  tests/               Pruebas del núcleo y del cifrado, en el equipo, sin teléfono
argi-guard/src/main/java/com/argisofttechnology/argisecurity/guard/
  ArgiSuiteGuard.kt    Lo que hace una app de la suite al arrancar
  GuardPolicy.kt       Regla del margen y del bloqueo, sin Android, para poder probarla
  GuardCache.kt        Última respuesta buena del lanzador
  NativeGuard.kt       Puente con el código nativo
  ArgiLockActivity.kt  Pantalla de bloqueo
argi-guard/src/main/cpp/jni_guard.cpp  Puente nativo del guardián
```

## Pruebas

```
./gradlew testDebugUnitTest
```

Las pruebas cubren esto: las siete pantallas se abren sin fallar en Android 13 y otra vez en
Android 6, que es el suelo de la aplicación; el botón del inicio se anuncia como botón con su
fila y columna; ofrece sus acciones propias; el texto crece con el ajuste; los tres contrastes
son distintos; el inicio se abre en un idioma de derecha a izquierda; las páginas se guardan,
se reordenan, se borran devolviendo sus aplicaciones a la anterior, colocan sus botones de paso
donde toca y declaran su índice de página; y las apps de Argi se reconocen por el prefijo, entran
al principio de la primera página, no se cuelan las que no son de Argi, no vuelven si se quitaron
a propósito y pasan a la página siguiente si la primera está llena.
El módulo de licencias tiene sus propias pruebas: el código de solicitud, la clave de
activación, el estado guardado y la comprobación de firma, con los casos de teléfono equivocado,
código vencido y registro manipulado. El guardián tiene las suyas: el margen de una hora, el
bloqueo cuando la última respuesta fue que no, y que el margen se gaste y no se renueve. También
hay pruebas de los enlaces de WhatsApp.
Las pruebas corren con Robolectric, no en un teléfono.

## Lo que falta por comprobar

- No se ha probado en un teléfono ni en un emulador: aquí no hay virtualización disponible.
  Queda por ver en un aparato real el aspecto, el tamaño real del texto al 200 % y el
  comportamiento con TalkBack.
- Los iconos de la app son provisionales.
- La firma es de depuración.
