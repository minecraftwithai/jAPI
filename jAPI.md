# jAPI

Minecraft **1.20.1**, Forge. Biblioteca para mods em que o personagem **vira alguma coisa, sobe de nível e ganha poderes**.

A jAPI não tem conteúdo próprio: sozinha, ela não muda o jogo. Quem traz magia, ninja, engenheiro ou caçador é o mod que a usa. O primeiro é o Magi.

## A regra de separação

A jAPI só conhece **identificadores, números e regras**. O mod dá os nomes, a arte e o que acontece no mundo.

| A jAPI faz | O mod faz |
|---|---|
| Guarda nível, pontos e o que foi aprendido | Diz quais são as maestrias e os poderes |
| Confere nível, custo, espera e permissão | Escreve o efeito do poder |
| Desenha a árvore, a barra e a lista de poderes | Dá ícones, folhas de peças e textos |
| Toca os efeitos descritos em arquivo | Dá as imagens e os números |
| Gasta e recupera reservas | Diz se é mana, essência ou calor |
| Sincroniza e salva | Nada |

Teste para saber onde uma regra mora: *um mod sem magia usaria isto?* Se sim, é da jAPI. Nenhuma linha de código da jAPI pode citar bruxo, mana ou dragão; neste texto eles só aparecem como exemplo.

## Vocabulário

| Palavra | O que é | No Magi |
|---|---|---|
| **Caminho** | O que o jogador se tornou. Junta as maestrias, as reservas e as regras de um mod. | Bruxo |
| **Maestria** | Uma trilha com nível, pontos e árvore próprios. | Magia, Poções, Transmutação |
| **Posição** | A prioridade de uma maestria. Define o teto do nível. | Principal, secundária, terciária |
| **Nó** | Um ponto da árvore. Ensina um poder, uma passiva ou um aprimoramento. | Cada magia da árvore |
| **Poder** | Algo que o jogador aperta e acontece. | Bola de fogo |
| **Passiva** | Algo que vale enquanto está preparado ou enquanto a condição existe. | Não queimar |
| **Aprimoramento** | Muda um poder já preparado, sem virar outro. | Criar lava |
| **Reserva** | Um número que gasta e volta. | Mana, essência, fôlego, calor |
| **Catalisador** | Item consumido uma vez, ao aprender. | Orquídea-fada |
| **Guardado** | Um efeito já pago, esperando o momento de sair. | Gole na pilha |
| **Forma** | Outro corpo, com outros números. | Lobo, fada |
| **Registro** | Uma página que se enche ao ver a coisa. | Livro de plantas |

## 1. Caminho

- Entrar num caminho é um evento que o mod dispara: beber algo, fazer um rito, usar um item.
- Exclusivo vale para os dois lados: quem está num caminho exclusivo não entra em outro, e quem está em outro não entra nele.
- Sair **adormece** o caminho, não apaga. Níveis, nós aprendidos e registros continuam salvos; nada funciona até voltar.
- O mod diz se o caminho convive com outros. O padrão é conviver: dois mods com jAPI funcionam no mesmo jogador.
- Cada caminho tem barra, árvores e reservas próprias. Uma tecla troca o caminho mostrado. Um caminho só aparece se o jogador está nele.

## 2. Maestrias, níveis e posições

- Cada maestria tem nível, experiência e um **teto por posição**. O mod escolhe quantas posições existem e o teto de cada uma. Sem posições, há um teto só.
- **Nível guardado** é o que o jogador ganhou. **Nível ativo** é o menor entre o guardado e o teto. Só o ativo conta para regras.
- No teto, a maestria para de juntar experiência. Ela volta a crescer quando o teto subir.
- Uma maestria pertence a um caminho só.
- Baixar de posição não apaga nada. O que pede mais que o nível ativo fica **lacrado** e volta quando o teto subir.
- Trocar posições tem um custo e um lugar, definidos pelo mod.
- Se a troca deixar mais pontos preparados do que o novo teto permite, a jAPI recolhe os nós mais altos primeiro, até caber.

### Experiência

- O mod avisa: "o jogador fez X, vale N". A jAPI aplica as regras.
- **Repetição:** a mesma fonte, repetida em seguida, rende menos. O mod define a queda, o mínimo e quanto tempo leva para voltar ao normal.
- **Limite por período:** uma fonte pode render só até certo valor por dia de Minecraft. Dormir começa outro dia.
- A curva de nível vem por lista ou por fórmula. Bônus fixos ("começa no nível 2") passam pela mesma porta.

