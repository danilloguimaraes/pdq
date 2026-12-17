# 08 Plano de testes

Entradas: `docs/quadro/03-casos-de-uso/` (índice e UC-01 a UC-16, 112 critérios de aceite, validados no V2) e `docs/quadro/02-necessidades.md` (validado no V1). `05-ux.md` ainda não está pronto: as telas aparecem com os nomes usados nos UCs ("tela de entrada", "tela de cobranças em aberto", "conferência" etc.) e mudam de nome quando a UX for validada.

Convenções:
- Cada CT roda pela interface, de ponta a ponta, com o organizador logado, salvo quando o cenário diz outra coisa. UC-15 e UC-16 rodam pelo script na estação.
- "Contagens" quer dizer o número de registros de jogadores, apelidos, locais, jogos, textos de lista, presenças, cobranças, pagamentos, extratos, entradas e pendências. "Contagens iguais" quer dizer que são as mesmas antes e depois do passo.
- "LLM falso" é o serviço de LLM substituído no ambiente de teste (ver "Dados e ambiente de teste"). A resposta dele está na coluna Dados.
- "Hoje" é o relógio do ambiente de teste. O padrão é 16/12/2026, salvo quando a coluna Dados diz outra data.
- Os CTs com CA "—" cobrem fluxos alternativos, exceções ou RNF que não têm CA próprio. Eles citam a regra ou o fluxo.

