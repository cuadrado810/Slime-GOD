# SLIME GOD — Fase 1.5 (base del proyecto + nuevo aspecto)

Mod para **Minecraft Java 1.21.1 · NeoForge 21.1.268**.

## Qué incluye esta fase
- Estructura modular del proyecto (carpetas separadas para cada sistema futuro).
- El slime como entidad propia: ~0.5 bloques (tamaño de la cabeza del jugador), azul celeste.
- **Aspecto (Fase 1.5):** cúpula de vóxeles finos con degradado (más claro abajo), brillos blancos y ojos oscuros rectangulares, basado en la hoja de referencia.
- **Sistema de caras:** cinco expresiones ya dibujadas (neutral, feliz, cariño, dormido, enfadado). Todavía solo se usa la neutral, con **parpadeo**. Las demás se activarán en la Fase 2.
- Movimiento **deslizante** (sin rebotes) con deformación del cuerpo, respiración en reposo y efecto gelatina.
- Es tuyo: queda vinculado a su dueño y se guarda con el mundo.
- Te sigue y, si te alejas mucho (12+ bloques), se **teletransporta** a ti como un lobo.
- Se puede **teñir** con cualquier tinte (dye) haciendo clic derecho sobre él.
- Ítem **provisional** para invocarlo: *Orbe de invocación* (pestaña creativa "SLIME GOD").

## Qué probar en el juego
1. Abre un mundo creativo y coge el Orbe de invocación de la pestaña SLIME GOD.
2. Clic derecho con el orbe: aparece tu slime. Si lo usas de nuevo, viene a tu lado.
3. Camina: debe seguirte deslizándose, sin saltitos, aplastándose y alargándose un poco.
4. Quédate quieto: debe "respirar" suavemente.
5. Aléjate rápido más de 12 bloques (o usa /tp): debe aparecer a tu lado.
6. Clic derecho sobre él con un tinte (colorante): cambia de color. Con tinte celeste claro verás el azul de Minecraft.
7. Sal del mundo y vuelve a entrar: el slime y su color siguen ahí.

## Notas de esta fase
- Las texturas se generan con `tools/generar_texturas.py` (no hace falta ejecutarlo para compilar).
- El color por defecto es un azul algo más vivo (`0x4FB9F7`). Un slime creado con la versión anterior conserva su color antiguo.
- **Es inmune a todo el daño** (provisional). La derrota y regeneración llegan en la Fase 3. Solo `/kill` lo elimina (útil para pruebas).
- Aún no tiene necesidades, habilidades ni interfaz. Esas fases tienen su paquete reservado.
- Si el slime está en un chunk descargado (muy lejos) y usas el orbe, podría crearse un segundo slime. El método definitivo de obtención resolverá esto.

## Estructura
```
com.slimegod
├─ SlimeGodMod            punto de entrada
├─ ModEvents              eventos comunes (atributos)
├─ registry/              registro de entidades, ítems y pestaña creativa
├─ entity/                SlimeGodEntity (+ appearance/PetColors: colores y tintes)
├─ item/                  SummonOrbItem (provisional)
├─ client/                ClientSetup, model/, render/, animation/ (Fase 6), ui/ (Fase 4)
└─ pet/                   needs/ (Fase 2), regeneration/ (Fase 3), skills/ (Fase 5)
```

## Cómo compilar
**Sin instalar nada:** sube todo el contenido de esta carpeta (incluida la carpeta oculta `.github`) a tu repositorio de GitHub.
En la pestaña **Actions** se compilará solo; al terminar, descarga el artefacto `slimegod-jar`.

**En tu PC:** con JDK 21, ejecuta `./gradlew build`. El `.jar` queda en `build/libs/`.