## 3. Pontos: aprender não é preparar

Cada nível ativo dá pontos naquela maestria. O padrão é 1.

| Passo | Exige | Gasta | Resultado |
|---|---|---|---|
| **Descobrir** | O que o mod pedir, como um registro | Nada | O nó mostra o texto |
| **Aprender** | Nível, nó anterior, catalisador | O catalisador | Fica conhecido para sempre |
| **Preparar** | Estar aprendido, ter pontos e espaço | Pontos | Funciona |
| **Recolher** | O limite de vezes por dia | Nada | Devolve os pontos |

- Dá para conhecer mais do que dá para carregar.
- A soma dos preparados não passa dos pontos do nível ativo.
- **Espaços** são um segundo limite, opcional: quantos poderes ativos cabem na barra. Passivas e aprimoramentos não ocupam espaço, salvo se o mod pedir.
- Aprimoramento custa 0 ponto por padrão. Ele só vale enquanto o poder de base está preparado.
- **Versão fraca:** um nó pode ter um catalisador menor, que ensina o poder com números reduzidos. Pagar depois o catalisador completo libera o resto, sem ponto novo.
- Preparar um aprimoramento exige o poder de base preparado. Recolher o poder leva junto os aprimoramentos dele, e conta como uma vez só.
- O nó lacrado que ainda cabe nos pontos continua preparado e segurando os pontos dele, sem funcionar. Volta sozinho quando o nível subir.
- Quem sai do caminho não perde nada: os nós dormem com ele.
- No modo criativo, aprender não pede nem gasta catalisador.
- Dois nós de maestrias diferentes podem dar o mesmo resultado. Um não risca o outro; cada um paga a própria conta.

## 4. A árvore

Cada maestria tem uma árvore. A linha liga um nó ao que ele exige antes.

| Estado | Cor padrão | Quer dizer |
|---|---|---|
| Lacrado | Cinza | O nível ativo não chega, o nó anterior falta, ou ainda não foi descoberto |
| Aberto | Amarelo | Pode ser aprendido agora |
| Aprendido | Branco | Conhecido, mas não preparado |
| Preparado | Verde | Funciona |
| Escondido | Não aparece | Falta descobrir, se o mod quiser segredo |

- O clique abre o texto: nome, nível, pontos, custo de uso, catalisador e o que faz. O que falta aparece em vermelho.
- Cada estado também tem uma moldura diferente, para não depender só da cor.
- A posição do nó pode ser escrita pelo mod, no arquivo da tela, ou calculada: quem vem depois fica à direita do que exige, no meio dos seus ramos.
- A tela rola (arrastar) e aproxima (roda do mouse). Uma aba para cada maestria do caminho.
- O botão do texto aprende, completa um nó fraco, prepara ou recolhe, conforme o estado.
- O mod diz onde a árvore abre para **mudar** (um bloco, um item ou sempre). Fora dali, ela abre só para ler. O servidor confere o lugar de novo a cada pedido.

## 5. Poderes

Um poder tem ícone, custo, espera, requisitos e um efeito. Os jeitos de disparar são:

| Jeito | Como funciona | Exemplo |
|---|---|---|
| Instantâneo | Aperta e acontece | Bola de fogo |
| Carregado (ainda não) | Segura, solta; mais tempo, mais força | Arremesso |
| Contínuo | Gasta por segundo enquanto segura | Voo de fumaça |
| Liga e desliga | Aperta para começar e para parar | Atravessar parede |
| Mirado (ainda não) | Escolhe alvo ou lugar antes | Teletransporte |

**Ordem da conferência, sempre no servidor:** caminho ativo → preparado → não lacrado → sem espera → condições do mod → regras do mundo → custo. Só então gasta e dispara. Se algo falha, nada é gasto e o jogador vê o motivo.

- Contínuo e liga e desliga cobram o custo ao começar e de novo a cada segundo. Acabam quando o jogador quer, quando não dá para pagar, quando uma condição deixa de valer, quando o item exigido sai da mão ou quando o nó para de funcionar.
- A espera de um poder que dura começa quando ele acaba.
- Morrer, sair do mundo e voltar do End desligam tudo. Trocar de dimensão, não.

