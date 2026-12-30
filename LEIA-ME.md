# Mini Chrome — LEIA-ME (v2.3)

App Android (Android 8 ou mais novo) que é **só um navegador em janela flutuante**: a tela inicial tem um botão grande **Iniciar** e, ao tocar nele, abre **apenas a janela do navegador** (estilo janela do Windows) por cima da home do Android e dos outros apps. A janela tem barra de título com minimizar, maximizar/restaurar e fechar, arrastar pelo título, **redimensionar pelas quatro bordas e pelo canto**, abas, barra de endereço com os **ícones do Chrome**, animações de abrir/fechar/minimizar/restaurar, vira uma **barrinha** quando minimizada e pede confirmação **"Você quer mesmo fechar?"** (no idioma escolhido) ao tocar no **✕**. Também pode ser definido como **navegador padrão** para abrir links, e funciona com **controle (gamepad)** sem mostrar nada sobre isso na interface.

**Novidade da v2.3 (otimização — tudo o que você usa continua igual):** o app agora **para de verificar coisas quando não precisa** (rotação só a cada 5 s como reserva, e só com janela aberta e tela ligada; transferências só enquanto há download baixando), **pausa os WebViews com a tela apagada** e retoma ao acender, usa **um pool único de 3 threads em segundo plano** em vez de criar uma thread nova por consulta, mantém **cache em memória** do histórico de buscas, da lista de transferências e das senhas descriptografadas, **destrói WebViews de abas fechadas e de pop-ups** (removendo antes a interface JavaScript), **copia arquivos grandes de upload em segundo plano com progresso**, atualiza o painel de Transferências **só na linha que mudou** (sem recriar a lista), limpa uploads temporários antigos e o APK foi **minificado com R8 e otimizado com aapt2** — ficou **24,7 KB menor (−14,7%)** e o código ficou **28% menor**. Números antes/depois no `CHANGELOG.md`.
**Novidades da v2.2 (continuam todas):** agora dá para abrir **várias janelas flutuantes ao mesmo tempo** (até 4), cada uma com as suas abas, posição, tamanho e a sua barrinha quando minimizada; a janela **continua visível e utilizável quando a tela gira** (ex.: ao entrar num jogo do Roblox que deita a tela); **enviar arquivos e imagens para sites** não fecha mais a janela nem entrega arquivo vazio (o arquivo é copiado para o app e entregue por um provedor próprio); a barra de endereço mostra **sugestões de pesquisa estilo Chrome** (histórico + sugestões do Google, com setas e toque); **copiar texto** foi reforçado (seleção por toque longo, item **Selecionar texto** no menu ⋮ e "Selecionar tudo"); há uma tela de **Transferências** (downloads com progresso, abrir, remover, limpar) e um **gerenciador de senhas** próprio (preencher e salvar com confirmação, criptografado) além do **login do Google** que passa a abrir no navegador do sistema.

- **APK:** `MiniChrome-v2.3-debug.apk` (gerado ao lado da pasta do projeto; debug assinado, 144.179 bytes, versionCode 6 / versionName 2.3)
- **Código-fonte:** pasta `mini-chrome/` do repositório
- **Pacote:** `com.thedarkone.minichrome`
- **Nome do app:** Mini Chrome (ícone e nome na tela inicial)
- **Android:** mínimo 8.0 (API 26), alvo API 35 (Android 15)
- **Idiomas:** Português do Brasil, English e Español (126 textos no dicionário)
- **SHA-256 do APK:** `7546c76b2c7990a95b5e26dccbfed8649b17254560969b498615c163ae57206b`

---

## 1. O que mudou na v2.3
- **Menos verificações em segundo plano (CPU/bateria):** a checagem de rotação da tela rodava a cada 0,8 s para sempre (75 vezes por minuto) mesmo sem janela aberta. Agora quem detecta a rotação é o **aviso do próprio Android** (`DisplayManager.DisplayListener` + `onConfigurationChanged`); o relógio é só uma **reserva a cada 5 s** (12/min) e só funciona com o serviço ativo, a **tela ligada** e **pelo menos uma janela aberta**. Sem janela ou com a tela apagada: **0 verificações/min**. A lista de **Transferências** só é consultada a cada 1 s enquanto o painel está aberto **e** há download em andamento; quando tudo terminou, quem avisa é o próprio gerenciador de downloads (**0 consultas/min**).
- **Tela apagada pausa tudo:** ao apagar a tela, o app cancela a reserva de rotação, **pausa os WebViews** das janelas visíveis e ignora avisos de tela; ao acender, **retoma** os WebViews, reconfere a tela e reagenda a reserva. Janelas restauradas com a tela apagada já nascem pausadas. O receptor é desligado quando a última janela fecha.
- **Transferências atualizam só a linha que mudou:** antes o painel era remontado inteiro a cada ~0,7 s; agora ele só é remontado quando entra/sai uma linha ou muda o status/nome, e o progresso reescreve **apenas o texto alterado** (benchmark: 21,9–30,8 ms → 1,2–1,6 ms por atualização; 145 views recriadas → 0, só 1 texto reescrito).
- **Segundo plano organizado:** sugestões de pesquisa, busca de senhas salvas e limpeza de arquivos usam **um pool fixo de 3 threads** (antes era uma thread nova a cada consulta; 200 threads novas custam 86,5–96,5 ms contra 5,0–6,7 ms do pool).
- **Caches em memória:** histórico de buscas, lista de transferências e a lista de senhas descriptografadas (com a chave) ficam em memória e só são relidos quando o valor salvo muda. Ganhos medidos: histórico ~20–30x, transferências ~110x, senhas ~1300–1700x mais rápido.
- **WebViews liberados:** abas fechadas removem a interface JavaScript `MC` antes de `destroy()`; WebViews temporários de pop-up são destruídos depois de capturar o endereço; trocar de aba pausa a aba antiga e retoma a nova; listeners e clientes são limpos no fechamento.
- **Uploads grandes sem travar a tela:** arquivos até 64 KB continuam sendo copiados na hora; os maiores são copiados em segundo plano com progresso a cada 64 KB e um aviso "Copiando arquivo… N%" no seletor (atualizado no máximo a cada 0,4 s). O site só recebe a resposta quando todas as cópias terminam.
- **JSON e senhas fora da thread principal:** sugestões, salvar senha depois do login e procurar senha salva para a página rodam em segundo plano e voltam para a interface pelo `Handler` principal.
- **Uploads temporários limpos:** ao iniciar, o app apaga da pasta de uploads arquivos com mais de 24 h e limita a pasta a 200 MB (em segundo plano).
- **Animações:** um único interpolador é compartilhado por todas as animações (nada alocado por abertura/fechamento).
- **APK menor:** minificação com **R8** (mantendo só os construtores dos componentes do manifesto, os métodos `@JavascriptInterface` e os atributos que o app lê por reflexão) e otimização de recursos do **aapt2** (`--shorten-resource-paths --collapse-resource-names --enable-sparse-encoding`), seguido de `zipalign` e assinatura. APK: 168.928 → **144.179 bytes**; `classes.dex`: 249.596 → **179.088 bytes**.
- **Sem regressão nas rotinas puras:** `BrowserGeometry.refit`, JSON de transferências, histórico e sugestões ficaram iguais (dentro da margem de erro do benchmark).

### Novidades da v2.2 (mantidas)

