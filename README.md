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
| `/purgatorio pausa` / `seguir` | Congela la partida sin apagar el servidor, y la reanuda tras cinco segundos de aviso |
| `/purgatorio muertes [página]` / `muertes de <jugador> [página]` | Quién mató a quién, con qué, dónde y cuándo. Al pulsar una se escribe el comando para ir al sitio |
| `/purgatorio bajas` | Clasificación de bajas y muertes |
| `/purgatorio mods` / `de <jugador>` / `permitir <mods>` / `prohibir <mod>` / `copiar` | Qué mods pueden traer los jugadores. `copiar` añade todos los que lleve quien lo escribe |
| `/purgatorio rol <jugador> <rango>` | Cambia el rango |
| `/purgatorio vidas <jugador> <n>` / `revivir <jugador>` | Cambia las vidas o readmite a un eliminado |
| `/purgatorio preparar` | Centra la zona, registra los cofres del mapa y genera el terreno |
| `/purgatorio arena [lugar] [cueva]` | Visita la arena sin empezar partida. Lugares: `plaza`, `bosque`, `cementerio`, `ciudad`, `hongos`, `pantano`, `abismo`, `hielo`, `cristal`, `huesos`, `desierto`, `volcan`, `carmesi`. Con `cueva` detrás, a la caverna que hay debajo |
| `/purgatorio arena <lugar> entrada` | A la entrada de las cuevas de esa zona que está junto al camino |
| `/purgatorio arena cueva <bioma>` | A una caverna de ese bioma: `jardin`, `osario`, `mina`, `setas`, `raices`, `profunda`, `glaciar`, `geoda`, `goteras`, `templo`, `magma`, `carmesi`, `distorsion`, `mar`, `luciernagas`, `arrecife`, `panal`, `cobre`, `ruedo` |
| `/purgatorio arena hito <lugar>` | A un lugar con nombre: `menhires`, `puente_roto`, `reloj`, `corro`, `barco`, `portico`, `galeon`, `geoda`, `mano`, `oasis`, `organo`, `hongo_azul` |
| `/purgatorio arena backrooms` / `puerta_verde` | A un punto cualquiera de las backrooms, o junto a la salida más cercana |
| `/purgatorio arena volver` | Te devuelve a donde estabas |
| `/purgatorio zona centro <tamaño>` | Centra la zona donde estás |
| `/purgatorio zona cerrar <tamaño> <segundos>` | La cierra poco a poco |
| `/purgatorio cofres repartir <n>` / `reponer` / `quitar` | Cofres al azar |
| `/purgatorio cofres barajar` | Cambia de sitio los cofres del mapa, también en las cuevas. Se hace solo al iniciar cada partida (`cofresAlAzar` en la config). Los puestos a mano no se mueven |
| `/purgatorio cofres herramienta` | Cofres para colocar a mano |
| `/purgatorio cofres botin` | Edita lo que puede salir. Todos los cofres sacan de la misma lista |
| `/purgatorio cofres botin armas` | Lo mismo, con las armas de fuego y su munición, que van en otro cofre porque todo junto no cabe |
| `/purgatorio mobs oleada <tipo> <n>` | Lanza `zombi`, `esqueleto`, `arana`, `creeper`, `elite` o `mezcla` |
| `/purgatorio mobs mantener <n>` | Mantiene ese número cerca de los jugadores (0 = ninguno) |
| `/purgatorio mobs limpiar` | Quita todos los mobs, también los naturales, que no vuelven a salir hasta la próxima partida o hasta usar `mobs naturales` |
| `/purgatorio cofres botin restaurar` | Vuelve al botín de serie (hazlo si instalas TaCZ después) |
| `/purgatorio suministro` | Cae un cofre con arma llena y munición, señalado con un rayo de luz. Tarda un minuto en poder abrirse (`precintoSuministro`) y se retira al rato |
| `/purgatorio cuevas cerrar [minutos]` / `abrir` | Avisa y, al acabar la cuenta (5 minutos si no se dice otra cosa), quien siga bajo tierra recibe daño |
| `/purgatorio caliente <lugar> [minutos]` / `azar` / `terminar` | Punto caliente: los cofres de ese lugar traen mucho mejor botín durante 10 minutos, con rayo de luz y barra |
| `/purgatorio mobs naturales [todos\|pacificos\|hostiles\|ninguno]` | Qué mobs aparecen solos. De serie, todos |
| `/purgatorio revelar <segundos>` | Hace brillar a los que juegan |
| `/purgatorio puerta abrir` / `cerrar` | Puerta final en la plaza central. Con `abrir aqui`, delante de ti |