- O custo aceita várias partes: reserva, item, vida, fome ou uma conta própria ("40 + distância").
- Desconto e aumento valem para o que sai das reservas. Item, vida e fome de um custo não mudam.
- O custo de vida nunca mata, e o de item nunca tira o que está vestido.
- No modo criativo ninguém paga.
- A espera é por poder ou por grupo. Ela só corre com o jogador no mundo: sair e voltar não a termina.
- **Modificadores** mudam custo, força, alcance, duração e espera. Cada um tem origem e **grupo**. No mesmo grupo vale só o maior, ou o de maior prioridade; em grupos diferentes, somam. É assim que um item e uma armadura não dão o mesmo desconto duas vezes.
- **Efeito por nível:** o poder lê o nível ativo e muda de faixa sozinho.
- O que o poder cria (bloco, ferramenta, criatura) pode ser **temporário**, com dono e prazo. A jAPI remove no fim, mesmo se o jogador saiu. (Ainda não.)

## 6. Barra e atalhos

- Uma barra por caminho, com o número de espaços que o mod escolher.
- Duas teclas trocam o poder ativo e uma tecla usa. O jogador também pode dar uma tecla direta a cada espaço.
- O mod pode exigir um **foco**: a barra só aparece, e a tecla só funciona, com um certo item em uma das mãos. Quem tem dois caminhos vê a barra do que dá para usar agora.
- A barra mostra ícone, espera, custo e as reservas do caminho.
- Os atalhos ficam nos controles do Minecraft, para não brigar com outros mods.
- Entra na barra o poder preparado que ocupa espaço. Ele fica no lugar dele: outro que entra vai para o próximo livre. O que ocupa 0 espaço não tem tecla, e o mod o usa por Java.
- Escolher um poder pula os lugares vazios.

| Tecla | Padrão |
|---|---|
| Usar o poder escolhido (segurar, se for contínuo) | R |
| Poder anterior e próximo | Setas para cima e para baixo |
| Mostrar outro caminho | Seta para a direita |
| Ver a árvore do caminho | K |
| Usar direto o lugar de 1 a 9 | Sem tecla: o jogador escolhe |

## 7. Reservas

| Campo | Exemplo |
|---|---|
| Máximo, por fórmula | 30 + nível × 10 |
| Recuperação e a condição dela | 1 por segundo fora de combate |
| Sentido | Gasta ao usar (mana) ou enche ao usar (calor) |
| O que acontece no limite | Bloqueia, derruba ou solta um evento |

- Uma reserva pode ser do personagem ou **de cada coisa** (uma carga para cada espécie).
- Recuperações de fontes diferentes: o mod diz se somam ou se vale a maior. O padrão é a maior.
- **Em combate** é da jAPI: começa ao causar ou levar dano e termina depois de 8 segundos sem nenhum dos dois. O mod pode mudar o tempo. Só conta golpe de alguém: queda, fogo e fome não são combate.
- A reserva dorme com o caminho: fora dele, não aparece, não gasta e não recupera.
- Cheia, ela continua cheia quando o máximo cresce.
- Bônus permanente no máximo é guardado com a origem, para não ser ganho duas vezes.

## 8. Guardados

Alguns efeitos já foram pagos e esperam o jogador escolher a hora.

- O último a entrar é o primeiro a sair. Não dá para pular nem reordenar. O mod pode trocar por fila comum.
- O tempo do efeito só corre depois de solto.
- Limite por nível. Cheio, o novo não entra e o item não é gasto.
- Dois iguais não entram.
- O mod diz o que pode ser guardado. O que age no mundo, e não no corpo, normalmente acontece na hora.
- Sobrevive ao desconectar. Morrer esvazia. O mod diz o que limpa a lista.
- Soltar é um poder comum: ocupa um atalho e aparece na barra.

## 9. Formas

Uma forma troca ou completa o corpo do jogador.

| Tipo | O que muda |
|---|---|
| Completa | Modelo, tamanho, vida, movimento e hábitos |
| Traço | O corpo continua; vem uma parte, mais fraca |
| Permanente | Sempre ligada, sem custo |
| Rosto | Só a aparência |

- Uma forma é uma lista de: modelo, tamanho, atributos, passivas, poderes próprios e **o que ela cobra**.
- Mudar o tamanho muda também a colisão e a altura dos olhos. Crescer onde não cabe é recusado, e nada é gasto.
- Uma forma completa por vez. Traços e tamanho seguem os grupos de modificadores da seção 5.
- Ao acabar o custo, o prazo ou a vida extra, o corpo volta. Inventário e equipamento nunca somem.
- Copiar a aparência de outro jogador exige o aceite dos dois. Nunca copia inventário, nível ou permissão.
- As formas vistas pelos outros jogadores são sincronizadas pela jAPI.

