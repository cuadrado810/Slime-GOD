# PROJECT_STATUS — SLIME GOD

Documento para continuar el desarrollo en una conversación nueva sin explicar todo desde cero.
Refleja el estado del proyecto en la versión **Fase 3 (derrota y regeneración)**.
Todo lo que aparece aquí ocurrió realmente en el desarrollo; lo que **no** se ha podido comprobar está marcado como tal.

---

## 0. Cómo usar este documento en una conversación nueva

Sube a la conversación nueva: **este archivo** y **`slimegod-fase3.zip`** (o el proyecto actual). Después di, por ejemplo:
"Estoy desarrollando el mod SLIME GOD. Lee PROJECT_STATUS.md: ahí está todo. Continuamos desde el siguiente paso."

Reglas de trabajo que el usuario pidió desde el principio (respétalas):
1. Desarrollo **por fases**, comprobando cada una antes de continuar. No crear todo de golpe.
2. Arquitectura **modular y ampliable**: sistemas separados (mascota, necesidades, personalidad, animaciones, habilidades, interfaz). Nada de un archivo enorme.
3. **No implementar mecánicas que el usuario no ha definido** y **no inventar detalles importantes sin consultarle antes**.
4. Explicar los pasos con claridad: el usuario **no tiene experiencia programando mods**.
5. Entregar los archivos **completos** e indicar dónde va cada uno.
6. Prioridad: estabilidad. Comprobar errores y compatibilidad entre sistemas.
7. Idioma de trabajo: **español**.

---

## 1. Datos del proyecto y del entorno

| Dato | Valor |
|---|---|
| Nombre | SLIME GOD (id del mod: `slimegod`, paquete `com.slimegod`) |
| Minecraft | Java **1.21.1** |
| Loader | **NeoForge 21.1.268** (plantilla oficial MDK 1.21.1 con ModDevGradle `2.0.150`) |
| Mappings | Mojang + Parchment `2024.11.17` |
| Gradle / Java | Gradle 9.2.1 (wrapper incluido) / JDK 21 |
| Versión del mod | `0.1.0` (`gradle.properties`) |
| Repositorio | `https://github.com/cuadrado810/Slime-GOD` |
| Sistema del usuario | **Windows** |
| Salida de la compilación | `slimegod-0.1.0.jar` (artefacto `slimegod-jar` de GitHub Actions) |

**Cómo se trabaja (importante):**
- Claude **no puede compilar ni ejecutar el juego** (el entorno de Claude no accede al servidor Maven de NeoForge). Solo puede comprobar sintaxis Java con `javac` sin dependencias y generar vistas previas aproximadas.
- El usuario **compila en GitHub Actions**: sube el contenido del ZIP al repositorio con la web de GitHub (Add file → Upload files → Commit changes), espera el ✅ en la pestaña Actions y descarga el artefacto `slimegod-jar`. Si sale ❌, pega el texto del error y se corrige.
- El usuario copia el `.jar` a la carpeta `mods` de Minecraft (Claude le indicó `%appdata%\.minecraft\mods`) y juega con el perfil de NeoForge.
- **Trampa conocida:** al subir archivos a GitHub, los archivos que una versión nueva **elimina no se borran solos** del repositorio. Hay que decirle al usuario cuáles borrar a mano (⋯ → Delete file). Esto ya causó un fallo de compilación (ver §6).
- La carpeta oculta `.github` no se subió con el arrastre en Windows; el usuario creó `.github/workflows/build.yml` a mano en la web de GitHub. Si se vuelve a subir el ZIP, ese archivo no hace falta reemplazarlo.
- Las imágenes/modelos los genera Claude **por código** (Python + Pillow). El usuario aporta modelos hechos en **Blockbench**.

---

## 2. Visión del mod (resumen del documento de concepto del usuario)

Mod de una **mascota slime** compañera del jugador, con personalidad, necesidades, animaciones y evolución. "El compañero definitivo de Minecraft".

- **Apariencia:** identidad propia (referencias: Slime Rancher y Rimuru Tempest). Movimiento **deslizante**, no rebotando; deformación del cuerpo al moverse. Animaciones variadas y naturales.
- **Mascota:** un solo slime por jugador, persistente y vinculado a su dueño. **Método de obtención definitivo: sin decidir.**
- **Interfaz:** Shift + clic derecho sobre el slime abre una GUI de gestión (características, evolución, árbol de habilidades).
- **Árbol de habilidades:** progresivo, con especializaciones: A) apoyo, B) ataque a distancia, C) cuerpo a cuerpo, D) movilidad, E) defensivo (ampliable). Debe poder añadirse habilidades sin tocar el código principal. Las especializaciones deben diferenciarse en comportamiento y, posiblemente, apariencia. El usuario quiere además que el slime pueda **transformarse en diferentes cosas** en la fase de habilidades.
- **Necesidades (sencillas, sin IA compleja ni memoria de eventos):** hambre, afecto, juego. Influyen en estadísticas, animaciones y comportamiento (contento → afectuoso y obediente; hambre → menos activo y obedece peor; poca atención → menos entusiasmado; contento → se acerca solo). **No debe ser una carga pesada** y **el slime nunca abandona al jugador**.
- **Inmortal pero no invulnerable:** con vida 0 se dispersa en fragmentos gelatinosos; el núcleo desaparece; inactivo durante un cooldown; el núcleo reaparece; los fragmentos vuelven hacia él (como bolitas metálicas hacia un imán) y se reagrupa. Nunca muere de forma definitiva.
- **Hoja de referencia visual** que aportó el usuario (`Hoja_de_referencia_del_slime_voxel.png`): slime de vóxeles azul con degradado, ojos rectangulares oscuros; expresiones: neutral, feliz (^ ^), cariño (mejillas rosas + corazones), dormido (– – con "zZ"), enfadado (> <), alerta ("!!"); animaciones: reposo, deslizamiento, comiendo, feliz, recibiendo daño, durmiendo; secuencia de derrota y resurrección con **cubitos**. El usuario dijo que no la tomáramos "a rajatabla" (tiene fallos).
- **Decisiones del usuario sobre el aspecto:** azul celeste por defecto; se puede teñir con un colorante; tamaño ≈ cabeza del jugador (luego aceptó que su modelo fuera algo más grande); si se aleja mucho, se teletransporta como un lobo.
- **Efecto de partículas (estilo mod Skin Deep):** el usuario quiere que el slime esté **siempre** hecho de fragmentos/cubitos, para que la transición a transformaciones futuras se vea mejor y para que el movimiento sea más "slime" y redondo. Claude lo implementa por su cuenta (no se ha visto ni copiado el código de Skin Deep).

