# PROJECT_STATUS — SLIME GOD

Estado del mod para continuar en una conversación nueva. **Fase 4 (interfaz) programada, pendiente de compilar y probar.**

## 0. Para la conversación nueva
El usuario sube el proyecto entero (GitHub → **Code → Download ZIP**). Ese ZIP es la versión buena: descomprímelo y trabaja sobre él. Lee este archivo antes de tocar nada.

### Cómo quiere trabajar el usuario
- En **español**. No tiene experiencia programando mods: explicar los pasos con claridad. Usa **Windows** y modela en **Blockbench**.
- **Plan gratis de Claude, se le gasta rápido:** respuestas breves, no abrir vídeos ni generar vistas previas si no hace falta, no añadir documentos que no pida.
- Entregar **solo un ZIP con los archivos nuevos o cambiados** (archivos completos, con sus rutas), no el proyecto entero. Incluir `PROJECT_STATUS.md` actualizado cuando cambie el estado.
- **No inventar mecánicas ni detalles importantes: preguntarle antes** (mejor con opciones). Ir **por fases**.
- Arquitectura **modular** (nada de archivos gigantes).

### Flujo de compilación
- Claude **no puede compilar ni abrir el juego** (no accede al Maven de NeoForge). Comprobar sintaxis con `javac` (`apt-get install openjdk-21-jdk-headless`), ignorando errores por dependencias ausentes, y revisar que no haya símbolos propios sin resolver.
- El usuario sube los archivos con la web de GitHub (repositorio `cuadrado810/Slime-GOD`; `Slime-GOD-1.5` es un duplicado que no usa). GitHub Actions compila (`.github/workflows/build.yml`) y él descarga el artefacto `slimegod-jar`. Si hay ❌, pega las líneas con `error:`.
- **Subir archivos no borra los antiguos:** si una versión elimina un archivo, decirle cuál borrar (una vez falló la compilación por esto).

## 1. Datos técnicos
Minecraft **1.21.1** · **NeoForge 21.1.268** (ModDevGradle 2.0.150, Parchment 2024.11.17) · Gradle 9.2.1 · Java 21 · id `slimegod` · paquete `com.slimegod` · versión 0.1.0.

## 2. Visión del mod (concepto original del usuario)
Mascota slime compañera, con personalidad, necesidades y evolución; una por jugador; nunca se pierde.
- Referencias: Slime Rancher y Rimuru. Se desliza, no rebota.
- **Interfaz** para ver sus características, su evolución y el **árbol de habilidades** (en el concepto se abría con Shift + clic derecho; ese gesto ahora es el gorro).
- **Especializaciones** ampliables: apoyo, ataque a distancia, cuerpo a cuerpo, movilidad, defensivo; diferencias reales de comportamiento y quizá de aspecto. Añadir habilidades sin tocar el código principal. Se desarrolla entregando objetos y cumpliendo requisitos.
- Quiere que el slime pueda **transformarse en cosas** (por eso está hecho de cubitos).
- Necesidades sencillas, sin carga pesada ni IA compleja.
- **Visión futura:** el Orbe es provisional; será el **núcleo** del slime (se podrá perder) y un **silbato** servirá para llamarlo (sin diseñar).

## 3. Implementado (todo probado por el usuario salvo lo que se indique en §5)
**Aspecto**
- Modelo de Blockbench del usuario (10 x 7 x 6 px) convertido en **enjambre de 288 cubitos** de 1 px que tiemblan y giran; degradado cian → azul y brillos.
- Teñible con cualquier colorante (oscuro arriba, claro abajo, conserva brillos); **cubo de agua** devuelve el color base.
- Ojos separados del cuerpo, por delante; parpadeo. Caras: neutral, feliz, cariño, sin energía (la de enfadado está dibujada y sin usar).

**Compañero**
- Sigue al dueño y se teletransporta como un lobo; **siempre disponible**: si está lejos, descargado o en otra dimensión se recrea junto al jugador. Uno por jugador.
- **Orbe de invocación** (provisional, pestaña creativa).
- **Gorro:** Shift + clic derecho con mano vacía; anclado a la cabeza (nadar, elytros, portales). Botón en el inventario (junto a "Crafting", solo supervivencia) para bajarlo. Futuro: elegir cabeza / hombro derecho / hombro izquierdo.
- **Al morir el jugador**, el slime vuelve al orbe.