## 10. Registros

- Um registro é uma coleção de páginas: plantas, criaturas, receitas, poderes.
- A página enche quando o jogador **vê de verdade**: olhar por um instante, a uma distância, sem parede no meio. O mod pode usar outro gatilho.
- Uma página pode ser exigida para aprender um nó, plantar ou preparar uma receita.
- A página pode ser copiada para outro jogador, se o mod deixar.
- Encher uma página pode dar experiência, uma vez só.

## 11. Conjuntos de equipamento

- Contam peças vestidas do mesmo conjunto. O bônus vale com o número pedido.
- Um conjunto dá passivas, modificadores e, se o mod quiser, um **poder de vestir**: fica disponível enquanto a peça está no corpo, com espera própria, sem gastar ponto.
- Tirar a peça corta o efeito na hora.
- A espera pode andar mais rápido numa condição: dentro da lava, na chuva.

## 12. Lugares com memória

Serve para aldeia, ninho, santuário e acampamento.

- Um lugar tem dono (um tipo de criatura), área e **humor** com cada jogador: em paz, desconfiado, hostil.
- Ações mudam o humor: bater, matar, quebrar o que é do lugar, fazer uma oferta ou um favor.
- O humor define troca, presente e ataque.
- **Guardião:** uma criatura única do lugar. Pode voltar depois de um prazo ou não voltar, se algo que só existe uma vez foi levado.
- Oferta: um item entregue no ponto certo, com limite por jogador e por período.

## 13. Regras do mundo

Valem para todo poder, e o mod não consegue pular por engano:

- **Jogador contra jogador:** efeito ruim em outro jogador respeita a regra do servidor.
- **Estrago:** explosão, lava, água e fogo respeitam a regra de estrago do mundo e uma chave no arquivo de configuração.
- **Terreno protegido:** o poder pergunta antes de quebrar ou colocar bloco, como se o jogador tivesse feito com a mão.
- **Protegidos:** listas por marcador (*tag*): quem não pode morrer, ser capturado, invocado, possuído ou copiado. O mod preenche as listas; o servidor pode mudar. (Ainda não.)
- Todo número importante aparece na configuração do servidor. Já existem o tempo de combate e os multiplicadores de experiência, custo, recuperação e espera, e a chave de estrago, em `serverconfig/japi-server.toml` de cada mundo.

## 14. Salvar, morrer e trocar de mundo

| Acontecimento | O que fica | O que some |
|---|---|---|
| Sair e voltar | Tudo, inclusive esperas e guardados | Nada |
| Morrer | Níveis, nós, registros, esperas e o valor das reservas | Guardados, formas com prazo, poderes ligados |
| Trocar de dimensão | Tudo | Alvos e blocos temporários do outro lado |
| Tirar o mod que usa a jAPI | Os dados dormem | Nada, se o mod voltar |

- O servidor é quem manda. O cliente só pede e mostra.
- Os dados têm versão. Ao mudar o formato, a jAPI converte os antigos.
- Um nó que deixou de existir devolve os pontos. Ele continua salvo, e volta se o arquivo voltar.

## 15. Como um mod usa a jAPI

O que é **número e texto** fica em arquivos de dados, para ajustar sem recompilar. O que é **comportamento** fica em Java.

```
data/<mod>/japi/
  path/        caminhos
  mastery/     maestrias, tetos e curva
  node/        nós da árvore
  power/       poderes: custo, espera, jeito de disparar
  reserve/     reservas
  form/        formas
  journal/     registros
  set/         conjuntos de equipamento
  place/       lugares com memória
  biome/       onde um bioma do mod nasce
```

Um nó (**já funciona**):

```json
{
  "mastery": "magi:magic",
  "power": "magi:shrink",
  "level": 6,
  "points": 2,
  "requires": ["magi:breathing"],
  "catalyst": { "item": "magi:fairy_orchid" }
}
```