## Parte n2n (aceitação)
| CT | UC | CA | Cenário (dado, quando, então) | Dados |
|---|---|---|---|---|
| CT-A001 | UC-01 | CA-01 | Dado o usuário ativo "organizador", quando ele informa usuário e senha corretos na tela de entrada, então vê a tela inicial. Abrir em seguida a tela de jogadores funciona sem pedir login de novo. | Massa base. Usuário "organizador", senha correta da massa. |
| CT-A002 | UC-01 | CA-02 | Dado o usuário ativo "organizador", quando ele entra com senha errada, então vê exatamente "Usuário ou senha inválidos", continua na tela de entrada e abrir a tela inicial pelo endereço leva de volta à tela de entrada. | Senha "senha-errada". |
| CT-A003 | UC-01 | CA-03 | Dado o usuário inativo "antigo", quando ele entra com a senha correta, então vê a mesma mensagem de CT-A002, idêntica à mensagem que aparece para o usuário inexistente "ninguem" (RN-02), e não entra. | Usuário "antigo" inativo, com senha conhecida. Usuário "ninguem" não existe. |
| CT-A004 | UC-01 | CA-04 | Dado um navegador sem sessão, quando se abre diretamente o endereço de cada tela do sistema (inclusive cobranças em aberto, jogadores, jogos, extratos, pendências e presenças), então cada uma leva à tela de entrada e a resposta não contém nenhum nome de jogador, valor ou data da massa. | Massa base, com os jogadores "Naaldi" e "Carlos" e uma cobrança de R$ 25,00. Lista de endereços: catálogo de telas da arquitetura (até lá, as telas dos UC-01 a UC-16). |
| CT-A005 | UC-01 | CA-04 | Dado nenhuma sessão, quando se chama diretamente cada operação de gravação e de consulta (cadastrar jogador, abrir jogo, estruturar e confirmar lista, enviar extrato, confirmar conciliação, gerar mensalidades, pagar, dispensar, resolver pendência), então todas são negadas, o LLM falso não recebe chamada e as contagens ficam iguais. | Catálogo de operações da arquitetura (RNF-02, 100% das rotas). |
| CT-A006 | UC-01 | CA-04 | Dado uma sessão expirada (E2), quando o organizador abre a tela de cobranças em aberto ou grava um jogador, então vai para a tela de entrada, sem dado exibido e sem gravação. | Relógio avançado além do tempo de expiração definido na arquitetura. |
| CT-A007 | UC-01 | CA-05 | Dado o organizador logado na tela de cobranças em aberto, quando ele sai e usa "voltar" do navegador, então vê a tela de entrada e não os dados da tela anterior, nem do cache do navegador. | Massa base com uma cobrança aberta. |
| CT-A008 | UC-02 | CA-06 | Dado o cadastro de jogadores, quando o organizador cadastra "Naaldi" sem mexer no tipo, então "Naaldi" aparece na lista como avulso e ativo. | Banco sem "Naaldi". |
| CT-A009 | UC-02 | CA-07 | Dado o formulário de cadastro, quando o organizador grava com o nome vazio (e de novo com só espaços), então o campo nome é indicado, a lista não mostra jogador novo e a contagem de jogadores fica igual. | Nome "" e "   ". |
| CT-A010 | UC-02 | CA-08 | Dado o jogador "João" com o apelido "Joao Pedro", quando o organizador adiciona o apelido "  JOÃO   pedro ", então o sistema recusa por repetição e João continua com um só apelido. | Comparação de RN-09: maiúsculas, acento, espaços nas pontas e repetidos. |
| CT-A011 | UC-02 | CA-09 | Dado "Bruno Silva" com o apelido "Bruno", quando o organizador adiciona "Bruno" como apelido de "Bruno Costa", então o sistema avisa que esse texto vai gerar dúvida, grava, e "Bruno" aparece nos apelidos de Bruno Costa com origem cadastro. | Jogadores "Bruno Silva" e "Bruno Costa". |
| CT-A012 | UC-02 | CA-10 | Dado o jogador "Naaldi" presente num jogo conferido, quando o organizador tenta excluí-lo, então o sistema não exclui e oferece inativar. Depois de inativar, "Naaldi" aparece como inativo na lista. | Jogo de 03/12/2026 conferido, com Naaldi presente. |
| CT-A013 | UC-02 | CA-11 | Dado o jogador "Patrick", quando o organizador escolhe "Patrick" como convidante dele mesmo e grava, então o sistema recusa e o convidante de Patrick continua vazio. | Jogador "Patrick" sem convidante. |
| CT-A014 | UC-02 | CA-12 | Dado o mensalista "Marcos" com a mensalidade de 12/2026 gerada (R$ 120,00, aberta), quando o organizador muda o tipo dele para avulso, então a mensalidade de 12/2026 continua com R$ 120,00, tipo mensalidade e situação aberta. | Mensalidade R$ 120,00 desde 01/12/2026, dia 10. Geração de 12/2026 feita pelo UC-08. |
| CT-A015 | UC-02 | — (A4, E4, RN-10) | Dado "Sem Registro" sem nenhum registro ligado e "André", convidante de "Alexsandro", quando o organizador exclui cada um, então "Sem Registro" some da lista e "André" não é excluído e recebe a oferta de inativar. | "André" sem presença, cobrança nem pagamento, só convidante. |
| CT-A016 | UC-02 | — (A5, RN-04) | Dado o jogador "Bruno Silva", quando o organizador cadastra outro "Bruno Silva", então o sistema avisa da repetição, não grava sem confirmar e, depois de confirmar, existem dois "Bruno Silva". | — |
| CT-A017 | UC-03 | CA-13 | Dado o local "Bora Bola", quando o organizador cadastra "Bora bola" (e depois "  BÓRA   bola "), então o sistema recusa e indica "Bora Bola". A lista de locais continua com um só. | Local "Bora Bola". |
| CT-A018 | UC-03 | CA-14 | Dado o local "Fair Play" com o jogo de 10/12/2026, quando o organizador tenta excluí-lo, então o sistema não exclui e "Fair Play" continua na lista. | Jogo aberto de 10/12/2026 em "Fair Play". |
| CT-A019 | UC-03 | CA-15 | Dado que "Fair Play" não existe, quando o organizador o cadastra, então ele aparece na lista de locais e na escolha de local ao abrir um jogo. | Banco sem locais. |
| CT-A020 | UC-03 | — (A1, E1) | Dado "Fair Play" com o jogo de 10/12/2026 e "Bora Bola", quando o organizador renomeia "Fair Play" para "Fair Play Arena" e depois tenta renomeá-lo para "bora bola", então o jogo passa a mostrar "Fair Play Arena" e a segunda troca é recusada indicando "Bora Bola". | — |
| CT-A021 | UC-04 | CA-16 | Dado o local "Fair Play", quando o organizador abre o jogo de 10/12/2026 em "Fair Play", então o jogo aparece aberto, de origem sistema, com a opção de colar a lista. | Massa base. |
| CT-A022 | UC-04 | CA-17 | Dado o jogo de 10/12/2026, quando o organizador abre outro jogo em 10/12/2026, então o sistema recusa, mostra o jogo existente e continua havendo um só jogo nessa data. | Jogo aberto de 10/12/2026. |
| CT-A023 | UC-04 | CA-18 | Dado o formulário, quando o organizador abre um jogo em 09/12/2026 (quarta), então aparece o aviso de que a data não é quinta. Se cancelar, nenhum jogo é criado. Se confirmar, o jogo de 09/12/2026 aparece aberto. | — |
| CT-A024 | UC-04 | CA-19 | Dado o jogo migrado de 21/08/2025, quando o organizador o abre, então não há opção de colar lista, de alterar data ou local, nem de excluir. | Carga sintética do Histórico com coluna 21/08/2025 (ver dados). |
| CT-A025 | UC-04 | CA-20 | Dado o formulário, quando o organizador grava com a data 10/12/2026 e sem local, então o campo local é indicado e a contagem de jogos fica igual. | — |
| CT-A026 | UC-04 | CA-21 | Dado o jogo aberto de 17/12/2026 e o jogo conferido de 10/12/2026, quando o organizador pede para excluir cada um, então o de 17/12/2026 some da lista de jogos e a exclusão do de 10/12/2026 é recusada. | Relógio 16/12/2026. Jogo de 10/12/2026 conferido pelo UC-05. |
| CT-A027 | UC-04 | — (E1, RN-13) | Dado o jogo migrado de 21/08/2025, quando o organizador abre um jogo novo em 21/08/2025, então o sistema recusa e mostra o jogo migrado. | Carga sintética do Histórico. |
| CT-A028 | UC-05 | CA-22 | Dado o jogo aberto de 10/12/2026 e uma lista com cabeçalho "05/09", quando o organizador estrutura e confirma, então a consulta do jogo de 10/12/2026 mostra os nomes da lista e não existe jogo em 05/09 de nenhum ano. | Texto "PDQ 05/09 ..." com Naaldi e Carlos na linha. LLM falso devolve os dois itens. Ambos cadastrados como avulsos. |
| CT-A029 | UC-05 | CA-23 | Dado o texto com cabeçalho, "01 - Naaldi", "rafael-ata 3", reservas com "•" sem número e rodapé com chave PIX e valor, quando o organizador pede para estruturar, então a conferência mostra "Naaldi" com número 1, "rafael" com anotação "ata 3", as reservas na seção reserva sem número e nenhum item para cabeçalho, valor ou PIX. O texto colado aparece ao lado. | Texto de lista sintético. Roda com o LLM falso (prova o fluxo) e com o provedor real (prova a leitura), ver Pendências. |
| CT-A030 | UC-05 | CA-24 | Dado "Naaldi" e dois jogadores chamados "Bruno" cadastrados, e nenhum "Zé Novo", quando a lista traz "Naaldi", "Bruno" e "Zé Novo", então "Naaldi" aparece reconhecido, "Bruno" aparece como dúvida com os dois candidatos e "Zé Novo" aparece como novo. | LLM falso devolve os três na linha. |
| CT-A031 | UC-05 | CA-25 | Dado o item novo "Alemão" ligado a "Carlos" e a lista de 10/12/2026 confirmada, quando a lista de 17/12/2026 traz "Alemão", então o item aparece reconhecido como "Carlos" e os apelidos de Carlos mostram "Alemão" com origem lista. | Jogos abertos de 10/12 e 17/12/2026. Relógio 18/12/2026. |
| CT-A032 | UC-05 | CA-26 | Dado o item novo "Alexsandro" com anotação "amigo André" e "André" cadastrado, quando o organizador escolhe cadastrar, então o formulário vem com nome "Alexsandro", tipo avulso, posição linha e convidante "André". Depois de confirmar a lista, Alexsandro aparece no cadastro com esses dados. | LLM falso devolve "Alexsandro", seção linha, anotação "amigo André". |
| CT-A033 | UC-05 | CA-27 | Dado avulso de R$ 25,00 vigente desde 01/12/2026 e a lista de 10/12/2026 com avulso A na linha presente, avulso B na linha marcado falta, mensalista C na linha presente, avulso G em goleiro fixo e avulso R na reserva, quando o organizador confirma, então o resumo antes da confirmação mostra só a cobrança de A, e depois existe exatamente uma cobrança nova: de A, avulso, R$ 25,00, vencimento 10/12/2026, aberta. B, C, G e R não têm cobrança desse jogo. | Jogadores A, B, G, R avulsos e C mensalista. |
| CT-A034 | UC-05 | CA-28 | Dado o avulso "Goleirão" com posição padrão goleiro, listado na seção linha e presente, quando o organizador confirma, então Goleirão tem uma cobrança de avulso de R$ 25,00 desse jogo. | Jogo de 10/12/2026. |
| CT-A035 | UC-05 | CA-29 | Dado o avulso "Naaldi" escrito na lista como "*NAALDI* 🔥", quando o item fica ligado a Naaldi e o organizador confirma, então Naaldi é tratado como avulso, pelo cadastro, e recebe a cobrança de R$ 25,00. | Ver Pendências sobre emoji e negrito no nome comparado. |
| CT-A036 | UC-05 | CA-30 | Dado o LLM falso fora do ar, quando o organizador pede para estruturar, então aparece o aviso de falha, o texto continua na caixa, o jogo continua aberto e as contagens ficam iguais. Com o LLM falso de volta, "tentar de novo" leva à conferência. | LLM falso: conexão recusada, depois resposta normal. |
| CT-A037 | UC-05 | CA-31 | Dado uma conferência em andamento em que "Zé Novo" foi preenchido no formulário de cadastro, quando o organizador abandona a conferência, então o jogo continua aberto, sem presenças, e "Zé Novo" não aparece no cadastro. | — |
| CT-A038 | UC-05 | CA-32 | Dado uma conferência com "Bruno" em dúvida e "Zé Novo" como novo sem resolver, quando o organizador pede para confirmar, então o sistema não confirma e aponta os itens "Bruno" e "Zé Novo" (E4). | Massa de CT-A030. |
| CT-A039 | UC-05 | CA-33 | Dado dois itens ligados a "Naaldi", quando o organizador pede para confirmar, então o sistema não confirma e aponta os dois itens. | LLM falso devolve "Naaldi" e "Naldi". O organizador liga "Naldi" a Naaldi. |
| CT-A040 | UC-05 | CA-34 | Dado nenhum valor de avulso vigente em 10/12/2026 e um avulso presente na linha, quando o organizador pede para confirmar, então o sistema não confirma e indica que falta o valor do avulso. | Duas variantes: sem configuração de avulso; avulso só desde 11/12/2026 (limite de RN-32). |
| CT-A041 | UC-05 | CA-35 | Dado uma conferência com um jogador novo, um apelido novo e uma cobrança a gerar, e uma falha de gravação forçada depois das presenças, quando o organizador confirma, então aparece aviso, a conferência continua na tela, o jogo continua aberto e as contagens ficam iguais. | Injeção de falha de gravação (ver dados). |
| CT-A042 | UC-05 | CA-36 | Dado o jogador inativo "Gustavo", quando a lista traz "Gustavo", então o item aparece reconhecido como "Gustavo", com a indicação de inativo. | — |
| CT-A043 | UC-05 | CA-37 | Dado o avulso R na reserva, quando o organizador o move para a linha e confirma, então R aparece presente no jogo, na seção linha, e tem uma cobrança de avulso de R$ 25,00. | — |
| CT-A044 | UC-05 | — (E1) | Dado o jogo aberto, quando o organizador pede para estruturar com o texto vazio, então o sistema pede o texto e o LLM falso não recebe chamada. | Registro de chamadas do LLM falso. |
| CT-A045 | UC-05 | — (E2) | Dado o LLM falso lento além do limite (e, em outra rodada, com resposta inválida), quando o organizador pede para estruturar, então aparece aviso, o texto continua na caixa e as contagens ficam iguais. | Limite de tempo definido na arquitetura. |
| CT-A046 | UC-05 | — (E3) | Dado um texto sem nenhum nome, quando o organizador pede para estruturar, então aparece o aviso de nenhum nome encontrado e nada é gravado. | LLM falso devolve lista vazia. |
| CT-A047 | UC-05 | — (A4, A7, RN-27) | Dado a conferência, quando o organizador corrige o número de um item, remove um item que não é jogador, acrescenta um item que faltou, depois corrige o texto e estrutura de novo, então a conferência reflete a nova estruturação. Confirmada, a anotação "ata 3" fica na presença e o cadastro de rafael não muda. | — |
| CT-A048 | UC-06 | CA-38 | Dado o jogo conferido de 10/12/2026 com A e B presentes na linha, quando o organizador cola nova versão com A e C e confirma, então a consulta do jogo mostra A e C, não mostra B, e o histórico do jogo traz o texto anterior com a data da troca. | A, B e C avulsos. |
| CT-A049 | UC-06 | CA-39 | Dado B avulso com cobrança aberta, sem pagamento, no jogo de 10/12/2026, quando a nova versão sem B é confirmada, então a cobrança de B fica dispensada com motivo "lista substituída em 16/12/2026" e sai das cobranças em aberto. | Relógio 16/12/2026. |
| CT-A050 | UC-06 | CA-40 | Dado B avulso com a cobrança do jogo paga, quando a nova versão sem B é confirmada, então a cobrança continua paga, o pagamento continua ligado a ela e aparece uma pendência aberta para B nesse jogo. | Pagamento de R$ 25,00 pelo extrato (UC-10). |
| CT-A051 | UC-06 | CA-41 | Dado B avulso com cobrança de R$ 25,00 e pagamento de R$ 10,00, quando a nova versão marca B como falta e é confirmada, então a cobrança continua aberta com saldo R$ 15,00 e aparece uma pendência para B. | Pagamento em dinheiro de R$ 10,00 (UC-09). |
| CT-A052 | UC-06 | CA-42 | Dado C avulso fora da versão anterior, quando a nova versão o traz presente na linha e é confirmada, então C ganha uma cobrança de avulso de R$ 25,00, vencimento 10/12/2026. | — |
| CT-A053 | UC-06 | CA-43 | Dado A com cobrança de R$ 25,00 no jogo de 10/12/2026 e um avulso novo de R$ 30,00 desde 10/12/2026, quando a nova versão mantém A presente na linha e é confirmada, então A continua com a mesma cobrança de R$ 25,00 e nenhuma cobrança nova. | Nova vigência criada pelo UC-07 (a de R$ 25,00 está usada e não muda, RN-34). |
| CT-A054 | UC-06 | CA-44 | Dado uma recolagem em conferência, quando o organizador abandona, então presenças, cobranças, pendências, texto atual e versões anteriores do jogo são os mesmos de antes. | Comparação com o estado antes da recolagem. |
| CT-A055 | UC-06 | — (RN-29 b, RN-30) | Dado o jogo com os avulsos A, B e D presentes na linha, todos com cobrança aberta sem pagamento, quando a nova versão põe B na reserva, D em goleiro fixo e traz C novo, então o resumo antes de confirmar mostra quem entra, quem sai, quem muda de situação, a cobrança a criar (C) e as dispensas (B e D). Confirmada, B e D ficam dispensadas com o motivo de RN-29. | — |
| CT-A056 | UC-06 | — (E3) | Dado uma recolagem pronta e uma falha de gravação forçada, quando o organizador confirma, então aparece aviso, a conferência continua na tela e o jogo continua igual ao de antes. | Injeção de falha de gravação. |
| CT-A057 | UC-07 | CA-45 | Dado avulso de R$ 25,00 desde 01/12/2026 e de R$ 30,00 desde 01/02/2027, quando são confirmadas as listas de 10/12/2026 e 04/02/2027 com o avulso Naaldi presente na linha, então as cobranças de Naaldi são de R$ 25,00 e R$ 30,00. | Relógio 05/02/2027. |
| CT-A058 | UC-07 | CA-46 | Dado o formulário, quando o organizador grava avulso de R$ 0,00 (e depois R$ -5,00 e R$ 25,001), então o sistema recusa cada um e nenhuma configuração é gravada. | — |
| CT-A059 | UC-07 | CA-47 | Dado mensalidade desde 01/12/2026, quando o organizador grava outra mensalidade desde 01/12/2026, então o sistema recusa. | — |
| CT-A060 | UC-07 | CA-48 | Dado mensalidade de R$ 120,00 já usada nas mensalidades de 12/2026, quando o organizador tenta mudar o valor dela, então o sistema recusa e orienta criar nova vigência. Quando ele cria mensalidade de R$ 130,00 desde 01/01/2027, as mensalidades de 12/2026 continuam de R$ 120,00. | — |
| CT-A061 | UC-07 | CA-49 | Dado mensalidade com dia de vencimento 31, quando as mensalidades de 02/2027 são geradas, então o vencimento é 28/02/2027. | Mensalidade R$ 120,00 desde 01/12/2026, dia 31. Um mensalista ativo. |
| CT-A062 | UC-07 | — (A1, E1) | Dado uma configuração de avulso não usada, quando o organizador corrige o valor e depois a exclui, então ambas as operações são aceitas. Com dia de vencimento 0 ou 32, ou data vazia, a gravação é recusada. | — |
| CT-A063 | UC-08 | CA-50 | Dado três mensalistas ativos (M1, M2, M3), o mensalista inativo M4 e mensalidade de R$ 120,00 desde 01/12/2026 com vencimento dia 10, quando o organizador gera 12/2026, então existem três mensalidades de R$ 120,00, referência 12/2026, vencimento 10/12/2026, abertas, e nenhuma para M4. | — |
| CT-A064 | UC-08 | CA-51 | Dado as mensalidades de 12/2026 geradas e o mensalista M5 cadastrado depois, quando o organizador gera 12/2026 de novo, então a prévia mostra M1 a M3 como já atendidos e só a mensalidade de M5 é criada. | — |
| CT-A065 | UC-08 | CA-52 | Dado a mensalidade de 12/2026 de M1 dispensada, quando o organizador gera 12/2026 de novo, então nenhuma mensalidade nova é criada para M1. | Dispensa pelo UC-12. |
| CT-A066 | UC-08 | CA-53 | Dado nenhuma mensalidade vigente em 01/11/2026, quando o organizador pede para gerar 11/2026, então o sistema avisa e nenhuma cobrança é criada. | Variantes: só mensalidade desde 01/12/2026; mensalidade desde 15/11/2026. |
| CT-A067 | UC-08 | CA-54 | Dado o mensalista "Goleiro Mensal" com posição padrão goleiro, quando o organizador abre a prévia de 12/2026, então aparece o alerta com o nome dele e, ao confirmar, a mensalidade dele é gerada. | — |
| CT-A068 | UC-08 | CA-55 | Dado nenhum jogador mensalista, quando o organizador pede para gerar 12/2026, então o sistema avisa para marcar os mensalistas no cadastro e nenhuma cobrança é criada. | Só avulsos cadastrados. |
| CT-A069 | UC-08 | CA-56 | Dado o mensalista M1 marcado falta no jogo de 03/12/2026 e presente na linha no de 10/12/2026, quando as mensalidades de 12/2026 são geradas, então M1 tem uma mensalidade de R$ 120,00 e nenhuma cobrança de avulso. | Premissa de leitura do CA, ver Pendências. |
| CT-A070 | UC-08 | CA-57 | Dado mensalidade vigente desde 01/12/2026 e hoje 16/12/2026, quando o organizador gera 01/2027, então as mensalidades de 01/2027 são criadas com vencimento 10/01/2027 (A2, mês futuro). | — |
| CT-A071 | UC-08 | — (A1) | Dado todos os mensalistas ativos com mensalidade de 12/2026, quando o organizador pede para gerar 12/2026, então vê "Nada a gerar" e não há opção de confirmar. | — |
| CT-A072 | UC-08 | — (E3) | Dado a prévia de 12/2026 com três mensalidades e uma falha de gravação forçada, quando o organizador confirma, então aparece aviso e nenhuma mensalidade é gravada. | Injeção de falha de gravação. |
| CT-A073 | UC-09 | CA-58 | Dado a cobrança aberta de R$ 25,00, quando o organizador marca como paga em dinheiro em 10/12/2026 sem mudar o valor, então a cobrança fica paga, tem um pagamento em dinheiro de R$ 25,00 com data 10/12/2026 e sai das cobranças em aberto. | Relógio 16/12/2026. |
| CT-A074 | UC-09 | CA-59 | Dado a cobrança aberta de R$ 25,00, quando o organizador registra R$ 10,00 e depois R$ 15,00 em dinheiro, então depois do primeiro ela está aberta com saldo R$ 15,00 e depois do segundo está paga, com soma exata de R$ 25,00. | Variante de precisão: cobrança de R$ 25,00 paga com R$ 8,33 + R$ 8,33 + R$ 8,34 (RNF-09). |
| CT-A075 | UC-09 | CA-60 | Dado saldo de R$ 25,00, quando o organizador registra R$ 25,01 (e depois R$ 0,00 e R$ -1,00), então o sistema recusa e nenhum pagamento é gravado. | — |
| CT-A076 | UC-09 | CA-61 | Dado hoje 16/12/2026, quando o organizador registra pagamento com data 17/12/2026 (e depois com data vazia), então o sistema recusa. | Relógio 16/12/2026. |
| CT-A077 | UC-09 | CA-62 | Dado uma cobrança paga e uma dispensada, quando o organizador abre cada uma, então não há opção de marcar como paga em dinheiro (E3). | — |
| CT-A078 | UC-09 | CA-63 | Dado uma cobrança paga por um único pagamento em dinheiro de R$ 25,00, quando o organizador exclui esse pagamento, então a cobrança volta a aberta com saldo R$ 25,00 e volta às cobranças em aberto. | — |
| CT-A079 | UC-09 | — (A2, RN-44) | Dado uma cobrança com um pagamento de R$ 10,00 em dinheiro e outro de R$ 15,00 do extrato, quando o organizador abre os pagamentos, então só o de dinheiro tem opção de excluir. Excluído, a cobrança fica aberta com saldo R$ 10,00. | — |
| CT-A080 | UC-10 | CA-64 | Dado um extrato com três créditos e duas saídas, quando o organizador o envia, então a conferência mostra três entradas, com data, pagador, valor e descrição, e nenhuma saída. | Arquivo "extrato-dez-2026.pdf" sintético. Roda com o LLM falso e com o provedor real, ver Pendências. |
| CT-A081 | UC-10 | CA-65 | Dado "Carlos" com o apelido "CARLOS A SOUZA" de origem extrato e cobranças abertas de R$ 25,00 com vencimentos 03/12 e 10/12/2026, quando chega uma entrada de "Carlos A Souza", R$ 25,00, em 10/12/2026, então a sugestão é Carlos e a cobrança de 10/12/2026. | — |
| CT-A082 | UC-10 | CA-66 | Dado cobranças abertas de R$ 25,00 de Carlos e de Alexsandro, convidado dele, quando o organizador liga uma entrada de R$ 50,00 às duas e confirma, então as duas ficam pagas, cada uma com um pagamento de R$ 25,00 ligado à mesma entrada, que fica conciliada. | — |
| CT-A083 | UC-10 | CA-67 | Dado as mensalidades de 12/2026 e 01/2027 de M1, de R$ 120,00 cada, quando uma entrada de R$ 240,00 é ligada às duas e confirmada, então as duas ficam pagas. | 01/2027 gerada antes (UC-08, A2). |
| CT-A084 | UC-10 | CA-68 | Dado a mensalidade aberta de R$ 120,00, quando uma entrada de R$ 60,00 é ligada a ela e confirmada, então ela continua aberta com saldo R$ 60,00. | — |
| CT-A085 | UC-10 | CA-69 | Dado um extrato já confirmado, quando o organizador envia o mesmo arquivo de novo, então todas as entradas aparecem como "já importada", aparece "Nenhuma entrada nova", não há opção de confirmar (A6) e o número de entradas e pagamentos fica igual. | LLM falso devolve as mesmas entradas. |
| CT-A086 | UC-10 | CA-70 | Dado o extrato de 01/12 a 15/12/2026 confirmado, quando o organizador envia o de 10/12 a 31/12/2026, então aparecem como novas só as entradas de 16/12 a 31/12 e a entrada de 15/12 que não estava no primeiro. As outras de 10/12 a 15/12 aparecem como "já importada" e nenhum pagamento é duplicado. | Relógio 02/01/2027. Segundo arquivo com uma entrada de 15/12 ausente no primeiro. |
| CT-A087 | UC-10 | CA-71 | Dado um extrato com duas entradas iguais (mesma data, valor, pagador e descrição), quando ele é confirmado, então existem duas entradas. Reenviado, nenhuma entrada nova aparece. | Duas entradas "Zé", R$ 25,00, 10/12/2026, "PIX RECEBIDO". |
| CT-A088 | UC-10 | CA-72 | Dado uma entrada de "Maria Souza" conciliada para "Zé", quando chega outro extrato com entrada de "Maria Souza", então a sugestão é Zé e os apelidos de Zé mostram "Maria Souza" com origem extrato. | — |
| CT-A089 | UC-10 | CA-73 | Dado uma entrada marcada como ignorada, com motivo, e confirmada, quando o mesmo extrato é enviado de novo, então a entrada aparece como "já importada", não volta para conciliação e não tem pagamento. | — |
| CT-A090 | UC-10 | CA-74 | Dado uma entrada sem nome do pagador, de R$ 25,00 em 10/12/2026, uma única cobrança aberta de R$ 25,00 com vencimento 10/12/2026 e outra de R$ 25,00 com vencimento 03/12/2026, quando a conferência aparece, então a sugerida é a de 10/12/2026. | — |
| CT-A091 | UC-10 | CA-75 | Dado o LLM falso fora do ar, quando o organizador envia o extrato, então aparece aviso, o arquivo aparece entre os extratos enviados e nenhuma entrada é gravada. Com o LLM falso de volta, pedir a leitura de novo leva à conferência. | — |
| CT-A092 | UC-10 | CA-76 | Dado uma entrada de R$ 25,00, quando o organizador a liga a duas cobranças de R$ 25,00, com R$ 25,00 cada, então o sistema não confirma e aponta a entrada. | — |
| CT-A093 | UC-10 | CA-77 | Dado uma conferência com uma entrada de "Maria Souza" ligada a Zé e uma falha de gravação forçada, quando o organizador confirma, então nenhuma entrada, pagamento ou apelido é gravado e as cobranças continuam abertas. | Injeção de falha de gravação. |
| CT-A094 | UC-10 | CA-78 | Dado um arquivo de tipo não aceito, quando o organizador o envia, então o sistema recusa e o arquivo não aparece entre os extratos enviados. | Arquivo ".zip". A lista de tipos aceitos vem da arquitetura. |
| CT-A095 | UC-10 | CA-79 | Dado um extrato confirmado com uma entrada pendente, quando o organizador o reabre e concilia essa entrada, então ela fica conciliada e a cobrança ligada recebe o pagamento. | — |
| CT-A096 | UC-10 | CA-80 | Dado uma entrada lida com R$ 5,00 e corrigida para R$ 50,00 antes de confirmar, quando o mesmo extrato é enviado de novo, então a entrada aparece como "já importada" e o pagamento gravado é de R$ 50,00. | LLM falso devolve R$ 5,00 nas duas leituras. |
| CT-A097 | UC-10 | — (E4) | Dado uma entrada de R$ 50,00 e uma cobrança com saldo R$ 25,00, quando o organizador põe R$ 30,00 nessa cobrança, então o sistema não confirma e aponta a entrada. | — |
| CT-A098 | UC-10 | — (E5) | Dado uma conferência com uma entrada ligada a uma cobrança que foi paga em dinheiro em outra aba antes da confirmação, quando o organizador confirma, então o sistema não confirma e aponta a entrada. | — |
| CT-A099 | UC-10 | — (RN-51) | Dado uma entrada de R$ 30,00 e uma cobrança de avulso de R$ 25,00, quando o organizador liga R$ 25,00 a ela e confirma, então a cobrança fica paga, a entrada fica conciliada com R$ 5,00 não distribuídos e o jogador não tem crédito. | Premissa RN-51 (P-04 aberta). |
| CT-A100 | UC-10 | — (E3, A7) | Dado um extrato só com saídas, quando o organizador o envia, então aparece o aviso de nenhum crédito e nenhuma entrada é gravada. Dado outro extrato em conferência, quando o organizador abandona, então o arquivo continua guardado e nenhuma entrada ou pagamento é gravado. | — |
| CT-A101 | UC-10 | — (RN-52) | Dado M1 sem a mensalidade de 02/2027 gerada, quando chega uma entrada de R$ 240,00 de M1, então só as mensalidades já geradas aparecem para ligar. | — |
| CT-A102 | UC-11 | CA-81 | Dado Carlos com uma mensalidade aberta de R$ 120,00 e um avulso pago, e Zé com dois avulsos abertos de R$ 25,00 e um dispensado, quando o organizador abre a tela de cobranças em aberto, então vê Carlos com uma cobrança e total R$ 120,00, Zé com duas e total R$ 50,00, e total geral R$ 170,00. Cada linha mostra tipo, referência, valor, valor pago, saldo e vencimento. | — |
| CT-A103 | UC-11 | CA-82 | Dado um avulso de R$ 25,00 com pagamento de R$ 10,00, quando o organizador abre a tela, então a cobrança mostra pago R$ 10,00 e saldo R$ 15,00, e o total usa R$ 15,00. | — |
| CT-A104 | UC-11 | CA-83 | Dado hoje 16/12/2026, uma cobrança aberta com vencimento 10/12/2026 e outra com 20/12/2026, quando o organizador abre a tela, então só a primeira aparece destacada como vencida. | Relógio 16/12/2026. |
| CT-A105 | UC-11 | CA-84 | Dado nenhuma cobrança aberta, quando o organizador abre a tela, então vê "Nenhuma cobrança em aberto". | — |
| CT-A106 | UC-11 | CA-85 | Dado Zé com uma cobrança paga e uma dispensada com motivo, quando o organizador abre todas as cobranças de Zé, então vê as duas, com o pagamento da primeira (data, valor, forma, entrada do extrato) e o motivo da segunda. | — |
| CT-A107 | UC-11 | — (A1) | Dado cobranças abertas de mensalidade e de avulso de Carlos e Zé, quando o organizador filtra por avulso e depois por Zé, então a tela e os totais mostram só o que passa no filtro. | — |
| CT-A108 | UC-12 | CA-86 | Dado um avulso aberto de R$ 25,00, quando o organizador o dispensa com o motivo "jogou só 10 minutos", então ele sai das cobranças em aberto e aparece nas cobranças do jogador como dispensado, com o motivo e a data 16/12/2026. | — |
| CT-A109 | UC-12 | CA-87 | Dado uma cobrança aberta, quando o organizador confirma a dispensa com o motivo vazio, então o sistema recusa e a cobrança continua aberta. | — |
| CT-A110 | UC-12 | CA-88 | Dado uma cobrança paga, quando o organizador a abre, então não há opção de dispensar. | — |
| CT-A111 | UC-12 | CA-89 | Dado um avulso de R$ 25,00 com pagamento de R$ 10,00, quando o organizador o dispensa, então o sistema avisa antes que o pagamento fica registrado (A1) e, depois, o pagamento de R$ 10,00 continua ligado à cobrança dispensada. | — |
| CT-A112 | UC-12 | — (E2, RN-58) | Dado uma cobrança dispensada, quando o organizador a abre, então não há opção de dispensar de novo nem de desfazer a dispensa. | Premissa RN-58 (P-05 aberta). |
| CT-A113 | UC-13 | CA-90 | Dado a pendência criada em CT-A050, quando o organizador abre a lista de pendências, então vê o jogo de 10/12/2026, o jogador B, a cobrança paga, o pagamento e o motivo. | Estado final de CT-A050. |
| CT-A114 | UC-13 | CA-91 | Dado essa pendência, quando o organizador escolhe dispensar com motivo, então a cobrança fica dispensada, o pagamento continua ligado a ela e a pendência fica resolvida. | — |
| CT-A115 | UC-13 | CA-92 | Dado essa pendência, com pagamento de R$ 25,00 do extrato, e uma cobrança aberta de R$ 25,00 de B no jogo de 17/12/2026, quando o organizador move o pagamento para ela, então a cobrança de 17/12/2026 fica paga com o pagamento ligado à mesma entrada do extrato, a de origem fica dispensada e a pendência fica resolvida. | Relógio 18/12/2026. |
| CT-A116 | UC-13 | CA-93 | Dado um destino com saldo R$ 15,00, quando o organizador tenta mover R$ 25,00, então o sistema recusa, a pendência continua aberta e as cobranças não mudam. | — |
| CT-A117 | UC-13 | CA-94 | Dado uma pendência, quando o organizador escolhe manter, então a pendência fica resolvida e a cobrança continua paga, sem mudança. | — |
| CT-A118 | UC-13 | — (E1, E2, A1, A2) | Dado uma pendência aberta, quando o organizador tenta mover para uma cobrança dispensada e depois dispensar sem motivo, então as duas tentativas são recusadas. Resolvida a pendência, a lista mostra "Nenhuma pendência" e, com o filtro de resolvidas, mostra a decisão. | — |
| CT-A119 | UC-13 | — (RN-60, RN-61) | Dado uma pendência com pagamento de R$ 25,00, quando o organizador move R$ 10,00 para uma cobrança de B e R$ 15,00 para uma de C, então as duas recebem as partes e a origem fica dispensada. Com falha de gravação forçada, nada muda e a pendência continua aberta (E3). | Injeção de falha de gravação. |
| CT-A120 | UC-14 | CA-95 | Dado um jogador com 3 presenças e 1 falta em jogos migrados e 1 presença e 1 reserva em jogos do sistema, quando o organizador o consulta, então vê 6 jogos e os totais 4 presenças, 1 falta e 1 reserva. | Carga sintética do Histórico para "Jogador Teste" + dois jogos pelo UC-05. |
| CT-A121 | UC-14 | CA-96 | Dado o jogo de 10/12/2026 com uma versão substituída (UC-06), quando o organizador o consulta, então vê o texto atual, o texto anterior com a data da troca e a lista da versão atual. | Estado final de CT-A048. |
| CT-A122 | UC-14 | CA-97 | Dado um jogador presente no jogo de 10/12/2026, quando a lista é colada de novo com ele marcado falta, então a consulta dele mostra uma presença a menos e uma falta a mais, sem outra ação. | — |
| CT-A123 | UC-14 | CA-98 | Dado o jogo migrado de 21/08/2025, quando o organizador o consulta, então vê data, local, origem migração e as presenças e faltas, sem texto de lista. | Carga sintética do Histórico. |
| CT-A124 | UC-14 | — (A2) | Dado um jogador com jogos em 2025 e em 12/2026, quando o organizador limita a consulta a 01/12/2026 a 31/12/2026, então só os jogos de 12/2026 aparecem e os totais contam só eles. | — |
| CT-A125 | UC-15 | CA-99 | Dado a exportação real do Histórico, quando o organizador roda a preparação, então a revisão traz "JARDEL - GK - AMIGO GUILHERME GK" com nome "Jardel", convidante "Guilherme" e posição goleiro, e "PATRICK (CONVIDADO ANDRE ABEL)" com nome "Patrick" e convidante "Andre Abel", cada um com o texto original ao lado. | Exportação real (ver dados). Banco limpo. |
| CT-A126 | UC-15 | CA-100 | Dado a revisão aprovada e o banco limpo, quando o organizador roda a carga, então o banco tem 145 jogadores, todos avulsos e ativos, 127 jogos de 23/02/2023 a 21/08/2025, 2.371 presenças presentes, 16 faltas, 0 cobranças e 0 pagamentos. | Exportação real + revisão aprovada. |
| CT-A127 | UC-15 | CA-101 | Dado a carga feita, quando o organizador consulta os locais, então existem só "Fair Play", com 103 jogos, e "Bora Bola", com 24. | — |
| CT-A128 | UC-15 | CA-102 | Dado a carga feita, quando o organizador procura jogos em 07/09/2023, 12/10/2023, 28/12/2023 e 28/08/2025, então nenhum existe. | — |
| CT-A129 | UC-15 | CA-103 | Dado o hash do arquivo exportado antes da preparação, quando a preparação e a carga terminam, então o hash é o mesmo. | SHA-256 do arquivo. |
| CT-A130 | UC-15 | CA-104 | Dado o banco com um jogador cadastrado, quando o organizador roda a carga, então o script recusa e o banco continua com só aquele jogador. Variante: o mesmo com só um local, ou rodando a preparação (E1). | Exportação sintética. |
| CT-A131 | UC-15 | CA-105 | Dado uma exportação de teste com a célula "x?" numa quinta, quando o organizador roda a preparação, então o script para, aponta o jogador e a data da célula e nada é gravado. | Exportação sintética com "x?" em "Jogador Teste" / 15/05/2025. |
| CT-A132 | UC-15 | CA-106 | Dado dois bancos limpos e os mesmos arquivos, quando a carga roda em cada um, então as contagens de jogadores, jogos, presenças, faltas, locais e apelidos são iguais. | Exportação real + revisão. |
| CT-A133 | UC-15 | CA-107 | Dado a carga feita, quando o organizador cola uma lista com "JARDEL - GK - AMIGO GUILHERME GK", então o item aparece reconhecido como "Jardel". | Jogo aberto de 10/12/2026. LLM falso devolve o nome como escrito. |
| CT-A134 | UC-15 | CA-108 | Dado uma revisão com convidante "Fulano", que não é jogador da aba, quando o organizador roda a carga, então o script para, aponta a linha e nada é gravado. | Exportação sintética + revisão alterada. |
| CT-A135 | UC-15 | — (E3, E4, E5) | Dado exportações sintéticas com data repetida na linha 5, com coluna marcada sem local na linha 1, e uma revisão com linha que não existe na exportação, quando o organizador roda o script, então cada rodada para, lista as colunas ou linhas e nada é gravado. | Três exportações sintéticas. |
| CT-A136 | UC-15 | — (RN-65, RN-66, RN-67, A1) | Dado uma exportação sintética com "Bora bola" e "Bora Bola" na linha 1, uma coluna vazia, um convidante fora da aba, "GK" com POSICAO L e um nome simples, quando o organizador roda a preparação e a carga, então há um só local "Bora Bola", a coluna vazia não vira jogo, o convidante fica vazio e sinalizado, o "GK" com L fica sinalizado, o nome simples vem sem sinalização e cada jogador tem o texto original como primeiro apelido. | Exportação sintética. |
| CT-A137 | UC-16 | CA-109 | Dado a carga feita sem erro, quando o organizador roda a conferência, então o relatório diz "confere" e mostra 145 jogadores, 127 quintas, 2.371 presenças e 16 faltas. | Exportação real. |
| CT-A138 | UC-16 | CA-110 | Dado um banco de teste onde uma presença de um jogador em 21/08/2025 foi removida depois da carga, quando o organizador roda a conferência, então o relatório diz "diverge" e aponta o jogador e a quinta de 21/08/2025, com 1 na aba e 0 no banco. | Banco descartável. Remoção direta no banco. |
| CT-A139 | UC-16 | CA-111 | Dado a coluna de total da aba com valor diferente da contagem de X do jogador, quando o organizador roda a conferência, então essa diferença não aparece como divergência. | Exportação sintética com total alterado. A real também tem totais desatualizados (RN-70). |
| CT-A140 | UC-16 | CA-112 | Dado as contagens do banco e o hash da exportação antes da conferência, quando ela termina, então as contagens e o hash são os mesmos. | — |
| CT-A141 | UC-16 | — (E1) | Dado o caminho de uma exportação inexistente (e, em outra rodada, um arquivo ilegível), quando o organizador roda a conferência, então o script avisa e não gera relatório. | — |
| CT-A142 | — | — (RNF-03) | Dado o sistema rodando na estação, quando outra máquina da rede abre o endereço do sistema, então a conexão é recusada. | Segunda máquina ou contêiner na mesma rede. |
| CT-A143 | — | — (RNF-06) | Dado o banco com a carga do Histórico e um mês de uso simulado, quando a cópia de segurança roda e é restaurada num banco limpo, então as contagens de jogadores, jogos, presenças, cobranças e pagamentos são iguais às de origem. | Rotina definida na arquitetura. |
| CT-A144 | — | — (RNF-13) | Dado a base com o Histórico real e um ano de uso simulado, quando o organizador abre a tela de cobranças em aberto, então ela abre em até 2 segundos. | Massa de volume: 52 jogos de sistema, 12 meses de mensalidades. |
| CT-A145 | — | — (RNF-11, RNF-12) | Dado as primeiras listas e extratos reais, quando o organizador estrutura e lê, então o tempo até a conferência é medido: até 30 s por lista de até 40 nomes e até 2 min por extrato de um mês, em 95% das vezes. | Medição manual com o provedor real. Não entra na suíte automática. |
| CT-A146 | — | — (RNF-14) | Dado um extrato do Inter e um de outro banco, quando o organizador envia cada um, então data, pagador e valor de cada crédito são lidos corretamente. | Provedor real. Falta amostra de outro banco (lacuna de 02-necessidades.md). |
| CT-A147 | — | — (RNF-15) | Dado um extrato confirmado, quando o organizador abre uma entrada conciliada, então consegue abrir o arquivo de origem do extrato. | Complementa CA-96 (lista) e CA-75 (arquivo guardado). |