- **Envio de arquivos corrigido:** ao escolher uma imagem/arquivo num site, o conteúdo é **copiado para o cache do app** com o nome e o tipo originais e entregue ao WebView por um **provedor de arquivos próprio** (`MiniFilesProvider`, `content://com.thedarkone.minichrome.files/...`, com permissão de leitura). Antes o site recebia um link temporário que podia chegar vazio; agora o site lê um arquivo real e completo. A janela **não some mais**: fica guardada enquanto o seletor está na frente e **volta visível e com foco** (o toque é reativado) assim que a escolha termina. Vários arquivos continuam funcionando, e a câmera do seletor também.
- **Sugestões de pesquisa estilo Chrome:** ao digitar na barra de endereço aparece uma lista dentro da janela com o **histórico de buscas** e **sugestões do Google** (serviço de sugestões do Google, atualizado enquanto digita, com atraso curto). Dá para navegar com as **setas ↑/↓** do teclado, escolher com **toque** ou **Enter**, e há a opção **"Limpar histórico"** no fim da lista. Endereços (com ponto, `https://`, `site.com`) não abrem sugestões; texto normal abre.
- **Copiar texto reforçado:** o toque longo na página usa a seleção do próprio Mini Chrome (JavaScript), com barra **Copiar · Selecionar tudo · ✕**; se o toque longo não pegar uma palavra (títulos, blocos, layouts modernos), o app seleciona o parágrafo/linha no ponto tocado. Novo item **"Selecionar texto"** no menu **⋮**: toque nele e depois toque no texto que quer copiar. Se não houver texto no ponto, aparece "Nenhum texto encontrado aqui." A seleção nativa do WebView (que atrapalhava na janela flutuante) continua bloqueada.
- **Transferências (downloads):** novo painel no menu **⋮ → Transferências** com a lista de downloads: ícone, **nome**, **tamanho/progresso/data**, botões **Abrir** (quando concluído) e **Remover**, além de **Abrir pasta** (abre a pasta Downloads do aparelho), **Limpar lista** e **✕**. A lista se atualiza sozinha (a cada 1 s e só enquanto há download em andamento, na v2.3) e fica salva entre aberturas. Vazio mostra "Nenhuma transferência.".
- **Gerenciador de senhas e login:** o Mini Chrome detecta formulários de login nas páginas e mostra uma **barrinha de senha** no rodapé da janela: **"Preencher"** (quando já há senha salva para o site) ou **"Salvar senha"** (depois de você digitar e enviar o login). As senhas ficam **criptografadas com AES-GCM**, com a chave no **Android Keystore** do aparelho (alias `mc_pass_key`; se o aparelho não tiver Keystore, é usada uma chave AES aleatória guardada ofuscada nas preferências). O menu **⋮ → Senhas salvas** lista os sites/usuários (a senha nunca é mostrada), permite **Remover** e também tem **"Salvar senha desta página"** para salvar manualmente o que está preenchido. **Login do Google:** endereços de login do Google (`accounts.google.com` e afins) são abertos automaticamente no **navegador do sistema** (Chrome), com o aviso "Abrindo login do Google no navegador do sistema…", porque o Google bloqueia login dentro de WebViews.
- **Várias janelas flutuantes:** menu **⋮ → Nova janela** e link **"＋ Nova janela"** na tela Iniciar. Até **4 janelas** ao mesmo tempo; cada uma tem as suas **abas**, o seu **tamanho e posição** (a nova abre em cascata, um pouco deslocada e menor), o seu botão de minimizar/maximizar/fechar e a sua **barrinha** quando minimizada (empilhadas). Fechar uma janela **não fecha as outras**; a última é que desliga o serviço. Tocar numa janela a traz para a frente e dá o foco; o **controle** age na janela ativa (o START minimiza/restaura a janela ativa). As abas de cada janela são salvas e restauradas. Ao tentar abrir a quinta aparece "Limite de 4 janelas abertas. Feche uma para abrir outra.".
- **Rotação da tela corrigida:** o serviço agora acompanha as mudanças de tela (lista do `DisplayManager` + verificação periódica a cada 0,8 s) e **recalcula a posição e o tamanho de todas as janelas** (inclusive as maximizadas e as barrinhas) ao deitar/levantar a tela, sem recriar o WebView (a página não recarrega). A janela nunca fica fora da área visível; em modo imersivo (jogos) ela continua aparecendo e utilizável.
- **Estabilidade:** abrir menu/favoritos/abas/senhas/transferências fecha os outros painéis; o botão Voltar fecha primeiro sugestões/transferências/senhas; pedidos de arquivo pendentes expiram em 3 minutos; downloads atualizados por receiver do sistema; exceções protegidas no serviço.

A v2.1 já tinha: envio de arquivos pelo seletor, câmera e microfone para sites, barra de seleção/cópia, controle revisado e diagnóstico oculto. A v2.0 já tinha: só o navegador (sem bolinha, Valores, Trade, Miras ou DarkValues), tela Iniciar limpa, primeiro acesso com idioma + configuração rápida, navegador padrão, redimensionar pelas 4 bordas/canto, foco e teclado corrigidos, ícones do Chrome, animações, confirmação de fechar, WebView com cookies/popups/downloads.

## 2. Como instalar

1. Envie o APK para o celular (ou baixe direto nele).
2. Abra o arquivo e permita "instalar apps desconhecidos" para o app de onde veio o arquivo (Gerenciador de Arquivos, Chrome etc.).
3. Toque em **Instalar**. É um APK de teste (debug), então o Android pode pedir confirmação extra.
4. Se você tinha a v1.x, a v2.0, a v2.1 ou a v2.2 instalada, a atualização por cima deve funcionar (mesma assinatura de debug); se o Android reclamar, desinstale a versão antiga e instale a v2.3.

## 3. Primeira vez: idioma + configuração rápida

Ao abrir o Mini Chrome pela primeira vez:

1. **Escolha o seu idioma** — cartões com bandeira: **Português (Brasil)**, **English** ou **Español**. Toque no idioma e em **Continuar**. Todos os textos do app passam a usar o idioma escolhido. Dá para mudar depois em **☰ Mais opções → Idioma**.
2. **Configuração rápida** — quatro cartões:
   - **Sobrepor a outros apps:** mostra **Permitido** ou **Pendente** e o botão **Permitir sobreposição**, que abre os ajustes do Android. Ligue **"Permitir sobrepor a outros apps"** para o Mini Chrome e volte.
   - **Notificações:** no Android 13 ou mais novo, o botão pede a permissão (é ela que mostra o aviso "Mini Chrome ativo", que mantém a janela ligada). Em Androids mais antigos aparece "Não precisa neste Android".
   - **Página inicial:** **Google (padrão)**, **YouTube**, **Roblox** ou **Wikipedia**. É a página que abre com a janela (botão Iniciar, casinha ⌂, novas abas e a tecla Y do controle).
   - **Acessibilidade (opcional):** botão **Ativar acessibilidade** (abre os ajustes de acessibilidade do Android) — necessária para o **START** do controle funcionar com a janela **minimizada ou fechada** e para os demais botões chegarem ao Mini Chrome mesmo quando a janela não está com o foco (veja a seção 13). O app funciona normalmente sem ela.
3. Toque em **Concluir**. O app passa para a tela **Iniciar** e não volta mais para a configuração (a não ser que você escolha **Refazer configuração** no menu).

Se o app tiver sido aberto por um **link** (por exemplo, "Abrir com → Mini Chrome") antes de a configuração estar pronta, o link fica guardado e a janela abre nele assim que você tocar em **Concluir**.

## 4. Tela Iniciar (uso normal)

- **Logo do Chrome + "Mini Chrome"**, a frase "Navegador em janela flutuante.", um **botão grande Iniciar** e, abaixo, o estado: **Janela aberta**, **Janela minimizada** ou **Janela fechada**.
- **Iniciar:** abre a janela do Mini Chrome na página inicial (ou restaura as janelas/sessões que já estavam abertas) e vai para a **home do Android** — a janela fica por cima da home e dos outros apps. Se a permissão de sobrepor ainda não estiver dada, o app avisa e abre os ajustes.
- **＋ Nova janela:** link discreto abaixo do Iniciar que abre o Mini Chrome já com **mais uma janela flutuante** (além da que já estiver aberta; se não houver nenhuma, é a primeira). Veja a seção 10.
- **☰ Mais opções** (link discreto) abre um cartão com:
  - **Idioma** — volta à escolha de idioma (Português do Brasil, English, Español);
  - **Refazer configuração** — volta à configuração rápida;
  - **Acessibilidade (opcional) · Ativado/Desativado** — abre os ajustes de acessibilidade do Android.
- No rodapé aparece **"Mini Chrome 2.3"** — esse texto é o gatilho do diagnóstico oculto do controle (7 toques, seção 13).
- O botão **Voltar** do Android, no menu ou na configuração aberta a partir do Iniciar, volta para a tela do Iniciar.
- **Notificação "Mini Chrome ativo":** aparece enquanto há janela aberta ou minimizada, com os botões **Desligar** (fecha todas as janelas e para o serviço, sem confirmação) e **Navegador** (mostra ou restaura a janela ativa). Tocar na notificação abre a tela Iniciar. O texto muda entre "Janela do Mini Chrome aberta." e "Mini Chrome minimizado.".