---

## 3. Qué está implementado (Fase 3)

| Funcionalidad | Estado |
|---|---|
| Entidad `slime_god` propia, tipo `TamableAnimal`, dueño guardado en NBT | Implementado |
| Ítem provisional "Orbe de invocación" (pestaña creativa "SLIME GOD") | Implementado |
| Sigue al dueño y se **teletransporta** si se aleja mucho (`FollowOwnerGoal`, igual que un lobo; el umbral en Minecraft es de unos 12 bloques, dato de memoria no verificado) | Implementado |
| Movimiento deslizante (sin saltos; sube escalones de 1 bloque) | Implementado |
| Tamaño/hitbox 0,62 × 0,44 bloques (modelo de 10 × 7 × 6 píxeles) | Implementado |
| Modelo del usuario (Blockbench) como **enjambre de 288 cubitos** de 1 píxel; **todos** tiemblan y giran, también los de la cara frontal y la base (la base solo sube al temblar, para no hundirse en el suelo) | Implementado (**no probado en el juego**, ver §5) |
| Animación procedural: respiración, aplastarse/alargarse al avanzar, ondulación, inclinación de la parte alta, temblor y giro por cubito | Implementado |
| Ojos planos separados, colocados **por delante del cuerpo** (`EYE_Z = -3,55`) para que los cubitos no los atraviesen: **parpadeo** (~cada 5 s) y mirada leve hacia donde mira el slime | Implementado |
| Degradado de color calculado por altura real (cian abajo → azul violáceo arriba) + brillos blancos arriba a la izquierda | Implementado |
| **Teñido** con colorantes (clic derecho del dueño): conserva degradado (oscuro arriba, claro abajo, mismo color) y brillos | Implementado |
| **Cubo de agua** (clic derecho del dueño) devuelve al color base; el cubo no se gasta | Implementado |
| Persistencia del color y del dueño al salir/entrar del mundo | Implementado |
| **Slime-gorro:** Shift + clic derecho con la mano vacía (mano principal) del dueño sobre su slime lo convierte en un **gorro anclado a la cabeza** (se dibuja pegado al hueso de la cabeza del modelo del jugador, como un casco; ya **no es una entidad**: se guarda como dato). Sigue la cabeza al nadar, volar con elytros y agacharse | Implementado (**no probado**; sustituye al sistema de "pasajero" de la 1.10, que el usuario probó y falló al nadar/elytros/portales) |
| Como gorro no existe en el mundo, así que no se puede golpear/tocar, no se ahoga con bloques, no se desmonta en portales y no impide colocar bloques (requisitos del usuario) | Implementado por diseño (**no probado**) |
| **Botón en el inventario** (esquina superior derecha, junto a "Crafting", solo visible con el slime-gorro puesto) que lo baja; envía un mensaje de red al servidor | Implementado (**no probado**; solo inventario de supervivencia) |
| **Un slime por jugador, siempre disponible:** el registro del slime de cada jugador está en datos del mundo (`SlimeGodSavedData`) con una copia (snapshot) de su estado. Cada segundo, si el slime no está cargado (chunk descargado, lejos) o está en **otra dimensión**, se vuelve a crear junto al jugador; el antiguo, si reaparece, se autodestruye (duplicados eliminados) | Implementado (**no probado**) |
| **Al morir el jugador, el slime vuelve a su orbe** (se guarda en los datos, esté donde esté, también en otra dimensión); se invoca de nuevo con el Orbe | Implementado (**no probado**) |
| **Necesidades (Fase 2):** HAMBRE y AFECTO (0 a 100). Hambre: baja de 100 a 0 en **60 min** de juego (decisión del usuario). Afecto: baja de 100 a 0 en 90 min (**provisional**). Solo pasa el tiempo mientras el slime está en el mundo (no en el gorro ni en el orbe). Se guardan en el NBT del slime (y por tanto en su snapshot) | Implementado (**confirmado por el usuario**) |
| **Comer:** clic derecho del dueño con **cualquier comida** (cualquier ítem con componente `FOOD`): sube el hambre `nutrición × 5` puntos (**provisional**) y el afecto +5; no come si está lleno (≥ 95) y avisa | Implementado (**confirmado por el usuario**) |
| **Pelota:** ítem nuevo `play_ball` (receta: **bola de slime rodeada de 8 bloques de lana blanca**, decisión del usuario). Clic derecho la lanza (como una bola de nieve, sin daño); al caer, o al soltarla con Q, el slime va a buscarla, la recoge, **te la trae** y la deja a tus pies. Eso sube el afecto **+25** (**provisional**; más que comer, como pidió el usuario) | Implementado (**confirmado por el usuario**) |
| **Expresiones activadas:** hambre ≤ 20 → cara "dormido/sin energía" (– –); afecto ≥ 90 → cariño (mejillas rosas); afecto ≥ 60 → feliz (^ ^); si no, neutral; reacciones temporales: feliz al comer (3 s), cariño al traer la pelota (5 s). El enfadado (> <) está dibujado pero **no se usa**. La **asignación de caras a estados es provisional** (no la decidió el usuario) | Implementado (**confirmado por el usuario**) |
| **Efectos del hambre (provisionales):** con hambre ≤ 20 se mueve más despacio (velocidad 0,30 → 0,21; sin nada de hambre 0,15) y **pasa de la pelota**. Nunca abandona ni muere de hambre | Implementado (**confirmado por el usuario**) |
| **Derrota y regeneración (Fase 3):** el slime ya **no es inmune**: cualquier daño normal lo derrota **excepto ahogamiento** (decisión del usuario). Al llegar a 0 de vida no muere: recupera la vida y queda **inactivo** (`setNoAi`). **Animación (referencia `explocion_desde_dentro.jpeg`, ajustada tras ver los vídeos del usuario):** el slime **explota desde dentro**: los 288 cubitos salen despedidos y **caen con gravedad** (física: velocidad inicial hacia arriba `VY0`, `GRAVITY` 0,7 px/tick²) hasta el **suelo que tienen debajo**, también en terreno irregular (solo cliente, clase `SwarmSim`: un rayo hacia abajo por cubito, en **altura real del mundo** —no relativa al slime, para no quedar bajo tierra si moría en el aire—, usando la forma **visible** del bloque —una valla mide 1 aunque su hitbox sea 1,5—, y revisándolo poco a poco por si se rompe el bloque de debajo: entonces el cubito cae con gravedad), y **se quedan allí quietos, sin "respirar"**; el **núcleo** (cubo **morado** 2 x 2 x 2) aparece en el centro y queda **flotando y moviéndose un poco**. **Sin sombra** mientras está derrotado. Explosión ~0,5–1 s y reagrupamiento 25 ticks (el usuario pidió que fueran **más rápidos**). A los **2 minutos** (decisión del usuario) los cubitos vuelven al núcleo en remolino y el núcleo se funde. **Reagrupamiento (a petición del usuario): cada cubito va en línea recta desde donde está hasta el slime, sin girar ni dar arcos, y sin atravesar bloques** (si algo se interpone se desliza por él, `SwarmSim.stepRegroup`). Mientras está derrotado el slime no gira ni se desliza (`frozenYaw`). **El slime derrotado NO se teletransporta al jugador** (decisión final del usuario, tras probar ambas): se queda donde cae; `SlimeManager.maintain` no lo recrea mientras se recupera (la cuenta usa hora absoluta, así que al volver el jugador ya puede estar recuperado). **Clic derecho sobre el núcleo dice cuántos segundos faltan**; el **Orbe no sirve para saltarse la espera** (también avisa). Cuenta con hora de juego absoluta (`DefeatStart`). Solo `/kill` lo mata de verdad. Las necesidades se pausan | Implementado (**ajustado, sin volver a probar**) |
| **Comandos de operador** (nivel 2; todos llevan el jugador al que afectan, que debe estar conectado, para poder usarlos con el slime de otros): `/slimegod revivir <jugador>` (salta la espera: empieza ya el reagrupamiento; si el slime está guardado en el orbe, en otra dimensión o descargado, se recrea junto al jugador ya reagrupándose), `/slimegod hambre <jugador> <0-100>` y `/slimegod afecto <jugador> <0-100>` (ponen esa necesidad a ese porcentaje) | Implementado (**no probado**) |
| Si cae al vacío, vuelve junto a su dueño | Implementado |
| Sin sonido de pasos (se desliza); sonidos de slime pequeño al recibir daño/morir | Implementado |
| Traducciones: `en_us` y `es_es` (+ copias `es_mx`, `es_ar`, `es_cl`, `es_uy`, `es_ve`) | Implementado |
| Enum `SlimeExpression` (NEUTRAL, HAPPY, LOVE, SLEEPING, ANGRY) y `getExpression()` | **Solo el esqueleto**: siempre devuelve NEUTRAL, no se muestra ninguna otra cara |

