# 02 Necessidades

Entrada principal: `docs/especificacao.md` (16/12/2026, Danillo) e `docs/quadro/01-problema.md`. Este artefato organiza o que a especificação já define. Onde ela não diz, a regra aparece como premissa, marcada como tal, com a premissa de `01-problema.md` mantida.

Volta 3 (P-37, P-38, P-39 e correções do Danillo de 17/12/2026). Novas: N-33 a N-38 e RNF-17 a RNF-20. Mudaram: N-04, N-10, N-22, N-24 e as Restrições "Tabela de cobrança", "Geração da mensalidade" e "Privacidade (LGPD)". Entraram as Restrições "Dias de jogo", "Partida avulsa", "Benefício por ajuda na administração" e "Dados pessoais de terceiros". Nenhuma necessidade fixa mais "quinta". Vale o dia de jogo configurado.

## Atores
| Ator | Quem é | O que espera |
|---|---|---|
| Organizador | Único usuário do sistema. Mantém jogadores, locais, jogos, presenças, cobranças, benefícios e pagamentos. | Registrar cada jogo e conferir os pagamentos com pouco trabalho, sem gravar nada que ele não conferiu, e saber quem deve. |
| Atleta mensalista | Jogador marcado como mensalista no cadastro. Não usa o sistema. | Uma cobrança por mês, com valor cheio mesmo quando falta. Não ser cobrado de novo pelo que já pagou. |
| Atleta avulso ou convidado | Jogador marcado como avulso no cadastro, fixo ou trazido por outro. Não usa o sistema. | Ser cobrado só pelos jogos em que jogou na linha. Não pagar falta nem reserva. |
| Goleiro | Jogador na seção goleiro fixo da lista. Não usa o sistema. | Aparecer na presença sem gerar cobrança. |
| Serviço de LLM (sistema externo) | Modelo de linguagem que estrutura a lista e lê o extrato. Provedor fica para a arquitetura. | Receber o texto da lista ou o arquivo do extrato e devolver dados estruturados. |
| Extrato bancário (fonte externa) | PDF ou imagem de extrato de qualquer banco (hoje Inter), enviado pelo organizador. | Ser lido sem depender do layout de um banco. |
| Planilha "Pdq - Frequência" (fonte da migração) | Só a aba Histórico, exportada uma vez. | Ser lida sem alteração. |