## 5. A janela do Mini Chrome

Tema escuro com detalhes estilo Chrome, no idioma escolhido. A janela fica por cima dos outros apps (inclusive da home do Android) e não ocupa a tela toda (a menos que você maximize).

### Barra de título (estilo janela do Windows)
- **Logo do Chrome + "Mini Chrome"** à esquerda.
- **—** minimizar: a janela encolhe e some, e vira a **barrinha flutuante** daquela janela (veja a seção 12).
- **□** maximizar: ocupa a tela inteira respeitando as barras do sistema (status e navegação). Quando maximizada, o botão vira **❐** (restaurar).
- **✕** fechar: pergunta **"Você quer mesmo fechar?"** (veja a seção 12) e fecha **apenas esta janela**.
- **Arrastar pelo título** (ou pelo logo, ou pelo nome): move a janela. **Duplo toque no título** maximiza/restaura.
- A janela tem animação ao abrir, ao minimizar, ao restaurar e ao fechar.
- **Tocar numa janela** a traz para a frente e dá o foco (útil com várias janelas abertas).

### Abas (até 5 por janela)
- **Barra de abas** logo abaixo do título: cada aba mostra favicon (ou globo), título da página (ou o site) e um **✕** para fechar. A aba ativa fica destacada com a cor de destaque.
- **Botão +** abre uma nova aba (na página inicial). Ao chegar a 5 abas, aparece o aviso **"Máximo de 5 abas. Feche uma para abrir outra."**
- Fechar a última aba **pede confirmação para fechar a janela** (mesma pergunta "Você quer mesmo fechar?"). Fechar uma aba que não é a ativa não muda a página que você está vendo.
- As abas abertas e a aba ativa de **cada janela** ficam salvas: se a janela for minimizada e restaurada, ou o app fechar e abrir de novo, elas voltam. O **✕** da barra de título (confirmado) é que limpa a sessão daquela janela.

### Barra de ferramentas e barra de endereço
- **← voltar**, **→ avançar** (ficam apagados quando não dá para ir), **↻ recarregar** (vira **✕ parar** enquanto a página carrega), **⌂ casinha** (vai para a página inicial), **abas** (mostra o seletor de abas com o contador) e **⋮ menu**.
- **Barra de endereço estilo Chrome**, com os ícones do Chrome original:
  - **cadeado** em páginas `https` (ou **lupa** quando não há endereço seguro);
  - **microfone** — pesquisa por voz (pede a permissão de microfone na primeira vez; usa o reconhecedor de voz do aparelho);
  - **câmera/Lens** — abre o Google Lens (`lens.google.com`) numa aba nova;
  - **estrela** — adiciona/remove a página atual dos **Favoritos** (estrela preenchida quando já é favorita).
- **Digitar na barra:** toque na barra de endereço; o teclado abre na hora e o foco fica no campo. O teclado tem ação **Ir**. **Toque longo** na barra abre a barra de seleção do endereço (Copiar / Colar / Selecionar tudo — seção 8).
  - Texto com ponto e sem espaço, tipo `darkvalues-mm2.pages.dev` ou `site.com/pagina` → abre como `https://…`.
  - Começando com `www.` → ganha `https://`.
  - Texto com espaço ou sem cara de endereço → **busca no Google**.
  - `about:` abre dentro da janela; `http://` e `https://` são aceitos como digitados.
  - **Sugestões (novo na v2.2):** enquanto digita, veja a seção 6.
- **Menu ⋮:** **Nova aba**, **Nova janela**, **Favoritos** (abre o painel de favoritos, com "Nenhum favorito ainda." quando vazio), **Transferências** (seção 7), **Senhas salvas** e **Salvar senha desta página** (seção 9), **Selecionar texto** (seção 8), **Avançar**, **Página inicial**, **Recarregar página**, **Fechar janela** (com confirmação; fecha só esta janela).
- **Linha de progresso** azul de 2 dp logo abaixo da barra de ferramentas enquanto a página carrega.

### Navegação e erros
- **Links:** links normais abrem na própria janela. Links que não são de página (`mailto:`, `tel:`, `intent:`, links de outros apps) são entregues ao Android, que abre o app correspondente; se nenhum app aceitar, aparece "Não foi possível abrir este link em outro app."
- **Login do Google:** links de login do Google são abertos no navegador do sistema (seção 9).
- **Erro de carregamento:** no lugar da página aparece **"Não foi possível acessar esta página"**, uma explicação curta (sem conexão, site não encontrado, demora, conexão segura inválida, página parou de responder etc.) e o botão **Tentar novamente**.
- **Botão Voltar do Android** (ou gesto de voltar): fecha primeiro as sugestões, as transferências ou as senhas se estiverem abertas; senão fecha a barra de seleção; senão fecha o menu/painel; senão volta no histórico da página; se não houver para onde voltar, **minimiza** a janela ativa (vira a barrinha).

### Redimensionar
- **Alça de canto:** canto inferior direito, 30 dp, com três risquinhos diagonais. Arraste para mudar largura e altura.
- **Bordas:** as quatro bordas também redimensionam — arraste a borda esquerda/direita para mudar a largura, a de cima/baixo para mudar a altura, e os cantos (além da alça) mudam as duas coisas.
- Tamanho mínimo: **240 × 280 dp**. A janela não sai da tela e não fica menor que isso. Quando maximizada, redimensionar fica desativado.
- **Posição, tamanho e estado maximizado ficam salvos** (por janela) e voltam na próxima vez que a janela abrir. A janela sempre começa dentro da tela, com margem.

### Rotação da tela (corrigido na v2.2)
- A janela acompanha a tela: ao **deitar ou levantar** o aparelho (inclusive quando um jogo como o Roblox entra em modo paisagem ou imersivo), as janelas são **reposicionadas e redimensionadas** para caber na nova orientação e continuam visíveis e utilizáveis.
- Se a janela estava **maximizada**, ela é reajustada para ocupar a tela na nova orientação; se estava no meio, é mantida dentro dos novos limites; as **barrinhas** também são reposicionadas.
- A página **não é recriada nem recarregada** (o WebView continua o mesmo), então você não perde o que estava fazendo.
- Voltar para o retrato refaz o ajuste.

## 6. Sugestões de pesquisa (novo na v2.2)

- Toque na barra de endereço e comece a digitar: aparece **dentro da janela**, logo abaixo da barra, uma lista com:
  - as suas **buscas anteriores** que combinam com o texto (ícone de relógio);
  - **sugestões do Google** para o que você está digitando (ícone de lupa), buscadas enquanto digita (com um pequeno atraso e tempo limite curto; sem internet, ficam só as do histórico).
- **Toque** numa sugestão para pesquisar na hora. **Setas ↑/↓** do teclado movem o destaque e **Enter** escolhe a sugestão destacada; **Esc** (ou Voltar) fecha a lista.
- No fim da lista, **"Limpar histórico"** apaga as buscas guardadas (as sugestões do Google continuam aparecendo).
- Endereços (com ponto, `www.`, `http://`, `https://`, `about:`) **não** abrem sugestões — vão direto para o site.
- As buscas feitas (não os endereços) ficam guardadas no aparelho para as próximas sugestões.

## 7. Transferências / downloads (novo na v2.2)

- Todo download de link `http`/`https` vai para o **DownloadManager** do Android, na pasta **Downloads** do aparelho, com o cookie e o user-agent da página; aparece "Download iniciado: …" ou um aviso de erro.
- **Menu ⋮ → Transferências** abre o painel com:
  - **cabeçalho:** título, **Abrir pasta** (abre a pasta Downloads no gerenciador de arquivos), **Limpar lista** (tira os itens da lista; os arquivos já baixados continuam na pasta) e **✕**;
  - **cada download:** ícone, **nome do arquivo**, linha de detalhe (tamanho e data, ou o progresso/estado: "Baixando…", "Concluído", "Falhou", "Cancelado"), botão **Abrir** (quando concluído; abre o arquivo no app adequado) e botão **Remover** (cancela no sistema e tira da lista);
  - **vazio:** "Nenhuma transferência.".
- O painel se atualiza sozinho enquanto aberto e a lista fica salva entre aberturas.

## 8. Selecionar e copiar texto (reforçado na v2.2)

O Android não mostra o menu nativo de copiar (o balãozinho "Copiar") de forma confiável numa janela flutuante, então o Mini Chrome tem a **sua própria barra de seleção**:

