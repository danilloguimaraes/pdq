# 08 Plano de testes

Entradas:
- `docs/quadro/03-casos-de-uso/`: índice e UC-01 a UC-16, com 112 critérios de aceite, validados no V2.
- `docs/quadro/02-necessidades.md`, validado no V1.
- `docs/quadro/05-ux.md` (pronto): inventário de telas T-01 a T-20, diálogos D-01 a D-04 e textos.
- `docs/quadro/04-dominio.md` (pronto).
- `docs/quadro/07-arquitetura.md` e `adr/` ADR-01 a ADR-10 (pronto): contratos, componentes, seção Testes e comandos do gate.
- `docs/quadro/pendencias.md`.

Convenções:
- Cada CT n2n roda pela interface, de ponta a ponta, com o organizador logado, salvo quando o cenário diz outra coisa. UC-15 e UC-16 rodam pelo script `bin/pdq migracao ...`.
- "Contagens" quer dizer o número de registros de jogadores, apelidos, locais, jogos, versões de lista, presenças, cobranças, pagamentos, extratos, entradas e pendências. "Contagens iguais" quer dizer que são as mesmas antes e depois do passo.
- "LLM falso" é o servidor C-16, que imita o provedor na aceitação. Na integração, quem imita o provedor é o WireMock. A resposta roteirizada está na coluna Dados.
- "Hoje" é o relógio da aplicação (bean `Clock`). O padrão é 16/12/2026, salvo quando a coluna Dados diz outra data.
- Os CTs com CA "—" cobrem fluxos alternativos, exceções, RNF ou decisões da arquitetura que não têm CA próprio. Eles citam a regra, o fluxo ou o ADR.
- **Etiquetas fora do gate:**
  - `@provedor-real`: CT-A029 e CT-A080 (segunda rodada de cada), CT-A145, CT-A146 e CT-I092. Exigem `PDQ_LLM_CHAVE` e usam só dados sintéticos ou autorizados.
  - `@historico-real`: CT-A125 a CT-A128, CT-A129, CT-A132 e CT-A133 (rodada real de cada), CT-A137 e CT-A144. Exigem `PDQ_HISTORICO_EXPORTACAO` e `PDQ_HISTORICO_REVISAO`.
  - Comandos: `npm run aceitacao:provedor-real -w e2e`, `npm run aceitacao:historico-real -w e2e` e `-Dpdq.llm.real=true`. O gate roda `playwright test --grep-invert "@provedor-real|@historico-real"`.
- **Nomes de tela (05-ux):**
  - T-01 Entrada, T-02 Início, T-03 Jogadores, T-04 Jogador e T-05 Locais.
  - T-06 Jogos (D-04 Abrir jogo), T-08 Jogo, T-09 Lista do jogo ("conferência da lista") e T-10 Resumo da lista.
  - T-11 Valores e T-12 Gerar mensalidades.
  - T-13 Cobranças em aberto (D-01 Pagamento em dinheiro, D-02 Dispensar cobrança) e T-15 Cobranças do jogador.
  - T-16 Extratos, T-17 Conciliação do extrato ("conferência do extrato") e T-18 Resumo da conciliação.
  - T-19 Pendências (D-03 Resolver pendência) e T-20 Presenças do jogador.
  - Os CTs que citam a tela pelo nome do UC usam esta tabela.

