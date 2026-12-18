# SLIME GOD — Fase 2 (hambre, afecto y pelota)

Mod para **Minecraft Java 1.21.1 · NeoForge 21.1.268**.

## Qué incluye
- Estructura modular del proyecto (carpetas separadas para cada sistema futuro).
- **El slime con tu modelo de Blockbench** (cúpula de 10 x 7 x 6 píxeles, ojos planos), con degradado cian → azul calculado según la altura real del cuerpo.
- **Enjambre de cubitos (Fase 1.8/1.9):** el cuerpo está hecho de 288 cubitos de 1 píxel, cada uno una pieza independiente que tiembla y gira un poco. **Todos** los cubitos se mueven, también los de la cara; los ojos van separados, por delante del cuerpo, para que ningún cubito los atraviese. Esto prepara la derrota (dispersión) y las transformaciones.
- Movimiento **deslizante** (sin saltos) con deformación del cuerpo, respiración en reposo y efecto gelatina en la punta.
- **Ojos que parpadean** y miran un poco hacia donde mira el slime.
- Es tuyo: queda vinculado a su dueño y se guarda con el mundo.
- Te sigue y, si te alejas mucho (12+ bloques), se **teletransporta** a ti como un lobo.
- Se puede **teñir** con cualquier colorante (clic derecho sobre él). Teñido conserva el degradado (oscuro arriba, claro abajo, del mismo color) y los brillos blancos.
- **Clic derecho con un cubo de agua** (lleno) sobre el slime: vuelve a su color base. El cubo no se gasta.
- **Slime-gorro (Fase 1.11):** Shift + clic derecho con la mano vacía sobre tu slime y se pone en tu cabeza como un gorro, anclado a ella (sigue la cabeza al nadar, volar con elytros o agacharte). En el inventario aparece un botón (esquina superior derecha, junto a "Crafting") para bajarlo.
- **Siempre disponible:** si te alejas muchísimo, el chunk del slime se descarga o cambias de dimensión (portales), el slime aparece junto a ti en menos de un segundo. Solo hay uno por jugador.
- **Al morir**, tu slime vuelve a su orbe; usa el Orbe para sacarlo de nuevo.
- **Cuidado (Fase 2):** el slime tiene **hambre** (se vacía en unos 60 minutos) y **afecto**. Come cualquier comida (clic derecho con la comida en la mano). Para subir el afecto se juega con él: fabrica la **Pelota del slime** (una bola de slime rodeada de 8 bloques de lana blanca), lánzala con clic derecho (o suéltala con Q) y el slime la busca y te la trae. La cara cambia según cómo esté.
- Ítem **provisional** para invocarlo: *Orbe de invocación* (pestaña creativa "SLIME GOD").

## Qué probar en el juego
1. Mundo creativo → coge el Orbe de invocación de la pestaña SLIME GOD → clic derecho: aparece tu slime. Si lo usas de nuevo, viene a tu lado.
2. Camina: debe seguirte deslizándose y aplastándose/alargándose un poco.
3. Quédate quieto: debe "respirar", mover la punta y parpadear de vez en cuando.
4. Aléjate rápido más de 12 bloques (o usa /tp): debe aparecer a tu lado.
5. Clic derecho sobre él con un colorante: cambia de color. Con un cubo de agua: vuelve al azul base.
6. Sal del mundo y vuelve a entrar: el slime y su color siguen ahí.

## Qué probar de la cabeza y la disponibilidad
1. Con la mano vacía, agáchate (Shift) y haz clic derecho sobre tu slime: debe ponerse en tu cabeza como un gorro.
2. Nada, vuela con elytros y agáchate: el slime debe seguir encima de la cabeza. Otro jugador debe verlo también.
3. Cruza un portal del Nether o del End con el gorro puesto: debe seguir en tu cabeza.
4. Abre el inventario (E): arriba a la derecha, junto a "Crafting", debe haber un botón; púlsalo y el slime baja a tu lado.
5. Con el slime en el suelo, aléjate muchísimo (o cambia de dimensión): debe aparecer a tu lado en un segundo aproximadamente.
6. Muere: el slime desaparece y al reaparecer te avisa de que está en su orbe. Usa el Orbe y vuelve a salir.

## Qué probar de la Fase 2
1. Fabrica la pelota (bola de slime en el centro, lana blanca alrededor) o cógela de la pestaña creativa SLIME GOD.
2. Lánzala con clic derecho: el slime debe ir a por ella, recogerla y dejártela a los pies. Verás corazones.
3. Dale de comer con clic derecho con cualquier comida: se la come y se pone contento (cara "^ ^"). Si no tiene hambre, te avisa.
4. Si juegas mucho, el afecto sube y la cara pasa a cariño (mejillas rosas).
5. Con mucha hambre (menos de 20 de 100) se queda sin energía: cara "– –", más lento y pasa de la pelota. En `PetNeeds.java` puedes acelerar el hambre para probarlo.

## Si el slime no aparece
El mod escribe en el registro del juego mensajes que empiezan por `[SLIME GOD]`. Está en `%appdata%\.minecraft\logs\latest.log` (ábrelo con el Bloc de notas y busca "SLIME GOD"). Si algo falla, copia esas líneas.

## Notas
- **Es inmune a todo el daño** (provisional). La derrota y regeneración llegan en la Fase 3. Solo `/kill` lo elimina.
- El botón de bajar solo está en el inventario de **supervivencia/aventura**, no en el creativo.
- Aún no tiene necesidades, habilidades ni interfaz. Esas fases tienen su paquete reservado.
- Si el slime está en un chunk descargado (muy lejos) y usas el orbe, podría crearse un segundo slime. El método definitivo de obtención lo resolverá.
- Un slime creado con versiones anteriores del mod conserva su color antiguo; si no quedó igual, invoca uno nuevo (`/kill` borra el viejo).

## Ajustar el enjambre
En `SlimeGodModel.java`, arriba: `JITTER` (cuánto tiembla cada cubito) y `SHIMMER` (cuánto gira). Ponlos a 0 para un cuerpo completamente fijo.

## Modificar el modelo o la textura
- `blockbench/slime.bbmodel`: tu modelo con la textura nueva ya incrustada.
- `tools/generar_texturas.py`: genera los atlas de color (`slime_god*.png`) y `SwarmData.java` (los datos de cada cubito) a partir de la geometría del modelo. No hace falta ejecutarlo para compilar.
- Si cambias el modelo en Blockbench, pásamelo y actualizo el código (`SlimeGodModel.java`) y las texturas.

## Estructura
```
com.slimegod
├─ SlimeGodMod            punto de entrada
├─ ModEvents              eventos comunes (atributos)
├─ registry/              registro de entidades, ítems y pestaña creativa
├─ entity/                SlimeGodEntity (+ appearance/: colores, expresiones)
├─ item/                  SummonOrbItem (provisional)
├─ client/                ClientSetup, model/, render/, animation/ (Fase 6), ui/ (Fase 4)
└─ pet/                   needs/ (Fase 2), regeneration/ (Fase 3), skills/ (Fase 5)
```

## Cómo compilar
**Sin instalar nada:** sube todo el contenido de esta carpeta a tu repositorio de GitHub (la carpeta `.github` ya la tienes). En **Actions** se compilará solo; descarga el artefacto `slimegod-jar`.
**En tu PC:** con JDK 21, `./gradlew build`. El `.jar` queda en `build/libs/`.