| Campo do nó | O que diz | Se faltar |
|---|---|---|
| `mastery` | A maestria dona dele | Erro |
| `power` ou `upgrades` | O poder que ensina, ou o nó que ele melhora. Um ou outro | É uma passiva: o mod pergunta se ela funciona |
| `level` | O nível ativo que pede, para aprender e para funcionar | 1 |
| `points` | Quanto segura ao ser preparado | 1; aprimoramento, 0 |
| `slots` | Quantos espaços ocupa na barra do caminho | 1 para poder que custa ponto; 0 para o resto |
| `requires` | Os nós que precisam ser aprendidos antes, do mesmo caminho. O de `upgrades` já conta | Nenhum |
| `catalyst` | O que some ao aprender | Aprender é de graça |
| `weak` | O catalisador menor (`catalyst`) e por quanto ele multiplica `strength`, `range` ou `duration` | Não há versão fraca |
| `icon` | Uma peça ou um item, como no poder | O ícone do poder |
| `discovery` | `none`: todos veem. `needed`: aparece lacrado, sem o texto. `secret`: nem aparece | `none` |

O catalisador é um item, uma lista de itens que vão juntos, ou `any`, com as opções:

```json
{ "any": [{ "item": "magi:werewolf_heart" }, { "item": "magi:thick_ectoplasm", "count": 2 }] }
```

Se o jogador tem o catalisador completo, é ele que some; o fraco só entra quando falta o completo. Um nó cujo poder não existe é ignorado, com aviso no log. O campo `journal`, que liga o nó a um registro, chega na etapa 6. Até lá, o mod chama `Nodes.discover`.

O poder dele (**já funciona**):

```json
{
  "type": "magi:shrink",
  "cast": "instant",
  "cost": { "magi:mana": 25 },
  "cooldown": 100,
  "values": { "scale": 0.5, "duration": { "1": 600, "10": 900 } },
  "icon": "magi:magic_icons/shrink",
  "effects": { "start": "magi:spark" }
}
```

| Campo do poder | O que diz | Se faltar |
|---|---|---|
| `type` | O efeito, registrado pelo mod em Java. Dois poderes podem usar o mesmo, com outros números | Erro |
| `cast` | `instant`, `continuous` (enquanto segura) ou `toggle` (liga e desliga) | `instant` |
| `cost` | O custo; nos que duram, por segundo | De graça |
| `cooldown` | A espera, em ticks | Sem espera |
| `cooldown_group` | Um nome: os poderes com o mesmo esperam juntos | Espera sozinho |
| `tags` | Nomes para os modificadores, como `magi:fire` | Nenhum |
| `when` | Condições que precisam valer | Nenhuma |
| `values` | Os números do efeito. Um só, ou um por faixa de nível: `{ "1": 4, "8": 6 }` | O mod usa o padrão dele |
| `icon` | Uma peça, `"mod:folha/peça"`, ou `{ "item": "mod:nome" }` | Um ponto de interrogação |
| `griefing` | `true` se estraga o mundo: é recusado onde a regra não deixa | `false` |
| `effects` | Os efeitos de partícula: `start` (ao começar), `during` (enquanto dura; só para os que duram) e `hit` (quando o mod avisa que acertou, com `use.hit`) | Nenhum |

Os valores `strength`, `range` e `duration` já chegam ao mod com os modificadores e com a redução da versão fraca.

O caminho e uma maestria (**já funcionam**):

```json
{ "masteries": ["magi:magic", "magi:potions", "magi:transmutation"], "exclusive": false }
```

| Campo do caminho | O que diz | Se faltar |
|---|---|---|
| `masteries` | As maestrias, na ordem padrão | Erro |
| `exclusive` | Se impede os outros caminhos | `false` |
| `slots` | Quantos espaços a barra tem, somando todas as maestrias | Sem limite |
| `collects_per_day` | Quantas vezes dá para recolher por dia de Minecraft | Sem limite |
| `combat_seconds` | O tempo de combate de quem está nele | O da configuração do servidor |
| `bar` | O arquivo de tela da barra, em `gui_screens` | A barra simples da jAPI |
| `focus` | O item, ou lista `any`, que precisa estar na mão | Nenhum |
| `tree` | O arquivo de tela da árvore | A árvore simples da jAPI |
| `tree_details` | O arquivo de tela do texto de um nó | O texto simples da jAPI |
| `tree_anywhere` | `true` se dá para mudar a árvore em qualquer lugar, pela tecla | `false`: a tecla só mostra |

```json
{
  "caps": [20, 14, 7],
  "start_level": 1,
  "curve": { "base": 100, "growth": 1.15, "add": 0 },
  "repeat": { "drop": 0.2, "minimum": 0.1, "recover": 1200 },
  "sources": {
    "magi:cast": { "amount": 5, "per_day": 200 }
  }
}
```