## Parte n2n (aceitação)
| CT | UC | CA | Cenário (dado, quando, então) | Dados |
|---|---|---|---|---|
| CT-A001 | UC-01 | CA-01 | Dado o usuário ativo "organizador", quando ele informa usuário e senha corretos em T-01, então vê T-02. Abrir em seguida T-03 funciona sem pedir login de novo. | Massa base. Usuário "organizador", senha de teste (`PDQ_E2E_SENHA`). |
| CT-A002 | UC-01 | CA-02 | Dado o usuário ativo "organizador", quando ele entra com senha errada, então vê exatamente "Usuário ou senha inválidos." e continua em T-01. Abrir `/` pelo endereço leva de volta a T-01. | Senha "senha-errada". |
| CT-A003 | UC-01 | CA-03 | Dado o usuário inativo "antigo", quando ele entra com a senha correta, então vê a mesma mensagem de CT-A002 e não entra. A mensagem é idêntica à do usuário inexistente "ninguem" (RN-02). | Usuário "antigo" criado inativo por `POST /__teste/usuarios`. Usuário "ninguem" não existe. |
| CT-A004 | UC-01 | CA-04 | Dado um navegador sem sessão, quando se abre diretamente cada rota da SPA do catálogo (T-01 a T-20, inclusive `/cobrancas`, `/jogadores`, `/jogos`, `/extratos`, `/pendencias` e `/presencas`), então cada uma leva a T-01 (`/entrar?retorno=...`). Nenhuma resposta contém nome de jogador, valor ou data da massa. | Massa base, com os jogadores "Naaldi" e "Carlos" e uma cobrança de R$ 25,00. Rotas lidas de `contratos/catalogo-rotas.json`. |
| CT-A005 | UC-01 | CA-04 | Dado nenhuma sessão, quando se chama diretamente cada operação `/api` do catálogo (cadastrar jogador, abrir jogo, estruturar e confirmar lista, enviar extrato, confirmar conciliação, gerar mensalidades, pagar, dispensar, resolver pendência e as consultas), então todas respondem 401 `sessao_ausente`. O LLM falso não recebe chamada e as contagens ficam iguais. | Operações lidas de `contratos/catalogo-rotas.json` (RNF-02, 100% das rotas). |
| CT-A006 | UC-01 | CA-04 | Dado o organizador logado e sem nenhuma requisição há 8 h e 1 min (E2), quando ele abre T-13 ou grava um jogador em T-04, então vai para T-01 com "Sua sessão expirou. Entre de novo.". Nenhum dado é exibido e nada é gravado. Variante: com 7 h e 59 min sem requisição, T-13 abre normalmente. | Relógio avançado por `PUT /__teste/relogio` a partir da última requisição. `PDQ_SESSAO_INATIVIDADE` = 8 h (ADR-07). |
| CT-A007 | UC-01 | CA-05 | Dado o organizador logado em T-13, quando ele sai e usa "voltar" do navegador, então vê T-01, e não os dados da tela anterior nem do cache do navegador. | Massa base com uma cobrança aberta. Respostas `/api` com `Cache-Control: no-store`. |
| CT-A008 | UC-02 | CA-06 | Dado T-04 em cadastro novo, quando o organizador cadastra "Naaldi" sem mexer no tipo, então "Naaldi" aparece em T-03 como avulso e ativo. | Banco sem "Naaldi". |
| CT-A009 | UC-02 | CA-07 | Dado o formulário de cadastro, quando o organizador grava com o nome vazio (e de novo com só espaços), então o campo nome é indicado com "Informe o nome.". T-03 não mostra jogador novo e a contagem de jogadores fica igual. | Nome "" e "   ". |
| CT-A010 | UC-02 | CA-08 | Dado o jogador "João" com o apelido "Joao Pedro", quando o organizador adiciona o apelido "  JOÃO   pedro ", então o sistema recusa por repetição e João continua com um só apelido. | Comparação pela chave de nome (RN-09, ADR-06). |
| CT-A011 | UC-02 | CA-09 | Dado "Bruno Silva" com o apelido "Bruno", quando o organizador adiciona "Bruno" como apelido de "Bruno Costa", então o sistema avisa que esse texto vai gerar dúvida e grava. "Bruno" aparece nos apelidos de Bruno Costa com origem cadastro. | Jogadores "Bruno Silva" e "Bruno Costa". |
| CT-A012 | UC-02 | CA-10 | Dado o jogador "Naaldi" presente num jogo conferido, quando o organizador tenta excluí-lo, então o sistema não exclui e oferece inativar. Depois de inativar, "Naaldi" aparece como inativo em T-03. | Jogo de 03/12/2026 conferido, com Naaldi presente. |
| CT-A013 | UC-02 | CA-11 | Dado o jogador "Patrick", quando o organizador escolhe "Patrick" como convidante dele mesmo e grava, então o sistema recusa com "O jogador não pode ser convidante de si mesmo." e o convidante de Patrick continua vazio. | Jogador "Patrick" sem convidante. |
| CT-A014 | UC-02 | CA-12 | Dado o mensalista "Marcos" com a mensalidade de 12/2026 gerada (R$ 120,00, aberta), quando o organizador muda o tipo dele para avulso, então a mensalidade de 12/2026 continua com R$ 120,00, tipo mensalidade e situação aberta. | Mensalidade R$ 120,00 desde 01/12/2026, dia 10. Geração de 12/2026 feita pelo UC-08. |
| CT-A015 | UC-02 | — (A4, E4, RN-10) | Dado "Sem Registro", sem nenhum registro ligado, e "André", convidante de "Alexsandro", quando o organizador exclui cada um, então "Sem Registro" some de T-03. "André" não é excluído e recebe a oferta de inativar. | "André" sem presença, cobrança nem pagamento. Só é convidante. |
| CT-A016 | UC-02 | — (A5, RN-04) | Dado o jogador "Bruno Silva", quando o organizador cadastra outro "Bruno Silva", então o sistema avisa da repetição e não grava sem confirmar. Depois de confirmar, existem dois "Bruno Silva". | — |
| CT-A017 | UC-03 | CA-13 | Dado o local "Bora Bola", quando o organizador cadastra "Bora bola" (e depois "  BÓRA   bola "), então o sistema recusa com "Já existe o local Bora Bola.". T-05 continua com um só. | Local "Bora Bola". |
| CT-A018 | UC-03 | CA-14 | Dado o local "Fair Play" com o jogo de 10/12/2026, quando o organizador tenta excluí-lo, então o sistema não exclui e "Fair Play" continua em T-05. | Jogo aberto de 10/12/2026 em "Fair Play". |
| CT-A019 | UC-03 | CA-15 | Dado que "Fair Play" não existe, quando o organizador o cadastra, então ele aparece em T-05 e na escolha de local de D-04. | Banco sem locais. |
| CT-A020 | UC-03 | — (A1, E1) | Dado "Fair Play" com o jogo de 10/12/2026 e "Bora Bola", quando o organizador renomeia "Fair Play" para "Fair Play Arena" e depois tenta renomeá-lo para "bora bola", então o jogo passa a mostrar "Fair Play Arena". A segunda troca é recusada indicando "Bora Bola". | — |
| CT-A021 | UC-04 | CA-16 | Dado o local "Fair Play", quando o organizador abre o jogo de 10/12/2026 em "Fair Play" por D-04, então T-08 mostra o jogo aberto, de origem sistema, com a opção de colar a lista. | Massa base. |
| CT-A022 | UC-04 | CA-17 | Dado o jogo de 10/12/2026, quando o organizador abre outro jogo em 10/12/2026, então o sistema recusa e mostra o jogo existente. Continua havendo um só jogo nessa data. | Jogo aberto de 10/12/2026. |
| CT-A023 | UC-04 | CA-18 | Dado D-04, quando o organizador abre um jogo em 09/12/2026 (quarta), então aparece o aviso de que a data não é quinta. Se cancelar, nenhum jogo é criado. Se confirmar, o jogo de 09/12/2026 aparece aberto. | — |
| CT-A024 | UC-04 | CA-19 | Dado o jogo migrado de 21/08/2025, quando o organizador o abre em T-08, então não há opção de colar lista, de alterar data ou local, nem de excluir. | Carga da exportação sintética base (ver dados). |
| CT-A025 | UC-04 | CA-20 | Dado D-04, quando o organizador grava com a data 10/12/2026 e sem local, então o campo local é indicado e a contagem de jogos fica igual. | — |
| CT-A026 | UC-04 | CA-21 | Dado o jogo aberto de 17/12/2026 e o jogo conferido de 10/12/2026, quando o organizador pede para excluir cada um, então o de 17/12/2026 some de T-06 e a exclusão do de 10/12/2026 é recusada. | Relógio 16/12/2026. Jogo de 10/12/2026 conferido pelo UC-05. |
| CT-A027 | UC-04 | — (E1, RN-13) | Dado o jogo migrado de 21/08/2025, quando o organizador abre um jogo novo em 21/08/2025, então o sistema recusa e mostra o jogo migrado. | Carga da exportação sintética base. |
| CT-A028 | UC-05 | CA-22 | Dado o jogo aberto de 10/12/2026 e uma lista com cabeçalho "05/09", quando o organizador estrutura e confirma, então T-08 do jogo de 10/12/2026 mostra os nomes da lista e não existe jogo em 05/09 de nenhum ano. | Texto "PDQ 05/09 ..." com Naaldi e Carlos na linha. LLM falso devolve os dois itens. Ambos cadastrados como avulsos. |
| CT-A029 | UC-05 | CA-23 | Dado o texto com cabeçalho, "01 - Naaldi", "rafael-ata 3", reservas com "•" sem número e rodapé com chave PIX e valor, quando o organizador pede para estruturar em T-09, então a conferência mostra "Naaldi" com número 1 (sem o zero), "rafael" com anotação "ata 3", as reservas na seção reserva sem número e nenhum item para cabeçalho, valor ou PIX. O texto colado aparece ao lado. | Texto de lista sintético. Rodada do gate: o LLM falso devolve `numeroComoEscrito` "01" para Naaldi e "02" para rafael, nulo nas reservas, e nenhum item de cabeçalho ou rodapé. Ela prova RN-19 no sistema e o fluxo. Rodada `@provedor-real`, fora do gate: prova que o provedor separa os itens e não devolve cabeçalho, valor nem PIX. |
| CT-A030 | UC-05 | CA-24 | Dado "Naaldi" e dois jogadores com o apelido "Bruno", e nenhum "Zé Novo", quando a lista traz "Naaldi", "Bruno" e "Zé Novo", então "Naaldi" aparece reconhecido, "Bruno" aparece como dúvida com os dois candidatos e "Zé Novo" aparece como novo. | LLM falso devolve os três na linha. "Bruno Silva" e "Bruno Costa" com o apelido "Bruno". |
| CT-A031 | UC-05 | CA-25 | Dado o item novo "Alemão" ligado a "Carlos" e a lista de 10/12/2026 confirmada, quando a lista de 17/12/2026 traz "Alemão", então o item aparece reconhecido como "Carlos". Os apelidos de Carlos mostram "Alemão" com origem lista. | Jogos abertos de 10/12 e 17/12/2026. Relógio 18/12/2026. |
| CT-A032 | UC-05 | CA-26 | Dado o item novo "Alexsandro" com anotação "amigo André", e "André" cadastrado, quando o organizador escolhe cadastrar, então o formulário vem com nome "Alexsandro", tipo avulso, posição linha e convidante "André". Depois de confirmar a lista, Alexsandro aparece no cadastro com esses dados. | LLM falso devolve "Alexsandro", seção linha, anotação "amigo André". |
| CT-A033 | UC-05 | CA-27 | Dado avulso de R$ 25,00 vigente desde 01/12/2026 e a lista de 10/12/2026 com: avulso A na linha, presente; avulso B na linha, marcado falta; mensalista C na linha, presente; avulso G em goleiro fixo; avulso R na reserva. Quando o organizador confirma, então T-10 mostra só a cobrança de A. Depois, existe exatamente uma cobrança nova: de A, avulso, R$ 25,00, vencimento 10/12/2026, aberta. B, C, G e R não têm cobrança desse jogo. | Jogadores A, B, G e R avulsos. C mensalista. |
| CT-A034 | UC-05 | CA-28 | Dado o avulso "Goleirão", com posição padrão goleiro, listado na seção linha e presente, quando o organizador confirma, então Goleirão tem uma cobrança de avulso de R$ 25,00 desse jogo. | Jogo de 10/12/2026. |
| CT-A035 | UC-05 | CA-29 | Dado o avulso "Naaldi", quando a lista traz "*NAALDI* 🔥", então o item aparece reconhecido como Naaldi (chave de nome, ADR-06). Depois de confirmar, Naaldi é tratado como avulso, pelo cadastro, e recebe a cobrança de R$ 25,00. | LLM falso devolve o nome como escrito, "*NAALDI* 🔥". |
| CT-A036 | UC-05 | CA-30 | Dado o LLM falso fora do ar, quando o organizador pede para estruturar, então aparece "Não foi possível estruturar a lista agora. Nada foi gravado e o texto continua aqui. Tente de novo.". O texto continua na caixa, o jogo continua aberto e as contagens ficam iguais. Com o LLM falso de volta, "tentar de novo" leva à conferência. | LLM falso em modo `fora_do_ar` (porta fechada), depois `normal`. |
| CT-A037 | UC-05 | CA-31 | Dado uma conferência em andamento em que "Zé Novo" foi preenchido no formulário de cadastro, quando o organizador descarta a conferência, então o jogo continua aberto, sem presenças, e "Zé Novo" não aparece no cadastro. O rascunho da aba é apagado. | — |
| CT-A038 | UC-05 | CA-32 | Dado uma conferência com "Bruno" em dúvida e "Zé Novo" como novo, sem resolver, quando o organizador pede para confirmar, então o sistema não confirma e aponta os itens "Bruno" e "Zé Novo" (E4). | Massa de CT-A030. |
| CT-A039 | UC-05 | CA-33 | Dado dois itens ligados a "Naaldi", quando o organizador pede para confirmar, então o sistema não confirma e aponta os dois itens. | LLM falso devolve "Naaldi" e "Naldi". "Naldi" aparece em dúvida com Naaldi como candidato (ADR-06), e o organizador o liga a Naaldi. |
| CT-A040 | UC-05 | CA-34 | Dado nenhum valor de avulso vigente em 10/12/2026 e um avulso presente na linha, quando o organizador pede para confirmar, então o sistema não confirma e mostra "Não há valor de avulso vigente em 10/12/2026...". | Duas variantes: sem configuração de avulso; avulso só desde 11/12/2026 (limite de RN-32). |
| CT-A041 | UC-05 | CA-35 | Dado uma conferência com um jogador novo, um apelido novo e uma cobrança a gerar, e uma falha de gravação forçada depois das presenças, quando o organizador confirma, então aparece "Não foi possível gravar. Nada foi salvo. Tente de novo.". A conferência continua na tela, o jogo continua aberto e as contagens ficam iguais. | Gatilho de falha `before insert on cobranca` no banco de teste (ADR-10). |
| CT-A042 | UC-05 | CA-36 | Dado o jogador inativo "Gustavo", quando a lista traz "Gustavo", então o item aparece reconhecido como "Gustavo", com a indicação de inativo. | — |
| CT-A043 | UC-05 | CA-37 | Dado o avulso R na reserva, quando o organizador o move para a linha e confirma, então R aparece presente no jogo, na seção linha, e tem uma cobrança de avulso de R$ 25,00. | — |
| CT-A044 | UC-05 | — (E1) | Dado o jogo aberto, quando o organizador pede para estruturar com o texto vazio, então aparece "Cole o texto da lista antes de estruturar." e o LLM falso não recebe chamada. | Registro de chamadas do LLM falso (`GET /chamadas`). |
| CT-A045 | UC-05 | — (E2) | Dado o LLM falso lento além do limite (e, em outra rodada, com resposta inválida), quando o organizador pede para estruturar, então aparece o aviso de falha, o texto continua na caixa e as contagens ficam iguais. | LLM falso em modo `lento` (passa do limite de 5 s da aceitação, ADR-10) e `resposta_invalida`. |
| CT-A046 | UC-05 | — (E3) | Dado um texto sem nenhum nome, quando o organizador pede para estruturar, então aparece "Nenhum nome de jogador encontrado no texto. Confira se colou a lista inteira." e nada é gravado. | LLM falso devolve lista vazia. |
| CT-A047 | UC-05 | — (A4, A7, RN-27) | Dado a conferência, quando o organizador corrige o número de um item, remove um item que não é jogador, acrescenta um item que faltou, depois corrige o texto e estrutura de novo, então a conferência reflete a nova estruturação. Depois de confirmar, a anotação "ata 3" fica na presença e o cadastro de rafael não muda. | O item acrescentado é classificado por `POST /api/casamentos`. |
| CT-A048 | UC-06 | CA-38 | Dado o jogo conferido de 10/12/2026 com A e B presentes na linha, quando o organizador cola uma nova versão com A e C e confirma, então T-08 mostra A e C e não mostra B. O histórico do jogo traz o texto anterior com a data da troca. | A, B e C avulsos. |
| CT-A049 | UC-06 | CA-39 | Dado B avulso com cobrança aberta e sem pagamento no jogo de 10/12/2026, quando a nova versão sem B é confirmada, então a cobrança de B fica dispensada com o motivo "lista substituída em 16/12/2026" e sai de T-13. | Relógio 16/12/2026. |
| CT-A050 | UC-06 | CA-40 | Dado B avulso com a cobrança do jogo paga, quando a nova versão sem B é confirmada, então a cobrança continua paga e o pagamento continua ligado a ela. Aparece em T-19 uma pendência aberta para B nesse jogo. | Pagamento de R$ 25,00 pelo extrato (UC-10). |
| CT-A051 | UC-06 | CA-41 | Dado B avulso com cobrança de R$ 25,00 e pagamento de R$ 10,00, quando a nova versão marca B como falta e é confirmada, então a cobrança continua aberta com saldo R$ 15,00 e aparece uma pendência para B. | Pagamento em dinheiro de R$ 10,00 (UC-09). |
| CT-A052 | UC-06 | CA-42 | Dado C avulso fora da versão anterior, quando a nova versão o traz presente na linha e é confirmada, então C ganha uma cobrança de avulso de R$ 25,00, vencimento 10/12/2026. | — |
| CT-A053 | UC-06 | CA-43 | Dado A com cobrança de R$ 25,00 no jogo de 10/12/2026 e um avulso novo de R$ 30,00 desde 10/12/2026, quando a nova versão mantém A presente na linha e é confirmada, então A continua com a mesma cobrança de R$ 25,00 e nenhuma cobrança nova. | Nova vigência criada pelo UC-07. A de R$ 25,00 já foi usada e não muda (RN-34). |
| CT-A054 | UC-06 | CA-44 | Dado uma recolagem em conferência, quando o organizador descarta, então presenças, cobranças, pendências, texto atual e versões anteriores do jogo são os mesmos de antes. | Comparação com o estado antes da recolagem. |
| CT-A055 | UC-06 | — (RN-29 b, RN-30) | Dado o jogo com os avulsos A, B e D presentes na linha, todos com cobrança aberta sem pagamento, quando a nova versão põe B na reserva, põe D em goleiro fixo e traz C novo, então T-10 mostra antes de confirmar: quem entra, quem sai, quem muda de situação, a cobrança a criar (C) e as dispensas (B e D). Depois de confirmar, B e D ficam dispensadas com o motivo de RN-29. | — |
| CT-A056 | UC-06 | — (E3) | Dado uma recolagem pronta que cria uma pendência (B, com cobrança paga, sai da lista) e uma falha de gravação forçada, quando o organizador confirma, então aparece aviso, a conferência continua na tela e o jogo continua igual ao de antes. | Gatilho de falha `before insert on pendencia`. |
| CT-A057 | UC-07 | CA-45 | Dado avulso de R$ 25,00 desde 01/12/2026 e de R$ 30,00 desde 01/02/2027, quando são confirmadas as listas de 10/12/2026 e 04/02/2027 com o avulso Naaldi presente na linha, então as cobranças de Naaldi são de R$ 25,00 e R$ 30,00. | Relógio 05/02/2027. |
| CT-A058 | UC-07 | CA-46 | Dado T-11, quando o organizador grava avulso de R$ 0,00 (e depois R$ -5,00 e R$ 25,001), então o sistema recusa cada um com "Informe um valor maior que zero, com no máximo dois centavos." e nenhuma configuração é gravada. | — |
| CT-A059 | UC-07 | CA-47 | Dado mensalidade desde 01/12/2026, quando o organizador grava outra mensalidade desde 01/12/2026, então o sistema recusa. | — |
| CT-A060 | UC-07 | CA-48 | Dado mensalidade de R$ 120,00 já usada nas mensalidades de 12/2026, quando o organizador tenta mudar o valor dela, então o sistema recusa e orienta criar nova vigência. Quando ele cria mensalidade de R$ 130,00 desde 01/01/2027, as mensalidades de 12/2026 continuam de R$ 120,00. | — |
| CT-A061 | UC-07 | CA-49 | Dado mensalidade com dia de vencimento 31, quando as mensalidades de 02/2027 são geradas, então o vencimento é 28/02/2027. | Mensalidade R$ 120,00 desde 01/12/2026, dia 31. Um mensalista ativo. |
| CT-A062 | UC-07 | — (A1, E1) | Dado uma configuração de avulso não usada, quando o organizador corrige o valor e depois a exclui, então as duas operações são aceitas. Com dia de vencimento 0 ou 32, ou com a data vazia, a gravação é recusada. | — |
| CT-A063 | UC-08 | CA-50 | Dado três mensalistas ativos (M1, M2, M3), o mensalista inativo M4 e mensalidade de R$ 120,00 desde 01/12/2026 com vencimento dia 10, quando o organizador gera 12/2026 em T-12, então existem três mensalidades de R$ 120,00, referência 12/2026, vencimento 10/12/2026, abertas. M4 não tem mensalidade. | — |
| CT-A064 | UC-08 | CA-51 | Dado as mensalidades de 12/2026 geradas e o mensalista M5 cadastrado depois, quando o organizador gera 12/2026 de novo, então a prévia mostra M1 a M3 como já atendidos e só a mensalidade de M5 é criada. | — |
| CT-A065 | UC-08 | CA-52 | Dado a mensalidade de 12/2026 de M1 dispensada, quando o organizador gera 12/2026 de novo, então nenhuma mensalidade nova é criada para M1. | Dispensa pelo UC-12. |
| CT-A066 | UC-08 | CA-53 | Dado nenhuma mensalidade vigente em 01/11/2026, quando o organizador pede para gerar 11/2026, então o sistema avisa e nenhuma cobrança é criada. | Variantes: só mensalidade desde 01/12/2026; mensalidade desde 15/11/2026. |
| CT-A067 | UC-08 | CA-54 | Dado o mensalista "Goleiro Mensal" com posição padrão goleiro, quando o organizador abre a prévia de 12/2026, então aparece o alerta com o nome dele. Ao confirmar, a mensalidade dele é gerada. | — |
| CT-A068 | UC-08 | CA-55 | Dado nenhum jogador mensalista, quando o organizador pede para gerar 12/2026, então o sistema avisa para marcar os mensalistas no cadastro e nenhuma cobrança é criada. | Só avulsos cadastrados. |
| CT-A069 | UC-08 | CA-56 | Dado o mensalista M1 marcado falta no jogo de 03/12/2026 e presente na linha no de 10/12/2026, quando as mensalidades de 12/2026 são geradas, então M1 tem uma mensalidade de R$ 120,00 e nenhuma cobrança de avulso. | Premissa de leitura do CA, ver Pendências (P-18). |
| CT-A070 | UC-08 | CA-57 | Dado mensalidade vigente desde 01/12/2026 e hoje 16/12/2026, quando o organizador gera 01/2027, então as mensalidades de 01/2027 são criadas com vencimento 10/01/2027 (A2, mês futuro). | — |
| CT-A071 | UC-08 | — (A1) | Dado todos os mensalistas ativos com mensalidade de 12/2026, quando o organizador pede para gerar 12/2026, então vê "Nada a gerar..." e não há opção de confirmar. | — |
| CT-A072 | UC-08 | — (E3) | Dado a prévia de 12/2026 com três mensalidades e uma falha de gravação forçada, quando o organizador confirma, então aparece "Não foi possível gerar. Nenhuma mensalidade foi criada." e nenhuma mensalidade é gravada. | Gatilho que falha na segunda inserção em `cobranca`. |
| CT-A073 | UC-09 | CA-58 | Dado a cobrança aberta de R$ 25,00, quando o organizador marca como paga em dinheiro em D-01, com data 10/12/2026 e sem mudar o valor, então a cobrança fica paga. Ela tem um pagamento em dinheiro de R$ 25,00 com data 10/12/2026 e sai de T-13. | Relógio 16/12/2026. |
| CT-A074 | UC-09 | CA-59 | Dado a cobrança aberta de R$ 25,00, quando o organizador registra R$ 10,00 e depois R$ 15,00 em dinheiro, então depois do primeiro ela está aberta com saldo R$ 15,00. Depois do segundo, está paga, com soma exata de R$ 25,00. | Variante de precisão: cobrança de R$ 25,00 paga com R$ 8,33 + R$ 8,33 + R$ 8,34 (RNF-09). |
| CT-A075 | UC-09 | CA-60 | Dado saldo de R$ 25,00, quando o organizador registra R$ 25,01 (e depois R$ 0,00 e R$ -1,00), então o sistema recusa e nenhum pagamento é gravado. | — |
| CT-A076 | UC-09 | CA-61 | Dado hoje 16/12/2026, quando o organizador registra pagamento com data 17/12/2026 (e depois com data vazia), então o sistema recusa. | Relógio 16/12/2026. |
| CT-A077 | UC-09 | CA-62 | Dado uma cobrança paga e uma dispensada, quando o organizador abre cada uma, então não há opção de marcar como paga em dinheiro (E3). | — |
| CT-A078 | UC-09 | CA-63 | Dado uma cobrança paga por um único pagamento em dinheiro de R$ 25,00, quando o organizador exclui esse pagamento em T-15, então a cobrança volta a aberta com saldo R$ 25,00 e volta a T-13. | — |
| CT-A079 | UC-09 | — (A2, RN-44) | Dado uma cobrança com um pagamento de R$ 10,00 em dinheiro e outro de R$ 15,00 do extrato, quando o organizador abre os pagamentos, então só o de dinheiro tem opção de excluir. Depois da exclusão, a cobrança fica aberta com saldo R$ 10,00. | — |
| CT-A080 | UC-10 | CA-64 | Dado um extrato com três créditos e duas saídas, quando o organizador o envia em T-16, então T-17 mostra três entradas, com data, pagador, valor e descrição, e nenhuma saída. | Arquivo sintético "extrato-dez-2026.pdf". Rodada do gate: o LLM falso devolve os cinco lançamentos, três com natureza `credito` e dois `debito`. Variante: mais um `indefinida`. Ela prova RN-46 no sistema. Rodada `@provedor-real`, fora do gate: prova a leitura da natureza pelo provedor. |
| CT-A081 | UC-10 | CA-65 | Dado "Carlos" com o apelido "CARLOS A SOUZA", de origem extrato, e cobranças abertas de R$ 25,00 com vencimentos 03/12 e 10/12/2026, quando chega uma entrada de "Carlos A Souza", R$ 25,00, em 10/12/2026, então a sugestão é Carlos e a cobrança de 10/12/2026. | — |
| CT-A082 | UC-10 | CA-66 | Dado cobranças abertas de R$ 25,00 de Carlos e de Alexsandro, convidado dele, quando o organizador liga uma entrada de R$ 50,00 às duas e confirma, então as duas ficam pagas. Cada uma tem um pagamento de R$ 25,00 ligado à mesma entrada, que fica conciliada. | — |
| CT-A083 | UC-10 | CA-67 | Dado as mensalidades de 12/2026 e 01/2027 de M1, de R$ 120,00 cada, quando uma entrada de R$ 240,00 é ligada às duas e confirmada, então as duas ficam pagas. | 01/2027 gerada antes (UC-08, A2). |
| CT-A084 | UC-10 | CA-68 | Dado a mensalidade aberta de R$ 120,00, quando uma entrada de R$ 60,00 é ligada a ela e confirmada, então ela continua aberta com saldo R$ 60,00. | — |
| CT-A085 | UC-10 | CA-69 | Dado um extrato já confirmado, quando o organizador envia o mesmo arquivo de novo, então todas as entradas aparecem como "já importada", aparece "Nenhuma entrada nova. Todas já foram importadas." e não há opção de confirmar (A6). O número de entradas e pagamentos fica igual. O LLM falso não recebe nova chamada. | Mesmo arquivo (mesmo SHA-256). A leitura guardada é reaproveitada (ADR-05). |
| CT-A086 | UC-10 | CA-70 | Dado o extrato de 01/12 a 15/12/2026 confirmado, quando o organizador envia o de 10/12 a 31/12/2026, então aparecem como novas só as entradas de 16/12 a 31/12 e a entrada de 15/12 que não estava no primeiro. As outras de 10/12 a 15/12 aparecem como "já importada" e nenhum pagamento é duplicado. | Relógio 02/01/2027. O segundo arquivo tem uma entrada de 15/12 ausente no primeiro. LLM falso roteirizado pelo SHA-256 de cada arquivo. No segundo, uma entrada repetida vem com pontuação diferente no pagador ("MARIA SOUZA." em vez de "Maria Souza"), para provar a normalização (ADR-06). |
| CT-A087 | UC-10 | CA-71 | Dado um extrato com duas entradas iguais (mesma data, valor, pagador e descrição), quando ele é confirmado, então existem duas entradas. Reenviado, nenhuma entrada nova aparece. | Duas entradas "Zé", R$ 25,00, 10/12/2026, "PIX RECEBIDO". |
| CT-A088 | UC-10 | CA-72 | Dado uma entrada de "Maria Souza" conciliada para "Zé", quando chega outro extrato com entrada de "Maria Souza", então a sugestão é Zé e os apelidos de Zé mostram "Maria Souza" com origem extrato. | — |
| CT-A089 | UC-10 | CA-73 | Dado uma entrada marcada como ignorada, com motivo, e confirmada, quando o mesmo extrato é enviado de novo, então a entrada aparece como "já importada", não volta para conciliação e não tem pagamento. | — |
| CT-A090 | UC-10 | CA-74 | Dado uma entrada sem nome do pagador, de R$ 25,00 em 10/12/2026, uma cobrança aberta de R$ 25,00 com vencimento 10/12/2026 e outra de R$ 25,00 com vencimento 03/12/2026, quando a conferência aparece, então a sugerida é a de 10/12/2026. | — |
| CT-A091 | UC-10 | CA-75 | Dado o LLM falso fora do ar, quando o organizador envia o extrato, então aparece "Não foi possível ler o extrato agora. O arquivo está guardado e nada foi gravado. Tente ler de novo.". O arquivo aparece em T-16 com a situação "Leitura falhou" e nenhuma entrada é gravada. Com o LLM falso de volta, "Ler de novo" leva à conferência. | LLM falso em modo `fora_do_ar`, depois `normal`. |
| CT-A092 | UC-10 | CA-76 | Dado uma entrada de R$ 25,00, quando o organizador a liga a duas cobranças de R$ 25,00, com R$ 25,00 cada, então o sistema não confirma e aponta a entrada ("A soma das partes..."). | — |
| CT-A093 | UC-10 | CA-77 | Dado uma conferência com uma entrada de "Maria Souza" ligada a Zé e uma falha de gravação forçada, quando o organizador confirma, então nenhuma entrada, pagamento ou apelido é gravado e as cobranças continuam abertas. | Gatilho de falha `before insert on pagamento`. |
| CT-A094 | UC-10 | CA-78 | Dado um arquivo de tipo não aceito, quando o organizador o envia, então o sistema recusa com "Tipo de arquivo não aceito. Envie PDF ou imagem." e o arquivo não aparece em T-16. Os tipos aceitos (PDF, PNG, JPEG, WEBP) são enviados sem recusa. | Recusados: ".zip" e ".zip" renomeado para ".pdf" (o tipo é conferido pelos bytes iniciais). Aceitos: PDF, PNG, JPEG e WEBP sintéticos. O limite de 10 MB fica em CT-I071. |
| CT-A095 | UC-10 | CA-79 | Dado um extrato confirmado com uma entrada pendente, quando o organizador o reabre em "Conciliar pendentes" e concilia essa entrada, então ela fica conciliada e a cobrança ligada recebe o pagamento. | — |
| CT-A096 | UC-10 | CA-80 | Dado uma entrada lida com R$ 5,00 e corrigida para R$ 50,00 antes de confirmar, quando o mesmo extrato é enviado de novo, então a entrada aparece como "já importada" e o pagamento gravado é de R$ 50,00. | LLM falso devolve R$ 5,00. O reenvio usa a leitura guardada, sem nova chamada. |
| CT-A097 | UC-10 | — (E4) | Dado uma entrada de R$ 50,00 e uma cobrança com saldo R$ 25,00, quando o organizador põe R$ 30,00 nessa cobrança, então o sistema não confirma e aponta a entrada. | — |
| CT-A098 | UC-10 | — (E5) | Dado uma conferência com uma entrada ligada a uma cobrança que foi paga em dinheiro em outra aba antes da confirmação, quando o organizador confirma, então o sistema não confirma e aponta a entrada ("Esta cobrança não está mais em aberto."). | — |
| CT-A099 | UC-10 | — (RN-51) | Dado uma entrada de R$ 30,00 e uma cobrança de avulso de R$ 25,00, quando o organizador liga R$ 25,00 a ela e confirma, então a cobrança fica paga. A entrada fica conciliada com R$ 5,00 não distribuídos e o jogador não tem crédito. | Premissa RN-51 (P-04 aberta). |
| CT-A100 | UC-10 | — (E3, A7) | Dado um extrato só com saídas, quando o organizador o envia, então aparece "Nenhuma entrada de crédito encontrada neste arquivo." e nenhuma entrada é gravada. Dado outro extrato em conferência, quando o organizador descarta, então o arquivo continua guardado com a situação "Não conferido" em T-16 e nenhuma entrada ou pagamento é gravado. | — |
| CT-A101 | UC-10 | — (RN-52) | Dado M1 sem a mensalidade de 02/2027 gerada, quando chega uma entrada de R$ 240,00 de M1, então só as mensalidades já geradas aparecem para ligar. | — |
| CT-A102 | UC-11 | CA-81 | Dado Carlos com uma mensalidade aberta de R$ 120,00 e um avulso pago, e Zé com dois avulsos abertos de R$ 25,00 e um dispensado, quando o organizador abre T-13, então vê Carlos com uma cobrança e total R$ 120,00, Zé com duas e total R$ 50,00, e total geral R$ 170,00. Cada linha mostra tipo, referência, valor, valor pago, saldo e vencimento. | — |
| CT-A103 | UC-11 | CA-82 | Dado um avulso de R$ 25,00 com pagamento de R$ 10,00, quando o organizador abre T-13, então a cobrança mostra pago R$ 10,00 e saldo R$ 15,00, e o total usa R$ 15,00. | — |
| CT-A104 | UC-11 | CA-83 | Dado hoje 16/12/2026, uma cobrança aberta com vencimento 10/12/2026 e outra com 20/12/2026, quando o organizador abre T-13, então só a primeira aparece com a etiqueta "Vencida". | Relógio 16/12/2026. |
| CT-A105 | UC-11 | CA-84 | Dado nenhuma cobrança aberta, quando o organizador abre T-13, então vê "Nenhuma cobrança em aberto.". | — |
| CT-A106 | UC-11 | CA-85 | Dado Zé com uma cobrança paga e uma dispensada com motivo, quando o organizador abre T-15 de Zé, então vê as duas: a primeira com o pagamento (data, valor, forma, entrada do extrato) e a segunda com o motivo. | — |
| CT-A107 | UC-11 | — (A1) | Dado cobranças abertas de mensalidade e de avulso de Carlos e Zé, quando o organizador filtra por avulso e depois por Zé, então a tela e os totais mostram só o que passa no filtro. | — |
| CT-A108 | UC-12 | CA-86 | Dado um avulso aberto de R$ 25,00, quando o organizador o dispensa em D-02 com o motivo "jogou só 10 minutos", então ele sai de T-13 e aparece em T-15 como dispensado, com o motivo e a data 16/12/2026. | — |
| CT-A109 | UC-12 | CA-87 | Dado uma cobrança aberta, quando o organizador confirma a dispensa com o motivo vazio, então o sistema recusa com "Informe o motivo." e a cobrança continua aberta. | — |
| CT-A110 | UC-12 | CA-88 | Dado uma cobrança paga, quando o organizador a abre, então não há opção de dispensar. | — |
| CT-A111 | UC-12 | CA-89 | Dado um avulso de R$ 25,00 com pagamento de R$ 10,00, quando o organizador o dispensa, então o sistema avisa antes que o pagamento fica registrado (A1). Depois, o pagamento de R$ 10,00 continua ligado à cobrança dispensada. | — |
| CT-A112 | UC-12 | — (E2, RN-58) | Dado uma cobrança dispensada, quando o organizador a abre, então não há opção de dispensar de novo nem de desfazer a dispensa. | Premissa RN-58 (P-05 aberta). |
| CT-A113 | UC-13 | CA-90 | Dado a pendência criada em CT-A050, quando o organizador abre T-19, então vê o jogo de 10/12/2026, o jogador B, a cobrança paga, o pagamento e o motivo. | Estado final de CT-A050. |
| CT-A114 | UC-13 | CA-91 | Dado essa pendência, quando o organizador escolhe dispensar com motivo em D-03, então a cobrança fica dispensada, o pagamento continua ligado a ela e a pendência fica resolvida. | — |
| CT-A115 | UC-13 | CA-92 | Dado essa pendência, com pagamento de R$ 25,00 do extrato, e uma cobrança aberta de R$ 25,00 de B no jogo de 17/12/2026, quando o organizador move o pagamento para ela, então a cobrança de 17/12/2026 fica paga com o pagamento ligado à mesma entrada do extrato. A de origem fica dispensada e a pendência fica resolvida. | Relógio 18/12/2026. |
| CT-A116 | UC-13 | CA-93 | Dado um destino com saldo R$ 15,00, quando o organizador tenta mover R$ 25,00, então o sistema recusa, a pendência continua aberta e as cobranças não mudam. | — |
| CT-A117 | UC-13 | CA-94 | Dado uma pendência, quando o organizador escolhe manter, então a pendência fica resolvida e a cobrança continua paga, sem mudança. | — |
| CT-A118 | UC-13 | — (E1, E2, A1, A2) | Dado uma pendência aberta, quando o organizador tenta mover para uma cobrança dispensada e depois dispensar sem motivo, então as duas tentativas são recusadas. Resolvida a pendência, T-19 mostra "Nenhuma pendência." e, com o filtro de resolvidas, mostra a decisão. | — |
| CT-A119 | UC-13 | — (RN-60, RN-61) | Dado uma pendência com pagamento de R$ 25,00, quando o organizador move R$ 10,00 para uma cobrança de B e R$ 15,00 para uma de C, então as duas recebem as partes e a origem fica dispensada. Com falha de gravação forçada, nada muda e a pendência continua aberta (E3). | Gatilho de falha `before insert on pagamento`. |
| CT-A120 | UC-14 | CA-95 | Dado um jogador com 3 presenças e 1 falta em jogos migrados, e 1 presença e 1 reserva em jogos do sistema, quando o organizador o consulta em T-20, então vê 6 jogos e os totais: 4 presenças, 1 falta e 1 reserva. | Carga da exportação sintética base para "Jogador Teste" + dois jogos pelo UC-05. |
| CT-A121 | UC-14 | CA-96 | Dado o jogo de 10/12/2026 com uma versão substituída (UC-06), quando o organizador o consulta em T-08, então vê o texto atual, o texto anterior com a data da troca e a lista da versão atual. | Estado final de CT-A048. |
| CT-A122 | UC-14 | CA-97 | Dado um jogador presente no jogo de 10/12/2026, quando a lista é colada de novo com ele marcado falta, então a consulta dele mostra uma presença a menos e uma falta a mais, sem outra ação. | — |
| CT-A123 | UC-14 | CA-98 | Dado o jogo migrado de 21/08/2025, quando o organizador o consulta em T-08, então vê data, local, origem migração e as presenças e faltas num grupo só ("Lista (seção não informada no Histórico)"), sem texto de lista. | Carga da exportação sintética base. |
| CT-A124 | UC-14 | — (A2) | Dado um jogador com jogos em 2025 e em 12/2026, quando o organizador limita a consulta a 01/12/2026 a 31/12/2026, então só os jogos de 12/2026 aparecem e os totais contam só eles. | — |
| CT-A125 | UC-15 | CA-99 | Dado a exportação real do Histórico, quando o organizador roda `bin/pdq migracao preparar`, então a revisão traz "JARDEL - GK - AMIGO GUILHERME GK" com nome "Jardel", convidante "Guilherme" e posição goleiro, e "PATRICK (CONVIDADO ANDRE ABEL)" com nome "Patrick" e convidante "Andre Abel". Cada um vem com o texto original ao lado. | `@historico-real`. Banco limpo. No gate, a regra fica provada com nomes fictícios em CT-I101. |
| CT-A126 | UC-15 | CA-100 | Dado a revisão aprovada e o banco limpo, quando o organizador roda a carga, então o banco tem: 145 jogadores, todos avulsos e ativos; 127 jogos de 23/02/2023 a 21/08/2025; 2.371 presenças presentes; 16 faltas; 0 cobranças; 0 pagamentos. | `@historico-real`. Exportação real + revisão aprovada. |
| CT-A127 | UC-15 | CA-101 | Dado a carga feita, quando o organizador consulta T-05, então existem só "Fair Play", com 103 jogos, e "Bora Bola", com 24. | `@historico-real`. |
| CT-A128 | UC-15 | CA-102 | Dado a carga feita, quando o organizador procura jogos em 07/09/2023, 12/10/2023, 28/12/2023 e 28/08/2025, então nenhum existe. | `@historico-real`. |
| CT-A129 | UC-15 | CA-103 | Dado o SHA-256 do arquivo exportado antes da preparação, quando a preparação e a carga terminam, então o SHA-256 é o mesmo e é o que o script imprime antes e depois. | Rodada do gate com a exportação sintética base. Rodada `@historico-real` com a exportação real. |
| CT-A130 | UC-15 | CA-104 | Dado o banco com um jogador cadastrado, quando o organizador roda a carga, então o script recusa (saída 3) e o banco continua só com aquele jogador. Variantes: o mesmo com só um local; e rodando a preparação (E1). | Exportação sintética. |
| CT-A131 | UC-15 | CA-105 | Dado uma exportação de teste com a célula "x?" numa quinta, quando o organizador roda a preparação, então o script para (saída 2), aponta o jogador e a data da célula, e nada é gravado. | Exportação sintética com "x?" em "Jogador Teste" / 15/05/2025. |
| CT-A132 | UC-15 | CA-106 | Dado dois bancos limpos e os mesmos arquivos, quando a carga roda em cada um, então as contagens de jogadores, jogos, presenças, faltas, locais e apelidos são iguais. | Rodada do gate com a exportação sintética + revisão. Rodada `@historico-real` com a real. |
| CT-A133 | UC-15 | CA-107 | Dado a carga feita, quando o organizador cola uma lista com o texto original de um nome composto, então o item aparece reconhecido como o jogador separado. | Jogo aberto de 10/12/2026. LLM falso devolve o nome como escrito. Rodada do gate: exportação sintética com "FULANO - GK - AMIGO BELTRANO GK" → "Fulano". Rodada `@historico-real`: "JARDEL - GK - AMIGO GUILHERME GK" → "Jardel". |
| CT-A134 | UC-15 | CA-108 | Dado uma revisão com convidante "Fulano", que não é jogador da aba, quando o organizador roda a carga, então o script para (saída 2), aponta a linha e o motivo `convidante_inexistente`, e nada é gravado. | Exportação sintética + revisão alterada. |
| CT-A135 | UC-15 | — (E3, E4, E5) | Dado três casos: uma exportação sintética com data repetida na linha 5, outra com coluna marcada sem local na linha 1, e uma revisão com linha que não existe na exportação. Quando o organizador roda o script em cada caso, então cada rodada para, lista as colunas ou linhas e nada é gravado. | Três exportações sintéticas. |
| CT-A136 | UC-15 | — (RN-65, RN-66, RN-67, A1) | Dado uma exportação sintética com: "Bora bola" e "Bora Bola" na linha 1; uma coluna vazia; um convidante fora da aba; "GK" com POSICAO L; e um nome simples. Quando o organizador roda a preparação e a carga, então: há um só local "Bora Bola"; a coluna vazia não vira jogo; o convidante fica vazio e sinalizado (`convidante_nao_encontrado`); o "GK" com L fica sinalizado (`gk_com_posicao_l`); o nome simples vem sem sinalização; e cada jogador tem o texto original como primeiro apelido. | Exportação sintética. |
| CT-A137 | UC-16 | CA-109 | Dado a carga feita sem erro, quando o organizador roda `bin/pdq migracao conferir`, então o relatório diz "CONFERE" (saída 0) e mostra 145 jogadores, 127 quintas, 2.371 presenças e 16 faltas. | `@historico-real`. No gate, a mesma regra roda com a exportação sintética em CT-I106. |
| CT-A138 | UC-16 | CA-110 | Dado um banco de teste em que uma presença de "Jogador Teste" em 21/08/2025 foi removida depois da carga, quando o organizador roda a conferência, então o relatório diz "DIVERGE" (saída 1) e aponta o jogador e a quinta de 21/08/2025, com 1 na aba e 0 no banco. | Exportação sintética base. Banco descartável. Remoção direta no banco. |
| CT-A139 | UC-16 | CA-111 | Dado a coluna de total da aba com valor diferente da contagem de X do jogador, quando o organizador roda a conferência, então essa diferença não aparece como divergência. | Exportação sintética com total alterado. A real também tem totais desatualizados (RN-70). |
| CT-A140 | UC-16 | CA-112 | Dado as contagens do banco e o SHA-256 da exportação antes da conferência, quando ela termina, então as contagens e o SHA-256 são os mesmos. | Exportação sintética base. |
| CT-A141 | UC-16 | — (E1) | Dado o caminho de uma exportação inexistente (e, em outra rodada, um arquivo ilegível), quando o organizador roda a conferência, então o script avisa (saída 4) e não gera relatório. | — |
| CT-A142 | — | — (RNF-03) | Dado o sistema de aceitação rodando na estação, quando um contêiner na rede Docker tenta abrir o endereço da estação na porta da aplicação e na do Postgres, então as duas conexões são recusadas. | Contêiner descartável na rede padrão do Docker. |
| CT-A143 | — | — (RNF-06) | Dado o banco com a carga do Histórico e um mês de uso simulado, quando `bin/pdq-backup` roda e `bin/pdq-backup verificar` restaura num banco limpo, então o resultado é "CONFERE". As contagens de jogadores, jogos, presenças, cobranças e pagamentos são iguais às de origem. | Exportação sintética base + massa de um mês. |
| CT-A144 | — | — (RNF-13) | Dado a base com o Histórico real e um ano de uso simulado, quando o organizador abre T-13, então ela abre em até 2 segundos. | `@historico-real`. Massa de volume: 52 jogos de sistema, 12 meses de mensalidades. |
| CT-A145 | — | — (RNF-11, RNF-12) | Dado as primeiras listas e extratos reais, quando o organizador estrutura e lê, então o tempo até a conferência é medido. A meta é até 30 s por lista de até 40 nomes e até 2 min por extrato de um mês, em 95% das vezes. | `@provedor-real`. Medição manual, fora da suíte automática. |
| CT-A146 | — | — (RNF-14) | Dado um extrato do Inter e um de outro banco, quando o organizador envia cada um, então data, pagador e valor de cada crédito são lidos corretamente. | `@provedor-real`. Falta amostra de outro banco (P-21). |
| CT-A147 | — | — (RNF-15) | Dado um extrato confirmado, quando o organizador abre uma entrada conciliada, então consegue abrir o arquivo de origem do extrato, com o mesmo conteúdo enviado. | Complementa CA-96 (lista) e CA-75 (arquivo guardado). |
| CT-A148 | UC-01 | — (A2, P-14, ADR-07) | Dado uma conferência em T-09 com "Zé Novo" preenchido para cadastro e "Bruno" ligado a Bruno Silva, e 8 h e 1 min sem requisição, quando o organizador pede para confirmar, então vai para T-01 e nada é gravado. Depois de entrar, ele volta a T-09 com o texto, os itens e as escolhas restaurados. Variante: depois de sair (logout) e entrar de novo, o rascunho não volta. | Relógio ajustável. Rascunho no `sessionStorage` da aba. |
| CT-A149 | UC-10 | — (P-15, ADR-05) | Dado cinco extratos: um em leitura (LLM falso lento), um com leitura falha, um lido e não confirmado, um confirmado com entrada pendente e um só com saídas. Quando o organizador abre T-16, então eles mostram, nesta ordem, "Lendo…", "Leitura falhou", "Não conferido", "Com pendentes" e "Conciliado". Em "Não conferido", "Conferir" abre T-17 sem nova chamada ao LLM falso. | LLM falso roteirizado pelo SHA-256 de cada arquivo. |