**Necesidades (Fase 2)**
- Hambre (vacía en 60 min) y afecto (vacía en 90 min, provisional). Sin caricias. Come **cualquier comida** (nutrición × 5; afecto +5).
- **Pelota** (bola de slime + 8 lana blanca): se lanza o se suelta; el slime la trae; afecto +25.
- Con hambre ≤ 20: cara "– –", más lento y pasa de la pelota. El tiempo se pausa en el gorro, en el orbe y derrotado.

**Derrota y regeneración (Fase 3)**
- Cualquier daño lo derrota **menos el ahogamiento**; no muere. Los cubitos **explotan desde dentro**, caen con gravedad sobre el terreno (vallas, escaleras, caen si se rompe el bloque) y el **núcleo morado** 2x2x2 flota en el centro. Sin sombra ni "respiración".
- Recuperación **2 minutos**; clic derecho en el núcleo dice cuánto falta; el Orbe no la salta; **no se teletransporta** mientras está derrotado.
- Reagrupamiento rápido, en línea recta, sin girar y sin atravesar bloques.

**Comandos (solo operadores, jugador conectado)**
`/slimegod revivir <jugador>` · `/slimegod hambre <jugador> <0-100>` · `/slimegod afecto <jugador> <0-100>`

## 4. Archivos (`src/main/java/com/slimegod/`)
| Archivo | Función |
|---|---|
| `SlimeGodMod`, `ModEvents` | Entrada y atributos. |
| `registry/ModEntities, ModItems, ModCreativeTabs` | Registros. |
| `entity/SlimeGodEntity` | IA, datos sincronizados, NBT, interacciones, derrota. |
| `entity/PlayBallEntity`, `item/PlayBallItem`, `item/SummonOrbItem` | Pelota y orbe. |
| `entity/appearance/PetColors, SlimeExpression` | Tintes y expresiones. |
| `manager/SlimeManager, SlimeGodSavedData, SlimeEvents` | Un slime por jugador (modos WORLD / HAT / STORED), recrear, gorro, muerte, comandos. |
| `command/SlimeCommands` | Comandos. |
| `pet/needs/PetNeeds` | Hambre y afecto (constantes ajustables). |
| `pet/play/FetchBallGoal` | Ir a por la pelota. |
| `pet/regeneration/Regeneration` | Tiempos (`COOLDOWN_TICKS` 2400, `BURST_TICKS` 30, `REGROUP_TICKS` 25). |
| `network/ModNetwork, HatSyncPayload, DismountSlimePayload` | Mensajes. |
| `client/model/SlimeGodModel` | Cubitos, caras y animaciones (`JITTER`, `SHIMMER`, `EYE_Z`, `GRAVITY`). |
| `client/model/SwarmSim` | Suelo y reagrupamiento de los cubitos derrotados. |
| `client/model/SwarmData` | GENERADO; no editar. |
| `client/render/SlimeGodRenderer, SlimeGodHighlightLayer, SlimeHatLayer` | Dibujo. |
| `client/ClientSetup, ClientHatState, PerchButtonHandler` | Registro de cliente y botón. |
| `client/animation, client/ui, pet/skills` | Vacías (reservadas). |

Fuera de Java: `tools/generar_texturas.py` (genera atlas y `SwarmData`; bloques del atlas: 0 ojos, 1 mejillas, 2 núcleo, 3+ cubitos; requiere Pillow), `blockbench/slime.bbmodel`, `src/main/resources/` (texturas, `lang/`, receta `data/slimegod/recipe/play_ball.json`), `src/main/templates/META-INF/neoforge.mods.toml`. Los mensajes del registro empiezan por `[SLIME GOD]`.

## 5. Errores conocidos, límites y lo no comprobado
- La **explosión** (no el reagrupamiento) puede atravesar paredes. No pedido.
- Al reagruparse, un cubito retrasado por un bloque puede colocarse de golpe al final.
- No hay pantalla para ver hambre/afecto (Fase 4). La pelota que lleva el slime no se dibuja.
- Orbe: no se devuelve al morir; sin forma de conseguirlo en supervivencia todavía.
- El botón de bajar no está en el inventario creativo.
- No medido el rendimiento con muchos slimes; **no confirmado en servidor con varios jugadores** (incluidos los comandos sobre slimes de amigos).
- El usuario dio por bueno en general lo último entregado (comandos y escaleras: "hiciste todo bien por lo que veo"), sin detallar cada punto.