| Campo da maestria | O que diz | Se faltar |
|---|---|---|
| `caps` ou `cap` | Um teto para cada posição, ou um só | Erro: um dos dois é obrigatório |
| `start_level` | O nível de quem acaba de entrar | 1 |
| `points_per_level` | Quantos pontos cada nível ativo dá | 1 |
| `curve` | Fórmula `base × growth^passo + add × passo` (passo 0 é do nível 1 para o 2), ou uma lista como `[100, 150, 250]`, em que o último valor se repete | Erro |
| `repeat` | `drop`: quanto cada uso tira do próximo. `minimum`: o mínimo que ele vale. `recover`: ticks para voltar do mínimo ao normal | Não cansa |
| `sources` | Quanto cada fonte vale (`amount`), o limite por dia (`per_day`) e, se quiser, um `repeat` só dela | A fonte segue o `repeat` da maestria, e o mod diz o valor |
| `icon` | O ícone da aba na árvore: uma peça ou um item, como no poder | O que estiver no arquivo da tela |

Uma reserva (**já funciona**):

```json
{
  "path": "magi:wizard",
  "max": { "base": 30, "per_level": { "magi:magic": 10 } },
  "recovery": [
    { "amount": 1, "when": "japi:calm" },
    { "amount": 0.25, "when": "japi:combat" }
  ]
}
```

| Campo da reserva | O que diz | Se faltar |
|---|---|---|
| `path` | O caminho dono dela | Erro |
| `max` | Um número, ou `base` mais tanto por nível ativo de cada maestria | Erro |
| `use` | `spend` gasta (mana); `fill` enche (calor) | `spend` |
| `at_limit` | `block`: o uso que não cabe é recusado. `allow`: vai até o limite e para. O aviso sai nos dois | `block` |
| `start` | Com quanto começa, de 0 a 1 | Em repouso: cheia para `spend`, vazia para `fill` |
| `recovery` | Quanto volta por segundo e quando | Não volta sozinha |
| `recovery_mix` | `highest`: vale a maior. `sum`: somam | `highest` |
| `keyed` | Um número para cada coisa, como cada espécie | `false` |

Condições prontas: `japi:always`, `calm`, `combat`, `on_ground`, `in_water`, `wet` (água ou chuva) e `in_lava`. O mod registra as dele em Java. O motivo que o jogador lê é o texto `condition.<mod>.<nome>`.

Um custo, como vai no arquivo do poder:

```json
{
  "magi:mana": { "base": 40, "per": { "distance": 1 } },
  "magi:essence": { "base": 1, "key": "minecraft:wolf" },
  "japi:item": { "item": "minecraft:paper", "count": 2 },
  "japi:health": 2,
  "japi:food": 1
}
```

Um número sozinho também serve: `"magi:mana": 25`. Em `per`, o mod informa o valor na hora do uso.

Os nomes vêm do arquivo de idioma: `path.<mod>.<nome>`, `mastery.<mod>.<nome>`, `reserve.<mod>.<nome>` e `node.<mod>.<nome>`.

O nome de um poder é o do nó que o ensina. O que o nó faz, para o texto da árvore, vai em `node.<mod>.<nome>.text`; se faltar, a linha some.

Em Java, o mod registra `magi:shrink` (`PowerTypes.register`) e recebe quem usou, o nível ativo e os `values`, já com os modificadores. Tempos em ticks: 20 por segundo.

**Avisos que o mod pode escutar:** entrou ou saiu do caminho, subiu de nível, descobriu, vai aprender (pode cancelar), aprendeu, preparou, recolheu, vai usar um poder (pode cancelar), usou, poder acabou, reserva acabou ou encheu, mudou de forma, página cheia, humor de um lugar mudou.

**Erros de dados** (um nó que exige outro que não existe, árvore em círculo) aparecem no log com o nome do arquivo, e só aquele item é ignorado, junto com os que dependem dele. O jogo abre.

## 16. Efeitos e telas por arquivo

As ferramentas de arte entregam, junto das imagens, arquivos com números. O jogo ignora esses arquivos; a jAPI os lê. Assim o efeito e a tela ficam iguais à prévia, sem copiar valores à mão.

| Arquivo, em `assets/<mod>/` | O que diz | O que a jAPI faz |
|---|---|---|
| `particle_motion/<nome>.json` | Como a partícula nasce, anda, muda de cor e some | Toca o efeito |
| `gui_sheets/<nome>.json` | Onde está cada peça na folha, seus estados e bordas | Desenha a peça em qualquer tamanho |
| `gui_screens/<nome>.json` | Onde fica cada elemento da tela | Monta a tela |

