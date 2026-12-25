# DollarBlock — Changelog Funcional

Registro cronológico de mudanças funcionais significativas: features entregues, mudanças de regra de negócio, refactors com impacto comportamental e decisões técnicas relevantes. Atualize sempre que implementar algo que não seja correção trivial de bug.

**Formato:**
```
## [YYYY-MM-DD] — Título curto
**Tipo:** feature | bugfix | regra | refactor | config
**Épico:** E[N] ou adhoc
Descrição funcional.
```

---

## [2026-12-24] — Métricas de uso (Firebase Analytics) e Kotlin 2.3
**Tipo:** feature | regra | config
**Épico:** E22 (Frente B)

- **Métricas de uso:** telas abertas, etapas do onboarding, permissões, apps na conta, mudança de
  limite (só a direção), tela de bloqueio e seus desfechos, passe do dia e preferências. Tabela
  completa no spec E22. Nunca vão nome de app, minutos, limites ou salário.
- **Regra:** ligadas por padrão depois do aviso (linha no onboarding; diálogo único para quem já
  usava). Chave em Perfil › Preferências › Métricas de uso.
- **Sigilo bancário** reescrito em pt/en/hi: não diz mais que não há rastreador de estatísticas.
- **pre-release-check:** exige `google-services.json` e barra Firebase fora de `core/analytics` e
  métricas em `service/`.
- **Ferramentas:** Kotlin 2.0.21 → 2.3.21, KSP 2.3.16, AGP 8.13.2, Hilt 2.58, Room 2.8.5,
  androidx.hilt 1.3.0. O Firebase atual exige Kotlin 2.3+.

## [2026-12-16] — Texto do Extrato corrigido: limite daquele dia
**Tipo:** bugfix
**Épico:** E28

- A explicação do calendário ("Como ler o extrato") ainda dizia que os dias usam o limite *atual* de
  cada app. Desde o E28 cada dia é julgado pelo limite que valia naquele dia; o texto agora diz isso
  (pt, en, hi). Só texto, sem mudança de regra.

## [2026-12-12] — Limite padrão ao adicionar app + ajustes de texto no onboarding
**Tipo:** regra | feature
**Épico:** adhoc

- **Limite padrão (regra):** app que entra na conta sem limite já começa com o uso de hoje
  (minutos cheios) + 10 min (`defaultDailyLimitMinutes`, teto 24 h). Vale para adicionar pelos
  sugeridos, pela busca e para reativar um app que não tinha limite; quem já tinha limite mantém
  o dele. Gravado via `setDailyLimit` (entra no livro-razão como `LIMIT_SET`, fonte APPS_SCREEN).
  Como fica sempre acima do uso, nunca bloqueia na hora nem dispara o passe do 1º dia.
- **Contrato redesenhado ("O combinado"):** as quatro cláusulas (texto mais curto) numa trilha
  numerada — o texto se escreve com cursor, a linha entre os números enche junto e cada número
  acende ao terminar. No fim, o escudo (mascote) sobe segurando a folha do contrato, e o botão
  "Assinar" desenha a assinatura nela (o escudo olha o papel e aprova) antes de seguir; assinar
  antes do fim completa o texto na hora. Sem cartões e sem quadro de rubrica; saiu o papel com
  caneta-pena. Um toque na tela durante a escrita despeja o resto rápido (estilo diálogo de
  videogame antigo). Cena em `OnboardingContractSigner.kt`.
- **Medição (Acesso de uso):** cartão de privacidade sem o logo, sem o selo "Sigilo bancário" e
  sem "Nada sai do seu celular"; frase e garantias encurtadas; corpo do texto encurtado.
- **Fim do "tranca":** "Agora, a tranca." → "Agora, o bloqueio."; todos os textos em pt
  (onboarding, Home "BLOQUEADO"/"Tudo bloqueado", Recibos, Extrato, Sobre, aviso do 1º dia) falam
  em "bloqueio"/"bloqueado".
- **Debug:** `DeviceRegion` aceita um país forçado em `files/debug_region` (só build debug) —
  o emulador vem com chip "us" e sem root, e as capturas precisavam de R$.
- **Smoke test:** o script fecha o aviso "Limit cut" depois de salvar 1 min (o app agora já entra
  com limite padrão, então salvar um limite menor conta como redução).

## [2026-12-01] — Livro-razão de configurações + "Apagar meus dados" + backup do histórico
**Tipo:** feature | regra
**Épico:** E28 (Parte A)

- Nova tabela append-only `ledger_events` (Room v4 → v5) com o histórico de: monitorar,
  desmonitorar e remover app; troca de limite (antes → depois, com o uso daquele momento);
  pagar, desistir, erro e sair sem pagar na tela de bloqueio; permissões de guarda
  desligadas/religadas; salário; moeda; reset. A migração grava a configuração atual como
  ponto de partida (`MIGRATION`, aproximado).
- O Extrato (calendário, folha do dia, tira por app) e a sequência da tela de bloqueio julgam
  cada dia pelo **limite daquele dia**. Mudar um limite hoje não recolore mais o passado. Apps
  desativados continuam aparecendo nos dias em que contaram.
- O banco passa a ir para o Auto Backup do Android, só com criptografia do lado do cliente.
  O histórico volta depois de uma reinstalação. Os textos de sigilo foram ajustados.
- "Apagar meus dados" no Perfil para todos os usuários (antes só em debug): confirmação de
  segurar o botão e lista do que vai embora. Zera banco e preferências de conta e mantém tema
  e idioma.

## [2026-11-26] — Release com R8 (minify + shrink de recursos)
**Tipo:** config
**Épico:** E10 (T9)

- Build de release passa a rodar R8: `isMinifyEnabled = true` + `isShrinkResources = true`.
  Atende ao aviso do Play Console "A otimização de código DEX está abaixo do nosso limite"
  (ofuscação 0%, prazo fev/2027). AAB caiu de 14,6 MB para 6,8 MB.
- `proguard-rules.pro` mantém só número de linha/arquivo para stack traces; o `mapping.txt`
  vai dentro do AAB (`BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map`) e o
  Play desofusca Falhas e ANRs sozinho.
- `smoke-test-emulator.ps1 -Release` instala e testa o APK de release (R8). Passa a ser o
  smoke test obrigatório ao gerar versão (regra no topo do CLAUDE.md).

## [2026-11-26] — Release 1.0.2 + versão no "Sobre"
**Tipo:** config
**Épico:** E8 (fechamento)

- O diálogo "Sobre" (Perfil) agora mostra a versão do app ("Versão 1.0.2"), para suporte.
- Spec E8 marcado como `done` (T7 descartado: não há mais bloqueio manual).
- versionCode 14 / versionName 1.0.2.

## [2026-11-20] — Tela de bloqueio com estatística e saída pelo app
**Tipo:** feature
**Épico:** E27 (spec `docs/specs/E27-bloqueio-estatisticas-e-porta.md`)

- A tela de bloqueio mostra uma estatística real acima dos botões, igual nas 3 cenas e
  escolhida pela situação (`pickBlockStat`): sequência de dias sem passe pago, nº da
  tentativa de hoje, excedente grande, 1ª tentativa; senão sorteia entre uso/limite,
  contagem até a meia-noite e o guardado no mês. Não repete o tipo da abertura anterior.
  Carrega depois do 1º frame (ADR-001), com altura reservada e fade.
- Tocar na estatística abre o app: guardado no mês → Home; as outras → Extrato com o dia de
  hoje aberto.
- "Ficar com meu dinheiro" agora abre o app com um parabéns (8 variações de frase, sem repetir
  a anterior, guardado do mês contando até o valor e "Ver extrato"), no máximo 1 a cada 2 h
  (`CelebrationPolicy.INTERVAL_MS`). Dentro da janela, vai ao launcher como antes.
- Nova portinha "Sair" no canto superior direito: sempre leva ao launcher (o botão voltar
  também).

## [2026-11-19] — Swipe entre as abas
**Tipo:** feature
**Épico:** adhoc (spec `docs/specs/E26-ajustes-home-apps-notificacoes.md`)

- Arrastar para o lado troca entre Home, Apps, Statement e Profile, com a tela acompanhando o
  dedo; a bottom bar acompanha e segue funcionando por toque. Voltar numa aba que não é a Home
  leva à Home. O histórico (sub-tela do Profile) continua por cima, sem swipe de abas.

## [2026-11-19] — Legenda da barra da Home, app reinstalado volta em Apps, menos notificações
**Tipo:** feature + bugfix + regra
**Épico:** adhoc (spec `docs/specs/E26-ajustes-home-apps-notificacoes.md`)

- **Barra da Home:** tocar na barra abre uma legenda logo abaixo, com uma linha por app (cor,
  ícone, nome, "uso de limite"), o trecho livre e uma frase explicando a leitura. O toque na
  conta (valor) segue abrindo o "Prejuízo de hoje" e agora não se mistura com o da barra.
- **App reinstalado:** a lista de apps instalados se atualiza quando um app é instalado ou
  removido. Antes ela só se renovava quando o processo morria, o que quase nunca acontece
  com o serviço de acessibilidade ligado, então um Instagram reinstalado sumia de Apps.
- **Notificações:** cobranças do gerente passam a no máximo 1 por dia (o fechamento das 21h
  conta no teto); sessão longa só a partir de 45 min; cortadas E22 (desbloqueou e foi direto)
  e E23/E24 (recibo do passe). Aviso de limite: no máximo 2 por dia somando todos os apps.

## [2026-11-07] — Extrato: hoje não leva veredito antes da meia-noite
**Tipo:** bugfix
**Épico:** E24

- O dia de hoje que já trancou sem pagamento aparecia como "A conta fechou e você aguentou"
  (e "aguentou" na linha do app), como se o dia já tivesse acabado. Para hoje, a folha do dia
  agora diz "Trancou hoje, sem pagar até agora" e a linha do app diz "trancou"; hoje dentro do
  limite vira "Dentro do limite, por enquanto". A cor (âmbar/verde) e as regras de contagem não
  mudaram; dias passados mantêm os textos de antes.

## [2026-11-07] — "Como ler o extrato" com as bolinhas na legenda
**Tipo:** refactor
**Épico:** E24

- O popup do Extrato deixou de ser um bloco de texto ("Verde: …, Âmbar: …"): agora cada desfecho
  aparece com a própria bolinha, desenhada igual à do calendário (dentro, aguentou, passe livre,
  pagou e o tracejado de antes do DollarBlock), com o mesmo rótulo da legenda da tela e uma
  linha de explicação. `stat_info_calendar_body` foi substituída por strings por item.

## [2026-11-07] — Popups sem a marca no topo + "Prejuízo de hoje" aponta para o Extrato
**Tipo:** refactor
**Épico:** adhoc