---

## 4. Archivos y clases

Raíz del repositorio:

| Archivo | Para qué sirve |
|---|---|
| `build.gradle`, `settings.gradle`, `gradle.properties`, `gradlew`, `gradlew.bat`, `gradle/wrapper/*` | Configuración de Gradle (de la plantilla MDK oficial; solo se editó `gradle.properties`: id, nombre, versión, grupo). |
| `.github/workflows/build.yml` | Workflow "Compilar mod": Java 21, `./gradlew build`, sube `build/libs/*.jar` como artefacto `slimegod-jar`. |
| `src/main/templates/META-INF/neoforge.mods.toml` | Metadatos del mod (plantilla con variables de `gradle.properties`). |
| `README.md` | Resumen y lista de pruebas para el usuario. |
| `PROJECT_STATUS.md` | Este documento. |
| `blockbench/slime.bbmodel` | Modelo del usuario (con la textura incrustada actualizada por el script). |
| `tools/generar_texturas.py` | Genera los atlas de color y `SwarmData.java`. Requiere Pillow. **No se ejecuta al compilar**; hay que ejecutarlo y subir el resultado si cambia el modelo. |

Código Java (`src/main/java/com/slimegod/`):

| Clase | Función |
|---|---|
| `SlimeGodMod` | Punto de entrada `@Mod`; registra entidades, ítems y pestaña; `id(path)` crea `ResourceLocation`. |
| `ModEvents` | Evento común: registra los atributos de la entidad (`EntityAttributeCreationEvent`). |
| `registry/ModEntities` | Registra `slime_god` (`MobCategory.CREATURE`, tamaño 0,62 × 0,44, seguimiento de cliente 10). |
| `registry/ModItems` | Registra `summon_orb` (apila 1, rareza RARE). |
| `registry/ModCreativeTabs` | Pestaña creativa "SLIME GOD" (icono: el orbe). |
| `entity/SlimeGodEntity` | La mascota: IA, datos sincronizados (color), guardado NBT, interacción (tintes, cubo de agua), protección provisional, `findOwnedSlime(...)`. |
| `entity/appearance/PetColors` | Color por defecto (`0x4FB9F7` = "sin teñir"), tabla DyeColor → RGB, `isDefault()` (trata también el color antiguo `0x5BC8F5` como sin teñir). |
| `entity/appearance/SlimeExpression` | Enum de expresiones (aún sin uso real). |
| `item/SummonOrbItem` | Orbe provisional: crea el slime del jugador o trae el existente a su lado. |
| `client/ClientSetup` | Registra capa de modelo y renderizador (solo cliente). |
| `client/model/SlimeGodModel` | Modelo/animación: 288 `ModelPart` (uno por cubito) + 2 ojos. Lee `SwarmData`. Constantes `JITTER`, `SHIMMER` y `EYE_Z` ajustables. |
| `client/model/SwarmData` | **GENERADO** por el script: una línea por cubito `"x y z quieto fase rotX rotY rotZ"` (la marca `quieto` vale 0 en todos). No editar a mano. |
| `client/render/SlimeGodRenderer` | Renderizador (`MobRenderer`); elige textura en color (sin teñir) o gris (teñido); añade la capa de brillos. |
| `pet/needs/PetNeeds` | Hambre y afecto: valores, paso del tiempo, `feed()`, `play()`, guardado NBT. **Todas las constantes ajustables están arriba** (las marcadas PROVISIONAL no las decidió el usuario). |
| `pet/play/FetchBallGoal` | IA del juego: busca una pelota en el suelo (radio 16), va, la recoge, vuelve con el dueño y se la entrega (`deliverBall`). Se rinde a los 25 s. Ignora la última pelota que dejó él mismo hasta que alguien la recoja. |
| `entity/PlayBallEntity` | La pelota volando (`ThrowableItemProjectile`); al chocar se convierte en ítem en el suelo. |
| `item/PlayBallItem` | Ítem `play_ball`: lo lanza al usar y consume 1. |
| `client/PerchButtonHandler` | Añade el botón (ImageButton 11 x 10 en x=158, y=6 del inventario) al `InventoryScreen`; lo muestra solo si `ClientHatState` dice que el jugador lleva el slime-gorro; envía `DismountSlimePayload`; limpia `ClientHatState` al salir del mundo. |
| `client/ClientHatState` | Contenedor (sin clases gráficas) de qué jugadores llevan el slime-gorro y de qué color, según avisa el servidor. |
| `client/render/SlimeHatLayer` | Capa de render del **jugador**: dibuja el slime anclado a `PlayerModel.head` (escala `HAT_SCALE` 0,8; separación `HAT_LIFT`). Se añade a los modelos de jugador en `ClientSetup.addPlayerLayers`. |
| `manager/SlimeGodSavedData` | Datos del mundo (`data/slimegod_slimes.dat`): por jugador, modo (`WORLD` entidad en el mundo / `HAT` gorro / `STORED` en el orbe), UUID de la entidad activa y snapshot NBT del slime. |
| `manager/SlimeManager` | Lógica central: `summonFromOrb`, `putOnHead`, `takeOffHead`, `returnToOrb` (muerte), `maintain` (re-crear junto al jugador), `verify` (duplicados y snapshot), `syncHat`. |
| `manager/SlimeEvents` | Eventos del servidor: tick de jugador (cada segundo), muerte, reaparición (mensaje), inicio de sesión y `StartTracking` (envían el estado del gorro). |
| `network/HatSyncPayload` | Mensaje servidor → clientes: "este jugador lleva/ya no lleva el slime-gorro, de este color". |
| `network/DismountSlimePayload` | Mensaje cliente → servidor "bájame el slime" (llama a `SlimeManager.takeOffHead`). |
| `network/ModNetwork` | Registra los dos mensajes (`RegisterPayloadHandlersEvent`, versión de protocolo "2"). |
| `client/render/SlimeGodHighlightLayer` | Capa que dibuja los brillos blancos sin tinte encima del slime teñido. |
| `pet/regeneration/Regeneration` | Constantes de tiempo de la derrota (`BURST_TICKS` 18, `COOLDOWN_TICKS` 2400, `REGROUP_TICKS` 40) y `remainingTicks(snapshot, gameTime)`. La animación está en `SlimeGodModel` (parámetro `defeatElapsed`, `scatterFactor`, nube de dispersión `SCX/SCZ/FLIGHT/PEAK/TUMX/TUMZ/SPIN`, parte `core`); la lógica en `SlimeGodEntity` (`die`, `startDefeat`, `updateDefeatState`, dato sincronizado `DATA_DEFEAT_START`). |
| `command/SlimeCommands` | Registra `/slimegod revivir|hambre|afecto` (`RegisterCommandsEvent`, `hasPermission(2)`); la lógica está en `SlimeManager.revive` y `SlimeManager.setNeed`. |
| `client/model/SwarmSim` | Solo cliente: estado de los cubitos del slime derrotado (suelo bajo cada cubito en altura real del mundo con la forma visible del bloque y la altura exacta donde cae el rayo —escaleras—, caída si se rompe el suelo, y reagrupamiento en línea recta sin atravesar bloques). |
| `client/animation`, `client/ui`, `pet/skills` | **Solo `package-info.java`**: carpetas reservadas para las fases futuras. Sin lógica. |

