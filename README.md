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
| `/purgatorio arena [plaza\|bosque\|cementerio\|volcan\|ciudad\|huesos\|pantano]` | Visita la arena sin empezar partida: los cofres se llenan, se pueden sacar mobs y sale un HUD de muestra |
| `/purgatorio arena volver` | Te devuelve a donde estabas |
| `/purgatorio zona centro <tamaño>` | Centra la zona donde estás |
| `/purgatorio zona cerrar <tamaño> <segundos>` | La cierra poco a poco |
| `/purgatorio cofres repartir <n>` / `reponer` / `quitar` | Cofres al azar |
| `/purgatorio cofres herramienta <tipo>` | Cofre para colocar a mano |
| `/purgatorio cofres botin <tipo>` | Edita lo que puede salir |
| `/purgatorio mobs oleada <tipo> <n>` | Lanza `zombi`, `esqueleto`, `arana`, `creeper`, `elite` o `mezcla` |
| `/purgatorio mobs mantener <n>` / `limpiar` | Mantiene ese número cerca de los jugadores (0 = ninguno) o los quita |
| `/purgatorio cofres botin restaurar` | Vuelve al botín de serie (hazlo si instalas TaCZ después) |
| `/purgatorio suministro` | Cofre legendario anunciado |
| `/purgatorio revelar <segundos>` | Hace brillar a los que juegan |
| `/purgatorio puerta abrir` / `cerrar` | Puerta final en la plaza central. Con `abrir aqui`, delante de ti |

Todo está también en el panel, en «Controles...».

## Mapa

La dimensión `purgatorio:arena` tiene un mapa fijo de 940 x 940 bloques: plaza central, bosque muerto, cementerio, volcán, ciudad caída, campo de huesos y pantano. El diseño está en `mapa/Mapa.java` y `mapa/Obras.java`. Para regenerarlo tras un cambio hay que cerrar el servidor y borrar `dimensions/purgatorio` del mundo.

`worldgen/noise_settings/arena.json` ya no se usa, pero no se puede borrar: los mundos abiertos con la 0.2 lo nombran en su `level.dat` y sin él no arrancan.

## Armas de fuego

Si está TaCZ, los cofres traen 14 de sus armas y siete calibres. Contra jugadores, cada arma conserva solo la parte de daño indicada en `factoresArmas`; `danoArmas` las sube o baja todas a la vez. El texto del arma sigue mostrando el daño original. En el evento no se pueden usar sus mesas de fabricación.

## Minimapas

Mientras se juega, el mod los apaga en el cliente y los devuelve al salir. La lista está en `minimapas` del config y se compara con el id de cada mod.

Los tiempos y límites se ajustan en `config/purgatorio-common.toml`.

## Compilar

`./gradlew build` (Java 17). El jar queda en `build/libs`.
