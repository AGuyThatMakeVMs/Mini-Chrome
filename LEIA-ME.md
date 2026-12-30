# Mini Chrome — LEIA-ME (v2.1)

App Android (Android 8 ou mais novo) que é **só um navegador em janela flutuante**: a tela inicial tem um botão grande **Iniciar** e, ao tocar nele, abre **apenas a janela do navegador** (estilo janela do Windows) por cima da home do Android e dos outros apps. A janela tem barra de título com minimizar, maximizar/restaurar e fechar, arrastar pelo título, **redimensionar pelas quatro bordas e pelo canto**, abas, barra de endereço com os **ícones do Chrome**, animações de abrir/fechar/minimizar/restaurar, vira uma **barrinha** quando minimizada e pede confirmação **"Você quer mesmo fechar?"** (no idioma escolhido) ao tocar no **✕**. Também pode ser definido como **navegador padrão** para abrir links, e funciona com **controle (gamepad)** sem mostrar nada sobre isso na interface.

**Novidade da v2.1 (o que o dono pediu depois de testar a v2.0 no celular):** agora **dá para enviar arquivos para sites** (o botão de anexo do ChatGPT e de qualquer formulário abre o seletor de arquivos do Android), **câmera e microfone pedidos pelos sites** funcionam (ex.: conversa por voz do ChatGPT), **dá para selecionar e copiar texto** nas páginas e na barra de endereço com uma barra própria (Copiar / Selecionar tudo / Colar), o **controle** foi revisado (mais botões, eixos Z/RZ, acessibilidade repassando todos os botões, proteção contra botão repetido) e ganhou um **diagnóstico oculto** (7 toques em "Mini Chrome 2.1" na tela Iniciar), além de correções de estabilidade.

