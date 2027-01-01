# Crafters Fireworks (Minecraft 1.21.1, NeoForge 21.1.219 o superior)

Fuegos artificiales que escriben tus mensajes en el cielo.

## Compilar
Necesitas Java 21. En esta carpeta: `gradlew build` (Windows) o `./gradlew build`.
El mod queda en `build/libs/crafters_fireworks-1.5.0.jar`. Para probar directo: `gradlew runClient`.

## Uso
- **H** o el objeto *Diseñador de fuegos artificiales*: abre el diseñador.
- **Lanzar prueba**: repite la animación en la pantalla. **Ver en el cielo**: la muestra en el mundo, solo para ti.
- **Crear cohetes**: gratis en creativo. En supervivencia, por cohete: 1 papel y 1 a 3 de pólvora según la altura; además 1 tinte cada 8 cohetes.
- Clic derecho al aire: el cohete vuela hacia adelante. Sobre un bloque: sube recto. Agachado + clic derecho al aire: editar.
- Los dispensadores también los lanzan, para hacer espectáculos con redstone.

## Novedades de la 1.1.0
- Cinco letras de píxel: Cúbica, Cúbica gruesa, Cúbica alta, Mini píxel y Gótica píxel, y chispas cuadradas opcionales.
- Modo **Normal**: formas, 16 tintes, desvanecido, estela, parpadeo y hasta 7 estrellas. En ×1 crea cohetes de Minecraft auténticos; de ×2 a ×5 son versiones gigantes.
- **Caja de espectáculos**: hasta 40 pasos con espera, cantidad, separación y posición. Empieza con el botón o con un pulso de redstone. Conserva su programa al romperla. Solo la edita quien la colocó, un operador o alguien en creativo.

## Fuegos desde el suelo
- Modo **Suelo**: fuente, bengala, cascada, molinete, candela romana, mina, batería en abanico y bote de humo, con dos colores, alto, ancho y duración.
- Clic derecho en un bloque: se enciende ahí. También funcionan en dispensadores y en la caja de espectáculos.

## Formas propias del mod
- En **Normal**: sauce, palmera, crossette, trueno y humo de color, además de las 5 de Minecraft.
- El humo está pensado para eventos de día. En *Mis espectáculos* hay un ejemplo diurno.

## Dibujos
- Modo **Dibujo**: cuadrícula de 16, 24 o 32. Clic izquierdo pinta, derecho borra, central toma un color.
- Balde, espejo y deshacer (Ctrl + Z). Puedes escribir un texto debajo del dibujo.
- Arrastra un PNG a la ventana para convertirlo en dibujo.

## Guardar y compartir
- **Mis diseños** (diseñador) y **Mis espectáculos** (caja): guardar con nombre, cargar y borrar.
- Exportar: *Copiar código* o enviar el archivo. Importar: *Pegar código* o arrastrar el archivo a la ventana.
- Los archivos están en la carpeta del juego, en `crafters_fireworks/disenos` y `crafters_fireworks/espectaculos`.

## Rendimiento y ajustes
- Cada jugador: *Mods > Crafters Fireworks > Configuración*, calidad alta, media o baja.
- Servidor (`crafters_fireworks-server.toml`): quién usa las cajas, espectáculos a la vez, repetición y distancia de visión.

## Carpetas del código
- `registry`: registro de bloques, objetos, entidades, datos y pestaña creativa.
- `block`, `item`, `entity`: lo que existe en el mundo.
- `firework`: qué es cada fuego artificial; `firework/animation`: cómo se mueve. No dependen de Minecraft.
- `network`: un archivo por mensaje. `storage`: guardar y leer. `util`: materiales y conversión a cohetes de Minecraft.
- `client/gui`: pantallas. `client/render`: dibujo en el cielo. `client/library`: diseños guardados e imágenes.

El mod debe estar en el servidor y en todos los jugadores.

Tipografías con licencia OFL: Fredoka, Bungee, Press Start 2P, Lobster, Monocraft, Jersey 10, Silkscreen y Jacquard 12 (licencias en `fireworkfonts/licencias`).