## Necessidades
| Id | Ator | Necessidade | Liga ao problema por | Prioridade |
|---|---|---|---|---|
| N-01 | Organizador | Entrar no sistema com usuário e senha. Sem login, nada fica visível nem alterável. | Risco (dados pessoais e financeiros numa estação) | essencial |
| N-02 | Organizador | Cadastrar e manter jogadores: nome, tipo atual (mensalista ou avulso), posição padrão (goleiro ou linha), quem convidou, ativo ou inativo. | S-05, S-06 | essencial |
| N-03 | Organizador | Manter os apelidos de cada jogador (outros nomes vindos da lista ou do extrato), para que o mesmo atleta não vire dois cadastros. | S-05, Impacto: Erro | essencial |
| N-04 | Organizador | Abrir um jogo com data e local, num dia de jogo configurado (N-35) ou como partida avulsa (N-36). A data que vale é a do jogo aberto, nunca a do cabeçalho da lista. | S-02, S-04 | essencial |
| N-05 | Organizador | Colar o texto final da lista do WhatsApp e receber a lista estruturada: seção (goleiro fixo, linha, reserva), número, nome como escrito e anotação. Cabeçalho, valor, rodapé e dados do PIX ficam de fora. O texto original fica guardado com o jogo. | S-04, Impacto: Tempo | essencial |
| N-06 | Organizador | Ver cada nome da lista classificado como reconhecido, dúvida ou novo, ao lado do texto colado. Na dúvida, escolher o jogador. No novo, ligar a um jogador existente (o texto vira apelido) ou cadastrar um novo, com o convidante quando a anotação disser. | S-04, S-05 | essencial |
| N-07 | Organizador | Marcar como falta quem estava na lista e não foi. Goleiro fixo e linha entram como presentes. Reservas ficam registrados, sem presença e sem cobrança. | S-01, S-06 | essencial |
| N-08 | Organizador | Só gravar presenças e cobranças depois de confirmar a conferência. Se o serviço de LLM falhar ou a conferência for abandonada, nada é gravado. | S-03 | essencial |
| N-09 | Organizador | Colar de novo a lista de um jogo já conferido e substituir a versão anterior, depois de nova conferência, sem perder pagamentos já registrados (regra em Restrições, item "Lista colada de novo"). | S-03, S-06 | essencial |
| N-10 | Organizador | Configurar, com data de vigência, três tipos: mensalidade (valor e dia de vencimento), avulso (valor) e dias de jogo (N-35). Nenhum valor nem dia de jogo fixo no código. | S-06 | essencial |
| N-11 | Organizador | Gerar as mensalidades de um mês de referência para os mensalistas, uma por jogador e por mês, sem duplicar se gerar de novo. | S-06, Impacto: Dinheiro | essencial |
| N-12 | Organizador | Ter a cobrança de avulso gerada ao confirmar o jogo, uma por avulso de linha presente, com vencimento no dia do jogo. | S-06, Impacto: Dinheiro | essencial |
| N-13 | Organizador | Marcar uma cobrança como paga em dinheiro, com data, sem passar pelo extrato. | S-08 | essencial |
| N-14 | Organizador | Enviar o extrato (PDF ou imagem) de qualquer banco, ter o arquivo guardado e receber as entradas lidas: data, nome do pagador, valor e descrição. Saídas ficam de fora. | S-07, Impacto: Tempo | essencial |
| N-15 | Organizador | Receber, para cada entrada, a sugestão de jogador (pelo nome e pelos nomes de pagador já usados) e de cobrança aberta (por valor e data). Confirmar, corrigir ou marcar como ignorada. Sem nome do pagador, a sugestão usa valor e data. | S-03, S-08 | essencial |
| N-16 | Organizador | Usar uma entrada do extrato para quitar mais de uma cobrança (convidado, vários meses) e registrar pagamento parcial ou adiantado. | S-08, Impacto: Dinheiro | essencial |
| N-17 | Organizador | Reenviar o mesmo extrato, ou um período que se sobrepõe, sem duplicar entradas nem pagamentos. | S-07 | essencial |
| N-18 | Organizador | Que o nome do pagador, quando diferente do jogador, passe a ser reconhecido nas próximas conciliações. | S-05, Impacto: Tempo | importante |
| N-19 | Organizador | Ver numa única tela as cobranças em aberto por jogador, com tipo, referência (mês ou jogo), valor e vencimento. | S-08, Impacto: Dinheiro | essencial |
| N-20 | Organizador | Dispensar uma cobrança, com motivo, sem apagá-la. | S-06, Impacto: Dinheiro | importante |
| N-21 | Organizador | Consultar presenças e faltas por jogador e por jogo, com totais calculados das marcas e não gravados. | S-01, S-09 | essencial |
| N-22 | Organizador | Migrar a aba Histórico (145 jogadores, 127 jogos, um por coluna de data, 2.371 presenças, 16 faltas) por script, sem alterar a planilha, sem criar jogo em semana sem coluna e sem gerar cobrança nem pagamento. | S-01 | essencial |
| N-23 | Organizador | Revisar, antes de gravar, a separação de nome, convidante e "GK" dos nomes compostos do Histórico. O texto original vira o primeiro apelido. | S-01, S-05 | essencial |
| N-24 | Organizador | Conferir a migração por relatório: para cada jogador e cada jogo migrado, contagem no sistema igual à contagem de X e F na aba, e não às fórmulas. | S-01 | essencial |
| N-25 | Organizador | (removida no V1: da planilha só entra o Histórico; as listas da Página5 não são lançadas) | — | — |
| N-26 | Organizador | Cadastrar locais com nome único, para que "Bora Bola" e "Bora bola" sejam um só. | S-01, Impacto: Erro | importante |
| N-27 | Organizador | Ver as pendências criadas quando uma lista colada de novo afeta cobrança já paga, e resolvê-las (dispensar ou ligar o pagamento a outra cobrança). | S-06, Impacto: Dinheiro | importante |
| N-28 | Atleta mensalista | Receber uma única cobrança de mensalidade por mês de referência, com valor cheio mesmo se faltar, e nenhuma cobrança por jogo. | S-06, Impacto: Dinheiro | essencial |
| N-29 | Atleta avulso ou convidado | Ser cobrado só por jogo em que esteve presente na linha. Falta e reserva não geram cobrança. | S-06, Impacto: Dinheiro | essencial |
| N-30 | Goleiro | Aparecer como presente sem gerar cobrança quando estiver na seção goleiro fixo. | S-06 | essencial |
| N-31 | Atletas (todos) | Não ser cobrado pelo que já pagou. | S-06, S-07, Impacto: Dinheiro (desgaste) | essencial |
| N-32 | Organizador | Ver quanto tempo leva o registro de um jogo (colar até confirmar) e a taxa de nomes reconhecidos sem intervenção, para acompanhar S-04 e S-05. | S-04, S-05 | desejável |
| N-33 | Organizador | Guardar, no cadastro do jogador, uma foto opcional e contatos opcionais (telefone, e-mail, WhatsApp, Instagram, LinkedIn, Facebook), com link para abrir cada contato. Sem foto, ver as iniciais. Apagar foto e contatos a qualquer momento, sem perder presenças nem cobranças. | Pedido do Danillo (P-37). Apoia S-05 (reconhecer o atleta na conferência) e S-08 (achar o contato de quem deve). | importante |
| N-34 | Organizador | Ver e manter o perfil de cada local: fotos com legenda, endereço com link para o mapa, contatos (telefone, WhatsApp, e-mail, Instagram, site) e observações, todos opcionais. | Pedido do Danillo (P-37). Complementa N-26. | importante |
| N-35 | Organizador | Configurar um ou mais dias da semana como dias de jogo, com data de vigência, sem dia fixo no código. Mudar o dia (ex.: de quinta para segunda) não exige mudar o sistema e não altera meses passados. | Decisão do Danillo (P-39): "Não faz sentido ficar escrito no código. Assim, se mudarmos a data de jogos para segunda, o software perde sua utilidade." S-02, S-06. | essencial |
| N-36 | Organizador | Abrir jogo em qualquer data fora do dia de jogo, como partida avulsa, sem limite de quantidade e com mais de um jogo na mesma data se preciso. A partida avulsa segue o mesmo fluxo de lista, presença e cobrança. Marcar, em cada jogo, se ele conta nas partidas da mensalidade (N-37), e mudar essa marca depois. | Decisão do Danillo (P-39): partidas avulsas sem limite, cenário comum. S-02, S-06. | essencial |
| N-37 | Organizador | Ver em cada mensalidade "R$ {valor} por {N} partidas", com N calculado a cada consulta pelos jogos do mês de referência que contam (dias de jogo e partidas avulsas marcadas). N só informa: não muda o valor da mensalidade. | Pedido do Danillo (P-37). Apoia S-06 (explicar a cobrança ao atleta). | importante |
| N-38 | Organizador | Conceder a um jogador que ajuda na administração um benefício de abatimento ou isenção, definido para ele e para a contribuição dele, que vale para mensalidade e avulso até ser revogado. Alterar e revogar o benefício. Cada cobrança gerada mostra o valor cheio, o benefício aplicado e o valor final. | Pedido do Danillo (P-38). S-06, Impacto: Dinheiro. | importante |