Recursos (`src/main/resources/assets/slimegod/`):
- `textures/entity/slime_god.png` — atlas de color (128 × 76).
- `textures/entity/slime_god_dyed.png` — atlas gris con degradado (se multiplica por el tinte).
- `textures/entity/slime_god_highlight.png` — atlas solo de brillos (blanco con alfa).
- `textures/item/summon_orb.png`, `models/item/summon_orb.json` — ítem.
- `textures/gui/sprites/perch_dismount.png` y `perch_dismount_highlighted.png` — icono del botón (11 x 10).
- `lang/*.json` — traducciones.

---

## 5. Qué funciona y qué se ha comprobado de verdad

**Confirmado por el usuario en el juego** (con capturas o con su informe):
- Compila en GitHub Actions y el mod carga (versiones 1.x anteriores).
- El slime aparece con el orbe, **camina sin saltar**, **se teletransporta** al alejarse y **cambia de color** con colorantes (informe sobre la Fase 1).
- Con el modelo de Blockbench (Fase 1.6): se ve el degradado y el slime en el juego (capturas). El brillo se aprecia a la **izquierda** de la cima en la captura, como se pretendía (el usuario no lo comentó expresamente).
- **Fase 2 (hambre, afecto, comida, pelota, caras) confirmada por el usuario:** "todo está funcionando como debería". No objetó a los valores provisionales.
- **Enjambre (Fase 1.9) confirmado por el usuario:** "todo se ve bien" (sin detallar; envió una captura del inventario, no del slime).
- **Fase 1.7 confirmada por el usuario:** la capa de brillos y el cubo de agua funcionan bien (el degradado al teñir lo dio por bueno, "perfecto"). No se vieron capturas de esta versión.