- **Na página — toque longo:** toque e segure numa palavra (ou num bloco de texto). O texto no ponto é selecionado (destacado) e aparece no canto superior direito da página a barra **Copiar · Selecionar tudo · ✕**.
  - **Arraste o dedo** (sem soltar) para estender a seleção até onde quiser; ao soltar, a barra continua lá.
  - **Copiar:** põe o texto selecionado na área de transferência, mostra **"Copiado"** e fecha a barra.
  - **Selecionar tudo:** seleciona o texto todo da página; depois toque em **Copiar**.
  - **✕** (ou o botão Voltar do Android): fecha a barra e limpa a seleção.
  - Se o toque longo cair num ponto sem texto selecionável, aparece "Nenhum texto encontrado aqui.".
- **Na página — menu ⋮ → Selecionar texto:** toque nesse item e depois **toque no texto** que quer copiar; o parágrafo/linha no ponto é selecionado e a barra aparece. Útil quando o toque longo não pega o texto (títulos, blocos, chats, layouts modernos). Para sair sem copiar, toque em **✕** ou no botão Voltar.
- **Na barra de endereço:** toque longo no endereço. Aparece a barra **Copiar · Colar · Selecionar tudo · ✕**.
  - **Copiar:** copia o endereço inteiro.
  - **Colar:** cola o texto da área de transferência no endereço (substitui o trecho selecionado ou o endereço todo).
  - **Selecionar tudo:** seleciona o endereço todo (para apagar ou substituir digitando).
- Trocar de aba, fechar a aba ou fechar a janela fecha a barra e limpa a seleção.
- A seleção nativa do WebView fica desligada na janela flutuante (para não abrir menus que não funcionam em overlay); a cópia é sempre pela barra do Mini Chrome.
- Áreas que não são texto (botões, canvas, imagens) podem não responder; campos de texto da página aceitam digitação e a seleção por toque longo/toque.

## 9. Login, senhas e Google (novo na v2.2)

### Gerenciador de senhas do Mini Chrome
- Quando uma página tem um **formulário de login** (campos de usuário/e-mail e senha), o Mini Chrome detecta e mostra no rodapé da janela uma **barrinha de senha**:
  - se já existe senha salva para aquele site: botão **"Preencher"** (preenche usuário e senha na página; você ainda toca em "Entrar" do site);
  - se você acabou de digitar usuário e senha e ainda não há senha salva (ou é outra): botão **"Salvar senha"** (pede confirmação e guarda).
  - A barrinha some quando você fecha, sai da página ou toca em ✕.
- **Menu ⋮ → Salvar senha desta página:** salva manualmente o usuário e a senha que estão preenchidos nos campos da página (com confirmação).
- **Menu ⋮ → Senhas salvas:** lista os sites e usuários guardados (a senha **nunca** aparece escrita), com botão **Remover** em cada um.
- **Como é guardado:** as senhas ficam criptografadas com **AES-GCM**; a chave fica no **Android Keystore** do aparelho (alias `mc_pass_key`), protegida pelo sistema. Se o aparelho não tiver Keystore, é usada uma chave AES aleatória guardada ofuscada nas preferências do app. O site é identificado pelo domínio (sem `www.`, sem caminho, sem porta).
- O preenchimento e o salvamento só acontecem para o site aberto na janela; nada é enviado para a internet pelo gerenciador.

### Login do Google
- O Google recusa login dentro de WebViews ("Este navegador ou app pode não ser seguro"). Por isso, quando a janela vai abrir uma página de login do Google (`accounts.google.com` e endereços relacionados), o Mini Chrome **abre essa página no navegador do sistema** (Chrome, ou o navegador padrão do aparelho), com o aviso "Abrindo login do Google no navegador do sistema…".
- Depois de entrar no navegador do sistema, a sessão do Google fica nesse navegador (o Mini Chrome não tem acesso aos cookies dele). Para usar o Google dentro do Mini Chrome, prefira sites que ofereçam login por e-mail/senha, código ou outro provedor (esses continuam funcionando na janela).

## 10. Várias janelas flutuantes (novo na v2.2)

- **Como abrir:** menu **⋮ → Nova janela** (em qualquer janela) ou o link **"＋ Nova janela"** na tela Iniciar.
- **Limite:** até **4 janelas** ao mesmo tempo. Ao tentar abrir a quinta, aparece "Limite de 4 janelas abertas. Feche uma para abrir outra.".
- **Cada janela tem:** a sua barra de título (minimizar, maximizar, fechar), as suas **abas** (até 5), o seu **tamanho e posição**, e a sua **barrinha** própria quando minimizada. A primeira janela usa a posição/tamanho salvos; as novas abrem em cascata (um pouco deslocadas e com 90% do tamanho), para você ver e alcançar todas.
- **Foco:** tocar numa janela a traz para a frente (z-order) e dá o foco; o teclado e o controle passam a agir nela.
- **Fechar:** o **✕** de uma janela (com confirmação) fecha **só aquela janela**; as outras continuam abertas. Fechar a última janela (ou o botão **Desligar** da notificação) encerra o serviço.
- **Minimizar:** cada janela vira a sua própria barrinha; tocar na barrinha restaura aquela janela. As barrinhas são empilhadas na vertical para não se cobrirem e podem ser arrastadas.
- **Sessões:** as abas de cada janela são salvas separadamente e voltam na próxima vez que o app abrir (até 4 janelas).
- **Controle:** os botões agem na **janela ativa** (o START minimiza/restaura a janela ativa, e com a acessibilidade ligada abre uma janela quando todas estão minimizadas/fechadas).
- **Notificação:** uma só para o app, com **Desligar** (fecha tudo) e **Navegador** (mostra a janela ativa).

## 11. Enviar arquivos para sites (corrigido na v2.2)

Quando um site pede um arquivo — o clipe de anexo do ChatGPT, "anexar imagem", um formulário de currículo, etc. — o Mini Chrome:

1. **Mantém a janela guardada** (sem toque e sem foco) enquanto o seletor do Android está na frente, para o seletor aparecer por cima sem a janela roubar o toque.
2. **Abre o seletor de arquivos do Android** (o "Arquivos" do sistema) já filtrado pelo que o site aceita:
   - só imagens (`image/*`) → o seletor mostra só imagens;
   - tipos específicos (ex.: `image/*, application/pdf`) → o seletor mostra esses tipos;
   - qualquer arquivo → todos os arquivos;
   - **vários arquivos** quando o site permite seleção múltipla;
   - **câmera** quando o site pede captura e aceita só imagens (Android 10+): o seletor ganha a opção de tirar foto; a foto vai para a pasta **Pictures/MiniChrome** do aparelho.
3. **Copia o(s) arquivo(s) escolhido(s)** para o cache interno do app, preservando o **nome** e o **tipo (MIME)** originais (nomes repetidos ganham `_1`, `_2`…; nomes com caracteres inválidos são limpos). Na v2.3, arquivos acima de 64 KB são copiados em segundo plano com o aviso "Copiando arquivo… N%".
4. **Entrega ao site** um endereço do provedor de arquivos do próprio Mini Chrome (`content://com.thedarkone.minichrome.files/...`), com permissão de leitura para o WebView. Assim o site lê um **arquivo real e completo** — não chega mais vazio — e o link não perde a permissão quando o seletor fecha.
5. **Cancelou?** O site recebe "nenhum arquivo" (`null`) e o botão de anexo continua funcionando — não fica travado.
6. **A janela volta** exatamente onde estava, **visível, com foco e recebendo toque**, quando o seletor fecha — ela não fecha nem some mais. (Se o seletor ficar aberto mais de 3 minutos sem resposta, o pedido expira e a janela volta.)

Observações:

- Funciona também com o campo de arquivo criado depois que a página carregou (sites de conversa como o ChatGPT, que montam o botão de anexo dinamicamente).
- O app não tem permissão de armazenamento nas versões novas do Android e não precisa: quem entrega o arquivo ao app é o próprio seletor do sistema.
- As cópias ficam no cache do app e podem ser apagadas pelo Android quando o espaço acabar; o envio pelo site é feito na hora, como no Chrome.
- **Não suportado:** arrastar e soltar arquivos (drag & drop) e colar imagem da área de transferência num site. Para anexar, use o botão de anexo do site.

## 12. Câmera e microfone para sites

