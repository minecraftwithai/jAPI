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
- A posição do nó pode ser escrita pelo mod ou calculada pelo nível.
- A tela rola e aproxima. Uma aba para cada maestria do caminho.
- O mod diz onde a árvore abre para **mudar** (um bloco, um item ou sempre). Fora dali, ela abre só para ler.

## 5. Poderes

Um poder tem ícone, custo, espera, requisitos e um efeito. Os jeitos de disparar são:

| Jeito | Como funciona | Exemplo |
|---|---|---|
| Instantâneo | Aperta e acontece | Bola de fogo |
| Carregado | Segura, solta; mais tempo, mais força | Arremesso |
| Contínuo | Gasta por segundo enquanto segura | Voo de fumaça |
| Liga e desliga | Aperta para começar e para parar | Atravessar parede |
| Mirado | Escolhe alvo ou lugar antes | Teletransporte |

**Ordem da conferência, sempre no servidor:** caminho ativo → preparado → não lacrado → sem espera → condições do mod → regras do mundo → custo. Só então gasta e dispara. Se algo falha, nada é gasto e o jogador vê o motivo.

- O custo aceita várias partes: reserva, item, vida, fome ou uma conta própria ("40 + distância").
- Desconto e aumento valem para o que sai das reservas. Item, vida e fome de um custo não mudam.
- O custo de vida nunca mata, e o de item nunca tira o que está vestido.
- No modo criativo ninguém paga.
- A espera é por poder ou por grupo. Ela só corre com o jogador no mundo: sair e voltar não a termina.
- **Modificadores** mudam custo, força, alcance, duração e espera. Cada um tem origem e **grupo**. No mesmo grupo vale só o maior, ou o de maior prioridade; em grupos diferentes, somam. É assim que um item e uma armadura não dão o mesmo desconto duas vezes.
- **Efeito por nível:** o poder lê o nível ativo e muda de faixa sozinho.
- O que o poder cria (bloco, ferramenta, criatura) pode ser **temporário**, com dono e prazo. A jAPI remove no fim, mesmo se o jogador saiu.

## 6. Barra e atalhos

- Uma barra por caminho, com o número de espaços que o mod escolher.
- Duas teclas trocam o poder ativo e uma tecla usa. O jogador também pode dar uma tecla direta a cada espaço.
- O mod pode exigir um **foco**: a barra só aparece com um certo item na mão.
- A barra mostra ícone, espera, custo e as reservas do caminho.
- Os atalhos ficam nos controles do Minecraft, para não brigar com outros mods.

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
- **Protegidos:** listas por marcador (*tag*): quem não pode morrer, ser capturado, invocado, possuído ou copiado. O mod preenche as listas; o servidor pode mudar.
- Todo número importante aparece na configuração do servidor. Já existem o tempo de combate e os multiplicadores de experiência, custo, recuperação e espera, em `serverconfig/japi-server.toml` de cada mundo.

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
| `discovery` | `none`: todos veem. `needed`: aparece lacrado, sem o texto. `secret`: nem aparece | `none` |

O catalisador é um item, uma lista de itens que vão juntos, ou `any`, com as opções:

```json
{ "any": [{ "item": "magi:werewolf_heart" }, { "item": "magi:thick_ectoplasm", "count": 2 }] }
```

Se o jogador tem o catalisador completo, é ele que some; o fraco só entra quando falta o completo. O arquivo do poder (`power`) ainda não é conferido: ele chega na etapa 4. O campo `journal`, que liga o nó a um registro, chega na etapa 6. Até lá, o mod chama `Nodes.discover`.

O poder dele, como o mod escreveria:

```json
{
  "type": "magi:shrink",
  "cast": "instant",
  "cost": { "magi:mana": 25 },
  "cooldown": 100,
  "values": { "scale": 0.5, "duration": 600 },
  "effects": { "start": "magi:shrink_dust" }
}
```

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

Condições prontas: `japi:always`, `calm`, `combat`, `on_ground`, `in_water`, `wet` (água ou chuva) e `in_lava`. O mod registra as dele em Java.