**NO comprobado:**
- **Fase 1.10 (slime como pasajero en la cabeza), probada por el usuario:** subir a la cabeza funcionó, pero se veía mal al **nadar y volar con elytros** (el slime no quedaba en la cabeza) y **se desmontaba al cruzar portales** del Nether/End. Por eso se rehizo en la 1.11.
- **Fase 1.11 probada por el usuario:** compila (tras corregir el import de `PlayerSkin`) y dijo "todo está bien hecho" **salvo un fallo**: al **teletransportarse muy lejos en el Overworld** (con `/tp`), el slime **no aparece a su lado**, ni solo ni usando el Orbe (el Orbe muestra el mensaje y las partículas/sonido, pero no aparece ningún slime). Causa **no confirmada**; hipótesis: se recreaba sin comprobar que el juego aceptara la entidad, justo tras el `/tp` (chunk del jugador aún sin cargar), o el slime antiguo quedaba cargado pero sin actualizarse (chunk de spawn) y nunca se consideraba perdido.
- **Fase 1.12 (corrección del fallo anterior): CONFIRMADA por el usuario ("se arregló"):** el slime ya aparece a su lado tras teletransportarse lejos. Contenido de la corrección: `SlimeManager` rehecho: solo recrea el slime si el terreno del jugador está cargado; considera "atascado" un slime a más de 64 bloques; el Orbe solo lo "mueve" si está a menos de 32 bloques (si no, lo recrea); el slime nuevo solo cuenta si `addFreshEntity` lo acepta (si no, reintenta con uno nuevo sin copia, conservando el color); aparece 1,5 bloques delante del jugador en un sitio libre; el antiguo solo se elimina si el nuevo apareció; espera 5 s entre recreaciones; y todo deja mensajes `[SLIME GOD]` en `logs/latest.log`. (Si volviera a fallar, pedir al usuario las líneas `[SLIME GOD]` de `%appdata%\.minecraft\logs\latest.log`.)
- Rendimiento con varios slimes (cada slime dibuja 288 piezas + 2 ojos; no medido).
- Comportamiento en servidor multijugador.
- Cruce de dimensiones y chunks descargados (ver §6).