- `DollarBlockDialog` não escreve mais "DOLLARBLOCK" no topo: o `overline` virou opcional
  (padrão: nenhum). Sobre, Sigilo e Debug mantêm só o rótulo deles, sem a marca.
- O popup do número da Home ("Prejuízo de hoje"), quando já há apps na conta, agora explica
  que o detalhe está no Extrato (tocar no dia mostra tempo e custo por app) e tem
  "Abrir extrato" como ação principal ("Entendi" fica como secundária). Sem apps, segue
  com "Entendi" + "Ver apps".

## [2026-11-07] — Moeda padrão vira dólar
**Tipo:** regra
**Épico:** adhoc

- `AppCurrency.forRegion`: Brasil → BRL, Índia → INR, **qualquer outro país (EUA incluso) e
  região desconhecida → USD** (`AppCurrency.DEFAULT`). Antes o real era o padrão do "resto do
  mundo": um alemão ou mexicano via a conta, o extrato e o onboarding em R$.
- `MoneySettings()` e `ProfileStats()` nascem em USD (valor exibido antes do DataStore emitir).
- Texto da preferência de moeda corrigido: o passe é cobrado na moeda da conta Google Play,
  não "em reais/BRL". Removida a string órfã `msg_time_saved_today` (tinha "R$ 0" fixo).
- A cobrança não muda: o Play Billing continua cobrando na moeda local da conta Play.

## [2026-11-06] — Topo único nas quatro abas
**Tipo:** refactor
**Épico:** adhoc

- Home, Apps, Extrato e Perfil agora abrem com o mesmo topo: a data de hoje à esquerda e o
  escudo à direita, que leva ao Perfil (no próprio Perfil ele só aparece). O topo virou
  `HomeTopRow` em `core/designsystem/components/HomeStyle.kt`.
- O título "Extrato" saiu do topo do Extrato. Os títulos "Apps" e "Perfil" também saíram.
  No Apps, a frase "Escolha os ralos de tempo…" ficou como chamada.
- Apps e Perfil ganharam o fundo e o brilho verde da Home, margem de 20dp e cartões na cor
  da carteira da Home. A busca do Apps ficou com cantos arredondados.

## [2026-11-06] — Extrato vira calendário + histórico de 7 dias + passe livre do 1º dia
**Tipo:** feature
**Épico:** E24

- Extrato redesenhado no visual da Home. Saíram o gráfico de linhas por app, o donut e os
  cards Material. Entrou um calendário em que cada dia é uma bolinha na cor do desfecho:
  verde (dentro do limite), âmbar (trancou e o usuário aguentou), anel mint (passe livre ou
  cortesia), vermelho (pagou o passe). O herói conta "X de Y dias dentro do limite", com a
  sequência atual.
- Períodos Semana · Mês · Tudo (o "Diário" saiu: a Home já é o dia). Tocar num dia abre o
  extrato daquele dia (uso, custo e desfecho por app). Os tiles mostram só o que a Home não
  tem: média por dia e dia mais caro. Cada app ganha uma tira de dias.