## Parte integração
pendente

A arquitetura (passo 7) ainda não existe. Esta parte será escrita depois dela, com um CT-Ixx por contrato. Já ficam para ela: RNF-01 (senha só como hash), RNF-04 (conteúdo enviado ao LLM), RNF-05 (segredo fora do repositório), o contrato do LLM para lista e extrato, a normalização da identidade da entrada (RN-48) e o critério de semelhança de "dúvida" (RN-20).

| CT | Contrato ou componente | Cenário | Caminho | Dados |
|---|---|---|---|---|
| — | pendente | — | — | — |

## Dados e ambiente de teste
- **Banco:** Postgres de teste, separado do banco de uso. Recriado limpo antes de cada CT, ou de cada grupo que depende de estado anterior (CT-A050 → CT-A113 a CT-A117; CT-A048 → CT-A121; CT-A126 → CT-A127 a CT-A133 e CT-A137 a CT-A140). CT-A138 roda num banco descartável.
- **Massa base:** usuário "organizador" ativo e usuário "antigo" inativo, criados pela rotina administrativa local (RN-03), com senhas só de teste fora do repositório. Local "Fair Play". Avulso R$ 25,00 desde 01/12/2026. Mensalidade R$ 120,00 desde 01/12/2026, vencimento dia 10. Os CTs que pedem outra configuração dizem isso na coluna Dados.
- **Jogadores fictícios:** Naaldi, André, Carlos, Zé, Bruno Silva, Bruno Costa, Patrick, Gustavo (inativo), Goleirão, A, B, C, D, G, R, M1 a M5, Marcos, "Goleiro Mensal", "Jogador Teste". Nenhum dado real de jogador fora dos CTs de UC-15 e UC-16 com a exportação real.
- **Relógio controlável:** a data e a hora de "hoje" são definidas por CT. O padrão é 16/12/2026. O fuso é o da estação (premissa: America/Sao_Paulo).
- **LLM falso:** substitui o serviço de LLM na suíte automática. Para cada CT, devolve a resposta roteirizada (itens da lista ou entradas do extrato). Tem os modos normal, fora do ar (conexão recusada), lento (passa do limite da arquitetura) e resposta inválida. Registra cada chamada recebida, para provar que não houve chamada (CT-A005, CT-A044).
- **Provedor real:** só em CT-A029, CT-A080 (segunda rodada), CT-A145 e CT-A146, numa execução separada, com textos e extratos sintéticos ou autorizados. Depende da decisão da arquitetura (ver Pendências).
- **Injeção de falha de gravação:** um ponto no ambiente de teste que faz a gravação falhar depois de parte dos registros escritos. Usado em CT-A041, CT-A056, CT-A072, CT-A093 e CT-A119. Não pode existir no ambiente de uso.
- **Textos de lista:** sintéticos, no formato do WhatsApp descrito em CA-23 (cabeçalho com data, itens numerados "01 - Nome", reservas com "•", rodapé com valor e chave PIX fictícia).
- **Extratos:** PDF e PNG sintéticos, com créditos e saídas fictícios. "extrato-dez-2026.pdf" (01/12 a 15/12/2026) e "extrato-dez-2026-b.pdf" (10/12 a 31/12/2026) para CT-A086. Um ".zip" para CT-A094. Extratos reais do Inter só em CT-A145 e CT-A146, fora do Git.
- **Exportação real da aba Histórico:** usada em CT-A125 a CT-A129, CT-A132, CT-A133, CT-A137, CT-A144. Contém nomes de pessoas: fica fora do Git e entra na execução por um caminho configurado (forma definida na arquitetura). Não foi encontrada no repositório (ver Pendências).
- **Exportações sintéticas do Histórico:** pequenas, no mesmo formato da real, versionadas com os testes. Uma base com "Jogador Teste" (3 X e 1 F em quintas de 2025, incluindo 21/08/2025 em "Fair Play") para CT-A024, CT-A027, CT-A120 e CT-A123. Variantes com "x?" (CT-A131), data repetida, coluna sem local e revisão inválida (CT-A135), casos de separação de nome (CT-A136) e total alterado (CT-A139).
- **Navegador:** os CTs de tela rodam por automação de navegador de desktop. A ferramenta fica para a arquitetura.
- **Comparação de estado:** os CTs que dizem "contagens iguais" ou "nada é gravado" comparam a contagem de cada tabela antes e depois. CT-A054 e CT-A044 comparam também o conteúdo do jogo (texto, versões, presenças, cobranças, pendências).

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
| CA-99 | CT-A125 |
| CA-100 | CT-A126 |
| CA-101 | CT-A127 |
| CA-102 | CT-A128 |
| CA-103 | CT-A129 |
| CA-104 | CT-A130 |
| CA-105 | CT-A131 |
| CA-106 | CT-A132 |
| CA-107 | CT-A133 |
| CA-108 | CT-A134 |
| CA-109 | CT-A137 |
| CA-110 | CT-A138 |
| CA-111 | CT-A139 |
| CA-112 | CT-A140 |