## Restrições
- **Banco de dados:** Postgres.
- **Plataforma:** roda numa estação local. Código versionado no GitHub. Só o organizador usa.
- **LLM obrigatório** para estruturar a lista e ler o extrato, sempre com conferência humana antes de gravar (N-08).
- **Stack:** decisão da arquitetura. Preferência por Java e TypeScript, sem ser condição.
- **Planilha:** a migração só lê a exportação. Nenhuma alteração na planilha.
- **Controle financeiro começa do zero.** A migração não gera cobrança nem pagamento.
- **Tipo do jogador vem sempre do cadastro.** Negrito, emoji ou maiúsculas na lista não dizem nada.
- **Só o tipo atual do jogador é gravado.** A cobrança de cada mês guarda o tipo com que foi gerada.
- **Totais de presença e falta são calculados por consulta**, não gravados.
- **Anotação da lista fica só como texto.** Não vira posição nem nível do jogador.
- **Tabela de cobrança** (da especificação, com o benefício de P-38):
  - Mensalista: uma cobrança por mês de referência, mensalidade configurada, vencimento no dia configurado.
  - Avulso de linha presente: uma cobrança por jogo, valor do avulso configurado, vencimento no dia do jogo. Vale para jogo no dia de jogo e para partida avulsa.
  - Avulso que faltou, goleiro, reserva que não jogou: nunca geram cobrança.
  - Uma cobrança fica paga quando recebe pagamento do extrato ou em dinheiro.
  - Jogador com benefício ativo: a cobrança sai com o abatimento dele. Com isenção, sai com valor R$ 0,00 e fica paga, sem pagamento (N-38).