## Parte integração
Convenções:
- Os CTs rodam em `backend/src/test/java/br/pdq/integracao/<modulo>/*IT.java` (Failsafe, etapa `integracao` do gate), contra Postgres 18 do Testcontainers e WireMock 3 no lugar do provedor.
- CT-I093 a CT-I096 são de nível unidade (`*Test.java`, Surefire, etapa `build`), porque testam objetos de domínio puros. Ficam aqui porque fixam o critério de RN-20 e RN-48 que a arquitetura definiu (ADR-06).
- CT-I108 roda nas etapas `lint` e `integracao`. CT-I092 fica fora do gate.
- **Caminho permitido:** pedido válido produz o efeito e a resposta do contrato.
- **Caminho proibido:** pedido recusado por acesso ou regra (401, 403, 409, 421, 422, saídas 2 e 3 da linha de comando). Nada é gravado.
- **Caminho de erro:** entrada malformada, recurso inexistente ou falha técnica (400, 404, 413, 415, 500, 502, 504, saídas 1, 4 e 5). Nada é gravado ou gravado pela metade.
- **Sessão e CSRF:** o caminho proibido por falta de sessão ou de CSRF vale para todos os contratos HTTP e é provado uma vez, sobre o catálogo inteiro (CT-I002, CT-I003). As linhas de cada contrato tratam os proibidos de regra.
- **"Nada gravado":** contagem de todas as tabelas antes e depois, pelo apoio `ContagemTabelas`.