Os 112 CAs têm CT. CTs sem CA, que cobrem fluxos e regras dos UCs: CT-A015, CT-A016, CT-A020, CT-A027, CT-A044 a CT-A047, CT-A055, CT-A056, CT-A062, CT-A071, CT-A072, CT-A079, CT-A097 a CT-A101, CT-A107, CT-A112, CT-A118, CT-A119, CT-A124, CT-A135, CT-A136, CT-A141. CTs de RNF: CT-A142 (RNF-03), CT-A143 (RNF-06), CT-A144 (RNF-13), CT-A145 (RNF-11, RNF-12), CT-A146 (RNF-14), CT-A147 (RNF-15). RNF-02, RNF-07, RNF-08, RNF-09, RNF-10 e RNF-16 estão cobertos pelos CTs dos CAs ligados a eles.

| Contrato | CT de integração |
|---|---|
| pendente (passo 7) | — |

## Pendências
- **Passo 3, `03-casos-de-uso/indice.md` (redação, não bloqueia):** algumas referências do índice estão uma posição fora.
  - A premissa da dispensa aparece como RN-57, mas está em RN-58 (UC-12). RN-57 é "cobrança vencida" (UC-11). `pendencias.md` P-05 repete o número errado.
  - RNF-07 está em CA-30 e CA-75, e não em CA-76.
  - RNF-08 está em CA-35 e CA-77, e não em CA-78.
  - RNF-09 está em CA-59 (soma exata) e CA-60, e não só em CA-60.
  - RNF-10 está em CA-69 a CA-71, e não em CA-70 a CA-72.
  - RNF-16 está em CA-103 e CA-106, e não em CA-102 e CA-105.

  Este plano usa os números corretos.