- Quando uma página pede **microfone** ou **câmera** (ex.: o botão de voz do ChatGPT, uma chamada de vídeo no navegador), o Mini Chrome verifica a permissão do Android do app:
  - **já permitida** → o site é liberado na hora, sem pergunta;
  - **ainda não permitida** → aparece o pedido do Android ("Permitir que o Mini Chrome grave áudio?" / "tire fotos e grave vídeos?"); a janela fica escondida enquanto o diálogo está na frente e volta depois.
- **Se você permitir:** o site recebe a câmera/microfone. O Android lembra a escolha (pode ser mudada em Configurações → Apps → Mini Chrome → Permissões).
- **Se você negar:** o site recebe a recusa e aparece um aviso no idioma escolhido, por exemplo **"O site pediu acesso ao microfone, mas a permissão foi negada."** (há versões para câmera e para os dois juntos).
- **Outros recursos** pedidos por sites (localização, captura de mídia protegida, tela) continuam sendo negados automaticamente.
- O botão de **microfone da barra de endereço** (pesquisa por voz) usa o mesmo pedido de permissão de microfone do Android, com o aviso "Permita o microfone para usar a pesquisa por voz." se for negado.

## 13. Animações, minimizar → barrinha e confirmação de fechar

- **Abrir:** a janela surge com fade + leve zoom (0,86 → 1, 200 ms).
- **Minimizar:** encolhe e some em fade (150 ms) e a **barrinha** daquela janela aparece animada.
- **Restaurar:** a janela volta com fade + zoom (0,85 → 1, 180 ms).
- **Fechar:** encolhe e some (140 ms) antes de destruir a janela.
- **Barrinha:** 212 × 46 dp, com o logo, "Mini Chrome", o contador **"1 aba" / "N abas"** e um **✕**; aparece e some com animação; pode ser arrastada (a posição é lembrada); com várias janelas, cada uma tem a sua, empilhadas.
- **Toque curto na barrinha:** restaura a janela daquela barrinha exatamente onde estava.
- **✕ da barrinha** e **✕ da janela:** perguntam **"Você quer mesmo fechar?"** (fecha só aquela janela).
- O diálogo ocupa a tela com fundo escurecido e um cartão com o título **"Você quer mesmo fechar?"** e os botões **Cancelar** e **Fechar** — no idioma escolhido:

  | Idioma | Pergunta | Cancelar | Fechar |
  |---|---|---|---|
  | Português do Brasil | Você quer mesmo fechar? | Cancelar | Fechar |
  | English | Do you really want to close? | Cancel | Close |
  | Español | ¿De verdad quieres cerrar? | Cancelar | Cerrar |

- **Cancelar** (ou o botão Voltar do Android) fecha o diálogo e deixa tudo como estava.
- **Fechar** fecha a janela de vez (com animação), **limpa a sessão de abas daquela janela**, cancela qualquer seletor de arquivo/permissão pendente dela; se for a última janela, desliga o serviço e a notificação. Na próxima vez que você tocar em **Iniciar**, a janela abre na página inicial.
- Com a barrinha na tela, o **START** do controle (com a acessibilidade ligada) também restaura a janela; e o botão **Navegador** da notificação também.

## 14. Controle / gamepad (sem nada sobre isso no app)

O app **não mostra nenhuma tela, botão, ícone ou texto sobre controle** — o suporte é silencioso, para você usar o controle como se fosse o mouse/teclado da janela. Com várias janelas, os botões agem na **janela ativa** (a última tocada ou aberta). Mapeamento:

| Controle | O que faz |
|---|---|
| **START** | Alterna a janela ativa: com a janela aberta, **minimiza** (vira a barrinha); com ela minimizada ou fechada, **abre/restaura**. |
| **D-pad cima / baixo** | Rola a página: **Page Up** / **Page Down** (equivalente às teclas Page Up / Page Down do teclado). |
| **L1 / R1** | Também rolam a página (cima / baixo). |
| **Analógico (stick)** | Move um **cursor de mouse visível** (seta de 28 dp) dentro da janela; ele some sozinho ~3,5 s depois de parar. O analógico esquerdo e o direito funcionam; se o controle enviar o direcional como eixo HAT, ele também move o cursor; eixos **Z/RZ** (gatilhos/segundo analógico em alguns controles) também movem. |
| **A** | **Clica** no ponto onde o cursor está (funciona na página e nos botões da janela: abas, casinha, ⋮ etc.). Se o cursor ainda não estiver visível, o A só faz o cursor aparecer no centro. |
| **B** | **Volta**: fecha sugestões/transferências/senhas/barra de seleção/painéis, volta no histórico; se não houver para onde voltar, minimiza. |
| **X** | Abre/fecha o **menu ⋮**. |
| **Y** | **Nova aba** (na página inicial). |
| **SELECT** | Foca a **barra de endereço** (abre o teclado para digitar). |
| **D-pad esquerda / direita** | **Voltar** / **Avançar** no histórico (quando o campo de endereço não está em foco). |

**Detalhe importante do START:** enquanto a janela está aberta e em foco, o próprio app recebe o START e minimiza. Com a janela minimizada (só a barrinha) ou fechada, não existe janela para receber o botão — para o START funcionar nesses casos, ligue a opção **"Acessibilidade (opcional)"** (na configuração ou em **☰ Mais opções**). Com ela ligada, o sistema entrega o START ao Mini Chrome, que então abre ou restaura a janela. Sem ela, o START só minimiza; para abrir/restaurar use o toque na barrinha, o botão Iniciar ou o botão Navegador da notificação.

### Diagnóstico oculto do controle

Se o controle não estiver respondendo e você quiser ver o que está chegando:

1. Na tela **Iniciar**, toque **7 vezes seguidas** no texto **"Mini Chrome 2.3"** do rodapé (o primeiro e o sétimo toque em até 2,5 s). A partir do 4º toque aparecem contadores "3…", "2…", "1…".
2. Aparece no canto inferior esquerdo um painel pequeno, monoespaçado, com:
   - **Diagnostico do controle**;
   - `janelas: N`, `janela: aberta | minimizada | fechada`, `foco: sim | nao`, `a11y: ligada | desligada`;
   - as últimas 9 linhas de eventos, por exemplo `controle[janela]: KEYCODE_BUTTON_A action=0 t=123456` (ou `controle[acessibilidade]`), `eixos: x=0.90 y=-0.50`, `arquivo: site pediu seletor (...)`, `site pediu permissao: microfone camera`.
3. Use o controle: cada botão/eixo aparece na hora. Se o painel não mostrar nada quando você aperta um botão, o evento não está chegando ao app (controle não conectado, outro app consumindo, ou a janela sem foco e a acessibilidade desligada).
4. Para desligar: 7 toques de novo em "Mini Chrome 2.3". A escolha fica salva; com o diagnóstico desligado, o painel não aparece no resto do app (e some se o serviço for encerrado).

## 15. Navegador padrão (abrir links)

- O app se declara como navegador para links **http** e **https** (intent-filter VIEW + DEFAULT + BROWSABLE).
- Para defini-lo como padrão: **Configurações do Android → Apps → Navegador padrão → Mini Chrome**. Também é possível, ao tocar em um link, escolher **"Abrir com" → Mini Chrome → Sempre** (o caminho varia conforme o Android e a marca).
- Ao abrir um link, o Mini Chrome abre a **janela do navegador diretamente na URL** (vai para a home do Android e mostra a janela por cima). Se a janela já estiver aberta, navega para a URL; se estiver minimizada, restaura e abre o link.
- Se o app ainda não passou pela configuração (primeiro acesso) ou se faltar a permissão de sobrepor, o link é guardado e a janela abre nele depois do **Concluir** / da permissão.
- No Android 12+, o sistema só deixa um app ser "navegador padrão" se ele tiver o intent-filter de navegador — é o caso. Alguns fabricantes (Xiaomi, Samsung, Huawei) usam caminhos diferentes em Configurações; o "Abrir com" no link sempre funciona.

## 16. Cookies, captcha e login

O navegador usa um **WebView real** configurado para se parecer e se comportar como o Chrome:

- **JavaScript** ligado, **DOM storage** ligado, **banco de dados** ligado, zoom e controles normais.
- **Cookies** aceitos, **inclusive de terceiros** (`setAcceptThirdPartyCookies`), e gravados no disco (`flush`) ao pausar e ao fechar a janela — sessões de login continuam nas próximas aberturas.
- **User-agent de Chrome** (o UA do WebView sem "; wv" e sem "Version/4.0"), para os sites não tratarem a janela como navegador embutido.
- **Popups e novas janelas** (`target=_blank`, SSO em janela separada, `window.open`): são capturados e abertos como **nova aba** na própria janela.
- **Downloads:** vão para o DownloadManager e aparecem em **Transferências** (seção 7).
- **Envio de arquivos:** o botão de anexo dos sites abre o seletor do Android e o arquivo chega copiado pelo provedor do app (seção 11).
- **Senhas:** gerenciador próprio (seção 9).
- **Login do Google:** aberto no navegador do sistema (seção 9).
- **Captcha:** os captchas que funcionam em WebView (caixa "não sou um robô" do reCAPTCHA, hCaptcha, Cloudflare Turnstile em geral) funcionam, porque JS, cookies de terceiros e armazenamento estão ligados. Captchas que exigem o Chrome de verdade ou Custom Tabs (alguns do Google) podem não aparecer — veja as limitações.
- **Login:** logins por formulário (e-mail/senha), por cookies e por popup funcionam, com preenchimento e salvamento pelo gerenciador de senhas. O login do **Google** dentro da janela não funciona (limitação do Google) e é redirecionado para o navegador do sistema; alguns outros provedores que bloqueiam WebViews podem fazer o mesmo.
- **Permissões de sites:** câmera e microfone pedidos por páginas são repassados com o pedido de permissão do Android (seção 12); os demais (localização, captura protegida) são negados.

## 17. Idiomas

- Na primeira vez o app pergunta o idioma; depois, para trocar: **☰ Mais opções → Idioma → toque no idioma → Continuar**.
- O idioma vale para a tela Iniciar, a configuração, a janela do navegador, os menus, as sugestões, as transferências, as senhas, a barrinha, a confirmação de fechar, a notificação, a barra de seleção e os avisos (erros, toasts, dicas).
- A descrição do serviço de acessibilidade (mostrada pelo Android nas configurações do sistema) está em português, inglês e espanhol.
- Não são traduzidos: o nome "Mini Chrome", os nomes das marcas (Google, YouTube, Roblox, Wikipedia), o painel de diagnóstico oculto e o conteúdo das páginas da internet.

## 18. Dados salvos

Tudo fica só no aparelho, nas preferências do app (SharedPreferences `mini_chrome`, `mc_passwords` e `mc_downloads`):

- `lang` — idioma escolhido; `onboarded` — se a configuração já foi feita;
- `home_url` — página inicial (padrão `https://www.google.com/`);
- `bookmarks` — favoritos (URL + título);
- `search_history` — buscas anteriores (para as sugestões);
- `br_x`, `br_y`, `br_w`, `br_h`, `br_max` — posição, tamanho e maximizado da primeira janela;
- `br_window_count` e sessões por janela — abas e aba ativa de cada janela (até 4);
- `mini_x`, `mini_y` (e `mini_x_N`, `mini_y_N`) — posição de cada barrinha;
- `downloads` — lista de transferências (nome, URL, tipo, tamanho, progresso, data, estado);
- `diag_gamepad` — diagnóstico oculto do controle (ligado/desligado).

As **senhas** ficam em `mc_passwords`, criptografadas com AES-GCM (chave no Android Keystore). Os cookies, o histórico de navegação e os dados das páginas ficam no WebView do aparelho, como em qualquer navegador. Os arquivos escolhidos em um site são copiados para o cache do app (para o envio); as fotos tiradas pela câmera do seletor ficam em **Pictures/MiniChrome**.

## 19. Privacidade

- A permissão de internet é usada pelo navegador (abrir as páginas) e pelas sugestões de pesquisa (o texto digitado na barra é enviado ao serviço de sugestões do Google, como no Chrome; dá para usar sem internet — só o histórico aparece).
- Sem contas, sem anúncios e sem coleta de dados pelo app.
- **Sobrepor a outros apps:** necessária para a janela flutuante aparecer por cima dos outros apps.
- **Notificações:** mostram o aviso "Mini Chrome ativo" com os botões Desligar/Navegador.
- **Microfone:** usado só quando você toca no ícone de microfone da barra de endereço (pesquisa por voz) ou quando um site pede microfone e você permite no diálogo do Android.
- **Câmera:** usada só quando um site pede câmera e você permite no diálogo do Android, ou quando você escolhe a opção de tirar foto no seletor de arquivos (a foto vai para Pictures/MiniChrome).
- **Senhas:** guardadas criptografadas no aparelho; nunca são enviadas para fora nem exibidas em texto.
- **Acessibilidade (opcional):** o serviço do Mini Chrome **não lê a tela nem o conteúdo dos outros apps** (`canRetrieveWindowContent="false"`). Ele só filtra botões de controle (START com a janela minimizada/fechada; demais botões só com a janela do Mini Chrome aberta) e os usa para controlar a janela do Mini Chrome. Pode ficar desligado — o app funciona sem ele.

## 20. Limitações reais (o que o app não faz ou faz com ressalvas)

