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
| `/purgatorio rol <jugador> <rango>` | Cambia el rango |
| `/purgatorio vidas <jugador> <n>` / `revivir <jugador>` | Cambia las vidas o readmite a un eliminado |
| `/purgatorio arena` | Te lleva a la arena |
| `/purgatorio zona centro <tamaño>` | Centra la zona donde estás |
| `/purgatorio zona cerrar <tamaño> <segundos>` | La cierra poco a poco |
| `/purgatorio cofres repartir <n>` / `reponer` / `quitar` | Cofres al azar |
| `/purgatorio cofres herramienta <tipo>` | Cofre para colocar a mano |
| `/purgatorio cofres botin <tipo>` | Edita lo que puede salir |
| `/purgatorio suministro` | Cofre legendario anunciado |
| `/purgatorio revelar <segundos>` | Hace brillar a los que juegan |
| `/purgatorio puerta abrir` / `cerrar` | Puerta final, delante de ti |

Los tiempos y límites se ajustan en `config/purgatorio-common.toml`.

## Compilar

`./gradlew build` (Java 17). El jar queda en `build/libs`.