- **Passo 3, `UC-08.md`, CA-56 (redação ambígua, não bloqueia):** "faltou em todos os jogos de 12/2026 e esteve presente na linha em outro" se contradiz. Premissa de CT-A069: falta num jogo de 12/2026 e presença na linha em outro jogo de 12/2026. O resultado esperado não muda.
- **Passo 3/4, `UC-05.md`, CA-29 e RN-09:** não está dito se emoji, asteriscos de negrito e outros marcadores saem do "nome como escrito" antes da comparação de RN-09. Se não saírem, "*NAALDI* 🔥" cai em novo, e não em reconhecido. CT-A035 só verifica o tipo pelo cadastro, com o item ligado ao jogador. A regra fica para o domínio ou a arquitetura.
- **Para a arquitetura (passo 7):** com o LLM falso, CA-23 e CA-64 só provam o fluxo, não a qualidade da leitura. Ficam para decidir:
  - se existe uma execução com o provedor real (custo e dados enviados, RNF-04);
  - onde ficam a remoção do zero à esquerda (RN-19) e o filtro de saídas (RN-46): no sistema ou no LLM.

  Se ficarem no sistema, o LLM falso deve devolver "01" e as saídas, para o CT provar a regra.
- **Para a arquitetura (passo 7):** o plano depende destes recursos, que a arquitetura precisa prever:
  - relógio controlável;
  - LLM falso substituível por configuração;
  - ponto de injeção de falha de gravação só no ambiente de teste;
  - tempo de expiração da sessão (CT-A006);
  - tipos de arquivo de extrato aceitos (CT-A094);
  - formato da exportação do Histórico e da revisão (UC-15);
  - catálogo de telas e operações, para CT-A004 e CT-A005 cobrirem 100% das rotas (RNF-02).
- **Pergunta ao Danillo (não bloqueia este artefato):** a exportação real da aba Histórico não está no repositório. Busquei arquivos .csv, .xlsx, .ods e .tsv e não achei nenhum. Os CTs com contagens reais (CT-A125 a CT-A129, CT-A132, CT-A133, CT-A137, CT-A144) precisam dela. Premissa: ela fica fora do Git, porque tem nomes de pessoas, e entra por um caminho configurado. Também falta um extrato de outro banco além do Inter para CT-A146 (lacuna já registrada em RNF-14).
- **Passo 5 (`05-ux.md`):** ainda não está pronto. Os nomes de tela deste plano seguem os UCs e devem ser ajustados quando a UX for validada.
- **N-32:** sem CT, porque não tem UC (adiada no índice). RNF-11 e RNF-12 ficam como medição manual (CT-A145), sem entrar na suíte automática.