- **Mensalista presente não gera cobrança de avulso.** Decorre da tabela: a cobrança por jogo é só do avulso de linha. Vale também na partida avulsa.
- **Goleiro mensalista (premissa, pergunta de 01-problema.md).** A mensalidade segue o tipo do cadastro. Um goleiro cadastrado como mensalista recebe mensalidade. O organizador não cadastra goleiro como mensalista. Na geração da mensalidade, o sistema alerta quando um mensalista tem posição padrão goleiro.
- **Quem conta como goleiro (premissa).** Vale a seção da lista naquele jogo. Quem está em goleiro fixo não gera cobrança de avulso. Um avulso com posição padrão goleiro que aparece na seção linha é cobrado como avulso de linha. A posição padrão só serve de sugestão.
- **Dias de jogo (decisão do Danillo, P-39).** Nenhum dia da semana fica fixo no código. Os dias de jogo vêm da configuração vigente na data (N-10, N-35). Sem configuração vigente, a data não é dia de jogo (premissa). A configuração não limita onde se abre jogo e não fica gravada em cobrança.
- **Partida avulsa (decisão do Danillo, P-39).** Jogo fora do dia de jogo é normal: sem limite, sem aviso de "dia errado". Pode haver mais de um jogo na mesma data; ao abrir outro jogo numa data que já tem jogo, o sistema pede confirmação, contra abertura repetida por engano (premissa). "Partida avulsa" é um jogo; "avulso" é tipo de jogador e de cobrança. Os dois termos não se confundem.
- **Geração da mensalidade (premissa).** O organizador pede a geração para um mês de referência, a partir do primeiro mês de uso do sistema. Gera para jogadores ativos com tipo mensalista no momento da geração. Gerar de novo o mesmo mês só cria as que faltam. Valor: o vigente no primeiro dia do mês de referência, menos o benefício ativo do jogador no momento da geração (N-38). Vencimento: o dia configurado, dentro do mês de referência (premissa). A mensalidade informa "R$ {valor} por {N} partidas"; N vem dos jogos do mês que contam, no dia de jogo configurado ou em partida avulsa marcada, e é recalculado a cada consulta (N-37). Feriado ou véspera em dia de jogo conta como previsto (decisão do Danillo, P-37). N não muda o valor.
- **Benefício por ajuda na administração (decisões do Danillo, P-38).** Customizável por jogador e pela contribuição dele. Vale para mensalidade e avulso. Vale até ser revogado. Premissas: um benefício ativo por jogador; um percentual único de 1 a 100 para mensalidade e avulso (100 é isenção); vale o benefício ativo no momento em que a cobrança é gerada; conceder, alterar ou revogar não muda cobrança já gerada.
- **Valor do avulso (premissa).** O vigente na data do jogo.
- **Lista colada de novo (premissa).** A nova versão substitui presenças e reservas. Cobrança de avulso aberta de quem saiu da lista, virou falta ou reserva passa a dispensada, com motivo. Cobrança já paga não é apagada nem alterada: vira pendência para o organizador (N-27). Avulso que entrou como presente na linha ganha cobrança nova.
- **Mudança de tipo no meio do mês (premissa).** A mensalidade de um mês segue o tipo do jogador quando é gerada. Depois disso, cada jogo é cobrado pelo tipo atual na confirmação. Risco: quem passa de mensalista a avulso no meio do mês, com a mensalidade já gerada, também recebe cobrança de avulso pelos jogos seguintes. O organizador resolve dispensando (N-20).
- **Privacidade (LGPD).** A Lei 13.709/2018, art. 4º, I, não se aplica ao tratamento feito por pessoa natural para fins exclusivamente particulares e não econômicos. Se o uso do organizador se enquadra nisso não está confirmado, porque há cobrança de dinheiro. Premissa: os RNF de privacidade abaixo valem de qualquer forma. Fonte: https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm
- **Dados pessoais de terceiros (N-33, N-34).** Foto e contatos do jogador, e contatos do local quando são de uma pessoa, são dados pessoais de terceiros. Seguem, como cuidado, os princípios da LGPD: finalidade e necessidade (art. 6º, I e III: só o mínimo para organizar o jogo e cobrar), segurança (art. 6º, VII, e art. 46) e eliminação a pedido do titular (art. 18, VI). Todos os campos são opcionais. Nenhum outro dado pessoal entra no cadastro (CPF, data de nascimento, endereço do jogador). Contatos e fotos não vão ao serviço de LLM e não entram no casamento de nomes. Ver RNF-17 a RNF-20. Fonte: https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm
- **Acessibilidade:** nenhuma norma exigida. Usuário único, navegador de desktop (premissa). Fotos do local têm texto alternativo (legenda ou texto padrão).

