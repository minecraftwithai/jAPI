# jAPI

Biblioteca para mods de Minecraft **1.20.1** (Forge) em que o personagem vira alguma coisa, sobe de nível e ganha poderes. Sozinha, ela não muda o jogo.

O projeto inteiro está em [jAPI.md](jAPI.md). O primeiro mod a usá-la é o [Magi](https://github.com/minecraftwithai/magi).

## O que já funciona

A **etapa 1**: caminhos, maestrias, posições, níveis e experiência. Tudo fica salvo no jogador e chega ao cliente.

O mod escreve os arquivos em `data/<mod>/japi/path/` e `data/<mod>/japi/mastery/` (formato na seção 15 do [jAPI.md](jAPI.md)) e usa a classe `Progression`:

```java
Progression.enter(player, WIZARD, List.of(MAGIC, POTIONS, TRANSMUTATION)); // da principal à terciária
Progression.giveExperience(player, MAGIC, CAST);   // o valor vem do arquivo
Progression.raiseLevel(player, MAGIC, 2);          // bônus: "começa no nível 2"
Progression.activeLevel(player, MAGIC);            // o nível que conta, nos dois lados
Progression.leave(player, WIZARD);                 // adormece, não apaga
```

Avisos, no barramento do Forge: `PathEvent.Entering` (pode cancelar), `Entered`, `Left`, `Reordered` e `MasteryLevelEvent`.

## Comando

Para quem tem permissão de operador:

```
/japi info <jogador>
/japi enter <jogador> <caminho> [maestrias na ordem]
/japi leave <jogador> <caminho>
/japi order <jogador> <caminho> <maestrias na ordem>
/japi level <jogador> <maestria> <nível>
/japi xp <jogador> <maestria> <valor> [fonte]
```

## Compilar e testar

Precisa do **Java 17** (em `JAVA_HOME`).

| Comando | O que faz |
|---|---|
| `./gradlew build` | Compila, roda os testes das regras e põe o mod em `build/libs/` |
| `./gradlew runGameTestServer` | Testa dentro de um servidor |
| `./gradlew runClientSelfTest` | Abre o jogo, joga sozinho e fecha. O log termina com `SELF TEST PASSED` |
| `./gradlew runClient` | Abre o jogo com a jAPI e o mod de teste (um mago e um ferreiro) |
