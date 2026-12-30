# Purgatorio

Mod de Forge 1.20.1 (47.4+): evento PvP con vidas limitadas en una dimensión propia. Hace falta en el servidor y en todos los clientes.

| Rango | Vidas | Detalle |
|---|---|---|
| Jugador | 5 | Rango por defecto |
| Niño | 3 | Corre un 20 % más |
| No afectado | - | Rango por defecto de los operadores |

## Comandos (operadores)

| Comando | Qué hace |
|---|---|
| `/purgatorio panel` | Rangos, vidas e inicio o fin del evento |
| `/purgatorio iniciar` / `detener` / `estado` | Control del evento |
| `/purgatorio gracia <minutos>` | Alarga o acorta la tregua sin PvP del principio (30 minutos, `gracia` en la configuración); 0 la termina |
| `/purgatorio rol <jugador> <rango>` | Cambia el rango |
| `/purgatorio vidas <jugador> <n>` / `revivir <jugador>` | Cambia las vidas o readmite a un eliminado |
| `/purgatorio preparar` | Centra la zona, registra los cofres del mapa y genera el terreno |
| `/purgatorio arena [lugar] [cueva]` | Visita la arena sin empezar partida. Lugares: `plaza`, `bosque`, `cementerio`, `ciudad`, `hongos`, `pantano`, `abismo`, `hielo`, `cristal`, `huesos`, `desierto`, `volcan`, `carmesi`. Con `cueva` detrás, a la caverna que hay debajo |
| `/purgatorio arena <lugar> entrada` | A la entrada de las cuevas de esa zona que está junto al camino |
| `/purgatorio arena cueva <bioma>` | A una caverna de ese bioma: `jardin`, `osario`, `mina`, `setas`, `raices`, `profunda`, `glaciar`, `geoda`, `goteras`, `templo`, `magma`, `carmesi`, `distorsion`, `mar`, `luciernagas`, `arrecife`, `panal`, `cobre`, `ruedo` |
| `/purgatorio arena hito <lugar>` | A un lugar con nombre: `menhires`, `puente_roto`, `reloj`, `corro`, `barco`, `portico`, `galeon`, `geoda`, `mano`, `oasis`, `organo`, `hongo_azul` |
| `/purgatorio arena volver` | Te devuelve a donde estabas |
| `/purgatorio zona centro <tamaño>` | Centra la zona donde estás |
| `/purgatorio zona cerrar <tamaño> <segundos>` | La cierra poco a poco |
| `/purgatorio cofres repartir <n>` / `reponer` / `quitar` | Cofres al azar |
| `/purgatorio cofres barajar` | Cambia de sitio los cofres del mapa, también en las cuevas. Se hace solo al iniciar cada partida (`cofresAlAzar` en la config). Los puestos a mano no se mueven |
| `/purgatorio cofres herramienta` | Cofres para colocar a mano |
| `/purgatorio cofres botin` | Edita lo que puede salir. Todos los cofres sacan de la misma lista |
| `/purgatorio mobs oleada <tipo> <n>` | Lanza `zombi`, `esqueleto`, `arana`, `creeper`, `elite` o `mezcla` |
| `/purgatorio mobs mantener <n>` / `limpiar` | Mantiene ese número cerca de los jugadores (0 = ninguno) o los quita |
| `/purgatorio cofres botin restaurar` | Vuelve al botín de serie (hazlo si instalas TaCZ después) |
| `/purgatorio suministro` | Cae un cofre con arma llena y munición, señalado con un rayo de luz. Tarda un minuto en poder abrirse (`precintoSuministro`) y se retira al rato |
| `/purgatorio cuevas cerrar [minutos]` / `abrir` | Avisa y, al acabar la cuenta (5 minutos si no se dice otra cosa), quien siga bajo tierra recibe daño |
| `/purgatorio caliente <lugar> [minutos]` / `azar` / `terminar` | Punto caliente: los cofres de ese lugar traen mucho mejor botín durante 10 minutos, con rayo de luz y barra |
| `/purgatorio mobs cuevas [pacificos\|hostiles\|mezcla]` | Tres o cuatro animales por caverna, o dos o tres hostiles que guardan algo de munición (de los grandes o fuertes, dos). Salen una sola vez, al acercarse alguien. `mobs limpiar` los quita |
| `/purgatorio revelar <segundos>` | Hace brillar a los que juegan |
| `/purgatorio puerta abrir` / `cerrar` | Puerta final en la plaza central. Con `abrir aqui`, delante de ti |

Todo está también en el panel, en «Controles...».

## Mapa

La dimensión `purgatorio:arena` tiene un mapa fijo de 1600 x 1600 bloques: 12 biomas alrededor de una plaza, cada uno con cuatro parajes distintos, ríos, barrancos y una red de caminos. Debajo hay dos pisos de cuevas con 19 biomas propios, 35 cavernas, galerías, pozos y 52 entradas. El código está en `mapa/`: `Mapa` (terreno y caminos), `Parajes`, `Cauces` (ríos y barrancos), `Hito`, `Obras`, `Frentes` y `Flora` para la superficie; `Cuevas` (trazado) y `Grutas` (biomas) para el subsuelo. Con cada cambio del diseño hay que subir `Mapa.VERSION`. Al llegar a un sitio conocido se lee su nombre (`nombresLugares` en la configuración).

`worldgen/noise_settings/arena.json` ya no se usa, pero no se puede borrar: los mundos abiertos con la 0.2 lo nombran en su `level.dat` y sin él no arrancan.

## Armas de fuego

Si está TaCZ, los cofres traen 14 de sus armas y siete calibres. Las armas son raras (`probabilidadArma`, 12 % de los cofres), salen a medio cargar y sin repuesto; la munición suelta va aparte (`probabilidadMunicion`, 25 %, y `cantidadMunicion`). El suministro sí trae un arma llena, repuesto y otro montón. Contra jugadores, cada arma conserva solo la parte de daño indicada en `factoresArmas`; `danoArmas` las sube o baja todas a la vez. El texto del arma sigue mostrando el daño original. En el evento no se pueden usar sus mesas de fabricación.

## Minimapas

Mientras se juega, el mod los apaga en el cliente y los devuelve al salir. La lista está en `minimapas` del config y se compara con el id de cada mod.

Los tiempos y límites se ajustan en `config/purgatorio-common.toml`.

## Compilar

`./gradlew build` (Java 17). El jar queda en `build/libs`.