---

## 6. Errores conocidos y limitaciones

000. **Fase 3 sin probar (nada compilado ni visto en el juego).** Puntos de riesgo: `die(DamageSource)` sobrescrito sin llamar a `super` (se asume que `hurt` lo llama tras dejar la vida a 0 y que al restaurar la vida no vuelve a morir); `Mob.setNoAi` para dejarlo inactivo (se asume que sigue cayendo por gravedad); la animación de dispersión/remolino y el núcleo están calculados, no vistos (posiblemente haya que ajustar radios, velocidad o el tamaño del núcleo); en el atlas el bloque 2 es el núcleo y los cubitos empiezan en el 3 (si algo sale con colores cambiados, es esto); el cliente calcula el tiempo con `Level.getGameTime()` (puede desfasarse unos ticks del servidor); `getBoundingBoxForCulling` inflado para que la nube no desaparezca al borde de la pantalla; si un slime derrotado está descargado o lejos, `SlimeManager.maintain` lo recrea junto al jugador conservando el tiempo que le queda.
00. **Fase 2: probada y confirmada por el usuario.** (Puntos que se vigilaron: nombres de API (`DataComponents.FOOD`, `ThrowableItemProjectile`, `ItemStack.consume`, `getCraftingRemainingItem`, receta en `data/slimegod/recipe/`); caras hechas con **píxeles sueltos de 1 x 1** colocados delante de la cara (posiciones calculadas, no vistas); el slime pasa de la pelota si le hace falta pelota cerca y está en el límite de 16 bloques; si se rinde con la pelota, la suelta donde esté; la pelota que lleva el slime **no se dibuja** (solo desaparece del suelo y reaparece al entregarla); el slime **no come ítems del suelo**, solo de la mano; no hay GUI para ver hambre/afecto (Fase 4).)
0. **Fase 1.11/1.12 (confirmada por el usuario salvo lo marcado).** Puntos de riesgo que se listaron entonces:
   - `renderer.addLayer(...)` sobre `PlayerRenderer` desde el evento `AddLayers` (se asume público por un access transformer de NeoForge) y `event.getSkins()/getSkin(...)`.
   - Posición del gorro (`HAT_SCALE`, `HAT_LIFT`, y la traslación de 1,5 bloques que sitúa el suelo del slime sobre la coronilla): calculada, no vista; puede quedar torcida o hundida.
   - `SavedData.Factory` con `DataFixTypes` a `null`, `EntityType.create(CompoundTag, Level)` para restaurar el slime desde su copia, y `PacketDistributor.sendToPlayersTrackingEntityAndSelf`.
   - **Re-crear el slime** puede dejar, durante un instante, dos slimes (el antiguo se elimina al verificarse, ~1 s). Si el slime se descarga justo con cambios no guardados, vuelve con el estado de la última copia (se refresca cada ~5 s).
   - Un slime en un chunk **descargado** no se elimina al re-crear otro: se elimina cuando ese chunk se vuelva a cargar. Slimes de versiones anteriores se "adoptan" automáticamente como el slime del dueño.
   - Al **morir**, el slime se guarda en el orbe; no se devuelve el Orbe al jugador (si lo pierde necesita otro; el método definitivo de obtención sigue sin decidir).
   - La posición del botón (x=158, y=6, 11 x 10) se calculó a partir de una captura con un cuadro rojo del usuario; el botón no existe en el inventario **creativo**.
   - En primera persona el gorro no se ve (el modelo del jugador no se dibuja).
1. **Enjambre.** (Confirmado por el usuario como "se ve bien"; quedan sin medir el rendimiento con varios slimes.) Posibles problemas: error de compilación, cubitos mal colocados/colores mal asignados (si el orden de bloques del atlas no coincide), huecos visibles, temblor excesivo o demasiado leve. Los ojos flotan 0,55 px por delante del cuerpo (visible de perfil) a cambio de que ningún cubito los atraviese; una simulación del movimiento real indicó que el cubito que más se adelanta llega a z ≈ -3,25 en reposo y z ≈ -3,40 a toda velocidad.
2. **Un slime por jugador no está garantizado:** `SummonOrbItem` busca el slime solo entre entidades **cargadas**. Si el slime está en un chunk descargado, el orbe crea otro. Pendiente hasta definir el método de obtención definitivo.
3. **No sigue entre dimensiones:** si el dueño cambia de dimensión, el slime se queda. El orbe avisa "está en otra dimensión". Comportamiento no decidido por el usuario.
4. **Inmunidad total provisional** (ver §7): no es el comportamiento final. `/kill` lo elimina y entonces el orbe crea uno nuevo.
5. **Teñido sin cambio de matiz:** sin teñir el degradado cambia de tono (cian → azul violáceo); teñido solo varía la luminosidad del mismo color. Es una limitación de multiplicar una textura gris por un color.
6. **Mipmaps:** el atlas usa bloques de color de 8 × 4 píxeles; a gran distancia el mipmapping de Minecraft podría mezclar colores vecinos. No se ha observado ni descartado.
7. **Sin semitransparencia:** el slime es opaco (en versiones antiguas era translúcido; se abandonó al usar el modelo del usuario).
8. **El efecto de enjambre no tiene LOD:** se dibuja completo a cualquier distancia.
9b. **Incidente ya resuelto (Fase 1.11):** la primera compilación falló solo por un `import` equivocado en `ClientSetup.java` (`PlayerSkin` está en `net.minecraft.client.resources`, no en `world.entity.player`); corregido.
9. **Incidente ya resuelto:** la versión 1.6 falló al compilar porque en el repositorio quedó el archivo viejo `SlimeGodFaceLayer.java` (de la 1.5). El usuario lo borró a mano. Recordar siempre avisar qué archivos borrar.
10. **Las Fases 1.8 y 1.9 no eliminan ningún archivo** respecto a la 1.7 (solo reemplazan las tres texturas de `textures/entity/`, el código del modelo y `SwarmData.java`, y añaden este último en la 1.8).