## Requisitos não funcionais
| Id | Categoria | Requisito | Como medir |
|---|---|---|---|
| RNF-01 | segurança | Senha guardada só como hash com algoritmo próprio para senhas (ex.: bcrypt ou argon2; escolha na arquitetura). | Consulta à tabela de usuários não mostra senha em texto. Teste confere que o login falha com senha errada e funciona com a certa. |
| RNF-02 | segurança | Toda tela e toda operação exigem sessão autenticada. | Teste: cada rota chamada sem sessão é negada. 100% das rotas cobertas. |
| RNF-03 | segurança | O sistema só aceita conexões da própria estação, salvo decisão em contrário na arquitetura (premissa). | Tentativa de acesso a partir de outra máquina da rede é recusada. |
| RNF-04 | privacidade | Ao serviço de LLM vai só o necessário: o texto da lista ou o conteúdo do extrato. Nunca senha, nem dados do cadastro além dos nomes, quando a arquitetura decidir que o casamento usa o LLM. Provedor e cuidados com os dados registrados em ADR. | Revisão do código das chamadas ao LLM e do ADR. Teste que registra o conteúdo enviado e confere os campos. |
| RNF-05 | privacidade | Chave do serviço de LLM e senha do banco fora do código versionado. | Busca no repositório não encontra segredo. Configuração lida de variável de ambiente ou arquivo ignorado pelo Git. |
| RNF-06 | disponibilidade | Cópia de segurança do Postgres na estação, com restauração testada. Inclui as fotos de jogadores e locais (RNF-20). | Rotina roda pelo menos uma vez por dia em que houve gravação (premissa). Restauração em banco limpo reproduz as contagens de jogadores, jogos, presenças, cobranças e pagamentos, e as fotos. |
| RNF-07 | disponibilidade | Falha ou indisponibilidade do LLM não grava nada e não perde o texto colado nem o arquivo enviado. O organizador pode tentar de novo. | Teste com o serviço de LLM fora do ar: nenhuma presença, cobrança ou pagamento gravado. Texto e arquivo continuam disponíveis. |
| RNF-08 | segurança (integridade) | A confirmação de uma lista ou de uma conciliação grava tudo ou nada. | Teste que força erro no meio da gravação: o banco fica como antes da confirmação. |
| RNF-09 | segurança (integridade) | Valores em dinheiro guardados e somados sem perda de precisão (decimal exato ou centavos inteiros). Vale também para abatimento do benefício. | Teste: soma de pagamentos parciais é igual ao valor da cobrança, ao centavo. Teste: valor cheio menos abatimento é igual ao valor da cobrança, ao centavo. |
| RNF-10 | segurança (integridade) | A mesma entrada do extrato não é gravada duas vezes. Reconhecimento por data, valor, pagador e descrição. | Teste: enviar o mesmo extrato duas vezes e um período sobreposto gera 0 entradas e 0 pagamentos duplicados (S-07). |
| RNF-11 | desempenho | Estruturação de uma lista típica (até 40 nomes, premissa) devolvida em até 30 segundos (meta proposta). Apoia S-04. | Medir o tempo entre colar e ver a conferência nas primeiras listas reais. 95% dentro da meta. |
| RNF-12 | desempenho | Leitura de um extrato de um mês devolvida em até 2 minutos (meta proposta). | Medir com extratos reais do Inter. 95% dentro da meta. |
| RNF-13 | desempenho | A tela de cobranças em aberto (N-19) abre em até 2 segundos com o volume do Histórico migrado mais um ano de uso (meta proposta), já com o N de partidas calculado (N-37). | Medir com base carregada. |
| RNF-14 | portabilidade | A leitura do extrato não depende do layout de um banco. | Leitura correta (data, pagador, valor) em amostras do Inter e de pelo menos um outro banco. Lacuna: a especificação não traz amostra de outro banco. |
| RNF-15 | segurança (rastreabilidade) | Texto original de cada lista colada e arquivo de cada extrato ficam guardados e ligados ao jogo ou ao extrato. A versão substituída de uma lista também fica guardada (premissa). | Consulta mostra o texto ou o arquivo de origem de cada jogo e de cada entrada do extrato. |
| RNF-16 | segurança (integridade) | O script de migração não altera a planilha nem a exportação, e pode ser rodado de novo em banco limpo com o mesmo resultado. | Hash do arquivo exportado igual antes e depois. Duas execuções produzem as mesmas contagens. |
| RNF-17 | privacidade | Mínimo necessário: foto e contatos do jogador e dados do local são todos opcionais e limitados aos campos de N-33 e N-34. Nenhum outro dado pessoal é pedido nem guardado. | Revisão do modelo de dados: não há outros campos pessoais. Teste: jogador e local são gravados sem foto e sem nenhum contato. |
| RNF-18 | privacidade | Exclusão: o organizador apaga foto e contatos de um jogador, a pedido dele, sem apagar presenças nem cobranças. A foto apagada sai do armazenamento, com toda cópia derivada (ex.: miniatura). Cópias de segurança antigas expiram em prazo definido (premissa: até 30 dias; prazo final na arquitetura). Vale o mesmo para fotos e contatos do local. | Teste: depois de apagar, o banco não tem o contato e o arquivo da foto e suas cópias derivadas não existem. Rotina de cópia de segurança apaga cópias além do prazo. |
| RNF-19 | privacidade | Foto e contatos de jogador e de local nunca vão ao serviço de LLM nem a outro serviço externo, salvo o link que o próprio organizador abre (mapa, WhatsApp, rede social). | Teste que registra o conteúdo enviado ao LLM e confere que não há foto nem contato. Revisão do código: nenhuma chamada externa com esses dados. |
| RNF-20 | segurança | Fotos de jogadores e locais só são servidas com sessão autenticada (RNF-02) e ficam fora do repositório de código. | Teste: o endereço de uma foto chamado sem sessão é negado. Busca no repositório não encontra fotos de cadastro. |

