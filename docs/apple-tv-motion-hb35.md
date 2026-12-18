# Estudio de movimiento de Apple TV en la HB35

**Fecha:** 18 de diciembre de 2026. **Referencia:** aplicación Apple TV para Android TV 17.0.5, HB35 a 1920 × 1080, interfaz en español. Esta referencia es la aplicación instalada en la HB35; no representa necesariamente la interfaz del hardware Apple TV con tvOS.

## Método

Se navegó con el D-pad y OK mediante ADB. Se grabaron cinco recorridos, con vídeo de pantalla a 960 × 540, no capturas aisladas. Las grabaciones de Detalle, Biblioteca/Ajustes y Búsqueda incluyen el reloj del dispositivo sobre los fotogramas. Se revisaron hojas de contacto a 1 fps y recortes de las transiciones de página, del póster y de las filas a 5–10 muestras por segundo. Se usaron los tiempos del vídeo y el reloj incrustado en el tramo en que estaba disponible. El vídeo de Android tiene frecuencia variable y puede omitir fotogramas; el intervalo entre dos muestras delimita un cambio, pero no permite inferir una función de interpolación ni medir su duración con precisión de un fotograma.

| Recorrido | Acciones observadas | Alcance |
| --- | --- | --- |
| Navegación principal | Abrir menú lateral, cambiar selección, confirmar Buscar y después Apple TV, volver desde el contenido | Menú, foco, entrada de página, contenido que aparece tras la navegación |
| Catálogo y Detalle | Bajar desde la portada, mover foco en Seguir viendo y Top 10, mantener OK, abrir un póster, bajar a Tráilers y Títulos relacionados, mover derecha y volver | Zoom, anclaje de fila, vista previa, arte y texto, retorno |
| Biblioteca y Ajustes | Salir de la vista previa, usar Atrás en catálogo, abrir Biblioteca y Ajustes, entrar en Acerca de y volver | Retorno a tarjeta, retorno al inicio de página, páginas neutras, subpágina |
| Búsqueda | Abrir Buscar desde el menú, recorrer teclado, teclear, cambiar a sugerencias/resultados | Foco del teclado, contenido inicial y actualización asincrónica |
| Interrupciones | Ir a sugerencias, enviar Arriba–Abajo–Arriba a intervalos de 87 y 175 ms, confirmar y volver | Respuesta a pulsaciones sucesivas; no se deduce la velocidad del desplazamiento de una fila a partir de este tramo |

## Hallazgos por interacción

### 1. Menú lateral: moverse y confirmar son pasos distintos

El indicador claro cambia de fila con el D-pad. La página anterior sigue visible, atenuada detrás del menú; desplazar el indicador de Inicio a Buscar, Apple TV, Biblioteca o Ajustes no abre esas pantallas por sí solo. Al confirmar con OK, el menú deja paso a la nueva pantalla. Atrás desde el contenido vuelve a abrir el menú o regresa a un nivel anterior según la profundidad. La navegación no desplaza toda la interfaz horizontalmente como un carrusel.

**En Aetherio:** el menú inicia el revelado y la atenuación juntos, sin los 160 ms de espera que tenía la aparición del contenido del menú. Se mantienen la selección con OK y los fundidos de página existentes: 300 ms como constante de Aetherio, no como valor exacto medido de Apple.

### 2. Páginas principales: fondo de destino y datos tienen tiempos distintos

Al confirmar Buscar, apareció primero la superficie gris con la cabecera; después llegaron teclado, recientes, categorías y arte. La página Apple TV pudo mostrar su composición de portadas y su llamada a la acción al salir del menú. Biblioteca mostró su superficie neutra y, luego, el estado vacío de esta cuenta. En los recortes de navegación principal la sustitución es corta; no todos los cambios entregaron suficientes fotogramas intermedios para confirmar que hubiera un fundido lineal. No se debe confundir el tiempo de carga de los datos o de una imagen con el tiempo de transición de pantalla.

**En Aetherio:** se conserva la transición por opacidad del navegador principal, y el mismo comportamiento de entrada/retorno se aplica a las rutas anidadas de Detalle. Se conserva el salto del reproductor automático para evitar una pantalla intermedia durante el traspaso a reproducción. No se modifica la intro propia de las plataformas de Aetherio.

### 3. Inicio y catálogo: el foco anima la tarjeta; la lista decide dónde detenerse

Al bajar de la portada a Seguir viendo se mueve el contenido verticalmente. Al moverse de izquierda a derecha cambian las tarjetas destacadas sin que la página vuelva al principio. La tarjeta que gana foco crece y la que lo pierde recupera su escala; las tarjetas vecinas conservan sus posiciones de reposo. En el recorrido de Top 10, el retorno de una vista previa conservó la fila y el título de origen. Otro Atrás volvió a la parte superior de la página de Apple TV antes de abrir el menú lateral en una pulsación posterior.

