# Argi Launcher

Lanzador de Android accesible para personas mayores, baja visión y personas ciegas que usan
lector de pantalla. Primera entrega de Argi App Suite.

- Paquete: `com.argisofttechnology.argilauncher`
- Versión: 1.7.8 (versionCode 16)
- Mínimo: Android 6.0, API 23
- Objetivo: Android 16, API 36
- Desarrollador: Argi Soft Technology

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

Con Android Studio: abrir la carpeta del proyecto y esperar a que sincronice Gradle.
Necesita JDK 17 (el que trae Android Studio sirve) y el SDK de Android 36.

Por línea de comandos:

```
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

Para instalarlo en el teléfono, con depuración USB activada:

```
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

El APK está firmado con la clave de depuración, así que se instala sin más, pero no sirve
para publicar en Google Play: para eso hace falta una clave de subida propia.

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
app/src/test/java/...  Pruebas de humo y de accesibilidad
```

## Pruebas

```
./gradlew testDebugUnitTest
```

Cuarenta y tres pruebas: las siete pantallas se abren sin fallar en Android 13 y otra vez en
Android 6, que es el suelo de la aplicación; el botón del inicio se anuncia como botón con su
fila y columna; ofrece sus acciones propias; el texto crece con el ajuste; los tres contrastes
son distintos; el inicio se abre en un idioma de derecha a izquierda; las páginas se guardan,
se reordenan, se borran devolviendo sus aplicaciones a la anterior, colocan sus botones de paso
donde toca y declaran su índice de página; y las apps de Argi se reconocen por el prefijo, entran
al principio de la primera página, no se cuelan las que no son de Argi, no vuelven si se quitaron
a propósito y pasan a la página siguiente si la primera está llena.
Las pruebas corren con Robolectric, no en un teléfono.

## Lo que falta por comprobar

- No se ha probado en un teléfono ni en un emulador: aquí no hay virtualización disponible.
  Queda por ver en un aparato real el aspecto, el tamaño real del texto al 200 % y el
  comportamiento con TalkBack.
- Los iconos de la app son provisionales.
- La firma es de depuración.

## Reglas del contrato de licencias

El lanzador responde a las apps de la suite por el proveedor `LicenciaContentProvider`. Ese
contrato lo leen tambien las versiones antiguas de las apps, que no se pueden actualizar todas a
la vez en el telefono de un cliente:

- **Anadir claves nuevas a la respuesta: si.** Una app vieja las ignora y sigue funcionando.
- **Anadir o cambiar valores de estado: no.** Una app con un guardian anterior que reciba un
  numero de estado que no conoce lo trata como copia no verificada y se bloquea sola. Solo se
  puede hacer publicando todas las apps a la vez y avisando.

Los numeros de estado de `LicenseManager.status` forman parte de ese mismo contrato.