---

## 7. Decisiones técnicas tomadas

- **Base de entidad:** `TamableAnimal` (dueño, teletransporte y seguimiento ya resueltos), `MobCategory.CREATURE`, `setPersistenceRequired()`, sin reproducción (`getBreedOffspring` devuelve `null`, `isFood` devuelve `false` hasta la Fase 2).
- **IA actual:** `FloatGoal`, `FollowOwnerGoal(1.3, 5, 2)`, `WaterAvoidingRandomStrollGoal(0.6)`, `LookAtPlayerGoal`, `RandomLookAroundGoal`. Atributos: vida 20, velocidad 0,3, `FOLLOW_RANGE` 32, `STEP_HEIGHT` 1,0.
- **Inmunidad provisional:** `isInvulnerableTo` devuelve `true` salvo `DamageTypes.GENERIC_KILL`, hasta implementar la derrota/regeneración (Fase 3).
- **Obtención provisional:** `SummonOrbItem` (no se consume). **El método definitivo está sin decidir; consultar al usuario.**
- **Registro:** `DeferredRegister` de NeoForge; eventos con `@EventBusSubscriber` sin indicar bus (la versión detecta el bus sola).
- **Modelo del usuario:** cúpula escalonada de 10 × 7 × 6 px, 11 cubos + 2 ojos planos de 1 × 2 px a `z = -3,1`. Coordenadas de Blockbench con y hacia arriba; en Java se invierte la Y y el modelo se ancla al suelo (`PartPose.offset(0, 24, 0)`).
- **Enjambre:** una celda de 1 px = un cubito = un `ModelPart` (288). Cada cubito usa un **bloque de color uniforme de 8 × 4 px** de un atlas (16 bloques por fila; el cubito `i` usa el bloque `i + 1`; el bloque 0 son los ojos). **Todos** los cubitos tiemblan (`JITTER`) y giran (`SHIMMER`) con una fase propia (decisión del usuario: no quiere zonas quietas). Por eso los ojos van separados y por delante (`EYE_Z`), que era justo la razón por la que el usuario los modeló aparte. La marca "quieto" de `SwarmData` se conserva pero vale 0.
- **Tres atlas** con la misma disposición: color (sin teñir, con brillos), gris (para teñir, degradado 1,0 → 0,5 de abajo arriba) y brillos (blanco con alfa).
- **Teñido:** textura gris × color del tinte aclarado un 22 % (`lighten`), más capa de brillos blancos sin tinte (`SlimeGodHighlightLayer`, `RenderType.entityTranslucent`, misma geometría). El "sin teñir" es un valor centinela (`PetColors.DEFAULT_COLOR`); el cubo de agua lo restaura.
- **Slime-gorro (1.11):** el slime en la cabeza **no es una entidad**. `putOnHead` guarda su NBT (snapshot) en `SlimeGodSavedData` (modo `HAT`), elimina la entidad y avisa a los clientes con `HatSyncPayload`; `takeOffHead` lo vuelve a crear junto al jugador. El render es una `RenderLayer` del jugador anclada a `PlayerModel.head` (como un casco), por lo que sigue nadar/elytros/agacharse y no le afectan portales ni bloques. Se descartó el diseño de la 1.10 (entidad pasajero del jugador).
- **Siempre disponible y entre dimensiones:** en lugar de mantener el chunk cargado (el usuario pidió que no), `SlimeManager.maintain` (cada segundo por jugador) re-crea el slime junto al jugador desde su snapshot si no está cargado o está en otra dimensión; cada slime comprueba (`verify`) que sea el activo de su dueño y, si no, se elimina. Cada 5 s se refresca el snapshot.
- **Muerte:** `LivingDeathEvent` → `returnToOrb`: modo `STORED`, la entidad se elimina; el Orbe lo saca de nuevo. Mensaje al reaparecer.
- **Modelo:** `SlimeGodModel.animate(...)` no necesita una entidad (lo usa el gorro con `still = true`: no se desliza).
- **Botón del inventario:** `ScreenEvent.Init.Post` + `ScreenEvent.Render.Pre` sobre `InventoryScreen`; se recoloca cada fotograma (el libro de recetas desplaza el inventario) y la visibilidad depende de `ClientHatState`. La bajada pasa por un mensaje de red; el servidor actúa solo sobre el slime del jugador que lo envía.
- **Conflicto de controles a resolver en la Fase 4:** el documento de concepto decía que **Shift + clic derecho** abriría la interfaz de gestión; ahora Shift + clic derecho con la mano vacía sube el slime a la cabeza. Hay que decidir con el usuario otro gesto para la GUI.
- **Parpadeo:** se escala en Y los dos ojos a 0,12 durante 4 de cada 100 ticks, desfasado con `entity.getId()`.
- **Generación de texturas por código:** `tools/generar_texturas.py` contiene la tabla de cubos del modelo (`BODY`) y crea texturas y `SwarmData.java` de forma determinista (semillas fijas). Si el modelo de Blockbench cambia, hay que actualizar esa tabla.
- **APIs de 1.21.1 que se usan y compilaron correctamente** (por el historial de compilaciones): `renderToBuffer(..., int color)`, `RenderLayer.render(...)`, `RenderType.entityTranslucent/entityTranslucentCull`, `PartPose.offsetAndRotation`, `ModelPart` con `x/y/z/xRot/yRot/zRot/xScale/yScale/zScale` públicos, `InteractionResult.sidedSuccess`, `DeferredRegister.Items`.