## Fora do primeiro release
- Inscrição pelo próprio sistema. A lista continua no WhatsApp (decisão da especificação).
- Envio de mensagens no WhatsApp, inclusive aviso de cobrança (decisão da especificação). Os contatos de N-33 só abrem o link; o sistema não envia nada.
- Cobrança automática por PIX (decisão da especificação).
- Uso por outras pessoas e hospedagem fora da estação local. Um usuário só resolve o problema hoje.
- Dívidas e pagamentos anteriores ao início do uso. O controle financeiro começa do zero.
- Histórico de quem já foi mensalista. A cobrança de cada mês já guarda o tipo com que foi gerada.
- Histórico próprio de benefícios. Cada cobrança já guarda o valor cheio e o benefício aplicado (premissa).
- Benefício com data de fim ou com percentuais diferentes para mensalidade e avulso. O Danillo pediu "até ser revogado"; um percentual único resolve (premissa).
- Ranking, classe, ordem e contagens das linhas 2 a 4 e colunas POS, CLASSE, ID, Faltas e total do Histórico. Abas Últimas 10 e Últimas 50. Não migram e não fazem parte do problema.
- Anotação da lista virando posição ou nível do jogador. Fica só como texto.
- Saídas do extrato e despesas do futebol (quadra, churrasco). O problema é cobrar e conferir o que entra.
- Jogos nas semanas sem coluna no Histórico.
- Recuperação de senha pela tela. Com um usuário só na estação, a troca é feita por rotina administrativa local (premissa).
- Exportação e relatórios além da tela de cobranças em aberto e da consulta de presenças. Não aparecem na especificação.