Todo está también en el panel, en «Controles...».

## Una partida de varios días

El evento sigue donde estaba al cerrar y volver a abrir el servidor: tregua, zona a medio cerrar, vidas, eliminados, cofres, cuenta de las cuevas, punto caliente, puertas, mobs mantenidos, tiempo en las backrooms y el mapa a medio generar. No hay que volver a usar `iniciar`. En la consola sale `Purgatorio: el evento sigue en marcha`, y `/purgatorio estado` lo resume.

- Con el servidor apagado, o abierto sin nadie conectado, los relojes y la zona se paran.
- Cerrar el servidor en plena pelea no cuesta una vida, aunque sea por un fallo.
- La primera vez que entra cada uno después de abrir, 20 segundos sin recibir daño (`proteccionAlVolver`). Se pierden al atacar.
- A quien la zona o las cuevas se le hayan cerrado encima mientras no estaba se le pone en el borde o en la salida. A quien ya estaba fuera, no.
- Las vidas se escriben en el disco al momento. Lo demás lo guarda Minecraft cada cinco minutos y al cerrar.
- El estado está en `world/data/purgatorio.dat`, y el anterior en `purgatorio.dat_copia`. Si el primero se rompe, al abrir se recupera solo de la copia.

Todo lo que deba seguir igual al volver a abrir va en `DatosEvento`, no en variables estáticas.

## Pausa

Quien juega no se mueve, ni pega, ni usa nada, ni recibe daño; los mobs de la arena se quedan quietos, y se paran la tregua, la zona, las cuevas, el punto caliente, los cofres, los suministros y el tiempo en las backrooms. Quien estaba en el aire cae sin hacerse daño. Desconectarse en pausa nunca cuesta una vida. Los admins siguen moviéndose y sus órdenes funcionan. Se guarda con el evento: si se cierra el servidor en pausa, sigue en pausa al abrir.

## Muertes

Al morir, la pantalla se oscurece, salen los corazones y se parte el que se pierde, con quién ha sido y con qué. A los 3 segundos (`segundosReaparecer`) se reaparece solo en otro sitio de la zona, sin pulsar nada. La barra «De vuelta al sufrimiento» se llena cuando el sitio nuevo ya ha cargado. Los demás ven un aviso arriba a la derecha con las vidas que le quedan.

Lo que llevaba encima lo conserva, con la experiencia, hasta la última vida: en esa lo suelta todo donde cae. Con `conservarObjetos = false` se suelta en cada muerte. Si el servidor se cierra mientras alguien está muerto, no pierde nada: reaparece al volver.

Cada muerte de la partida se añade al momento a `world/data/purgatorio_muertes.tsv`, que se abre con cualquier hoja de cálculo. Si alguien cae a la lava o al vacío peleando, la baja se le apunta a quien peleaba con él. Al empezar otra partida, el archivo anterior se aparta con su fecha.

## Sonidos

Treinta y dos propios, en `assets/purgatorio/sounds`. Para cambiar uno basta con sustituir su `.ogg`.