---

## 8. Pendiente (no implementado)

Por fases, según el plan acordado con el usuario:

- **Fase 1.9 (actual):** que el usuario compile y pruebe el enjambre; ajustar `JITTER`/`SHIMMER`/`EYE_Z` y arreglar lo que salga.
- **Hombros:** a futuro, un botón para elegir cabeza / hombro derecho / hombro izquierdo (el usuario lo pidió explícitamente "más a futuro"; de momento solo cabeza).
- **Fase 2 — Necesidades y afecto (HECHA, sin probar):** ver §3. **Aún sin implementar de la visión original:** que el slime "obedezca peor" con hambre/poco afecto (no hay órdenes todavía), que se acerque espontáneamente a su dueño cuando está contento, y las animaciones propias de comer/jugar (Fase 6); el símbolo flotante ("zZ", corazones) no existe aún. **Decisiones de diseño aún abiertas:** si el hambre/afecto deben avanzar también en el gorro o guardado, qué comidas dan más o menos, el ritmo real del afecto, y el mapa expresión-estado.
- **Fase 3 — Derrota y regeneración (HECHA, sin probar):** ver §3. Valores provisionales: vida máxima 20, duración del reagrupamiento 40 ticks, mensaje al ser derrotado. **Visión futura del usuario:** el Orbe es provisional; en el futuro será el **núcleo del slime** (se podrá **perder**) y habrá un **silbato** para llamarlo, etc. (sin diseñar).
- **Fase 4 — Interfaz:** pantalla de gestión con Shift + clic derecho.
- **Fase 5 — Árbol de habilidades y especializaciones:** sistema base ampliable y una rama cada vez; **transformaciones** del slime.
- **Fase 6 — Animaciones extra y pulido:** alegría, comer, jugar, daño, etc.
- **Sin decidir, hay que consultar al usuario:** método de obtención definitivo del slime; comportamiento entre dimensiones; qué comidas acepta; cómo se acaricia y a qué se juega; qué ritmo tienen las necesidades; qué hace cada especialización.
- **Otros pendientes técnicos:** garantizar un slime por jugador con datos guardados en el mundo (`SavedData`); LOD/rendimiento del enjambre si hace falta; sonidos propios; posible semitransparencia; ítem/receta definitivos; sistema para añadir habilidades sin tocar el código principal.

---

## 9. Siguiente paso recomendado

1. **Validar la Fase 3** con el usuario: derrotar al slime (p. ej. dejarlo caer en lava, o con un arma) y ver la dispersión, el estado inactivo, que no se pueda tocar, el aviso, que el Orbe diga cuánto falta, y a los 2 minutos la reaparición del núcleo y el reagrupamiento; que **no** sea derrotable por ahogamiento; que la recuperación continúe si se aleja o cambia de dimensión; y que el gorro, la pelota y la comida sigan funcionando. Para no esperar 2 minutos al probar, se puede bajar `COOLDOWN_TICKS` en `Regeneration`. Si sale un error de compilación, pedir el texto del paso "Compilar".
2. **Fase 4 — Interfaz** (pantalla de gestión del slime): hay que decidir antes el gesto que la abre (Shift + clic derecho con mano vacía ya es el gorro) y qué muestra (hambre, afecto, estado).
3. Después: **Fase 5** (habilidades, especializaciones y transformaciones), **Fase 6** (animaciones extra), botón para elegir cabeza / hombro derecho / hombro izquierdo, y la visión del orbe como núcleo y el silbato.

## 10. Nota de uso del usuario
**Entrega de archivos:** el usuario prefiere recibir **solo un ZIP con los archivos nuevos o cambiados** (no el proyecto entero ni documentos aparte); incluir en él `PROJECT_STATUS.md` si cambia. El proyecto completo lo saca él mismo de GitHub (**Code → Download ZIP**) cuando necesita empezar una conversación nueva.

El usuario tiene el **plan gratis de Claude** y se le gasta el uso rápido. En conversaciones nuevas: respuestas breves, sin vistas previas ni documentos extra que no pida, y entregar **solo los archivos nuevos o modificados** (no todo el ZIP) cuando el cambio sea pequeño. Abrir una conversación nueva por fase (con este documento) en vez de alargar una sola.