## 6. Decisiones técnicas
- `TamableAnimal`; estado persistente en `SlimeGodSavedData` + copia NBT del slime; duplicados se autodestruyen.
- El gorro **no es una entidad** (capa de render del jugador). El intento de "pasajero" falló con elytros y portales.
- Derrota: `die()` sobrescrito (solo `/kill` mata), `setNoAi`, orientación congelada, hora de juego absoluta (`DefeatStart`).
- Error ya visto: `PlayerSkin` es `net.minecraft.client.resources.PlayerSkin`.

## 7. Fase 4 — Interfaz (entregada, SIN PROBAR)
- Shift + clic derecho con un **palo** abre `client/ui/SlimeScreen` (diseño según `interfaz.png` del usuario): miniatura, nombre (por defecto "Slime") con lápiz (sincronizado con la etiqueta; máx. 50), Estadísticas (vida, hambre, afecto) y Habilidades / Personalización / Ajustes = "Próximamente".
- **Vida:** 20 puntos; se cura 1 punto cada 10 s y al comer cura al instante 1 por punto de nutrición (ajustable en `Regeneration`). `/slimegod vida <jugador> <0-100>` (0 = derrotado).
- Nuevos: `client/ui/SlimeScreen, SlimeButton, UiDraw`, `network/OpenSlimeScreenPayload, RenameSlimePayload`.
- Nota: el slime ya perdía vida por golpe antes (20 puntos); "cualquier daño lo derrota" en §3 significa cualquier tipo de daño.

Después: probar Fase 4; **Fase 5** (árbol de habilidades, especializaciones, transformaciones), **Fase 6** (animaciones), hombros, núcleo/silbato.

## 8. Personalización (entregada, SIN PROBAR)
- `client/ui/CustomizeScreen` (según `interfaz_personalizacion.png`): color del slime y del núcleo (cuadro de tonos + barra), 5 caras fijas + automática, Predeterminado y Guardar, con vista previa.
- Los tintes y el cubo de agua ya **no** cambian el color (decisión del usuario).
- El núcleo solo se ve al ser derrotado (`SlimeGodCoreLayer` + `slime_god_core.png`).

## 9. Árbol de habilidades (entregado, SIN PROBAR)
- `client/ui/SkillsScreen`: una habilidad, "Asimilación de espada" (`skill/SlimeSkill`), ficha deslizante con rueda, sin requisitos, "Aprender" manteniendo 3 s. Se guarda en el slime.
- **Falta (lo definirá el usuario):** el modo asimilación, dar el arma al slime y atacar con su daño y encantamientos.

## 10. Asimilación y combate (entregado, SIN PROBAR)
- Botón central de la interfaz → "Armas": el slime se queda quieto y vibra (máx. 10 s; el mismo botón cancela). Clic derecho con arma cuerpo a cuerpo = la asimila (animación) y queda en su mano (invisible).
- Al aprender "Asimilación de espada" pelea como un lobo y los monstruos hostiles lo atacan. Usa daño, encantamientos y velocidad del arma; no gasta durabilidad.
- Decisiones provisionales (confirmar): al asimilar otra arma se devuelve la anterior; sin desgaste; sin barrido (es exclusivo del jugador).
- `/slimegod reiniciar_habilidades <jugador>` (devuelve el arma).

## 11. Memorias (entregado, SIN PROBAR)
- El arma asimilada se pierde para siempre y queda en `Memorias` (botón del cerebro): usar o borrar (con confirmación). Sustituye a la devolución del arma de §10. Habilidad renombrada a "Asimilación de armas".
- No se asimilan armas a las que les queden 5 usos o menos.
- `reiniciar_habilidades` conserva las memorias.

## 12. Asimilación de armadura (entregada, SIN PROBAR)
- Segunda habilidad (`ARMOR_ASSIMILATION`), sin requisitos. Solo cascos; el slime gana defensa y encantamientos; sin desgaste; no admite cascos con 5 usos o menos.
- Memorias de cascos aparte (cerebro junto a "Armadura"). Pelear sigue dependiendo de la asimilación de armas.

## 13. Casco visible y ajustes (entregado, SIN PROBAR)
- "En uso" en Memorias quita el objeto. Con casco, armadura y dureza x4 (no la resistencia al empuje ni los encantamientos).
- `client/render/SlimeHelmetLayer` dibuja el casco (tintes, adornos, brillo; tamaño ajustable con sus constantes). No se ve con el slime en la cabeza del jugador.
- Ajustes: "Mostrar armadura: Sí/No" (solo visual).

