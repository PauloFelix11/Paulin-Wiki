# PaulinWiki 1.2: Design

Data: 2026-11-24 · Status: **aprovado** (direção "a", arcade anos 80, escolhida por Paulin) · Base: v1.1.1

## 1. Pedido

1. Um botão **Cancelar** para a chamada da IA que está em andamento.
2. O app em **estilo de videogame retrô**, com fontes que lembrem jogos, **sem fontes pixeladas**.

## 2. Cancelar

- **Onde:** na janela "✨ Preencher com IA" (estado "trabalhando") e na busca de capas com IA
  ("✨ Buscar com IA").
- **O que faz:**
  - Fecha a conexão HTTP de verdade. O SDK da Anthropic não repassa o cancelamento da
    coroutine nem do `CompletableFuture` para a chamada do OkHttp. Por isso o app instala, por
    meio de um `Interceptor` do SDK, um transporte próprio (`CallCanceller`). Ele faz cada
    pedido com `executeAsync` e guarda o future. Cancelar esse future cancela a `okhttp3.Call`.
  - Volta para as anotações sem perder nada. Na busca de capas, volta para o estado inicial.
- **Aviso:** abaixo do botão aparece uma linha: "Se a IA já começou, a Anthropic pode cobrar
  esta chamada mesmo cancelada."
- **Fechar a janela** enquanto a IA trabalha **não** cancela a chamada. Ao reabrir a janela,
  o progresso continua visível, com o botão Cancelar.
- **Bônus:** o cliente do SDK passa a ser fechado ao fim de cada chamada (`close()`). Na 1.1,
  ele ficava aberto.

## 3. Visual arcade (direção "a")

- **Sempre escuro.** O tema claro sai; o app ignora o tema do sistema.
- **Cores:**

  | Papel | Cor |
  |---|---|
  | Fundo | Preto `#07090A` |
  | Superfícies | `#101412` / `#161B18` |
  | Verde neon (primário) | `#39FF7A` |
  | Verde médio (bordas e trilhas) | `#1E9E4A` |
  | Texto | Branco `#F2F5F3` |
  | Texto secundário | Cinza-esverdeado `#A9BDB0` |

  O texto sobre o verde é preto. Todas as combinações de texto precisam de contraste AA (4,5:1),
  verificado em teste.
- **Fontes (OFL, empacotadas como TTF em `res/font`, licenças em `assets/licenses`):**
  - **Orbitron** (500/700/900): logo, títulos, rótulos, botões e placar.
  - **Exo 2** (400/500/600/700 e itálico 400): texto corrido, que continua legível.
  - Nenhuma das duas é pixelada.
- **Brilho de tubo (CRT):**
  - O logo, os títulos de página e o placar têm uma sombra verde desfocada (`TextStyle.shadow`).
  - O topo e o cabeçalho da infobox têm linhas de varredura sutis (scanlines).
- **Formas:**
  - Cantos chanfrados (`CutCornerShape`) em cartões, infobox, botões, campos, chips,
    diálogos e janelas.
  - Bordas finas em verde médio, como uma moldura de fliperama.
- **Componentes:**
  - **Topo:** "PAULIN" em branco e "WIKI" em verde neon, em Orbitron Black com brilho, e uma
    linha neon embaixo.
  - **Barra inferior:** preta, com linha verde em cima. O item ativo fica em verde neon.
  - **Seções:** título em Orbitron com "▸" neon na frente (decorativo, fora da leitura de tela) e linha neon.
  - **Nota:**
    - Na página, um placar "SCORE" com a nota grande ("8,7") e uma barra de energia de
      10 blocos.
    - Nos cartões, o selo mostra a nota em Orbitron.
  - **Infobox:**
    - Cabeçalho preto com scanlines.
    - A faixa "Informações básicas" fica em verde neon com texto preto.
    - Os rótulos ficam em Orbitron pequeno.
  - **Botões:** texto em Orbitron e cantos chanfrados. O botão principal é verde neon; o
    contornado tem borda verde.
- **Textos:** nenhum texto muda (a acessibilidade e os testes dependem deles). O placar mostra
  "8,7" grande e "/ 10" pequeno, mas o leitor de tela continua lendo "8,7 / 10".

## 4. Fora do escopo

- Sons, animações de "insert coin", ícone novo do app.

## 5. Versão

1.2.0 (versionCode 5), assinada com a mesma chave da 1.1.1, para instalar por cima.