| CT | Contrato ou componente | Cenário | Caminho | Dados |
|---|---|---|---|---|
| CT-I001 | Catálogo de rotas (C-02, RNF-02) | Dado o contexto Spring com o perfil `uso`, quando o teste lê as rotas registradas no servidor e o catálogo, então os dois conjuntos (método + padrão de rota) são iguais. Rota registrada fora do catálogo ou rota do catálogo sem controlador faz o teste falhar. Cada rota da SPA do catálogo devolve 200 com o arquivo base da interface, sem nenhum dado da massa. | permitido | `contratos/catalogo-rotas.json`. Massa base. |
| CT-I002 | Todas as operações `/api` (C-02, RNF-02, RN-01, CA-04) | Dado nenhum cookie de sessão, quando o teste chama cada operação do catálogo com o corpo de exemplo, então todas respondem 401 `sessao_ausente` em `application/problem+json`, salvo `POST /api/sessao`. O corpo não contém nome, valor nem data da massa. As contagens ficam iguais e o WireMock não recebe chamada. | proibido | Catálogo. Massa base com "Naaldi", "Carlos" e cobrança de 2500 centavos. |
| CT-I003 | Operações que mudam estado (C-02, CSRF) | Dado uma sessão válida, quando o teste chama cada operação POST, PUT e DELETE do catálogo sem o cabeçalho `X-XSRF-TOKEN` (e de novo com um valor diferente do cookie `XSRF-TOKEN`), então todas respondem 403 `csrf_invalido` e as contagens ficam iguais. | proibido | Catálogo. |
| CT-I004 | Convenções HTTP (C-02, CA-05) | Dado uma sessão válida, quando o teste chama cada GET do catálogo, então toda resposta `/api` (200 e 4xx) tem `Cache-Control: no-store`. Erro: corpo JSON malformado num POST → 400 `requisicao_invalida`, com `status`, `codigo` e `detalhe` (RFC 9457), e nada gravado. | permitido / erro | Catálogo. Corpo "{nome:". |
| CT-I005 | Filtro de `Host` e endereço (C-02, RNF-03) | Dado o servidor de teste, quando o pedido chega com `Host: localhost:8080` ou `127.0.0.1:8080`, então é atendido. Com `Host: pdq.exemplo:8080` ou `192.168.0.10:8080`, responde 421 `host_invalido` e nada é gravado. A propriedade `server.address` do perfil `uso` vale `127.0.0.1`. | permitido / proibido | — |
| CT-I006 | Fronteira do suporte de teste (C-15, ADR-10) | Dado o contexto do perfil `uso` (o mesmo de `pdq.jar`), quando o teste procura rotas `/__teste/*` e beans de relógio ajustável, então não acha nenhum. Um teste ArchUnit confere que `backend` não depende de `br.pdq.suporteaceitacao`. `GET /__teste/relogio` responde 401 ou 404 e nunca 200. | proibido | — |
| CT-I007 | CT-API-01 Entrar | Dado o usuário ativo "organizador", quando `POST /api/sessao` traz login e senha corretos e o token CSRF, então responde 200 `{login:"organizador", hoje:"2026-12-16"}`, com `hoje` vindo do `Clock`. O cookie `PDQSESSAO` vem `HttpOnly`, `SameSite=Strict`, `Path=/`. `GET /api/sessao` em seguida responde 200. | permitido | Usuário criado pelo serviço de CT-CLI-01. `Clock` fixo em 2026-12-16T10:00-03:00. |
| CT-I008 | CT-API-01 Entrar (RN-02) | Dado o usuário ativo "organizador", o inativo "antigo" e o inexistente "ninguem", quando se entra com senha errada no primeiro, senha certa no segundo e qualquer senha no terceiro, então os três respondem 401 `credenciais_invalidas` com corpo idêntico e nenhuma sessão autenticada é criada. O codificador de senha é chamado nos três casos, para o custo ser o mesmo. | proibido | Espião no `PasswordEncoder`. |
| CT-I009 | CT-API-01 Entrar | Corpo sem `senha` ou JSON malformado → 400 `requisicao_invalida`. Pedido sem token CSRF → 403 `csrf_invalido`. Em todos os casos, nenhum cookie de sessão autenticada. | erro / proibido | — |
| CT-I010 | Hash da senha (C-02, C-12, RNF-01) | Dado "organizador" criado com uma senha conhecida, quando o teste lê `usuario.hash_senha`, então o valor começa com `$argon2id$` e não contém a senha nem a sua forma em base64. A senha não aparece em nenhuma coluna de texto do banco (varredura de `information_schema.columns`), nem no log capturado. O login com a senha certa entra e com a errada não. | permitido / proibido | `OutputCaptureExtension` para o log. |
| CT-I011 | CT-API-02 Sessão atual (ADR-07) | Dado uma sessão criada às 10:00, quando `GET /api/sessao` é chamado, então responde 200 `{login, hoje, expiraPorInatividadeEm: 18:00}`. Com o relógio avançado 7 h, uma chamada renova a sessão. Mais 7 h depois, ela ainda é válida e `expiraPorInatividadeEm` passou para 8 h depois da última chamada. | permitido | `Clock` mutável do contexto de teste. `PDQ_SESSAO_INATIVIDADE` = 8 h. |
| CT-I012 | CT-API-02 e todas as rotas (P-14, CA-04 E2) | Sem cookie → 401 `sessao_ausente`. Com o relógio avançado 8 h e 1 min desde a última requisição: `GET /api/sessao` → 401 `sessao_expirada`; `POST /api/jogadores` → 401 `sessao_expirada` sem gravar; a chamada seguinte com o mesmo cookie → 401 (sessão invalidada). Com 7 h e 59 min, 200. | proibido | Limites 7 h 59 min e 8 h 01 min. |
| CT-I013 | CT-API-03 Sair | Dado uma sessão válida, quando `DELETE /api/sessao` é chamado com CSRF, então responde 204. O mesmo cookie depois leva a 401 `sessao_ausente` em `GET /api/sessao` e em `GET /api/jogadores`. Sem sessão, `DELETE /api/sessao` → 204. Sem CSRF → 403. | permitido / proibido | — |
| CT-I014 | CT-API-04 Listar jogadores | Dado "João" (apelido "Joao Pedro"), "Naaldi" e "Gustavo" inativo: `busca=joao` acha João; `busca=JOAO PEDRO` acha João pelo apelido; `busca=*naaldi*` acha Naaldi (chave de nome); `situacao=inativos` devolve só Gustavo; `todos` devolve os três. Cada item traz `apelidos[{id, texto, origem}]` e `convidante`. | permitido | — |
| CT-I015 | CT-API-04 Listar jogadores | `situacao=xyz` → 400 `situacao_invalida`. | erro | — |
| CT-I016 | CT-API-05 Ver jogador | Jogador com apelidos de origem cadastro, lista e extrato → 200 com cada origem. Id inexistente → 404 `nao_encontrado`. | permitido / erro | — |
| CT-I017 | CT-API-06 Cadastrar jogador (RN-05, CA-06, CA-09) | `{nome:"Naaldi", tipo:"avulso"}` → 201, com ativo verdadeiro e `nome_chave` "naaldi" gravado. Com apelido "Bruno" já usado por Bruno Silva → 201, com `avisos[{codigo:"apelido_de_outro_jogador", outroJogador: Bruno Silva}]`. | permitido | — |
| CT-I018 | CT-API-06 Cadastrar jogador (RN-04, RN-07, RN-08) | Nome "Bruno Silva" já existente → 409 `confirmacao_necessaria` com `nome_repetido`, nada gravado. O mesmo com `confirmar:true` → 201 (dois jogadores). 422 com `campos`: `nome_vazio` (nome "" e "   "), `tipo_vazio`, `convidante_inexistente` (id 999999), `apelido_vazio`, `apelido_repetido` (apelidos "Joao Pedro" e "  JOÃO   pedro " no mesmo pedido). Nada gravado em nenhum. | proibido | — |
| CT-I019 | CT-API-06 Cadastrar jogador | Gatilho de falha em `jogador_apelido` e cadastro com um apelido → 500 `gravacao_falhou`, sem jogador gravado. JSON malformado → 400. | erro | Gatilho SQL criado pelo teste. |
| CT-I020 | CT-API-07 Alterar jogador (CA-12, INV-06) | Mensalista Marcos com mensalidade de 12/2026 de 12000 centavos: `PUT` com `tipo:"avulso"` → 200. A cobrança continua com 12000, tipo mensalidade e situação aberta. | permitido | — |
| CT-I021 | CT-API-07 Alterar jogador (RN-07, CA-11) | `convidanteId` igual ao próprio id → 422 `convidante_proprio`, e o convidante continua nulo no banco. Nome igual ao de outro jogador → 409 `confirmacao_necessaria`. Id inexistente → 404. | proibido / erro | — |
| CT-I022 | CT-API-08 Adicionar apelido | `{texto:"Alemão"}` → 201 com origem `cadastro`. Texto já usado por outro jogador → 201 com aviso `apelido_de_outro_jogador`. | permitido | — |
| CT-I023 | CT-API-08 Adicionar apelido (RN-08, INV-04, ADR-06) | João com "Joao Pedro": `"  JOÃO   pedro "` → 422 `apelido_repetido`; `"*Joao* Pedro 🔥"` → 422 `apelido_repetido` (chave estendida); `""` → 422 `apelido_vazio`. Um insert direto repetindo `(jogador_id, texto_chave)` viola `unique`. Jogador inexistente → 404. | proibido / erro | — |
| CT-I024 | CT-API-09 Remover apelido | Apelido de João → 204, e o apelido some de CT-API-05. `apelidoId` de outro jogador na rota de João → 404, sem remover. | permitido / erro | — |
| CT-I025 | CT-API-10 Inativar ou reativar | `{ativo:false}` → 200 inativo. `{ativo:true}` → 200 ativo. Id inexistente → 404. | permitido / erro | — |
| CT-I026 | CT-API-11 Excluir jogador (RN-10) | Jogador sem registro, com dois apelidos → 204. Jogador e apelidos somem (`on delete cascade`). | permitido | — |
| CT-I027 | CT-API-11 Excluir jogador (RN-10, INV-05) | Quatro jogadores, cada um com um registro (presença, cobrança, pagamento, convidante de outro) → 409 `jogador_com_registros` com `motivos` contendo o motivo certo. Nada apagado. Id inexistente → 404. | proibido / erro | — |
| CT-I028 | CT-API-12 Locais | `POST {nome:"Fair Play"}` → 201. `GET` → `[{nome:"Fair Play", jogos:0}]`. Depois de abrir um jogo, `jogos:1`. `PUT` para "Fair Play Arena" → 200. Local sem jogo → `DELETE` 204. | permitido | — |
| CT-I029 | CT-API-12 Locais (RN-11, RN-12) | Com "Bora Bola": `POST "  BÓRA   bola "` → 409 `local_repetido` com `localExistente`; renomear "Fair Play" para "bora bola" → 409 `local_repetido`; `DELETE` de local com jogo → 409 `local_com_jogos`; nome "" → 422 `nome_vazio`. Nada muda. | proibido | — |
| CT-I030 | CT-API-12 Locais | Id inexistente em PUT e DELETE → 404. Dois `POST "Fair Play"` simultâneos → um 201 e um 409 `local_repetido`, nunca 500. `unique(nome_chave)` mantém um só registro. | erro | Duas threads com `CountDownLatch`. |
| CT-I031 | CT-API-13 Listar jogos (RN-62) | Jogos migrados e de sistema: filtros `de`, `ate`, `origem` e `situacao` devolvem só os que passam. `presentes`, `faltas` e `reservas` batem com a contagem de `presenca` por situação. | permitido | Exportação sintética base carregada + dois jogos de sistema. |
| CT-I032 | CT-API-13 Listar jogos | `de=2026-13-01` ou `origem=xyz` → 400 `filtro_invalido`. | erro | — |
| CT-I033 | CT-API-14 Abrir jogo (RN-14, RN-15) | `{data:"2026-12-10", localId}` → 201 com `origem:"sistema"` e `situacao:"aberto"`. `{data:"2026-12-09", confirmar:true}` → 201. | permitido | — |
| CT-I034 | CT-API-14 Abrir jogo (RN-13, RN-14) | Data de jogo existente (de sistema e migrado de 2025-08-21) → 409 `jogo_na_data` com `jogoExistente`. 2026-12-09 sem `confirmar` → 409 `confirmacao_necessaria` com `data_nao_e_quinta`. 422 `data_vazia`, `local_vazio`, `local_inexistente`. Contagem de jogos igual. | proibido | — |
| CT-I035 | CT-API-14 Abrir jogo | Dois POST simultâneos na mesma data → um 201 e um 409 `jogo_na_data`, nunca 500 (`unique(data)`). Data "10/12/2026" → 400. | erro | Duas threads. |
| CT-I036 | CT-API-15 Ver jogo | Jogo de sistema conferido e substituído → 200 com: `presencas` (seção, número, `nomeComoEscrito`, situação, anotação), `totais`, `versaoAtual` e `versoesAnteriores` com `substituidaEm`. Jogo migrado → `secao`, `numero`, `nomeComoEscrito` e `anotacao` nulos e `versaoAtual` nulo. Id inexistente → 404. | permitido / erro | — |
| CT-I037 | CT-API-16 Editar jogo (RN-15, RN-17) | Jogo aberto: muda data e local → 200. Jogo conferido ou migrado → 409 `jogo_nao_aberto`. Data de outro jogo → 409 `jogo_na_data`. Id inexistente → 404. | permitido / proibido / erro | — |
| CT-I038 | CT-API-17 Excluir jogo | Aberto → 204. Conferido e migrado → 409 `jogo_nao_aberto`, nada apagado. Id inexistente → 404. | permitido / proibido / erro | — |
| CT-I039 | CT-API-18 Estruturar lista + CT-LLM-01 (RN-19, RN-20, RN-24) | Jogo aberto. O WireMock devolve itens: "01" Naaldi (linha); "02" "rafael" com anotação "ata 3"; "Bruno"; "Zé Novo"; "Alexsandro" com anotação "amigo André"; "Gustavo"; reserva com número nulo. A resposta é 200 com: Naaldi `numero:1` reconhecido; rafael `numero:2`; Bruno em dúvida com dois candidatos; Zé Novo novo; Alexsandro novo com `cadastroSugerido` (avulso, convidante André); Gustavo reconhecido com `ativo:false`; reserva com `situacao:"reserva"`. Nada gravado. Variante: jogo conferido (recolagem) também responde 200. | permitido | Respostas do provedor em `backend/src/test/resources/llm/`. |
| CT-I040 | CT-API-18 Estruturar lista | Texto "" e "   " → 422 `texto_vazio`. Jogo migrado → 409 `jogo_nao_aceita_lista`. Nos dois casos, o WireMock registra zero chamadas e nada é gravado. | proibido | — |
| CT-I041 | CT-API-18 Estruturar lista (RNF-07) | O WireMock responde, em rodadas separadas: 503 duas vezes → 502 `llm_indisponivel`, com 2 chamadas; atraso maior que o limite → 504 `llm_tempo_esgotado`; JSON fora do esquema → 502 `llm_resposta_invalida`; `itens:[]` → 422 `nenhum_nome`; jogo inexistente → 404. Contagens iguais em todas. | erro | Limite de lista reduzido no contexto de teste (ver dados). |
| CT-I042 | CT-API-19 Classificar nomes | `{nomes:["Naaldi","naldi","Zeca"]}` → 200: reconhecido; dúvida com Naaldi; novo. `{nomes:[]}` → 422 `lista_vazia`. Nada gravado. | permitido / proibido | Cadastro: Naaldi, Zico. |
| CT-I043 | CT-API-20 Prévia, registro (RN-25, CA-27, CA-28) | Itens de CT-A033 mais Goleirão na linha e um novo "Zé Novo" → 200 `modo:"registro"`. `cobrancasACriar` traz só A, Goleirão e Zé Novo (avulso novo), com 2500 e vencimento 2026-12-10. `jogadoresNovos` traz Zé Novo. `apelidosNovos` traz o nome como escrito quando a chave difere do nome e dos apelidos do jogador escolhido. `totais` certos. Nada gravado. | permitido | Avulso 2500 desde 2026-12-01. |
| CT-I044 | CT-API-20 Prévia, substituição (RN-29, RN-30) | Jogo conferido com A, B, D, E e F avulsos. B tem cobrança aberta sem pagamento; D tem cobrança paga; E tem cobrança parcial de 1000. A nova versão: A presente, B fora, D fora, E falta, F na reserva, C novo presente. Resultado 200 `modo:"substituicao"` com: `entram` [C]; `saem` [B, D]; `mudamDeSituacao` [E, F]; `cobrancasACriar` [C]; `cobrancasADispensar` [B e F, com o motivo "lista substituída em 16/12/2026"]; `pendenciasACriar` [D com `pagoCentavos` 2500, E com 1000]. A cobrança de A não aparece (CA-43). | permitido | Relógio 2026-12-16. |
| CT-I045 | CT-API-20 Prévia | 422 `conferencia_invalida` com `itens` apontando o índice: `item_sem_jogador`; `jogador_repetido` (dois itens com o mesmo id); `secao_situacao_incoerente` (seção reserva com situação presente). 422 `sem_valor_avulso` `{data:"2026-12-10"}`, sem configuração ou com avulso só desde 2026-12-11. 409 `jogo_nao_aceita_lista` (migrado). 409 `lista_alterada` (`versaoAtualId` antigo). Jogo inexistente → 404. | proibido / erro | — |
| CT-I046 | CT-API-21 Confirmar lista (RN-26, INV-16, INV-18) | Mesmo corpo de CT-I043 → 201. Resultado: jogo `conferido`; uma `versao_lista` com `substituida_em` nulo; uma presença por item (com seção, número, `nome_como_escrito` e anotação); cobranças avulso com `configuracao_id` e vencimento 2026-12-10; Zé Novo avulso e ativo com convidante; apelidos de origem `lista`. As contagens da resposta batem com o banco. | permitido | — |
| CT-I047 | CT-API-21 Substituir lista (RN-28, RN-29, INV-19) | Mesmo cenário de CT-I044 → 201. Resultado: versão anterior com `substituida_em` = agora do `Clock` e nova versão atual; presenças só da nova versão; B e F dispensadas com `dispensa_origem` `recolagem`; D continua paga e E aberta com saldo 1500, cada uma com uma pendência aberta; nova cobrança de C; a cobrança de A intacta. Outra recolagem que afeta D de novo não cria segunda pendência (premissa de 04). | permitido | — |
| CT-I048 | CT-API-21 Confirmar lista | Os mesmos 409 e 422 de CT-I045 respondem sem gravar. Duas confirmações simultâneas da mesma versão → uma 201 e a outra 409 `lista_alterada` (ou `jogo_nao_aceita_lista` na primeira lista), com uma só versão atual (índice único parcial). | proibido | Duas threads. |
| CT-I049 | CT-API-21 Confirmar lista (RNF-08, CA-35) | Gatilho `before insert on cobranca` no registro → 500 `gravacao_falhou`, contagens iguais e jogo aberto. Gatilho `before insert on pendencia` na substituição → 500, com versões, presenças, cobranças e pendências iguais às de antes. | erro | Gatilhos SQL criados e removidos pelo teste. |
| CT-I050 | CT-API-22 Configurações de valor (RN-31, RN-32) | Cria mensalidade `{vigenteDesde:"2026-12-01", valorCentavos:12000, diaVencimento:10}` e avulso 2500 → 201. `GET` marca `vigente` pelo `Clock` e `emUso` depois de uma cobrança. Configuração livre: PUT → 200 e DELETE → 204. | permitido | — |
| CT-I051 | CT-API-22 Configurações de valor (RN-33, RN-34) | Mesmo tipo e mesma data → 409 `vigencia_repetida`. PUT ou DELETE de configuração usada → 409 `configuracao_em_uso`. 422: `valor_invalido` (0, -500); `dia_invalido` (0, 32); `dia_nao_se_aplica` (avulso com dia); `data_vazia`; `tipo_invalido`. Nada muda. | proibido | — |
| CT-I052 | CT-API-22 Configurações de valor | Id inexistente → 404. `valorCentavos` não inteiro (2500.5) → recusado sem gravar (código ver Pendências). Insert direto com `valor_centavos = 0` viola o `check`. | erro | — |
| CT-I053 | CT-API-23 Prévia de mensalidades (RN-36 a RN-40, CA-49, CA-52) | M1 a M3 ativos, M4 inativo, M1 com 12/2026 dispensada, "Goleiro Mensal" com posição goleiro: `mes=2026-12` → 200. `vaoReceber` traz M2, M3 e Goleiro Mensal; `jaTem` traz M1 (dispensada); `alertas` traz `mensalista_goleiro`. Com dia 31, `mes=2027-02` → vencimento 2027-02-28. `mes=2027-01` (futuro) → 200. | permitido | — |
| CT-I054 | CT-API-23 Prévia de mensalidades | 422 `sem_mensalidade_vigente` `{data:"2026-11-01"}`, só com configuração desde 2026-12-01 e também com configuração desde 2026-11-15. 422 `sem_mensalistas`. `mes=2026-13` e `mes=dez` → 400 `mes_invalido`. | proibido / erro | — |
| CT-I055 | CT-API-24 Gerar mensalidades (RN-37) | `{mes:"2026-12"}` → 201 `{geradas:3}`. M5 criado depois → 201 `{geradas:1}`. Repetido sem faltante → 200 `{geradas:0}`. | permitido | — |
| CT-I056 | CT-API-24 Gerar mensalidades (RNF-08, INV-20) | Gatilho que falha na segunda inserção em `cobranca` → 500 `gravacao_falhou` e zero mensalidades. Dois POST simultâneos → uma mensalidade por jogador e mês (único parcial), sem 500 na resposta que perde. 422 como CT-I054. | erro / proibido | Duas threads. |
| CT-I057 | CT-API-25 Cobranças em aberto (RN-56, RN-57, RN-62, CA-81 a CA-84) | Massa de CT-A102 e CT-A103 → `grupos` só com cobranças abertas; `pagoCentavos`, `saldoCentavos` e `totalSaldoCentavos` calculados; `totalGeralCentavos` 17000. `vencida` verdadeira só para vencimento anterior a 2026-12-16. Filtros `tipo` e `jogadorId` reduzem grupos e totais. Sem cobrança aberta → `grupos:[]` e total 0. Parâmetro inválido: ver Pendências. | permitido | Relógio 2026-12-16. |
| CT-I058 | CT-API-26 Resumo de cobranças | Mesma massa → `totalCentavos` igual ao `totalGeralCentavos` de CT-I057, com `quantidade` e `vencidas` certas. Sem cobrança → zeros. | permitido | — |
| CT-I059 | CT-API-27 Cobranças do jogador (CA-85) | Zé com uma cobrança paga (dinheiro + extrato) e uma dispensada → 200 com `pagamentos` (`forma`, `entrada` com data e pagador) e `dispensa {motivo, data, origem}`. O filtro `situacao=paga` reduz a lista. Id inexistente → 404. | permitido / erro | — |
| CT-I060 | CT-API-28 Pagar em dinheiro (RN-41, RN-42, RNF-09) | Cobrança de 2500: pagamento de 2500 → 201 com situação paga e saldo 0. Outra cobrança: 1000 e depois 1500 → aberta com saldo 1500, depois paga. Outra: 833 + 833 + 834 → paga e soma exata. Data igual a hoje → aceita. | permitido | — |
| CT-I061 | CT-API-28 Pagar em dinheiro (RN-43, INV-27, INV-28) | Cobrança paga ou dispensada → 409 `cobranca_nao_aberta`. 422: `valor_invalido` (0, -100); `valor_acima_do_saldo` com `saldoCentavos` 2500 (para 2501); `data_futura` (2026-12-17); `data_vazia`. Nenhum pagamento gravado. | proibido | Relógio 2026-12-16. |
| CT-I062 | CT-API-28 Pagar em dinheiro (INV-26) | Dois POST simultâneos de 2500 numa cobrança com saldo 2500 → um 201 e outro 422 `valor_acima_do_saldo` ou 409 `cobranca_nao_aberta`. A soma dos pagamentos nunca passa de 2500 (`for update`). Cobrança inexistente → 404. | erro | Duas threads. |
| CT-I063 | CT-API-29 Excluir pagamento (RN-44, INV-29) | Pagamento em dinheiro de cobrança paga → 200, cobrança aberta com saldo 2500. Pagamento em dinheiro de cobrança dispensada → 200 e a cobrança continua dispensada (premissa P-11). Pagamento de forma extrato → 409 `pagamento_nao_e_dinheiro`. Pagamento de outra cobrança na rota → 404. | permitido / proibido / erro | — |
| CT-I064 | CT-API-30 Dispensar (RN-58, INV-30) | Cobrança aberta com pagamento de 1000 → 200 dispensada, `dispensa.data` 2026-12-16, origem `tela`, pagamento ainda ligado. Cobrança paga e cobrança já dispensada → 409 `cobranca_nao_aberta`. Motivo "" e "  " → 422 `motivo_vazio`. Id inexistente → 404. | permitido / proibido / erro | — |
| CT-I065 | CT-API-31 Pendências | Duas pendências abertas e uma resolvida: `GET` → só as abertas, com jogo, jogador, cobrança e pagamentos. `incluirResolvidas=true` → as três, com `resolucao` e `resolvidaEm`. `GET /api/pendencias/contagem` → `{abertas:2}`. | permitido | — |
| CT-I066 | CT-API-32 Resolver pendência (RN-60, INV-35, INV-38) | `manter` → resolvida, cobrança paga sem mudança. `dispensar` com motivo → cobrança paga passa a dispensada (origem `pendencia`) e os pagamentos continuam ligados. `mover` total para B 17/12 → novo pagamento no destino com a mesma data, forma e entrada; o pagamento de origem é removido; há uma linha em `pendencia_movimento`; a origem fica dispensada. `mover` parcial 1000 para B e 1500 para C (P-09) → dois pagamentos. Em todos, a soma por `extrato_entrada_id` fica igual. | permitido | — |
| CT-I067 | CT-API-32 Resolver pendência | Pendência resolvida → 409 `pendencia_resolvida`. 422: `motivo_vazio`; `sem_destino`; `parte_acima_do_saldo` com `cobrancaId` e `saldoCentavos`; `destino_nao_aberto`; `soma_acima_do_pago`; `destino_igual_origem`. Nada muda. | proibido | — |
| CT-I068 | CT-API-32 Resolver pendência (RN-61) | Gatilho `before insert on pagamento` em `mover` → 500 `gravacao_falhou`. Pendência aberta, cobranças e pagamentos iguais. Id inexistente → 404. | erro | — |
| CT-I069 | CT-API-33 Listar extratos (ADR-05, P-15) | Cinco extratos no estado de CT-A149 → `situacao` `lendo`, `leitura_falhou`, `nao_conferido`, `com_pendentes` e `conciliado`. O de só saídas e o de só já importadas → `conciliado`. `contagens` certas. `comPendentes=true` devolve só o com pendentes. | permitido | WireMock com atraso no extrato "lendo". |
| CT-I070 | CT-API-34 Enviar extrato (RN-45, INV-31) | PDF, PNG, JPEG e WEBP sintéticos → 202 `{id, situacao:"lendo"}`. Enquanto o WireMock atrasa, `extrato_arquivo` (SHA-256, bytes iguais, `tipo_mime`) e `extrato` já existem. O mesmo conteúdo enviado duas vezes → um `extrato_arquivo` e dois `extrato`. PDF com extensão ".bin" → aceito (tipo pelos bytes). Arquivo de exatamente 10 MB → aceito. | permitido | Arquivos em `backend/src/test/resources/extratos/`. |
| CT-I071 | CT-API-34 Enviar extrato | ZIP e ZIP renomeado para ".pdf" → 415 `tipo_nao_aceito`. 10 MB + 1 byte → 413 `arquivo_grande`. Arquivo vazio → 422 `arquivo_vazio`. Em todos, nada guardado e o WireMock sem chamada. | proibido | — |
| CT-I072 | CT-API-34 Enviar extrato | Multipart sem o campo `arquivo` → 400. Com o WireMock fora do ar, o envio responde 202, o arquivo fica guardado e a leitura termina `falhou`. | erro | — |
| CT-I073 | CT-API-35 Abrir arquivo (RNF-15) | `GET /api/extratos/{id}/arquivo` → 200 com os mesmos bytes enviados (SHA-256 igual), `Content-Type` original e `Content-Disposition: inline`. Id inexistente → 404. | permitido / erro | — |
| CT-I074 | CT-API-36 Ler de novo | Leitura `falhou` → 202 `lendo` e nova linha em `leitura_extrato`. Leitura em andamento → 409 `leitura_em_andamento`. Leitura concluída → 409 `leitura_concluida`, sem chamada ao WireMock. Id inexistente → 404. | permitido / proibido / erro | — |
| CT-I075 | CT-API-37 Conferência (ADR-05, RN-48, RN-50) | Durante o atraso do WireMock → 202 `{situacao:"lendo", iniciadaEm}`. Depois → 200 `pronta` com `novas` (só créditos, `lida.valorCentavos` em centavos) e sugestões. Com entradas gravadas: `jaImportadas` e `pendentes` certos; `somentePendentes=true` reduz. Arquivo só com débitos → `semCredito:true`. Um segundo extrato com o mesmo arquivo reaproveita a leitura, com zero chamadas novas. Uma leitura guardada com outra versão de prompt não é reaproveitada. | permitido | — |
| CT-I076 | CT-API-37 Conferência (RNF-07) | O WireMock responde 500 duas vezes, depois atraso e depois JSON inválido → 200 `leitura_falhou` com `erro` `llm_indisponivel`, `llm_tempo_esgotado` e `llm_resposta_invalida`. Nenhuma entrada gravada. Uma linha `lendo` mais antiga que o limite, na subida do contexto, vira `falhou`. Id inexistente → 404. | erro | Limite de extrato reduzido no contexto de teste. |
| CT-I077 | CT-API-38 Prévia da conciliação (RN-51, RN-53, CA-66 a CA-68) | Decisões: uma entrada de 5000 ligada a duas cobranças de 2500; uma de 24000 a duas mensalidades; uma de 6000 a uma mensalidade de 12000; uma de 3000 com parte de 2500; uma ignorada com motivo; uma pendente. O resultado é 200 com: `pagamentos`; `cobrancasQueFicamPagas`; `cobrancasComSaldo`; `naoDistribuidos [{valorCentavos:500}]`; `apelidosNovos` ("Maria Souza" para Zé). Nada gravado. | permitido | — |
| CT-I078 | CT-API-38 Prévia da conciliação | 422 `conciliacao_invalida` com `itens`: `soma_acima_da_entrada`; `parte_acima_do_saldo` (3000 em saldo 2500); `parte_invalida` (0); `cobranca_nao_aberta`; `sem_jogador_pagador`; `sem_partes`; `chave_desconhecida`. 409 `leitura_ausente` (extrato `lendo` e `falhou`). Extrato inexistente → 404. | proibido / erro | — |
| CT-I079 | CT-API-39 Confirmar conciliação (RN-48, RN-54, INV-33, INV-34) | Leitura guardada com valor 500 e corrigida 5000 → `lida_valor_centavos` 500, `corrigida_valor_centavos` 5000, pagamento de 5000 e `identidade_chave` calculada do lido. Duas entradas iguais → `ocorrencia` 1 e 2. Pagador diferente do nome → apelido de origem `extrato`. Ignorada com `motivo_ignorada` e sem pagamento. Pendente sem pagamento. O corpo do cliente não tem campo de dado lido: um campo `lida` extra é ignorado. | permitido | — |
| CT-I080 | CT-API-39 Confirmar conciliação (UC-10 A3, CA-79) | Entrada gravada pendente, conciliada depois por `entradaId` → situação `conciliada` e pagamento ligado. Uma entrada conciliada ou ignorada enviada de novo por `entradaId` é recusada (estado final). | permitido / proibido | — |
| CT-I081 | CT-API-39 Confirmar conciliação (E5) | Cobrança paga em dinheiro entre a prévia e a confirmação → 422 `cobranca_nao_aberta`, nada gravado. Duas confirmações simultâneas do mesmo extrato → só uma grava entradas e pagamentos. A outra é recusada com 409 ou 422, nunca 500 nem duplicação (`unique(identidade_chave, ocorrencia)`). | proibido | Duas threads. Código da segunda resposta: ver Pendências. |
| CT-I082 | CT-API-39 Confirmar conciliação (RN-55, CA-77) | Gatilho `before insert on pagamento` → 500 `gravacao_falhou`. Nenhuma entrada, pagamento ou apelido gravado e cobranças abertas. | erro | — |
| CT-I083 | CT-API-40 Presenças do jogador (RN-62, RN-63, CA-95) | "Jogador Teste" com jogos migrados e de sistema → 200 com 6 jogos e totais 4, 1, 1. `de` e `ate` reduzem jogos e totais. `de=xx` → 400 `filtro_invalido`. Id inexistente → 404. | permitido / erro | Exportação sintética base. |
| CT-I084 | CT-LLM-01 Estruturar lista, porta (RN-19) | Adaptador real contra o WireMock: `numeroComoEscrito` "01" → 1, "1" → 1, "007" → 7, "x" → nulo, nulo → nulo. "0" e "00" → nulo (premissa, ver Pendências). `secao` e `anotacao` passam sem mudança. | permitido | — |
| CT-I085 | CT-LLM-01 Estruturar lista, porta | Resposta com `secao:"meio"`, sem `nomeComoEscrito` ou com campo a mais fora do esquema → `LlmRespostaInvalida`. | erro | — |
| CT-I086 | CT-LLM-02 Ler extrato, porta (RN-46, RNF-09) | Lançamentos: "25.00" crédito, "1234.56" crédito, "30.00" débito, "10.00" indefinida, pagador nulo → `ExtratoLido` com dois créditos (2500 e 123456) e período lido. Débito e indefinida descartados. | permitido | — |
| CT-I087 | CT-LLM-02 Ler extrato, porta | Valor "25.001", "0.00" ou "-25.00" num crédito, ou data "2026-02-30" → a leitura toda vira `LlmRespostaInvalida`. Nada é guardado como concluído. | erro | — |
| CT-I088 | CT-LLM-03 Chamada ao provedor, lista (RNF-04) | Cadastro com Naaldi, Carlos e apelidos. O texto colado contém só "01 - Zé" e rodapé PIX. O corpo capturado pelo WireMock tem só `model`, `max_tokens`, `system`, `messages` e `output_config`. `system` é igual a `llm/lista-v1.md`. Há uma mensagem `user` cujo texto é exatamente o colado. Não aparecem: nomes do cadastro, ids, login, senha, cookie ou chave. O cabeçalho `x-api-key` traz a chave de teste e há `anthropic-version`. Só `POST /v1/messages` é chamado. | permitido / proibido | `PDQ_LLM_CHAVE` de teste. |
| CT-I089 | CT-LLM-03 Chamada ao provedor, extrato (RNF-04) | PDF → um bloco `document` base64 cujos bytes decodificados são iguais aos do arquivo. PNG, JPEG e WEBP → bloco `image` com o `media_type` certo. `system` igual a `llm/extrato-v1.md`. Nenhum dado de cadastro ou cobrança. Nenhuma chamada à Files API. | permitido / proibido | — |
| CT-I090 | CT-LLM-03 Chamada ao provedor (falhas) | 429 e depois 200 → sucesso com 2 chamadas. 429, 500, 529 ou conexão cortada duas vezes → `LlmIndisponivel` com 2 chamadas. 400, 401, 403 e 404 → `LlmIndisponivel` com 1 chamada e registro de erro de configuração no log. Atraso acima do limite → `LlmTempoEsgotado`. `stop_reason` `max_tokens` ou `refusal`, ou texto que não é JSON → `LlmRespostaInvalida`. | erro | Falhas do WireMock (`Fault.CONNECTION_RESET_BY_PEER`). |
| CT-I091 | Log sem dados (RNF-04, segurança) | Estruturar, ler, confirmar lista e conciliação e um login com falha, com o log capturado. O log não contém: nome de jogador, texto da lista, chave PIX do texto, pagador, conteúdo do extrato, senha ou `PDQ_LLM_CHAVE`. Só ids, tempos, contagens e códigos. | proibido | `OutputCaptureExtension`. |
| CT-I092 | CT-LLM-03 com o provedor real (`LlmAnthropicContratoRealIT`) | Lista sintética de CT-A029 e "extrato-dez-2026.pdf" sintético enviados ao provedor real. As respostas passam no esquema, "01 - Naaldi" volta com `numeroComoEscrito` "01", cabeçalho e PIX não viram item, e as saídas voltam com natureza `debito`. | permitido | `@provedor-real`, fora do gate: `-Dpdq.llm.real=true` e `PDQ_LLM_CHAVE`. Só dados sintéticos. |
| CT-I093 | C-04 `ChaveDeNome` (RN-09, ADR-06, CA-08, CA-13, CA-29, CA-107) | Chaves iguais: "  JOÃO   pedro " e "Joao Pedro"; "*NAALDI* 🔥" e "Naaldi"; "𝐍𝐚𝐚𝐥𝐝𝐢" (negrito Unicode) e "naaldi"; "_Zé_", "~Zé~", "`Zé`" e "ze"; "  BÓRA   bola " e "Bora Bola". Chaves diferentes: "Fulano - GK" e "Fulano GK" (o hífen fica); "Patrick (convidado Beltrano)" mantém os parênteses. | permitido | Unidade (`ChaveDeNomeTest`). |
| CT-I094 | C-04 Classificação e semelhança (RN-20, ADR-06, CA-24, CA-36) | Reconhecido: chave igual a um só jogador, ativo ou inativo. Dúvida por igualdade: "Bruno" igual a dois. Dúvida por semelhança: "bruno" e "bruno costa" (palavras contidas); "naldi" e "naaldi" (Levenshtein 1, até 5 letras); "carlos" e "marcos" (Levenshtein 2, acima de 5 letras); um par com Jaro-Winkler 0,90 e Levenshtein acima do limite. Novo: "zeca" e "zico" (Levenshtein 2 com 4 letras, Jaro-Winkler abaixo de 0,90); um par com Jaro-Winkler 0,89. Com sete jogadores "Bruno X", vêm 5 candidatos, do mais parecido ao menos. | permitido / proibido | Unidade. Os pares de limite são calculados no teste com Apache Commons Text. |
| CT-I095 | C-04 Convidante sugerido e jogador pagador (RN-24, RN-49) | Anotação "amigo André" → André. "amigo Bruno" com dois Bruno → sem sugestão. "convidado Andre Abel", com "Andre Abel" cadastrado → Andre Abel (janela de 2 palavras). Anotação de 4 palavras com o nome só na janela de 4 → sem sugestão. Pagador "Carlos A Souza" com apelido "CARLOS A SOUZA" → Carlos. Pagador "Carlos Souza" → sem sugestão (sem semelhança). | permitido / proibido | Unidade. |
| CT-I096 | C-08 Identidade da entrada (RN-48, ADR-06) | Mesma identidade: pagador "MARIA SOUZA", "Maria Souza." e "maria  souza"; descrição "PIX RECEBIDO - 123" e "Pix recebido 123". Identidade diferente: valor 2500 e 2501; data 2026-12-10 e 2026-12-11; pagador nulo e "Zé". A identidade usa só o dado lido, nunca o corrigido. | permitido | Unidade. |
| CT-I097 | C-08 Ocorrências e possível repetição (INV-33, RNF-10, CA-69 a CA-71) | Arquivo A com a identidade X duas vezes, confirmado → ocorrências 1 e 2. Arquivo B com X uma vez → "já importada". Arquivo C com X três vezes → uma nova, com ocorrência 3. Arquivo D com entrada de mesma data e valor e pagador semelhante, mas descrição diferente → nova com `possivelRepeticao:true`. Com valor diferente → `false`. Insert direto repetindo `(identidade_chave, ocorrencia)` viola `unique`. | permitido / proibido | Integração, leituras roteirizadas no WireMock. |
| CT-I098 | C-11 Persistência (Flyway, restrições) | Banco vazio: o Flyway aplica todas as migrações. Inserts diretos que violam as restrições falham: `unique(data)` em jogo; `unique(nome_chave)` em local; `unique(jogo_id, jogador_id)` em presença; seção × situação; `origem = 'sistema' or situacao = 'conferido'`; versão atual única por jogo; mensalidade única por jogador e mês, inclusive dispensada; avulso único não dispensado por jogador e jogo (um segundo, depois de dispensar o primeiro, é aceito); forma × entrada em pagamento; `check` de valor positivo; pendência aberta única por cobrança; FK de local e configuração sem cascata. | proibido | — |
| CT-I099 | CT-CLI-01 Usuário (RN-03) | `usuario criar --login organizador` com a senha digitada duas vezes → saída 0 e hash `$argon2id$`. `usuario senha` → saída 0, e só a senha nova entra. `desativar` → saída 0, e o login dá `credenciais_invalidas`. `ativar` → saída 0, e o login volta. A senha não aparece na saída do terminal. | permitido | Entrada do terminal simulada no teste. |
| CT-I100 | CT-CLI-01 Usuário | Saída 2 para: login existente; senhas diferentes; senha curta. Saída 3 para `senha`, `desativar` e `ativar` de login inexistente. Saída 1 com o banco parado. Nada muda na tabela `usuario`. | proibido / erro | Tamanho mínimo da senha: ver Pendências. |
| CT-I101 | CT-CLI-02 Preparar migração (RN-64, RN-67, CA-99, CA-103) | Exportação sintética (com e sem BOM) com "FULANO - GK - AMIGO BELTRANO GK" e "SICRANO (CONVIDADO BELTRANO)" → saída 0. Grava `revisao-historico-<data>.csv` com `;`, UTF-8 com BOM, nas colunas de ADR-09, com nome "Fulano", posição G, convidante Beltrano e texto original. SHA-256 impresso antes e depois, iguais. O banco não muda. | permitido | `backend/src/test/resources/historico/`. Nomes fictícios. |
| CT-I102 | CT-CLI-02 Preparar migração | Banco com um jogador, um local, um jogo ou uma presença → saída 3. Célula "x?" (E2), data repetida e data "21-08-2025" (E3), coluna sem local (E4) → saída 2 listando cada problema. Arquivo inexistente ou sem permissão de leitura → saída 4. Nada gravado no banco. | proibido / erro | — |
| CT-I103 | CT-CLI-03 Carregar migração (RN-65 a RN-69, INV-14, INV-41, CA-100, CA-101, CA-106) | Exportação e revisão sintéticas → saída 0 e contagens esperadas. "Bora bola" e "Bora Bola" viram um local; a coluna vazia não vira jogo. Jogos com origem `migracao` e situação `conferido`. Presenças sem seção, número e anotação. Zero cobranças e pagamentos. Texto original como apelido de origem `migracao`. Convidante resolvido por `convidante_linha` e, sem ela, por `convidante_nome`. Duas cargas em bancos limpos dão as mesmas contagens. Ao terminar, roda a conferência (CT-CLI-04). | permitido | — |
| CT-I104 | CT-CLI-03 Carregar migração (E5, CA-104, CA-108) | Revisão com cada erro de ADR-09 → saída 2 apontando linha e motivo: `convidante_inexistente`, `convidante_ambiguo`, `nome_vazio`, `linha_inexistente`, `linha_repetida`, `posicao_invalida`. Banco não vazio → saída 3. Nada gravado. | proibido | — |
| CT-I105 | CT-CLI-03 Carregar migração (RN-69, RNF-08) | Gatilho `before insert on presenca` depois de algumas linhas → saída 5, sem nenhum local, jogador, jogo ou presença gravado. Revisão inexistente → saída 4. | erro | — |
| CT-I106 | CT-CLI-04 Conferir migração (RN-70 a RN-72, CA-109 a CA-112) | Depois da carga sintética → saída 0 e "CONFERE", com o relatório no formato de ADR-09. Com uma presença removida → saída 1, "DIVERGE", com jogador, linha, quinta e "aba 1, banco 0". Coluna de total alterada → não diverge. Contagens de todas as tabelas e SHA-256 iguais antes e depois. Arquivo inexistente → saída 4, sem relatório. | permitido / proibido / erro | — |
| CT-I107 | CT-CLI-05 Cópia de segurança (RNF-06) | `bin/pdq-backup` contra um Postgres de teste → saída 0 e arquivo `.dump` numa pasta 0700. `verificar` → restaura num Postgres descartável e responde CONFERE (saída 0). Dump de outro banco com contagens diferentes → DIVERGE (saída 1). Com 31 arquivos, ficam os 30 mais recentes. Banco parado → saída 1. | permitido / erro | Docker. Pasta de dados temporária (`PDQ_DADOS`). |
| CT-I108 | Segredos fora do repositório (RNF-05) | Os arquivos versionados (`git ls-files`) não incluem `*.env` (salvo `infra/pdq.env.exemplo`, com valores vazios), `*.dump` nem `*.csv` fora de `src/test/resources` e `e2e/dados`. `application*.yml` só referencia `${PDQ_...}`, sem valor literal de senha ou chave. Na etapa `lint`, o `secretlint` falha com um arquivo temporário que contém uma chave no formato do provedor. | proibido | Integração lê o repositório. Lint com arquivo temporário fora do Git. |
| CT-I109 | Chave ausente (RNF-05, RNF-07, ADR-04) | Contexto sem `PDQ_LLM_CHAVE`: a aplicação sobe e cadastro, jogos e cobranças funcionam. Estruturar → 502 `llm_indisponivel`, sem chamada ao WireMock e com log de erro de configuração sem valor de chave. | erro | — |