**Partículas**

- **Já funciona.** O mod pede em Java: "toque `magi:spark` aqui" ou "siga este jogador por tantos ticks" (`Effects`). Um poder também cita o efeito no próprio arquivo, em três momentos: ao começar, enquanto dura e ao acertar.
- Bastam os arquivos: `particle_motion/spark.json`, `particles/spark.json` e as imagens em `textures/particle`. O mod **não** registra a partícula no jogo.
- O servidor só diz qual efeito e onde, para quem está a até 64 blocos. Quem anda com as partículas é o cliente.
- A conta do movimento é a mesma da prévia do texture-gen, e um teste compara as duas. As partículas atravessam blocos.
- A opção de partículas do jogador (todas, menos, mínimas) vale para todo efeito.
- Raio contínuo, anel no chão e rastro de espada não são partículas: o mod os desenha em código.

**Telas**

- A barra, as reservas e a árvore usam uma folha simples da própria jAPI. O mod troca a folha para dar a sua cara, sem código.
- Cada elemento tem um nome. A jAPI preenche os que conhece (`mana_bar`, `power_1`, `node_points`); o mod preenche os dele.
- A tela diz só **onde** as coisas ficam. O que cada nó faz continua em `japi/node`.

Nomes que a jAPI preenche na barra (**já funciona**):

| Nome do elemento | O que mostra |
|---|---|
| `power_1`, `power_2`… | O lugar. Some se o caminho tem menos lugares. Usa os estados `on` e `sealed` da peça, se existirem |
| `power_1_icon` | O ícone do poder, escuro quando lacrado |
| `power_1_cooldown` | A espera: uma barra que esvazia |
| `power_1_on` | A marca de ligado |
| `selector`, `power_plate`, `power_name`, `cost_plate`, `power_cost` | O poder escolhido. Andam juntos até ele |
| `mana_bar`, `mana_text`, `mana_name`, `mana_plate` | A reserva `mana` do caminho; vale para o nome de qualquer uma |
| `reserve_1_bar`… | O mesmo, pela ordem do nome, para telas que não sabem o nome da reserva |

- Todo lugar mostra ícone, espera e a marca de ligado: o que faltar no arquivo a jAPI desenha com as peças dela.
- Uma peça com nome terminado em `_plate` acompanha a largura do texto dentro dela.
- Uma reserva de cada coisa (`keyed`) não aparece sozinha: o mod diz qual mostrar.
- O mod preenche os elementos dele, ou muda os da jAPI, no aviso `FillScreenEvent`.

Nomes que a jAPI preenche na árvore (**já funciona**):

| Nome do elemento | O que mostra |
|---|---|
| `tab_magic` ou `tab_mastery_magic` | A aba da maestria `magic`, com os estados `normal` e `selected`. A peça dentro dela é o ícone |
| `tab_1`, `tab_2`… e `tab_1_icon` | O mesmo, pela ordem das maestrias, para telas que não sabem o nome delas |
| `background` | O fundo, e a parte da tela onde a árvore rola. Se a peça se repete, ela anda junto |
| `node_smoke` | **Só diz onde** fica o nó `smoke`. O que não estiver no arquivo vai para baixo dos outros |
| `icon_smoke` | O ícone, se nem o nó nem o poder tiverem um |
| `title`, `level`, `node_points` | O nome, o nível ativo e os pontos livres da maestria aberta |
| `experience_bar` | Quanto falta para o próximo nível |

- As linhas são da jAPI, pelo que cada nó exige, com a cor do estado. Das linhas do arquivo ela só usa a cor da borda.
- A moldura do nó é a peça `node` da folha do fundo, com os estados `normal`, `open`, `learned` e `prepared`.
- O que não tem nome conhecido (moldura, enfeites) fica por cima da árvore.

E no texto de um nó:

| Nome do elemento | O que mostra |
|---|---|
| `details_title`, `details_node` | A faixa e a moldura, no estado do nó. O texto abre com `details_node` em cima do nó clicado |
| `details_icon`, `detail_name`, `detail_level`, `detail_points` | O ícone, o nome, o nível e quantos pontos pede |
| `detail_cost` ou `detail_mana` | O custo de uso: o primeiro, ou o da reserva `mana` |
| `detail_text` | O que faz e, em vermelho, o que falta |
| `catalyst`, `catalyst_name` | O item e o nome. O mouse em cima mostra todas as opções |
| `learn`, `learn_text` | O botão, com os estados `normal`, `hover` e `disabled`. Some onde só dá para ler |
| `details_body` | A placa do texto: cresce e encolhe com o que há dentro |

