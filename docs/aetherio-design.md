# Aetherio TV — sistema visual

Referencia: **Aetherio Big Picture**. Este documento fija cómo se traduce esa interfaz a Kotlin y Jetpack Compose para Android TV. No es un rediseño: es la misma identidad, con medidas ajustadas a la distancia de visionado.

## Reglas

1. **La obra manda.** El color lo aporta el póster o el fondo del contenido. La interfaz no añade acentos de color.
2. **Neutros y blanco.** Superficies neutras, texto blanco, jerarquía por opacidad (100 / 60 / 40 %).
3. **Píldoras.** Acciones principales y navegación usan radio completo. El contenido usa radios de tarjeta.
4. **Inter.** Única familia tipográfica, también en campos y botones.
5. **Cristal existente.** Los controles flotantes reutilizan los materiales ya presentes; no se inventa otro desenfoque.
6. **Sin cambios en la lógica.** El rediseño toca composición y tokens. No se reescriben ViewModels, reproducción, foco guardado ni el actualizador.

## Tokens

| Rol | Valor | Dónde se aplica |
|---|---|---|
| Fondo inmersivo | `#050607` | Home, ficha, reproductor |
| Fondo base | `#0d0d0d` | Ajustes, listas densas |
| Superficie | `#1c1c1e` | Tarjetas de contenido, paneles |
| Superficie elevada | `#2c2c2e` | Diálogos, menús |
| Borde | `rgba(255,255,255,0.12)` | Separadores y bordes en reposo |
| Texto secundario | `rgba(255,255,255,0.60)` | Metadatos |
| Texto terciario | `rgba(255,255,255,0.40)` | Títulos de fila en reposo |
| Foco | `#f5f5f7` | Anillo de 2 dp y estados seleccionados |
| Velo de foco | `rgba(255,255,255,0.15)` | Fondo del ítem enfocado |
| Radio de póster | 18 dp | Tarjetas |
| Radio de hero | 22 dp | Fondo destacado |
| Radio de panel | 28 dp | Ajustes, diálogos |
| Píldora | 999 dp | Acciones y navegación |

## Escala

- Hero: logo hasta 340×108 dp, título 40 sp/800 si no hay logo, sinopsis 14 sp a 3 líneas, ancho máximo 640 dp.
- Acción primaria: píldora blanca, texto negro 14 sp/800, 10×26 dp, icono de reproducción.
- Acción secundaria del hero: círculo de 44 dp, fondo blanco al 8 %, borde blanco al 18 %.
- Título de fila: 18 sp/700 con tracking 0, blanco al 40 %; al enfocar la fila pasa a blanco. (Big Picture usa 20 px en escritorio; en TV 18 sp mantiene la proporción con pósteres de 126 dp.)
- Tarjeta: 126×189 dp como base; el foco escala 1,04 y dibuja anillo blanco de 2 dp.
- Separación de fila: 8 dp entre tarjetas, 24 dp entre filas.
- Rail: píldora flotante de cristal, 48 dp de alto, etiqueta 22 sp/800; se expande a panel de 300 dp.

## Pantallas

1. **Inicio.** Fondo a pantalla completa del ítem activo con dos degradados (horizontal hacia la izquierda y vertical hacia abajo). Copy abajo a la izquierda, acciones debajo, filas a continuación. Sin puntos de carrusel ni tarjetas de vecinos.
2. **Ficha.** Fondo a pantalla completa, logo/título, metadatos, sinopsis, píldora de reproducción y filas de episodios o similares. Misma jerarquía que Inicio.
3. **Reproductor.** Controles superpuestos con la misma píldora y los mismos neutros. La barra de progreso y los botones no adoptan acentos.
4. **Ajustes y listas.** Superficies tonales `#0d0d0d`/`#1c1c1e`, sin cristal salvo en controles flotantes.

## Implementación

- `ui/theme/ComponentTokens.kt`: tamaños, radios y espaciados.
- `ui/theme/ShapeTokens.kt`: radios.
- `ui/theme/Color.kt` y `ThemeColors.kt`: superficies y foco.
- `ui/components/HeroCarousel.kt`: copy, acciones y degradados.
- `ui/components/CatalogRowSection.kt`: títulos y separación de filas.
- `ui/components/SidebarNavigation.kt`: rail flotante.
- `ui/screens/player`: superposición de controles.

Cada cambio se valida con capturas del emulador de TV en GitHub Actions antes de publicar.