- **Login do Google.** O Google recusa login em WebViews; o Mini Chrome abre o login do Google no **navegador do sistema** (Chrome). A sessão fica nesse navegador, não na janela do Mini Chrome. Outros provedores que bloqueiam WebViews podem ter o mesmo problema (não são redirecionados automaticamente, só o Google).
- **Captcha em WebView** funciona na maioria (reCAPTCHA, hCaptcha, Turnstile), mas não há garantia para todos os sites: a detecção de WebView muda de site para site.
- **Gerenciador de senhas:** detecta formulários comuns (campos de usuário/e-mail e senha em `<form>` ou páginas de login de uma tela). Sites com login em várias etapas (e-mail numa tela, senha noutra), login por popup do provedor ou campos dentro de iframes de outro domínio podem não mostrar a barrinha de preencher/salvar — nesses casos use "Salvar senha desta página" ou o gerenciador do sistema. O preenchimento usa JavaScript e alguns sites podem ignorá-lo ou exigir que você toque no campo antes. Não há sincronização entre aparelhos.
- **Envio de arquivos:** funciona pelo botão de anexo do site (input file). Arquivos muito grandes são copiados para o cache (pode demorar um pouco e ocupar espaço até o Android limpar o cache). **Arrastar e soltar** arquivos e **colar imagem** da área de transferência não são suportados.
- **Câmera pelo seletor de arquivos:** só no Android 10+ (API 29), só quando o site pede captura e aceita apenas imagens, e depende de existir um app de câmera que aceite gravar a foto no endereço indicado. Se não houver app de câmera compatível, o seletor de arquivos continua aparecendo normalmente.
- **Câmera/microfone de sites** dependem da sua permissão do Android e do suporte do WebView do aparelho. Se você negar, o site fica sem acesso (e é avisado com um toast). Localização e captura de tela de sites continuam negadas.
- **Seleção de texto:** usa a barra própria do Mini Chrome (o menu nativo do Android não funciona bem em janela flutuante). Páginas com texto não selecionável (canvas, imagens, botões) podem não responder ao toque longo ou ao "Selecionar texto"; campos de texto especiais de alguns sites podem selecionar de forma diferente. "Selecionar tudo" pega o texto do corpo da página.
- **Sugestões:** as sugestões do Google dependem de internet e do serviço de sugestões do Google estar acessível no aparelho; se falhar, só o histórico aparece. O histórico guarda só o texto das buscas (não guarda endereços).
- **Várias janelas:** até 4. Cada janela é um conjunto próprio de WebViews (até 5 abas cada), então muitas janelas com muitas abas pesam na memória; feche as que não está usando. Cada janela tem a sua barrinha; elas são empilhadas na vertical.
- **Rotação:** o reposicionamento é feito pelo serviço (lista do DisplayManager + verificação a cada 0,8 s); em aparelhos que demoram a avisar a rotação, a janela pode levar até ~0,8 s para se ajustar. Em apps que escondem overlays (ver abaixo) a janela continua escondida mesmo após girar.
- **START com a janela minimizada/fechada depende da acessibilidade opcional.** Sem ela, o START só minimiza a janela aberta e os botões só chegam quando a janela está com o foco. Com a janela fechada e a acessibilidade desligada, o START não faz nada (use o botão Iniciar ou um link).
- **Controle:** o analógico é tratado como "mouse" (cursor + A clica); não há rolagem por gesto nem teclado virtual pelo controle, e o mapeamento dos botões pode variar conforme o controle (alguns mandam o direcional como eixo HAT em vez de D-pad; nomes de botões como L1/R1/L2/R2 mudam entre marcas). Em alguns aparelhos, o sistema pode não entregar o START a um serviço de acessibilidade com a tela bloqueada ou em apps que capturam o botão. O painel de diagnóstico oculto (7 toques em "Mini Chrome 2.3") ajuda a ver o que está chegando.
- **O app não é um "navegador padrão" completo do Android 12+.** Ele tem o intent-filter de navegador e aparece na lista de navegador padrão, mas não usa a RoleManager (a tela de "Navegador padrão" do sistema varia por fabricante); o "Abrir com → Sempre" no link funciona em qualquer aparelho.
- **Alguns apps escondem overlays.** No Android 12+ um app pode pedir ao sistema para ocultar sobreposições (apps de banco e alguns jogos fazem isso). Nesses apps a janela do Mini Chrome some enquanto eles estiverem em primeiro plano.
- **O teclado pode cobrir a parte de baixo da janela.** A janela pede `adjustResize`, mas como é uma sobreposição flutuante o Android nem sempre encolhe a janela. Se o campo de endereço ou o conteúdo ficar atrás do teclado, arraste a janela pelo título para cima.
- **Desempenho com várias abas/janelas:** cada aba é um WebView de verdade. A janela pausa as abas em segundo plano quando minimizada e limita a 5 abas por janela e 4 janelas.
- **Transferências:** só `http`/`https`, e vão para a pasta Downloads pelo DownloadManager (aparecem na notificação do sistema). Tipos que o DownloadManager não trata mostram "Downloads deste tipo não são suportados no Mini Chrome." Abrir um download depende de haver um app no aparelho que abra aquele tipo de arquivo. "Limpar lista" não apaga os arquivos baixados.
- **Links de outros apps abrem fora da janela** (no app correspondente), não dentro dela.
- **Depende do Android System WebView** (componente do Chrome/Android). Se ele estiver desatualizado ou desativado no aparelho, as páginas não carregam; a janela mostra "Não foi possível criar a página (WebView indisponível neste aparelho).".
- **Android 8+ (API 26).** Em versões antigas não instala.
- **Traduções:** inglês e espanhol cobrem todos os textos do app; marcas, o painel de diagnóstico oculto e o conteúdo dos sites ficam no original.
- **Otimizações da v2.3 que só um aparelho físico confirma:** o consumo real de CPU e bateria, a fluidez real (60 fps), o tempo real de cópia de um arquivo grande no seletor do sistema e o aviso de progresso, o comportamento real de tela apagada/rotação/overlay, a economia real de memória dos WebViews e o funcionamento do APK minificado pelo R8 no aparelho (aqui ele foi conferido por `dexdump`, `apksigner`, `aapt2` e pelos testes nas classes sem minificação).
- **Sem emulador ou celular no ambiente de desenvolvimento:** a validação foi feita com build real, `apksigner`, `aapt2`, testes JVM e testes Robolectric (Android simulado na JVM, com WebView do Robolectric). **Não foi testado em aparelho físico nesta entrega.** Em particular, só podem ser confirmados num celular de verdade: o seletor de arquivos do sistema abrindo por cima da janela e o site recebendo o arquivo copiado sem erro (ex.: anexar imagem no ChatGPT), o diálogo de permissão de câmera/microfone do Android, o toque longo/toque para selecionar e copiar texto na tela real, as sugestões do Google ao vivo enquanto digita, o DownloadManager baixando de verdade e o painel de Transferências abrindo o arquivo, o Android Keystore gravando e lendo a senha criptografada, o preenchimento/salvamento de senha em sites reais, o login do Google abrindo no navegador do sistema, a rotação/overlay/WebView em aparelho real (ex.: entrar no Roblox e a tela deitar), a janela em modo imersivo de jogos, o controle físico e o toque em várias janelas simultâneas.
- **App não oficial**, feito por fãs; sem ligação com o Google/Chrome.

## 21. Código-fonte, build e testes

```
mini-chrome/
├── AndroidManifest.xml        # VIEW http/https (BROWSABLE), OverlayService (specialUse), KeyAccessibilityService,
│                              # FileChooserActivity e PermissionActivity (transparentes), MiniFilesProvider, permissões
├── build.sh                   # aapt2 + javac + R8 (minify) + aapt2 optimize + zipalign + apksigner → ../MiniChrome-v2.3-debug.apk
├── proguard-rules.pro         # regras do R8 (componentes do manifesto, @JavascriptInterface, atributos)
├── debug.keystore             # keystore debug
├── res/                       # ícone mipmap (estilo Chrome), textos da notificação, tema, acessibilidade (pt/en/es)
├── src/com/thedarkone/minichrome/
│   ├── StartActivity.java     # tela Iniciar, primeiro acesso (idioma + configuração), links (VIEW), menu, "＋ Nova janela", gatilho do diagnóstico
│   ├── Bg.java                # pool fixo de 3 threads em segundo plano + envio para a thread principal
│   ├── OverlayService.java    # serviço em primeiro plano: até 4 janelas (abas, geometria, barrinha e sessão próprias),
│   │                          # z-order/foco, animações, confirmação, notificação, seletor de arquivos, permissões de sites,
│   │                          # controle (janela + acessibilidade), diagnóstico, rotação (DisplayManager + verificação)
│   ├── BrowserWindow.java     # janela Chrome: título, abas, barra de endereço com ícones, sugestões, menu, WebView,
│   │                          # transferências, senhas/autofill, login do Google, controle, cursor, bordas,
│   │                          # barra de seleção/cópia, "Selecionar texto", onShowFileChooser, onPermissionRequest
│   ├── Suggestions.java       # lógica pura: URL de sugestões do Google, histórico (adicionar/remover/ordenar), URL x busca
│   ├── Downloads.java         # lógica pura: entradas de download, estados, tamanho/data, JSON, atualizar/remover
│   ├── DownloadsManager.java  # DownloadManager + receiver + polling + lista salva (Transferências)
│   ├── LoginScripts.java      # scripts JS: detectar formulário, preencher, ler campos preenchidos; siteKey; detectar URL do Google
│   ├── PasswordStore.java     # senhas criptografadas AES-GCM (Android Keystore, fallback de chave local)
│   ├── FileStore.java         # nome seguro, nome único, MIME por extensão, copiar arquivo (síncrono ou em segundo plano com progresso), limpeza de uploads antigos
│   ├── MiniFilesProvider.java # ContentProvider próprio (content://com.thedarkone.minichrome.files/...) para o WebView
│   ├── FileChooserSpec.java   # lógica pura: tipos aceitos pelo site → tipos do seletor, múltiplos, captura
│   ├── FileChooserHelper.java # monta o Intent do seletor (ACTION_GET_CONTENT) e abre a Activity transparente
│   ├── FileChooserActivity.java # Activity transparente: seletor (ou câmera) → devolve Uri(s) ao WebView
│   ├── FileChooserBridge.java # guarda o callback pendente do WebView (e cancela com null)
│   ├── PermissionHelper.java / PermissionActivity.java / PermissionBridge.java # diálogo de permissão do Android
│   ├── SelectionScripts.java  # scripts JS de seleção (palavra, parágrafo no ponto, estender, selecionar tudo, ler, limpar)
│   ├── MiniBar.java           # barrinha flutuante de cada janela minimizada
│   ├── ConfirmDialog.java     # diálogo "Você quer mesmo fechar?" (pt/en/es)
│   ├── KeyAccessibilityService.java  # opcional: START com a janela minimizada/fechada + botões do controle com a janela aberta
│   ├── MouseCursorView.java   # cursor de mouse desenhado para o analógico
│   ├── BrowserGeometry.java   # lógica pura da geometria (mover, redimensionar por borda/canto, maximizar, limites, refit na rotação)
│   ├── AddressBar.java        # lógica pura da barra de endereço (URL x busca, exibição, esquema)
│   ├── Settings.java          # preferências (idioma, página inicial, favoritos, histórico de busca, downloads, geometria, sessões por janela, diagnóstico)
│   ├── MiniJson.java          # JSON mínimo (quote/parse/split) sem dependências
│   ├── L.java                 # dicionário pt-BR / English / Español (126 textos) e helpers
│   ├── Ui.java                # paleta e construtores de views
│   ├── IconView.java          # ícones vetoriais em Canvas (lupa, microfone, câmera/Lens, estrela, abas, ⋮, casinha, cadeado, download, relógio, chave, lixeira, janela, etc.)
│   ├── ChromeLogo.java, ChromeLogoView.java  # logo redondo estilo Chrome
├── test/BrowserLogicTest.java         # testes JVM (geometria, barra de endereço, idiomas, FileChooserSpec, SelectionScripts, MiniJson, Suggestions, Downloads, LoginScripts, refit)
├── test/Bench.java                    # benchmark JVM (geometria, JSON, histórico, sugestões, threads)
├── test-robolectric/BenchRobo.java    # benchmark Robolectric antes/depois (caches, painel de transferências)
├── test-robolectric/UiSmokeTest.java  # testes Robolectric (telas, janela, controle, foco, diálogo, serviço, acessibilidade,
│                                      # seletor de arquivos, permissões de sites, seleção/cópia, diagnóstico, várias janelas, rotação, sugestões, transferências, senhas, FileStore,
│                                      # v2.3: atualização parcial/polling condicional, tela apagada, cópia em segundo plano)
└── tools/run-tests.sh                 # roda os testes JVM e Robolectric (sem Gradle); tools/bench.sh e tools/bench-robo.sh rodam os benchmarks
```