## Premissas
- **Planilha (decisão do Danillo no V1).** Da planilha só interessa o Histórico. As 14 listas da Página5 não são lançadas e não geram cobrança. O controle financeiro vale para os jogos registrados pelo sistema depois da migração; jogos migrados nunca geram cobrança.
- **Quintas depois de 27/11/2025.** Só entra o que está na planilha. Quintas posteriores sem lista ficam sem registro. O organizador pode lançá-las pelo fluxo normal se tiver as listas.
- **Mensalistas marcados antes da primeira geração.** Todos os jogadores do Histórico entram como avulsos. A geração de mensalidade avisa se não houver nenhum mensalista cadastrado.
- **Jogador inativo** não recebe mensalidade gerada, mas continua aparecendo no casamento da lista e do extrato, para não virar cadastro duplicado. Pode manter benefício.
- **Envio de dados ao LLM** é aceitável, porque a especificação adota LLM. A arquitetura registra o provedor e os cuidados.
- **LGPD** pode não se aplicar (art. 4º, I). Os cuidados de privacidade valem mesmo assim.
- **Contatos e fotos** são registrados pelo organizador a partir do que o próprio jogador ou o local já compartilham. O sistema não busca dados em outra fonte.
- **Dias de jogo** têm vigência, como os valores, e podem ser corrigidos a qualquer momento. A migração não cria configuração de dias de jogo; o organizador cria a primeira. Jogo migrado conta sempre no N.
- **Todo jogo conta no N por padrão**, no dia de jogo ou em partida avulsa, e o organizador pode desmarcar. A marca só informa: não muda presença, cobrança nem valor.
- **Partida avulsa cobra como qualquer jogo.** Mensalista não paga por ela; avulso de linha presente paga o valor do avulso.
- **Isenção gera cobrança de R$ 0,00 paga, sem pagamento**, para que gerar ou colar de novo não cobre o jogador depois da revogação.
- **Metas propostas** de S-04, S-05, S-08 e de RNF-11, RNF-12 e RNF-13 valem até o Danillo ajustar.
- **Lista típica** tem até 40 nomes. Valor estimado.
- **Backup diário** é suficiente para o volume de uma quinta por semana. Com partidas avulsas o volume cresce pouco; segue suficiente.
- **Prazo de retenção das cópias de segurança** de até 30 dias, para que a exclusão de foto e contatos (RNF-18) chegue às cópias. Valor proposto até a arquitetura decidir.

## Pendências
- **Passo 1, `01-problema.md`:** S-01, S-02 e S-04 falam em "quinta" como dia fixo ("toda quinta jogada depois que o sistema entra em uso", "tempo para registrar uma quinta"). Com N-35 e N-36, S-02 deveria cobrir todo jogo jogado depois que o sistema entra em uso, no dia de jogo ou em partida avulsa, e S-04 o registro de um jogo. Em S-01 "127 quintas" descreve o Histórico e pode ficar.
- **Neste artefato, fora do pedido desta volta:** a expectativa do Organizador em Atores ("registrar cada quinta"), N-32 ("registro de uma quinta") e as premissas "Quintas depois de 27/11/2025" e "Backup diário" ainda dizem "quinta". Descrevem o uso de hoje e não fixam regra. Ficaram como estavam; trocar por "jogo" na próxima volta, junto com o passo 1.
- **Restrição "Geração da mensalidade":** não citava "quinta". Recebeu o N de partidas (N-37) e o benefício (N-38), que dependem do dia de jogo.
- **Passo 3, `03-casos-de-uso/indice.md`:** a tabela "Pedidos do Danillo ainda sem necessidade própria" pode ser trocada pela cobertura de N-33 (UC-02), N-34 (UC-03), N-35 (UC-07, UC-04, UC-08, UC-15, UC-16), N-36 (UC-04, UC-08), N-37 (UC-08, UC-11) e N-38 (UC-17, UC-05, UC-06, UC-08, UC-11). RNF-17 a RNF-20 precisam de critério de aceite ou ficam para arquitetura e testes. O 03 sugeria prioridade importante para todos os pedidos; aqui N-35 e N-36 são essenciais, por decisão do Danillo.
- **Perguntas ao Danillo (premissas adotadas, a mais segura):**
  - O uso do sistema se enquadra como uso particular e não econômico (LGPD, art. 4º, I)? Premissa: os cuidados valem de qualquer forma.
  - Prazo de retenção das cópias de segurança: 30 dias serve?
  - Abatimento com percentual único para mensalidade e avulso, ou valores diferentes por tipo?

Fontes:
- [Lei 13.709/2018 (LGPD), Planalto](https://www.planalto.gov.br/ccivil_03/_ato2015-2018/2018/lei/l13709.htm)
