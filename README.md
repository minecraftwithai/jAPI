# jAPI

Biblioteca para mods de Minecraft **1.20.1** (Forge) em que o personagem vira alguma coisa, sobe de nível e ganha poderes. Sozinha, ela não muda o jogo.

O projeto inteiro está em [jAPI.md](jAPI.md). O primeiro mod a usá-la é o [Magi](https://github.com/minecraftwithai/magi).

## O que já funciona

- **Etapa 1:** caminhos, maestrias, posições, níveis e experiência.
- **Etapa 2:** reservas (como mana e calor), custos, esperas, combate e modificadores.
- **Etapa 3:** nós da árvore, pontos, aprender com catalisador, preparar e recolher.
- **Etapa 4:** poderes (instantâneo, contínuo e liga e desliga), barra na tela e atalhos.
- **Etapa 5:** tela da árvore e efeitos de partícula por arquivo.
- **Biomas no mundo:** um arquivo diz onde o bioma de um mod nasce.

Tudo fica salvo no jogador e chega ao cliente.

O mod escreve os arquivos em `data/<mod>/japi/`, nas pastas `path/`, `mastery/`, `reserve/`, `node/` e `power/` (formato na seção 15 do [jAPI.md](jAPI.md)). Em Java:

```java
Progression.enter(player, WIZARD, List.of(MAGIC, POTIONS, TRANSMUTATION)); // da principal à terciária
Progression.giveExperience(player, MAGIC, CAST);   // o valor vem do arquivo
Progression.raiseLevel(player, MAGIC, 2);          // bônus: "começa no nível 2"
Progression.activeLevel(player, MAGIC);            // o nível que conta, nos dois lados
Progression.leave(player, WIZARD);                 // adormece, não apaga

Reserves.get(player, MANA);                        // valor e máximo, nos dois lados
Costs.pay(player, cost, CostContext.of(FIREBALL, FIRE)); // tudo ou nada; devolve o que falta
Cooldowns.start(player, FIREBALL, 100, Set.of(FIRE));
Combat.isFighting(player);

Nodes.learn(player, SHRINK);                       // confere tudo e gasta o catalisador
Nodes.prepare(player, SHRINK);                     // segura pontos do nível
Nodes.collect(player, SHRINK);                     // devolve os pontos, no limite do dia
Nodes.works(player, SHRINK);                       // vale agora? nos dois lados
Nodes.missing(player, SHRINK);                     // o que falta, em texto
```

O que um poder faz é código do mod. O arquivo em `power/` traz os números, e a jAPI confere e cobra tudo antes de chamar:

```java
PowerTypes.register(HEAL, use -> use.player().heal((float) use.value("strength", 4)));

Powers.use(player, HEAL_NODE);                     // pelo nó que ensina; diz o motivo se não der
Powers.isOn(player, FLY_NODE);                     // está ligado? nos dois lados
WorldRules.breakBlock(player, pos, true);          // respeita terreno protegido
```

Um poder que dura implementa `PowerType` com `start`, `tick` e `stop`.

A barra aparece sozinha quando há um caminho. **R** usa, as **setas para cima e para baixo** escolhem e a **seta para a direita** troca de caminho; tudo muda nos controles do jogo. Para dar a sua cara, o mod aponta `bar` do caminho para um arquivo dele em `assets/<mod>/gui_screens/` (seção 16 do [jAPI.md](jAPI.md)).

A tecla **K** mostra a árvore. Onde se pode aprender, preparar ou recolher (um altar, por exemplo) é o mod quem decide: ele abre a árvore dali.

```java
Trees.openToChange(player, WIZARD, Trees.near(player, altarPos)); // vale enquanto o jogador estiver perto
Trees.openToRead(player, WIZARD);
```

Com `"tree_anywhere": true` no arquivo do caminho, a tecla já abre para mudar. A cara da tela vem dos campos `tree` e `tree_details`; os nomes dos elementos estão na seção 16 do [jAPI.md](jAPI.md).

Um efeito de partícula são arquivos em `particle_motion/`, `particles/` e `textures/particle/`, como o texture-gen os exporta. Nada para registrar:

```java
Effects.play(level, SPARK, pos);                   // uma vez, para quem está perto
Effects.follow(player, AURA, 100);                 // 5 segundos, aonde ele for
use.hit(target);                                   // o "hit" do arquivo do poder
```

Um item, armadura ou passiva muda números respondendo a um aviso. A jAPI pergunta de novo a cada uso, então tirar o item acaba com o efeito na hora:

```java
@SubscribeEvent
static void onModifiers(GatherModifiersEvent event) {
    if (event.getEntity().getMainHandItem().is(EMBER_WAND)) {
        event.add(Modifier.percent(EMBER, Stat.COST, -0.15).onlyFor(FIRE).inGroup(SCHOOL));
    }
}
```

Para a mão do jogador aparecer segurando um item em primeira pessoa, basta listar o item em `data/japi/tags/items/shown_hand.json` (seção 16 do [jAPI.md](jAPI.md)).

Um bioma do mod nasce no mundo normal por um arquivo em `data/<mod>/japi/biome/`, sem precisar de outro mod (seção 17 do [jAPI.md](jAPI.md)):

```json
{ "biome": "meumod:bosque", "inside": ["minecraft:flower_forest"], "where": { "humidity": [-1, -0.6] } }
```

Avisos, no barramento do Forge: `PathEvent.Entering` (pode cancelar), `Entered`, `Left` e `Reordered`; `MasteryLevelEvent`; `ReserveEvent.Exhausted` e `Rested`; `NodeEvent.Learning` (pode cancelar), `Discovered`, `Learned`, `Prepared` e `Collected`; `PowerEvent.Using` (pode cancelar), `Used` e `Stopped`; `GatherModifiersEvent`; no cliente, `FillScreenEvent`.

## Comando

Para quem tem permissão de operador:

```
/japi info <jogador>
/japi enter <jogador> <caminho> [maestrias na ordem]
/japi leave <jogador> <caminho>
/japi order <jogador> <caminho> <maestrias na ordem>
/japi level <jogador> <maestria> <nível>
/japi xp <jogador> <maestria> <valor> [fonte]
/japi node discover|learn|give|prepare|collect|forget <jogador> <nó>
/japi power use|stop <jogador> <nó>
/japi bar <jogador> <nó> <lugar>
/japi reserve <jogador> <reserva> <valor> [chave]
/japi ready <jogador>            (acaba com as esperas)
/japi tree <jogador> <caminho>   (abre a árvore para mudar, de qualquer lugar)
/japi effect <efeito> [ticks]    (toca um efeito onde o comando está)
```

`node learn` segue as regras e gasta o catalisador; `node give` ensina de presente.

## Compilar e testar

Precisa do **Java 17** (em `JAVA_HOME`).

| Comando | O que faz |
|---|---|
| `./gradlew build` | Compila, roda os testes das regras e põe o mod em `build/libs/` |
| `./gradlew runGameTestServer` | Testa dentro de um servidor |
| `./gradlew runClientSelfTest` | Abre o jogo, joga sozinho e fecha. O log termina com `SELF TEST PASSED` |
| `./gradlew runClient` | Abre o jogo com a jAPI e o mod de teste (um mago e um ferreiro) |

Os desenhos simples da barra e da árvore vêm dos arquivos em `art/`, feitos com o [texture-gen](https://github.com/minecraftwithai/texture-gen).