## Dados e ambiente de teste
- **Banco de aceitação:** Postgres 18 de `e2e/ambiente/compose.yml`, em `127.0.0.1:55432` com `tmpfs`, separado do banco de uso.
  - É limpo por `POST /__teste/banco/limpar`, com massa base recriada antes de cada CT.
  - Grupos seriais para os CTs que dependem de estado anterior: CT-A050 → CT-A113 a CT-A117; CT-A048 → CT-A121; carga sintética → CT-A024, CT-A027, CT-A120, CT-A123, CT-A138 a CT-A140. CT-A138 roda num banco descartável.
- **Banco de integração:** Postgres 18 do Testcontainers (`@ServiceConnection`), descartável, com esquema criado pelo Flyway. Cada IT limpa as tabelas antes de cada caso.
- **Massa base:**
  - Usuário "organizador" ativo e "antigo" inativo. Na aceitação, criados por `POST /__teste/usuarios`; na integração, pelo serviço de CT-CLI-01. Senha de `PDQ_E2E_SENHA`, gerada na execução, nunca no repositório.
  - Local "Fair Play".
  - Avulso 2500 centavos desde 2026-12-01. Mensalidade 12000 desde 2026-12-01, vencimento dia 10.
  - Os CTs que pedem outra configuração dizem isso na coluna Dados.