**Compilar:** `./build.sh` na raiz do repositório (precisa do Android SDK em `$ANDROID_SDK_ROOT`, por padrão `/workspace/android-sdk`; em máquina ARM64 o script usa `qemu-x86_64-static` para o aapt2/zipalign). Gera `../MiniChrome-v2.3-debug.apk` (versionCode 6, versionName 2.3).

**Testes** (rode `./tools/run-tests.sh` depois do `./build.sh`, porque o build limpa a pasta `build/`):

- `test/BrowserLogicTest.java` — **280 verificações OK** na JVM: geometria da janela (posição inicial, mover, redimensionar, limites da tela, tamanho mínimo, maximizar/restaurar, minimizar, paisagem e tela pequena, redimensionar pelas 4 bordas e pelo canto, maximizado ignora redimensionar, **refit na rotação**), barra de endereço (`site.com` → https, `www.` → https, busca no Google, `about:`, exibição sem esquema, host, esquema, página inicial padrão Google), dicionário de idiomas (chaves presentes nos 3 idiomas, normalização de códigos), **FileChooserSpec** (null/vazio → `*/*`, `image/*` sozinho não usa EXTRA_MIME_TYPES, captura só com imagem, lista mista → `*/*` + EXTRA_MIME_TYPES, extensões, parâmetros `;q=0.9`, duplicados, inválidos, `image/x-*` → `image/*`, docx), **SelectionScripts** (scripts de palavra/parágrafo/estender/selecionar tudo/ler/limpar; parser JSON), **MiniJson** (escape, null, números, objetos achatados, arrays), **Suggestions** (URL de sugestões por idioma, histórico sem repetir com limite, remover, ordenar, endereço x busca), **Downloads** (estados, tamanho/data, JSON, atualizar/remover, limite), **LoginScripts** (siteKey com URL completa/www/porta, detecção de URL de login do Google, scripts).
- `test-robolectric/UiSmokeTest.java` — **43 testes OK** com Robolectric (Android simulado na JVM, com os recursos binários do APK): os 32 testes da v2.1 (dicionário e troca de idioma, primeiro acesso, configuração, tela Iniciar, links, confirmação de fechar, barrinha, geometria/sessão, abas, ícones do Chrome e foco, controle, acessibilidade, serviço, seletor de arquivos e permissões de sites, seleção/cópia, diagnóstico) **mais 8 da v2.2 e 3 novos da v2.3**:
  33. `overlayNewWindowMenuAndLimit` — menu **⋮ → Nova janela** cria a 2ª janela na hierarquia, abre até 4 e não passa do limite;
  34. `overlayCloseOneWindowKeepsOthers` — fechar uma janela não fecha as outras e a sessão é mantida;
  35. `overlayMinimizeOneWindowKeepsOtherVisible` — minimizar uma janela mantém a outra visível e com a sua barrinha;
  36. `overlayRotationKeepsWindowUsable` — mudança de orientação mantém a janela visível, dentro da tela e a página preservada;
  37. `browserSuggestionsFromHistoryAndRemote` — sugestões do histórico + remotas, sem repetir, setas, escolher vira busca no Google, endereço não abre sugestões, limpar histórico;
  38. `browserTransfersPanelShowsDownloads` — painel de Transferências com nome, tamanho/estado, Abrir, Remover e "Nenhuma transferência.";
  39. `passwordsSaveFillAndRemove` — salvar senha criptografada, achar pelo host, Senhas salvas sem mostrar a senha, Remover;
  40. `fileStoreSanitizesAndCopies` — nome seguro, nome único (`_1`), MIME por extensão e cópia de arquivo;
  41. `transfersPanelUpdatesRowInPlaceAndPollOnlyWhileRunning` — o painel atualiza só a linha alterada, mantém as mesmas views e só consulta o gerenciador enquanto há download em andamento;
  42. `screenOffStopsRotationFallbackAndScreenOnResumes` — tela apagada cancela a reserva de rotação e pausa os WebViews; tela acesa retoma e reagenda;
  43. `fileStoreCopiesLargeFileInBackgroundWithProgress` — arquivo grande é copiado em segundo plano, com progresso e conclusão na thread principal.

Os testes acharam e ajudaram a corrigir bugs reais antes das entregas (botão do menu duplicado, fechamento de aba não ativa, na v2 o `requestFocus` na raiz que roubava o foco do campo de endereço, na v2.1 o `image/x-*` do FileChooserSpec e o formato do número no script de seleção, e na v2.2 a ordem de compilação/testes que mostrou `siteKey` não aplicado no `PasswordStore` antigo e o rebuild do painel de Transferências após remover).

**Validação do APK (v2.3):**

- `apksigner verify --verbose` → `Verifies`; assinatura v2 e v3 ok (CN=Android Debug).
- `aapt2 dump badging` → `package: name='com.thedarkone.minichrome' versionCode='6' versionName='2.3'`, `minSdkVersion:'26'`, `targetSdkVersion:'35'`, `application-label:'Mini Chrome'`, `launchable-activity: com.thedarkone.minichrome.StartActivity`; permissões `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `POST_NOTIFICATIONS`, `INTERNET`, `ACCESS_NETWORK_STATE`, `RECORD_AUDIO`, `CAMERA`, `WRITE_EXTERNAL_STORAGE`/`READ_EXTERNAL_STORAGE` (maxSdk 28); `uses-feature` não obrigatórias: `android.hardware.camera`, `android.hardware.camera.autofocus`, `android.hardware.microphone`, `android.hardware.touchscreen`.
- Manifesto (xmltree): `StartActivity` com `ACTION_MAIN/LAUNCHER` e `ACTION_VIEW` + `DEFAULT` + `BROWSABLE` + `http`/`https`; `OverlayService` `exported=false`, `foregroundServiceType=specialUse`; `KeyAccessibilityService` `exported=true` com `BIND_ACCESSIBILITY_SERVICE`; `FileChooserActivity` e `PermissionActivity` `exported=false`, `taskAffinity=""`, `excludeFromRecents=true`, tema transparente; **`MiniFilesProvider`** `exported=false`, `authorities="com.thedarkone.minichrome.files"`, `grantUriPermissions=true`; `configChanges` das activities com `density`.
- 13 arquivos no APK. Tamanho: **144.179 bytes (141 KB)** (v2.2: 168.928 bytes). `classes.dex`: **179.088 bytes** (v2.2: 249.596), 84 classes. SHA-256: `7546c76b2c7990a95b5e26dccbfed8649b17254560969b498615c163ae57206b`.
- `dexdump`: os 6 componentes do manifesto (`StartActivity`, `OverlayService`, `KeyAccessibilityService`, `FileChooserActivity`, `PermissionActivity`, `MiniFilesProvider`) estão no dex, e o método `loginSubmit` da interface JavaScript também.

---

**Mini Chrome 2.3** · app não oficial, sem ligação com o Google/Chrome.