## 14. Casco: estadísticas, en la cabeza y al morir (entregado, SIN PROBAR)
- Estadísticas muestra armadura y dureza (con el x4).
- El casco se ve también en el slime-gorro (viaja en `HatSyncPayload`).
- Al ser derrotado cae con los cubitos y vuelve al revivir (`SlimeGodModel.placeHelmet`).

## 15. Explosión con choques y dirección (entregado, SIN PROBAR)
- Al ser derrotado, cubitos y casco salen en dirección contraria al golpe y chocan con las paredes (`SwarmSim.plan`). Sin atacante (comando) explota hacia todos lados.

## 16. Lanza telababa (entregada, SIN COMPILAR NI PROBAR)
- Tercera habilidad (`WEB_SHOOTER`), requisito: 1 telaraña (se cobra al aprender; la animación de tragarla se ve al cerrar la interfaz).
- Modo guante: mantener clic derecho 2 s sobre el slime con la mano vacía. Se quita al cambiar de casilla. El slime sigue como entidad oculta junto al jugador.
- Clic derecho lanza el cable (32), Salto colgado impulsa, Agacharse suelta. `client/web/`, `network/WebPayload`.
- Provisional: sin daño de caída solo mientras cuelga. En servidores conviene `allow-flight=true`.

## 17. Lanza telababa v2 (entregada, SIN PROBAR)
- Guante de cubitos finos que se forma en la mano; cable continuo con mancha al pegarse; alcance 64; mantener 1 s.
- Pose de balanceo/vuelo: `mixin/PlayerModelMixin` + `client/web/SwingPose` (`slimegod.mixins.json`, declarado en `neoforge.mods.toml`).
- Espacio colgado: impulso en diagonal hacia arriba. Conserva el impulso en el aire. Física ajustable en `WebClient.swing`.

## 18. Telababa v3 (entregada, SIN PROBAR)
- Espacio solo suelta el cable (ya no impulsa; Shift no hace nada).
- Caída en picado al mirar abajo en el aire; animación de caída también al tirarse desde alto (no al caminar/saltar).
- Élitros: se cierran al engancharse o soltar; planeando manda la animación del juego. Cable iluminado aun pegado a la pared.
- Pendiente de decidir: cable atravesando esquinas.

## 19. Telababa v4 (entregada, SIN PROBAR)
- Picado gradual y mirando hacia abajo; cuerpo gira 360° alrededor del enganche; colgado sin pulsar W se va parando; el picado pasa su velocidad al balanceo; el FOV se abre con la velocidad.

## 20. Cable de telababa (entregado, SIN COMPILAR NI PROBAR)
- Habilidad `WEB_CABLE` (requisito: cadena). Aprender ya es con un clic. Árbol: cuelga de la lanza telababa.
- `entity/WebLineEntity` (choques, rebote, mob atado, 5 min), `manager/CableManager`, `client/web/CableClient` y `CableRender`.
- Coste 10% de vida (el último deja 1); se recupera al quitarlo. Al expirar NO se devuelve. Caída: el cable absorbe 8 bloques.

## 21. Cable de telababa v2 (entregado, SIN COMPILAR NI PROBAR)
- Andar hasta 40° de inclinación; más, se trepa (W/S, Salto suelta) con animación.
- Sin daño de caída salvo que el hundimiento llegue al suelo; el hundimiento depende de velocidad y altura, sincronizado con el jugador.
- Cable sobre cable (si cae el soporte cae la cadena), telababa enganchable a cables (de cerca, <4,5, el clic los recupera), disparo animado, se deshace al desaparecer.
- Mobs andan por los cables; mob atado cae con gravedad normal; el slime se queda en el cable al quitar el guante.

## 22. Cables v3 (entregado, SIN PROBAR)
- Trepar sin deriva; A/D giran; Salto se lanza de espaldas. Trampolín tras caída alta. Clic derecho en mob atado lo suelta.
- Se deshace si se rompe el bloque de apoyo (sin devolver vida). Curvatura según velocidad y altura, menor junto a los extremos.
- Mobs saltan cables de hasta 1 bloque, no se quedan en cables bajos; animales siguen su comida sobre el cable.

## 23. Cables v4 (entregado, SIN COMPILAR NI PROBAR)
- Quitar cables desde cualquier punto (6 bloques). Lazo: mob atado a la mano hasta el segundo Shift + clic.
- Varios cables forman barrera; cables altos cuentan como bloque para los caminos (`mixin/WalkNodeEvaluatorMixin`, `entity/WebPaths`).
- Mobs con objetivo se bajan del cable. Trampolín: Salto durante el rebote lanza cuando el cable vuelve a subir.