- **APK:** `MiniChrome-v2.1-debug.apk` — baixe na página de [Releases](https://github.com/AGuyThatMakeVMs/Mini-Chrome/releases/latest) (debug assinado, 140.256 bytes, versionCode 4 / versionName 2.1)
- **Código-fonte:** este repositório (`src/`, `res/`, `AndroidManifest.xml`, `build.sh`)
- **Página do projeto:** https://aguythatmakevms.github.io/Mini-Chrome/
- **Pacote:** `com.thedarkone.minichrome`
- **Nome do app:** Mini Chrome (ícone e nome na tela inicial)
- **Android:** mínimo 8.0 (API 26), alvo API 35 (Android 15)
- **Idiomas:** Português do Brasil, English e Español (87 textos no dicionário)
- **SHA-256 do APK:** `4594d2c74582348cac960158c05e73f72a8c7286ff53d1d05fcc3e900539e233`

---

## 1. O que mudou na v2.1

- **Seletor de arquivos (input type=file):** o Mini Chrome agora atende o pedido de arquivo dos sites (`onShowFileChooser`) e abre o seletor do Android numa Activity transparente auxiliar; o(s) arquivo(s) escolhido(s) voltam para o site como `content://` (Uri). Respeita o tipo pedido pelo site (`image/*`, PDF, qualquer arquivo…), **vários arquivos** quando o site permite, e **câmera** quando o site pede captura e aceita só imagens (Android 10+). Se o usuário cancela, o site recebe `null` (não fica travado). A janela some e para de receber toque enquanto o seletor está na frente, e volta quando termina.
- **Câmera e microfone para sites:** pedidos de `RESOURCE_VIDEO_CAPTURE` e `RESOURCE_AUDIO_CAPTURE` (ex.: voz do ChatGPT) passam a ser atendidos: se a permissão do Android já está dada, libera na hora; senão o app mostra o pedido do Android e libera ou nega conforme a resposta (com aviso no idioma escolhido). Outros recursos (localização, captura protegida) continuam negados.
- **Selecionar e copiar texto:** toque longo numa palavra da página mostra a barra do Mini Chrome (**Copiar**, **Selecionar tudo**, **✕**); arrastar o dedo estende a seleção. Toque longo na barra de endereço mostra **Copiar**, **Colar**, **Selecionar tudo** e **✕**. "Copiar" põe na área de transferência e mostra "Copiado".
- **Controle (gamepad) revisado:** todos os botões passam pelo serviço antes do tratamento local; **SELECT** foca a barra de endereço; eixos **Z/RZ** também movem o cursor; o serviço de acessibilidade opcional agora repassa **todos** os botões do controle (A/B/X/Y/SELECT/L1/R1/D-pad) com a janela aberta, além do START com a janela minimizada/fechada; botão repetido com o mesmo evento é ignorado (não dispara duas vezes).
- **Diagnóstico oculto do controle:** 7 toques seguidos (até 2,5 s entre o primeiro e o sétimo) no texto **"Mini Chrome 2.1"** do rodapé da tela Iniciar ligam/desligam um painel pequeno que mostra os eventos do controle recebidos, o estado da janela, o foco e se a acessibilidade está ligada. Fora isso, nada sobre controle aparece no app.
- **Estabilidade:** a janela é escondida e bloqueada para toque enquanto um seletor de arquivo ou diálogo de permissão do Android está na frente; pedidos pendentes são concluídos com `null` se a janela fechar; a barra de seleção é fechada ao trocar/fechar aba; WebView com acesso a conteúdo e arquivos ligado; exceções no serviço protegidas.

A v2.0 já tinha: só o navegador (sem bolinha, Valores, Trade, Miras ou DarkValues), tela Iniciar limpa, primeiro acesso com idioma + configuração rápida, navegador padrão, redimensionar pelas 4 bordas/canto, foco e teclado corrigidos, ícones do Chrome, animações, confirmação de fechar, WebView com cookies/popups/downloads.

## 2. Como instalar

1. Envie o APK para o celular (ou baixe direto nele).
2. Abra o arquivo e permita "instalar apps desconhecidos" para o app de onde veio o arquivo (Gerenciador de Arquivos, Chrome etc.).
3. Toque em **Instalar**. É um APK de teste (debug), então o Android pode pedir confirmação extra.
4. Se você tinha a v1.x ou a v2.0 instalada, a atualização por cima deve funcionar (mesma assinatura de debug); se o Android reclamar, desinstale a versão antiga e instale a v2.1.

## 3. Primeira vez: idioma + configuração rápida

Ao abrir o Mini Chrome pela primeira vez:

1. **Escolha o seu idioma** — cartões com bandeira: **Português (Brasil)**, **English** ou **Español**. Toque no idioma e em **Continuar**. Todos os textos do app passam a usar o idioma escolhido. Dá para mudar depois em **☰ Mais opções → Idioma**.
2. **Configuração rápida** — quatro cartões:
   - **Sobrepor a outros apps:** mostra **Permitido** ou **Pendente** e o botão **Permitir sobreposição**, que abre os ajustes do Android. Ligue **"Permitir sobrepor a outros apps"** para o Mini Chrome e volte.
   - **Notificações:** no Android 13 ou mais novo, o botão pede a permissão (é ela que mostra o aviso "Mini Chrome ativo", que mantém a janela ligada). Em Androids mais antigos aparece "Não precisa neste Android".
   - **Página inicial:** **Google (padrão)**, **YouTube**, **Roblox** ou **Wikipedia**. É a página que abre com a janela (botão Iniciar, casinha ⌂, novas abas e a tecla Y do controle).
   - **Acessibilidade (opcional):** botão **Ativar acessibilidade** (abre os ajustes de acessibilidade do Android) — necessária para o **START** do controle funcionar com a janela **minimizada ou fechada** e para os demais botões chegarem ao Mini Chrome mesmo quando a janela não está com o foco (veja a seção 11). O app funciona normalmente sem ela.
3. Toque em **Concluir**. O app passa para a tela **Iniciar** e não volta mais para a configuração (a não ser que você escolha **Refazer configuração** no menu).

Se o app tiver sido aberto por um **link** (por exemplo, "Abrir com → Mini Chrome") antes de a configuração estar pronta, o link fica guardado e a janela abre nele assim que você tocar em **Concluir**.

## 4. Tela Iniciar (uso normal)

- **Logo do Chrome + "Mini Chrome"**, a frase "Navegador em janela flutuante.", um **botão grande Iniciar** e, abaixo, o estado: **Janela aberta**, **Janela minimizada** ou **Janela fechada**.
- **Iniciar:** abre a janela do Mini Chrome na página inicial (ou restaura a janela/sessão que já estava aberta) e vai para a **home do Android** — a janela fica por cima da home e dos outros apps. Se a permissão de sobrepor ainda não estiver dada, o app avisa e abre os ajustes.
- **☰ Mais opções** (link discreto) abre um cartão com:
  - **Idioma** — volta à escolha de idioma (Português do Brasil, English, Español);
  - **Refazer configuração** — volta à configuração rápida;
  - **Acessibilidade (opcional) · Ativado/Desativado** — abre os ajustes de acessibilidade do Android.
- No rodapé aparece **"Mini Chrome 2.1"** — esse texto é o gatilho do diagnóstico oculto do controle (7 toques, seção 11).
- O botão **Voltar** do Android, no menu ou na configuração aberta a partir do Iniciar, volta para a tela do Iniciar.
- **Notificação "Mini Chrome ativo":** aparece enquanto a janela está aberta ou minimizada, com os botões **Desligar** (fecha a janela e para o serviço, sem confirmação) e **Navegador** (mostra ou restaura a janela). Tocar na notificação abre a tela Iniciar. O texto muda entre "Janela do Mini Chrome aberta." e "Mini Chrome minimizado.".

## 5. A janela do Mini Chrome

Tema escuro com detalhes estilo Chrome, no idioma escolhido. A janela fica por cima dos outros apps (inclusive da home do Android) e não ocupa a tela toda (a menos que você maximize).

### Barra de título (estilo janela do Windows)
- **Logo do Chrome + "Mini Chrome"** à esquerda.
- **—** minimizar: a janela encolhe e some, e vira a **barrinha flutuante** (veja a seção 10).
- **□** maximizar: ocupa a tela inteira respeitando as barras do sistema (status e navegação). Quando maximizada, o botão vira **❐** (restaurar).
- **✕** fechar: pergunta **"Você quer mesmo fechar?"** (veja a seção 10).
- **Arrastar pelo título** (ou pelo logo, ou pelo nome): move a janela. **Duplo toque no título** maximiza/restaura.
- A janela tem animação ao abrir, ao minimizar, ao restaurar e ao fechar.

### Abas (até 5)
- **Barra de abas** logo abaixo do título: cada aba mostra favicon (ou globo), título da página (ou o site) e um **✕** para fechar. A aba ativa fica destacada com a cor de destaque.
- **Botão +** abre uma nova aba (na página inicial). Ao chegar a 5 abas, aparece o aviso **"Máximo de 5 abas. Feche uma para abrir outra."**
- Fechar a última aba **pede confirmação para fechar a janela** (mesma pergunta "Você quer mesmo fechar?"). Fechar uma aba que não é a ativa não muda a página que você está vendo.
- As abas abertas e a aba ativa ficam salvas: se a janela for minimizada e restaurada, ou o app fechar e abrir de novo, elas voltam. O **✕** da barra de título (confirmado) é que limpa a sessão.

### Barra de ferramentas e barra de endereço
- **← voltar**, **→ avançar** (ficam apagados quando não dá para ir), **↻ recarregar** (vira **✕ parar** enquanto a página carrega), **⌂ casinha** (vai para a página inicial), **abas** (mostra o seletor de abas com o contador) e **⋮ menu**.
- **Barra de endereço estilo Chrome**, com os ícones do Chrome original:
  - **cadeado** em páginas `https` (ou **lupa** quando não há endereço seguro);
  - **microfone** — pesquisa por voz (pede a permissão de microfone na primeira vez; usa o reconhecedor de voz do aparelho);
  - **câmera/Lens** — abre o Google Lens (`lens.google.com`) numa aba nova;
  - **estrela** — adiciona/remove a página atual dos **Favoritos** (estrela preenchida quando já é favorita).
- **Digitar na barra:** toque na barra de endereço; o teclado abre na hora e o foco fica no campo. O teclado tem ação **Ir**. **Toque longo** na barra abre a barra de seleção do endereço (Copiar / Colar / Selecionar tudo — seção 7).
  - Texto com ponto e sem espaço, tipo `darkvalues-mm2.pages.dev` ou `site.com/pagina` → abre como `https://…`.
  - Começando com `www.` → ganha `https://`.
  - Texto com espaço ou sem cara de endereço → **busca no Google**.
  - `about:` abre dentro da janela; `http://` e `https://` são aceitos como digitados.
- **Menu ⋮:** **Nova aba**, **Favoritos** (abre o painel de favoritos, com "Nenhum favorito ainda." quando vazio), **Avançar**, **Página inicial**, **Recarregar página**, **Fechar janela** (com confirmação).
- **Linha de progresso** azul de 2 dp logo abaixo da barra de ferramentas enquanto a página carrega.

### Navegação e erros
- **Links:** links normais abrem na própria janela. Links que não são de página (`mailto:`, `tel:`, `intent:`, links de outros apps) são entregues ao Android, que abre o app correspondente; se nenhum app aceitar, aparece "Não foi possível abrir este link em outro app."
- **Erro de carregamento:** no lugar da página aparece **"Não foi possível acessar esta página"**, uma explicação curta (sem conexão, site não encontrado, demora, conexão segura inválida, página parou de responder etc.) e o botão **Tentar novamente**.
- **Botão Voltar do Android** (ou gesto de voltar): fecha a barra de seleção se estiver aberta; senão fecha o menu/painel; senão volta no histórico da página; se não houver para onde voltar, **minimiza** a janela (vira a barrinha).

### Redimensionar
- **Alça de canto:** canto inferior direito, 30 dp, com três risquinhos diagonais. Arraste para mudar largura e altura.
- **Bordas:** as quatro bordas também redimensionam — arraste a borda esquerda/direita para mudar a largura, a de cima/baixo para mudar a altura, e os cantos (além da alça) mudam as duas coisas.
- Tamanho mínimo: **240 × 280 dp**. A janela não sai da tela e não fica menor que isso. Quando maximizada, redimensionar fica desativado.
- **Posição, tamanho e estado maximizado ficam salvos** e voltam na próxima vez que a janela abrir. A janela sempre começa dentro da tela, com margem.

## 6. Enviar arquivos para sites (novo na v2.1)

Quando um site pede um arquivo — o clipe de anexo do ChatGPT, "anexar imagem", um formulário de currículo, etc. — o Mini Chrome:

1. **Esconde a janela** e a deixa sem toque enquanto o seletor do Android está na frente (assim o seletor aparece por cima e a janela não rouba o toque nem o foco).
2. **Abre o seletor de arquivos do Android** (o "Arquivos" do sistema) já filtrado pelo que o site aceita:
   - só imagens (`image/*`) → o seletor mostra só imagens;
   - tipos específicos (ex.: `image/*, application/pdf`) → o seletor mostra esses tipos;
   - qualquer arquivo → todos os arquivos;
   - **vários arquivos** quando o site permite seleção múltipla;
   - **câmera** quando o site pede captura e aceita só imagens (Android 10+): o seletor ganha a opção de tirar foto; a foto vai para a pasta **Pictures/MiniChrome** do aparelho.
3. **Devolve o(s) arquivo(s) ao site** como links `content://` (o site lê o arquivo pelo Android; não é feita cópia nem upload pelo app — o envio é feito pelo próprio site, como no Chrome).
4. **Cancelou?** O site recebe "nenhum arquivo" (`null`) e o botão de anexo continua funcionando — não fica travado.
5. **A janela volta** exatamente onde estava, com o foco, quando o seletor fecha.

Observações:

- Funciona também com o campo de arquivo criado depois que a página carregou (sites de conversa como o ChatGPT, que montam o botão de anexo dinamicamente).
- O app não tem permissão de armazenamento nas versões novas do Android e não precisa: quem entrega o arquivo ao app é o próprio seletor do sistema (o acesso ao arquivo escolhido é concedido pelo Android ao Mini Chrome e repassado ao WebView).
- **Não suportado:** arrastar e soltar arquivos (drag & drop) e colar imagem da área de transferência num site. Para anexar, use o botão de anexo do site.

## 7. Selecionar e copiar texto (novo na v2.1)

O Android não mostra o menu nativo de copiar (o balãozinho "Copiar") de forma confiável numa janela flutuante, então o Mini Chrome tem a **sua própria barra de seleção**:

- **Na página:** toque longo numa palavra. Ela fica selecionada (destacada) e aparece no canto superior direito da página a barra **Copiar · Selecionar tudo · ✕**.
  - **Arraste o dedo** (sem soltar) para estender a seleção até onde quiser; ao soltar, a barra continua lá.
  - **Copiar:** põe o texto selecionado na área de transferência, mostra **"Copiado"** e fecha a barra.
  - **Selecionar tudo:** seleciona o texto todo da página; depois toque em **Copiar**.
  - **✕** (ou o botão Voltar do Android): fecha a barra e limpa a seleção.
- **Na barra de endereço:** toque longo no endereço. Aparece a barra **Copiar · Colar · Selecionar tudo · ✕**.
  - **Copiar:** copia o endereço inteiro.
  - **Colar:** cola o texto da área de transferência no endereço (substitui o trecho selecionado ou o endereço todo).
  - **Selecionar tudo:** seleciona o endereço todo (para apagar ou substituir digitando).
- Trocar de aba, fechar a aba ou fechar a janela fecha a barra e limpa a seleção.
- Páginas com texto normal (artigos, chats, resultados de busca) funcionam; áreas que não são texto selecionável (botões, canvas, campos especiais) podem não responder ao toque longo. Em campos de texto da página, o toque longo posiciona o cursor e seleciona a palavra; para copiar, use a barra.

## 8. Câmera e microfone para sites (novo na v2.1)

- Quando uma página pede **microfone** ou **câmera** (ex.: o botão de voz do ChatGPT, uma chamada de vídeo no navegador), o Mini Chrome verifica a permissão do Android do app:
  - **já permitida** → o site é liberado na hora, sem pergunta;
  - **ainda não permitida** → aparece o pedido do Android ("Permitir que o Mini Chrome grave áudio?" / "tire fotos e grave vídeos?"); a janela fica escondida enquanto o diálogo está na frente e volta depois.
- **Se você permitir:** o site recebe a câmera/microfone. O Android lembra a escolha (pode ser mudada em Configurações → Apps → Mini Chrome → Permissões).
- **Se você negar:** o site recebe a recusa e aparece um aviso no idioma escolhido, por exemplo **"O site pediu acesso ao microfone, mas a permissão foi negada."** (há versões para câmera e para os dois juntos).
- **Outros recursos** pedidos por sites (localização, captura de mídia protegida, tela) continuam sendo negados automaticamente.
- O botão de **microfone da barra de endereço** (pesquisa por voz) usa o mesmo pedido de permissão de microfone do Android, com o aviso "Permita o microfone para usar a pesquisa por voz." se for negado.

## 9. Animações

- **Abrir:** a janela surge com fade + leve zoom (0,86 → 1, 200 ms).
- **Minimizar:** encolhe e some em fade (150 ms) e a **barrinha** aparece animada.
- **Restaurar:** a janela volta com fade + zoom (0,85 → 1, 180 ms).
- **Fechar:** encolhe e some (140 ms) antes de destruir a janela.
- **Barrinha:** aparece e some com animação; o diálogo de confirmação também entra animado.

## 10. Minimizar → barrinha e confirmação de fechar

- Ao minimizar, a janela some (e as abas param de rodar em segundo plano) e aparece uma **barrinha de 212 × 46 dp** com o logo, "Mini Chrome", o contador **"1 aba" / "N abas"** e um **✕**.
- **Toque curto na barrinha:** restaura a janela exatamente onde estava.
- **Arraste a barrinha:** move pela tela (ela fica dentro dos limites da tela, e a posição é lembrada).
- **✕ da barrinha:** pergunta **"Você quer mesmo fechar?"**.
- **✕ da janela:** pergunta **"Você quer mesmo fechar?"**.
- O diálogo ocupa a tela com fundo escurecido e um cartão com o título **"Você quer mesmo fechar?"** e os botões **Cancelar** e **Fechar** — no idioma escolhido:

  | Idioma | Pergunta | Cancelar | Fechar |
  |---|---|---|---|
  | Português do Brasil | Você quer mesmo fechar? | Cancelar | Fechar |
  | English | Do you really want to close? | Cancel | Close |
  | Español | ¿De verdad quieres cerrar? | Cancelar | Cerrar |

- **Cancelar** (ou o botão Voltar do Android) fecha o diálogo e deixa tudo como estava.
- **Fechar** fecha a janela de vez (com animação), **limpa a sessão de abas**, cancela qualquer seletor de arquivo/permissão pendente e desliga o serviço — a barrinha também some. Na próxima vez que você tocar em **Iniciar**, a janela abre na página inicial.
- Com a barrinha na tela, o **START** do controle (com a acessibilidade ligada) também restaura a janela; e o botão **Navegador** da notificação também.

## 11. Controle / gamepad (sem nada sobre isso no app)

O app **não mostra nenhuma tela, botão, ícone ou texto sobre controle** — o suporte é silencioso, para você usar o controle como se fosse o mouse/teclado da janela. Mapeamento:

| Controle | O que faz |
|---|---|
| **START** | Alterna a janela: com a janela aberta, **minimiza** (vira a barrinha); com ela minimizada ou fechada, **abre/restaura**. |
| **D-pad cima / baixo** | Rola a página: **Page Up** / **Page Down** (equivalente às teclas Page Up / Page Down do teclado). |
| **L1 / R1** | Também rolam a página (cima / baixo). |
| **Analógico (stick)** | Move um **cursor de mouse visível** (seta de 28 dp) dentro da janela; ele some sozinho ~3,5 s depois de parar. O analógico esquerdo e o direito funcionam; se o controle enviar o direcional como eixo HAT, ele também move o cursor; eixos **Z/RZ** (gatilhos/segundo analógico em alguns controles) também movem. |
| **A** | **Clica** no ponto onde o cursor está (funciona na página e nos botões da janela: abas, casinha, ⋮ etc.). Se o cursor ainda não estiver visível, o A só faz o cursor aparecer no centro. |
| **B** | **Volta**: fecha a barra de seleção/painéis, volta no histórico; se não houver para onde voltar, minimiza. |
| **X** | Abre/fecha o **menu ⋮**. |
| **Y** | **Nova aba** (na página inicial). |
| **SELECT** | Foca a **barra de endereço** (abre o teclado para digitar). |
| **D-pad esquerda / direita** | **Voltar** / **Avançar** no histórico (quando o campo de endereço não está em foco). |

**O que mudou na v2.1 no controle:**

- Todo botão do controle que chega à janela passa primeiro pelo serviço (`onGamepadKey`), que registra o evento, evita repetição (o mesmo botão com o mesmo tempo de evento não dispara duas vezes, o que causava ações duplicadas) e só então repassa para a janela.
- O serviço de acessibilidade (opcional) agora repassa **todos** os botões do controle (A/B/X/Y/SELECT/L1/R1/D-pad) quando a janela está aberta, e o **START** quando está minimizada/fechada — antes só o START era capturado. Botões que não são de controle (D-pad de teclado físico, volume etc.) não são interceptados, então o app de baixo continua recebendo o teclado normalmente.
- Soltar o botão é consumido sem repetir a ação.

**Detalhe importante do START:** enquanto a janela está aberta e em foco, o próprio app recebe o START e minimiza. Com a janela minimizada (só a barrinha) ou fechada, não existe janela para receber o botão — para o START funcionar nesses casos, ligue a opção **"Acessibilidade (opcional)"** (na configuração ou em **☰ Mais opções**). Com ela ligada, o sistema entrega o START ao Mini Chrome, que então abre ou restaura a janela. Sem ela, o START só minimiza; para abrir/restaurar use o toque na barrinha, o botão Iniciar ou o botão Navegador da notificação.

### Diagnóstico oculto do controle (novo na v2.1)

Se o controle não estiver respondendo e você quiser ver o que está chegando:

1. Na tela **Iniciar**, toque **7 vezes seguidas** no texto **"Mini Chrome 2.1"** do rodapé (o primeiro e o sétimo toque em até 2,5 s). A partir do 4º toque aparecem contadores "3…", "2…", "1…".
2. Aparece no canto inferior esquerdo um painel pequeno, monoespaçado, com:
   - **Diagnostico do controle**;
   - `janela: aberta | minimizada | fechada`, `foco: sim | nao`, `a11y: ligada | desligada`;
   - as últimas 9 linhas de eventos, por exemplo `controle[janela]: KEYCODE_BUTTON_A action=0 t=123456` (ou `controle[acessibilidade]`), `eixos: x=0.90 y=-0.50`, `arquivo: site pediu seletor (...)`, `site pediu permissao: microfone camera`.
3. Use o controle: cada botão/eixo aparece na hora. Se o painel não mostrar nada quando você aperta um botão, o evento não está chegando ao app (controle não conectado, outro app consumindo, ou a janela sem foco e a acessibilidade desligada).
4. Para desligar: 7 toques de novo em "Mini Chrome 2.1". A escolha fica salva; com o diagnóstico desligado, o painel não aparece no resto do app (e some se o serviço for encerrado).

## 12. Navegador padrão (abrir links)

- O app se declara como navegador para links **http** e **https** (intent-filter VIEW + DEFAULT + BROWSABLE).
- Para defini-lo como padrão: **Configurações do Android → Apps → Navegador padrão → Mini Chrome**. Também é possível, ao tocar em um link, escolher **"Abrir com" → Mini Chrome → Sempre** (o caminho varia conforme o Android e a marca).
- Ao abrir um link, o Mini Chrome abre a **janela do navegador diretamente na URL** (vai para a home do Android e mostra a janela por cima). Se a janela já estiver aberta, navega para a URL; se estiver minimizada, restaura e abre o link.
- Se o app ainda não passou pela configuração (primeiro acesso) ou se faltar a permissão de sobrepor, o link é guardado e a janela abre nele depois do **Concluir** / da permissão.
- No Android 12+, o sistema só deixa um app ser "navegador padrão" se ele tiver o intent-filter de navegador — é o caso. Alguns fabricantes (Xiaomi, Samsung, Huawei) usam caminhos diferentes em Configurações; o "Abrir com" no link sempre funciona.

## 13. Cookies, captcha e login

O navegador usa um **WebView real** configurado para se parecer e se comportar como o Chrome:

- **JavaScript** ligado, **DOM storage** ligado, **banco de dados** ligado, zoom e controles normais.
- **Cookies** aceitos, **inclusive de terceiros** (`setAcceptThirdPartyCookies`), e gravados no disco (`flush`) ao pausar e ao fechar a janela — sessões de login continuam nas próximas aberturas.
- **User-agent de Chrome** (o UA do WebView sem "; wv" e sem "Version/4.0"), para os sites não tratarem a janela como navegador embutido.
- **Popups e novas janelas** (`target=_blank`, login com Google/SSO em janela separada, `window.open`): são capturados e abertos como **nova aba** na própria janela.
- **Downloads:** links de download `http`/`https` vão para o **DownloadManager** do Android, na pasta **Downloads**, com o cookie e o user-agent da página. Aparece "Download iniciado: …" ou um aviso de erro.
- **Envio de arquivos:** o botão de anexo dos sites abre o seletor do Android (seção 6).
- **Captcha:** os captchas que funcionam em WebView (caixa "não sou um robô" do reCAPTCHA, hCaptcha, Cloudflare Turnstile em geral) funcionam, porque JS, cookies de terceiros e armazenamento estão ligados. Captchas que exigem o Chrome de verdade ou Custom Tabs (alguns do Google) podem não aparecer — veja as limitações.
- **Login:** logins por formulário (e-mail/senha), por cookies e por popup funcionam. O login do **Google** e alguns logins de terceiros que bloqueiam WebViews (erro "Este navegador ou app pode não ser seguro") não funcionam dentro do WebView — é uma restrição do Google, não do app.
- **Permissões de sites:** câmera e microfone pedidos por páginas são repassados com o pedido de permissão do Android (seção 8); os demais (localização, captura protegida) são negados.

## 14. Idiomas

- Na primeira vez o app pergunta o idioma; depois, para trocar: **☰ Mais opções → Idioma → toque no idioma → Continuar**.
- O idioma vale para a tela Iniciar, a configuração, a janela do navegador, os menus, a barrinha, a confirmação de fechar, a notificação, a barra de seleção e os avisos (erros, toasts, dicas).
- A descrição do serviço de acessibilidade (mostrada pelo Android nas configurações do sistema) está em português, inglês e espanhol.
- Não são traduzidos: o nome "Mini Chrome", os nomes das marcas (Google, YouTube, Roblox, Wikipedia), o painel de diagnóstico oculto e o conteúdo das páginas da internet.

## 15. Dados salvos

Tudo fica só no aparelho, nas preferências do app (SharedPreferences `mini_chrome`):

- `lang` — idioma escolhido; `onboarded` — se a configuração já foi feita;
- `home_url` — página inicial (padrão `https://www.google.com/`);
- `bookmarks` — favoritos (URL + título);
- `br_x`, `br_y`, `br_w`, `br_h`, `br_max` — posição, tamanho e maximizado da janela;
- `mini_x`, `mini_y` — posição da barrinha;
- `br_session` — abas abertas e aba ativa;
- `diag_gamepad` — diagnóstico oculto do controle (ligado/desligado).

Os cookies, o histórico e os dados das páginas ficam no WebView do aparelho, como em qualquer navegador. Os arquivos escolhidos em um site não são copiados pelo app; as fotos tiradas pela câmera do seletor ficam em **Pictures/MiniChrome**.

## 16. Privacidade

- A permissão de internet é usada **só pelo navegador** para abrir as páginas que você digita ou os links.
- Sem contas, sem anúncios e sem coleta de dados pelo app.
- **Sobrepor a outros apps:** necessária para a janela flutuante aparecer por cima dos outros apps.
- **Notificações:** mostram o aviso "Mini Chrome ativo" com os botões Desligar/Navegador.
- **Microfone:** usado só quando você toca no ícone de microfone da barra de endereço (pesquisa por voz) ou quando um site pede microfone e você permite no diálogo do Android.
- **Câmera:** usada só quando um site pede câmera e você permite no diálogo do Android, ou quando você escolhe a opção de tirar foto no seletor de arquivos (a foto vai para Pictures/MiniChrome).
- **Acessibilidade (opcional):** o serviço do Mini Chrome **não lê a tela nem o conteúdo dos outros apps** (`canRetrieveWindowContent="false"`). Ele só filtra botões de controle (START com a janela minimizada/fechada; demais botões só com a janela do Mini Chrome aberta) e os usa para controlar a janela do Mini Chrome. Pode ficar desligado — o app funciona sem ele.

## 17. Limitações reais (o que o app não faz ou faz com ressalvas)

- **Login do Google e sites que bloqueiam WebView.** O Google recusa login em WebViews ("Este navegador ou app pode não ser seguro"). Login por formulário, cookies, popups e SSO de outros sites funcionam; o login Google dentro da janela, não. Alguns captchas que exigem Chrome/Custom Tabs também podem não aparecer.
- **Captcha em WebView** funciona na maioria (reCAPTCHA, hCaptcha, Turnstile), mas não há garantia para todos os sites: a detecção de WebView muda de site para site.
- **Envio de arquivos:** funciona pelo botão de anexo do site (input file). **Arrastar e soltar** arquivos e **colar imagem** da área de transferência não são suportados. O arquivo é lido pelo site direto do local onde está (não é copiado pelo app); se você apagar o arquivo durante o envio, o envio falha.
- **Câmera pelo seletor de arquivos:** só no Android 10+ (API 29), só quando o site pede captura e aceita apenas imagens, e depende de existir um app de câmera que aceite gravar a foto no endereço indicado. Se não houver app de câmera compatível, o seletor de arquivos continua aparecendo normalmente.
- **Câmera/microfone de sites** dependem da sua permissão do Android e do suporte do WebView do aparelho. Se você negar, o site fica sem acesso (e é avisado com um toast). Localização e captura de tela de sites continuam negadas.
- **Seleção de texto:** usa a barra própria do Mini Chrome (o menu nativo do Android não funciona bem em janela flutuante). Páginas com texto não selecionável (canvas, imagens, botões) podem não responder ao toque longo; campos de texto especiais de alguns sites podem selecionar de forma diferente. "Selecionar tudo" pega o texto do corpo da página.
- **START com a janela minimizada/fechada depende da acessibilidade opcional.** Sem ela, o START só minimiza a janela aberta e os botões só chegam quando a janela está com o foco. Com a janela fechada e a acessibilidade desligada, o START não faz nada (use o botão Iniciar ou um link).
- **Controle:** o analógico é tratado como "mouse" (cursor + A clica); não há rolagem por gesto nem teclado virtual pelo controle, e o mapeamento dos botões pode variar conforme o controle (alguns mandam o direcional como eixo HAT em vez de D-pad; nomes de botões como L1/R1/L2/R2 mudam entre marcas). Em alguns aparelhos, o sistema pode não entregar o START a um serviço de acessibilidade com a tela bloqueada ou em apps que capturam o botão. O painel de diagnóstico oculto (7 toques em "Mini Chrome 2.1") ajuda a ver o que está chegando.
- **O app não é um "navegador padrão" completo do Android 12+.** Ele tem o intent-filter de navegador e aparece na lista de navegador padrão, mas não usa a RoleManager (a tela de "Navegador padrão" do sistema varia por fabricante); o "Abrir com → Sempre" no link funciona em qualquer aparelho.
- **Alguns apps escondem overlays.** No Android 12+ um app pode pedir ao sistema para ocultar sobreposições (apps de banco e alguns jogos fazem isso). Nesses apps a janela do Mini Chrome some enquanto eles estiverem em primeiro plano.
- **O teclado pode cobrir a parte de baixo da janela.** A janela pede `adjustResize`, mas como é uma sobreposição flutuante o Android nem sempre encolhe a janela. Se o campo de endereço ou o conteúdo ficar atrás do teclado, arraste a janela pelo título para cima.
- **Desempenho com várias abas:** cada aba é um WebView de verdade. Até 5 abas abertas consomem memória e processamento; a janela pausa as abas em segundo plano quando minimizada e limita a 5 abas. Se o celular estiver lento, feche abas que não está usando.
- **Downloads:** só `http`/`https`, e vão para a pasta Downloads pelo DownloadManager (aparecem na notificação do sistema). Tipos que o DownloadManager não trata mostram "Downloads deste tipo não são suportados no Mini Chrome."
- **Links de outros apps abrem fora da janela** (no app correspondente), não dentro dela.
- **Depende do Android System WebView** (componente do Chrome/Android). Se ele estiver desatualizado ou desativado no aparelho, as páginas não carregam; a janela mostra "Não foi possível criar a página (WebView indisponível neste aparelho).".
- **Android 8+ (API 26).** Em versões antigas não instala.
- **Traduções:** inglês e espanhol cobrem todos os textos do app; marcas, o painel de diagnóstico oculto e o conteúdo dos sites ficam no original.
- **Sem emulador ou celular no ambiente de desenvolvimento:** a validação foi feita com build real, `apksigner`, `aapt2`, testes JVM e testes Robolectric (Android simulado na JVM, com WebView do Robolectric). **Não foi testado em aparelho físico nesta entrega.** Em particular, só podem ser confirmados num celular de verdade: o seletor de arquivos do sistema abrindo por cima da janela e devolvendo o arquivo ao site (ChatGPT), o diálogo de permissão de câmera/microfone do Android, o toque longo e o arrastar para selecionar texto na tela, a câmera do seletor e o controle físico (mapeamento real dos botões). Os testes Robolectric cobrem o caminho do código: `onShowFileChooser` → Activity transparente → `onActivityResult` (Uri único, múltiplos via ClipData e cancelado), pedido de permissão → `onRequestPermissionsResult` (concedido, negado e já concedido), barra de seleção → Copiar/Colar, botões do controle no serviço e painel de diagnóstico.
- **App não oficial**, feito por fãs; sem ligação com o Google/Chrome.

## 18. Código-fonte, build e testes

```
mini-chrome/                    # raiz deste repositório
├── AndroidManifest.xml        # VIEW http/https (BROWSABLE), OverlayService (specialUse), KeyAccessibilityService,
│                              # FileChooserActivity e PermissionActivity (transparentes), permissões (inclui CAMERA)
├── build.sh                   # aapt2 + javac + d8 + zipalign + apksigner → ../MiniChrome-v2.1-debug.apk
├── debug.keystore             # keystore debug
├── res/                       # ícone mipmap (estilo Chrome), textos da notificação, tema, acessibilidade (pt/en/es)
├── src/com/thedarkone/minichrome/
│   ├── StartActivity.java     # tela Iniciar, primeiro acesso (idioma + configuração), links (VIEW), menu, gatilho do diagnóstico
│   ├── OverlayService.java    # serviço em primeiro plano: janela, barrinha, animações, confirmação, notificação,
│   │                          # seletor de arquivos, permissões de sites, controle (janela + acessibilidade), diagnóstico
│   ├── BrowserWindow.java     # janela Chrome: título, abas, barra de endereço com ícones, menu, WebView, controle, cursor,
│   │                          # bordas, barra de seleção/cópia, onShowFileChooser, onPermissionRequest
│   ├── FileChooserSpec.java   # lógica pura: tipos aceitos pelo site → tipos do seletor, múltiplos, captura
│   ├── FileChooserHelper.java # monta o Intent do seletor (ACTION_GET_CONTENT) e abre a Activity transparente
│   ├── FileChooserActivity.java # Activity transparente: seletor (ou câmera) → devolve Uri(s) ao WebView
│   ├── FileChooserBridge.java # guarda o callback pendente do WebView (e cancela com null)
│   ├── PermissionHelper.java / PermissionActivity.java / PermissionBridge.java # diálogo de permissão do Android
│   ├── SelectionScripts.java  # scripts JS de seleção (palavra, estender, selecionar tudo, ler, limpar) e parser JSON
│   ├── MiniBar.java           # barrinha flutuante quando a janela está minimizada
│   ├── ConfirmDialog.java     # diálogo "Você quer mesmo fechar?" (pt/en/es)
│   ├── KeyAccessibilityService.java  # opcional: START com a janela minimizada/fechada + botões do controle com a janela aberta
│   ├── MouseCursorView.java   # cursor de mouse desenhado para o analógico
│   ├── BrowserGeometry.java   # lógica pura da geometria (mover, redimensionar por borda/canto, maximizar, limites)
│   ├── AddressBar.java        # lógica pura da barra de endereço (URL x busca, exibição, esquema)
│   ├── Settings.java          # preferências (idioma, página inicial, favoritos, geometria, sessão, diagnóstico)
│   ├── L.java                 # dicionário pt-BR / English / Español (87 textos) e helpers
│   ├── Ui.java                # paleta e construtores de views
│   ├── IconView.java          # ícones vetoriais em Canvas (lupa, microfone, câmera/Lens, estrela, abas, ⋮, casinha, cadeado, etc.)
│   ├── ChromeLogo.java, ChromeLogoView.java  # logo redondo estilo Chrome
├── test/BrowserLogicTest.java         # testes JVM (geometria, barra de endereço, idiomas, FileChooserSpec, SelectionScripts)
├── test-robolectric/UiSmokeTest.java  # testes Robolectric (telas, janela, controle, foco, diálogo, serviço, acessibilidade,
│                                      # seletor de arquivos, permissões de sites, seleção/cópia, diagnóstico)
└── tools/run-tests.sh                 # roda os testes JVM e Robolectric (sem Gradle)
```

**Compilar:** `./build.sh` na raiz do repositório (precisa do Android SDK em `$ANDROID_SDK_ROOT`, por padrão `/workspace/android-sdk`, com a plataforma `android-35` e `build-tools/35.0.0`; em máquina ARM64 o script usa `qemu-x86_64-static` para o aapt2/zipalign). Gera `../MiniChrome-v2.1-debug.apk` (versionCode 4, versionName 2.1); use `OUT=caminho/app.apk ./build.sh` para escolher o destino. O `debug.keystore` é criado na primeira compilação e não vai para o repositório.

**Testes** (rode `./tools/run-tests.sh` depois do `./build.sh`, porque o build limpa a pasta `build/`):

- `test/BrowserLogicTest.java` — **199 verificações OK** na JVM: geometria da janela (posição inicial, mover, redimensionar, limites da tela, tamanho mínimo, maximizar/restaurar, minimizar, paisagem e tela pequena, redimensionar pelas 4 bordas e pelo canto, maximizado ignora redimensionar), barra de endereço (`site.com` → https, `www.` → https, busca no Google, `about:`, exibição sem esquema, host, esquema, página inicial padrão Google), dicionário de idiomas (chaves presentes nos 3 idiomas, normalização de códigos), **FileChooserSpec** (null/vazio → `*/*`, `image/*` sozinho não usa EXTRA_MIME_TYPES, captura só com imagem, lista mista → `*/*` + EXTRA_MIME_TYPES, extensões `.jpg/.PNG/.mp4/mp3`, parâmetros `;q=0.9`, duplicados, inválidos, `image/x-*` → `image/*`, docx) e **SelectionScripts** (scripts de palavra/estender/selecionar tudo/ler/limpar com coordenadas e âncora; parser JSON com escapes, `\uXXXX`, vazio, `null`, texto puro).
- `test-robolectric/UiSmokeTest.java` — **32 testes OK** com Robolectric (Android simulado na JVM, com os recursos binários do APK):
  1. `languageDictionaryCoversAllKeys` — dicionário com todas as chaves (87) e traduções não vazias;
  2. `languageSwitchesUiTexts` — troca de idioma nos textos e nos campos;
  3. `settingsLanguageOnboardingAndHomePage` — idioma normalizado, primeiro acesso, página inicial e favoritos;
  4. `startActivityFirstRunAsksLanguage` — primeira vez mostra "Escolha o seu idioma" e os três idiomas;
  5. `startActivitySetupThenStart` — configuração rápida em inglês e depois a tela Iniciar;
  6. `startActivityMenuHasLanguageAndSetup` — menu Mais opções com Idioma, Refazer configuração e Acessibilidade;
  7. `startButtonOpensBrowserAndGoesHome` — Iniciar dispara o serviço e vai para a home;
  8. `startActivityViewIntentOpensUrl` — link `https` abre a janela na URL;
  9. `startActivityViewIntentBeforeSetupKeepsUrl` — link antes da configuração fica guardado e abre depois;
  10. `confirmDialogTextsInAllLanguages` — "Você quer mesmo fechar?" nos 3 idiomas e Voltar cancela;
  11. `miniBarBuildsAndNotifies` — barrinha com contador de abas e ✕ acessível ("Fechar navegador");
  12. `browserSettingsGeometryAndSessionRoundTrip` — geometria e sessão salvas e restauradas;
  13. `browserWindowTabsAndControls` — abas, limite de 5, fechar última aba pede confirmação, navegação;
  14. `browserWindowChromeIconsAndFocus` — ícones do Chrome, dica da barra, foco no campo e UA de Chrome sem "; wv";
  15. `browserWindowGamepad` — START, analógico (MotionEvent de joystick) movendo o cursor, D-pad cima/baixo (Page Up/Down), A, B, X, Y;
  16. `keyAccessibilityStartKey` — filtro do START e estado do serviço de acessibilidade;
  17. `overlayServiceFlow` — flags e `softInputMode` da janela, foco na barra após o toque, minimizar/restaurar, confirmação em pt, cancelar e confirmar (desliga o serviço), STOP;
  18. `browserWindowFileChooserReturnsCallback` — WebView com acesso a conteúdo/arquivos; `onShowFileChooser` sem serviço conclui com `null` e avisa (site não trava);
  19. `browserWindowFileChooserDelegatesToHost` — a janela repassa callback, tipos aceitos, múltiplos e captura ao host;
  20. `browserWindowSitePermissionCallbacks` — padrão nega; com host repassa pedido e cancelamento;
  21. `fileChooserHelperBuildsPickerIntent` — ACTION_GET_CONTENT + CATEGORY_OPENABLE, tipo, EXTRA_MIME_TYPES e EXTRA_ALLOW_MULTIPLE;
  22. `fileChooserBridgeCancelsPreviousRequest` — pedido anterior cancelado com `null`, id vencido ignorado, cancelPending;
  23. `overlayServiceFileChooserReturnsUris` — fluxo completo: janela escondida e sem toque/foco → Activity transparente → seletor do sistema → 2 arquivos via ClipData → janela volta e site recebe os Uris;
  24. `overlayServiceFileChooserCancelledReturnsNull` — cancelar devolve `null`; fechar o serviço com pedido pendente também;
  25. `overlayServiceSitePermissionGrantedAndDenied` — microfone + câmera → diálogo do Android com RECORD_AUDIO/CAMERA; concedido libera e mostra a janela; negado nega e avisa;
  26. `overlayServiceSitePermissionAlreadyGrantedAndUnsupported` — permissão já concedida libera na hora sem Activity; recurso não suportado é negado; cancelamento do WebView conclui o pendente;
  27. `browserWindowSelectionCopyAndAddressBar` — barra de seleção da página, Copiar → área de transferência + "Copiado", Selecionar tudo, Voltar só esconde a barra, toque longo no endereço → Colar, ✕, fechar aba/destruir com seleção aberta;
  28. `browserWindowGamepadExtras` — SELECT foca o endereço, eixos Z/RZ movem o cursor, L1/R1/PAGE_UP/PAGE_DOWN;
  29. `keyAccessibilityGamepadButtonDetection` — botões de controle reconhecidos com e sem origem, D-pad de teclado ignorado, nada acontece com o serviço desligado;
  30. `overlayServiceGamepadTogglesWindowAndDeduplicates` — START alterna janela (janela e acessibilidade), dedup do mesmo evento, botões ignorados com janela minimizada, SELECT/X pelo serviço;
  31. `overlayServiceDiagnosticPanel` — painel oculto aparece com o diagnóstico ligado, registra o evento do controle, some ao desligar;
  32. `startActivityVersionTapTogglesDiagnostic` — 6 toques não ativam, 7 ativam, mais 7 desativam, e o menu não fala de controle.

Os testes acharam e ajudaram a corrigir bugs reais antes das entregas (botão do menu duplicado, fechamento de aba não ativa, na v2 o `requestFocus` na raiz que roubava o foco do campo de endereço, e na v2.1 o `image/x-*` do FileChooserSpec e o formato do número no script de seleção).

**Validação do APK (v2.1):**

- `apksigner verify --verbose` → `Verifies`; assinatura v2 e v3 ok (CN=Android Debug).
- `aapt2 dump badging` → `package: name='com.thedarkone.minichrome' versionCode='4' versionName='2.1'`, `minSdkVersion:'26'`, `targetSdkVersion:'35'`, `application-label:'Mini Chrome'`, `launchable-activity: com.thedarkone.minichrome.StartActivity`; permissões `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`, `INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, `CAMERA`, `WRITE_EXTERNAL_STORAGE`/`READ_EXTERNAL_STORAGE` (maxSdk 28); `uses-feature` não obrigatórias: `android.hardware.camera`, `android.hardware.camera.autofocus`, `android.hardware.microphone`, `android.hardware.touchscreen`.
- Manifesto (xmltree): `StartActivity` com `ACTION_MAIN/LAUNCHER` e `ACTION_VIEW` + `DEFAULT` + `BROWSABLE` + `http`/`https`; `OverlayService` `exported=false`, `foregroundServiceType=specialUse` com subtipo; `KeyAccessibilityService` `exported=true` com `BIND_ACCESSIBILITY_SERVICE`, intent-filter `AccessibilityService` e meta-data `android.accessibilityservice`; `FileChooserActivity` e `PermissionActivity` `exported=false`, `taskAffinity=""`, `excludeFromRecents=true`, tema transparente (`TransparentTheme`).
- 13 arquivos no APK. Tamanho: **140.256 bytes (137 KB)**. SHA-256: `4594d2c74582348cac960158c05e73f72a8c7286ff53d1d05fcc3e900539e233`.

---

**Mini Chrome 2.1** · app não oficial, sem ligação com o Google/Chrome.