**Regras dos três**

- São recursos do cliente: recarregam com F3+T e podem ser trocados por um pacote de recursos.
- Cada arquivo tem a versão do formato. Versão que a jAPI não conhece: aviso no log.
- Arquivo que falta ou está errado: a jAPI usa a peça simples dela, escreve o nome no log e o jogo segue.

**A mão que segura** (**já funciona**)

Em primeira pessoa, o jogo esconde o braço de quem segura um item. Para mostrar a mão, com a pele do próprio jogador, o mod lista os itens em `data/japi/tags/items/shown_hand.json`:

```json
{ "values": ["magi:oak_wand"] }
```

- O item se apoia na palma pela posição `firstperson_righthand` do modelo dele, como sempre. O centro da palma direita fica em `(-1,9, 3,2, -1,3)`: é o `translation` que põe ali o meio do modelo, o ponto `(8, 8, 8)`.
- Vale para as duas mãos: a esquerda é o reflexo da direita.
- O braço e o item baixam na troca de item e se movem juntos no golpe.
- Em terceira pessoa nada muda.

## 17. Biomas no mundo

**Já funciona.** O Minecraft não tem um arquivo para pôr o bioma de um mod no mundo normal. A jAPI tem.

O bioma em si é do mod, no arquivo comum do jogo (`data/<mod>/worldgen/biome/<nome>.json`): cores, plantas e bichos. Outro arquivo, em `data/<mod>/japi/biome/<nome>.json`, diz onde ele nasce:

```json
{
  "biome": "magi:creatures_grove",
  "inside": ["minecraft:flower_forest"],
  "where": { "humidity": [-1, -0.6] }
}
```

| Campo | O que diz | Se faltar |
|---|---|---|
| `biome` | O bioma novo | Obrigatório |
| `inside` | Os biomas que cedem o lugar | Obrigatório |
| `where` | A parte do clima deles que ele ocupa, de -2 a 2 em cada medida: `temperature`, `humidity`, `continentalness`, `erosion`, `depth` e `weirdness` | Ele ocupa esses biomas inteiros |
| `world` | A lista de biomas do mundo | `minecraft:overworld`, que vale também para os mundos ampliado e de biomas grandes |

- Quanto menor a faixa, mais raro e menor o bioma. Uma ponta do clima, como a umidade mais baixa, fica no miolo do bioma que cede.
- O jogo escolhe o bioma como sempre, e só então o novo entra no lugar. Nada muda fora da faixa: um teste compara 20 mil climas com a lista do jogo.
- Vale ao abrir o mundo. O que já foi explorado não muda.
- O mundo não guarda nada disso. Sem o mod, ele abre, e o bioma vira planície.
- Dois biomas na mesma faixa: fica o primeiro na ordem dos nomes dos arquivos.

## 18. O que não entra na jAPI

- Itens, blocos, mobs, estruturas e receitas. Os biomas também são do mod: a jAPI só os põe no mundo.
- A arte e os sons dos poderes. Ela lê e toca os arquivos do mod, e traz só peças simples para testes.
- Caldeirão, fermentação e regras de um ofício.
- Comportamento de mobs, fora o humor dos lugares.

## 19. Teste com um segundo mod

Para garantir que nada ficou preso ao Magi, a jAPI é testada também com um mod mínimo: um **ferreiro** com uma maestria só, sem posições, reserva de *calor* que enche ao usar, três nós e nenhum catalisador. Se ele precisar de algo que só o Magi tem, a regra está no lugar errado.

## Ordem para construir

1. **Pronta.** Caminho, maestria, nível, experiência, salvar e sincronizar.
2. **Pronta.** Reservas, custos, esperas e modificadores.
3. **Pronta.** Nós, pontos, aprender, preparar e recolher.
4. **Pronta.** Peças de tela por arquivo, poderes instantâneos, contínuos e de ligar e desligar, barra e atalhos. O mod ferreiro já roda aqui.
5. **Pronta.** Tela da árvore e efeitos de partícula por arquivo.
6. Registros.
7. Guardados.
8. Conjuntos de equipamento e lugares com memória.
9. Formas. Ficam por último: mexem no corpo, na câmera e em outros mods.

As etapas 1 a 5 bastam para a primeira etapa do Magi.

Ainda sem etapa: poder carregado, poder mirado, criações temporárias e as listas de protegidos.