- Ao monitorar um app, os 7 dias anteriores são preenchidos com o histórico de eventos do
  Android (sem sobrescrever dia já sincronizado). Esses dias aparecem tracejados ("antes do
  DollarBlock") e nunca geram bloqueio nem cobrança.
- Passe livre do 1º dia: no dia da instalação, se o limite novo já foi estourado hoje, o
  DollarBlock pergunta antes de trancar. "Sim" libera até a meia-noite com recibo de R$ 0
  (`passe_livre`). "Não" salva o limite e tranca na próxima abertura.
- Recibos sem cobrança (cortesia e passe livre) não aparecem mais como "Pago ·".
- A paleta, os tiles e o ícone de app da Home foram para `core/designsystem/components/HomeStyle.kt`.

## [2026-11-05] — Mascote da Home: mais quatro cenas
**Tipo:** feature
**Épico:** E23

- A Home passa de três para sete cenas do escudo: além de espiar, atravessar e investigar,
  agora ele dá tchauzinho, anda olhando o celular e tromba na borda do número da conta,
  toma um café (com vapor) e atravessa varrendo o chão.
- A espiada do canto é sempre a primeira cena. Depois, as cenas são sorteadas sem repetir
  nenhuma das últimas três, com pausas sorteadas de 12 a 25 s.
- A trombada mede onde o número está na tela (do símbolo ao último dígito) e para na borda.

## [2026-11-05] — Mascote vivo na Home e no aviso de troca de limite
**Tipo:** feature
**Épico:** E23

- Novo personagem desenhado em código (`core/designsystem/mascot/`), no estilo do
  onboarding: escudo em camadas com óculos wayfarer, sobrancelhas, `$` no peito, braços e
  pernas finos e tênis com friso lima. Coreografia em funções puras (`MascotChoreography`)
  com testes.
- Home: de vez em quando (a cada ~12–25 s) o escudo passa por trás do número da conta. Há
  três atos sorteados, sem repetir o anterior: espiar do canto, atravessar e parar para
  conferir com a lupa, ou investigar e coçar a cabeça com um "?".
- Aviso de troca de limite: o escudo fica no topo do diálogo. Quando o limite sobe, fica
  inconformado e em dúvida (coça a cabeça, "?", mãos na cintura, balança a cabeça). Quando
  desce, comemora (os dois braços para cima socando o ar, brilho nos óculos). `DollarBlockDialog` ganhou o
  slot opcional `illustration`.
- Com "Remover animações" ligado, a Home não mostra o personagem e o diálogo usa uma pose parada.

## [2026-11-04] — Home mostra "passe do dia" em vez de "trancado"
**Tipo:** bugfix
**Épico:** adhoc

- App que estourou o limite mas está liberado por passe do dia (pago ou cortesia) aparecia
  na Home como TRANCADO, com barra vermelha. Novo `UsageLevel.DAY_PASS`: selo verde
  "PASSE DO DIA" e barra verde. O tile "Próximo a fechar" diz "No passe do dia" em vez de
  "Tudo trancado" quando há passe ativo. Regra pura em `HomeDashboard` (com testes);
  o passe vem de `BlockPreferences.unlockGrants` e expira na meia-noite local.

## [2026-11-04] — Contadores da tela Apps/Home não zeravam na meia-noite
**Tipo:** bugfix
**Épico:** adhoc

- `observeMonitoredAppsUsage()` e `blockAttemptsToday()` calculavam "hoje" uma única vez
  ao montar o Flow. Como o processo do app vive por dias (no aparelho do relato: 2d13h),
  as telas Apps/Home/Perfil ficavam presas no dia em que o ViewModel nasceu — mostrando o
  uso de dias atrás como se fosse de hoje. O bloqueio em si não era afetado (o serviço de
  acessibilidade sempre mediu desde a meia-noite via `UsageEvents`).
- Novo `localEpochDayFlow()` (`data/usage/LocalDayFlow.kt`): emite o epochDay local e
  re-emite na virada do dia (reavalia o relógio a cada ≤60 s, porque `delay` longo não
  anda com o aparelho em sono profundo). Os Flows usam `flatMapLatest` sobre ele —
  inclusive o `blockAttemptsTodayByPackage()` que chegou com a Home redesenhada.

## [2026-10-31] — Acessibilidade reconhecida em Motorola e outras marcas
**Tipo:** bugfix
**Épico:** adhoc

- No Motorola Edge Fusion o onboarding pedia a acessibilidade para sempre, embora o bloqueio
  funcionasse: a marca grava o serviço no formato abreviado
  (`com.dollarblock/.service.accessibility...`) e a checagem comparava só a string completa.
- `isAccessibilityServiceEnabled` agora aceita os dois formatos e, como reserva, consulta o
  `AccessibilityManager`. Afeta onboarding e Perfil. Testes em `AccessibilityStatusTest`;
  validado num Samsung S9+ (Android 10) gravando os dois formatos via `adb`.

## [2026-10-27] — Home redesenhada ("a conta de hoje")
**Tipo:** feature
**Épico:** adhoc

- Nova Home a partir do mockup aprovado: data + escudo (abre o Perfil); o valor do dia com
  "≈ 2 cafés, doados à big tech" e a barra do orçamento (soma dos limites) fatiada pela cor
  de cada app, tirada do ícone; atalhos "Tentativas hoje" (com o app mais insistido) e
  "Próximo a fechar"; "Apps na conta" com até 3 apps (os mais urgentes), tag TRANCADO e
  barra verde/âmbar/vermelha; carteira do mês recolhível (pago × poupado, "resistiu a X de
  Y faturas", preço do minuto e salário → Recalcular; "Ver extrato completo" abre o Extrato).
- Saíram da Home: lista de eventos recentes (segue em Perfil → Histórico), cards antigos de
  gasto/economizado/bloqueado e o balão do salário (agora o campo da carteira abre destacado
  na primeira vez). Tema claro com as cores equivalentes.
- Visual: brilho verde da marca atrás da conta, desenhado também por baixo da barra de status
  (sem corte no topo); o número fica no centro da tela, com o símbolo da moeda pendurado à
  esquerda.
- Primeiro acesso (nenhum app): "R$ 0,00" em vez de traço, orçamento zerado com "Escolher os
  apps", atalhos zerados ("Defina um limite") e um quadro "Nenhum app na conta ainda"; o "ⓘ"
  ao lado de "A CONTA DE HOJE" explica o número (e leva aos apps quando ainda não há nenhum).
- Lógica pura em `HomeDashboard` e `MoneyReport.wallet` (carteira do mês; cortesia não conta
  como paga nem recusada), com testes em `HomeDashboardTest`.

## [2026-10-26] — Cobranças do gerente (23 notificações novas)
**Tipo:** feature
**Épico:** E22

- Novo canal "Cobranças do gerente" com as 23 frases aprovadas (ver
  `docs/specs/E22-cobrancas-do-gerente.md`): sessão longa (30 min seguidos), projeções
  anuais, débito automático no horário habitual, abertura antes das 9h, "desbloqueou e
  foi direto", fechamento do dia às 21h e recibo do passe do dia.
- No máximo 2 por dia (o fechamento do dia e o aviso de limite ficam de fora); a mesma
  frase não se repete em seguida. Chave própria no Perfil.
- Debug: `DEBUG_NUDGE` (preview de qualquer frase ou ALL) e `DEBUG_NUDGE_SESSION`
  (encurta a sessão longa e zera o estado) no `DebugSetupReceiver`.

## [2026-10-26] — Aviso de limite: memória por dia e toque abre o app
**Tipo:** bugfix
**Épico:** E13

- O "já avisou" do aviso de 5 min saiu da memória do serviço de acessibilidade e virou um
  marcador persistido por app/dia/limite (`NotificationPreferences.wasWarned/markWarned`).
  Corrige: limites de até 5 min só avisavam no 1º dia (o uso de ontem ficava como "anterior"
  e nunca virava à meia-noite), e um restart do serviço dentro da janela repetia o aviso.
  Trocar o limite libera um novo aviso no mesmo dia.
- `LimitWarningPolicy.shouldWarn` agora é "está na janela final e ainda não avisou hoje"
  (antes: "cruzou o limiar entre dois frames").
- Tocar na notificação abre o DollarBlock (antes só sumia).

## [2026-10-25] — Índia em rupia
**Tipo:** regra
**Épico:** adhoc

- `AppCurrency.INR`: aparelho na Índia (`DeviceRegion` = IN) vê tudo em rupia — passe
  `₹45.00` (igual ao `day_pass` da Índia no Play Console), salário de referência `₹30,000`,
  formato indiano com agrupamento em lakh (`₹1,23,456.78`).
- Os textos continuam no idioma do usuário (hindi por padrão na Índia, ou inglês/português
  se escolhido); só o valor/moeda é dinâmico, via os placeholders da entrada abaixo.
- `ComparisonItem` ganhou `priceInr`; itens sem sentido na Índia (Big Mac, gasolina em
  galão, ações americanas, itens brasileiros) ficam de fora do sorteio.

## [2026-10-25] — EUA em dólar: passe a US$ 0,99
**Tipo:** regra
**Épico:** adhoc

- A moeda passa a seguir o **país do aparelho** (`DeviceRegion`: chip → rede celular →
  região do idioma). **EUA → USD**; o resto do mundo, Brasil e Índia inclusos, segue em BRL.
  O chip vem antes do idioma porque muito brasileiro usa o celular em en-US.
- `AppCurrency` agora carrega a tabela por moeda: preço do passe (`BRL 1.99` / `USD 0.99`) e
  salário de referência (`R$ 3.000` / `$4,000`). Conta, extrato, onboarding, contrato
  (cláusula 2), Home (incl. haptic do café) e Histórico usam a moeda do país.
- Textos com "R$" fixo viraram placeholders (en/pt/hi). O extrato formata cada desbloqueio
  na moeda em que foi cobrado (`MoneyFormat.formatStored`).
- USD agora sai no formato americano `$1,234.56` (sem espaço).
- **Ação manual:** o valor cobrado é o do produto `day_pass` no Play Console — definir
  Estados Unidos = USD 0,99 lá; o app só exibe o fallback.

## [2026-10-24] — Idioma hindi, padrão na Índia
**Tipo:** feature
**Épico:** adhoc

- Novo `values-hi/strings.xml` com todas as strings traduzidas para hindi (mesmo tom de
  "gerente do banco de tempo"); `hi` adicionado ao `locales_config.xml` e opção "हिन्दी" no
  seletor de idioma do Perfil (`AppLanguage.HINDI`).
- Com o idioma em "Padrão do sistema" e a **região do celular = Índia (IN)**, o app abre em
  hindi mesmo que o sistema esteja em inglês (`LocaleManager.resolveLanguageTag`). Escolher
  English/Português explicitamente no Perfil continua valendo na Índia.
- Valores seguem em R$ (lançamento BRL-only) e itens de equivalência brasileiros (coxinha,
  pão de queijo…) foram só transliterados.

## [2026-10-20] — Tela de bloqueio: o guardião entrega o recibo
**Tipo:** feature
**Épico:** adhoc

- A tela de bloqueio ganhou ilustração de fundo (`block_handover.jpg`): o guardião do cofre,
  atrás da mesa do banco, estende um recibo em branco. O recibo de verdade (`InvoiceReceipt`)
  nasce em cima do papel da mão e vem para a frente da tela, cobrindo a mão; a arte recua e
  escurece um pouco. Depois o carimbo "BLOQUEADO" cai, como antes.
- A frase de reflexão saiu do topo e virou o **último elemento**: depois do carimbo a cena
  escurece e a frase aparece devagar no vão entre o título e o recibo, como a frase da tela
  preta depois de perder num jogo. Se a tela for baixa demais para caber, a frase não aparece.
- Os botões aparecem quando o recibo está chegando. Com as animações do sistema desligadas,
  a tela abre direto no estado final.
- Só no debug: `BlockActivity` é exportada para abrir a tela pelo adb, sem estourar um limite
  (comando em `DebugSetupReceiver.kt`).
- Arte e ficha da animação: `scripts/build-block-handover.ps1` e `scripts/README.md`.
- O recibo virou papel térmico (`BlockReceipt.kt`, layout de `docs/art/block_receipt_reference.webp`): mais
  estreito (máx. 248 dp), alinhado à mão do guardião e levemente torto; bordas serrilhadas,
  grão de papel, escudo no topo, nº e data/hora de emissão, nome do app com o carimbo ao lado
  (tinta vermelha mais fechada) e código de barras decorativo. Tudo em código — o conteúdo
  muda a cada bloqueio.

## [2026-10-10] — Últimos ajustes: a página chega como notificações, puxadas pelo segurança
**Tipo:** feature
**Épico:** E21 (onboarding)

- **"Final touches" / "Últimos ajustes"** (`FinalSettingsPage`) virou uma pilha de
  notificações do DollarBlock ("DollarBlock · agora"): o nome da página (centralizado, sem
  ponto final), a frase "Mais um toque e a conta está aberta." e um cartão por permissão
  (Sobreposição; Notificações só no Android 13+). Cada uma desce saindo de trás da de cima,
  com mola.
- Embaixo, à direita, o segurança da Tranca segura uma cordinha presa na base da última
  notificação; a cada puxão (braço baixa, joelhos dobram) desce a próxima.
- O "Ativar" dos cartões virou botão de verdade: pílula no gradiente do botão principal, com
  seta. Saíram o tutorial do interruptor da Sobreposição e o cartão antigo.
- **Notificações penetras** (`OnboardingSpamIntruder.kt`): depois que a página desce, a cada
  ~5 s uma notificação de rede social ("Instagram: Sentimos sua falta.", "TikTok: 12 vídeos
  novos esperando por você."…) entra pela esquerda até a mão livre do segurança, leva um
  peteleco e voa girando até um balde no canto esquerdo (o mesmo dos ícones da entrada), que
  balança. Tocar nela antecipa o tapa.
- Sem animações do sistema: tudo aparece no lugar, o segurança fica parado e não há penetras.

## [2026-10-10] — Tranca: o segurança da porta, com feed interativo e a tela de bloqueio em miniatura
**Tipo:** feature
**Épico:** E21 (onboarding)

- **"Now, the lock" / "Agora, a tranca"** ganhou cena própria (`OnboardingBouncerScene.kt`) no
  lugar do cofre de segurança (que ficou só na Medição): o celular é a porta da balada, com
  dois pedestais dourados e a corda de veludo na frente e o segurança — o escudo do
  DollarBlock no formato em camadas do personagem da entrada, nas cores do escudo da marca
  (sobrancelhas grossas, óculos wayfarer), de terno, gravata verde e ponto no ouvido.
- Na tela do celular, o feed das redes rola sozinho e o usuário pode arrastá-lo (com inércia);
  só a tela captura o dedo. Cada rolagem adianta o cronômetro (o mesmo da Medição); sozinho,
  estoura em ~9 s. No limite: o cronômetro fica vermelho, o segurança engancha a corda,
  ergue uma placa de madeira (tábuas num poste) com "DOOMSCROLL" pichado (letras de grafite
  desenhadas à mão, com tinta escorrendo) e um X vermelho translúcido por cima, e
  franze as sobrancelhas, e a tela vira uma
  miniatura da tela de bloqueio real (mesmas strings da `BlockActivity`: "Sua fatura chegou", recibo com o
  Instagram, carimbo BLOQUEADO caindo de 2,4× para 1×, preço do passe e o botão de pagar).
  Tentar rolar trancado faz a tela tremer e o segurança balançar a cabeça. Reabre ~4 s depois.
  Sem animações do sistema, nada anda sozinho — só o arrasto.
- O cofre deu lugar a uma única linha de privacidade ("Só vê o nome do app que está aberto.
  Nunca o conteúdo."), que encolhe até caber numa linha; o texto da página ficou em 15 sp (2
  linhas), e o tutorial do Guilherme subiu e aparece inteiro sem rolar.

## [2026-10-10] — Medição: cena do tempo de tela (feed e cronômetro) e cofre de segurança
**Tipo:** feature
**Épico:** E21 (onboarding)

- **"First, count the time" / "Primeiro, contar o tempo"** (estado antes de conceder o Acesso
  de uso) ganhou cena própria (`OnboardingScreenTimeScene.kt`), logo abaixo do título: um
  celular grande com o feed das redes sociais (Instagram, TikTok, YouTube, Facebook, X,
  Snapchat, Discord — os mesmos ícones da praia) rolando sem fim e, ao lado, um cronômetro
  contando o tempo de tela até 2h30 e zerando (~54 s). O feed é interativo: dá para arrastar
  para cima ou para baixo, com inércia, e a rolagem automática segue por baixo (relógio próprio,
  que fecha a volta no fim da lista, sem salto). O assunto é o tempo de tela — uma
  primeira versão com ampulheta e moedas foi descartada por parecer app financeiro, e a
  etiqueta de preço pendurada no celular saiu na revisão. Sem animações do sistema, fica parada
  em 1h 24m.
- Texto mais curto, numa coluna estreita (~3 palavras por linha) à esquerda do celular, alinhado
  à direita e encostado nele; o bloco fica um pouco à esquerda do centro. O cofre vem logo
  abaixo da cena — a página cabe sem rolar: ("The same screen time your phone already tracks. That's all the tab
  needs." / "O mesmo tempo de tela que o seu celular já mede. É só disso que a conta precisa.").
- O cartão de privacidade da página virou o mesmo `SecurityVault` da Tranca, com as mesmas
  garantias; o `TrustCard` e as strings `onb_trust_measure_*` saíram. O passo a passo animado
  da permissão (`PermissionHowTo`) também saiu desta página (`onb_howto_usage_description`
  removida).

## [2026-10-10] — Tranca com tutorial do Guilherme e cofre de segurança; praia de dia
**Tipo:** feature
**Épico:** E21 (onboarding)

- **Tranca (Acessibilidade):** título maior e mais alto; texto sem o "Só isso.". No lugar do
  passo a passo desenhado entra o tutorial do Guilherme (E20, quadros `a11y_tutorial_*` trazidos
  do master) como miniatura em loop (2,2 s por quadro); um toque abre um pop-up com a versão
  grande e interativa (toque pausa, arrastar troca de passo, bolinhas pulam para um passo).
- **Tranca — segurança em destaque** (`OnboardingSecurity.kt`): cartão "cofre" com borda neon
  que corre devagar, escudo do app (o do ícone) com halo pulsando na quina superior esquerda,
  selo "SIGILO BANCÁRIO", a frase "Não lê sua tela…" centralizada na cor primária e cada
  garantia com ícone próprio, entrando uma a uma.
- **Tranca — concedida:** o mesmo carimbo de madeira da Medição, no mesmo tamanho.
- **Medição — praia de dia:** sol alto com raios, céu e mar mais claros, nuvens claras; ilha
  nova (areia, morro de dois cumes iluminado, reflexo, coqueiros com folhas cheias e cocos). O
  céu clareia aos poucos desde acima da cena, por trás do texto (sem degrau de tom), e a areia
  continua por baixo do botão até o fim da tela — o pager se estende sob a área dos botões e
  só a Medição concedida usa esse espaço; as outras páginas recuam.
- **Medição — personagem relaxado:** nova ilustração (`docs/art/onb_lounge_source.webp`) com o
  personagem de mãos atrás da nuca e o letreiro "Dollar Block" pintado no guarda-sol (o letreiro
  desenhado pelo app saiu). `scripts/build-onb-lounge.ps1` reescrito: separa o primeiro plano
  pela cor do fundo de cada altura e gera `onb_lounge_fg.png` (560×460) com as sombras na areia.

## [2026-10-10] — Contrato com pena, carimbo animado, cena da praia e salário de referência R$ 3.000
**Tipo:** feature + regra
**Épico:** E21 (onboarding) / adhoc (salário)

- **Contrato:** uma pena de escrever escreve as cláusulas letra a letra (~14 s, sem travar o
  botão de assinar); tinta mais escura e encorpada; "The deal" maior. Cláusula 3 em inglês:
  "Want out? It's free, anytime. But remember: no amount of money can buy your time back."
- **Medição — carimbo:** "GRANTED" com o dobro do tamanho, carimbado por um carimbo de
  madeira (pegador de bola, bloco chanfrado com etiqueta DOLLARBLOCK) que desce, bate (vibra)
  e sobe. Só começa quando a página aparece na tela.
- **Medição — cena da praia** (`OnboardingLoungeScene.kt`): o personagem relaxando na cadeira
  colorida sob o guarda-sol com "Dollar Block" em neon (brilho que respira), numa praia
  cartoon em tons de verde com ilha de coqueiros, sol e mar animados. Ícones de redes sociais
  (Instagram, TikTok, Facebook, YouTube, X, Snapchat, Discord) saem do gráfico de rosca,
  caem e quicam no guarda-sol para trás do personagem. A cena vai até a borda da tela e se
  funde com o fundo. O primeiro plano é recortado da ilustração original por
  `scripts/build-onb-lounge.ps1`.
- **Salário de referência:** de R$ 2.000 para **R$ 3.000/mês** quando o usuário não informou
  o seu (minuto de tela ≈ R$ 0,069). Textos da Home e do onboarding atualizados.

## [2026-10-09] — Entrada do onboarding com cena ilustrada animada
**Tipo:** feature
**Épico:** E21

- **Nova arte de fundo** (`onb_hero.jpg`, criada com o Guilherme): o escudo de óculos
  escuros relaxando no sofá. A cena ocupa a largura toda da tela e esmaece em cima e
  embaixo para se fundir com a página. O título começa logo abaixo do pé do mascote.
- **Animações em Canvas por cima da arte** (`OnboardingHero.kt`): ventilador de teto
  girando, cone de luz da luminária, vapor saindo da caneca "Disciplina rende" e um brilho
  que passa pelos ícones de Instagram/TikTok/Facebook na lixeira revelando a cor original
  deles (cor só no Android 10+, abaixo disso só o reflexo). Tudo fica parado se as
  animações do sistema estiverem desligadas.
- **Ajustes na arte:** teto mais alto, luminária maior e mais alta, natureza no lugar dos
  prédios da janela e lixeira menor e mais à esquerda com os ícones no tamanho original.
- **Layout:** a margem lateral de 24dp saiu do contêiner do onboarding e foi para cada
  peça (progresso, páginas, botões), para a arte da 1ª página poder ir até a borda.
- O emblema anterior (cifrão-ampulheta, `onb_emblem.png`) saiu.

## [2026-10-05] — Onboarding animado em 5 páginas
**Tipo:** feature
**Épico:** E21 — spec: `docs/specs/E21-onboarding-animado-enxuto.md`

- **De 9 para 5 páginas:** Entrada → Contrato → Medição → Tranca → Últimos ajustes.
  Boas-vindas e "você já tentou antes" viraram a Entrada; "Você no controle" virou a
  cláusula 4 do contrato; o Resumo rápido passou a ser a própria página da medição depois
  de concedida; Sobreposição e Notificações dividem a última página.
- **Entrada:** escudo animado e a conta correndo ao vivo desde que o app abriu
  (referência de R$ 2.000/mês, rotulada).
- **Contrato:** cláusulas impressas uma a uma; a assinatura animada saiu do fim e foi para
  o botão "Assinar o contrato".
- **Medição:** concedido o Acesso de uso, a página mostra "Sua última semana custou R$ X",
  com comparação (`HomeMetrics.equivalence`), donut animado e só apps de verdade (sem
  launcher, Configurações e afins).
- **Como ativar:** cada permissão tem um passo a passo animado desenhado em Compose
  (`PermissionHowTo`) — substitui os prints do E20 (removidos).
- **Confiança:** cartões de destaque na medição ("Sigilo bancário: nada sai do seu
  celular") e na tranca ("Não lê sua tela, o que você digita nem suas senhas").
- **Fechamento:** carimbos "CONCEDIDA" por permissão e "CONTA ABERTA" ao terminar; barra
  de progresso no topo; "remover animações" do sistema respeitado.
- Regras de permissão inalteradas (obrigatórias, "Seguir sem X?", declaração da
  Acessibilidade). Smoke test atualizado para os botões novos.

## [2026-10-04] — Comparações variadas na conta e frases da tela de bloqueio sem repetição

**Tipo:** feature
**Épico:** adhoc

- **Conta da Home:** o prejuízo do dia deixou de ser sempre "= N cafés". `ComparisonItem` é um
  catálogo de 23 itens com preço de referência em BRL e USD (Big Mac, litro/galão de gasolina,
  passagem de ônibus, mês de Netflix/Spotify, ingresso de cinema, ação da Petrobras/NVIDIA/Apple,
  PS5, iPhone…). `HomeMetrics.equivalence(moneyLost, currency, seed)` filtra os itens que dão
  um número legível (de 1% de uma unidade até 30 unidades) e a Home sorteia um por visita
  ("= 2 Big Macs", "= 5% de uma ação da NVIDIA"). Itens sem preço na moeda ficam fora.
  O haptic do count-up continua marcando cada café.
- **Tela de bloqueio:** citações do topo passaram de 5 para 22; a mensagem do recibo virou
  20 variações sorteadas por situação (1ª fatura do dia, 2ª, 3ª+). Toda variação da 1ª fatura
  diz que o limite acabou e que o passe vale até a meia-noite.

## [2026-10-04] — Passe a R$ 1,99, "a conta" no lugar do taxímetro, logo único

**Tipo:** regra / feature
**Épico:** adhoc

- **Preço:** passe do dia agora custa **R$ 1,99** (`GooglePayConfig.DEFAULT_PRICE = "1.99"`, texto
  do onboarding e docs da Play Store). O produto `day_pass` no Play Console precisa ser ajustado
  para o mesmo valor.
- **Fim do taxímetro:** o conceito virou **"a conta"** (EN: *the tab*) — a conta corrente do
  seu tempo, que corre enquanto você rola a tela e fecha com a fatura. Combina com
  fatura/extrato/recibo e com o "te manda a conta" do MANIFESTO. Todas as strings, comentários,
  MANIFESTO e CLAUDE.md atualizados; o smoke test procura "na conta|on the tab".
- **Logo único:** o ícone do app é o único logo. `db_shield.webp` (versão brilhante) removido;
  `BrandShield` desenha `drawable/db_logo.xml` (o ícone do launcher recortado na área visível) e
  a notificação usa a silhueta `drawable/ic_notification.xml`.
- **Sobreposição obrigatória:** em vários fabricantes, sem ela a tela de bloqueio não aparece.
  Entrou em `AppPermission.required` (selo, "Seguir sem X?", aviso diário) e passou para antes
  das Notificações no onboarding (Uso → Resumo → Acessibilidade → Sobreposição → Notificações).
- **Home, primeira vez:** sem nenhum app monitorado, o bloco "Prejuízo de hoje" ganha o botão
  "Escolher os apps →" e o bloco inteiro leva direto à tela de Apps.

## [2026-10-04] — Sigilo bancário (privacidade como argumento)

**Tipo:** feature
**Épico:** E19 (adhoc)

- Perfil: cartão "Sigilo bancário — Seus dados não saem do seu celular", acima das
  Permissões; abre um diálogo com o extrato do que fica no aparelho, do que não existe
  (servidor, conta, login, rastreador), do pagamento via Google Play e de como apagar tudo.
- Tela de bloqueio: uma linha discreta sob "Pagar o passe do dia" — "Cobrança feita pelo
  Google Play. O DollarBlock não vê o seu cartão." (só com Play Billing).
- Backup em nuvem do Google desativado para todos os dados do app (`data_extraction_rules`
  / `backup_rules`), para que "não sai do seu celular" seja literalmente verdade. A
  transferência direta para um celular novo (Android 12+) continua permitida.
- Spec: `docs/specs/E19-sigilo-bancario-privacidade.md`.

## [2026-10-04] — Tutorial visual da Acessibilidade
**Tipo:** feature
**Épico:** E20
Na página de Acessibilidade do onboarding, o link "Ver como ativar" abre um pop-up sem texto com os
4 passos nas Configurações do Android (DollarBlock → chave → Permitir → ligado), em loop como um GIF.
Quadros recortados do emulador (`drawable-nodpi/a11y_tutorial_N.webp`), animados com `Crossfade` —
sem dependência nova. Ver `docs/specs/E20-tutorial-acessibilidade.md`.

## [2026-10-04] — Onboarding: uma permissão por página
**Tipo:** feature
**Épico:** E18
A página única "A burocracia" (4 permissões de uma vez) virou quatro páginas, cada uma com
"Papelada N de 4", selo **obrigatória/opcional**, o porquê e um bloco "Sem ela" com o que o app
perde. Ordem: Acesso de uso → Resumo rápido (recompensa imediata) → Acessibilidade (com a
declaração em destaque) → Notificações (só Android 13+) → Sobreposição. "Agora não" sempre avança;
numa obrigatória, antes mostra "Seguir sem X?". O botão final nunca fica desabilitado — se faltar
obrigatória, lista o que falta e aponta o Perfil. O aviso diário pós-onboarding passou a considerar
só as obrigatórias (`AppPermission.required`). Lógica em `OnboardingFlow.kt` + `OnboardingFlowTest`.
Smoke test atualizado para as páginas novas.

## [2026-09-07] — Rede de testes antes do release

- Regra da cortesia (E17) extraída da `BlockActivity` para `PaymentUiState` + `reduce`,
  função pura testável na JVM. A Activity agora só traduz callbacks do Billing em eventos.
- +19 testes (90 → 109): `PaymentUiStateTest` (14) cobre a máquina de estados — incluindo
  a invariante de que **cancelar a compra não concede cortesia**, senão abrir a folha de
  pagamento e cancelar seria um bypass universal do bloqueio; `CourtesyUnlockIntegrationTest`
  (5, Robolectric + Room) cobre a cortesia no extrato com valor zero, sem contaminar
  "Money Spent" nem "economizado".
- `scripts/pre-release-check.sh` — um comando antes de cada publicação: testes, versão
  não republicada, chaves de assinatura, `local.properties` fora do git e AAB assinado.
- `scripts/smoke-test-emulator.ps1` — smoke test de UI por `adb`: instala, configura
  limite, estoura o limite e valida bloqueio, cortesia e extrato (14 verificações).
- Validado no emulador: Billing indisponível → cortesia → app abre e continua aberto;
  recibo "Cortesia (falha no pagamento) · R$ 0,00" e Money Spent intacto em R$ 0,00.

## [2026-09-06] — Saída de cortesia quando o pagamento falha
**Tipo:** feature
**Épico:** adhoc (correção de UX crítica no bloqueio)

- **Problema:** qualquer falha do provedor de pagamento na tela de bloqueio (Play Billing
  sem conexão, `day_pass` não carregado, erro no fluxo de compra, Google Pay indisponível,
  falha na cobrança) mostrava só um toast de erro e deixava o usuário **sem acesso ao
  app-alvo até a meia-noite** — pagando por um erro que não era dele.
- **Mudança:** todo erro de cobrança (nunca a desistência do usuário) leva a tela de
  bloqueio a um estado de falha que oferece o **passe do dia por cortesia**: o app é
  liberado até a meia-noite sem cobrar nada, no tom da marca ("a maquininha deu pau…
  você deu sorte"). Quando a loja está disponível, também há "Tentar pagar de novo".
- Também entram no estado de falha: o Play não ficar `ready` em 8 s e o `isReadyToPay`
  negativo do caminho Stripe/Google Pay.
- A cortesia usa o mesmo grant até a meia-noite e é registrada no extrato com
  `amount = "0.00"` e `method = PaymentMethod.COURTESY`, exibida como
  "Cortesia (falha no pagamento)" na Home e no histórico.
- Spec: `docs/specs/E17-fallback-falha-pagamento.md`.

---

## [2026-08-27] — Conformidade Play: targetSdk 36 + Billing 8
**Tipo:** config
**Épico:** adhoc (compliance Play Store)

- **Motivo:** duas exigências do Play com prazo em **31/08/2026**, ambas bloqueando novas
  atualizações do app:
  1. `targetSdk` precisa ser **36** (Android 16) — apps em API 35 não podem mais publicar.
  2. A **Biblioteca Google Play Faturamento 7.x** foi descontinuada; uploads que a usam
     passam a ser **recusados**.
- **Mudanças:**
  - `compileSdk`/`targetSdk` **35 → 36**; `versionCode` 4 → 5, `versionName` 0.1.3 → 0.1.4.
  - **AGP 8.7.3 → 8.10.1** (obrigatório: AGP 8.7 não aceita `compileSdk = 36`).
  - **billing-ktx 7.1.1 → 8.0.0**. Breaking change tratado no `PlayBillingManager`: o
    callback de `queryProductDetailsAsync` agora recebe `QueryProductDetailsResult`
    (`result.productDetailsList`) em vez de `List<ProductDetails>`.
  - **Robolectric 4.14.1 → 4.16**: a 4.14.1 só tem shadows até a API 35 e falhava com
    `Package targetSdkVersion=36 > maxSdkVersion=35` nos testes de DAO.
- **Edge-to-edge:** o Play sugere tratar recuos (obrigatório a partir da API 35/36). O app
  **já estava conforme** — `MainActivity` e `BlockActivity` chamam `enableEdgeToEdge()` e
  aplicam `WindowInsets.safeDrawing`. Nenhuma mudança necessária.
- **Validação:** `:app:assembleDebug` e `:app:bundleRelease` OK; suíte **90 testes, 0 falhas**.
  Manifesto do AAB conferido: `targetSdkVersion=36`, `compileSdkVersion=36`, `minSdkVersion=26`.

## [2026-07-26] — Fix: uso subcontado em apps com activity-trampolim (Chrome)
**Tipo:** bugfix
**Épico:** E4 (Monitoramento) / E12 (Uso 100% real)

- **Sintoma:** Chrome (e apps com activity-trampolim, ex.: `ChromeLauncherActivity`)
  apareciam com uso muito menor que o real — às vezes **0m** — na tela Apps, na Home
  (prejuízo) e no Extrato. YouTube contava certo. (Ver `docs/specs/BUG-uso-subcontado-activities-trampolim.md`.)
- **Causa raiz:** o `UsageAggregator` pareava sessão **por pacote**. O `STOPPED` da
  activity-trampolim (que chega depois do `RESUMED` da activity real) "roubava" o slot do
  pacote, e o `PAUSED` que fecharia a sessão real não encontrava par → sessão descartada.
- **Fix:** pareamento passou a ser **por `className`**, medindo a **união dos intervalos**
  de foreground (pacote na tela enquanto houver ≥1 activity resumida). `SessionEvent` ganhou
  `className`; `UsageStatsProvider.readSessionEvents` agora o repassa. Activities sobrepostas
  do mesmo app não contam tempo dobrado.
- **Testes:** `UsageAggregatorTest` +5 (padrão trampolim, trampolim na abertura, sobreposição,
  duas sessões separadas, sessão trampolim em andamento). Suíte: **90 testes, 0 falhas**.
- **Nota:** o bloqueio nunca foi afetado (usa `queryAndAggregateUsageStats`, que é correto);
  o bug era só na exibição/prejuízo. Validação final no emulador (Chrome ≈ `dumpsys usagestats`)
  ainda pendente — pode ser feita com `scripts/smoke-test.ps1`.

## [2026-07-26] — Fix: aviso/bloqueio-fantasma de app em segundo plano
**Tipo:** bugfix
**Épico:** E5 (Bloqueio) / E10 (Qualidade)

- **Sintoma relatado pelo usuário:** receber notificação de "app X prestes a ser
  bloqueado" (ex.: Chrome) sem estar usando o app — acontecia para vários apps.
- **Causa raiz:** ao trocar de um app monitorado para um app **não-monitorado**, o loop
  de tracking do app anterior **não parava** (`onAccessibilityEvent` retornava cedo sem
  `stopTracking()`) e seguia contando "sessão em andamento" com o instante de foreground
  congelado. Além disso, a notificação de aviso (5 min) **não checava** se o app rastreado
  ainda estava em foreground — só o bloqueio checava. Resultado: o app fechado "acumulava"
  tempo no loop, cruzava o limiar e disparava a notificação-fantasma.
- **Fix (1):** `onAccessibilityEvent` agora chama `stopTracking()` a cada troca de app;
  se o novo app for monitorado, um loop limpo recomeça.
- **Fix (2):** decisão de avisar/bloquear extraída para função pura `TrackingDecision`,
  que só age se o app rastreado **ainda é o foreground atual**. O loop passou a usá-la
  (aviso e bloqueio agora compartilham a mesma guarda) e encerra se o usuário saiu do app.
- **Teste de regressão:** `TrackingDecisionTest` (8 casos), incluindo o cenário exato do
  bug (app rastreado ≠ foreground → nenhum aviso). Este era um caminho antes não coberto
  por nenhum teste, por estar preso dentro do `AccessibilityService`.

## [2026-07-25] — Cobertura de testes do core + scripts reutilizáveis
**Tipo:** refactor + feature (qualidade)
**Épico:** E10 (Qualidade)

- **Refactor sem mudança de comportamento observável:** extraída a lógica de somar
  sessões de `UsageEvents` de `UsageStatsProvider` para um objeto puro `UsageAggregator`
  (sem imports Android). O provider agora só lê os eventos (`readSessionEvents`) e delega.
  Isso destrava teste JVM da parte mais crítica do app — a medição de tempo de uso.
  Correção segura embutida: durações de eventos fora de ordem (delta negativo) passam a
  ser descartadas em vez de somadas.
- **Novos testes JVM (rápidos, sem emulador):** `UsageAggregatorTest` (18 casos: sessão
  fechada/em andamento, virada da meia-noite, eventos fora de ordem, app nunca fechado,
  multi-app); +5 em `LimitWarningPolicyTest` (fronteiras: exatamente no ponto de aviso/no
  limite, uso já acima, aviso único em polls sucessivos, arredondamento); +2 em
  `HomeMetricsTest` (salário custom). Suíte: **77 testes, 0 falhas**.
- **Novo teste de banco na JVM via Robolectric:** `DailyUsageDaoTest` (6 casos) valida o
  índice único `(packageName, epochDay)` e o `upsertUsage` sem precisar de emulador.
  Dependências novas em `testImplementation`: robolectric, room-testing, coroutines-test;
  `testOptions.unitTests.isIncludeAndroidResources = true`.
- **`DebugSetupReceiver`** (só em `src/debug/`, ausente no release): broadcast
  `com.dollarblock.DEBUG_SET_LIMIT` para montar cenário de teste (app monitorado + limite)
  via adb.
- **Scripts reutilizáveis** em `scripts/`: `run-unit-tests.ps1` (suíte barata),
  `smoke-test.ps1` (instala no emulador, concede permissões, força o limite e verifica o
  bloqueio), e `README.md` em linguagem para não-dev. Estratégia completa em
  `docs/specs/TESTING-strategy.md`.

## [2026-07-24] — Correção da rejeição da Play Store (Acessibilidade)
**Tipo:** bugfix + config
**Épico:** adhoc (compliance Play Store)

- App rejeitado pelo Google com dois motivos, ambos ligados à política do
  AccessibilityService: (1) descrição da loja não mencionava o uso da API de Acessibilidade;
  (2) a declaração em destaque (prominent disclosure) não atendia aos requisitos — usava um
  único botão "Conceder" em vez de dois botões de consentimento explícito (permitir/negar).
- **Fix da declaração em destaque:** `OnboardingScreen.kt` agora mostra um `AlertDialog`
  dedicado antes de abrir a tela de sistema de Acessibilidade, com o texto completo do
  propósito da permissão e dois botões claros — "Permitir" (abre as configurações) e "Agora
  não" (fecha sem conceder). `onDismissRequest` é no-op: tocar fora ou apertar Voltar não
  conta como consentimento, e o diálogo não expira sozinho. Strings novas:
  `onb_a11y_disclosure_*` (`strings.xml` + `values-pt`).
- **Fix da descrição da loja:** `docs/PLAYSTORE_PRIVACY_SUBMISSION.md` §4.3 (descrição
  completa) ganhou um parágrafo explícito citando o AccessibilityService e sua finalidade
  única — precisa ser recolado na ficha da loja no Play Console antes de reenviar para
  revisão.

## [2026-07-09] — Capturas de tablet para a Play Store + bug de uso descoberto
**Tipo:** config (assets) + bug documentado
**Épico:** adhoc (listagem Play Store)

- Geradas as 12 capturas de tablet exigidas pela loja — 6 em `docs/play-store/screenshots/tablet-10/`
  (1440x2560) e 6 em `tablet-7/` (1080x1920), 9:16 exato, via emulador com `wm size`/`wm density`,
  build **release** em pt-BR. Processo e desvios documentados em `docs/play-store/README.md`.
- Descoberto bug de subcontagem de uso para apps com activities-trampolim (Chrome):
  spec em `docs/specs/BUG-uso-subcontado-activities-trampolim.md`. Nenhum código do app
  foi alterado nesta entrega (o override de billing usado na captura foi revertido).

## [2026-07-07] — E17: correções pós-MVP (notificação, carimbo, delay, permissões) + ajustes de UX
**Tipo:** bugfix + feature + config
**Épico:** E17 (adhoc)

- **Notificação de limite dinâmica:** `LimitWarningNotifier`/`LimitWarningPolicy` diziam
  sempre "faltam 5 min", mesmo quando o disparo acontecia com menos tempo restante (limite
  curto o suficiente pra a janela de aviso não caber inteira). `LimitWarningPolicy.minutesRemaining`
  calcula o valor real no instante do aviso; strings viraram `<plurals>`.
- **Toggle de notificações:** novo `NotificationPreferences` (DataStore) + linha com
  `Switch` no Perfil (Preferências); `LimitWarningNotifier.notifyLimitApproaching` agora
  checa a preferência antes de disparar.
- **Carimbo "BLOQUEADO" reposicionado:** no recibo de bloqueio, o nome do app agora fica
  centralizado sozinho na linha; o carimbo passou a ficar sobreposto no canto superior
  direito do recibo (antes disputava espaço na mesma `Row`), reduzido (~15% menor).
- **Delay ao abrir a aba Apps:** `InstalledAppsProvider` já cacheava a leitura via
  `PackageManager` em memória, mas só começava a carregar quando o usuário abria a aba.
  `MainViewModel` agora aquece esse cache no `init`, assim que o app abre.
- **Aviso de Acessibilidade desativada não aparecia:** `PermissionNagPreferences` limitava
  o aviso a uma exibição por dia; se a Acessibilidade era revogada no meio do dia (já
  tendo avisado ou não naquele dia), o usuário ficava sem sinal até o dia seguinte.
  Agora o conjunto de permissões faltando é comparado a cada checagem — uma permissão que
  ficou faltando de novo (ex.: Acessibilidade desligada) fura o limite diário.
- **Balão-tutorial do salário:** no primeiro acesso à Home após o onboarding, enquanto o
  salário não é configurado, um balão abaixo do card convida a calibrar o taxímetro
  ("Adicione seu salário e descubra exatamente quanto dinheiro você perde..."); some ao
  tocar "Entendi" e não volta (`MoneyPreferences.salaryTipShown`). O card ganha uma borda
  levemente destacada enquanto o balão está visível.
- **Splash desativada** via `FeatureFlags.SPLASH_ENABLED = false` (código mantido, só
  desligado — reative trocando o valor).

## [2026-07-07] — E16: pagamento migrado para Google Play Billing (compliance Play Store)
**Tipo:** refactor + regra
**Épico:** E16 (adhoc)

- **Por quê:** a Payments Policy do Google exige Google Play Billing para desbloqueio de
  funcionalidade dentro do app; o fluxo Google Pay + Stripe (E9) não é aceito sem
  enrollment em programa de billing alternativo. Análise e decisão (Alternativa 1) em
  `docs/specs/E16-compliance-play-store-pagamentos.md`.
- **Passe do dia agora é um produto consumível do Play Billing** (`day_pass`, billing-ktx
  7.1.1): `PlayBillingManager` conecta, carrega preço localizado, lança a compra e consome
  cada compra confirmada; desbloqueio concedido só em `PURCHASED` (pendências não liberam).
  Compras órfãs (app morto antes do consumo) são consumidas e honradas na próxima abertura.
- **Stripe/Google Pay não foi apagado — só desabilitado**: novo switch
  `PaymentConfig.PROVIDER` (`PLAY_BILLING` ativo; `STRIPE_GOOGLE_PAY` reativa o caminho E9
  inteiro, incluindo o backend `dollarblock-payment`, que segue intocado).
- **UI/extrato:** recibo mostra o preço localizado do Play (`formattedPrice`); botão
  genérico "Pagar o passe do dia"; novo método `play_billing` exibido como "Google Play"
  na Home e no Histórico. `PricingRepository` não consulta mais o backend com o Play
  Billing ativo (fallback = `DEFAULT_PRICE`, manter em sincronia com o Play Console).
- **Docs:** `PLAYSTORE_PRIVACY_SUBMISSION.md` atualizado (política de privacidade §4 sem
  Stripe, Data Safety sem coleta, pendências §6 com criação do produto `day_pass` e teste
  com license testers no lugar das chaves Stripe de produção).

## [2026-07-07] — E15: polimento pré-MVP (ícone, splash, extrato detalhado, onboarding, R$ 5)
**Tipo:** feature + bugfix + config
**Épico:** E15 (adhoc)

- **Ícone vetorial:** `db_shield.webp` (cara de IA) substituído por um `VectorDrawable`
  limpo (`ic_launcher_foreground.xml` — escudo + cifrão vazado na paleta de marca), agora
  também `monochrome` para o tema. `db_shield.webp` segue no uso in-app (`BrandShield`).
- **Extrato · aba Total:** gráfico de tendência semana a semana desde o primeiro registro
  (`buildTotalChartPerApp`, até 12 semanas), pensado para o usuário ver o uso cair após
  adotar o app. Copy do popup "Visão geral de uso" reescrito para cobrir os três períodos e
  o objetivo ("se a linha desce, o taxímetro está funcionando").
- **Acessibilidade (Play Store):** `accessibility_service_description` reescrita deixando
  explícito que o serviço não lê conteúdo de tela nem o que é digitado (ajuda na revisão).
- **Doc de submissão:** `docs/PLAYSTORE_PRIVACY_SUBMISSION.md` — política de privacidade
  pronta para publicar + respostas dos formulários Data Safety, declaração de
  Acessibilidade e ficha da loja, montados para maximizar a aprovação.

- **Ícone do launcher:** o `db_shield.webp` full-bleed era cortado pela máscara do adaptive
  icon; agora passa por um `<inset>` de 13% (`ic_launcher_foreground_shield.xml`) e o escudo
  aparece inteiro.
- **Perfil:** removido o card "Sob nova direção: você" (sem utilidade). Removido também o
  seletor de moeda — lançamento é BRL-only (`CURRENCY_SELECTION_ENABLED = false` em
  `MoneyPreferences`; `resolveCurrency` sempre devolve Real).
- **Extrato (Statistics):** todos os cards ganharam popup informativo ao toque; os popups de
  "Extrato" e "Prejuízo" detalham a fatura dia a dia (data, tempo, valor). Nova aba **Total**
  consolidando todos os dados desde o primeiro dia com registro. Labels de melhor/pior dia em
  períodos > 1 semana agora incluem a data (dd/MM) — antes só o dia da semana, ambíguo.
- **Splash:** tela rápida (logo + nome, 1,2 s, fade-out) na abertura, atrás de
  `FeatureFlags.SPLASH_ENABLED`.
- **Tela de bloqueio:** conteúdo agora respeita `WindowInsets.safeDrawing` — o link do rodapé
  não conflita mais com a barra de navegação do Android. Carimbo BLOQUEADO deslocado 14dp à
  esquerda, invadindo de leve o nome do app (efeito carimbo real).
- **Onboarding:** nova página de confronto ("Você já tentou antes… vai pesar na carteira")
  entre a marca e o contrato; nova página final "Você no controle" depois das permissões
  (você não é refém: desativar/desinstalar é grátis — mas custa tempo de vida), onde agora
  vive o botão "Topo o desafio".
- **Passe do dia R$ 5:** causa do R$ 1 desde 03/07 identificada — a cobrança usa a env var
  `PRICE_DAY_PASS_BRL_CENTS` da Lambda (default 100), não o produto do Stripe. Template SAM
  atualizado (default 500) e stack `dollarblock-payment-test` atualizada via CloudFormation
  (`GET /pricing` agora responde 5.00). Fallback do app (`GooglePayConfig.DEFAULT_PRICE`) e
  copy do contrato atualizados para R$ 5.

---

## [2026-07-04] — E14: salário configurável, moeda de exibição, diálogos temáticos e polimento de UX
**Tipo:** feature + bugfix
**Épico:** E14 (adhoc) — spec: `docs/specs/E14-salario-moeda-dialogos-tematicos.md`

- **Bugfix (aba Apps lenta):** `InstalledAppsProvider` cacheia os apps lançáveis por processo —
  a lista aparecia com segundos de atraso a cada navegação porque label+ícone de todos os apps
  eram recarregados do `PackageManager` toda vez.
- **Home · salário configurável:** card "Adicione o seu salário" abre modal (copy provocativo)
  que substitui a referência fixa de R$ 2.000/mês no taxímetro (`MoneyPreferences` +
  `HomeMetrics.perMinuteRate`). Vale para Home, Extrato e Perfil.
- **Moeda de exibição (Perfil):** Automática (BR/pt → Real, resto → Dólar, igual ao idioma),
  Real ou Dólar — só formatação dos valores derivados do salário; passe do dia segue em BRL.
- **Diálogos temáticos:** novo `DollarBlockDialog` no design system; todos os `AlertDialog`
  genéricos do app migrados. Regra "proibido pop-up genérico" adicionada ao
  `docs/STYLEGUIDE_ANDROID.md` §4.
- **Aviso diário de permissões:** sem as permissões o app avisa (1×/dia de navegação) com o
  modal "O taxímetro está rodando às cegas", listando o que falta e levando ao Perfil.
- **Tela de bloqueio · transparência:** link "Entenda o bloqueio de tela" no rodapé explica que
  o app não sequestra o celular, pagar é opcional e a monitoria pode ser desativada na aba Apps.
  Texto equivalente no "Sobre o DollarBlock" (Perfil). Carimbo BLOQUEADO reduzido e movido para
  o lado direito do nome do app (nome legível de novo).
- **Onboarding:** "Assinar" → "Topo o desafio"; página Quick Summary internacionalizada com o
  copy "Aqui estão os apps que estão roubando o seu tempo…".
- **Apps · sugeridos personalizados:** "Os suspeitos de sempre" agora abre com o top 5 de uso
  real da última semana, seguido da lista fixa de redes sociais.
- **Pagamento simulado:** botão removido da tela de bloqueio; fluxo preservado atrás da flag de
  dev `BlockingDevFlags.SIMULATED_PAYMENTS` (debug only).

## [2026-07-03] — E13: cards Dinheiro gasto/economizado, balões nos cards, avisos de limite e apps sugeridos
**Tipo:** feature
**Épico:** E13 (adhoc) — spec: `docs/specs/E13-cards-dinheiro-avisos-limite-sugeridos.md`

- **Home · Dinheiro gasto:** novo card com a soma de tudo que o usuário já pagou por passes do
  dia (unlock_events, todas as datas). Fonte atrás de `MoneySummaryRepository` (domain) com impl
  Room em módulo Hilt próprio (`MoneySummaryModule`) — trocar por API = trocar o binding.
- **Home · Dinheiro economizado:** para cada par (app, dia) com evento de bloqueio e nenhum
  pagamento naquele dia, conta 1 passe do dia resistido × preço atual do passe
  (`PricingRepository`). Critério usa os eventos do histórico, não os botões da tela de bloqueio;
  agregação por app/dia porque o serviço registra vários block_events por sessão. Cálculo puro em
  `domain/model/MoneyReport` (testado em `MoneyReportTest`).
- **Home · balões informativos:** todo card (taxímetro-herói, gasto, economizado, Bloqueado agora,
  Rastreador de vício) abre ao toque um diálogo explicando o que significa e como a conta é feita.
  O card "Bloqueado agora" deixou de navegar direto para Apps; o balão ganhou a ação "Ver apps".
- **Apps · aviso de troca de limite:** aumentar um limite existente exibe mensagem irônica
  deadpan; reduzir exibe reconhecimento seco. Primeiro limite/remoção não avisam
  (`classifyLimitChange`, testado).
- **Apps · sugeridos:** Instagram, Facebook, TikTok e YouTube aparecem numa seção "Os suspeitos
  de sempre" quando instalados e fora do taxímetro, acima de "Desativados"; toque adiciona ao
  monitoramento. Nada aparece se nenhum estiver instalado.
- **Apps · validação de limite:** o limite diário agora aceita apenas 1–1440 minutos (o dia só
  tem 24 horas); antes valores como 2060 min eram salvos sem crítica.
- **Bugfix (formatação BRL):** em aparelhos pt-BR os valores saíam "R$ 0.00" — o swap
  vírgula/ponto de `formatReais` assumia `String.format` em inglês. Corrigido com `Locale.US`
  explícito na Home, Statistics e Profile.

---

## [2026-07-03] — Correções: bloqueio contínuo, carimbo, passe do dia e apps desativados
**Tipo:** bugfix
**Épico:** adhoc

Quatro correções na experiência de bloqueio e na aba Apps:

- `DollarBlockAccessibilityService.scheduleTracking`: o loop de polling não se rearmava
  após disparar um bloqueio (`break`), então se o usuário fechasse a `BlockActivity` e
  continuasse no app monitorado, o bloqueio não era reafirmado. Agora o loop continua
  (`continue` em vez de `break`) e reavalia a cada `REASSERT_POLL_INTERVAL_MS` (2s).
- `BlockActivity.InvoiceReceipt`: o carimbo "BLOQUEADO" era centralizado no card inteiro
  (`Alignment.Center` sobre toda a `Column`), colidindo com qualquer texto que caísse no
  meio vertical do recibo. Agora o carimbo é centralizado especificamente sobre a linha do
  nome do app (label envolvido em um `Box` próprio).
- `AppsViewModel`/`AppsScreen`: apps com passe do dia ativo (`BlockPreferences.unlockGrants`)
  agora exibem um badge "Passe do dia ativo" na lista de Apps — antes esse estado não tinha
  nenhuma sinalização na UI (dado existia só no serviço de acessibilidade/BlockActivity).
- Desativar o monitoramento de um app não remove mais o registro da lista: ele passa para
  uma seção "Desativados" na mesma tela, com switch para reativar e um botão de lixeira
  para excluir permanentemente (`MonitoredAppDao.delete` novo).

---

## [2026-07-03] — E12: uso de tempo = 100% da métrica do celular
**Tipo:** regra
**Épico:** E12

Remove o "baseline" (`usageBaselineMillis`) que descontava, do uso comparado ao limite
diário e exibido na UI, o tempo já gasto no app antes de ele ser monitorado pelo DollarBlock.
Agora o limite diário, a UI (Apps/Home) e o Statistics usam 100% do uso bruto reportado pelo
`UsageStatsManager`/`UsageEvents` desde a meia-noite local — sem métrica própria de "uso
líquido". Consequência: se o usuário já usou 1h de um app hoje e configura um limite de
50 min, o app bloqueia no próximo evento de foreground, sem esperar novo uso.

- Room `DollarBlockDatabase` v3→v4: `MIGRATION_3_4` remove a coluna `usageBaselineMillis` de
  `monitored_apps`.
- `MonitoredAppRepositoryImpl.setMonitored`/`observeMonitoredAppsUsage` param de captura/
  subtração de baseline removido.
- `DollarBlockAccessibilityService.effectiveUsageMillis` agora só repassa o uso bruto via
  `UsageEvents` (sem ajuste).
- `StatisticsViewModel`: `baselineByApp`/`effectiveMillis` removidos; todos os agregados
  (totais, top apps, gráfico, melhor/pior dia) usam `usedMillis` bruto direto.
- Passe do dia (unlock total até meia-noite) não muda.
- `docs/REGRAS_CONTROLE_TEMPO.md` atualizado: §2/§3/§7 refletem uso 100% bruto (sem baseline);
  §5/§6/§8/§10 corrigidos para o modelo atual de "passe do dia" (E11) — o documento ainda
  descrevia o modelo antigo (R$4,99 / janela de 5 min de uso real), pré-E11.
- Spec: `docs/specs/E12-uso-100-porcento-real.md`. Fora de escopo: "tempo comprado" como
  add-on por app ao limite configurado — não existe hoje (só o passe do dia existe);
  registrado como follow-up pendente de decisão de produto.

## [2026-07-02] — E11 Fase 5: polimento visual + avisos de limite
**Tipo:** feature
**Épico:** E11

Estende a estética financeira/contábil da marca (spec:
`docs/specs/E11-fase5-polimento-visual.md`) às telas que ainda usavam layout genérico, e
adiciona o aviso passivo-agressivo de limite:

- **Onboarding — "O contrato":** a página de penalidade (`onb_penalty_title`/`_body`)
  ganhou papel/tipografia mono coerentes com o recibo de `BlockActivity` (mesmo padrão de
  `InvoiceReceipt`, incluindo divisores tracejados). O botão final "Assinar" traça uma
  assinatura animada (path recortado via `PathMeasure`) antes de confirmar o onboarding,
  com haptic no fim do traço.
- **Statement (Statistics):** novo cartão de extrato com melhor/pior dia do período
  (semanal/mensal), numerais tabulares (`TabularNumerals`) e destaque verde/vermelho.
  Lógica pura nova: `HomeMetrics.bestAndWorstDay`.
- **Receipts (History):** cada evento agora é um lançamento de recibo — mono, valor em
  numerais tabulares alinhado à direita, "Paid"/"Locked, no charge" como descrição.
- **Aviso de limite:** notificação passivo-agressiva ("Faltam 5 min de Instagram. Prepare
  o cartão, ou a sua dignidade.") disparada ~5 min antes do limite diário, via canal
  `limit_warning`. Lógica pura nova: `LimitWarningPolicy.shouldWarn` (trigger único por
  cruzamento de janela, tratando limites menores que 5 min). Novo `LimitWarningNotifier`
  injetado no `DollarBlockAccessibilityService`.
- **Haptics do taxímetro:** o count-up da Home vibra ao cruzar cada café inteiro de
  prejuízo (`HomeMetrics.crossedCoffeeMultiple`).

Validado com `:app:testDebugUnitTest` (34 testes, incluindo os novos de
`HomeMetricsTest` e `LimitWarningPolicyTest`) e no emulador: onboarding completo (contrato
+ assinatura), tela de extrato com melhor/pior dia, tela de recibos.

---

## [2026-07-02] — Preço dinâmico do passe do dia (backend + app)
**Tipo:** feature / regra
**Épico:** E11

Corrige a divergência apontada no changelog anterior: o Lambda `unlock-charge` (repo
separado `dollarblock-payment`, fora deste repositório) cobrava R$ 4,99 enquanto o app
exibia R$ 1,00. Preço agora é server-authoritative e configurável sem deploy de código
(spec: `docs/specs/E11-preco-dinamico.md`):

- **Backend** (`dollarblock-payment`): `pricing.js` passa a ler a tabela de preços de
  variáveis de ambiente da Lambda (`PRICE_DAY_PASS_BRL_CENTS`/`_USD_CENTS`, default 100 =
  R$1,00/US$1,00) em vez de valor hardcoded. `POST /unlock-charge` agora exige `product`
  (`"day_pass"`) além de `currency`, rejeita produto/moeda desconhecidos com 400 e nunca
  aceita amount do cliente. Nova rota `GET /pricing` (mesma API Gateway/Lambda) devolve a
  tabela formatada (`{"day_pass":{"BRL":"1.00","USD":"1.00"}}`) para o app exibir sem
  hardcode. `infra/template.yaml` ganhou os parâmetros de preço e a função `PricingFunction`
  — nenhum recurso novo com custo fixo.
- **App**: `PaymentApiClient.getPricing()` consulta `/pricing`; novo
  `PricingRepository` (com `PricingPreferences`/DataStore) resolve o preço a exibir com
  cache local e fallback para `GooglePayConfig.DEFAULT_PRICE` ("1.00") se a rede falhar.
  `BlockActivity` busca o preço no `onCreate` e o usa de ponta a ponta: `transactionInfo`
  do Google Pay, `InvoiceReceipt` (fatura) e `EventsRepository.recordUnlock` — uma única
  fonte, sem valor duplicado.
- Multimoedas preparado (tabela já tem BRL+USD) mas **não ativado**: `CURRENCY_CODE`
  continua fixo em BRL nesta entrega.
- ⚠️ Deploy do stack `dollarblock-payment-test` atualizado (código Lambda + rota nova)
  ainda pendente — aguardando autorização de custo AWS (regra global do projeto).

---

## [2026-07-02] — Rebrand "Taxímetro" + Passe do Dia (R$ 1 até a meia-noite)
**Tipo:** feature / regra
**Épico:** E11

Mudança de identidade e de regra de negócio (spec: `docs/specs/E11-taximetro-passe-do-dia.md`):

- **Passe do dia**: o desbloqueio pago deixa de ser janela de 5 min medida em tempo de uso e passa a liberar o app bloqueado até a **meia-noite local** (wall-clock), por **R$ 1,00** — no máximo 1 pagamento/dia por app. `UnlockGrant` agora guarda `unlockUntilMs` (serialização v2 `pkg|untilMs`; grants antigos de 3 partes são descartados no parse). `DollarBlockAccessibilityService` simplificado: gate de unlock é `now < unlockUntilMs`. ⚠️ O amount do Lambda `unlock-charge` (fora do repo) precisa ser ajustado para 1.00 BRL.
- **Voz nova ("gerente do banco de tempo")**: copy pass completo em `values/strings.xml` + `values-pt/strings.xml` — tom seco/irônico/deadpan (fatura, extrato, recibos, resgate, movimentações, contrato). MANIFESTO.md atualizado com o passe do dia e a seção "Como falamos".
- **Home = taxímetro**: hero com count-up animado (Animatable), numerais tabulares (token `TabularNumerals` em `Type.kt`), gradiente que fica **vermelho** quando há prejuízo (verde marca quando o dia está limpo) e linha de equivalência concreta ("= 2 cafés", "= 1 pizza inteira") via `HomeMetrics.equivalence()` (função pura + testes).
- **Tela de bloqueio = fatura**: recibo em papel com tipografia mono, carimbo "BLOQUEADO" estampado em diagonal com animação de spring + haptic, e copy escalonada pelo nº de resgates pagos no dia (`EventDao.countUnlocksSince` + `EventsRepository.unlocksPaidToday()`).
- Aba Apps: removida a "Barra 3" (progresso da janela de 5 min) — sem sentido no modelo de passe do dia.

---

## [2026-06-29] — Suporte a multi-idiomas (i18n: inglês + português)
**Tipo:** feature
**Épico:** adhoc

App agora suporta inglês e português, trocável na aba **Profile → Idioma** (System / English / Português). Implementação via API oficial de *per-app language* do AndroidX (`AppCompatDelegate.setApplicationLocales` + `LocaleListCompat`), com `autoStoreLocales=true` no manifest (`AppLocalesMetadataHolderService`) que persiste e restaura a escolha no cold start — nativo no Android 13+ e backportado abaixo disso via `androidx.appcompat`. **System** segue o idioma do celular: `pt-BR`/`pt-PT`/… resolvem para `values-pt`; qualquer outro idioma cai no `values` padrão (inglês). Trocar o idioma recria as Activities automaticamente. A preferência também é espelhada em DataStore (`LanguagePreferences`, no padrão de `ThemePreferences`) para exibir o valor atual e entrar no reset de debug. Adicionados: `res/values-pt/strings.xml` (tradução completa), `res/xml/locales_config.xml`, `core/locale/LocaleManager`.

---

## [2026-06-23] — Redesign da Home + UI totalmente em inglês
**Tipo:** feature / refactor
**Épico:** E6 / adhoc

Home redesenhada: cartões de métricas com animação `AnimatedContent` (slide up/down ao trocar de valor), suporte a swipe horizontal entre abas de período, frases motivacionais rotativas com swipe (`string-array` em `strings.xml`) e ícone `FormatQuote`. Toda a UI (strings.xml) migrada para inglês. A seção de controle manual de bloqueio (dropdown de app + chips de bloqueados) foi removida da Home — o bloqueio por limite e por toggle na aba Apps é o fluxo canônico. `BlockActivity` recebeu ajuste visual complementar.

---

## [2026-06-23] — Apps: barra dupla de progresso (uso + overtime)
**Tipo:** feature
**Épico:** E3 / E5

Aba Apps agora exibe duas barras por app monitorado com limite: **Barra 1** (limite) trava em 100% quando o uso excede o limite e muda de cor para `penalty`; **Barra 2** (overtime) só aparece quando o limite foi ultrapassado, mostrando o progresso dentro da janela de 5 min comprada via desbloqueio pago — reinicia a cada janela (`overtimeMinutes % UNLOCK_WINDOW_MINUTES`). Componente `UsageBar` extraído para reutilização interna.

---

## [2026-06-23] — Home: métrica "Currently Blocked" + "Addiction Tracker"
**Tipo:** feature
**Épico:** E6

Terceiro card de métrica na Home substituído: **Active Limits** (contagem estática) foi trocado por **Currently Blocked** (apps que já atingiram o limite hoje — lógica em `HomeMetrics.currentlyBlockedCount`). Novo card **Addiction Tracker** exibe o total de tentativas de abertura de apps bloqueados desde o início do dia (`EventsRepository.blockAttemptsToday()` → `EventDao.countBlocksSince`). `HomeUiState` ganhou `addictionAttempts`.

---

## [2026-06-23] — Fix: AccessibilityService filtrava overlays e IME como apps reais
**Tipo:** bugfix
**Épico:** E5

Eventos `TYPE_WINDOW_STATE_CHANGED` de overlays de sistema, IME e painéis de notificação corrompiam `lastForegroundPackage` no `DollarBlockAccessibilityService`, fazendo o tracking loop avaliar o bloqueio com o package errado. Corrigido com `isRealApp()` que filtra esses eventos antes de qualquer avaliação (verifica `getLaunchIntentForPackage != null`; exceção para o launcher do sistema).

---

## [2026-06-23] — Cobrança Stripe real via backend AWS (modo teste)
**Tipo:** feature
**Épico:** E9

O desbloqueio pago deixou de usar gateway `"example"` (mock) e passou a enviar o token do Google Pay para `POST /unlock-charge` em AWS API Gateway + Lambda. O desbloqueio só é concedido quando o backend responde `status: "succeeded"`. Idempotência por UUID por requisição. Janela de desbloqueio: 5 minutos (`UNLOCK_WINDOW_MINUTES = 5`). Backend documentado em `docs/BACKEND_STRIPE.md`.

---

## [2026-06-23] — Polling de uso enquanto app fica em foreground
**Tipo:** feature / bugfix
**Épico:** E5

Sem esta mudança, o uso na aba Apps e o disparo de bloqueio por limite não avançavam enquanto o usuário ficava no mesmo app sem trocar de janela (ex.: rolando um feed). Corrigido com loop de coroutine no `DollarBlockAccessibilityService` que a cada 3s (`POLL_INTERVAL_MS`) chama `syncTodayUsage()` e reavalia o limite. O loop é iniciado/parado conforme o foreground muda.

---

## [2026-06-23] — Baseline de uso por app no dia de adição
**Tipo:** regra
**Épico:** E7

Ao adicionar um app ao monitoramento, o uso acumulado até aquele momento no dia é salvo em `MonitoredAppEntity.usageBaselineMillis`. A tela de Statistics subtrai esse baseline do uso do dia de adição, evitando que o histórico pré-DollarBlock contamine as métricas. Nos dias seguintes, `DailyUsageEntity` já parte de zero à meia-noite sem ajuste.

---

## [2026-06-23] — Bloqueio por limite diário (disparo automático)
**Tipo:** feature
**Épico:** E5

O `DollarBlockAccessibilityService` passou a checar, a cada `TYPE_WINDOW_STATE_CHANGED`, se o app em foreground é monitorado, tem `dailyLimitMinutes` definido e já atingiu o limite hoje via `UsageStatsProvider.getTodayUsageMinutes`. Se sim, bloqueia igual ao bloqueio manual, respeitando a janela de desbloqueio pago.

---

## [2026-06-23] — Daily Score com lógica de média por app
**Tipo:** regra
**Épico:** E6

Daily Score (0–100) é calculado como média de `(limite − usado)/limite` entre apps monitorados com limite definido. Cada termo é limitado a [0, 1] antes da média — um app muito acima do limite contribui com 0, nunca negativo. Apps sem limite não entram. Exibido como "—" se nenhum app tem limite definido.

---

## [2026-06-23] — Workflow parallel-dev: DI por feature + navegação por feature
**Tipo:** config / refactor
**Épico:** E10

`DatabaseModule` passou a prover apenas o `DollarBlockDatabase`; `EventsModule` e `MonitoredAppModule` provêem DAOs + bindings de cada feature. Cada feature tem seu próprio `<Nome>Navigation.kt` com rota e extensão de `NavGraphBuilder`. Objetivo: dois devs raramente tocam o mesmo arquivo de DI ou navegação ao adicionar features em paralelo.

---

## [2026-06-23] — Onboarding com 4 permissões guiadas
**Tipo:** feature
**Épico:** E2

Substituiu o antigo gate mínimo de Usage Access por um fluxo de onboarding completo (`HorizontalPager`) que explica o conceito e solicita as 4 permissões (Usage Access, Accessibility, Overlay, Notifications) com contexto e botão direto à tela do sistema. Flag `onboarding_completed` em DataStore controla o roteamento na `MainActivity`.

---

## [2026-06-23] — Busca por nome na aba Apps
**Tipo:** feature
**Épico:** E3

Campo de busca (`AppsSearchField`) no topo da lista de apps filtra em tempo real por `label`, com mensagem de "nenhum resultado" e botão de limpar. Implementado em `feature/apps/`.

---

## [2026-11-06] — Tela de bloqueio dinâmica: 3 cenas do mascote, sorteadas
**Tipo:** feature / UI
**Épico:** E25

A `BlockActivity` trocou a ilustração estática (`block_handover.jpg` + `BlockHandover.kt`, removidos) pelo escudo vivo do E23, em três cenas sorteadas a cada bloqueio sem repetir a anterior (`feature/blocking/scene/`): **A** — o mascote segura um recibo em miniatura, com "%s fechou por hoje", o valor em menta e o chip "ver fatura completa" (bottom sheet com o recibo); **B** — o mascote atrás do recibo, segurando-o pela borda; **C** — recibo torto "impresso", carimbo grande e o mascote com um carimbo de borracha. Coreografias e sorteio são funções puras com testes JVM; o laço de frames só roda em RESUMED (gestos curtos com pausas de 6–12 s via `delay`) e, com "Remover animações", a cena abre parada na pose final. Os botões saíram para `BlockControls` (mesma lógica de pagar/processando/cortesia E17/Billing indisponível/simular/"Ficar com meu dinheiro") e a nota do Google Play foi para o rodapé ("Entenda o bloqueio · cobrança pelo Google Play"). Re-afirmações do serviço dentro de 2 s mantêm a cena e continuam a entrada. Em debug, `--es extra_scene A|B|C` força a cena. O smoke test passou a procurar o botão de cortesia pelo rótulo exato (os textos das cenas também dizem "de graça").