| Sonido | Cuándo |
|---|---|
| `muerte.latido`, `muerte.corazon`, `muerte.vuelta` | Al morir uno mismo: late, se parte y se vuelve |
| `muerte.ultima` | Cuando a uno mismo le queda una vida |
| `muerte.canon` | Otro jugador pierde una vida |
| `muerte.eliminado` | Alguien pierde la última; lo oyen todos |
| `evento.cuenta`, `evento.cuerno`, `evento.fin` | Cuenta atrás, empieza la partida o acaba la tregua, y se detiene el evento |
| `evento.aviso` | Quedan 10, 5 y 1 minutos de tregua |
| `evento.alarma`, `evento.fuera` | La zona se cierra; mientras se está fuera de ella |
| `evento.suministro`, `evento.suministro_abierto`, `evento.caliente` | Suministros y punto caliente |
| `evento.cuevas_aviso`, `evento.cuevas_hundidas` | Las cuevas se van a hundir y se hunden |
| `evento.puerta`, `evento.salvado`, `evento.ultimo` | Puerta final, quien la cruza y cuando queda uno |
| `evento.revelar`, `evento.pausa`, `evento.sigue` | Órdenes de los admins |
| `ambiente.mapa`, `ambiente.cuevas`, `ambiente.backrooms` | De fondo en cada sitio, con el volumen de «Ambiente» de cada jugador |
| `backrooms.*` | Caer, salir, llevar un rato, cofre bueno, suelo falso y gritos a lo lejos cada uno a tres minutos |

Once son de Pixabay (licencia de contenido de Pixabay). Los demás están montados con sonidos CC0 de Kenney, SFX Kit y las colecciones CC0 de OpenGameArt.

## Control de mods

Al entrar, Forge dice qué mods trae cada jugador. Valen los que tenga el servidor y los de `modsPermitidos`; con cualquier otro no se entra, y al jugador se le dice cuáles le sobran. Los admins reciben un aviso con un botón para permitirlos, y a ellos no se les echa. `controlMods` puede ser `EXPULSAR`, `AVISAR` o `NADA`.

Es un filtro, no una garantía: no ve paquetes de texturas ni a quien sepa esconder un mod. Los mods que van dentro de otros también cuentan, así que al cambiar el modpack conviene entrar con él y usar `/purgatorio mods copiar`.

## Mapa

La dimensión `purgatorio:arena` tiene un mapa fijo de 1600 x 1600 bloques: 12 biomas alrededor de una plaza, cada uno con cuatro parajes distintos, ríos, barrancos y una red de caminos. Debajo hay dos pisos de cuevas con 19 biomas propios, 35 cavernas de 150 a 215 bloques de ancho y unos 45 de alto, galerías, pozos y 52 entradas. El mundo baja hasta la altura -112 para que quepan, con las backrooms al fondo. El código está en `mapa/`: `Mapa` (terreno y caminos), `Parajes`, `Cauces` (ríos y barrancos), `Hito`, `Obras`, `Frentes` y `Flora` para la superficie; `Cuevas` (trazado) y `Grutas` (biomas) para el subsuelo. Con cada cambio del diseño hay que subir `Mapa.VERSION`. Al llegar a un sitio conocido se lee su nombre (`nombresLugares` en la configuración).

`worldgen/noise_settings/arena.json` ya no se usa, pero no se puede borrar: los mundos abiertos con la 0.2 lo nombran en su `level.dat` y sin él no arrancan.

## Backrooms

Debajo de las cuevas hay una capa de bedrock, y debajo, un laberinto de 501 x 501 bloques centrado bajo la plaza. Se entra pisando suelo falso: hay unos 90 trozos repartidos por las cavernas del piso de abajo, iguales que el suelo de alrededor. De cerca se oye un zumbido y cae algo de polvo amarillo. Quien cae aparece en un punto al azar, sin daño.

Aguantar tiene premio y castigo. Los primeros 20 segundos no pasa nada; después puede haber un hostil más alrededor cada 25 segundos (`segundosBackrooms`), hasta 14. Persiguen a quien esté y no sueltan munición. Los 40 cofres deciden su botín al abrirlos, según el tiempo que lleve dentro quien los abre:

| Tiempo | Hostiles nuevos | Cofre |
|---|---|---|
| Menos de 2 min | Husk, zombi, lepisma | La mitad como arriba y la mitad de lo bueno, y algo más de ocasiones de arma o munición |
| De 2 a 5 min | Arqueros, arañas, creepers y, al final, endermen | Nada corriente, hierro seguro, a veces manzana dorada y el triple de ocasiones de arma o munición |
| Más de 5 min | Vindicadores y esqueletos del Wither | Premio gordo: arma llena con repuesto y munición, hierro, manzana dorada y, la mitad de las veces, diamante |

Los premios gordos van contados por partida (`premiosBackrooms`, 8). Al salir o desconectarse, el tiempo vuelve a cero. Las paredes no se rompen ni se puede colocar nada.

Se sale tocando una de las cuatro puertas verdes, una por cuadrante, que dejan junto al portal de la plaza. Cambian de sitio en cada partida, y también si la zona las deja fuera. Si se cierran las cuevas, aquí también se hunden. El laberinto está en `mapa/Nivel0` y lo que pasa dentro, en `Backrooms`.

## Mobs

Durante la partida, y en las visitas de los admins, van apareciendo solos animales y hostiles según el bioma. De cada tipo solo salen si hay pocos de ese tipo cerca, y en total hay un tope: en la superficie, 8 animales y 5 hostiles alrededor de cada grupo de jugadores (`animalesAlrededor` y `hostilesAlrededor`), que se van cuando no queda nadie cerca; en cada caverna, 7 y 5, y los que falten van volviendo de uno en uno cada minuto (`segundosMobsCuevas`), siempre lejos de la vista. La lista de cada sitio está en `Fauna`. No se usa la aparición natural de vanilla.

Con Archie's Dinosaurs instalado salen también Sculkraptor, Lushsaur, Therimoss, Obsidiceratops, Coralosaur y Chorusoatl, pero no el jefe. Conservan la mitad de su vida y de su daño (`fuerzaDinosaurios`), no se doman ni se montan durante la partida y al morir dan comida y munición en vez de sus piezas. Ese mod pide Forge 47.4.28 o posterior.

En la arena ningún mob rompe ni cambia bloques, aunque `mobGriefing` esté activado en el servidor.

## Armas de fuego

Si está TaCZ, los cofres traen 14 de sus armas y siete calibres. Las armas son raras (`probabilidadArma`, 12 % de los cofres), salen a medio cargar y sin repuesto; la munición suelta va aparte (`probabilidadMunicion`, 25 %, y `cantidadMunicion`). El suministro sí trae un arma llena, repuesto y otro montón. Contra jugadores, cada arma conserva solo la parte de daño indicada en `factoresArmas`; `danoArmas` las sube o baja todas a la vez. El texto del arma sigue mostrando el daño original. En el evento no se pueden usar sus mesas de fabricación.

## Lanzas y cobre

Con Vanilla Backport (y su librería Platform) los cofres traen también lanzas de piedra, cobre, hierro y diamante, armadura y herramientas de cobre y bolsas. La lista está en `Modernos`. Un mundo que ya tuviera su botín recibe estas cosas una sola vez; lo que se quite después no vuelve.

Pinchar con la lanza hace poco daño (de 2 a 4) pero llega más lejos que una espada. Cargar pega según la velocidad de los dos: corriendo, de 5 a 7; de frente contra otro que también corre, de 10 a 12. Un golpe nunca pasa de `lanzaMaximo` (12, seis corazones antes de restar la armadura). En tregua las lanzas tampoco empujan.

Ese mod añade además la barra localizadora, que señala a los demás jugadores. El evento apaga su regla (`locatorBar`) al arrancar el servidor y al empezar cada partida.

## Minimapas

Mientras se juega, el mod los apaga en el cliente y los devuelve al salir. La lista está en `minimapas` del config y se compara con el id de cada mod.

Los tiempos y límites se ajustan en `config/purgatorio-common.toml`.

## Compilar

`./gradlew build` (Java 17). El jar queda en `build/libs`.