- **Jogadores fictícios:** Naaldi, André, Andre Abel, Alexsandro, Carlos, Zé, Zico, João, Bruno Silva, Bruno Costa, Patrick, Gustavo (inativo), Goleirão, A, B, C, D, E, F, G, R, M1 a M5, Marcos, "Goleiro Mensal", "Jogador Teste", Fulano, Beltrano, Sicrano. Nenhum dado real fora das execuções `@historico-real` e `@provedor-real`.
- **Relógio:**
  - Aceitação: `@Primary Clock` ajustável do `pdq-aceitacao.jar`, por `PUT /__teste/relogio`.
  - Integração: `Clock` fixo ou mutável no contexto de teste.
  - Padrão: 2026-12-16T10:00 em `America/Sao_Paulo` (`PDQ_FUSO`).
- **LLM falso (C-16, aceitação):** `e2e/llm-falso/`.
  - API em `127.0.0.1:18081`, controle em `127.0.0.1:18082`.
  - Roteiro por SHA-256 do texto ou do arquivo, ou por sequência de chamadas (`PUT /roteiro`).
  - Modos `normal`, `fora_do_ar`, `lento` e `resposta_invalida` (`PUT /modo`). Registro de chamadas por `GET /chamadas` e `DELETE /chamadas`.
  - Limites curtos na aceitação: lista 5 s, extrato 10 s.
  - Devolve o número como escrito ("01") e a natureza de cada lançamento, inclusive débitos, para que RN-19 e RN-46 sejam provadas no sistema (CT-A029, CT-A080).