**En Aetherio:** el zoom de la tarjeta compartida usa un resorte amortiguado que puede retomar un nuevo objetivo desde su escala actual. Inicio, Biblioteca, Plataformas, páginas de actor y de entidad reciben ese cambio por el componente compartido. Se mantiene el desplazamiento vertical amortiguado y el encuadre de filas introducidos en Detalle. No se cambian dimensiones ni se añaden rótulos al foco.

### 4. Abrir un póster: vista previa anclada, arte y luego contenido

Con *El camino del pequeño guerrero*, OK desde el catálogo condujo a un panel grande de esquinas redondeadas. El panel no era aún el Detalle a pantalla completa: se alcanzaban a ver los lados de las fichas vecinas. En la captura lenta, tras OK a las 01:17:06.620, se ve primero un panel de color liso (visible en la muestra de las 01:17:07.188), a las 01:17:08.181 ya está apareciendo el arte y a las 01:17:08.328 se ve con más contraste. Texto, viñeta y acciones aparecen más tarde en las muestras de 01:17:10–11. Este intervalo contiene carga y otra interacción; no justifica insertar una espera fija de dos segundos entre imagen y texto. Al volver del nivel con filas, se recuperó la vista previa con el mismo título. Al cerrar la vista previa se vio el arte reduciéndose hacia la tarjeta de origen.

**En Aetherio:** se activa la vista previa existente para los pósteres de catálogo en Inicio. Usa los límites de la tarjeta para abrir y volver, muestra el arte antes del texto y permite entrar en Detalle con OK o Abajo. Izquierda/Derecha cambia de título; Atrás vuelve a la tarjeta. Solo se presenta la acción que la vista previa ejecuta («Ir a detalles»). En el Detalle normal el fundido del fondo empieza con la primera imagen cargada; la interfaz no espera indefinidamente si falta el arte o falla la red.

### 5. Detalle desplazado: fondo persistente, filas en primer plano

Al bajar desde la zona del héroe, disminuye su protagonismo, aparece la cabecera compacta y la lista se mueve sobre una versión suave del mismo fondo. No apareció otra imagen a pantalla completa por cada fila. En Títulos relacionados, el foco horizontal cambia de tarjeta con la fila en pantalla; el movimiento vertical posterior expone la siguiente sección. Atrás desde las filas devolvió el héroe, con el fondo recuperando nitidez, antes de salir del título.

**En Aetherio:** se conserva el fondo suavizado de Detalle y el encuadre completo de la fila enfocada; las páginas anidadas de persona, cadena y título entran y salen por fundido sobre la página anterior. No se fuerza una segunda animación de desplazamiento al cambiar solo de tarjeta dentro de una fila.

### 6. Buscar: el teclado cede espacio en cuanto el foco sale hacia el contenido

Las letras se recorren con un indicador claro. Teclear actualiza la consulta sin salir de la pantalla; las sugerencias y resultados se completan aparte. En el recorrido de interrupción se vio que, al pasar del teclado a una sugerencia, el teclado se retiró y aparecieron más columnas de resultados. Cuando el foco pasó al menú lateral, la búsqueda siguió visible detrás. No se midió una curva del teclado en este tramo.

**En Aetherio:** el desplazamiento y fundido del teclado que ya se usa al enfocar resultados y recientes también se activa al enfocar una sugerencia. Se reutiliza la ruta de vuelta a la última tecla.

### 7. Biblioteca, Ajustes y menús contextuales

La Biblioteca de referencia estaba vacía; se observó la transición de página y su estado vacío, pero no el foco de sus tarjetas. En Ajustes, el indicador claro se movió de Perfiles a Acerca de y el contenido de la subpágina sustituyó la lista, manteniendo el fondo neutro; Atrás recuperó la opción previa. La pulsación prolongada sintética en catálogo no aisló un estado de menú contextual distinto del flujo de vista previa. No se midió una salida de ese menú en Apple TV.

**En Aetherio:** Biblioteca reutiliza las tarjetas de Inicio cuando hay títulos. Ajustes y sus rutas usan el navegador compartido. El menú contextual existente mantiene el origen y la regla de soltar OK; ahora su entrada y la atenuación tienen una progresión corta, y la atenuación se desvanece al cerrarlo. Es un ajuste de coherencia de Aetherio, no una duración extraída de la referencia.

## Límites y comprobaciones

- No se compró, alquiló ni inició ninguna suscripción. No se caracterizaron la reproducción protegida, sus controles, sus transiciones al volver ni páginas dependientes de compras. Tampoco se midieron animaciones de inicio en frío ni de todas las variantes regionales.
- Las capturas pertenecen exclusivamente a la referencia. No se incluyen los vídeos en el repositorio: contienen el perfil y el historial visibles de la cuenta de la HB35.
- La implementación toma los patrones observables y mantiene los flujos propios de Aetherio. La firma y compilación de los APK se realizan en el workflow de release de GitHub; no se instaló una compilación de estos cambios en la HB35.