Um custo, que cada poder terá no próprio arquivo:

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

Em Java, o mod registra `magi:shrink` e recebe quem usou, o nível ativo e os `values`, já com os modificadores. Tempos em ticks: 20 por segundo.

**Avisos que o mod pode escutar:** entrou ou saiu do caminho, subiu de nível, descobriu, vai aprender (pode cancelar), aprendeu, preparou, recolheu, vai usar um poder (pode cancelar), usou, reserva acabou ou encheu, mudou de forma, página cheia, humor de um lugar mudou.

**Erros de dados** (um nó que exige outro que não existe, árvore em círculo) aparecem no log com o nome do arquivo, e só aquele item é ignorado, junto com os que dependem dele. O jogo abre.

## 16. Efeitos e telas por arquivo

As ferramentas de arte entregam, junto das imagens, arquivos com números. O jogo ignora esses arquivos; a jAPI os lê. Assim o efeito e a tela ficam iguais à prévia, sem copiar valores à mão.

| Arquivo, em `assets/<mod>/` | O que diz | O que a jAPI faz |
|---|---|---|
| `particle_motion/<nome>.json` | Como a partícula nasce, anda, muda de cor e some | Toca o efeito |
| `gui_sheets/<nome>.json` | Onde está cada peça na folha, seus estados e bordas | Desenha a peça em qualquer tamanho |
| `gui_screens/<nome>.json` | Onde fica cada elemento da tela | Monta a tela |

**Partículas**

- O mod registra o nome da partícula e pede: "toque `magi:spark` aqui". Um poder também pode citar o efeito no próprio arquivo, em três momentos: ao começar, enquanto dura e ao acertar.
- O servidor só diz qual efeito e onde. Quem anda com as partículas é o cliente.
- A opção de partículas do jogador (todas, menos, mínimas) vale para todo efeito.
- Raio contínuo, anel no chão e rastro de espada não são partículas: o mod os desenha em código.

**Telas**

- A barra, as reservas e a árvore usam uma folha simples da própria jAPI. O mod troca a folha para dar a sua cara, sem código.
- Cada elemento tem um nome. A jAPI preenche os que conhece (`mana_bar`, `power_1`, `node_points`); o mod preenche os dele.
- A tela diz só **onde** as coisas ficam. O que cada nó faz continua em `japi/node`.

**Regras dos três**

- São recursos do cliente: recarregam com F3+T e podem ser trocados por um pacote de recursos.
- Cada arquivo tem a versão do formato. Versão que a jAPI não conhece: aviso no log.
- Arquivo que falta ou está errado: a jAPI usa a peça simples dela, escreve o nome no log e o jogo segue.

## 17. O que não entra na jAPI

- Itens, blocos, mobs, biomas, estruturas e receitas.
- A arte e os sons dos poderes. Ela lê e toca os arquivos do mod, e traz só peças simples para testes.
- Caldeirão, fermentação e regras de um ofício.
- Comportamento de mobs, fora o humor dos lugares.

## 18. Teste com um segundo mod

Para garantir que nada ficou preso ao Magi, a jAPI é testada também com um mod mínimo: um **ferreiro** com uma maestria só, sem posições, reserva de *calor* que enche ao usar, três nós e nenhum catalisador. Se ele precisar de algo que só o Magi tem, a regra está no lugar errado.

## Ordem para construir

1. **Pronta.** Caminho, maestria, nível, experiência, salvar e sincronizar.
2. **Pronta.** Reservas, custos, esperas e modificadores.
3. **Pronta.** Nós, pontos, aprender, preparar e recolher.
4. Peças de tela por arquivo, poderes instantâneos e contínuos, barra e atalhos. **O mod ferreiro já roda aqui.**
5. Tela da árvore e efeitos de partícula por arquivo.
6. Registros.
7. Guardados.
8. Conjuntos de equipamento e lugares com memória.
9. Formas. Ficam por último: mexem no corpo, na câmera e em outros mods.

As etapas 1 a 5 bastam para a primeira etapa do Magi.