- **WireMock (integração):** substitui o provedor por `PDQ_LLM_URL_BASE`. As respostas no formato do provedor ficam em `backend/src/test/resources/llm/`. O WireMock captura cabeçalhos e corpo (CT-I088, CT-I089) e simula falhas (status, atraso, conexão cortada). Premissa: limites reduzidos no contexto de integração (lista 2 s, extrato 3 s), por `PDQ_LLM_LIMITE_LISTA` e `PDQ_LLM_LIMITE_EXTRATO`.
- **Provedor real:** só nos CTs `@provedor-real` (CT-A029 e CT-A080 na segunda rodada, CT-A145, CT-A146, CT-I092), fora do gate, com `PDQ_LLM_CHAVE` e só dados sintéticos ou autorizados.
- **Falha de gravação:** gatilho SQL criado e removido pelo teste no banco de teste (ADR-10). Nada no código de uso.
  - `before insert on cobranca`: CT-A041, CT-I049.
  - Segunda inserção em `cobranca`: CT-A072, CT-I056.
  - `on pendencia`: CT-A056, CT-I049.
  - `on pagamento`: CT-A093, CT-A119, CT-I068, CT-I082.
  - `on jogador_apelido`: CT-I019.
  - `on presenca`: CT-I105.
- **Concorrência:** duas threads liberadas juntas por `CountDownLatch`, em CT-I030, CT-I035, CT-I048, CT-I056, CT-I062 e CT-I081.
- **Log:** `OutputCaptureExtension` do Spring Boot Test em CT-I010, CT-I090, CT-I091 e CT-I109.
- **Textos de lista:** sintéticos, no formato do WhatsApp de CA-23 (cabeçalho com data, "01 - Nome", reservas com "•", rodapé com valor e chave PIX fictícia). Ficam em `e2e/dados/` e `backend/src/test/resources/llm/`.
- **Extratos:** PDF, PNG, JPEG e WEBP sintéticos, com créditos e saídas fictícios.
  - "extrato-dez-2026.pdf" (01/12 a 15/12/2026) e "extrato-dez-2026-b.pdf" (10/12 a 31/12/2026).
  - Um ".zip", o mesmo ".zip" renomeado para ".pdf", um arquivo vazio, um de 10 MB e um de 10 MB + 1 byte.
  - Extratos reais do Inter só em CT-A145 e CT-A146, fora do Git.
- **Exportações do Histórico:**
  - CSV no formato de ADR-09. As sintéticas ficam em `e2e/dados/historico/` e `backend/src/test/resources/historico/`.
  - A base tem "Jogador Teste" com 3 X e 1 F em quintas de 2025, incluindo 21/08/2025 em "Fair Play", e nomes compostos fictícios.
  - Variantes: "x?", data repetida, data em formato inválido, coluna sem local, revisão inválida (cada motivo de E5), separação de nome e total alterado.
  - A exportação real e a revisão aprovada entram só por `PDQ_HISTORICO_EXPORTACAO` e `PDQ_HISTORICO_REVISAO`, com caminhos fora do repositório.
- **Catálogo:** `contratos/catalogo-rotas.json`, fonte única de CT-A004, CT-A005, CT-I001 a CT-I004. As rotas `/__teste/*` ficam fora dele.
- **Navegador:** Playwright com Chromium (`e2e/testes/ucNN-*.spec.ts`), um `test` por CT, com o id no título.
- **Comparação de estado:** os CTs que dizem "contagens iguais" ou "nada gravado" comparam a contagem de cada tabela antes e depois. CT-A044, CT-A054, CT-I047 e CT-I049 comparam também o conteúdo do jogo (texto, versões, presenças, cobranças, pendências).
- **Gate:** lint (inclui `secretlint`, CT-I108), tipos, build (unidade, inclui CT-I093 a CT-I096), integracao (`./mvnw -B verify -DskipUTs`) e aceitacao (sem `@provedor-real` e `@historico-real`). Integração e aceitação precisam do Docker ativo.

## Matriz de cobertura
| CA | CT n2n |
|---|---|
| CA-01 | CT-A001 |
| CA-02 | CT-A002 |
| CA-03 | CT-A003 |
| CA-04 | CT-A004, CT-A005, CT-A006 |
| CA-05 | CT-A007 |
| CA-06 | CT-A008 |
| CA-07 | CT-A009 |
| CA-08 | CT-A010 |
| CA-09 | CT-A011 |
| CA-10 | CT-A012 |
| CA-11 | CT-A013 |
| CA-12 | CT-A014 |
| CA-13 | CT-A017 |
| CA-14 | CT-A018 |
| CA-15 | CT-A019 |
| CA-16 | CT-A021 |
| CA-17 | CT-A022 |
| CA-18 | CT-A023 |
| CA-19 | CT-A024 |
| CA-20 | CT-A025 |
| CA-21 | CT-A026 |
| CA-22 | CT-A028 |
| CA-23 | CT-A029 |
| CA-24 | CT-A030 |
| CA-25 | CT-A031 |
| CA-26 | CT-A032 |
| CA-27 | CT-A033 |
| CA-28 | CT-A034 |
| CA-29 | CT-A035 |
| CA-30 | CT-A036 |
| CA-31 | CT-A037 |
| CA-32 | CT-A038 |
| CA-33 | CT-A039 |
| CA-34 | CT-A040 |
| CA-35 | CT-A041 |
| CA-36 | CT-A042 |
| CA-37 | CT-A043 |
| CA-38 | CT-A048 |
| CA-39 | CT-A049 |
| CA-40 | CT-A050 |
| CA-41 | CT-A051 |
| CA-42 | CT-A052 |
| CA-43 | CT-A053 |
| CA-44 | CT-A054 |
| CA-45 | CT-A057 |
| CA-46 | CT-A058 |
| CA-47 | CT-A059 |
| CA-48 | CT-A060 |
| CA-49 | CT-A061 |
| CA-50 | CT-A063 |
| CA-51 | CT-A064 |
| CA-52 | CT-A065 |
| CA-53 | CT-A066 |
| CA-54 | CT-A067 |
| CA-55 | CT-A068 |
| CA-56 | CT-A069 |
| CA-57 | CT-A070 |
| CA-58 | CT-A073 |
| CA-59 | CT-A074 |
| CA-60 | CT-A075 |
| CA-61 | CT-A076 |
| CA-62 | CT-A077 |
| CA-63 | CT-A078 |
| CA-64 | CT-A080 |
| CA-65 | CT-A081 |
| CA-66 | CT-A082 |
| CA-67 | CT-A083 |
| CA-68 | CT-A084 |
| CA-69 | CT-A085 |
| CA-70 | CT-A086 |
| CA-71 | CT-A087 |
| CA-72 | CT-A088 |
| CA-73 | CT-A089 |
| CA-74 | CT-A090 |
| CA-75 | CT-A091 |
| CA-76 | CT-A092 |
| CA-77 | CT-A093 |
| CA-78 | CT-A094 |
| CA-79 | CT-A095 |
| CA-80 | CT-A096 |
| CA-81 | CT-A102 |
| CA-82 | CT-A103 |
| CA-83 | CT-A104 |
| CA-84 | CT-A105 |
| CA-85 | CT-A106 |
| CA-86 | CT-A108 |
| CA-87 | CT-A109 |
| CA-88 | CT-A110 |
| CA-89 | CT-A111 |
| CA-90 | CT-A113 |
| CA-91 | CT-A114 |
| CA-92 | CT-A115 |
| CA-93 | CT-A116 |
| CA-94 | CT-A117 |
| CA-95 | CT-A120 |
| CA-96 | CT-A121 |
| CA-97 | CT-A122 |
| CA-98 | CT-A123 |
| CA-99 | CT-A125 (`@historico-real`); no gate, CT-I101 |
| CA-100 | CT-A126 (`@historico-real`); no gate, CT-I103 |
| CA-101 | CT-A127 (`@historico-real`); no gate, CT-I103 |
| CA-102 | CT-A128 (`@historico-real`); no gate, CT-I103 (coluna vazia não vira jogo) |
| CA-103 | CT-A129 |
| CA-104 | CT-A130 |
| CA-105 | CT-A131 |
| CA-106 | CT-A132 |
| CA-107 | CT-A133 |
| CA-108 | CT-A134 |
| CA-109 | CT-A137 (`@historico-real`); no gate, CT-I106 |
| CA-110 | CT-A138 |
| CA-111 | CT-A139 |
| CA-112 | CT-A140 |

Os 112 CAs têm CT n2n.
- **CTs n2n sem CA** (fluxos, regras e decisões da arquitetura): CT-A015, CT-A016, CT-A020, CT-A027, CT-A044 a CT-A047, CT-A055, CT-A056, CT-A062, CT-A071, CT-A072, CT-A079, CT-A097 a CT-A101, CT-A107, CT-A112, CT-A118, CT-A119, CT-A124, CT-A135, CT-A136, CT-A141, CT-A148 (P-14) e CT-A149 (P-15).
- **CTs n2n de RNF:** CT-A142 (RNF-03), CT-A143 (RNF-06), CT-A144 (RNF-13), CT-A145 (RNF-11, RNF-12), CT-A146 (RNF-14) e CT-A147 (RNF-15).
- **RNF cobertos na integração:**
  - RNF-01: CT-I010.
  - RNF-02: CT-I001, CT-I002.
  - RNF-03: CT-I005.
  - RNF-04: CT-I088, CT-I089, CT-I091.
  - RNF-05: CT-I108, CT-I109.
  - RNF-06: CT-I107.
  - RNF-07: CT-I041, CT-I076, CT-I109.
  - RNF-08: CT-I049, CT-I056, CT-I068, CT-I082, CT-I105.
  - RNF-09: CT-I060, CT-I086.
  - RNF-10: CT-I096, CT-I097.
  - RNF-15: CT-I073.
  - RNF-16: CT-I101, CT-I106.
- **Regras citadas no pedido:**
  - RN-48 (identidade normalizada): CT-I096, CT-I097, CT-A086.
  - RN-20 (critério de dúvida): CT-I094, CT-I042, CT-A039.

| Contrato | CT de integração |
|---|---|
| Catálogo, sessão, CSRF, cache, `Host`, suporte de teste (transversais) | CT-I001, CT-I002, CT-I003, CT-I004, CT-I005, CT-I006 |
| CT-API-01 Entrar | CT-I007 (permitido), CT-I008 (proibido), CT-I009 (erro), CT-I010 (RNF-01) |
| CT-API-02 Sessão atual | CT-I011 (permitido), CT-I012 (proibido); erro: não há falha técnica própria, os 401 estão em CT-I012 |
| CT-API-03 Sair | CT-I013 |
| CT-API-04 Listar jogadores | CT-I014, CT-I015 |
| CT-API-05 Ver jogador | CT-I016 |
| CT-API-06 Cadastrar jogador | CT-I017, CT-I018, CT-I019 |
| CT-API-07 Alterar jogador | CT-I020, CT-I021 |
| CT-API-08 Adicionar apelido | CT-I022, CT-I023 |
| CT-API-09 Remover apelido | CT-I024 |
| CT-API-10 Inativar ou reativar | CT-I025 |
| CT-API-11 Excluir jogador | CT-I026, CT-I027 |
| CT-API-12 Locais | CT-I028, CT-I029, CT-I030 |
| CT-API-13 Listar jogos | CT-I031, CT-I032 |
| CT-API-14 Abrir jogo | CT-I033, CT-I034, CT-I035 |
| CT-API-15 Ver jogo | CT-I036 |
| CT-API-16 Editar jogo | CT-I037 |
| CT-API-17 Excluir jogo | CT-I038 |
| CT-API-18 Estruturar lista | CT-I039, CT-I040, CT-I041 |
| CT-API-19 Classificar nomes | CT-I042 |
| CT-API-20 Prévia da lista | CT-I043, CT-I044, CT-I045 |
| CT-API-21 Confirmar ou substituir lista | CT-I046, CT-I047, CT-I048, CT-I049 |
| CT-API-22 Configurações de valor | CT-I050, CT-I051, CT-I052 |
| CT-API-23 Prévia de mensalidades | CT-I053, CT-I054 |
| CT-API-24 Gerar mensalidades | CT-I055, CT-I056 |
| CT-API-25 Cobranças em aberto | CT-I057 (permitido); proibido em CT-I002; erro: ver Pendências |
| CT-API-26 Resumo de cobranças | CT-I058 (permitido); proibido em CT-I002; erro: sem parâmetro, não se aplica |
| CT-API-27 Cobranças do jogador | CT-I059 |
| CT-API-28 Pagar em dinheiro | CT-I060, CT-I061, CT-I062 |
| CT-API-29 Excluir pagamento em dinheiro | CT-I063 |
| CT-API-30 Dispensar cobrança | CT-I064 |
| CT-API-31 Pendências | CT-I065 (permitido); proibido em CT-I002; erro: ver Pendências |
| CT-API-32 Resolver pendência | CT-I066, CT-I067, CT-I068 |
| CT-API-33 Listar extratos | CT-I069 (permitido); proibido em CT-I002; erro: ver Pendências |
| CT-API-34 Enviar extrato | CT-I070, CT-I071, CT-I072 |
| CT-API-35 Abrir arquivo do extrato | CT-I073 |
| CT-API-36 Ler de novo | CT-I074 |
| CT-API-37 Conferência do extrato | CT-I075, CT-I076, CT-I097 |
| CT-API-38 Prévia da conciliação | CT-I077, CT-I078 |
| CT-API-39 Confirmar conciliação | CT-I079, CT-I080, CT-I081, CT-I082, CT-I097 |
| CT-API-40 Presenças do jogador | CT-I083 |
| CT-LLM-01 Estruturar lista (porta) | CT-I084, CT-I085, CT-I039, CT-I041 |
| CT-LLM-02 Ler extrato (porta) | CT-I086, CT-I087, CT-I076 |
| CT-LLM-03 Chamada ao provedor | CT-I088, CT-I089, CT-I090, CT-I091, CT-I092 (fora do gate), CT-I109 |
| CT-CLI-01 Usuário | CT-I099, CT-I100, CT-I010 |
| CT-CLI-02 Preparar migração | CT-I101, CT-I102 |
| CT-CLI-03 Carregar migração | CT-I103, CT-I104, CT-I105 |
| CT-CLI-04 Conferir migração | CT-I106 |
| CT-CLI-05 Cópia de segurança | CT-I107 |
| C-04 Casamento de nomes (ADR-06) | CT-I093, CT-I094, CT-I095 |
| C-08 Identidade da entrada (ADR-06) | CT-I096, CT-I097 |
| C-11 Persistência | CT-I098 |
| RNF-05 Segredos | CT-I108, CT-I109 |

Todos os 48 contratos (CT-API-01 a 40, CT-LLM-01 a 03, CT-CLI-01 a 05) têm CT de integração. As lacunas de caminho de erro estão em Pendências.

## Pendências
- **Passo 7, `07-arquitetura.md`, contratos sem código para parâmetro inválido:** estes casos não têm código de erro no contrato.
  - CT-API-25 (`tipo=xyz`), CT-API-27 (`situacao=xyz`), CT-API-31 (`incluirResolvidas=xyz`) e CT-API-33 (`comPendentes=xyz`).
  - CT-API-22 com `valorCentavos` não inteiro (2500.5).

  Premissa dos CTs: 400 `requisicao_invalida` e nada gravado. A arquitetura deve confirmar ou dar o código.
- **Passo 7, CT-LLM-01, `numeroComoEscrito` "0" ou "00":** o contrato diz que valor não numérico vira nulo, mas "0" é numérico e violaria `check (numero > 0)` em `presenca`. Premissa de CT-I084: vira nulo.
- **Passo 7, CT-API-39, confirmação repetida ou concorrente:** não está dito o que a segunda confirmação do mesmo extrato responde. Premissa de CT-I081: 409 ou 422 (`conciliacao_invalida` com `chave_desconhecida`), nunca 500, sem gravar nada. A arquitetura deve fixar o código.
- **Passo 7, CT-CLI-01, "senha curta":** não há tamanho mínimo definido. Premissa de CT-I100: senha de 1 caractere é recusada e de 16 é aceita. A arquitetura deve fixar o mínimo.
- **Passo 7, limites do LLM no contexto de integração:** ADR-10 define os limites curtos da aceitação (5 s e 10 s), mas não os da integração. Premissa: lista 2 s e extrato 3 s, por propriedade do contexto de teste.
- **Passo 4, `04-dominio.md` (P-22):** CT-A035, CT-I023 e CT-I093 dependem da chave de nome estendida (emoji, marcas `* _ ~` e crase, NFKD). CT-I036 e CT-I046 dependem de `presenca.nome_como_escrito`. Se o domínio recusar a extensão, CT-A035 volta a esperar "novo" para "*NAALDI* 🔥" e esses CTs mudam.
- **Passo 5, `05-ux.md` (P-23):** CT-A149 usa a ação "Conferir" em "Não conferido" e o rótulo "Conciliado" para arquivo sem crédito, como diz a arquitetura. O texto do aviso de `possivelRepeticao` e o do rascunho restaurado (CT-A148) ainda faltam. Os CTs conferem o comportamento, não esses textos.
- **Passo 3, `UC-08.md`, CA-56 (P-18, não bloqueia):** "faltou em todos os jogos de 12/2026 e esteve presente na linha em outro" se contradiz. Premissa de CT-A069: falta num jogo de 12/2026 e presença na linha em outro jogo de 12/2026. O resultado esperado não muda.
- **Tratadas por este plano (o orquestrador pode fechar):**
  - **P-19:** CT-A029 e CT-A080 roteirizam "01" e as saídas, e CT-A035 espera "reconhecido" pela chave estendida. A execução com o provedor real está separada.
  - **P-20:** relógio, LLM falso, gatilhos, expiração de 8 h, tipos aceitos, CSV e catálogo estão usados nos CTs.
  - **P-17:** as referências corretas estão na matriz.
- **Pergunta ao Danillo (P-21, não bloqueia):**
  - A exportação real da aba Histórico não está no repositório. CT-A125 a CT-A128, CT-A137, CT-A144 e as rodadas reais de CT-A129, CT-A132 e CT-A133 precisam dela, por `PDQ_HISTORICO_EXPORTACAO` e `PDQ_HISTORICO_REVISAO`, fora do Git. No gate, as mesmas regras rodam com exportação sintética.
  - Falta um extrato de outro banco além do Inter para CT-A146.
- **Para o orquestrador:** os CTs `@provedor-real` e `@historico-real` ficam fora do gate. É preciso decidir em que ponto de validação eles rodam: antes da entrega, com o ok do Danillo para o custo e o envio de dados.
- **N-32:** sem CT, porque não tem UC (adiada no índice). RNF-11 e RNF-12 ficam como medição manual (CT-A145), fora da suíte automática.